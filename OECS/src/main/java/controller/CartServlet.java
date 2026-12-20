package controller;

import dao.CartDAO;
import model.CartProduct;
import model.Customer;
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

@WebServlet(name = "CartServlet", urlPatterns = {"/cart"})
public class CartServlet extends HttpServlet {

    private static final Logger LOGGER =
            Logger.getLogger(CartServlet.class.getName());

    private final CartDAO cartDAO = new CartDAO();

    // 1. DO GET
    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Customer user = authorize(request, response);

        if (user != null) {
            showCart(request, response, user);
        }
    }

    // 2. DO POST
    @Override
    protected void doPost(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        Customer user = authorize(request, response);

        if (user != null) {

            HttpSession session = request.getSession(false);

            if (session == null) {

                response.sendRedirect(
                        request.getContextPath() + "/login");

            } else {

                Object expected =
                        session.getAttribute("cartCsrfToken");

                String actual = request.getParameter("csrfToken");

                if (!(expected instanceof String)
                        || !validToken((String) expected, actual)) {

                    response.sendError(
                            HttpServletResponse.SC_FORBIDDEN,
                            "CSRF token không hợp lệ.");

                } else {

                    int customerId = user.getCustomerId();

                    String action = request.getParameter("action");

                    if ("update".equals(action)
                            && "XMLHttpRequest".equals(
                                    request.getHeader("X-Requested-With"))) {

                        updateQuantityAjax(
                                request, response, session, customerId);

                    } else {

                        processCartAction(
                                request, response, session,
                                customerId, action);
                    }
                }
            }
        }
    }

    // 3. Xử lý các chức năng Cart
    private void processCartAction(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpSession session,
            int customerId,
            String action) throws IOException {

        session.removeAttribute("successMessage");
        session.removeAttribute("errorMessage");

        boolean redirectToCart = true;

        try {

            // ADD TO CART
            if ("add".equals(action)) {

                boolean success = addItem(request, customerId);

                if (success) {
                    session.removeAttribute("checkoutSelectedItemIds");
                    invalidateCheckout(session);
                }

                String message = success
                        ? "Đã thêm sản phẩm vào giỏ hàng."
                        : "Không thể thêm sản phẩm. Vui lòng kiểm tra tồn kho.";

                int productId = parsePositiveInt(
                        request.getParameter("productId"));

                if (productId > 0) {

                    session.setAttribute("cartAddMessage", message);
                    session.setAttribute("cartAddSuccess", success);

                    redirectProductDetail(
                            request, response, productId,
                            parsePositiveInt(
                                    request.getParameter("variantId")));

                    redirectToCart = false;

                } else {

                    session.setAttribute(
                            success ? "successMessage" : "errorMessage",
                            message);
                }

            // BUY NOW
            } else if ("buyNow".equals(action)) {

                boolean success = prepareBuyNow(
                        request, customerId, session);

                if (success) {

                    redirectAfterPost(response,
                            request.getContextPath() + "/checkout");

                    redirectToCart = false;

                } else {

                    session.setAttribute("cartAddMessage",
                            "Không thể mua ngay. "
                            + "Vui lòng kiểm tra phiên bản và tồn kho.");

                    session.setAttribute("cartAddSuccess", false);

                    int productId = parsePositiveInt(
                            request.getParameter("productId"));

                    if (productId > 0) {

                        redirectProductDetail(
                                request, response, productId,
                                parsePositiveInt(
                                        request.getParameter("variantId")));

                    } else {

                        redirectCart(request, response);
                    }

                    redirectToCart = false;
                }

            // UPDATE CART
            } else if ("update".equals(action)) {

                boolean success = updateItem(request, customerId);

                if (success) {
                    invalidateCheckout(session);
                }

                session.setAttribute(
                        success ? "successMessage" : "errorMessage",
                        success ? "Đã cập nhật số lượng."
                                : "Số lượng hoặc sản phẩm không hợp lệ.");

            // REMOVE CART ITEM
            } else if ("remove".equals(action)) {

                boolean success = removeItem(request, customerId);

                if (success) {
                    invalidateCheckout(session);
                }

                session.setAttribute(
                        success ? "successMessage" : "errorMessage",
                        success ? "Đã xóa sản phẩm."
                                : "Không tìm thấy sản phẩm trong giỏ.");

            // REMOVE SELECTED ITEMS
            } else if ("removeSelected".equals(action) || ("select".equals(action)
                    && "removeSelected".equals(request.getParameter("next")))) {

                boolean success =
                        removeSelectedItems(request, customerId);

                if (success) {

                    session.removeAttribute("checkoutSelectedItemIds");

                    invalidateCheckout(session);

                    session.setAttribute(
                            "successMessage",
                            "Đã xóa các sản phẩm được chọn.");

                } else {

                    session.setAttribute(
                            "errorMessage",
                            "Chọn ít nhất một sản phẩm hợp lệ để xóa.");
                }

            // CLEAR CART
            } else if ("clear".equals(action)) {

                boolean success = cartDAO.clearCart(customerId);

                if (success) {

                    session.removeAttribute("checkoutSelectedItemIds");

                    invalidateCheckout(session);

                    session.setAttribute(
                            "successMessage",
                            "Đã xóa toàn bộ giỏ hàng.");

                } else {

                    session.setAttribute(
                            "errorMessage",
                            "Không thể xóa giỏ hàng.");
                }

            // SELECT ITEMS
            } else if ("select".equals(action)) {

                if (!saveSelectedItems(request, customerId)) {

                    session.setAttribute(
                            "errorMessage",
                            "Vui lòng chọn sản phẩm hợp lệ "
                            + "và còn đủ tồn kho.");

                    redirectCart(request, response);

                    redirectToCart = false;

                } else if ("checkout".equals(
                        request.getParameter("next"))) {

                    redirectAfterPost(response,
                            request.getContextPath() + "/checkout");

                    redirectToCart = false;

                } else {

                    session.setAttribute(
                            "successMessage",
                            "Đã lưu danh sách sản phẩm được chọn.");
                }

            } else {

                session.setAttribute(
                        "errorMessage",
                        "Thao tác không hợp lệ.");
            }

        } catch (Exception ex) {

            invalidateCheckout(session);

            LOGGER.log(Level.SEVERE, "Lỗi xử lý giỏ hàng", ex);

            int productId = parsePositiveInt(
                    request.getParameter("productId"));

            if (("add".equals(action) || "buyNow".equals(action))
                    && productId > 0) {

                session.setAttribute(
                        "cartAddMessage",
                        "Không thể thêm sản phẩm. Vui lòng thử lại.");

                session.setAttribute("cartAddSuccess", false);

                redirectProductDetail(
                        request, response, productId,
                        parsePositiveInt(
                                request.getParameter("variantId")));

                redirectToCart = false;

            } else {

                session.setAttribute(
                        "errorMessage",
                        "Không thể xử lý giỏ hàng. Vui lòng thử lại.");
            }
        }

        if (redirectToCart) {
            redirectCart(request, response);
        }
    }

    // 4. View Shopping Cart
    private void showCart(HttpServletRequest request,
            HttpServletResponse response, Customer user)
            throws ServletException, IOException {

        int customerId = user.getCustomerId();

        HttpSession session = request.getSession();

        List<CartProduct> items =
                cartDAO.getCartItems(customerId);

        List<Integer> selectedIds = getSelectedIds(session);

        List<Integer> validSelectedIds = new ArrayList<>();

        BigDecimal selectedTotal = BigDecimal.ZERO;

        boolean firstVisit =
                session.getAttribute("checkoutSelectedItemIds") == null;

        // Kiểm tra sản phẩm hợp lệ
        for (CartProduct item : items) {

            if (item.isPurchasable()
                    && (firstVisit
                    || selectedIds.contains(item.getCartItemId()))) {

                validSelectedIds.add(item.getCartItemId());

                selectedTotal = selectedTotal.add(item.getSubtotal());
            }
        }

        // Hủy Voucher cũ nếu danh sách sản phẩm thay đổi
        if (!firstVisit
                && (selectedIds.size() != validSelectedIds.size()
                || !selectedIds.containsAll(validSelectedIds))) {

            invalidateCheckout(session);
        }

        session.setAttribute(
                "checkoutSelectedItemIds", validSelectedIds);

        request.setAttribute("cartItems", items);

        request.setAttribute(
                "total", cartDAO.calculateTotal(items));

        request.setAttribute(
                "selectedItemIds", validSelectedIds);

        request.setAttribute(
                "selectedTotal", selectedTotal);

        request.setAttribute(
                "csrfToken", getOrCreateCsrfToken(session));

        request.setAttribute(
                "successMessage",
                session.getAttribute("successMessage"));

        request.setAttribute(
                "errorMessage",
                session.getAttribute("errorMessage"));

        session.removeAttribute("successMessage");
        session.removeAttribute("errorMessage");

        request.getRequestDispatcher("/WEB-INF/cart/cart.jsp")
                .forward(request, response);
    }

    // 5. Add To Cart
    private boolean addItem(HttpServletRequest request,
            int customerId) {

        int variantId = parsePositiveInt(
                request.getParameter("variantId"));

        int quantity = parsePositiveInt(
                request.getParameter("quantity"));

        if (variantId <= 0 || quantity <= 0) {
            return false;
        }

        return cartDAO.addToCart(customerId, variantId, quantity);
    }

    // 6. Buy Now
    private boolean prepareBuyNow(HttpServletRequest request,
            int customerId, HttpSession session) {

        int variantId = parsePositiveInt(
                request.getParameter("variantId"));

        int quantity = parsePositiveInt(
                request.getParameter("quantity"));

        if (variantId <= 0 || quantity <= 0) {
            return false;
        }

        CartProduct existing = null;

        // Kiểm tra sản phẩm có trong giỏ chưa
        for (CartProduct item : cartDAO.getCartItems(customerId)) {

            if (existing == null
                    && item.getVariantId() == variantId) {

                existing = item;
            }
        }

        boolean saved;

        if (existing == null) {

            saved = cartDAO.addToCart(
                    customerId, variantId, quantity);

        } else {

            saved = cartDAO.updateQuantity(
                    existing.getCartItemId(),
                    customerId,
                    quantity);
        }

        if (!saved) {
            return false;
        }

        CartProduct selected = null;

        // Lấy lại sản phẩm vừa lưu
        for (CartProduct item : cartDAO.getCartItems(customerId)) {

            if (selected == null
                    && item.getVariantId() == variantId) {

                selected = item;
            }
        }

        if (selected == null
                || selected.getQuantity() != quantity
                || !selected.isPurchasable()) {

            return false;
        }

        invalidateCheckout(session);

        List<Integer> onlyThisItem = new ArrayList<>();

        onlyThisItem.add(selected.getCartItemId());

        session.setAttribute(
                "checkoutSelectedItemIds", onlyThisItem);

        return true;
    }

    // 7. Update Cart Quantity
    private boolean updateItem(HttpServletRequest request,
            int customerId) {

        int cartItemId = parsePositiveInt(
                request.getParameter("cartItemId"));

        int quantity = parsePositiveInt(
                request.getParameter("quantity"));

        if (cartItemId <= 0 || quantity <= 0) {
            return false;
        }

        return cartDAO.updateQuantity(
                cartItemId, customerId, quantity);
    }

    // 8. Cập nhật số lượng bằng AJAX
    private void updateQuantityAjax(HttpServletRequest request,
            HttpServletResponse response,
            HttpSession session, int customerId)
            throws IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        try {

            boolean success = updateItem(request, customerId);

            if (success) {
                invalidateCheckout(session);
            }

            List<CartProduct> items =
                    cartDAO.getCartItems(customerId);

            if (items == null) {
                throw new IllegalStateException(
                        "Không thể đọc lại giỏ hàng.");
            }

            List<Integer> selected = getSelectedIds(session);

            List<Integer> validIds = new ArrayList<>();

            // Kiểm tra danh sách sản phẩm đang được chọn
            for (Integer id : selected) {

                boolean found = false;

                for (CartProduct item : items) {

                    if (item.getCartItemId() == id
                            && item.isPurchasable()) {

                        found = true;
                    }
                }

                if (found) {
                    validIds.add(id);
                }
            }

            if (validIds.size() != selected.size()) {

                session.setAttribute(
                        "checkoutSelectedItemIds", validIds);

                invalidateCheckout(session);
            }

            // Trả dữ liệu JSON về JSP
            StringBuilder json = new StringBuilder();

            json.append("{\"success\":").append(success)
                    .append(",\"total\":")
                    .append(cartDAO.calculateTotal(items).toPlainString())
                    .append(",\"items\":[");

            boolean first = true;

            for (CartProduct item : items) {

                if (!first) {
                    json.append(',');
                }

                first = false;

                json.append("{\"id\":")
                        .append(item.getCartItemId())
                        .append(",\"quantity\":")
                        .append(item.getQuantity())
                        .append(",\"available\":")
                        .append(item.getAvailableQuantity())
                        .append(",\"active\":")
                        .append(item.isActive())
                        .append(",\"purchasable\":")
                        .append(item.isPurchasable())
                        .append(",\"price\":")
                        .append(item.getPriceAmount().toPlainString())
                        .append(",\"subtotal\":")
                        .append(item.getSubtotal().toPlainString())
                        .append('}');
            }

            json.append("]}");

            if (!success) {
                response.setStatus(
                        HttpServletResponse.SC_CONFLICT);
            }

            response.getWriter().write(json.toString());

        } catch (RuntimeException ex) {

            invalidateCheckout(session);

            LOGGER.log(
                    Level.SEVERE, "Lỗi cập nhật số lượng AJAX", ex);

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);

            response.getWriter().write("{\"success\":false}");
        }
    }

    // 9. Remove Cart Item
    private boolean removeItem(HttpServletRequest request,
            int customerId) {

        int cartItemId = parsePositiveInt(
                request.getParameter("cartItemId"));

        if (cartItemId <= 0) {
            return false;
        }

        return cartDAO.deleteCartItem(cartItemId, customerId);
    }

    // 10. Remove Selected Cart Items
    private boolean removeSelectedItems(HttpServletRequest request,
            int customerId) {

        String[] values = request.getParameterValues("removeItems");
        if (values == null && "select".equals(request.getParameter("action"))) {
            values = request.getParameterValues("selectedItems");
        }

        if (values == null || values.length == 0) {
            return false;
        }

        List<Integer> ids = new ArrayList<>();

        for (String value : values) {

            int id = parsePositiveInt(value);

            if (id <= 0 || ids.contains(id)) {
                return false;
            }

            ids.add(id);
        }

        return cartDAO.deleteSelectedCartItems(customerId, ids);
    }

    // 11. Select Cart Items
    private boolean saveSelectedItems(HttpServletRequest request,
            int customerId) {

        HttpSession session = request.getSession();

        String[] values =
                request.getParameterValues("selectedItems");

        List<Integer> submittedIds = new ArrayList<>();

        invalidateCheckout(session);

        session.setAttribute(
                "checkoutSelectedItemIds", new ArrayList<Integer>());

        if (values == null || values.length == 0) {
            return false;
        }

        // Kiểm tra ID sản phẩm
        for (String value : values) {

            int id = parsePositiveInt(value);

            if (id <= 0 || submittedIds.contains(id)) {
                return false;
            }

            submittedIds.add(id);
        }

        List<CartProduct> selectedItems =
                cartDAO.getCartItemsByIds(customerId, submittedIds);

        if (selectedItems == null
                || selectedItems.size() != submittedIds.size()) {

            return false;
        }

        List<Integer> validIds = new ArrayList<>();

        // Kiểm tra tồn kho
        for (CartProduct item : selectedItems) {

            if (!item.isPurchasable()) {
                return false;
            }

            validIds.add(item.getCartItemId());
        }

        if (!validIds.containsAll(submittedIds)) {
            return false;
        }

        session.setAttribute(
                "checkoutSelectedItemIds", validIds);

        return true;
    }

    // 12. Lấy danh sách ID đã chọn
    private List<Integer> getSelectedIds(HttpSession session) {

        List<Integer> result = new ArrayList<>();

        Object value =
                session.getAttribute("checkoutSelectedItemIds");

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

    // 13. Hủy thông tin Checkout và Voucher cũ
    private void invalidateCheckout(HttpSession session) {

        session.removeAttribute("appliedVoucher");
        session.removeAttribute("checkoutToken");
        session.removeAttribute("checkoutMessage");
        session.removeAttribute("checkoutError");
    }

    // 14. Kiểm tra quyền Customer
    private Customer authorize(HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        HttpSession session = request.getSession(false);

        Object value = session == null
                ? null : session.getAttribute("loggedInUser");

        if (!(value instanceof Customer)) {

            response.sendRedirect(
                    request.getContextPath() + "/login");

            return null;
        }

        Customer user = (Customer) value;

        if (!user.isActive()
                || !user.isCustomer()
                || user.getCustomerId() <= 0) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Customer được sử dụng giỏ hàng.");

            return null;
        }

        return user;
    }

    // 15. Tạo CSRF Token
    public static String getOrCreateCsrfToken(HttpSession session) {

        synchronized (session) {

            Object value = session.getAttribute("cartCsrfToken");

            if (value instanceof String) {
                return (String) value;
            }

            String token = UUID.randomUUID().toString();

            session.setAttribute("cartCsrfToken", token);

            return token;
        }
    }

    // 16. Kiểm tra CSRF Token
    private boolean validToken(String expected, String actual) {

        if (expected == null || actual == null) {
            return false;
        }

        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    // 17. Kiểm tra số nguyên dương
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

    // 18. Chuyển về trang chi tiết sản phẩm
    private void redirectProductDetail(
            HttpServletRequest request,
            HttpServletResponse response,
            int productId, int variantId) throws IOException {

        String url = request.getContextPath()
                + "/shop?action=detail&id=" + productId;

        if (variantId > 0) {
            url += "&variantId=" + variantId;
        }

        redirectAfterPost(response, url + "#cartAddFeedback");
    }

    // 19. Chuyển về giỏ hàng
    private void redirectCart(HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        redirectAfterPost(
                response, request.getContextPath() + "/cart");
    }

    // 20. POST - Redirect - GET
    private void redirectAfterPost(HttpServletResponse response,
            String url) throws IOException {

        response.setStatus(HttpServletResponse.SC_SEE_OTHER);

        response.setHeader(
                "Location", response.encodeRedirectURL(url));
    }
}