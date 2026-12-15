package controller;

import dao.CartDAO;
import model.CartItem;
import model.Account;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Customer;

@WebServlet(
        name = "CartServlet",
        urlPatterns = {"/cart"}
)
public class CartServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(CartServlet.class.getName());

    private final CartDAO cartDAO = new CartDAO();

    // =========================================
    // 1. DO GET
    // =========================================
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Customer user = authorize(request, response);

        if (user == null) {
            return;
        }

        showCart(request, response, user);
    }

    // =========================================
    // 2. DO POST
    // =========================================
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        Customer user = authorize(request, response);

        if (user == null) {
            return;
        }

        HttpSession session = request.getSession(false);

        if (session == null) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return;
        }

        Object expected = session.getAttribute("cartCsrfToken");

        String actualToken = request.getParameter("csrfToken");

        if (!(expected instanceof String)
                || !validToken((String) expected, actualToken)) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "CSRF token không hợp lệ."
            );

            return;
        }

        int customerId = user.getCustomerId();

        String action = request.getParameter("action");

        if ("update".equals(action)
                && "XMLHttpRequest".equals(request.getHeader("X-Requested-With"))) {
            updateQuantityAjax(request, response, session, customerId);
            return;
        }

        session.removeAttribute("successMessage");
        session.removeAttribute("errorMessage");

        try {

            boolean success;

            switch (action == null ? "" : action) {

                // Thêm sản phẩm.
                case "add":

                    success = addItem(request, customerId);

                    if (success) {

                        session.removeAttribute(
                                "checkoutSelectedItemIds"
                        );

                        invalidateCheckout(session);

                        session.setAttribute(
                                "successMessage",
                                "Đã thêm sản phẩm vào giỏ hàng."
                        );

                    } else {

                        session.setAttribute(
                                "errorMessage",
                                "Không thể thêm sản phẩm. "
                                + "Vui lòng kiểm tra tồn kho."
                        );
                    }

                    break;

                // Cập nhật số lượng.
                case "update":

                    success = updateItem(request, customerId);

                    if (success) {
                        invalidateCheckout(session);
                    }

                    session.setAttribute(
                            success
                                    ? "successMessage"
                                    : "errorMessage",
                            success
                                    ? "Đã cập nhật số lượng."
                                    : "Số lượng hoặc sản phẩm không hợp lệ."
                    );

                    break;

                // Xóa sản phẩm.
                case "remove":

                    success = removeItem(request, customerId);

                    if (success) {
                        invalidateCheckout(session);
                    }

                    session.setAttribute(
                            success
                                    ? "successMessage"
                                    : "errorMessage",
                            success
                                    ? "Đã xóa sản phẩm."
                                    : "Không tìm thấy sản phẩm trong giỏ."
                    );

                    break;

                // Xóa toàn bộ giỏ hàng.
                case "clear":

                    success = cartDAO.clearCart(customerId);

                    if (success) {

                        session.removeAttribute(
                                "checkoutSelectedItemIds"
                        );

                        invalidateCheckout(session);

                        session.setAttribute(
                                "successMessage",
                                "Đã xóa toàn bộ giỏ hàng."
                        );

                    } else {

                        session.setAttribute(
                                "errorMessage",
                                "Không thể xóa giỏ hàng."
                        );
                    }

                    break;

                // Lưu sản phẩm đã chọn để Checkout.
                case "select":

                    if (!saveSelectedItems(
                            request, customerId)) {

                        session.setAttribute(
                                "errorMessage",
                                "Vui lòng chọn sản phẩm hợp lệ "
                                + "và còn đủ tồn kho."
                        );

                        redirectCart(request, response);
                        return;
                    }

                    if ("checkout".equals(
                            request.getParameter("next"))) {

                        String url = request.getContextPath()
                                + "/checkout";

                        response.setStatus(
                                HttpServletResponse.SC_SEE_OTHER
                        );

                        response.setHeader(
                                "Location",
                                response.encodeRedirectURL(url)
                        );

                        return;
                    }

                    session.setAttribute(
                            "successMessage",
                            "Đã lưu danh sách sản phẩm được chọn."
                    );

                    break;

                default:

                    session.setAttribute(
                            "errorMessage",
                            "Thao tác không hợp lệ."
                    );

                    break;
            }

        } catch (Exception ex) {

            invalidateCheckout(session);

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi xử lý giỏ hàng",
                    ex
            );

            session.setAttribute(
                    "errorMessage",
                    "Không thể xử lý giỏ hàng. "
                    + "Vui lòng thử lại."
            );
        }

        redirectCart(request, response);
    }

    // =========================================
    // 3. SHOW CART
    // =========================================
    private void showCart(
            HttpServletRequest request,
            HttpServletResponse response,
            Customer user)
            throws ServletException, IOException {

        int customerId = user.getCustomerId();

        HttpSession session = request.getSession();

        List<CartItem> items
                = cartDAO.getCartItems(customerId);

        List<Integer> selectedIds
                = getSelectedIds(session);

        List<Integer> validSelectedIds
                = new ArrayList<>();

        BigDecimal selectedTotal = BigDecimal.ZERO;

        boolean firstVisit
                = session.getAttribute(
                        "checkoutSelectedItemIds"
                ) == null;

        for (CartItem item : items) {

            if (item.isPurchasable()
                    && (firstVisit
                    || selectedIds.contains(
                            item.getCartItemId()))) {

                validSelectedIds.add(
                        item.getCartItemId()
                );

                selectedTotal = selectedTotal.add(
                        item.getSubtotal()
                );
            }
        }

        // Nếu danh sách sản phẩm hợp lệ thay đổi,
        // thông tin Checkout cũ không còn hiệu lực.
        if (!firstVisit
                && (selectedIds.size() != validSelectedIds.size()
                || !selectedIds.containsAll(validSelectedIds))) {

            invalidateCheckout(session);
        }

        session.setAttribute(
                "checkoutSelectedItemIds",
                validSelectedIds
        );

        request.setAttribute("cartItems", items);

        request.setAttribute(
                "total",
                cartDAO.calculateTotal(items)
        );

        request.setAttribute(
                "selectedItemIds",
                validSelectedIds
        );

        request.setAttribute(
                "selectedTotal",
                selectedTotal
        );

        request.setAttribute(
                "csrfToken",
                getOrCreateCsrfToken(session)
        );

        request.setAttribute(
                "successMessage",
                session.getAttribute("successMessage")
        );

        request.setAttribute(
                "errorMessage",
                session.getAttribute("errorMessage")
        );

        session.removeAttribute("successMessage");
        session.removeAttribute("errorMessage");

        request.getRequestDispatcher(
                "/WEB-INF/cart/cart.jsp"
        ).forward(request, response);
    }

    // =========================================
    // 4. ADD ITEM
    // =========================================
    private boolean addItem(
            HttpServletRequest request,
            int customerId) {

        int variantId = parsePositiveInt(
                request.getParameter("variantId")
        );

        int quantity = parsePositiveInt(
                request.getParameter("quantity")
        );

        if (variantId <= 0 || quantity <= 0) {
            return false;
        }

        return cartDAO.addToCart(
                customerId,
                variantId,
                quantity
        );
    }

    // =========================================
    // 5. UPDATE ITEM
    // =========================================
    private boolean updateItem(
            HttpServletRequest request,
            int customerId) {

        int cartItemId = parsePositiveInt(
                request.getParameter("cartItemId")
        );

        int quantity = parsePositiveInt(
                request.getParameter("quantity")
        );

        if (cartItemId <= 0 || quantity <= 0) {
            return false;
        }

        return cartDAO.updateQuantity(
                cartItemId,
                customerId,
                quantity
        );
    }

    // UC-7.3: AJAX cập nhật số lượng, không redirect hoặc reload trang.
    private void updateQuantityAjax(HttpServletRequest request,
            HttpServletResponse response, HttpSession session, int customerId)
            throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        try {
            boolean success = updateItem(request, customerId);
            if (success) {
                invalidateCheckout(session);
            }

            // Đọc lại giá, số lượng và tồn kho thực tế từ database.
            List<CartItem> items = cartDAO.getCartItems(customerId);
            if (items == null) {
                throw new IllegalStateException("Không thể đọc lại giỏ hàng.");
            }
            List<Integer> selected = getSelectedIds(session);
            if (selected.removeIf(id -> items.stream().noneMatch(item
                    -> item.getCartItemId() == id && item.isPurchasable()))) {
                session.setAttribute("checkoutSelectedItemIds", selected);
                invalidateCheckout(session);
            }

            // JSON chỉ chứa số, boolean và tên trường cố định.
            StringBuilder json = new StringBuilder();
            json.append("{\"success\":").append(success)
                    .append(",\"total\":").append(cartDAO.calculateTotal(items).toPlainString())
                    .append(",\"items\":[");
            boolean first = true;
            for (CartItem item : items) {
                if (!first) {
                    json.append(',');
                }
                first = false;
                json.append("{\"id\":").append(item.getCartItemId())
                        .append(",\"quantity\":").append(item.getQuantity())
                        .append(",\"available\":").append(item.getAvailableQuantity())
                        .append(",\"active\":").append(item.isActive())
                        .append(",\"purchasable\":").append(item.isPurchasable())
                        .append(",\"price\":").append(item.getPriceAmount().toPlainString())
                        .append(",\"subtotal\":").append(item.getSubtotal().toPlainString())
                        .append('}');
            }
            json.append("]}");
            if (!success) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
            }
            response.getWriter().write(json.toString());
        } catch (RuntimeException ex) {
            invalidateCheckout(session);
            LOGGER.log(Level.SEVERE, "Lỗi cập nhật số lượng AJAX", ex);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"success\":false}");
        }
    }

    // =========================================
    // 6. REMOVE ITEM
    // =========================================
    private boolean removeItem(
            HttpServletRequest request,
            int customerId) {

        int cartItemId = parsePositiveInt(
                request.getParameter("cartItemId")
        );

        if (cartItemId <= 0) {
            return false;
        }

        return cartDAO.deleteCartItem(
                cartItemId,
                customerId
        );
    }

    // =========================================
    // 7. SAVE SELECTED ITEMS
    // =========================================
    private boolean saveSelectedItems(
            HttpServletRequest request,
            int customerId) {

        HttpSession session = request.getSession();

        String[] values = request.getParameterValues(
                "selectedItems"
        );

        List<Integer> submittedIds = new ArrayList<>();

        // Hủy thông tin Checkout trước đó.
        invalidateCheckout(session);

        session.setAttribute(
                "checkoutSelectedItemIds",
                new ArrayList<Integer>()
        );

        // Phải chọn ít nhất một sản phẩm.
        if (values == null || values.length == 0) {
            return false;
        }

        // Không chấp nhận ID không hợp lệ hoặc bị trùng.
        for (String value : values) {

            int id = parsePositiveInt(value);

            if (id <= 0 || submittedIds.contains(id)) {
                return false;
            }

            submittedIds.add(id);
        }

        // Chỉ lấy sản phẩm trong giỏ của Customer hiện tại.
        List<CartItem> selectedItems
                = cartDAO.getCartItemsByIds(
                        customerId,
                        submittedIds
                );

        // Không cho phép tự động bỏ qua sản phẩm không hợp lệ.
        if (selectedItems == null
                || selectedItems.size() != submittedIds.size()) {

            return false;
        }

        List<Integer> validIds = new ArrayList<>();

        for (CartItem item : selectedItems) {

            if (!item.isPurchasable()) {
                return false;
            }

            validIds.add(item.getCartItemId());
        }

        // Kiểm tra chính xác tập hợp ID trả về từ DAO.
        if (!validIds.containsAll(submittedIds)) {
            return false;
        }

        session.setAttribute(
                "checkoutSelectedItemIds",
                validIds
        );

        return true;
    }

    // =========================================
    // 8. GET SELECTED IDS
    // =========================================
    private List<Integer> getSelectedIds(
            HttpSession session) {

        List<Integer> result = new ArrayList<>();

        Object value = session.getAttribute(
                "checkoutSelectedItemIds"
        );

        if (value instanceof List<?>) {

            for (Object id : (List<?>) value) {

                if (id instanceof Integer
                        && (Integer) id > 0
                        && !result.contains((Integer) id)) {

                    result.add((Integer) id);
                }
            }
        }

        return result;
    }

    // =========================================
    // 9. INVALIDATE CHECKOUT
    // =========================================
    private void invalidateCheckout(HttpSession session) {

        session.removeAttribute("appliedVoucher");
        session.removeAttribute("checkoutToken");
        session.removeAttribute("checkoutMessage");
        session.removeAttribute("checkoutError");
    }

    // =========================================
    // 10. CHECK CUSTOMER PERMISSION
    // =========================================
    private Customer authorize(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);

        Object value = session == null
                ? null
                : session.getAttribute("loggedInUser");

        if (!(value instanceof Customer)) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return null;
        }

        Customer user = (Customer) value;

        if (!user.isActive()
                || !user.isCustomer()
                || user.getCustomerId() <= 0) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Customer được sử dụng giỏ hàng."
            );

            return null;
        }

        return user;
    }

    // =========================================
    // 11. CSRF TOKEN
    // =========================================
    public static String getOrCreateCsrfToken(
            HttpSession session) {

        synchronized (session) {

            Object value = session.getAttribute(
                    "cartCsrfToken"
            );

            if (value instanceof String) {
                return (String) value;
            }

            String token = UUID.randomUUID().toString();

            session.setAttribute(
                    "cartCsrfToken",
                    token
            );

            return token;
        }
    }

    private boolean validToken(
            String expected,
            String actual) {

        if (expected == null || actual == null) {
            return false;
        }

        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8)
        );
    }

    // =========================================
    // 12. HELPERS
    // =========================================
    private int parsePositiveInt(String value) {

        if (value == null) {
            return -1;
        }

        try {

            int result = Integer.parseInt(value.trim());

            return result > 0 ? result : -1;

        } catch (NumberFormatException ex) {

            return -1;
        }
    }

    private void redirectCart(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        String url = request.getContextPath() + "/cart";

        response.setStatus(
                HttpServletResponse.SC_SEE_OTHER
        );

        response.setHeader(
                "Location",
                response.encodeRedirectURL(url)
        );
    }
}
