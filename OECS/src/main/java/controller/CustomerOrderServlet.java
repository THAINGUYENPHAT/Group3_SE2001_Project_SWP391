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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

import model.Customer;
import model.Order;

import service.OrderService;
import service.OrderStatusPolicy;
import service.OrderWorkflowService;

@WebServlet(name = "CustomerOrderServlet", urlPatterns = {
    "/my-orders",
    "/my-orders/detail",
    "/my-orders/cancel"
})
public class CustomerOrderServlet extends HttpServlet {

    private static final Logger LOGGER =
            Logger.getLogger(CustomerOrderServlet.class.getName());

    private static final int PAGE_SIZE = 10;

    private static final String TOKEN = "customerOrderToken";

    private final OrderDAO orders = new OrderDAO();

    private final OrderService service = new OrderService();

    private final OrderWorkflowService orderWorkflow =
            new OrderWorkflowService();

    private final ReturnExchangeDAO returnExchangeDAO =
            new ReturnExchangeDAO();

    /**
     * UC-08.2 and UC-08.3 (BR-02) use the authenticated account for both the order list and the
     * order detail view.
     */
    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Customer user = (Customer) request.getAttribute("authenticatedCustomer");

        int accountId = user.getAccountId();

        request.setAttribute(
                "statusLabels",
                OrderService.statusLabels()
        );

