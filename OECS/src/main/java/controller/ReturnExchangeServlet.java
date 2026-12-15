package controller;

import com.google.gson.Gson;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Arrays;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import model.Customer;
import service.ReturnExchangeService;

@WebServlet(
        name = "ReturnExchangeServlet",
        urlPatterns = {"/return-exchange"}
)
public class ReturnExchangeServlet extends HttpServlet {

    private static final String RETURN_JSP
            = "/WEB-INF/customer-orders/return-exchange.jsp";

    private static final String LIST_JSP = "/WEB-INF/customer-orders/return-list.jsp";
    private static final String DETAIL_JSP = "/WEB-INF/customer-orders/return-detail.jsp";

    private static final Map<String, String> RETURN_LABELS = Map.ofEntries(
            Map.entry("PENDING", "Chờ duyệt"),
            Map.entry("APPROVED", "Đã chấp nhận"),
            Map.entry("ACCEPTED", "Đã chấp nhận"),
            Map.entry("REJECTED", "Đã từ chối"),
            Map.entry("WAITING_CUSTOMER_SHIP", "Chờ gửi hàng"),
            Map.entry("RECEIVED_PENDING_QC", "Đã nhận hàng, chờ kiểm tra"),
            Map.entry("PENDING_INSPECTION", "Đã nhận hàng, chờ kiểm tra"),
            Map.entry("QC_FAILED", "Không đạt điều kiện trả"),
            Map.entry("INSPECTION_REJECTED", "Không đạt điều kiện trả"),
            Map.entry("REFUND_PENDING", "Chờ hoàn tiền"),
            Map.entry("REFUND_DONE", "Đã hoàn tiền"),
            Map.entry("REFUND_FAILED", "Hoàn tiền thất bại"));

    private final ReturnExchangeService returnExchangeService
            = new ReturnExchangeService();

    // =====================================================
    // 1. HIỂN THỊ BIỂU MẪU TRẢ HÀNG
    // =====================================================

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Customer user = authorizeCustomer(request, response);

        if (user == null) {
            return;
        }

        String view = request.getParameter("view");
        if ("refundPreview".equals(view)) {
            showRefundPreview(request, response, user.getAccountId());
            return;
        }
        if ("list".equals(view) || "detail".equals(view)) {
            showCustomerRequests(request, response, user.getAccountId(), view);
            return;
        }
        if (view != null && !"create".equals(view)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        ensureCsrfToken(request.getSession());

        int orderId = parsePositiveInt(
                request.getParameter("orderId"));

        if (orderId <= 0) {
            redirectOrders(request, response);
            return;
        }

        try {

            loadFormData(
                    request,
                    orderId,
                    user.getAccountId()
            );

            request.getRequestDispatcher(RETURN_JSP)
                    .forward(request, response);

        } catch (IllegalArgumentException ex) {

            redirectWithMessage(
                    request, response, ex.getMessage());

        } catch (SQLException ex) {

            throw new ServletException(
                    "Không thể tải biểu mẫu trả hàng.", ex);
        }
    }

