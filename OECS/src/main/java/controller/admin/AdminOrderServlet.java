package controller.admin;

import dao.AdminOrderDAO;
import dao.OrderWorkflowDAO;
import dao.OrderWorkflowDAO.OrderNotFoundException;
import dao.SkuAssignmentDAO;
import dao.StockRequestDAO;
import db.DBContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Employee;
import model.Order;
import service.AuditLogService;
import service.OrderService;
import service.OrderStatusPolicy;
import service.OrderWorkflowService;

@WebServlet(name = "AdminOrderServlet", urlPatterns = "/admin/orders/*")
public class AdminOrderServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(AdminOrderServlet.class.getName());
    private static final String TOKEN = "staffOrderToken";
    private final OrderWorkflowService workflow = new OrderWorkflowService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        Employee staff = requireOrderAccess(request, response);
        if (staff != null) {
            String path = request.getPathInfo();
            request.setAttribute("statusLabels", OrderService.statusLabels());
            try {
                if (path == null || "/".equals(path)) {
                    showOrderList(request, response);
                } else if ("/detail".equals(path)) {
                    showOrderDetail(request, response, staff);
                } else {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                }
            } catch (SQLException | IllegalStateException ex) {
                LOGGER.log(Level.SEVERE, "Cannot load staff orders", ex);
                throw new ServletException("Không tải được thông tin đơn hàng.", ex);
            }
        }
    }

    // UC-16.1: View Orders.
    private void showOrderList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        AdminOrderDAO orders = new AdminOrderDAO();
        request.setAttribute("orders", orders.getList());
        request.getRequestDispatcher("/WEB-INF/admin/orders.jsp").forward(request, response);
    }

    // UC-16.2: View Order Detail.
    private void showOrderDetail(HttpServletRequest request, HttpServletResponse response,
            Employee staff) throws SQLException, ServletException, IOException {
        int orderId = positiveId(request.getParameter("id"));
        if (orderId < 1) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã đơn hàng không hợp lệ.");
        } else {
            AdminOrderDAO orders = new AdminOrderDAO();
            Order order = orders.getById(orderId);
            if (order == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy đơn hàng.");
            } else {
                String status = OrderStatusPolicy.statusKey(order.getOrderStatus());
                request.setAttribute("order", order);
                request.setAttribute("status", status);
                request.setAttribute("items", orders.getItemsByOrderId(orderId));
                request.setAttribute("history", orders.getHistory(orderId));
                ensureStaffToken(request.getSession());
                setOrderActions(request, staff, order, status);
                if (java.util.Set.of("PACKING","SHIPPING","COMPLETED","CANCELLED").contains(status)) {
                    dao.DeliveryDAO delivery = new dao.DeliveryDAO();
                    if ("CANCELLED".equals(status) && delivery.pendingCancelledInspection(orderId)) {
                        request.setAttribute("pendingStockInspection", true);
                        request.setAttribute("deliveryLines", delivery.orderLines(orderId));
                    }
                    java.util.Map<String,Object> latest = delivery.latest(false, orderId);
                    request.setAttribute("delivery", latest);
                    if (!"PACKING".equals(status))
                        request.setAttribute("deliveryHistory", delivery.history(false, orderId));
                    if ("SHIPPING".equals(status) && !"IN_TRANSIT".equals(latest.get("status"))) {
                        request.setAttribute("canAdvanceOrder", false);
                        if ("FAILED".equals(latest.get("status")))
                            request.setAttribute("deliveryLines", delivery.orderLines(orderId));
                    }
                }
                loadPaymentReview(request, orders, order, status);
                request.getRequestDispatcher("/WEB-INF/admin/order-detail.jsp").forward(request, response);
            }
        }
    }

    private void setOrderActions(HttpServletRequest request, Employee staff, Order order,
            String status) {
        boolean enabled = OrderWorkflowService.isWorkflowEnabled();
        boolean pending = "PENDING".equals(order.getCancelRequestStatus());
        boolean paidOnline = OrderWorkflowService.isPaidOnline(order.getPaymentMethod(),
                order.getPaymentStatus(), order.getTotalAmount());
        boolean canAdvance = enabled && !pending && OrderStatusPolicy.nextStatus(status) != null;
        boolean canCancel = enabled && !pending && OrderWorkflowService.canCustomerCancel(status,
                order.getPaymentMethod(), order.getPaymentStatus(), order.getTotalAmount());

        request.setAttribute("orderWorkflowEnabled", enabled);
        request.setAttribute("pendingCancel", enabled && pending);
        request.setAttribute("canAdvanceOrder", canAdvance);
        request.setAttribute("canStaffCancel", canCancel);
        request.setAttribute("paidOnline", paidOnline);

        if (canAdvance) {
            SkuAssignmentDAO skus = new SkuAssignmentDAO();
            try {
                if ("PENDING_CONFIRMATION".equals(status)) {
                    request.setAttribute("skuGroups", skus.preview(staff.getAccountId(), order.getOrderId()));
                } else {
                    skus.validateAssigned(staff.getAccountId(), order.getOrderId());
                }
            } catch (IllegalArgumentException ex) {
                request.setAttribute("skuProblem", ex.getMessage());
                request.setAttribute("canAdvanceOrder", false);
            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Cannot check order SKUs", ex);
                request.setAttribute("skuProblem", "Không kiểm tra được SKU. Vui lòng tải lại đơn.");
                request.setAttribute("canAdvanceOrder", false);
            }
        }
    }

    private void loadPaymentReview(HttpServletRequest request, AdminOrderDAO orders,
            Order order, String status) throws SQLException {
        if ("CANCELLED".equals(status) || "EXPIRED".equals(status)) {
            List<Map<String, Object>> payments = orders.getSuccessfulPayments(order.getOrderId());
            boolean markedPaid = "PAID".equals(order.getPaymentStatus())
                    && order.getTotalAmount().signum() > 0;
            request.setAttribute("successfulPayments", payments);
            request.setAttribute("needsManualRefund", markedPaid || !payments.isEmpty());
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        Employee staff = requireOrderAccess(request, response);
        if (staff != null) {
            String path = request.getPathInfo();
            if ("/detail".equals(path)) {
                response.setHeader("Allow", "GET, HEAD");
                response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            } else if (path != null && !"/".equals(path)) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
            } else {
                handleOrderAction(request, response, staff);
            }
        }
    }

    private void handleOrderAction(HttpServletRequest request, HttpServletResponse response,
            Employee staff) throws IOException {
        HttpSession session = request.getSession();
        Object expected = session.getAttribute(TOKEN);
        if (!(expected instanceof String) || !expected.equals(request.getParameter("csrfToken"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Vui lòng tải lại trang.");
        } else {
            int orderId = positiveId(request.getParameter("orderId"));
            if (orderId < 1) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã đơn hàng không hợp lệ.");
            } else {
                String action = request.getParameter("action");
                session.removeAttribute("successMessage");
                session.removeAttribute("errorMessage");
                if ("requestStock".equals(action)) {
                    try {
                        int variantId = positiveId(request.getParameter("variantId"));
                        if (variantId < 1) throw new IllegalArgumentException("Biến thể không hợp lệ.");
                        boolean sent = new StockRequestDAO().request(staff.getAccountId(), orderId, variantId);
                        session.setAttribute("successMessage", sent
                                ? "Đã gửi yêu cầu nhập kho cho Admin."
                                : "Yêu cầu nhập kho đang chờ Admin tiếp nhận.");
                    } catch (IllegalArgumentException ex) {
                        session.setAttribute("errorMessage", ex.getMessage());
                    } catch (SQLException ex) {
                        LOGGER.log(Level.SEVERE, "Cannot request stock for order #" + orderId, ex);
                        session.setAttribute("errorMessage", "Không gửi được yêu cầu nhập kho. Vui lòng thử lại.");
                    }
                    response.setStatus(HttpServletResponse.SC_SEE_OTHER);
                    response.setHeader("Location", response.encodeRedirectURL(
                            request.getContextPath() + "/admin/orders/detail?id=" + orderId));
                } else if (java.util.Set.of("registerDelivery","failDelivery","retryDelivery","receiveFailedDelivery","receiveCancelled").contains(action == null ? "" : action)) {
                    try {
                        if (("receiveFailedDelivery".equals(action) || "receiveCancelled".equals(action)) && !"yes".equals(request.getParameter("skuVerified")))
                            throw new IllegalArgumentException("Vui lòng xác nhận đã nhận đủ và đối chiếu SKU.");
                        java.util.Set<Integer> defective = new java.util.HashSet<>();
                        java.util.Set<Integer> inspected = new java.util.HashSet<>();
                        boolean receiving = "receiveFailedDelivery".equals(action) || "receiveCancelled".equals(action);
                        String[] selected = request.getParameterValues("skuCondition");
                        if (receiving && (selected == null || selected.length == 0))
                            throw new IllegalArgumentException("Vui lòng chọn tình trạng từng SKU.");
                        if (receiving) for (String value : selected) {
                            String[] parts = value.split(":", -1);
                            if (parts.length != 2 || !java.util.Set.of("GOOD", "BAD").contains(parts[1]))
                                throw new IllegalArgumentException("Tình trạng SKU không hợp lệ.");
                            int sku = Integer.parseInt(parts[0]);
                            if (sku <= 0 || !inspected.add(sku)) throw new IllegalArgumentException("SKU không hợp lệ hoặc bị trùng.");
                            if ("BAD".equals(parts[1])) defective.add(sku);
                        }
                        new dao.DeliveryDAO().orderAction(staff.getAccountId(), orderId, action,
                                request.getParameter("reason"), defective, inspected, request.getParameter("failureCategory"), "yes".equals(request.getParameter("customerResponsible")));
                        session.setAttribute("successMessage", "Đã cập nhật lượt giao hàng.");
                    } catch (IllegalArgumentException ex) {
                        session.setAttribute("errorMessage", ex.getMessage());
                    } catch (SQLException ex) {
                        LOGGER.log(Level.SEVERE, "Cannot update delivery", ex);
                        session.setAttribute("errorMessage", "Không cập nhật được lượt giao. Vui lòng tải lại.");
                    }
                    response.setStatus(HttpServletResponse.SC_SEE_OTHER);
                    response.setHeader("Location", request.getContextPath() + "/admin/orders/detail?id=" + orderId);
                } else if ("confirm".equals(action) || "nextStep".equals(action)
                        || "cancel".equals(action) || "approveCancel".equals(action)
                        || "rejectCancel".equals(action)) {
                    processOrderAction(request, response, staff, orderId, action);
                } else {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Thao tác không hợp lệ.");
                }
            }
        }
    }

    // UC-16.3 to UC-16.5: Execute one validated action and redirect to its result.
    private void processOrderAction(HttpServletRequest request, HttpServletResponse response,
            Employee staff, int orderId, String action) throws IOException {
        HttpSession session = request.getSession();
        boolean orderFound = true;
        try {
            String result;
            String auditAction;
            if ("confirm".equals(action) || "nextStep".equals(action)) {
                result = workflow.advanceOrder(staff.getAccountId(), orderId, action,
                        request.getParameter("expectedStatus"), request.getParameterValues("physicalSku"));
                auditAction = "UPDATE_ORDER_STATUS";
            } else if ("cancel".equals(action)) {
                result = workflow.staffCancel(staff.getAccountId(), orderId, request.getParameter("reason"));
                auditAction = "CANCEL_ORDER";
            } else {
                result = workflow.review(staff.getAccountId(), orderId, "approveCancel".equals(action),
                        request.getParameter("reason"), request.getParameter("cancelRequestVersion"));
                auditAction = "approveCancel".equals(action) ? "APPROVE_CANCEL_REQUEST" : "REJECT_CANCEL_REQUEST";
            }
            auditStaffAction(staff, orderId, auditAction, action + " -> " + result, request);
            session.setAttribute("successMessage", resultMessage(result));
        } catch (OrderNotFoundException ex) {
            orderFound = false;
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy đơn hàng.");
        } catch (IllegalArgumentException ex) {
            session.setAttribute("errorMessage", ex.getMessage());
        } catch (SQLException | RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Cannot process order #" + orderId, ex);
            session.setAttribute("errorMessage",
                    "Chưa xác nhận được kết quả. Vui lòng kiểm tra lại trạng thái đơn.");
        }
        if (orderFound) {
            String url = request.getContextPath() + "/admin/orders/detail?id=" + orderId;
            response.setStatus(HttpServletResponse.SC_SEE_OTHER);
            response.setHeader("Location", response.encodeRedirectURL(url));
        }
    }


    private String resultMessage(String result) {
        String message;
        if ("CONFIRMED".equals(result)) {
            message = "Đã xác nhận đơn hàng.";
        } else if ("PACKING".equals(result)) {
            message = "Đơn hàng đã chuyển sang đóng gói.";
        } else if ("SHIPPING".equals(result)) {
            message = "Đơn hàng đã chuyển sang giao hàng.";
        } else if ("COMPLETED".equals(result)) {
            message = "Đã hoàn thành đơn hàng.";
        } else if ("CANCELLED".equals(result)) {
            message = "Đã hủy đơn hàng.";
        } else if ("REJECTED".equals(result)) {
            message = "Đã từ chối yêu cầu hủy.";
        } else if ("UNCHANGED".equals(result)) {
            message = "Đơn hàng đã được hủy trước đó.";
        } else {
            throw new IllegalStateException("Unexpected order result: " + result);
        }
        return message;
    }

    private Employee requireOrderAccess(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        Object user = session == null ? null : session.getAttribute("loggedInUser");
        Employee authorized = null;
        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/login");
        } else if (!(user instanceof Employee)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else {
            Employee staff = (Employee) user;
            if (!staff.isActive() || !staff.isAdminOrStaff()
                    || staff.getAccountId() <= 0 || staff.getEmployeeId() <= 0) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
            } else {
                try (Connection conn = new DBContext().getConnection()) {
                    if (conn == null) {
                        throw new SQLException("Không kết nối được cơ sở dữ liệu.");
                    }
                    new OrderWorkflowDAO().requireOrderEmployeeId(conn, staff.getAccountId());
                    authorized = staff;
                } catch (IllegalArgumentException ex) {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN);
                } catch (SQLException ex) {
                    authorized = null;
                    LOGGER.log(Level.SEVERE, "Cannot verify staff access", ex);
                    response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                            "Không kiểm tra được quyền truy cập.");
                }
            }
        }
        return authorized;
    }

    private void ensureStaffToken(HttpSession session) {
        synchronized (session) {
            if (!(session.getAttribute(TOKEN) instanceof String)) {
                session.setAttribute(TOKEN, UUID.randomUUID().toString());
            }
        }
    }

    private void auditStaffAction(Employee staff, int orderId, String action,
            String details, HttpServletRequest request) {
        try {
            if (!new AuditLogService().log(staff, action, "ORDER", (long) orderId, details, request)) {
                LOGGER.warning("Cannot write audit log for order #" + orderId);
            }
        } catch (RuntimeException ex) {
            LOGGER.log(Level.WARNING, "Audit log failed for order #" + orderId, ex);
        }
    }

    private int positiveId(String value) {
        int result = -1;
        try {
            int id = Integer.parseInt(value);
            if (id > 0) {
                result = id;
            }
        } catch (NumberFormatException ex) {
            result = -1;
        }
        return result;
    }
}
