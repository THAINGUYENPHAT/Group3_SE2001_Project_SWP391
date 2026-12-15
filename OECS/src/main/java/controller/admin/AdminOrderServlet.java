package controller.admin;

import dao.AdminOrderDAO;
import dao.OrderWorkflowDAO;
import dao.OrderWorkflowDAO.OrderNotFoundException;
import dao.SkuAssignmentDAO;
import db.DBContext;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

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

    private static final Logger LOGGER =
            Logger.getLogger(AdminOrderServlet.class.getName());

    private static final String TOKEN = "staffOrderToken";

    private final OrderWorkflowService workflow =
            new OrderWorkflowService();

    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Employee staff = requireOrderAccess(request, response);

        if (staff == null) {
            return;
        }

        String path = request.getPathInfo();

        request.setAttribute(
                "statusLabels",
                OrderService.statusLabels()
        );

        try {

            if (path == null || "/".equals(path)) {

                showOrderList(request, response);

            } else if ("/detail".equals(path)) {

                showOrderDetail(request, response, staff);

            } else {

                response.sendError(
                        HttpServletResponse.SC_NOT_FOUND
                );
            }

        } catch (SQLException | IllegalStateException ex) {

            LOGGER.log(Level.SEVERE, "Cannot load staff orders", ex);

            throw new ServletException(
                    "Không tải được thông tin đơn hàng.", ex
            );
        }
    }

    // UC-16.1 - View Orders

    private void showOrderList(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        AdminOrderDAO orders = new AdminOrderDAO();

        request.setAttribute("orders", orders.getList());

        request.getRequestDispatcher(
                "/WEB-INF/admin/orders.jsp"
        ).forward(request, response);
    }

    /**
     * UC-16.2: Load the order, its items, history
     * and available staff actions.
     */
    private void showOrderDetail(HttpServletRequest request,
            HttpServletResponse response, Employee staff)
            throws SQLException, ServletException, IOException {

        int orderId = positiveId(request.getParameter("id"));

        if (orderId < 1) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Mã đơn hàng không hợp lệ."
            );

            return;
        }

        AdminOrderDAO orders = new AdminOrderDAO();

        Order order = orders.getById(orderId);

        if (order == null) {

            response.sendError(
                    HttpServletResponse.SC_NOT_FOUND,
                    "Không tìm thấy đơn hàng."
            );

            return;
        }

        String status = OrderStatusPolicy.statusKey(
                order.getOrderStatus()
        );

        request.setAttribute("order", order);
        request.setAttribute("status", status);

        request.setAttribute(
                "items",
                orders.getItemsByOrderId(orderId)
        );

        request.setAttribute(
                "history",
                orders.getHistory(orderId)
        );

        // BR-22: Admin has read-only access, including pending cancellation requests.
        if (staff.isStaff()) {
            ensureStaffToken(request.getSession());
            setOrderActions(request, staff, order, status);
        }

        loadPaymentReview(request, orders, order, status);

        request.getRequestDispatcher(
                "/WEB-INF/admin/order-detail.jsp"
        ).forward(request, response);
    }

    /**
     * BR-14, BR-71: Block normal processing
     * during cancellation review.
     */
    private void setOrderActions(HttpServletRequest request,
            Employee staff, Order order, String status) {

        boolean enabled =
                OrderWorkflowService.isWorkflowEnabled();

        boolean pending =
                "PENDING".equals(order.getCancelRequestStatus());

        boolean paidOnline =
                OrderWorkflowService.isPaidOnline(
                        order.getPaymentMethod(),
                        order.getPaymentStatus(),
                        order.getTotalAmount()
                );

        boolean canAdvance = enabled
                && !pending
                && OrderStatusPolicy.nextStatus(status) != null;

        boolean canCancel = enabled
                && !pending
                && OrderWorkflowService.canCustomerCancel(status,
                        order.getPaymentMethod(), order.getPaymentStatus(),
                        order.getTotalAmount());

        request.setAttribute("orderWorkflowEnabled", enabled);
        request.setAttribute("pendingCancel", enabled && pending);
        request.setAttribute("canAdvanceOrder", canAdvance);
        request.setAttribute("canStaffCancel", canCancel);

        request.setAttribute("paidOnline", paidOnline);
        if (!canAdvance) {
            return;
        }

        // BR-15 / BR-16: Preview at confirmation, verify assigned units afterwards.
        SkuAssignmentDAO skus = new SkuAssignmentDAO();
        try {
            if ("PENDING_CONFIRMATION".equals(status)) {
                request.setAttribute("skuGroups",
                        skus.preview(staff.getAccountId(), order.getOrderId()));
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

    /**
     * Flag late payments on closed orders for review.
     * This does not issue a refund.
     */
    private void loadPaymentReview(
            HttpServletRequest request, AdminOrderDAO orders,
            Order order, String status) throws SQLException {

        if (!"CANCELLED".equals(status)
                && !"EXPIRED".equals(status)) {
            return;
        }

        List<Map<String, Object>> payments =
                orders.getSuccessfulPayments(order.getOrderId());

        boolean markedPaid =
                "PAID".equals(order.getPaymentStatus())
                && order.getTotalAmount().signum() > 0;

        request.setAttribute("successfulPayments", payments);

        request.setAttribute(
                "needsManualRefund",
                markedPaid || !payments.isEmpty()
        );
    }

    /**
     * UC-16.3 to UC-16.5: Validate the form
     * and dispatch the selected staff action.
     */
    @Override
    protected void doPost(HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        request.setCharacterEncoding("UTF-8");

        response.setHeader("Cache-Control", "no-store");

        Employee staff = requireOrderAccess(request, response);

        if (staff == null) {
            return;
        }

        String path = request.getPathInfo();

        if ("/detail".equals(path)) {

            response.setHeader("Allow", "GET, HEAD");

            response.sendError(
                    HttpServletResponse.SC_METHOD_NOT_ALLOWED
            );

            return;
        }

        if (path != null && !"/".equals(path)) {

            response.sendError(
                    HttpServletResponse.SC_NOT_FOUND
            );

            return;
        }

        HttpSession session = request.getSession();

        Object expected = session.getAttribute(TOKEN);

        if (!(expected instanceof String)
                || !expected.equals(request.getParameter("csrfToken"))) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Vui lòng tải lại trang."
            );

            return;
        }

        int orderId = positiveId(
                request.getParameter("orderId")
        );

        if (orderId < 1) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Mã đơn hàng không hợp lệ."
            );

            return;
        }

        String action = request.getParameter("action");

        int accountId = staff.getAccountId();

        session.removeAttribute("successMessage");
        session.removeAttribute("errorMessage");

        try {

            String result;
            String auditAction;

            switch (action == null ? "" : action) {

                case "confirm":
                case "nextStep":

                    result = workflow.advanceOrder(
                            accountId,
                            orderId,
                            action,
                            request.getParameter("expectedStatus"),
                            request.getParameterValues("physicalSku")
                    );

                    auditAction = "UPDATE_ORDER_STATUS";

                    break;

                case "cancel":

                    result = workflow.staffCancel(
                            accountId,
                            orderId,
                            request.getParameter("reason")
                    );

                    auditAction = "CANCEL_ORDER";

                    break;

                case "approveCancel":
                case "rejectCancel":

                    result = workflow.review(
                            accountId,
                            orderId,
                            "approveCancel".equals(action),
                            request.getParameter("reason"),
                            request.getParameter("cancelRequestVersion")
                    );

                    auditAction = "CANCEL_ORDER";

                    break;

                default:

                    response.sendError(
                            HttpServletResponse.SC_BAD_REQUEST,
                            "Thao tác không hợp lệ."
                    );

                    return;
            }

            auditStaffAction(
                    staff,
                    orderId,
                    auditAction,
                    action + " -> " + result,
                    request
            );

            session.setAttribute(
                    "successMessage",
                    resultMessage(result)
            );

        } catch (OrderNotFoundException ex) {

            response.sendError(
                    HttpServletResponse.SC_NOT_FOUND,
                    "Không tìm thấy đơn hàng."
            );

            return;

        } catch (IllegalArgumentException ex) {

            session.setAttribute(
                    "errorMessage",
                    ex.getMessage()
            );

        } catch (SQLException | RuntimeException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Cannot process order #" + orderId,
                    ex
            );

            session.setAttribute(
                    "errorMessage",
                    "Chưa xác nhận được kết quả. "
                    + "Vui lòng kiểm tra lại trạng thái đơn."
            );
        }

        String url = request.getContextPath()
                + "/admin/orders/detail?id=" + orderId;

        response.setStatus(HttpServletResponse.SC_SEE_OTHER);

        response.setHeader(
                "Location",
                response.encodeRedirectURL(url)
        );
    }

    private String resultMessage(String result) {

        switch (result) {

            case "CONFIRMED":
                return "Đã xác nhận đơn hàng.";

            case "PACKING":
                return "Đơn hàng đã chuyển sang đóng gói.";

            case "SHIPPING":
                return "Đơn hàng đã chuyển sang giao hàng.";

            case "COMPLETED":
                return "Đã hoàn thành đơn hàng.";

            case "CANCELLED":
                return "Đã hủy đơn hàng.";

            case "REJECTED":
                return "Đã từ chối yêu cầu hủy.";

            case "UNCHANGED":
                return "Đơn hàng đã được hủy trước đó.";

            default:
                throw new IllegalStateException(
                        "Unexpected order result: " + result
                );
        }
    }

    /**
     * BR-02, BR-22: Check the session and verify
     * current staff access in the database.
     */
    private Employee requireOrderAccess(HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        HttpSession session = request.getSession(false);

        Object user = session == null
                ? null
                : session.getAttribute("loggedInUser");

        if (user == null) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return null;
        }

        if (!(user instanceof Employee)) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN
            );

            return null;
        }

        Employee staff = (Employee) user;

        boolean write = "POST".equals(request.getMethod());
        if (!staff.isActive()
                || (write && !staff.isStaff())
                || !staff.isAdminOrStaff()
                || staff.getAccountId() <= 0
                || staff.getEmployeeId() <= 0) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN
            );

            return null;
        }

        try (Connection conn = new DBContext().getConnection()) {

            if (conn == null) {
                throw new SQLException(
                        "Không kết nối được cơ sở dữ liệu."
                );
            }

            OrderWorkflowDAO access = new OrderWorkflowDAO();
            if (write) {
                access.requireStaff(conn, staff.getAccountId());
            } else {
                access.requireOrderViewer(conn, staff.getAccountId());
            }
            return staff;

        } catch (IllegalArgumentException ex) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN
            );

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Cannot verify staff access",
                    ex
            );

            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Không kiểm tra được quyền truy cập."
            );
        }

        return null;
    }

    private void ensureStaffToken(HttpSession session) {

        synchronized (session) {

            if (!(session.getAttribute(TOKEN) instanceof String)) {

                session.setAttribute(
                        TOKEN,
                        UUID.randomUUID().toString()
                );
            }
        }
    }

    private void auditStaffAction(
            Employee staff, int orderId, String action,
            String details, HttpServletRequest request) {

        try {

            if (!new AuditLogService().log(
                    staff,
                    action,
                    "ORDER",
                    (long) orderId,
                    details,
                    request)) {

                LOGGER.warning(
                        "Cannot write audit log for order #" + orderId
                );
            }

        } catch (RuntimeException ex) {

            LOGGER.log(
                    Level.WARNING,
                    "Audit log failed for order #" + orderId,
                    ex
            );
        }
    }

    private int positiveId(String value) {

        try {

            int id = Integer.parseInt(value);

            return id > 0 ? id : -1;

        } catch (NumberFormatException ex) {

            return -1;
        }
    }
}