    // GET only: estimate, never creates a request or refund.
    private void showRefundPreview(HttpServletRequest request, HttpServletResponse response,
            int accountId) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        Gson gson = new Gson();
        try {
            Map<String, Object> result = returnExchangeService.previewRefund(
                    parsePositiveInt(request.getParameter("orderId")), accountId,
                    request.getParameterValues("orderItemId"));
            response.getWriter().write(gson.toJson(result));
        } catch (IllegalArgumentException ex) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(gson.toJson(Map.of("error", ex.getMessage())));
        } catch (SQLException ex) {
            getServletContext().log("Cannot calculate refund preview", ex);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write(gson.toJson(Map.of("error", "Chưa tính được tiền hoàn. Vui lòng thử lại.")));
        }
    }

    // UC-13.2 / UC-13.3: Read-only customer return pages.
    private void showCustomerRequests(HttpServletRequest request,
            HttpServletResponse response, int accountId, String view)
            throws ServletException, IOException {
        request.setAttribute("returnLabels", RETURN_LABELS);
        try {
            if ("detail".equals(view)) {
                int requestId = parsePositiveInt(request.getParameter("id"));
                Map<String, Object> item = returnExchangeService
                        .getCustomerRequestDetail(requestId, accountId);
                if (item == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND,
                            "Không tìm thấy yêu cầu trả hàng.");
                    return;
                }
                request.setAttribute("returnRequest", item);
                request.getRequestDispatcher(DETAIL_JSP).forward(request, response);
            } else {
                request.setAttribute("returnRequests",
                        returnExchangeService.getCustomerRequests(accountId));
                request.getRequestDispatcher(LIST_JSP).forward(request, response);
            }
        } catch (SQLException ex) {
            throw new ServletException("Không thể tải yêu cầu trả hàng.", ex);
        }
    }

    // =====================================================
    // 2. CUSTOMER GỬI YÊU CẦU TRẢ HÀNG
    // =====================================================

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        Customer user = authorizeCustomer(request, response);

        if (user == null) {
            return;
        }

        String view = request.getParameter("view");
        if (view != null && !"create".equals(view)) {
            response.setHeader("Allow", "GET, HEAD");
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }

        // Kiểm tra CSRF token.

        if (!validCsrfToken(request)) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Phiên làm việc không hợp lệ. "
                    + "Vui lòng tải lại trang."
            );

            return;
        }

        int orderId = parsePositiveInt(
                request.getParameter("orderId"));

        if (orderId <= 0) {
            redirectOrders(request, response);
            return;
        }

        // Hệ thống chỉ hỗ trợ RETURN.

        final String requestType = "RETURN";

        String reason = request.getParameter("reason");

        String[] selectedItems
                = request.getParameterValues("orderItemId");

        List<Map<String, Integer>> items
                = new ArrayList<>();

        try {

            // Kiểm tra lý do trả hàng.

            if (reason == null || reason.trim().isEmpty()) {

                throw new IllegalArgumentException(
                        "Vui lòng nhập lý do trả hàng.");
            }

            reason = reason.trim();

            if (reason.length() > 1000) {

                throw new IllegalArgumentException(
                        "Lý do trả hàng không được vượt quá "
                        + "1000 ký tự.");
            }

            // BR-47: chấp nhận nhiều SKU; DAO kiểm tra giới hạn.
            if (selectedItems == null || selectedItems.length == 0) {
                throw new IllegalArgumentException(
                        "Vui lòng chọn ít nhất một sản phẩm muốn trả.");
            }

            // Mỗi dòng ORDER_PRODUCT đã gán SKU đại diện cho một đơn vị.

            for (String selectedItem : selectedItems) {

                int orderItemId = parsePositiveInt(
                        selectedItem);

                if (orderItemId <= 0) {

                    throw new IllegalArgumentException(
                            "Sản phẩm được chọn không hợp lệ.");
                }

                // Không tin số lượng gửi từ trình duyệt.
                int quantity = 1;

                Map<String, Integer> item
                        = new HashMap<>();

                item.put("orderItemId", orderItemId);
                item.put("quantity", quantity);

                items.add(item);
            }

            // Service và DAO kiểm tra quyền sở hữu,
            // thời hạn trả hàng và số lượng đã mua.

            int requestId
                    = returnExchangeService.createRequest(
                            orderId,
                            user.getAccountId(),
                            requestType,
                            reason,
                            items
                    );

            if (requestId <= 0) {

                throw new SQLException(
                        "Không tạo được yêu cầu trả hàng.");
            }

            // Lưu thông báo thành công vào Session.

            HttpSession session = request.getSession();

            session.setAttribute(
                    "returnSuccessMessage",
                    "Gửi yêu cầu trả hàng #"
                    + requestId
                    + " thành công! "
                    + "Cửa hàng sẽ xem xét và liên hệ "
                    + "với bạn để hướng dẫn xử lý."
            );

            session.setAttribute(
                    "returnSuccessOrderId",
                    orderId
            );

            // Quay lại chi tiết đơn hàng.

            response.sendRedirect(
                    request.getContextPath()
                    + "/my-orders/detail?id="
                    + orderId
            );

        } catch (IllegalArgumentException ex) {

            showFormError(
                    request,
                    response,
                    orderId,
                    user.getAccountId(),
                    ex.getMessage()
            );

        } catch (SQLException ex) {

            throw new ServletException(
                    "Không thể tạo yêu cầu trả hàng.", ex);
        }
    }

    // =====================================================
    // 3. TẢI DỮ LIỆU CHO FORM RETURN
    // =====================================================

    private void loadFormData(
            HttpServletRequest request,
            int orderId,
            int accountId)
            throws SQLException {

        if (!returnExchangeService.canRequest(
                orderId, accountId)) {

            throw new IllegalArgumentException(
                    "Đơn hàng chưa giao thành công, "
                    + "đã quá hạn 7 ngày hoặc "
                    + "không đủ điều kiện trả hàng."
            );
        }

        List<Map<String, Object>> orderItems
                = returnExchangeService.getOrderItems(
                        orderId,
                        accountId
                );

        if (orderItems == null || orderItems.isEmpty()) {

            throw new IllegalArgumentException(
                    "Không tìm thấy sản phẩm có thể trả.");
        }

        request.setAttribute("orderId", orderId);
        request.setAttribute("orderItems", orderItems);
        // Group eligible physical devices for display only. Each checkbox
        // still submits its original ORDER_PRODUCT identifier.
        Map<List<Object>, List<Map<String, Object>>> groups = new LinkedHashMap<>();
        for (Map<String, Object> item : orderItems) {
            BigDecimal price = (BigDecimal) item.get("price");
            List<Object> key = Arrays.asList(item.get("variantId"),
                    item.get("productName"), price.stripTrailingZeros());
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(item);
        }
        List<Map<String, Object>> returnGroups = new ArrayList<>();
        for (List<Map<String, Object>> devices : groups.values()) {
            Map<String, Object> group = new LinkedHashMap<>(devices.get(0));
            group.put("devices", devices);
            group.put("eligibleCount", devices.size());
            returnGroups.add(group);
        }
        request.setAttribute("returnGroups", returnGroups);
        request.setAttribute("totalOrderSkuCount",
                orderItems.get(0).get("totalOrderSkuCount"));
    }

    // =====================================================
    // 4. HIỂN THỊ LỖI TRÊN FORM
    // =====================================================

    private void showFormError(
            HttpServletRequest request,
            HttpServletResponse response,
            int orderId,
            int accountId,
            String message)
            throws ServletException, IOException {

        try {

            loadFormData(
                    request,
                    orderId,
                    accountId
            );

            request.setAttribute(
                    "errorMessage",
                    message
            );

            request.setAttribute(
                    "reason",
                    request.getParameter("reason")
            );

            request.getRequestDispatcher(RETURN_JSP)
                    .forward(request, response);

        } catch (IllegalArgumentException ex) {

            redirectWithMessage(
                    request,
                    response,
                    ex.getMessage()
            );

        } catch (SQLException ex) {

            throw new ServletException(
                    "Không thể tải lại biểu mẫu trả hàng.", ex);
        }
    }

    // =====================================================
    // 5. KIỂM TRA QUYỀN CUSTOMER
    // =====================================================

    private Customer authorizeCustomer(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        Customer user = getLoggedInUser(request);

        if (user == null) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return null;
        }

        if (!user.isActive()
                || user.getCustomerId() <= 0) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Customer được phép yêu cầu trả hàng."
            );

            return null;
        }

        return user;
    }

    // =====================================================
    // 6. LẤY CUSTOMER ĐÃ ĐĂNG NHẬP
    // =====================================================

    private Customer getLoggedInUser(
            HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return null;
        }

        Object loggedInUser
                = session.getAttribute("loggedInUser");

        return loggedInUser instanceof Customer
                ? (Customer) loggedInUser
                : null;
    }

    // =====================================================
    // 7. TẠO CSRF TOKEN
    // =====================================================

    private void ensureCsrfToken(HttpSession session) {

        synchronized (session) {

            if (!(session.getAttribute(
                    "returnCsrfToken") instanceof String)) {

                session.setAttribute(
                        "returnCsrfToken",
                        UUID.randomUUID().toString()
                );
            }
        }
    }

    // =====================================================
    // 8. KIỂM TRA CSRF TOKEN
    // =====================================================

    private boolean validCsrfToken(
            HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return false;
        }

        Object expected
                = session.getAttribute("returnCsrfToken");

        String actual
                = request.getParameter("csrfToken");

        return expected instanceof String
                && expected.equals(actual);
    }

    // =====================================================
    // 9. KIỂM TRA SỐ NGUYÊN DƯƠNG
    // =====================================================

    private int parsePositiveInt(String value) {

        if (value == null) {
            return -1;
        }

        try {

            int number = Integer.parseInt(value.trim());

            return number > 0 ? number : -1;

        } catch (NumberFormatException ex) {

            return -1;
        }
    }

    // =====================================================
    // 10. REDIRECT
    // =====================================================

    private void redirectOrders(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        response.sendRedirect(
                request.getContextPath() + "/my-orders"
        );
    }

    private void redirectWithMessage(
            HttpServletRequest request,
            HttpServletResponse response,
            String message)
            throws IOException {

        response.sendRedirect(
                request.getContextPath()
                + "/my-orders?message="
                + URLEncoder.encode(
                        message == null ? "" : message,
                        StandardCharsets.UTF_8
                )
        );
    }
}
