package controller;

import com.google.gson.JsonObject;
import dao.AddressDAO;
import dao.CartDAO;
import dao.VoucherDAO;
import dao.PaymentDAO;
import model.Address;
import model.CartProduct;
import model.Voucher;
import model.Customer;
import model.Order;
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

@WebServlet(name = "CheckoutServlet", urlPatterns = {"/checkout"})
public class CheckoutServlet extends HttpServlet {

    private static final boolean PLACE_ORDER_ENABLED = true;

    private static final Logger LOGGER =
            Logger.getLogger(CheckoutServlet.class.getName());

    private final CartDAO cartDAO = new CartDAO();
    private final AddressDAO addressDAO = new AddressDAO();
    private final VoucherDAO voucherDAO = new VoucherDAO();
    private final OrderService orderService = new OrderService();
    private final PaymentDAO payments = new PaymentDAO();

    /**
     * UC-8.1 (BR-03, BR-02) opens checkout for the customer authenticated by the access filter.
     */
    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Customer user =
                (Customer) request.getAttribute("authenticatedCustomer");

        showCheckout(request, response, user);
    }

    /**
     * UC-8.1 routes address, voucher and order actions. Each action checks its own token so a
     * repeated order submission can recover the saved order.
     */
    @Override
    protected void doPost(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        String action = request.getParameter("action");

        Customer user =
                (Customer) request.getAttribute("authenticatedCustomer");

        boolean checkoutAction = "applyVoucher".equals(action)
                || "removeVoucher".equals(action);

        boolean addressAction = "selectAddress".equals(action)
                || "editAddress".equals(action)
                || "deleteAddress".equals(action);

        if (checkoutAction && !validToken(request, "checkoutToken")) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Phiên Checkout không hợp lệ. Vui lòng tải lại trang.");

        } else if (addressAction
                && !validToken(request, "addressActionToken")) {

            sendJsonError(response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "Yêu cầu địa chỉ không hợp lệ. Vui lòng tải lại trang.");

        } else if ("addAddress".equals(action)) {
            addAddress(request, response, user);

        } else if ("selectAddress".equals(action)) {
            selectAddress(request, response, user);

        } else if ("editAddress".equals(action)) {
            editAddress(request, response, user);

        } else if ("deleteAddress".equals(action)) {
            deleteAddress(request, response, user);

        } else if ("applyVoucher".equals(action)) {
            applyVoucher(request, response, user);

        } else if ("removeVoucher".equals(action)) {
            removeVoucher(request, response);

        } else if ("placeOrder".equals(action)) {
            placeOrder(request, response, user);

        } else {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Action không hợp lệ.");
        }
    }

    /**
     * UC-8.1 (BR-03, BR-11, BR-12, BR-22) loads the selected cart lines and delivery address,
     * recalculates the payable amount and displays any ordering restriction.
     */
    private void showCheckout(HttpServletRequest request,
            HttpServletResponse response, Customer user)
            throws ServletException, IOException {

        int accountId = user.getAccountId();

        HttpSession session = request.getSession();

        List<CartProduct> cartItems =
                loadSelectedItems(request, response, user);

        if (!cartItems.isEmpty()) {

            ensureCheckoutTokens(session);

            List<Address> addresses =
                    addressDAO.getAddressesByUser(accountId);

            if (addresses == null) {
                addresses = new ArrayList<>();
            }

            Address selectedAddress = null;

            Object savedId =
                    session.getAttribute("selectedAddressId");

            if (savedId instanceof Integer) {

                selectedAddress = addressDAO.getAddressById(
                        (Integer) savedId, accountId);
            }

            // Prefer the selected address, then the default, then the first available address.
            if (selectedAddress == null) {

                for (Address address : addresses) {

                    if (selectedAddress == null
                            && address.isDefaultAddress()) {

                        selectedAddress = address;
                    }
                }
            }

            if (selectedAddress == null && !addresses.isEmpty()) {
                selectedAddress = addresses.get(0);
            }

            if (selectedAddress != null) {

                session.setAttribute("selectedAddressId",
                        selectedAddress.getAddressId());

            } else {

                session.removeAttribute("selectedAddressId");
            }

            // BR-12 calculates shipping before any voucher discount.
            BigDecimal subtotal = calculateSubtotal(cartItems);

            BigDecimal shippingFee =
                    OrderService.calculateShippingFee(subtotal);

            BigDecimal discount = BigDecimal.ZERO;

            // BR-13 requires a fresh eligibility check when the cart changes.
            Object voucherValue =
                    session.getAttribute("appliedVoucher");

            Voucher appliedVoucher = voucherValue instanceof Voucher
                    ? (Voucher) voucherValue : null;

            if (appliedVoucher != null) {

                Voucher valid = voucherDAO.getValidVoucher(
                        appliedVoucher.getCode(),
                        subtotal.doubleValue(),
                        accountId);

                if (valid != null) {

                    appliedVoucher = valid;

                    Double maxDiscount = valid.getMaxDiscount();

                    discount = OrderService.calculateVoucherDiscount(
                            subtotal,
                            valid.getDiscountType(),
                            BigDecimal.valueOf(valid.getDiscountValue()),
                            maxDiscount == null
                                    ? null
                                    : BigDecimal.valueOf(maxDiscount));

                    session.setAttribute("appliedVoucher", valid);

                } else {

                    appliedVoucher = null;

                    session.removeAttribute("appliedVoucher");
                    session.removeAttribute("checkoutMessage");

                    session.setAttribute("checkoutError",
                            "Voucher đã chọn không còn phù hợp "
                            + "với đơn hàng này.");
                }
            }

            List<Voucher> availableVouchers =
                    voucherDAO.getAvailableVouchers(
                            subtotal.doubleValue(), accountId);

            request.setAttribute("cartItems", cartItems);
            request.setAttribute("addresses", addresses);
            request.setAttribute("selectedAddress", selectedAddress);
            request.setAttribute("selectedAddressSupported", selectedAddress != null
                    && OrderService.supportsAddress(selectedAddress.getAddressLine()));
            request.setAttribute("availableVouchers", availableVouchers);
            request.setAttribute("appliedVoucher", appliedVoucher);
            request.setAttribute("subtotal", subtotal);
            request.setAttribute("shippingFee", shippingFee);
            request.setAttribute("discount", discount);

            BigDecimal total = OrderService.calculateTotalAmount(subtotal, shippingFee, discount);
            request.setAttribute("totalAmount", total);
            List<String> reviewed = new ArrayList<>();
            for (CartProduct item : cartItems) {
                reviewed.add(OrderService.checkoutLine(item.getCartItemId(), item.getVariantId(),
                        item.getQuantity(), item.getPriceAmount()));
            }
            request.setAttribute("reviewedCart", OrderService.checkoutSummary(reviewed, total));

            String orderingRestriction = null;

            if (!PLACE_ORDER_ENABLED) {

                orderingRestriction =
                        "Chức năng đặt hàng đang được cập nhật.";

            } else {

                try {

                    orderingRestriction =
                            orderService.orderingRestriction(accountId);

                } catch (SQLException ex) {

                    LOGGER.log(Level.SEVERE,
                            "Không thể kiểm tra chính sách đặt hàng.", ex);

                    orderingRestriction =
                            "Chưa thể kiểm tra điều kiện đặt hàng. "
                            + "Vui lòng thử lại sau.";
                }
            }

            request.setAttribute(
                    "orderingRestriction", orderingRestriction);

            request.setAttribute("placeOrderEnabled",
                    PLACE_ORDER_ENABLED && orderingRestriction == null);

            request.setAttribute("vnpayAvailable",
                    PaymentDAO.isPaymentEnabled()
                    && PaymentGateway.available("VNPAY"));

            request.getRequestDispatcher(
                    "/WEB-INF/checkout/checkout.jsp")
                    .forward(request, response);
        }
    }

    /**
     * UC-8.1 AF05 consumes the add-address token once and selects the new delivery address for
     * this customer.
     */
    private void addAddress(HttpServletRequest request,
            HttpServletResponse response, Customer user)
            throws IOException {

        HttpSession session = request.getSession();

        boolean validAddToken;

        synchronized (session) {

            validAddToken = validToken(request, "addressAddToken");

            if (!validAddToken) {

                session.setAttribute("checkoutError",
                        "Yêu cầu thêm địa chỉ đã được xử lý hoặc hết hạn.");

                redirectToCheckout(request, response);

            } else {

                session.removeAttribute("addressAddToken");
            }
        }

        if (validAddToken) {

            session.removeAttribute("checkoutMessage");
            session.removeAttribute("checkoutError");

            String name = request.getParameter("recipientName");
            String phone = request.getParameter("phoneNumber");
            String line = OrderService.deliveryAddress(request.getParameter("addressLine"), request.getParameter("deliveryCity"));

            if (!OrderService.supportsAddress(line)) {
                session.setAttribute("checkoutError", "Vui lòng chọn Cần Thơ và nhập địa chỉ đường, số nhà.");
            } else if (!validAddressInput(name, phone, line)) {

                session.setAttribute("checkoutError",
                        "Thông tin địa chỉ không hợp lệ.");

            } else {

                int newId = addressDAO.insertAddress(
                        user.getAccountId(),
                        name.trim(),
                        phone.trim(),
                        line.trim());

                if (newId <= 0) {

                    session.setAttribute("checkoutError",
                            "Không thể thêm địa chỉ.");

                } else {

                    session.setAttribute("selectedAddressId", newId);

                    try {

                        if (!addressDAO.setDefaultAddress(
                                newId, user.getAccountId())) {

                            throw new SQLException(
                                    "Không lưu được địa chỉ mặc định.");
                        }

                        session.setAttribute("checkoutMessage",
                                "Đã thêm địa chỉ thành công.");

                    } catch (SQLException ex) {

                        LOGGER.log(Level.SEVERE,
                                "Không lưu được địa chỉ mặc định mới.", ex);

                        session.setAttribute("checkoutError",
                                "Đã thêm địa chỉ nhưng chưa lưu được "
                                + "địa chỉ mặc định. Vui lòng chọn lại địa chỉ.");
                    }
                }
            }

            redirectToCheckout(request, response);
        }
    }

    /**
     * UC-8.1 (BR-03) verifies ownership and saves the chosen delivery address as the customer's
     * default before updating the session.
     */
    private void selectAddress(HttpServletRequest request,
            HttpServletResponse response, Customer user)
            throws IOException {

        HttpSession session = request.getSession();

        int addressId = parsePositiveInt(
                request.getParameter("addressId"));

        if (addressId <= 0) {

            sendJsonError(response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "ID địa chỉ không hợp lệ.");

        } else {

            synchronized (session) {

                Address address = addressDAO.getAddressById(
                        addressId, user.getAccountId());

                if (address != null && !OrderService.supportsAddress(address.getAddressLine())) {
                    sendJsonError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "OECS chỉ giao tại Cần Thơ. Vui lòng chọn địa chỉ khác.");
                    return;
                }
                if (address == null) {

                    sendJsonError(response,
                            HttpServletResponse.SC_NOT_FOUND,
                            "Địa chỉ không tồn tại hoặc đã bị xóa.");

                } else {

                    try {

                        if (!addressDAO.setDefaultAddress(
                                addressId, user.getAccountId())) {

                            sendJsonError(response,
                                    HttpServletResponse.SC_NOT_FOUND,
                                    "Địa chỉ không còn khả dụng.");

                        } else {

                            session.setAttribute(
                                    "selectedAddressId", addressId);

                            address.setDefaultAddress(true);

                            sendSelectedAddressJson(
                                    response, addressId, address);
                        }

                    } catch (SQLException ex) {

                        LOGGER.log(Level.SEVERE,
                                "Không lưu được địa chỉ Checkout.", ex);

                        sendJsonError(response,
                                HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                                "Chưa lưu được địa chỉ đã chọn. "
                                + "Vui lòng thử lại.");
                    }
                }
            }
        }
    }

    /**
     * UC-8.1 AF05 (BR-03) validates the delivery details and updates only an address owned by the
     * signed-in customer.
     */
    private void editAddress(HttpServletRequest request,
            HttpServletResponse response, Customer user)
            throws IOException {

        HttpSession session = request.getSession();

        int addressId = parsePositiveInt(
                request.getParameter("addressId"));

        String name = request.getParameter("recipientName");
        String phone = request.getParameter("phoneNumber");
        String line = OrderService.deliveryAddress(request.getParameter("addressLine"), request.getParameter("deliveryCity"));

        if (!OrderService.supportsAddress(line)) {
            sendJsonError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Vui lòng chọn Cần Thơ và nhập địa chỉ đường, số nhà.");
        } else if (addressId <= 0 || !validAddressInput(name, phone, line)) {

            sendJsonError(response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Nhập đủ tên (tối đa 100 ký tự), "
                    + "số điện thoại 9–11 chữ số và địa chỉ.");

        } else {

            synchronized (session) {

                try {

                    boolean updated = addressDAO.updateAddress(
                            addressId,
                            user.getAccountId(),
                            name.trim(),
                            phone.trim(),
                            line.trim());

                    if (!updated) {

                        sendJsonError(response,
                                HttpServletResponse.SC_NOT_FOUND,
                                "Địa chỉ không tồn tại hoặc đã bị xóa.");

                    } else {

                        JsonObject result = new JsonObject();

                        result.addProperty("success", true);

                        result.add("address",
                                addressJson(addressId, name.trim(),
                                        phone.trim(), line.trim()));

                        sendJson(response, result);
                    }

                } catch (SQLException ex) {

                    LOGGER.log(Level.SEVERE,
                            "Lỗi sửa địa chỉ.", ex);

                    sendJsonError(response,
                            HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                            "Không thể lưu địa chỉ. Vui lòng thử lại.");
                }
            }
        }
    }

    /**
     * UC-8.1 (BR-03) prevents removal of the selected delivery address and limits deletion to the
     * customer's own addresses.
     */
    private void deleteAddress(HttpServletRequest request,
            HttpServletResponse response, Customer user)
            throws IOException {

        HttpSession session = request.getSession();

        int addressId = parsePositiveInt(
                request.getParameter("addressId"));

        if (addressId <= 0) {

            sendJsonError(response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "ID địa chỉ không hợp lệ.");

        } else {

            synchronized (session) {

                Object selected =
                        session.getAttribute("selectedAddressId");

                if (selected instanceof Integer
                        && ((Integer) selected).intValue() == addressId) {

                    sendJsonError(response,
                            HttpServletResponse.SC_CONFLICT,
                            "Không thể xóa địa chỉ đang chọn. "
                            + "Vui lòng chọn và xác nhận địa chỉ khác trước.");

                } else {

                    boolean deleted = addressDAO.deleteAddress(
                            addressId, user.getAccountId());

                    if (!deleted) {

                        sendJsonError(response,
                                HttpServletResponse.SC_BAD_REQUEST,
                                "Không thể xóa địa chỉ này.");

                    } else {

                        JsonObject result = new JsonObject();

                        result.addProperty("success", true);
                        result.addProperty("deletedId", addressId);

                        sendJson(response, result);
                    }
                }
            }
        }
    }

    /**
     * UC-8.1 and UC-09 (BR-13) preview one eligible voucher for the selected items. Usage
     * is recorded only when the order is saved.
     */
    private void applyVoucher(HttpServletRequest request,
            HttpServletResponse response, Customer user)
            throws IOException {

        HttpSession session = request.getSession();

        session.removeAttribute("checkoutMessage");
        session.removeAttribute("checkoutError");

        String code = request.getParameter("voucherCode");

        if (code == null || code.trim().isEmpty()
                || code.trim().length() > 50) {

            session.setAttribute("checkoutError",
                    "Vui lòng chọn Voucher hợp lệ.");

            redirectToCheckout(request, response);

        } else {

            List<CartProduct> items =
                    loadSelectedItems(request, response, user);

            if (!items.isEmpty()) {

                BigDecimal subtotal = calculateSubtotal(items);

                Voucher voucher = voucherDAO.getValidVoucher(
                        code.trim(),
                        subtotal.doubleValue(),
                        user.getAccountId());

                if (voucher == null) {

                    session.removeAttribute("appliedVoucher");

                    session.setAttribute("checkoutError",
                            "Voucher không hợp lệ, "
                            + "chưa đủ điều kiện hoặc đã hết lượt.");

                } else {

                    session.setAttribute("appliedVoucher", voucher);

                    session.setAttribute("checkoutMessage",
                            "Áp dụng Voucher "
                            + voucher.getCode() + " thành công.");
                }

                redirectToCheckout(request, response);
            }
        }
    }

    /**
     * UC-09 (BR-13) clears the voucher selection so checkout can recalculate the total without a
     * discount.
     */
    private void removeVoucher(HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        HttpSession session = request.getSession();

        session.removeAttribute("appliedVoucher");
        session.removeAttribute("checkoutError");

        session.setAttribute("checkoutMessage", "Đã bỏ Voucher.");

        redirectToCheckout(request, response);
    }

    /**
     * UC-8.1 AF03 (BR-03) serializes submissions in the session. A previously used token can only
     * reopen an order owned by the same customer.
     */
    private void placeOrder(HttpServletRequest request, HttpServletResponse response, Customer user)
            throws IOException {
        if (!PLACE_ORDER_ENABLED) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            redirectToLogin(request, response);
            return;
        }
        synchronized (session) {
            if (validToken(request, "checkoutToken")) {
                validateAndPlaceOrder(request, response, user, session);
                return;
            }
            try {
                Order saved = orderService.findSubmittedOrder(
                        user.getAccountId(), request.getParameter("checkoutToken"));
                if (saved == null) {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN, "Vui lòng tải lại trang Checkout.");
                } else {
                    String status = saved.getOrderStatus();
                    String path = "PENDING_PAYMENT".equals(status) ? "/payment"
                            : "PENDING_CONFIRMATION".equals(status) ? "/order-success" : "/my-orders/detail";
                    response.setStatus(HttpServletResponse.SC_SEE_OTHER);
                    response.setHeader("Location", request.getContextPath() + path + "?id=" + saved.getOrderId());
                }
            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Cannot read submitted order", ex);
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Chưa thể kiểm tra đơn hàng.");
            }
        }
    }

    /**
     * UC-8.1 (BR-11) checks the delivery address ID, payment option and selected cart lines
     * before starting the order transaction.
     */
    private void validateAndPlaceOrder(
            HttpServletRequest request,
            HttpServletResponse response,
            Customer user,
            HttpSession session) throws IOException {

        session.removeAttribute("checkoutError");
        session.removeAttribute("checkoutMessage");

        int accountId = user.getAccountId();

        int addressId = parsePositiveInt(
                request.getParameter("addressId"));

        if (addressId <= 0) {

            session.setAttribute("checkoutError",
                    "Vui lòng chọn địa chỉ giao hàng.");

            redirectToCheckout(request, response);

        } else {

            String paymentMethod =
                    request.getParameter("paymentMethod");

            if (!"COD".equals(paymentMethod)
                    && !"VNPAY".equals(paymentMethod)) {

                session.setAttribute("checkoutError",
                        "Phương thức thanh toán không hợp lệ.");

                redirectToCheckout(request, response);

            } else {

                List<Integer> selectedIds = getSelectedIds(session);

                if (selectedIds.isEmpty()) {

                    rejectSelection(request, response,
                            "Vui lòng chọn sản phẩm cần đặt hàng.");

                } else {

                    submitOrder(request, response, session,
                            accountId, addressId,
                            selectedIds, paymentMethod);
                }
            }
        }
    }

    /**
     * UC-8.1 passes the reviewed cart to OrderService for comparison with locked database values.
     * Clear the checkout selection only after the transaction succeeds.
     */
    private void submitOrder(HttpServletRequest request,
            HttpServletResponse response,
            HttpSession session,
            int accountId,
            int addressId,
            List<Integer> selectedIds,
            String paymentMethod) throws IOException {

        String checkoutToken =
                request.getParameter("checkoutToken");

        Object value = session.getAttribute("appliedVoucher");

        String voucherCode = value instanceof Voucher
                ? ((Voucher) value).getCode() : null;

        try {

            Order saved = orderService.placeOrder(
                    accountId,
                    addressId,
                    checkoutToken,
                    voucherCode,
                    selectedIds,
                    paymentMethod, request.getParameter("reviewedCart"));

            session.removeAttribute("checkoutSelectedItemIds");
            session.removeAttribute("appliedVoucher");
            session.removeAttribute("checkoutToken");
            session.removeAttribute("checkoutError");
            session.removeAttribute("checkoutMessage");

            redirectAfterOrder(request, response, accountId, saved);

        } catch (IllegalArgumentException | IllegalStateException ex) {

            session.setAttribute("checkoutError", ex.getMessage());

            redirectToCheckout(request, response);

        } catch (SQLException ex) {

            LOGGER.log(Level.SEVERE,
                    "Lỗi tạo đơn hàng.", ex);

            session.setAttribute("checkoutError",
                    "Chưa xác nhận được kết quả đặt hàng. "
                    + "Vui lòng kiểm tra lịch sử đơn hàng trước khi thử lại.");

            redirectToCheckout(request, response);
        }
    }

    /**
     * UC-8.1 step 8 and AF09 (BR-17) start VNPay only for a pending order with a positive
     * balance. COD and zero-balance orders go to Order Success.
     */
    private void redirectAfterOrder(HttpServletRequest request, HttpServletResponse response,
            int accountId, Order saved) {
        int orderId = saved.getOrderId();
        String destination;
        if ("PENDING_PAYMENT".equals(saved.getOrderStatus()) && saved.getTotalAmount().signum() > 0) {

            try {

                destination = payments.getOrCreatePaymentUrl(
                        accountId, orderId, request.getRemoteAddr());

            } catch (SQLException | RuntimeException ex) {

                LOGGER.log(Level.WARNING,
                        "Không mở được VNPay cho đơn " + orderId, ex);

                request.getSession().setAttribute("paymentError",
                        "Đơn đã được tạo nhưng chưa mở được VNPay. "
                        + "Vui lòng thử lại sau 30 giây.");

                destination = request.getContextPath()
                        + "/payment?id=" + orderId;
            }

        } else {

            destination = request.getContextPath()
                    + "/order-success?id=" + orderId;
        }

        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", destination);
    }

    /**
     * UC-8.1 AF04 and AF06 (BR-03, BR-08) return the customer to the cart if any selected line is
     * missing or no longer purchasable.
     */
    private List<CartProduct> loadSelectedItems(
            HttpServletRequest request,
            HttpServletResponse response,
            Customer user) throws IOException {

        List<Integer> ids = getSelectedIds(request.getSession());

        if (ids.isEmpty()) {

            rejectSelection(request, response,
                    "Vui lòng chọn sản phẩm cần đặt hàng.");

            return List.of();
        }

        List<CartProduct> items =
                cartDAO.getCartItemsByIds(user.getCustomerId(), ids);

        if (items == null || items.size() != ids.size()) {

            rejectSelection(request, response,
                    "Giỏ hàng đã thay đổi. Vui lòng chọn lại sản phẩm.");

            return List.of();
        }

        for (CartProduct item : items) {

            if (!item.isPurchasable()) {

                rejectSelection(request, response,
                        "Sản phẩm " + item.getProductName()
                        + " không còn khả dụng hoặc không đủ tồn kho.");

                return List.of();
            }
        }

        return items;
    }

    private List<Integer> getSelectedIds(HttpSession session) {

        Object value =
                session.getAttribute("checkoutSelectedItemIds");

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

    private BigDecimal calculateSubtotal(List<CartProduct> items) {

        BigDecimal total = BigDecimal.ZERO;

        if (items == null) {
            return total;
        }

        for (CartProduct item : items) {
            total = total.add(item.getSubtotal());
        }

        return total;
    }

    private boolean validAddressInput(
            String name, String phone, String line) {

        return name != null
                && !name.trim().isEmpty()
                && name.trim().length() <= 100
                && phone != null
                && phone.trim().matches("[0-9]{9,11}")
                && line != null
                && !line.trim().isEmpty();
    }

    /**
     * UC-8.1 keeps the checkout token across page reloads and uses separate tokens for address
     * creation and other address changes.
     */
    private void ensureCheckoutTokens(HttpSession session) {

        synchronized (session) {

            for (String key : List.of(
                    "checkoutToken",
                    "addressAddToken",
                    "addressActionToken")) {

                if (!(session.getAttribute(key) instanceof String)) {

                    session.setAttribute(
                            key, UUID.randomUUID().toString());
                }
            }
        }
    }

    private boolean validToken(HttpServletRequest request, String key) {

        HttpSession session = request.getSession(false);

        Object expected = session == null
                ? null : session.getAttribute(key);

        return expected instanceof String
                && expected.equals(request.getParameter(key));
    }

    /**
     * UC-8.1 AF04 clears the stale selection, voucher and checkout token before returning the
     * customer to the cart.
     */
    private void rejectSelection(HttpServletRequest request,
            HttpServletResponse response, String message)
            throws IOException {

        HttpSession session = request.getSession();

        session.setAttribute(
                "checkoutSelectedItemIds", new ArrayList<Integer>());

        session.removeAttribute("appliedVoucher");
        session.removeAttribute("checkoutToken");
        session.removeAttribute("checkoutMessage");
        session.removeAttribute("checkoutError");
        session.removeAttribute("successMessage");

        session.setAttribute("errorMessage", message);

        response.sendRedirect(request.getContextPath() + "/cart");
    }

    private JsonObject addressJson(
            int id, String name, String phone, String line) {

        JsonObject address = new JsonObject();

        address.addProperty("addressId", id);
        address.addProperty("recipientName", name == null ? "" : name);
        address.addProperty("phoneNumber", phone == null ? "" : phone);
        address.addProperty("addressLine", line == null ? "" : line);

        return address;
    }

    private void sendSelectedAddressJson(HttpServletResponse response,
            int id, Address address) throws IOException {

        JsonObject selected = addressJson(
                id,
                address.getRecipientName(),
                address.getPhoneNumber(),
                address.getAddressLine());

        selected.addProperty(
                "defaultAddress", address.isDefaultAddress());

        JsonObject result = new JsonObject();

        result.addProperty("success", true);
        result.add("selectedAddress", selected);

        sendJson(response, result);
    }

    private void sendJsonError(HttpServletResponse response,
            int status, String message) throws IOException {

        response.setStatus(status);

        JsonObject result = new JsonObject();

        result.addProperty("success", false);
        result.addProperty("message", message);

        sendJson(response, result);
    }

    private void sendJson(HttpServletResponse response,
            JsonObject result) throws IOException {

        response.setContentType("application/json;charset=UTF-8");

        response.getWriter().write(result.toString());
    }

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

    private void redirectToLogin(HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        request.getSession().setAttribute("redirectUrl",
                request.getContextPath() + "/checkout");

        response.sendRedirect(request.getContextPath() + "/login");
    }

    private void redirectToCheckout(HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        String url = request.getContextPath() + "/checkout";

        response.setStatus(HttpServletResponse.SC_SEE_OTHER);

        response.setHeader(
                "Location", response.encodeRedirectURL(url));
    }
}