        try {
            switch (request.getServletPath()) {

                case "/my-orders":
                    showOrderList(request, response, accountId);
                    break;

                case "/my-orders/detail":
                    showOrderDetail(request, response, accountId);
                    break;

                case "/my-orders/cancel":
                    response.setHeader("Allow", "POST");
                    response.sendError(
                            HttpServletResponse.SC_METHOD_NOT_ALLOWED
                    );
                    break;

                default:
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

    /**
     * UC-08.2 (BR-02) uses the same search criteria for tab counts and the page of ten orders
     * owned by this customer.
     */
    private void showOrderList(HttpServletRequest request,
            HttpServletResponse response, int accountId)
            throws SQLException, ServletException, IOException {

        Map<String, String> tabs = OrderService.purchaseTabs();

        String tab = request.getParameter("status");

        tab = tab == null
                ? "ALL"
                : tab.trim().toUpperCase(Locale.ROOT);

        if (!tabs.containsKey(tab)) {
            tab = "ALL";
        }

        String query = request.getParameter("q");

        query = query == null ? "" : query.trim();

        if (query.length() > 100) {
            query = query.substring(0, 100);
        }

        Map<String, Long> counts = OrderService.purchaseTabCounts(
                orders.countPurchasesByStatus(accountId, query)
        );

        long total = counts.getOrDefault(tab, 0L);

        long pageCount = Math.max(
                1L,
                (total + PAGE_SIZE - 1) / PAGE_SIZE
        );

        int requestedPage = positiveId(
                request.getParameter("page")
        );

        long page = Math.min(
                pageCount,
                Math.max(1, requestedPage)
        );

        long offset = (page - 1) * PAGE_SIZE;

        List<Order> list = orders.findPurchasePage(
                accountId,
                query,
                OrderService.statusesForTab(tab),
                offset,
                PAGE_SIZE
        );

        List<Integer> ids = new ArrayList<>();

        for (Order order : list) {

            order.setOrderStatus(
                    OrderStatusPolicy.statusKey(
                            order.getOrderStatus()
                    )
            );

            ids.add(order.getOrderId());
        }

        request.setAttribute("tabs", tabs);
        request.setAttribute("tabCounts", counts);
        request.setAttribute("activeTab", tab);
        request.setAttribute("query", query);
        request.setAttribute("currentPage", page);
        request.setAttribute("pageCount", pageCount);
        request.setAttribute("resultCount", total);
        request.setAttribute("orders", list);

        request.setAttribute(
                "orderItems",
                orders.findItemsForOrders(accountId, ids)
        );

        request.getRequestDispatcher(
                "/WEB-INF/customer-orders/list.jsp"
        ).forward(request, response);
    }

    /**
     * UC-08.3 EX-01 (BR-02) returns HTTP 400 for an invalid ID and HTTP 404 for both missing and
     * unowned orders.
     */
    private void showOrderDetail(HttpServletRequest request,
            HttpServletResponse response, int accountId)
            throws SQLException, ServletException, IOException {

        int orderId = positiveId(request.getParameter("id"));

        if (orderId < 1) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã đơn hàng không hợp lệ.");
        } else {
            Order order = orders.findByIdAndUser(orderId, accountId);
            if (order == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy đơn hàng.");
            } else {
                renderOrderDetail(request, response, order, accountId);
            }
        }
    }

    /**
     * UC-08.3 builds the tracking timeline from chronological events and displays a separate copy
     * of the history with the newest event first.
     */
    private void renderOrderDetail(HttpServletRequest request, HttpServletResponse response,
            Order order, int accountId) throws SQLException, ServletException, IOException {
        int orderId = order.getOrderId();
        order.setOrderStatus(OrderStatusPolicy.statusKey(order.getOrderStatus()));
        request.setAttribute("order", order);
        if ("SHIPPING".equals(order.getOrderStatus()))
            request.setAttribute("delivery", new dao.DeliveryDAO().latest(false, orderId));
        request.setAttribute("items", orders.findItems(orderId, accountId));
        List<Map<String, Object>> history = service.findHistory(orderId, accountId);
        request.setAttribute("trackingSteps", OrderService.trackingSteps(order, history));

        List<Map<String, Object>> displayHistory = new ArrayList<>(history);
        Collections.reverse(displayHistory);
        request.setAttribute("history", displayHistory);
        setCancelOptions(request, order);
        loadReturnRequests(request, orderId, accountId);
        request.getRequestDispatcher("/WEB-INF/customer-orders/detail.jsp").forward(request, response);
    }

    /**
     * UC-08.3 (BR-16) applies the cancellation policy used at submission and hides the
     * action while a request awaits review.
     */
    private void setCancelOptions(
            HttpServletRequest request, Order order) {

        boolean enabled =
                OrderWorkflowService.isWorkflowEnabled();

        boolean eligible =
                OrderWorkflowService.canCustomerCancel(
                        order.getOrderStatus(), order.getPaymentMethod(),
                        order.getPaymentStatus(), order.getTotalAmount()
                );

        boolean pending =
                "PENDING".equals(order.getCancelRequestStatus());

        boolean paidOnline =
                OrderWorkflowService.isPaidOnline(
                        order.getPaymentMethod(),
                        order.getPaymentStatus(),
                        order.getTotalAmount()
                );

        boolean canCancel =
                enabled && eligible && !pending;

        if (canCancel) {
            ensureOrderToken(request.getSession());
        }

        request.setAttribute("orderWorkflowEnabled", enabled);

        request.setAttribute("canCancelOrder", canCancel);

        request.setAttribute("needsReview",
                OrderWorkflowService.requiresCancellationReview(
                        order.getOrderStatus(), order.getPaymentMethod(),
                        order.getPaymentStatus(), order.getTotalAmount()));
        request.setAttribute("paidOnline", paidOnline);

    }

    /**
     * UC-08.3 loads return eligibility and matches return records to individual
     * order lines so identical variants remain distinguishable.
     */
    private void loadReturnRequests(
            HttpServletRequest request, int orderId, int accountId)
            throws SQLException {

        boolean canRequest =
                returnExchangeDAO.canRequest(orderId, accountId);

        List<Map<String, Object>> returns =
                returnExchangeDAO.getRequestsByOrder(
                        orderId,
                        accountId
                );

        request.setAttribute(
                "canRequestReturnExchange",
                canRequest
        );

        request.setAttribute(
                "returnExchangeRequests",
                returns
        );

        // Match each return line to the original order line, not the variant.
        Map<Integer, Map<String, Object>> returnByOrderItemId = new HashMap<>();
        for (Map<String, Object> returnRequest : returns) {
            Object lines = returnRequest.get("items");
            if (!(lines instanceof List<?>)) continue;
            for (Object row : (List<?>) lines) {
                if (!(row instanceof Map<?, ?>)) continue;
                @SuppressWarnings("unchecked")
                Map<String, Object> line = (Map<String, Object>) row;
                Object id = line.get("orderItemId");
                if (id instanceof Number && ((Number) id).intValue() > 0) {
                    returnByOrderItemId.putIfAbsent(((Number) id).intValue(), line);
                }
            }
        }
        request.setAttribute("returnByOrderItemId", returnByOrderItemId);

        request.setAttribute(
                "latestReturnExchangeRequest",
                returns.isEmpty() ? null : returns.get(0)
        );

        HttpSession session = request.getSession();

        Object message =
                session.getAttribute("returnSuccessMessage");

        if (message instanceof String
                && Integer.valueOf(orderId).equals(
                        session.getAttribute("returnSuccessOrderId"))) {

            request.setAttribute(
                    "returnSuccessMessage",
                    message
            );

            session.removeAttribute("returnSuccessMessage");
            session.removeAttribute("returnSuccessOrderId");
        }
    }

    /**
     * UC-08.4 validates the cancellation endpoint, session token and order ID before the service
     * checks ownership and locks the order.
     */
    @Override
    protected void doPost(HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        request.setCharacterEncoding("UTF-8");

        response.setHeader("Cache-Control", "no-store");

        if (!"/my-orders/cancel".equals(request.getServletPath())) {
            response.setHeader("Allow", "GET, HEAD");
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        } else {
            HttpSession session = request.getSession();
            Object expected = session.getAttribute(TOKEN);
            int orderId = positiveId(request.getParameter("id"));
            if (!(expected instanceof String) || !expected.equals(request.getParameter("csrfToken"))) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Yêu cầu không hợp lệ. Vui lòng tải lại trang.");
            } else if (orderId < 1) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã đơn hàng không hợp lệ.");
            } else {
                cancelOrder(request, response, session, orderId);
            }
        }
    }

    /**
     * UC-08.4 passes the status shown on the form to the service. Redirect to the latest
     * details after a stale request and return HTTP 404 for an unowned order.
     */
    private void cancelOrder(HttpServletRequest request, HttpServletResponse response,
            HttpSession session, int orderId) throws IOException {
        Customer user = (Customer) request.getAttribute("authenticatedCustomer");
        session.removeAttribute("customerOrderMessage");
        session.removeAttribute("customerOrderError");
        boolean found = true;
        try {
            String result = orderWorkflow.customerCancel(user.getAccountId(), orderId,
                    request.getParameter("reason"), request.getParameter("expectedStatus"));
            session.setAttribute("customerOrderMessage", cancellationMessage(result));
        } catch (OrderNotFoundException ex) {
            found = false;
        } catch (IllegalArgumentException | IllegalStateException ex) {
            session.setAttribute("customerOrderError", ex.getMessage());
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot cancel customer order", ex);
            session.setAttribute("customerOrderError",
                    "Chưa xác nhận được kết quả hủy. Vui lòng kiểm tra lại đơn hàng.");
        }

        if (found) {
            String url = request.getContextPath() + "/my-orders/detail?id=" + orderId;
            response.setStatus(HttpServletResponse.SC_SEE_OTHER);
            response.setHeader("Location", response.encodeRedirectURL(url));
        } else {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy đơn hàng.");
        }
    }

    private String cancellationMessage(String result) {

        if ("CANCELLED".equals(result)) {
            return "Đã hủy đơn hàng thành công.";
        }

        if ("REQUESTED".equals(result)) {
            return "Yêu cầu hủy đang chờ nhân viên duyệt.";
        }

        if ("UNCHANGED".equals(result)) {
            return "Đơn hàng đã được hủy trước đó.";
        }

        throw new IllegalStateException(
                "Chưa xác định được kết quả hủy. "
                + "Vui lòng kiểm tra lại."
        );
    }

    private void ensureOrderToken(HttpSession session) {

        synchronized (session) {

            if (!(session.getAttribute(TOKEN) instanceof String)) {

                session.setAttribute(
                        TOKEN,
                        UUID.randomUUID().toString()
                );
            }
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
