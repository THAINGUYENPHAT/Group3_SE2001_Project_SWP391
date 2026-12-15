package controller;

import dao.AddressDAO;
import dao.CartDAO;
import dao.VoucherDAO;

import model.Address;
import model.CartItem;
import model.Account;
import model.Voucher;
import dao.PaymentDAO;
import payment.PaymentGateway;
import service.OrderService;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Customer;

@WebServlet(
        name = "CheckoutServlet",
        urlPatterns = {"/checkout"}
)
public class CheckoutServlet extends HttpServlet {

    private static final boolean PLACE_ORDER_ENABLED = true;

    private static final Logger LOGGER
            = Logger.getLogger(CheckoutServlet.class.getName());

    private final CartDAO cartDAO = new CartDAO();
    private final AddressDAO addressDAO = new AddressDAO();
    private final VoucherDAO voucherDAO = new VoucherDAO();
    private final OrderService orderService = new OrderService();
    private final PaymentDAO payments = new PaymentDAO();
    // =========================================
    // 1. DO GET
    // =========================================

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Customer user = authorizeCustomer(
                request, response, false
        );

        if (user == null) {
            return;
        }

        showCheckout(request, response, user);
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

        String action = request.getParameter("action");

        boolean ajaxAction
                = "selectAddress".equals(action)
                || "editAddress".equals(action)
                || "deleteAddress".equals(action);

        Customer user = authorizeCustomer(
                request, response, ajaxAction
        );

        if (user == null) {
            return;
        }

