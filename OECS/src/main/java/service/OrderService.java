package service;

import dao.OrderDAO;
import dao.OrderDAO.CartLine;
import dao.OrderDAO.VoucherResult;
import dao.OrderPolicyDAO;
import db.CheckoutConnectionFactory;
import db.DBContext;
import model.Order;
import payment.PaymentGateway;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class OrderService {

    private static final boolean ORDER_WRITE_ENABLED = true;

    private static final int PAYMENT_TIMEOUT_MINUTES = 10;

    // FR-03: Vietnam's 34 provinces and cities, normalized for unaccented input.
    private static final List<String> DELIVERY_PROVINCES = List.of(
            "ha noi", "cao bang", "tuyen quang", "dien bien", "lai chau", "son la", "lao cai",
            "thai nguyen", "lang son", "quang ninh", "bac ninh", "phu tho", "hai phong",
            "hung yen", "ninh binh", "thanh hoa", "nghe an", "ha tinh", "quang tri", "hue",
            "da nang", "quang ngai", "gia lai", "khanh hoa", "dak lak", "lam dong", "dong nai",
            "ho chi minh", "tay ninh", "dong thap", "vinh long", "an giang", "can tho", "ca mau",
            "hcm", "tphcm", "hn", "dac lac");

    private final OrderPolicyDAO policy = new OrderPolicyDAO();
    private final OrderDAO orderDAO;
    private final CheckoutConnectionFactory connections;

    public OrderService() {
        this(() -> new DBContext().getConnection());
    }

    public OrderService(CheckoutConnectionFactory connections) {
        this.connections = connections;
        this.orderDAO = new OrderDAO(connections);
    }

    /**
     * UC-08.1 (FR-03): Require delivery details followed by a Vietnamese province or city.
     * Validate both new and saved addresses without rewriting the customer's original text.
     */
    public static boolean supportsAddress(String address) {
        if (address == null || address.isBlank() || address.trim().length() > 400) {
            return false;
        }
        String line = Normalizer.normalize(address, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replace('đ', 'd')
                .replaceAll("[^a-z0-9]+", " ").trim()
                .replaceFirst(" (viet nam|vietnam|vn)$", "");
        for (String province : DELIVERY_PROVINCES) {
            if (line.endsWith(" " + province)) {
                String detail = line.substring(0, line.length() - province.length()).trim()
                        .replaceFirst("(^| )(tinh|thanh pho|tp)$", "").trim();
                return detail.length() >= 3 && detail.matches(".*[a-z].*");
            }
        }
        return false;
    }

    /** UC-08.1 (FR-03): Validate the same delivery details at entry and again under lock. */
    public static boolean validAddressInput(String name, String phone, String line) {
        return name != null && !name.isBlank() && name.trim().length() <= 100
                && phone != null && phone.trim().matches("[0-9]{9,11}")
                && supportsAddress(line);
    }

    /**
     * UC-08.1 (BR-10): Delivery is free nationwide. Subtract the voucher discount
     * and round the nonnegative balance to whole VND for checkout and payment.
     */
    public static BigDecimal calculateTotalAmount(BigDecimal subtotal, BigDecimal discount) {
        return PaymentGateway.roundVnd(subtotal.subtract(discount).max(BigDecimal.ZERO));
    }

    /**
     * UC-08.1 EX-02 identifies the cart line, variant, quantity and displayed price for comparison
     * with the locked cart.
     */
    public static String checkoutLine(int itemId, int variantId, int quantity, BigDecimal price) {
        return itemId + ":" + variantId + ":" + quantity + ":" + price.stripTrailingZeros().toPlainString();
    }

    /**
     * UC-08.1 EX-02 sorts the lines before comparing checkout totals so a change in display order
     * alone does not trigger a price warning.
     */
    public static String checkoutSummary(List<String> lines, BigDecimal total) {
        Collections.sort(lines);
        return String.join(",", lines) + "/" + total.toPlainString();
    }

    /**
     * UC-08.1 EX-02: Identify every changed price or quantity before applying the voucher.
     * Only locked database rows supply product names and prices for the order.
     */
    static List<String> validateReviewedItems(List<CartLine> lines, String reviewedCart) {
        List<String> reviewed = reviewedCart == null ? List.of()
                : Arrays.asList(reviewedCart.split("/", 2)[0].split(","));
        List<String> current = new ArrayList<>();
        List<String> changed = new ArrayList<>();
        for (CartLine line : lines) {
            String value = checkoutLine(line.cartItemId, line.variantId, line.quantity, line.price);
            current.add(value);
            if (!reviewed.contains(value)) {
                changed.add(line.productName + " (biến thể #" + line.variantId + ")");
            }
        }
        if (!changed.isEmpty()) {
            throw new IllegalArgumentException("Giá hoặc số lượng đã thay đổi: "
                    + String.join(", ", changed) + ". Vui lòng kiểm tra lại trước khi đặt hàng.");
        }
        return current;
    }

    /**
     * UC-08.1 (BR-02) looks up a previous checkout by account and token without creating a
     * new order.
     */
    public Order findSubmittedOrder(int accountId, String token) throws SQLException {
        if (token == null || !token.matches("[0-9a-fA-F-]{36}")) {
            return null;
        }
        try (Connection conn = connections.open()) {
            if (conn == null) {
                throw new SQLException("Không kết nối được database.");
            }
            return orderDAO.findByToken(conn, accountId, token);
        }
    }

    /**
     * UC-08.1 (FR-03, BR-18) reuses a submitted order or validates the locked cart.
     * Save the order, voucher usage and cart changes together without reserving stock.
     */
    public Order placeOrder(int userId, int addressId, String checkoutToken, String voucherCode,
            List<Integer> selectedCartItemIds, String paymentMethod, String reviewedCart) throws SQLException {
        if (!ORDER_WRITE_ENABLED) {
            throw new IllegalStateException("Chức năng đặt hàng đang được cập nhật.");
        }

        if (!"COD".equals(paymentMethod) && !"VNPAY".equals(paymentMethod)) {
            throw new IllegalArgumentException("Phương thức thanh toán không hợp lệ.");
        }

        if (userId <= 0 || addressId <= 0 || checkoutToken == null
                || !checkoutToken.matches("[0-9a-fA-F-]{36}")) {
            throw new IllegalArgumentException("Yêu cầu đặt hàng không hợp lệ.");
        }

        boolean selectedMode = selectedCartItemIds != null;
        List<Integer> selectedIds = new ArrayList<>();
        if (selectedMode) {
            for (Integer id : selectedCartItemIds) {
                if (id == null || id <= 0 || selectedIds.contains(id)) {
                    throw new IllegalArgumentException("Danh sách sản phẩm đặt hàng không hợp lệ.");
                }
                selectedIds.add(id);
            }
            if (selectedIds.isEmpty()) {
                throw new IllegalArgumentException("Vui lòng chọn sản phẩm để đặt hàng.");
            }
        }

        try (Connection conn = connections.open()) {
            if (conn == null) {
                throw new SQLException("Không kết nối được database.");
            }
            conn.setAutoCommit(false);
            try {
                // BR-17 uses the same customer lock for placement and cancellation.
                policy.lockCustomer(conn, userId);
                int customerId = orderDAO.requireActiveCustomer(conn, userId);

                // A repeated submission returns the saved order before checking a new ordering block.
                Order existingOrder = orderDAO.findByToken(conn, userId, checkoutToken);
                if (existingOrder != null) {
                    conn.commit();
                    return existingOrder;
                }
                policy.requireAllowed(conn, userId);

                Order order = new Order();
                order.setAccountId(userId);
                order.setCustomerId(customerId);
                order.setAddressId(addressId);

                orderDAO.loadShippingAddress(conn, order);
                if (!validAddressInput(order.getRecipientName(), order.getRecipientPhone(), order.getShippingAddress())) {
                    throw new IllegalArgumentException("Kiểm tra tên, số điện thoại và địa chỉ nhận hàng. "
                            + "Ghi tỉnh/thành phố ở cuối địa chỉ.");
                }

                List<CartLine> lines = orderDAO.lockCartItems(conn, customerId, selectedMode ? selectedIds : null);
                BigDecimal subtotal = BigDecimal.ZERO;
                long totalQuantity = 0;
                List<String> current = validateReviewedItems(lines, reviewedCart);
                for (CartLine line : lines) {
                    subtotal = subtotal.add(line.price.multiply(BigDecimal.valueOf(line.quantity)));
                    totalQuantity += line.quantity;
                }

                if (lines.isEmpty()) {
                    throw new IllegalArgumentException("Không tìm thấy sản phẩm để đặt hàng.");
                }
                if (selectedMode && lines.size() != selectedIds.size()) {
                    throw new IllegalArgumentException("Giỏ hàng đã thay đổi. "
                            + "Vui lòng chọn lại sản phẩm.");
                }
                // FR-03 limits the sum of all quantities, even across different variants.
                if (totalQuantity > 5) {
                    throw new IllegalArgumentException("Mỗi đơn được mua tối đa 5 sản phẩm.");
                }
                VoucherResult voucher = null;
                BigDecimal discount = BigDecimal.ZERO;
                if (voucherCode != null && !voucherCode.trim().isEmpty()) {
                    voucher = orderDAO.lockVoucher(conn, customerId, voucherCode, subtotal);
                    discount = calculateVoucherDiscount(subtotal, voucher.discountType,
                            voucher.discountValue, voucher.maxDiscount);
                }

                BigDecimal totalAmount = calculateTotalAmount(subtotal, discount);
                // Recheck the total as well, including any change in the discount.
                if (!checkoutSummary(current, totalAmount).equals(reviewedCart)) {
                    throw new IllegalArgumentException(
                            "Tổng tiền hoặc giỏ hàng đã thay đổi. Vui lòng kiểm tra lại và xác nhận đặt hàng.");
                }
                order.setShippingFee(BigDecimal.ZERO);
                order.setDiscountAmount(discount);
                order.setTotalAmount(totalAmount);
                order.setPaymentMethod(paymentMethod);

                // BR-14 starts the ten-minute deadline only for a positive VNPay balance.
                boolean pendingPayment = !"COD".equals(paymentMethod) && totalAmount.signum() > 0;
                order.setOrderStatus(pendingPayment ? "PENDING_PAYMENT" : "PENDING_CONFIRMATION");
                order.setPaymentStatus(totalAmount.signum() == 0 ? "PAID" : "UNPAID");

                if (pendingPayment) {
                    if (!dao.PaymentDAO.isPaymentEnabled()) {
                        throw new IllegalArgumentException("Thanh toán VNPay đang được cập nhật.");
                    }
                    PaymentGateway.requireConfigured(paymentMethod);
                }

                int orderId = orderDAO.insert(conn, order, checkoutToken);
                if (orderId <= 0) {
                    throw new SQLException("Không thể tạo đơn hàng.");
                }
                if (pendingPayment) {
                    orderDAO.setPaymentExpiration(conn, orderId, PAYMENT_TIMEOUT_MINUTES);
                }

                // Check current stock at checkout; deduct only when an employee confirms.
                for (CartLine line : lines) {
                    orderDAO.insertItem(conn, orderId, line.skuId, line.price, line.quantity);
                }
                orderDAO.addHistory(conn, orderId, order.getOrderStatus(), userId);

                if (voucher != null) {
                    orderDAO.recordVoucherUsage(conn, voucher.id, orderId);
                }
                orderDAO.removePurchasedItems(conn, customerId, lines);

                conn.commit();
                order.setOrderId(orderId);
                return order;
            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    ex.addSuppressed(rollbackError);
                }
                throw ex;
            }
        }
    }

    /**
     * UC-08.1 and UC-09 (BR-12) apply the configured cap to percentage discounts and limit either
     * discount type to the merchandise subtotal.
     */
    public static BigDecimal calculateVoucherDiscount(
            BigDecimal subtotal,
            String discountType,
            BigDecimal discountValue,
            BigDecimal maxDiscount) {

        BigDecimal discount;

        if ("AMOUNT".equalsIgnoreCase(discountType)) {

            discount = discountValue;

        } else if ("PERCENT".equalsIgnoreCase(discountType)) {

            discount = subtotal.multiply(discountValue)
                    .divide(BigDecimal.valueOf(100),
                            2, RoundingMode.HALF_UP);

            if (maxDiscount != null) {

                discount = discount.min(maxDiscount);
            }

        } else {

            throw new IllegalArgumentException(
                    "Loại voucher không được hỗ trợ.");
        }

        return discount.max(BigDecimal.ZERO)
                .min(subtotal)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * UC-08.1 EX-03 (BR-17) reads the current ordering block for checkout. Placement checks it
     * again under the customer lock.
     */
    public String orderingRestriction(int userId)
            throws SQLException {

        try (Connection conn = connections.open()) {

            return policy.restriction(conn, userId);
        }
    }

    /**
     * UC-08.3 (BR-02) labels status changes, cancellation requests and rejected requests in the
     * customer's chronological order history.
     */
    public List<Map<String, Object>> findHistory(
            int orderId, int userId) throws SQLException {

        List<Map<String, Object>> history =
                orderDAO.findHistory(orderId, userId);

        for (Map<String, Object> entry : history) {

            String status = (String) entry.get("status");

            String label = statusLabel(status);

            if ("CANCELLED".equals(OrderStatusPolicy.statusKey(status))
                    && "STAFF".equals(entry.get("actorType"))) {

                label = "Nhân viên đã hủy";

            } else if (java.util.Objects.equals(
                    status, entry.get("oldStatus"))) {

                if ("CUSTOMER".equals(entry.get("actorType"))) {

                    label = "Đã gửi yêu cầu hủy";

                } else if ("STAFF".equals(entry.get("actorType"))) {

                    label = "Nhân viên đã từ chối yêu cầu hủy";
                }
            }

            entry.put("label", label);
        }

        return history;
    }

    public static Map<String, String> statusLabels() {

        Map<String, String> labels = new LinkedHashMap<>();

        labels.put("PENDING_PAYMENT", "Chờ thanh toán");
        labels.put("PENDING_CONFIRMATION", "Chờ xác nhận");
        labels.put("CONFIRMED", "Đã xác nhận");
        labels.put("PACKING", "Đang đóng gói");
        labels.put("SHIPPING", "Đang giao hàng");
        labels.put("DELIVERED", "Đã giao hàng");
        labels.put("COMPLETED", "Hoàn tất");
        labels.put("CANCELLED", "Đã hủy");
        labels.put("EXPIRED", "Hết hạn");
        labels.put("RETURNED", "Đã trả hàng");

        return labels;
    }

    public static String statusLabel(String status) {

        return statusLabels().getOrDefault(
                OrderStatusPolicy.statusKey(status), status);
    }

    public static Map<String, String> purchaseTabs() {

        Map<String, String> tabs = new LinkedHashMap<>();

        tabs.put("ALL", "Tất cả");
        tabs.put("PAYMENT", "Chờ thanh toán");
        tabs.put("PENDING", "Chờ xác nhận");
        tabs.put("PREPARING", "Đang chuẩn bị hàng");
        tabs.put("SHIPPING", "Đang giao");
        tabs.put("COMPLETED", "Hoàn thành");
        tabs.put("CANCELLED", "Đã hủy");

        return tabs;
    }

    /**
     * UC-08.2 groups stored order statuses under the selected history tab. An empty list leaves
     * the status filter unrestricted.
     */
    public static List<String> statusesForTab(String tab) {

        if (tab.equals("PAYMENT")) {

            return Collections.singletonList("PENDING_PAYMENT");

        } else if (tab.equals("PENDING")) {

            return Arrays.asList(
                    "PENDING", "PENDING_CONFIRMATION");

        } else if (tab.equals("PREPARING")) {

            return Arrays.asList("CONFIRMED", "PACKING");

        } else if (tab.equals("SHIPPING")) {

            return Collections.singletonList("SHIPPING");

        } else if (tab.equals("COMPLETED")) {

            return Arrays.asList("DELIVERED", "COMPLETED");

        } else if (tab.equals("CANCELLED")) {

            return Collections.singletonList("CANCELLED");

        } else {

            return Collections.emptyList();
        }
    }

    /**
     * UC-08.2 counts matching orders across history tabs using the same status groups as the page
     * query.
     */
    public static Map<String, Long> purchaseTabCounts(
            Map<String, Long> statuses) {

        Map<String, Long> counts = new LinkedHashMap<>();

        for (String tab : purchaseTabs().keySet()) {

            counts.put(tab, 0L);
        }

        for (Map.Entry<String, Long> entry : statuses.entrySet()) {

            counts.put("ALL",
                    counts.get("ALL") + entry.getValue());

            for (String tab : purchaseTabs().keySet()) {

                if (statusesForTab(tab).contains(
                        OrderStatusPolicy.statusKey(entry.getKey()))) {

                    counts.put(tab,
                            counts.get(tab) + entry.getValue());
                }
            }
        }

        return counts;
    }

    /**
     * UC-08.3 builds fulfillment milestones from actual status changes. Cancellation requests that
     * leave the status unchanged must not replace a milestone time.
     */
    public static List<Map<String, Object>> trackingSteps(
            Order order, List<Map<String, Object>> history) {

        List<String> states = Arrays.asList(
                "PENDING_CONFIRMATION",
                "CONFIRMED",
                "PACKING",
                "SHIPPING",
                "COMPLETED");

        String status =
                OrderStatusPolicy.statusKey(order.getOrderStatus());

        int current = states.indexOf(
                "DELIVERED".equals(status)
                        ? "COMPLETED" : status);

        if (current < 0) {

            return Collections.emptyList();
        }

        String[] labels = {
            "Đã đặt hàng",
            "Đã xác nhận",
            "Đang chuẩn bị",
            "Đang giao hàng",
            "Giao thành công"
        };

        String[] icons = {
            "receipt",
            "check2-circle",
            "box-seam",
            "truck",
            "house-check"
        };

        List<Map<String, Object>> steps = new ArrayList<>();

        for (int i = 0; i < states.size(); i++) {

            Map<String, Object> step = new LinkedHashMap<>();

            step.put("label", labels[i]);
            step.put("icon", icons[i]);
            step.put("done", i <= current);
            step.put("current", i == current);

            Object timestamp = i == 0
                    ? order.getCreatedAt() : null;

            for (Map<String, Object> entry : history) {

                if (!java.util.Objects.equals(
                        entry.get("status"), entry.get("oldStatus"))) {

                    String recorded = OrderStatusPolicy.statusKey(
                            (String) entry.get("status"));

                    if (states.get(i).equals(recorded)
                            || (i == 4 && "DELIVERED".equals(recorded))) {

                        timestamp = entry.get("updatedAt");
                    }
                }
            }

            step.put("at", i <= current ? timestamp : null);

            steps.add(step);
        }

        return steps;
    }
}
