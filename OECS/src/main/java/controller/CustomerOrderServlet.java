package controller;

import dao.OrderDAO;
import dao.OrderWorkflowDAO.OrderNotFoundException;
import dao.ReturnExchangeDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.Locale;
import java.util.Collections;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

import model.Order;
import model.User;

import service.OrderService;
import service.OrderWorkflowService;

@WebServlet(
        name = "CustomerOrderServlet",
        urlPatterns = {
            "/my-orders",
            "/my-orders/detail",
            "/my-orders/cancel"
        }
)
public class CustomerOrderServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(
                    CustomerOrderServlet.class.getName()
            );

    private static final int PAGE_SIZE = 10;

    private final OrderDAO orders
            = new OrderDAO();

    private final OrderService service
            = new OrderService();

    private final OrderWorkflowService orderWorkflow
            = new OrderWorkflowService();

    private final ReturnExchangeDAO returnExchangeDAO
            = new ReturnExchangeDAO();

    // =====================================================
    // 1. DO GET
    // =====================================================

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        User user = customer(request, response);

        if (user == null) {
            return;
        }

        String servletPath = request.getServletPath();

        // Không cho phép hủy đơn bằng GET.

        if ("/my-orders/cancel".equals(servletPath)) {

            response.setHeader("Allow", "POST");

            response.sendError(
                    HttpServletResponse.SC_METHOD_NOT_ALLOWED
            );

            return;
        }

        HttpSession session = request.getSession();

        ensureOrderToken(session);

        request.setAttribute(
                "statusLabels",
                OrderService.statusLabels()
        );

        try {

            if ("/my-orders".equals(servletPath)) {

                showOrderList(
                        request,
                        response,
                        user.getAccountId()
                );

            } else if ("/my-orders/detail".equals(servletPath)) {

                showOrderDetail(
                        request,
                        response,
                        user.getAccountId()
                );

            } else {

                response.sendError(
                        HttpServletResponse.SC_NOT_FOUND
                );
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Cannot load customer orders",
                    ex
            );

            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Chưa tải được đơn hàng. Vui lòng thử lại."
            );
        }
    }

    // =====================================================
    // 2. SHOW ORDER LIST
    // =====================================================

    private void showOrderList(
            HttpServletRequest request,
            HttpServletResponse response,
            int accountId)
            throws SQLException, ServletException, IOException {

        Map<String, String> tabs
                = OrderService.purchaseTabs();

        // Lấy trạng thái đang lọc.

        String tab = request.getParameter("status");

        tab = tab == null
                ? "ALL"
                : tab.toUpperCase(Locale.ROOT);

        if (!tabs.containsKey(tab)) {

            tab = "ALL";
        }

        // Lấy từ khóa tìm kiếm.

        String query = request.getParameter("q");

        query = query == null
                ? ""
                : query.trim();

        if (query.length() > 100) {

            query = query.substring(0, 100);
        }

        // Đếm đơn hàng theo trạng thái.

        Map<String, Long> counts
                = OrderService.purchaseTabCounts(
                        orders.countPurchasesByStatus(
                                accountId,
                                query
                        )
                );

        long total = counts.getOrDefault(
                tab,
                0L
        );

        // Tính số trang.

        long pageCount = Math.max(
                1L,
                (total + PAGE_SIZE - 1) / PAGE_SIZE
        );

        long requestedPage = Math.max(
                1L,
                positiveId(
                        request.getParameter("page")
                )
        );

        long page = Math.min(
                pageCount,
                requestedPage
        );

        // Lấy danh sách đơn hàng trong trang.

        List<Order> list = orders.findPurchasePage(
                accountId,
                query,
                OrderService.statusesForTab(tab),
                (page - 1) * PAGE_SIZE,
                PAGE_SIZE
        );

        List<Integer> ids = new ArrayList<>();

        for (Order order : list) {

            order.setOrderStatus(
                    OrderService.normalizeStatus(
                            order.getOrderStatus()
                    )
            );

            ids.add(order.getOrderId());
        }

        // Lấy sản phẩm của các đơn hàng.

        request.setAttribute(
                "orderItems",
                orders.findItemsForOrders(
                        accountId,
                        ids
                )
        );

        // Truyền dữ liệu sang JSP.

        request.setAttribute("tabs", tabs);

        request.setAttribute("tabCounts", counts);

        request.setAttribute("activeTab", tab);

        request.setAttribute("query", query);

        request.setAttribute("currentPage", page);

        request.setAttribute("pageCount", pageCount);

        request.setAttribute("resultCount", total);

        request.setAttribute("orders", list);

        request.getRequestDispatcher(
                "/WEB-INF/customer-orders/list.jsp"
        ).forward(request, response);
    }

    // =====================================================
    // 3. SHOW ORDER DETAIL
    // =====================================================

    private void showOrderDetail(
            HttpServletRequest request,
            HttpServletResponse response,
            int accountId)
            throws SQLException, ServletException, IOException {

        int id = positiveId(
                request.getParameter("id")
        );

        if (id < 1) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Mã đơn hàng không hợp lệ."
            );

            return;
        }

        // Chỉ lấy đơn thuộc Account đang đăng nhập.

        Order order = orders.findByIdAndUser(
                id,
                accountId
        );

        if (order == null) {

            response.sendError(
                    HttpServletResponse.SC_NOT_FOUND,
                    "Không tìm thấy đơn hàng."
            );

            return;
        }

        // Chuẩn hóa trạng thái đơn hàng.

        order.setOrderStatus(
                OrderService.normalizeStatus(
                        order.getOrderStatus()
                )
        );

        request.setAttribute("order", order);

        // =================================================
        // KIỂM TRA QUYỀN HỦY ĐƠN
        // =================================================

        boolean paidOnline
                = OrderWorkflowService.isPaidOnline(
                        order.getPaymentMethod(),
                        order.getPaymentStatus(),
                        order.getTotalAmount()
                );

        boolean cancellableStatus
                = OrderWorkflowService.canCancel(
                        order.getOrderStatus()
                );

        boolean waitingForReview
                = "PENDING".equals(
                        order.getCancelRequestStatus()
                );

        boolean workflowEnabled
                = OrderWorkflowService.isWorkflowEnabled();

        request.setAttribute(
                "orderWorkflowEnabled",
                workflowEnabled
        );

        request.setAttribute(
                "canCancelOrder",
                workflowEnabled
                && cancellableStatus
                && !waitingForReview
                && !paidOnline
        );

        request.setAttribute(
                "contactStoreToCancel",
                cancellableStatus
                && !waitingForReview
                && paidOnline
        );

        // =================================================
        // KIỂM TRA ĐIỀU KIỆN TRẢ HÀNG
        // =================================================

        boolean canRequestReturn
                = returnExchangeDAO.canRequest(
                        id,
                        accountId
                );

        request.setAttribute(
                "canRequestReturnExchange",
                canRequestReturn
        );

        // =================================================
        // LẤY TOÀN BỘ YÊU CẦU TRẢ HÀNG
        // =================================================

        List<Map<String, Object>> returnRequests
                = returnExchangeDAO.getRequestsByOrder(
                        id,
                        accountId
                );

        request.setAttribute(
                "returnExchangeRequests",
                returnRequests
        );

        // Danh sách được sắp xếp mới nhất trước.

        Map<String, Object> latestRequest
                = returnRequests.isEmpty()
                ? null
                : returnRequests.get(0);

        request.setAttribute(
                "latestReturnExchangeRequest",
                latestRequest
        );

        // =================================================
        // LẤY DANH SÁCH SẢN PHẨM
        // =================================================

        request.setAttribute(
                "items",
                orders.findItems(
                        id,
                        accountId
                )
        );

        // =================================================
        // LẤY LỊCH SỬ TRẠNG THÁI
        // =================================================

        List<Map<String, Object>> history
                = service.findHistory(
                        id,
                        accountId
                );

        request.setAttribute(
                "trackingSteps",
                OrderService.trackingSteps(
                        order,
                        history
                )
        );

        List<Map<String, Object>> displayHistory
                = new ArrayList<>(history);

        Collections.reverse(displayHistory);

        request.setAttribute(
                "history",
                displayHistory
        );

        // =================================================
        // THÔNG BÁO SAU KHI GỬI YÊU CẦU TRẢ HÀNG
        // =================================================

        loadReturnSuccessMessage(request, id);

        // =================================================
        // FORWARD JSP
        // =================================================

        request.getRequestDispatcher(
                "/WEB-INF/customer-orders/detail.jsp"
        ).forward(request, response);
    }

    // =====================================================
    // 4. DO POST
    // =====================================================

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        request.setCharacterEncoding("UTF-8");

        response.setHeader(
                "Cache-Control",
                "no-store"
        );

        User user = customer(request, response);

        if (user == null) {
            return;
        }

        // Chỉ endpoint /my-orders/cancel nhận POST.

        if (!"/my-orders/cancel".equals(
                request.getServletPath())) {

            response.setHeader("Allow", "GET");

            response.sendError(
                    HttpServletResponse.SC_METHOD_NOT_ALLOWED
            );

            return;
        }

        HttpSession session = request.getSession();

        // =================================================
        // CHECK CSRF TOKEN
        // =================================================

        String token = request.getParameter(
                "csrfToken"
        );

        Object expected = session.getAttribute(
                "customerOrderToken"
        );

        if (!(expected instanceof String)
                || !expected.equals(token)) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Yêu cầu không hợp lệ. "
                    + "Vui lòng tải lại trang."
            );

            return;
        }

        // =================================================
        // VALIDATE ORDER ID
        // =================================================

        int id = positiveId(
                request.getParameter("id")
        );

        if (id < 1) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Mã đơn hàng không hợp lệ."
            );

            return;
        }

        // =================================================
        // CHECK MIGRATION STATUS
        // =================================================

        if (!OrderWorkflowService.isWorkflowEnabled()) {

            session.removeAttribute(
                    "customerOrderMessage"
            );

            session.setAttribute(
                    "customerOrderError",
                    "Chức năng hủy đơn đang được cập nhật."
            );

            redirectOrderDetail(
                    request,
                    response,
                    id
            );

            return;
        }

        // =================================================
        // CUSTOMER CANCEL ORDER
        // =================================================

        session.removeAttribute(
                "customerOrderMessage"
        );

        session.removeAttribute(
                "customerOrderError"
        );

        try {

            String reason = request.getParameter(
                    "reason"
            );

            // Service kiểm tra quyền sở hữu, trạng thái,
            // lý do hủy và xử lý tồn kho trong Transaction.

            String result
                    = orderWorkflow.customerCancel(
                            user.getAccountId(),
                            id,
                            reason
                    );

            String message;

            switch (result == null ? "" : result) {

                case "REQUESTED":

                    message =
                            "Đã gửi yêu cầu hủy, "
                            + "vui lòng chờ nhân viên duyệt.";

                    break;

                case "UNCHANGED":

                    message =
                            "Đơn hàng đã được hủy trước đó.";

                    break;

                default:

                    message =
                            "Yêu cầu hủy đã được xử lý. "
                            + "Vui lòng kiểm tra trạng thái đơn.";

                    break;
            }

            session.setAttribute(
                    "customerOrderMessage",
                    message
            );

        } catch (OrderNotFoundException ex) {

            response.sendError(
                    HttpServletResponse.SC_NOT_FOUND,
                    ex.getMessage()
            );

            return;

        } catch (IllegalArgumentException
                | IllegalStateException ex) {

            session.setAttribute(
                    "customerOrderError",
                    ex.getMessage()
            );

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Cannot cancel customer order",
                    ex
            );

            session.setAttribute(
                    "customerOrderError",
                    "Chưa xác nhận được kết quả hủy. "
                    + "Vui lòng tải lại đơn hàng và thử lại."
            );
        }

        // POST - REDIRECT - GET.

        redirectOrderDetail(
                request,
                response,
                id
        );
    }

    // =====================================================
    // 5. CHECK CUSTOMER AUTHORIZATION
    // =====================================================

    private User customer(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session
                = request.getSession(false);

        Object value = session == null
                ? null
                : session.getAttribute("loggedInUser");

        if (!(value instanceof User)) {

            request.getSession().setAttribute(
                    "redirectUrl",
                    request.getContextPath()
                    + "/my-orders"
            );

            response.sendRedirect(
                    request.getContextPath()
                    + "/login"
            );

            return null;
        }

        User user = (User) value;

        if (!user.isActive()
                || !user.isCustomer()
                || user.getCustomerId() == null
                || user.getCustomerId() <= 0) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Customer được truy cập đơn hàng."
            );

            return null;
        }

        return user;
    }

    // =====================================================
    // 6. GENERATE CSRF TOKEN
    // =====================================================

    private void ensureOrderToken(
            HttpSession session) {

        synchronized (session) {

            if (!(session.getAttribute(
                    "customerOrderToken")
                    instanceof String)) {

                session.setAttribute(
                        "customerOrderToken",
                        UUID.randomUUID().toString()
                );
            }
        }
    }

    // =====================================================
    // 7. LOAD RETURN SUCCESS MESSAGE
    // =====================================================

    private void loadReturnSuccessMessage(
            HttpServletRequest request,
            int orderId) {

        HttpSession session =
                request.getSession(false);

        if (session == null) {
            return;
        }

        Object message = session.getAttribute(
                "returnSuccessMessage"
        );

        Object successOrderId = session.getAttribute(
                "returnSuccessOrderId"
        );

        if (message instanceof String
                && successOrderId instanceof Integer
                && ((Integer) successOrderId)
                        .intValue() == orderId) {

            request.setAttribute(
                    "returnSuccessMessage",
                    message
            );

            session.removeAttribute(
                    "returnSuccessMessage"
            );

            session.removeAttribute(
                    "returnSuccessOrderId"
            );
        }
    }

    // =====================================================
    // 8. REDIRECT ORDER DETAIL
    // =====================================================

    private void redirectOrderDetail(
            HttpServletRequest request,
            HttpServletResponse response,
            int orderId)
            throws IOException {

        response.setStatus(
                HttpServletResponse.SC_SEE_OTHER
        );

        response.setHeader(
                "Location",
                response.encodeRedirectURL(
                        request.getContextPath()
                        + "/my-orders/detail?id="
                        + orderId
                )
        );
    }

    // =====================================================
    // 9. PARSE POSITIVE ID
    // =====================================================

    private int positiveId(String value) {

        try {

            int id = Integer.parseInt(value);

            return id > 0 ? id : -1;

        } catch (NumberFormatException ex) {

            return -1;
        }
    }
}