        // Kiểm tra CSRF cho các thao tác Checkout.
        if ("applyVoucher".equals(action)
                || "removeVoucher".equals(action)
                || "placeOrder".equals(action)) {

            if (!validCheckoutToken(request)) {

                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Phiên Checkout không hợp lệ. "
                        + "Vui lòng tải lại trang."
                );

                return;
            }
        }

        // Các thao tác địa chỉ sử dụng token riêng.
        switch (action == null ? "" : action) {

            case "addAddress":

                addAddress(request, response, user);
                break;

            case "selectAddress":

                selectAddress(request, response, user);
                break;

            case "editAddress":

                editAddress(request, response, user);
                break;

            case "deleteAddress":

                deleteAddress(request, response, user);
                break;

            case "applyVoucher":

                applyVoucher(request, response, user);
                break;

            case "removeVoucher":

                removeVoucher(request, response);
                break;

            case "placeOrder":

                placeOrder(request, response, user);
                break;

            default:

                response.sendError(
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Action không hợp lệ."
                );

                break;
        }
    }

    // =========================================
    // 3. SHOW CHECKOUT
    // =========================================
    private void showCheckout(
            HttpServletRequest request,
            HttpServletResponse response,
            Customer user)
            throws ServletException, IOException {

        int accountId = user.getAccountId();
        int customerId = user.getCustomerId();

        HttpSession session = request.getSession();

        // Lấy danh sách sản phẩm đã chọn từ CartServlet.
        List<Integer> selectedIds = getSelectedIds(session);

        if (selectedIds.isEmpty()) {

            rejectSelection(
                    request,
                    response,
                    "Vui lòng chọn sản phẩm cần đặt hàng."
            );

            return;
        }

        // Kiểm tra các sản phẩm có thuộc giỏ hàng
        // của Customer hiện tại hay không.
        List<CartItem> cartItems = cartDAO.getCartItemsByIds(
                customerId,
                selectedIds
        );

        if (cartItems == null
                || cartItems.isEmpty()
                || cartItems.size() != selectedIds.size()) {

            rejectSelection(
                    request,
                    response,
                    "Một số sản phẩm đã không còn trong giỏ hàng."
            );

            return;
        }

        // Kiểm tra tồn kho và trạng thái kinh doanh.
        for (CartItem item : cartItems) {

            if (!item.isPurchasable()) {

                rejectSelection(
                        request,
                        response,
                        "Sản phẩm " + item.getProductName()
                        + " không còn khả dụng "
                        + "hoặc không đủ tồn kho."
                );

                return;
            }
        }

        // Khởi tạo các token cần thiết.
        ensureCheckoutTokens(session);

        // =====================================
        // LẤY DANH SÁCH ĐỊA CHỈ
        // =====================================
        List<Address> addresses
                = addressDAO.getAddressesByUser(accountId);

        if (addresses == null) {
            addresses = new ArrayList<>();
        }

        Address selectedAddress = null;

        Object savedId = session.getAttribute(
                "selectedAddressId"
        );

        if (savedId instanceof Integer) {

            selectedAddress = addressDAO.getAddressById(
                    (Integer) savedId,
                    accountId
            );
        }

        // Ưu tiên địa chỉ mặc định.
        if (selectedAddress == null) {

            for (Address address : addresses) {

                if (address.isDefaultAddress()) {

                    selectedAddress = address;
                    break;
                }
            }
        }

        // Nếu chưa có địa chỉ mặc định,
        // lấy địa chỉ đầu tiên.
        if (selectedAddress == null
                && !addresses.isEmpty()) {

            selectedAddress = addresses.get(0);
        }

        if (selectedAddress != null) {

            session.setAttribute(
                    "selectedAddressId",
                    selectedAddress.getAddressId()
            );

        } else {

            session.removeAttribute("selectedAddressId");
        }

        // =====================================
        // TÍNH TỔNG TIỀN
        // =====================================
        BigDecimal subtotal = calculateSubtotal(cartItems);

        BigDecimal shippingFee
                = OrderService.calculateShippingFee(subtotal);

        BigDecimal discount = BigDecimal.ZERO;

        // =====================================
        // KIỂM TRA VOUCHER ĐÃ ÁP DỤNG
        // =====================================
        Object voucherValue
                = session.getAttribute("appliedVoucher");

        Voucher appliedVoucher
                = voucherValue instanceof Voucher
                        ? (Voucher) voucherValue
                        : null;

        if (appliedVoucher != null) {

            Voucher valid = voucherDAO.getValidVoucher(
                    appliedVoucher.getCode(),
                    subtotal.doubleValue(),
                    accountId
            );

            if (valid != null) {

                appliedVoucher = valid;

                Double maxDiscount = valid.getMaxDiscount();

                discount = OrderService.calculateVoucherDiscount(
                        subtotal,
                        valid.getDiscountType(),
                        BigDecimal.valueOf(
                                valid.getDiscountValue()
                        ),
                        maxDiscount == null
                                ? null
                                : BigDecimal.valueOf(maxDiscount)
                );

                session.setAttribute(
                        "appliedVoucher",
                        valid
                );

            } else {

                appliedVoucher = null;

                session.removeAttribute("appliedVoucher");
                session.removeAttribute("checkoutMessage");

                session.setAttribute(
                        "checkoutError",
                        "Voucher đã chọn không còn phù hợp "
                        + "với đơn hàng này."
                );
            }
        }

        // =====================================
        // DANH SÁCH VOUCHER KHẢ DỤNG
        // =====================================
        List<Voucher> availableVouchers
                = voucherDAO.getAvailableVouchers(
                        subtotal.doubleValue(),
                        accountId
                );

        // =====================================
        // TRUYỀN DỮ LIỆU SANG JSP
        // =====================================
        request.setAttribute("cartItems", cartItems);
        request.setAttribute("addresses", addresses);

        request.setAttribute(
                "selectedAddress",
                selectedAddress
        );

        request.setAttribute(
                "availableVouchers",
                availableVouchers
        );

        request.setAttribute(
                "appliedVoucher",
                appliedVoucher
        );

        request.setAttribute("subtotal", subtotal);
        request.setAttribute("shippingFee", shippingFee);
        request.setAttribute("discount", discount);

        request.setAttribute(
                "totalAmount",
                OrderService.calculateTotalAmount(
                        subtotal,
                        shippingFee,
                        discount
                )
        );

        String orderingRestriction = null;

        if (!PLACE_ORDER_ENABLED) {

            orderingRestriction
                    = "Chức năng đặt hàng đang được cập nhật.";

        } else {

            try {

                orderingRestriction
                        = orderService.orderingRestriction(accountId);

            } catch (SQLException ex) {

                LOGGER.log(
                        Level.SEVERE,
                        "Không thể kiểm tra chính sách đặt hàng.",
                        ex
                );

                orderingRestriction
                        = "Chưa thể kiểm tra điều kiện đặt hàng. "
                        + "Vui lòng thử lại sau.";
            }
        }

        request.setAttribute(
                "orderingRestriction",
                orderingRestriction
        );

        request.setAttribute(
                "placeOrderEnabled",
                PLACE_ORDER_ENABLED
                && orderingRestriction == null
        );

        request.setAttribute(
                "vnpayAvailable",
                PaymentDAO.isPaymentEnabled()
                && PaymentGateway.available("VNPAY")
        );

        request.getRequestDispatcher(
                "/WEB-INF/checkout/checkout.jsp"
        ).forward(request, response);
    }

    // =========================================
    // 4. ADD ADDRESS
    // =========================================
    private void addAddress(
            HttpServletRequest request,
            HttpServletResponse response,
            Account user)
            throws IOException {

        HttpSession session = request.getSession();

        String submittedToken = request.getParameter(
                "addressAddToken"
        );

        synchronized (session) {

            Object expectedToken = session.getAttribute(
                    "addressAddToken"
            );

            if (!(expectedToken instanceof String)
                    || submittedToken == null
                    || !expectedToken.equals(submittedToken)) {

                session.setAttribute(
                        "checkoutError",
                        "Yêu cầu thêm địa chỉ đã được xử lý "
                        + "hoặc hết hạn."
                );

                redirectToCheckout(request, response);
                return;
            }

            // Token chỉ sử dụng một lần.
            session.removeAttribute("addressAddToken");
        }

        session.removeAttribute("checkoutMessage");
        session.removeAttribute("checkoutError");

        String name = request.getParameter("recipientName");

        String phone = request.getParameter("phoneNumber");

        String line = request.getParameter("addressLine");

        if (!validAddressInput(name, phone, line)) {

            session.setAttribute(
                    "checkoutError",
                    "Thông tin địa chỉ không hợp lệ."
            );

            redirectToCheckout(request, response);
            return;
        }

        int newId = addressDAO.insertAddress(
                user.getAccountId(),
                name.trim(),
                phone.trim(),
                line.trim()
        );

        if (newId <= 0) {

            session.setAttribute(
                    "checkoutError",
                    "Không thể thêm địa chỉ."
            );

            redirectToCheckout(request, response);
            return;
        }

        // Lưu địa chỉ vừa tạo làm địa chỉ đang chọn.
        session.setAttribute(
                "selectedAddressId",
                newId
        );

        try {

            if (!addressDAO.setDefaultAddress(
                    newId,
                    user.getAccountId())) {

                throw new SQLException(
                        "Không lưu được địa chỉ mặc định."
                );
            }

            session.setAttribute(
                    "checkoutMessage",
                    "Đã thêm địa chỉ thành công."
            );

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Không lưu được địa chỉ mặc định mới.",
                    ex
            );

            session.setAttribute(
                    "checkoutError",
                    "Đã thêm địa chỉ nhưng chưa lưu được "
                    + "địa chỉ mặc định. "
                    + "Vui lòng chọn lại địa chỉ."
            );
        }

        redirectToCheckout(request, response);
    }

    // =========================================
    // 5. SELECT ADDRESS
    // =========================================
    private void selectAddress(
            HttpServletRequest request,
            HttpServletResponse response,
            Account user)
            throws IOException {

        HttpSession session = request.getSession();

        if (!validAddressActionToken(request, session)) {

            sendJsonError(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "Yêu cầu chọn địa chỉ không hợp lệ."
            );

            return;
        }

        int addressId = parsePositiveInt(
                request.getParameter("addressId")
        );

        if (addressId <= 0) {

            sendJsonError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "ID địa chỉ không hợp lệ."
            );

            return;
        }

        synchronized (session) {

            Address address = addressDAO.getAddressById(
                    addressId,
                    user.getAccountId()
            );

            if (address == null) {

                sendJsonError(
                        response,
                        HttpServletResponse.SC_NOT_FOUND,
                        "Địa chỉ không tồn tại hoặc đã bị xóa."
                );

                return;
            }

            try {

                if (!addressDAO.setDefaultAddress(
                        addressId,
                        user.getAccountId())) {

                    sendJsonError(
                            response,
                            HttpServletResponse.SC_NOT_FOUND,
                            "Địa chỉ không còn khả dụng."
                    );

                    return;
                }

                session.setAttribute(
                        "selectedAddressId",
                        addressId
                );

                address.setDefaultAddress(true);

                sendSelectedAddressJson(
                        response,
                        addressId,
                        address
                );

            } catch (SQLException ex) {

                LOGGER.log(
                        Level.SEVERE,
                        "Không lưu được địa chỉ Checkout.",
                        ex
                );

                sendJsonError(
                        response,
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Chưa lưu được địa chỉ đã chọn. "
                        + "Vui lòng thử lại."
                );
            }
        }
    }

    // =========================================
    // 6. EDIT ADDRESS
    // =========================================
    private void editAddress(
            HttpServletRequest request,
            HttpServletResponse response,
            Account user)
            throws IOException {

        HttpSession session = request.getSession();

        if (!validAddressActionToken(request, session)) {

            sendJsonError(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "Yêu cầu sửa địa chỉ không hợp lệ. "
                    + "Vui lòng tải lại trang."
            );

            return;
        }

        int addressId = parsePositiveInt(
                request.getParameter("addressId")
        );

        String name = request.getParameter("recipientName");

        String phone = request.getParameter("phoneNumber");

        String line = request.getParameter("addressLine");

        if (addressId <= 0
                || !validAddressInput(name, phone, line)) {

            sendJsonError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Nhập đủ tên (tối đa 100 ký tự), "
                    + "số điện thoại 9–11 chữ số và địa chỉ."
            );

            return;
        }

        synchronized (session) {

            try {

                boolean updated = addressDAO.updateAddress(
                        addressId,
                        user.getAccountId(),
                        name.trim(),
                        phone.trim(),
                        line.trim()
                );

                if (!updated) {

                    sendJsonError(
                            response,
                            HttpServletResponse.SC_NOT_FOUND,
                            "Địa chỉ không tồn tại hoặc đã bị xóa."
                    );

                    return;
                }

                response.setContentType(
                        "application/json;charset=UTF-8"
                );

                String json
                        = "{\"success\":true,"
                        + "\"address\":{"
                        + "\"addressId\":" + addressId + ","
                        + "\"recipientName\":\""
                        + jsonEscape(name.trim()) + "\","
                        + "\"phoneNumber\":\""
                        + jsonEscape(phone.trim()) + "\","
                        + "\"addressLine\":\""
                        + jsonEscape(line.trim()) + "\"}}";

                response.getWriter().write(json);

            } catch (SQLException ex) {

                LOGGER.log(
                        Level.SEVERE,
                        "Lỗi sửa địa chỉ.",
                        ex
                );

                sendJsonError(
                        response,
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Không thể lưu địa chỉ. "
                        + "Vui lòng thử lại."
                );
            }
        }
    }

    // =========================================
    // 7. DELETE ADDRESS
    // =========================================
    private void deleteAddress(
            HttpServletRequest request,
            HttpServletResponse response,
            Account user)
            throws IOException {

        HttpSession session = request.getSession();

        if (!validAddressActionToken(request, session)) {

            sendJsonError(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "Yêu cầu xóa địa chỉ không hợp lệ."
            );

            return;
        }

        int addressId = parsePositiveInt(
                request.getParameter("addressId")
        );

        if (addressId <= 0) {

            sendJsonError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "ID địa chỉ không hợp lệ."
            );

            return;
        }

        synchronized (session) {

            Object selected = session.getAttribute(
                    "selectedAddressId"
            );

            // Không xóa địa chỉ đang dùng cho Checkout.
            if (selected instanceof Integer
                    && ((Integer) selected).intValue()
                    == addressId) {

                sendJsonError(
                        response,
                        HttpServletResponse.SC_CONFLICT,
                        "Không thể xóa địa chỉ đang chọn. "
                        + "Vui lòng chọn và xác nhận "
                        + "địa chỉ khác trước."
                );

                return;
            }

            boolean deleted = addressDAO.deleteAddress(
                    addressId,
                    user.getAccountId()
            );

            if (!deleted) {

                sendJsonError(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Không thể xóa địa chỉ này."
                );

                return;
            }

            response.setContentType(
                    "application/json;charset=UTF-8"
            );

            response.getWriter().write(
                    "{\"success\":true,\"deletedId\":"
                    + addressId + "}"
            );
        }
    }

    // =========================================
    // 8. APPLY VOUCHER
    // =========================================
    private void applyVoucher(
            HttpServletRequest request,
            HttpServletResponse response,
            Customer user)
            throws IOException {

        HttpSession session = request.getSession();

        session.removeAttribute("checkoutMessage");
        session.removeAttribute("checkoutError");

        String code = request.getParameter("voucherCode");

        if (code == null
                || code.trim().isEmpty()
                || code.trim().length() > 50) {

            session.setAttribute(
                    "checkoutError",
                    "Vui lòng chọn Voucher hợp lệ."
            );

            redirectToCheckout(request, response);
            return;
        }

        int customerId = user.getCustomerId();

        List<Integer> selectedIds = getSelectedIds(session);

        if (selectedIds.isEmpty()) {

            rejectSelection(
                    request,
                    response,
                    "Vui lòng chọn sản phẩm cần đặt hàng."
            );

            return;
        }

        // Lấy lại giá và số lượng hiện tại từ Database.
        List<CartItem> items = cartDAO.getCartItemsByIds(
                customerId,
                selectedIds
        );

        if (items == null
                || items.isEmpty()
                || items.size() != selectedIds.size()) {

            rejectSelection(
                    request,
                    response,
                    "Giỏ hàng đã thay đổi. "
                    + "Vui lòng chọn lại sản phẩm."
            );

            return;
        }

        for (CartItem item : items) {

            if (!item.isPurchasable()) {

                rejectSelection(
                        request,
                        response,
                        "Một số sản phẩm không còn khả dụng "
                        + "hoặc không đủ tồn kho."
                );

                return;
            }
        }

        BigDecimal subtotal = calculateSubtotal(items);

        // VoucherDAO nhận Account ID.
        Voucher voucher = voucherDAO.getValidVoucher(
                code.trim(),
                subtotal.doubleValue(),
                user.getAccountId()
        );

        if (voucher == null) {

            session.removeAttribute("appliedVoucher");

            session.setAttribute(
                    "checkoutError",
                    "Voucher không hợp lệ, "
                    + "chưa đủ điều kiện hoặc đã hết lượt."
            );

        } else {

            // Chỉ lưu Voucher vào Session.
            // Chưa ghi VOUCHER_USAGE.
            session.setAttribute(
                    "appliedVoucher",
                    voucher
            );

            session.setAttribute(
                    "checkoutMessage",
                    "Áp dụng Voucher "
                    + voucher.getCode()
                    + " thành công."
            );
        }

        redirectToCheckout(request, response);
    }

    // =========================================
    // 9. REMOVE VOUCHER
    // =========================================
    private void removeVoucher(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession();

        session.removeAttribute("appliedVoucher");
        session.removeAttribute("checkoutError");

        session.setAttribute(
                "checkoutMessage",
                "Đã bỏ Voucher."
        );

        redirectToCheckout(request, response);
    }

    // =========================================
    // 10. PLACE ORDER
    // =========================================
    private void placeOrder(
            HttpServletRequest request,
            HttpServletResponse response,
            Account user)
            throws IOException {

        // Chỉ mở khi OrderService và Inventory
        // đã được kiểm thử đầy đủ.
        if (!PLACE_ORDER_ENABLED) {

            response.sendError(
                    HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Chức năng đặt hàng đang được cập nhật."
            );

            return;
        }

        HttpSession session = request.getSession(false);

        if (session == null) {
            redirectToLogin(request, response);
            return;
        }

        synchronized (session) {

            // Kiểm tra lại token trước khi tạo đơn.
            if (!validCheckoutToken(request)) {

                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Phiên đặt hàng không hợp lệ."
                );

                return;
            }

            session.removeAttribute("checkoutError");
            session.removeAttribute("checkoutMessage");

            int accountId = user.getAccountId();

            int addressId = parsePositiveInt(
                    request.getParameter("addressId")
            );

            if (addressId <= 0) {

                session.setAttribute(
                        "checkoutError",
                        "Vui lòng chọn địa chỉ giao hàng."
                );

                redirectToCheckout(request, response);
                return;
            }

            String paymentMethod
                    = request.getParameter("paymentMethod");

            if (!"COD".equals(paymentMethod)
                    && !"VNPAY".equals(paymentMethod)) {

                session.setAttribute(
                        "checkoutError",
                        "Phương thức thanh toán không hợp lệ."
                );

                redirectToCheckout(request, response);
                return;
            }

            if ("VNPAY".equals(paymentMethod)
                    && (!PaymentDAO.isPaymentEnabled()
                    || !PaymentGateway.available("VNPAY"))) {

                session.setAttribute(
                        "checkoutError",
                        "Thanh toán VNPay hiện chưa khả dụng."
                );

                redirectToCheckout(request, response);
                return;
            }

            List<Integer> selectedIds
                    = getSelectedIds(session);

            if (selectedIds.isEmpty()) {

                rejectSelection(
                        request,
                        response,
                        "Vui lòng chọn sản phẩm cần đặt hàng."
                );

                return;
            }

            String checkoutToken
                    = request.getParameter("checkoutToken");

            // Lấy Voucher từ Session,
            // không tin tưởng giá giảm do Client gửi lên.
            Object value = session.getAttribute("appliedVoucher");

            String voucherCode = value instanceof Voucher
                    ? ((Voucher) value).getCode()
                    : null;

            try {

                // OrderService tiếp tục kiểm tra địa chỉ,
                // giá bán, tồn kho, Voucher và quyền sở hữu.
                int orderId = orderService.placeOrder(
                        accountId,
                        addressId,
                        checkoutToken,
                        voucherCode,
                        selectedIds,
                        paymentMethod
                );

                if (orderId <= 0) {

                    throw new SQLException(
                            "Không nhận được mã đơn hàng."
                    );
                }

                // Chỉ xóa dữ liệu Checkout sau khi
                // Transaction tạo đơn đã commit.
                session.removeAttribute("checkoutSelectedItemIds");
                session.removeAttribute("appliedVoucher");
                session.removeAttribute("checkoutToken");
                session.removeAttribute("checkoutError");
                session.removeAttribute("checkoutMessage");

                redirectAfterOrder(request, response, accountId, orderId, paymentMethod);

            } catch (IllegalArgumentException
                    | IllegalStateException ex) {

                session.setAttribute(
                        "checkoutError",
                        ex.getMessage()
                );

                redirectToCheckout(request, response);

            } catch (SQLException ex) {

                LOGGER.log(
                        Level.SEVERE,
                        "Lỗi tạo đơn hàng.",
                        ex
                );

                session.setAttribute(
                        "checkoutError",
                        "Chưa xác nhận được kết quả đặt hàng. "
                        + "Vui lòng kiểm tra lịch sử đơn hàng "
                        + "trước khi thử lại."
                );

                redirectToCheckout(request, response);
            }
        }
    }

    /**
     * UC-8.1 / UC-10: Redirect only after the order transaction has committed.
     * If VNPay cannot start, keep the same order available for retry.
     */
    private void redirectAfterOrder(HttpServletRequest request, HttpServletResponse response,
            int accountId, int orderId, String paymentMethod) {
        String destination;
        if ("VNPAY".equals(paymentMethod)) {
            try {
                destination = payments.getOrCreatePaymentUrl(
                        accountId, orderId, request.getRemoteAddr());
            } catch (SQLException | RuntimeException ex) {
                LOGGER.log(Level.WARNING, "Không mở được VNPay cho đơn " + orderId, ex);
                request.getSession().setAttribute("paymentError",
                        "Đơn đã được tạo nhưng chưa mở được VNPay. Vui lòng thử lại sau 30 giây.");
                destination = request.getContextPath() + "/payment?id=" + orderId;
            }
        } else {
            destination = request.getContextPath() + "/order-success?id=" + orderId;
        }

        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", destination);
    }

    // =========================================
    // 11. GET SELECTED IDS
    // =========================================
    private List<Integer> getSelectedIds(
            HttpSession session) {

        Object value = session.getAttribute(
                "checkoutSelectedItemIds"
        );

        List<Integer> result = new ArrayList<>();

        if (!(value instanceof List<?>)) {
            return result;
        }

        for (Object item : (List<?>) value) {

            if (item instanceof Integer) {

                Integer id = (Integer) item;

                if (id > 0 && !result.contains(id)) {

                    result.add(id);
                }
            }
        }

        return result;
    }

    // =========================================
    // 12. CALCULATE SUBTOTAL
    // =========================================
    private BigDecimal calculateSubtotal(
            List<CartItem> items) {

        BigDecimal total = BigDecimal.ZERO;

        if (items == null) {
            return total;
        }

        for (CartItem item : items) {

            total = total.add(
                    item.getSubtotal()
            );
        }

        return total;
    }

    // =========================================
    // 13. VALIDATE ADDRESS INPUT
    // =========================================
    private boolean validAddressInput(
            String name,
            String phone,
            String line) {

        return name != null
                && !name.trim().isEmpty()
                && name.trim().length() <= 100
                && phone != null
                && phone.trim().matches("[0-9]{9,11}")
                && line != null
                && !line.trim().isEmpty();
    }

    // =========================================
    // 14. CREATE CHECKOUT TOKENS
    // =========================================
    private void ensureCheckoutTokens(
            HttpSession session) {

        synchronized (session) {

            if (!(session.getAttribute(
                    "addressAddToken") instanceof String)) {

                session.setAttribute(
                        "addressAddToken",
                        UUID.randomUUID().toString()
                );
            }

            if (!(session.getAttribute(
                    "addressActionToken") instanceof String)) {

                session.setAttribute(
                        "addressActionToken",
                        UUID.randomUUID().toString()
                );
            }

            if (!(session.getAttribute(
                    "checkoutToken") instanceof String)) {

                session.setAttribute(
                        "checkoutToken",
                        UUID.randomUUID().toString()
                );
            }
        }
    }

    // =========================================
    // 15. VALIDATE CHECKOUT TOKEN
    // =========================================
    private boolean validCheckoutToken(
            HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return false;
        }

        Object expected = session.getAttribute(
                "checkoutToken"
        );

        String submitted = request.getParameter(
                "checkoutToken"
        );

        return expected instanceof String
                && submitted != null
                && expected.equals(submitted);
    }

    // =========================================
    // 16. VALIDATE ADDRESS ACTION TOKEN
    // =========================================
    private boolean validAddressActionToken(
            HttpServletRequest request,
            HttpSession session) {

        String submitted = request.getParameter(
                "addressActionToken"
        );

        Object expected = session.getAttribute(
                "addressActionToken"
        );

        return submitted != null
                && expected instanceof String
                && submitted.equals(expected);
    }

    // =========================================
    // 17. REJECT INVALID CHECKOUT SELECTION
    // =========================================
    private void rejectSelection(
            HttpServletRequest request,
            HttpServletResponse response,
            String message)
            throws IOException {

        HttpSession session = request.getSession();

        session.setAttribute(
                "checkoutSelectedItemIds",
                new ArrayList<Integer>()
        );

        session.removeAttribute("appliedVoucher");
        session.removeAttribute("checkoutToken");
        session.removeAttribute("checkoutMessage");
        session.removeAttribute("checkoutError");
        session.removeAttribute("successMessage");

        session.setAttribute(
                "errorMessage",
                message
        );

        response.sendRedirect(
                request.getContextPath() + "/cart"
        );
    }

    // =========================================
    // 18. SEND SELECTED ADDRESS JSON
    // =========================================
    private void sendSelectedAddressJson(
            HttpServletResponse response,
            int addressId,
            Address address)
            throws IOException {

        response.setContentType(
                "application/json;charset=UTF-8"
        );

        String json
                = "{\"success\":true,"
                + "\"selectedAddress\":{"
                + "\"addressId\":" + addressId + ","
                + "\"recipientName\":\""
                + jsonEscape(address.getRecipientName()) + "\","
                + "\"phoneNumber\":\""
                + jsonEscape(address.getPhoneNumber()) + "\","
                + "\"addressLine\":\""
                + jsonEscape(address.getAddressLine()) + "\","
                + "\"defaultAddress\":"
                + address.isDefaultAddress() + "}}";

        response.getWriter().write(json);
    }

    // =========================================
    // 19. SEND JSON ERROR
    // =========================================
    private void sendJsonError(
            HttpServletResponse response,
            int status,
            String message)
            throws IOException {

        response.setStatus(status);

        response.setContentType(
                "application/json;charset=UTF-8"
        );

        response.getWriter().write(
                "{\"success\":false,\"message\":\""
                + jsonEscape(message) + "\"}"
        );
    }

    // =========================================
    // 20. JSON ESCAPE
    // =========================================
    private String jsonEscape(String value) {

        if (value == null) {
            return "";
        }

        StringBuilder result = new StringBuilder();

        for (char c : value.toCharArray()) {

            switch (c) {

                case '"':
                    result.append("\\\"");
                    break;

                case '\\':
                    result.append("\\\\");
                    break;

                case '\n':
                    result.append("\\n");
                    break;

                case '\r':
                    result.append("\\r");
                    break;

                case '\t':
                    result.append("\\t");
                    break;

                default:

                    if (c < 0x20) {

                        result.append(
                                String.format(
                                        "\\u%04x",
                                        (int) c
                                )
                        );

                    } else {

                        result.append(c);
                    }

                    break;
            }
        }

        return result.toString();
    }

    // =========================================
    // 21. PARSE POSITIVE INTEGER
    // =========================================
    private int parsePositiveInt(String value) {

        if (value == null) {
            return -1;
        }

        try {

            int id = Integer.parseInt(value.trim());

            return id > 0 ? id : -1;

        } catch (NumberFormatException ex) {

            return -1;
        }
    }

    // =========================================
    // 22. CHECK CUSTOMER PERMISSION
    // =========================================
    private Customer authorizeCustomer(
            HttpServletRequest request,
            HttpServletResponse response,
            boolean ajaxAction)
            throws IOException {

        HttpSession session = request.getSession(false);

        Object value = session == null
                ? null
                : session.getAttribute("loggedInUser");

        // Chưa đăng nhập.
        if (!(value instanceof Customer)) {

            if (ajaxAction) {

                sendJsonError(
                        response,
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "Phiên đăng nhập đã hết hạn. "
                        + "Vui lòng đăng nhập lại."
                );

            } else {

                redirectToLogin(request, response);
            }

            return null;
        }

        Customer user = (Customer) value;

        // Không phải Customer hợp lệ.
        if (!user.isActive()
                || !user.isCustomer()
                || user.getCustomerId() <= 0) {

            if (ajaxAction) {

                sendJsonError(
                        response,
                        HttpServletResponse.SC_FORBIDDEN,
                        "Chỉ Customer được sử dụng Checkout."
                );

            } else {

                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Chỉ Customer được sử dụng Checkout."
                );
            }

            return null;
        }

        return user;
    }

    // =========================================
    // 23. REDIRECT TO LOGIN
    // =========================================
    private void redirectToLogin(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        request.getSession().setAttribute(
                "redirectUrl",
                request.getContextPath() + "/checkout"
        );

        response.sendRedirect(
                request.getContextPath() + "/login"
        );
    }

    private void redirectToCheckout(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        String url = request.getContextPath()
                + "/checkout";

        response.setStatus(
                HttpServletResponse.SC_SEE_OTHER
        );

        response.setHeader(
                "Location",
                response.encodeRedirectURL(url)
        );
    }
}
