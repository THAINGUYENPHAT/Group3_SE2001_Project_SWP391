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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class OrderService {

    private static final boolean ORDER_WRITE_ENABLED = true;

    private static final int PAYMENT_TIMEOUT_MINUTES = 10;

    private static final BigDecimal SHIPPING_FEE =
            new BigDecimal("30000");

    private static final BigDecimal FREE_SHIPPING_THRESHOLD =
            new BigDecimal("5000000");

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
     * UC-8.1 (BR-12) charges VND 30,000 when the merchandise subtotal before discounts is below
     * VND 5,000,000. Shipping is free otherwise.
     */
    public static BigDecimal calculateShippingFee(BigDecimal subtotal) {

        if (subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0) {
            return BigDecimal.ZERO;
        }

        return SHIPPING_FEE;
    }

    /**
     * UC-8.1 (BR-12) adds shipping, subtracts the voucher discount and rounds the nonnegative
     * payable amount to whole VND.
     */
    public static BigDecimal calculateTotalAmount(
            BigDecimal subtotal,
            BigDecimal shippingFee,
            BigDecimal discount) {

        return PaymentGateway.roundVnd(
                subtotal.add(shippingFee)
                        .subtract(discount)
                        .max(BigDecimal.ZERO));
    }

    /**
     * UC-8.1 AF06 identifies the cart line, variant, quantity and displayed price for comparison
     * with the locked cart.
     */
    public static String checkoutLine(int itemId, int variantId, int quantity, BigDecimal price) {
        return itemId + ":" + variantId + ":" + quantity + ":" + price.stripTrailingZeros().toPlainString();
    }

    /**
     * UC-8.1 AF06 sorts the lines before comparing checkout totals so a change in display order
     * alone does not trigger a price warning.
     */
    public static String checkoutSummary(List<String> lines, BigDecimal total) {
        Collections.sort(lines);
        return String.join(",", lines) + "/" + total.toPlainString();
    }

    /**
     * UC-8.1 AF03 (BR-03) looks up a previous checkout by account and token without creating a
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
     * UC-8.1 (BR-11, BR-12, BR-22, BR-25) reuses a submitted order or validates the locked cart and
     * reserves stock. Order lines, history, voucher usage and cart removal commit together.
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
                // BR-22 uses the same customer lock for placement and cancellation.
                policy.lockCustomer(conn, userId);
                int customerId = orderDAO.requireActiveCustomer(conn, userId);

                // AF03 returns the saved order before checking a new ordering block.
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

                List<CartLine> lines = orderDAO.lockCartItems(conn, customerId, selectedMode ? selectedIds : null);
                BigDecimal subtotal = BigDecimal.ZERO;
                long totalQuantity = 0;
                List<String> current = new ArrayList<>();
                for (CartLine line : lines) {
                    current.add(checkoutLine(line.cartItemId, line.variantId, line.quantity, line.price));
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
                // BR-11 limits the sum of all quantities, even across different variants.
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

                BigDecimal shippingFee = calculateShippingFee(subtotal);
                BigDecimal totalAmount = calculateTotalAmount(subtotal, shippingFee, discount);
                // AF06 requires a new confirmation if the locked cart differs from the reviewed cart.
                if (!checkoutSummary(current, totalAmount).equals(reviewedCart)) {
                    throw new IllegalArgumentException(
                            "Giá hoặc giỏ hàng đã thay đổi. Vui lòng kiểm tra lại và xác nhận đặt hàng.");
                }
                order.setShippingFee(shippingFee);
                order.setDiscountAmount(discount);
                order.setTotalAmount(totalAmount);
                order.setPaymentMethod(paymentMethod);

                // BR-17 starts the ten-minute deadline only for a positive VNPay balance.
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

                // BR-25 reserves stock here. BR-23 deducts it later at confirmation.
                for (CartLine line : lines) {
                    orderDAO.insertItem(conn, orderId, line.skuId, line.price, line.quantity);
                }
                new dao.OrderInventoryDAO().reserve(conn, orderId);
                orderDAO.addHistory(conn, orderId, order.getOrderStatus(), userId);

                // Lưu lịch sử đơn hàng
                orderDAO.addHistory(
                        conn, orderId,
                        order.getOrderStatus(), userId);

                // Ghi nhận lượt sử dụng Voucher
                if (voucher.id != null) {

                    sql = "INSERT INTO dbo.VOUCHER_USAGE "
                            + "(voucher_id, order_id, used_at) "
                            + "VALUES (?, ?, DATEADD(HOUR, 7, SYSUTCDATETIME()))";

                    try (PreparedStatement ps =
                            conn.prepareStatement(sql)) {

                        ps.setInt(1, voucher.id);
                        ps.setInt(2, orderId);

                        if (ps.executeUpdate() != 1) {

                            throw new SQLException(
                                    "Không lưu được lượt sử dụng Voucher.");
                        }
                    }
                }

                // Xóa sản phẩm đã đặt khỏi giỏ hàng
                sql = "DELETE FROM dbo.CART_PRODUCT "
                        + "WHERE customer_id = ? "
                        + "AND CART_PRODUCT_id = ?";

                try (PreparedStatement ps =
                        conn.prepareStatement(sql)) {

                    for (CartLine line : lines) {

                        ps.setInt(1, customerId);
                        ps.setInt(2, line.cartItemId);

                        if (ps.executeUpdate() != 1) {

                            throw new SQLException(
                                    "Không thể xóa sản phẩm đã đặt khỏi giỏ hàng.");
                        }
                    }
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

    // 6. Thiết lập thời hạn thanh toán
    private void setPaymentExpiration(Connection conn, int orderId)
            throws SQLException {

        String sql = "UPDATE dbo.[ORDER] "
                + "SET payment_expires_at = DATEADD(MINUTE, "
                + "? - DATEPART(TZOFFSET, SYSDATETIMEOFFSET()), created_at) "
                + "WHERE order_id = ? "
                + "AND order_status = 'PENDING_PAYMENT' "
                + "AND payment_expires_at IS NULL";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, PAYMENT_TIMEOUT_MINUTES);
            ps.setInt(2, orderId);

            if (ps.executeUpdate() != 1) {

                throw new SQLException(
                        "Không thể thiết lập thời hạn thanh toán.");
            }
        }
    }

    // 7. Kiểm tra Voucher khi đặt hàng
    private VoucherResult lockAndCalculateVoucher(
            Connection conn,
            int customerId,
            String voucherCode,
            BigDecimal subtotal) throws SQLException {

        if (voucherCode == null || voucherCode.trim().isEmpty()) {

            return new VoucherResult(null, BigDecimal.ZERO);
        }

        String sql = "SELECT voucher_id, discount_type, "
                + "discount_value, max_discount, "
                + "usage_limit, per_user_limit "
                + "FROM dbo.VOUCHER WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE UPPER(code) = UPPER(?) "
                + "AND DATEADD(HOUR, 7, SYSUTCDATETIME()) BETWEEN valid_from AND valid_to "
                + "AND min_order_value <= ?";

        int voucherId;
        String discountType;
        BigDecimal discountValue;
        BigDecimal maxDiscount;
        Integer usageLimit;
        Integer perUserLimit;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, voucherCode.trim());
            ps.setBigDecimal(2, subtotal);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    throw new IllegalArgumentException(
                            "Voucher hết hạn hoặc chưa đủ điều kiện.");
                }

                voucherId = rs.getInt("voucher_id");

                discountType = rs.getString("discount_type");

                discountValue = rs.getBigDecimal("discount_value");

                maxDiscount = rs.getBigDecimal("max_discount");

                int limit = rs.getInt("usage_limit");

                usageLimit = rs.wasNull() ? null : limit;

                int perUser = rs.getInt("per_user_limit");

                perUserLimit = rs.wasNull() ? null : perUser;
            }
        }

        if (discountValue == null || discountValue.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Giá trị giảm giá không hợp lệ.");
        }

        // Kiểm tra tổng lượt sử dụng và lượt của Customer
        sql = "SELECT COUNT_BIG(*) AS total_used, "
                + "COALESCE(SUM(CASE WHEN o.customer_id = ? "
                + "THEN CAST(1 AS BIGINT) ELSE CAST(0 AS BIGINT) END), 0) "
                + "AS user_used "
                + "FROM dbo.VOUCHER_USAGE vu, dbo.[ORDER] o "
                + "WHERE o.order_id = vu.order_id "
                + "AND vu.voucher_id = ? "
                + "AND o.order_status NOT IN ('CANCELLED', 'EXPIRED')";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);
            ps.setInt(2, voucherId);

            try (ResultSet rs = ps.executeQuery()) {

                rs.next();

                long totalUsed = rs.getLong("total_used");

                long userUsed = rs.getLong("user_used");

                if (usageLimit != null && totalUsed >= usageLimit) {

                    throw new IllegalArgumentException(
                            "Voucher đã hết lượt sử dụng.");
                }

                if (perUserLimit != null && userUsed >= perUserLimit) {

                    throw new IllegalArgumentException(
                            "Bạn đã sử dụng hết lượt Voucher này.");
                }
            }
        }

        BigDecimal discount = calculateVoucherDiscount(
                subtotal, discountType,
                discountValue, maxDiscount);

        return new VoucherResult(voucherId, discount);
    }

    // 8. Tính số tiền giảm của Voucher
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
     * UC-8.1 AF02 (BR-22) reads the current ordering block for checkout. Placement checks it
     * again under the customer lock.
     */
    public String orderingRestriction(int userId)
            throws SQLException {

        try (Connection conn = connections.open()) {

            return policy.restriction(conn, userId);
        }
    }

    /**
     * UC-8.3 (BR-03) labels status changes, cancellation requests and rejected requests in the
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
     * UC-8.2 groups stored order statuses under the selected history tab. An empty list leaves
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
     * UC-8.2 counts matching orders across history tabs using the same status groups as the page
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
     * UC-8.3 builds fulfillment milestones from actual status changes. Cancellation requests that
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
