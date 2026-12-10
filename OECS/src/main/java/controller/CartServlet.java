package controller;

import dao.CartDAO;
import model.CartItem;
import model.User;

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

        User user = authorize(request, response);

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

        User user = authorize(request, response);

        if (user == null) {
            return;
        }

        HttpSession session = request.getSession(false);

        String expectedToken = (String) session.getAttribute("cartCsrfToken");

        String actualToken
                = request.getParameter("csrfToken");

        if (!validToken(expectedToken, actualToken)) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "CSRF token không hợp lệ."
            );

            return;
        }

        int customerId = user.getCustomerId();

        String action = request.getParameter("action");

        session.removeAttribute("successMessage");
        session.removeAttribute("errorMessage");

        try {

            boolean success;

            switch (action == null ? "" : action) {

                case "add":

                    success = addItem(
                            request,
                            customerId
                    );

                    if (success) {

                        session.removeAttribute(
                                "checkoutSelectedItemIds"
                        );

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

                case "update":

                    success = updateItem(
                            request,
                            customerId
                    );

                    session.setAttribute(
                            success
                                    ? "successMessage"
                                    : "errorMessage",
                            success
                                    ? "Đã cập nhật số lượng."
                                    : "Số lượng hoặc sản phẩm không hợp lệ."
                    );

                    break;

                case "remove":

                    success = removeItem(
                            request,
                            customerId
                    );

                    session.setAttribute(
                            success
                                    ? "successMessage"
                                    : "errorMessage",
                            success
                                    ? "Đã xóa sản phẩm."
                                    : "Không tìm thấy sản phẩm trong giỏ."
                    );

                    break;

                case "clear":

                    cartDAO.clearCart(customerId);

                    session.removeAttribute(
                            "checkoutSelectedItemIds"
                    );

                    session.setAttribute(
                            "successMessage",
                            "Đã xóa toàn bộ giỏ hàng."
                    );

                    break;

                case "select":

                    saveSelectedItems(
                            request,
                            customerId
                    );

                    session.removeAttribute("appliedVoucher");

                    if ("checkout".equals(
                            request.getParameter("next"))) {

                        session.removeAttribute("checkoutToken");

                        response.sendRedirect(
                                request.getContextPath() + "/checkout"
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

            // Voucher sẽ được áp dụng ở Checkout.
            session.removeAttribute("appliedVoucher");

        } catch (Exception ex) {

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
            User user)
            throws ServletException, IOException {

        int customerId = user.getCustomerId();

        HttpSession session = request.getSession();

        List<CartItem> items
                = cartDAO.getCartItems(customerId);

        List<Integer> selectedIds
                = getSelectedIds(session);

        List<Integer> validSelectedIds
                = new ArrayList<>();

        BigDecimal selectedTotal
                = BigDecimal.ZERO;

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

        session.setAttribute(
                "checkoutSelectedItemIds",
                validSelectedIds
        );

        request.setAttribute(
                "cartItems",
                items
        );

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
    private void saveSelectedItems(
            HttpServletRequest request,
            int customerId) {

        String[] values = request.getParameterValues(
                "selectedItems"
        );

        List<Integer> submittedIds
                = new ArrayList<>();

        if (values != null) {

            for (String value : values) {

                int id = parsePositiveInt(value);

                if (id > 0
                        && !submittedIds.contains(id)) {

                    submittedIds.add(id);
                }
            }
        }

        List<CartItem> selectedItems
                = cartDAO.getCartItemsByIds(
                        customerId,
                        submittedIds
                );

        List<Integer> validIds
                = new ArrayList<>();

        for (CartItem item : selectedItems) {

            if (item.isPurchasable()) {

                validIds.add(
                        item.getCartItemId()
                );
            }
        }

        request.getSession().setAttribute(
                "checkoutSelectedItemIds",
                validIds
        );
    }

    private List<Integer> getSelectedIds(
            HttpSession session) {

        List<Integer> result = new ArrayList<>();

        Object value = session.getAttribute(
                "checkoutSelectedItemIds"
        );

        if (value instanceof List<?>) {

            for (Object id : (List<?>) value) {

                if (id instanceof Integer) {
                    result.add((Integer) id);
                }
            }
        }

        return result;
    }

    // =========================================
    // 8. CHECK CUSTOMER PERMISSION
    // =========================================
    private User authorize(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session
                = request.getSession(false);

        Object value = session == null
                ? null
                : session.getAttribute("loggedInUser");

        if (!(value instanceof User)) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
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
                    "Chỉ Customer được sử dụng giỏ hàng."
            );

            return null;
        }

        return user;
    }

    // =========================================
    // 9. CSRF TOKEN
    // =========================================
    public static String getOrCreateCsrfToken(
            HttpSession session) {

        synchronized (session) {

            String token = (String) session.getAttribute("cartCsrfToken");

            if (token == null) {

                token = UUID.randomUUID().toString();

                session.setAttribute(
                        "cartCsrfToken",
                        token
                );
            }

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
                expected.getBytes(
                        StandardCharsets.UTF_8
                ),
                actual.getBytes(
                        StandardCharsets.UTF_8
                )
        );
    }

    // =========================================
    // 10. HELPERS
    // =========================================
    private int parsePositiveInt(String value) {

        try {

            int result
                    = Integer.parseInt(value);

            return result > 0 ? result : -1;

        } catch (NumberFormatException ex) {

            return -1;
        }
    }

    private void redirectCart(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        response.sendRedirect(
                request.getContextPath() + "/cart"
        );
    }
}
