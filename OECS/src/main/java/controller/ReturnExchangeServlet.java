package controller;

import com.google.gson.Gson;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import model.Customer;
import service.ReturnExchangeService;

@WebServlet(name = "ReturnExchangeServlet", urlPatterns = {"/return-exchange"})
public class ReturnExchangeServlet extends HttpServlet {

    private static final String RETURN_JSP = "/WEB-INF/customer-orders/return-exchange.jsp";
    private static final String LIST_JSP = "/WEB-INF/customer-orders/return-list.jsp";
    private static final String DETAIL_JSP = "/WEB-INF/customer-orders/return-detail.jsp";

    private static final Map<String, String> RETURN_LABELS = Map.ofEntries(
            Map.entry("CANCELLED", "Đã hủy yêu cầu"),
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

    private final ReturnExchangeService returnExchangeService = new ReturnExchangeService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Customer user = authorizeCustomer(request, response);

        if (user != null) {
            String view = request.getParameter("view");

            if ("refundPreview".equals(view)) {
                showRefundPreview(request, response, user.getAccountId());
            } else if ("list".equals(view) || "detail".equals(view)) {
                ensureCsrfToken(request.getSession());
                showCustomerRequests(request, response, user.getAccountId(), view);
            } else if (view != null && !"create".equals(view)) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
            } else {
                ensureCsrfToken(request.getSession());
                int orderId = parsePositiveInt(request.getParameter("orderId"));

                if (orderId <= 0) {
                    redirectOrders(request, response);
                } else {
                    try {
                        loadFormData(request, orderId, user.getAccountId());
                        request.getRequestDispatcher(RETURN_JSP).forward(request, response);
                    } catch (IllegalArgumentException ex) {
                        redirectWithMessage(request, response, ex.getMessage());
                    } catch (SQLException ex) {
                        throw new ServletException("Không thể tải biểu mẫu trả hàng.", ex);
                    }
                }
            }
        }
    }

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

    private void showCustomerRequests(HttpServletRequest request, HttpServletResponse response,
            int accountId, String view) throws ServletException, IOException {

        request.setAttribute("returnLabels", RETURN_LABELS);

        try {
            if ("detail".equals(view)) {
                int requestId = parsePositiveInt(request.getParameter("id"));
                Map<String, Object> item = returnExchangeService.getCustomerRequestDetail(requestId, accountId);

                if (item == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy yêu cầu trả hàng.");
                } else {
                    @SuppressWarnings("unchecked")
                    List<Map<String,Object>> lines = (List<Map<String,Object>>) item.get("items");
                    if (lines != null) {
                        dao.DeliveryDAO delivery = new dao.DeliveryDAO();
                        for (Map<String,Object> line : lines) {
                            if ("QC_FAILED".equals(line.get("itemStatus")))
                                line.put("delivery", delivery.latest(true, ((Number) line.get("requestProductId")).intValue()));
                        }
                    }
                    request.setAttribute("returnRequest", item);
                    request.getRequestDispatcher(DETAIL_JSP).forward(request, response);
                }
            } else {
                request.setAttribute("returnRequests", returnExchangeService.getCustomerRequests(accountId));
                request.getRequestDispatcher(LIST_JSP).forward(request, response);
            }
        } catch (SQLException ex) {
            throw new ServletException("Không thể tải yêu cầu trả hàng.", ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        Customer user = authorizeCustomer(request, response);

        if (user != null) {
            String view = request.getParameter("view");

            boolean cancel = "cancel".equals(request.getParameter("action"));
            if (!cancel && view != null && !"create".equals(view)) {
                response.setHeader("Allow", "GET, HEAD");
                response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            } else if (!validCsrfToken(request)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN,
                        "Phiên làm việc không hợp lệ. Vui lòng tải lại trang.");
            } else if (cancel) {
                int requestId = parsePositiveInt(request.getParameter("requestId"));
                if (requestId <= 0) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                } else {
                    try {
                        if (!returnExchangeService.cancelRequest(requestId, user.getAccountId())) {
                            response.sendError(HttpServletResponse.SC_CONFLICT,
                                    "Không tìm thấy yêu cầu hoặc yêu cầu không còn chờ duyệt.");
                        } else {
                            response.sendRedirect(request.getContextPath()
                                    + "/return-exchange?view=detail&id=" + requestId + "&cancelled=1");
                        }
                    } catch (SQLException ex) {
                        throw new ServletException("Không thể hủy yêu cầu trả hàng.", ex);
                    }
                }
            } else {
                int orderId = parsePositiveInt(request.getParameter("orderId"));

                if (orderId <= 0) {
                    redirectOrders(request, response);
                } else {
                    final String requestType = "RETURN";
                    String reason = request.getParameter("reason");
                    String[] selectedItems = request.getParameterValues("orderItemId");
                    List<Map<String, Integer>> items = new ArrayList<>();

                    try {
                        if (reason == null || reason.trim().isEmpty()) {
                            throw new IllegalArgumentException("Vui lòng nhập lý do trả hàng.");
                        }

                        reason = reason.trim();

                        if (reason.length() > 1000) {
                            throw new IllegalArgumentException("Lý do trả hàng không được vượt quá 1000 ký tự.");
                        }

                        if (selectedItems == null || selectedItems.length == 0) {
                            throw new IllegalArgumentException("Vui lòng chọn ít nhất một sản phẩm muốn trả.");
                        }

                        for (String selectedItem : selectedItems) {
                            int orderItemId = parsePositiveInt(selectedItem);

                            if (orderItemId <= 0) {
                                throw new IllegalArgumentException("Sản phẩm được chọn không hợp lệ.");
                            }

                            int quantity = 1;
                            Map<String, Integer> item = new HashMap<>();
                            item.put("orderItemId", orderItemId);
                            item.put("quantity", quantity);
                            items.add(item);
                        }

                        int requestId = returnExchangeService.createRequest(orderId, user.getAccountId(),
                                requestType, reason, items);

                        if (requestId <= 0) {
                            throw new SQLException("Không tạo được yêu cầu trả hàng.");
                        }

                        HttpSession session = request.getSession();
                        session.setAttribute("returnSuccessMessage", "Gửi yêu cầu trả hàng #"
                                + requestId + " thành công! Cửa hàng sẽ xem xét và liên hệ "
                                + "với bạn để hướng dẫn xử lý.");
                        session.setAttribute("returnSuccessOrderId", orderId);

                        response.sendRedirect(request.getContextPath() + "/my-orders/detail?id=" + orderId);
                    } catch (IllegalArgumentException ex) {
                        showFormError(request, response, orderId, user.getAccountId(), ex.getMessage());
                    } catch (SQLException ex) {
                        throw new ServletException("Không thể tạo yêu cầu trả hàng.", ex);
                    }
                }
            }
        }
    }

    private void loadFormData(HttpServletRequest request, int orderId, int accountId)
            throws SQLException {

        if (!returnExchangeService.canRequest(orderId, accountId)) {
            throw new IllegalArgumentException("Đơn hàng chưa giao thành công, "
                    + "đã quá hạn 7 ngày hoặc không đủ điều kiện trả hàng.");
        }

        List<Map<String, Object>> orderItems = returnExchangeService.getOrderItems(orderId, accountId);

        if (orderItems == null || orderItems.isEmpty()) {
            throw new IllegalArgumentException("Không tìm thấy sản phẩm có thể trả.");
        }

        request.setAttribute("orderId", orderId);
        request.setAttribute("orderItems", orderItems);

        Map<List<Object>, List<Map<String, Object>>> groups = new LinkedHashMap<>();
        for (Map<String, Object> item : orderItems) {
            BigDecimal price = (BigDecimal) item.get("price");
            List<Object> key = Arrays.asList(item.get("variantId"), item.get("productName"), price.stripTrailingZeros());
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
        request.setAttribute("totalOrderSkuCount", orderItems.get(0).get("totalOrderSkuCount"));
    }

    private void showFormError(HttpServletRequest request, HttpServletResponse response,
            int orderId, int accountId, String message) throws ServletException, IOException {

        try {
            loadFormData(request, orderId, accountId);
            request.setAttribute("errorMessage", message);
            request.setAttribute("reason", request.getParameter("reason"));
            request.getRequestDispatcher(RETURN_JSP).forward(request, response);
        } catch (IllegalArgumentException ex) {
            redirectWithMessage(request, response, ex.getMessage());
        } catch (SQLException ex) {
            throw new ServletException("Không thể tải lại biểu mẫu trả hàng.", ex);
        }
    }

    private Customer authorizeCustomer(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        Customer user = getLoggedInUser(request);

        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/login");
        } else if (!user.isActive() || user.getCustomerId() <= 0) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Customer được phép yêu cầu trả hàng.");
            user = null;
        }

        return user;
    }

    private Customer getLoggedInUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object loggedInUser = session == null ? null : session.getAttribute("loggedInUser");

        return loggedInUser instanceof Customer ? (Customer) loggedInUser : null;
    }

    private void ensureCsrfToken(HttpSession session) {
        synchronized (session) {
            if (!(session.getAttribute("returnCsrfToken") instanceof String)) {
                session.setAttribute("returnCsrfToken", UUID.randomUUID().toString());
            }
        }
    }

    private boolean validCsrfToken(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        boolean valid = false;

        if (session != null) {
            Object expected = session.getAttribute("returnCsrfToken");
            String actual = request.getParameter("csrfToken");
            valid = expected instanceof String && expected.equals(actual);
        }

        return valid;
    }

    private int parsePositiveInt(String value) {
        int number = -1;

        if (value != null) {
            try {
                number = Integer.parseInt(value.trim());
                if (number <= 0) {
                    number = -1;
                }
            } catch (NumberFormatException ex) {
                number = -1;
            }
        }

        return number;
    }

    private void redirectOrders(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.sendRedirect(request.getContextPath() + "/my-orders");
    }

    private void redirectWithMessage(HttpServletRequest request, HttpServletResponse response, String message)
            throws IOException {
        response.sendRedirect(request.getContextPath() + "/my-orders?message="
                + URLEncoder.encode(message == null ? "" : message, StandardCharsets.UTF_8));
    }
}
