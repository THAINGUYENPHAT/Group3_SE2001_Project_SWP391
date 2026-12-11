package service;

import dao.OrderDAO;
import dao.OrderPolicyDAO;
import db.CheckoutConnectionFactory;
import db.DBContext;
import model.Order;
import payment.PaymentGateway;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class OrderService {

    private static final boolean ORDER_WRITE_ENABLED = true;
    private static final BigDecimal SHIPPING_FEE = new BigDecimal("30000");
    private static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("5000000");

    public static BigDecimal calculateShippingFee(BigDecimal subtotal) {
        if (subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0) {
            return BigDecimal.ZERO;
        }
        return SHIPPING_FEE;
    }

    public static BigDecimal calculateTotalAmount(BigDecimal subtotal, BigDecimal shippingFee, BigDecimal discount) {
        return PaymentGateway.roundVnd(subtotal.add(shippingFee).subtract(discount).max(BigDecimal.ZERO));
    }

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

    private static final class CartLine {

        final int cartItemId;
        final int skuId;
        final int quantity;
        final BigDecimal price;

        CartLine(
                int cartItemId,
                int skuId,
                int quantity,
                BigDecimal price
        ) {
            this.cartItemId = cartItemId;
            this.skuId = skuId;
            this.quantity = quantity;
            this.price = price;
        }
    }

    private static final class VoucherResult {

        final Integer id;
        final BigDecimal discount;

        VoucherResult(Integer id, BigDecimal discount) {
            this.id = id;
            this.discount = discount;
        }
    }

    @Deprecated
    public int placeCodOrder(
            int userId,
            int addressId,
            String name,
            String phone,
            String address,
            BigDecimal shippingFee
    ) throws SQLException {
        throw new IllegalArgumentException(
                "Cần cập nhật CheckoutServlet sang luồng đặt hàng mới."
        );
    }

    @Deprecated
    public int placeCodOrder(
            int userId,
            int addressId,
            String name,
            String phone,
            String address,
            BigDecimal shippingFee,
            BigDecimal discountAmount
    ) throws SQLException {
        throw new IllegalArgumentException(
                "Cần cập nhật CheckoutServlet sang luồng đặt hàng mới."
        );
    }

    @Deprecated
    public int placeCodOrder(
            int userId,
            int addressId,
            String name,
            String phone,
            String address,
            BigDecimal shippingFee,
            BigDecimal discountAmount,
            List<Integer> selectedCartItemIds
    ) throws SQLException {
        throw new IllegalArgumentException(
                "Cần cập nhật CheckoutServlet "
                + "sang luồng Checkout Token + Voucher mới."
        );
    }

    public int placeCodOrder(
            int userId,
            int addressId,
            String checkoutToken,
            String voucherCode
    ) throws SQLException {
        return placeCodOrder(
                userId,
                addressId,
                checkoutToken,
                voucherCode,
                null
        );
    }

    public int placeCodOrder(
            int userId,
            int addressId,
            String checkoutToken,
            String voucherCode,
            List<Integer> selectedCartItemIds
    ) throws SQLException {
        return placeOrder(
                userId,
                addressId,
                checkoutToken,
                voucherCode,
                selectedCartItemIds,
                "COD"
        );
    }

    public int placeOrder(
            int userId,
            int addressId,
            String checkoutToken,
            String voucherCode,
            List<Integer> selectedCartItemIds,
            String paymentMethod)
            throws SQLException {

        if (!ORDER_WRITE_ENABLED) {

            throw new IllegalStateException(
                    "Chức năng đặt hàng đang được cập nhật."
            );
        }

        if (!"COD".equals(paymentMethod)
                && !"VNPAY".equals(paymentMethod)) {

            throw new IllegalArgumentException(
                    "Phương thức thanh toán không hợp lệ."
            );
        }

        if ("VNPAY".equals(paymentMethod)
                && !dao.PaymentDAO.isPaymentEnabled()) {

            throw new IllegalArgumentException(
                    "Thanh toán VNPay đang được cập nhật."
            );
        }

        PaymentGateway.requireConfigured(paymentMethod);

        if (userId <= 0
                || addressId <= 0
                || checkoutToken == null
                || !checkoutToken.matches("[0-9a-fA-F-]{36}")) {

            throw new IllegalArgumentException(
                    "Yêu cầu đặt hàng không hợp lệ."
            );
        }

        boolean selectedMode = selectedCartItemIds != null;

        List<Integer> selectedIds = new ArrayList<>();

        if (selectedMode) {

            for (Integer id : selectedCartItemIds) {

                if (id == null
                        || id <= 0
                        || selectedIds.contains(id)) {

                    throw new IllegalArgumentException(
                            "Danh sách sản phẩm đặt hàng không hợp lệ."
                    );
                }

                selectedIds.add(id);
            }

            if (selectedIds.isEmpty()) {

                throw new IllegalArgumentException(
                        "Vui lòng chọn sản phẩm để đặt hàng."
                );
            }
        }

        try (Connection conn = connections.open()) {

            if (conn == null) {
                throw new SQLException(
                        "Không kết nối được database."
                );
            }

            conn.setAutoCommit(false);

            try {

                // =====================================
                // 1. LOCK CUSTOMER
                // =====================================
                policy.lockCustomer(conn, userId);

                int customerId;

                String sql
                        = "SELECT c.customer_id "
                        + "FROM dbo.CUSTOMER c "
                        + "INNER JOIN dbo.ACCOUNT a "
                        + "ON c.account_id = a.account_id "
                        + "WHERE a.account_id = ? "
                        + "AND a.account_type = 'CUSTOMER' "
                        + "AND a.is_active = 1 "
                        + "AND a.deleted_at IS NULL "
                        + "AND (a.locked_until IS NULL "
                        + "OR a.locked_until <= SYSDATETIME())";

                try (PreparedStatement ps
                        = conn.prepareStatement(sql)) {

                    ps.setInt(1, userId);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {

                            throw new IllegalArgumentException(
                                    "Tài khoản khách hàng không hợp lệ."
                            );
                        }

                        customerId = rs.getInt("customer_id");
                    }
                }

                // =====================================
                // 2. CHECK DUPLICATE CHECKOUT TOKEN
                // =====================================
                Integer existingOrderId
                        = orderDAO.findIdByToken(
                                conn, userId, checkoutToken
                        );

                if (existingOrderId != null) {

                    conn.commit();
                    return existingOrderId;
                }

                policy.requireAllowed(conn, userId);

                // =====================================
                // 3. CREATE ORDER MODEL
                // =====================================
                Order order = new Order();

                order.setAccountId(userId);
                order.setCustomerId(customerId);
                order.setAddressId(addressId);

                // =====================================
                // 4. VALIDATE SHIPPING ADDRESS
                // =====================================
                sql = "SELECT recipient_name, phone_number, "
                        + "address_line "
                        + "FROM dbo.CUSTOMER_ADDRESS "
                        + "WITH (HOLDLOCK) "
                        + "WHERE address_id = ? "
                        + "AND customer_id = ? "
                        + "AND is_deleted = 0";

                try (PreparedStatement ps
                        = conn.prepareStatement(sql)) {

                    ps.setInt(1, addressId);
                    ps.setInt(2, customerId);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {

                            throw new IllegalArgumentException(
                                    "Địa chỉ không hợp lệ."
                            );
                        }

                        order.setRecipientName(
                                rs.getString("recipient_name"));

                        order.setRecipientPhone(
                                rs.getString("phone_number"));

                        order.setShippingAddress(
                                rs.getString("address_line"));
                    }
                }

                // =====================================
                // 5. LOAD AND LOCK CART ITEMS
                // =====================================
                List<CartLine> lines = new ArrayList<>();

                BigDecimal subtotal = BigDecimal.ZERO;

                StringBuilder itemsSql = new StringBuilder(
                        "SELECT ci.CART_PRODUCT_id, ci.variant_id, "
                        + "ci.quantity, v.price, "
                        + "v.stock_quantity, v.reserved_quantity, "
                        + "v.is_active AS variant_active, "
                        + "p.is_active AS product_active, "
                        + "c.is_active AS category_active, "
                        + "b.is_active AS brand_active, "
                        + "k.sku_id, k.sku_count "
                        + "FROM dbo.CART_PRODUCT ci "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "INNER JOIN dbo.PRODUCT_VARIANT v "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "ON v.variant_id = ci.variant_id "
                        + "INNER JOIN dbo.PRODUCT p "
                        + "ON p.product_id = v.product_id "
                        + "INNER JOIN dbo.CATEGORY c "
                        + "ON c.category_id = p.category_id "
                        + "INNER JOIN dbo.BRAND b "
                        + "ON b.brand_id = p.brand_id "
                        + "OUTER APPLY ( "
                        + "SELECT MIN(s.sku_id) AS sku_id, "
                        + "COUNT_BIG(*) AS sku_count "
                        + "FROM dbo.PRODUCT_SKU s "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE s.variant_id = v.variant_id "
                        + "AND s.is_active = 1 "
                        + ") k "
                        + "WHERE ci.customer_id = ? "
                );

                if (selectedMode) {

                    itemsSql.append(
                            "AND ci.CART_PRODUCT_id IN ("
                    );

                    itemsSql.append(
                            String.join(
                                    ",",
                                    Collections.nCopies(
                                            selectedIds.size(), "?"))
                    );

                    itemsSql.append(") ");
                }

                itemsSql.append(
                        "ORDER BY v.variant_id, ci.CART_PRODUCT_id"
                );

                long totalQuantity = 0;

                try (PreparedStatement ps
                        = conn.prepareStatement(itemsSql.toString())) {

                    int index = 1;

                    ps.setInt(index++, customerId);

                    if (selectedMode) {

                        for (Integer id : selectedIds) {
                            ps.setInt(index++, id);
                        }
                    }

                    try (ResultSet rs = ps.executeQuery()) {

                        while (rs.next()) {

                            int cartItemId
                                    = rs.getInt("CART_PRODUCT_id");

                            int variantId
                                    = rs.getInt("variant_id");

                            int quantity
                                    = rs.getInt("quantity");

                            BigDecimal price
                                    = rs.getBigDecimal("price");

                            int available
                                    = rs.getInt("stock_quantity")
                                    - rs.getInt("reserved_quantity");

                            // Kiểm tra trạng thái kinh doanh.
                            if (!rs.getBoolean("variant_active")
                                    || !rs.getBoolean("product_active")
                                    || !rs.getBoolean("category_active")
                                    || !rs.getBoolean("brand_active")) {

                                throw new IllegalArgumentException(
                                        "Variant #" + variantId
                                        + " đã ngừng kinh doanh."
                                );
                            }

                            // Kiểm tra số lượng và giá.
                            if (quantity <= 0
                                    || quantity > available
                                    || price == null
                                    || price.signum() < 0) {

                                throw new IllegalArgumentException(
                                        "Variant #" + variantId
                                        + " không đủ hàng hoặc không hợp lệ."
                                );
                            }

                            // Chỉ chấp nhận ánh xạ SKU duy nhất.
                            // Không tự chọn nếu có nhiều SKU.
                            if (rs.getLong("sku_count") != 1) {

                                throw new IllegalArgumentException(
                                        "Variant #" + variantId
                                        + " cần được xác định SKU phù hợp "
                                        + "trước khi tạo đơn hàng."
                                );
                            }

                            int skuId = rs.getInt("sku_id");

                            lines.add(new CartLine(
                                    cartItemId,
                                    skuId,
                                    quantity,
                                    price
                            ));

                            subtotal = subtotal.add(
                                    price.multiply(
                                            BigDecimal.valueOf(quantity))
                            );

                            totalQuantity += quantity;
                        }
                    }
                }

                if (lines.isEmpty()) {

                    throw new IllegalArgumentException(
                            "Không tìm thấy sản phẩm để đặt hàng."
                    );
                }

                if (selectedMode
                        && lines.size() != selectedIds.size()) {

                    throw new IllegalArgumentException(
                            "Giỏ hàng đã thay đổi. "
                            + "Vui lòng chọn lại sản phẩm."
                    );
                }

                // Giữ Business Rule của code cũ.
                if (totalQuantity > 5) {

                    throw new IllegalArgumentException(
                            "Mỗi đơn được mua tối đa 5 sản phẩm."
                    );
                }

                // =====================================
                // 6. VALIDATE VOUCHER
                // =====================================
                VoucherResult voucher
                        = lockAndCalculateVoucher(
                                conn,
                                customerId,
                                voucherCode,
                                subtotal
                        );

                // =====================================
                // 7. CALCULATE TOTAL AMOUNT
                // =====================================
                BigDecimal shippingFee
                        = calculateShippingFee(subtotal);

                BigDecimal totalAmount
                        = calculateTotalAmount(
                                subtotal,
                                shippingFee,
                                voucher.discount
                        );

                order.setShippingFee(shippingFee);
                order.setDiscountAmount(voucher.discount);
                order.setTotalAmount(totalAmount);
                order.setPaymentMethod(paymentMethod);

                boolean pendingPayment
                        = !"COD".equals(paymentMethod)
                        && totalAmount.signum() > 0;

                order.setOrderStatus(
                        pendingPayment
                                ? "PENDING_PAYMENT"
                                : "PENDING_CONFIRMATION"
                );

                order.setPaymentStatus(
                        totalAmount.signum() == 0
                        ? "PAID" : "UNPAID"
                );

                // =====================================
                // 8. INSERT ORDER
                // =====================================
                int orderId = orderDAO.insert(
                        conn, order, checkoutToken
                );

                if (orderId <= 0) {

                    throw new SQLException(
                            "Không thể tạo đơn hàng."
                    );
                }

                // =====================================
                // 9. SET PAYMENT EXPIRATION
                // =====================================
                if (pendingPayment) {

                    sql = "UPDATE dbo.[ORDER] "
                            + "SET payment_expires_at = "
                            + "DATEADD(MINUTE, 15, SYSUTCDATETIME()) "
                            + "WHERE order_id = ?";

                    try (PreparedStatement ps
                            = conn.prepareStatement(sql)) {

                        ps.setInt(1, orderId);

                        if (ps.executeUpdate() != 1) {

                            throw new SQLException(
                                    "Không lưu được hạn thanh toán."
                            );
                        }
                    }
                }

                // =====================================
                // 10. INSERT ORDER PRODUCT
                // =====================================
                for (CartLine line : lines) {

                    orderDAO.insertItem(
                            conn,
                            orderId,
                            line.skuId,
                            line.price,
                            line.quantity
                    );
                }

                // =====================================
                // 11. RESERVE INVENTORY
                // =====================================
                new dao.OrderInventoryDAO().reserve(
                        conn, orderId
                );

                // =====================================
                // 12. INSERT ORDER HISTORY
                // =====================================
                orderDAO.addHistory(
                        conn,
                        orderId,
                        order.getOrderStatus(),
                        userId
                );

                // =====================================
                // 13. INSERT VOUCHER USAGE
                // =====================================
                if (voucher.id != null) {

                    sql = "INSERT INTO dbo.VOUCHER_USAGE "
                            + "(voucher_id, order_id) "
                            + "VALUES (?, ?)";

                    try (PreparedStatement ps
                            = conn.prepareStatement(sql)) {

                        ps.setInt(1, voucher.id);
                        ps.setInt(2, orderId);

                        if (ps.executeUpdate() != 1) {

                            throw new SQLException(
                                    "Không lưu được lượt sử dụng Voucher."
                            );
                        }
                    }
                }

                // =====================================
                // 14. REMOVE PURCHASED CART ITEMS
                // =====================================
                sql = "DELETE FROM dbo.CART_PRODUCT "
                        + "WHERE customer_id = ? "
                        + "AND CART_PRODUCT_id = ?";

                try (PreparedStatement ps
                        = conn.prepareStatement(sql)) {

                    for (CartLine line : lines) {

                        ps.setInt(1, customerId);
                        ps.setInt(2, line.cartItemId);

                        if (ps.executeUpdate() != 1) {

                            throw new SQLException(
                                    "Không thể xóa sản phẩm đã đặt "
                                    + "khỏi giỏ hàng."
                            );
                        }
                    }
                }

                // =====================================
                // 15. COMMIT TRANSACTION
                // =====================================
                conn.commit();

                return orderId;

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

    private VoucherResult lockAndCalculateVoucher(
            Connection conn,
            int customerId,
            String voucherCode,
            BigDecimal subtotal)
            throws SQLException {

        if (voucherCode == null
                || voucherCode.trim().isEmpty()) {

            return new VoucherResult(
                    null, BigDecimal.ZERO
            );
        }

        String sql
                = "SELECT voucher_id, discount_type, discount_value, "
                + "max_discount, usage_limit, per_user_limit "
                + "FROM dbo.VOUCHER WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE UPPER(code) = UPPER(?) "
                + "AND SYSDATETIME() BETWEEN valid_from AND valid_to "
                + "AND min_order_value <= ?";

        int voucherId;

        String discountType;

        BigDecimal discountValue;
        BigDecimal maxDiscount;

        Integer usageLimit;
        Integer perUserLimit;

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setString(1, voucherCode.trim());
            ps.setBigDecimal(2, subtotal);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    throw new IllegalArgumentException(
                            "Voucher hết hạn hoặc chưa đủ điều kiện."
                    );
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

        if (discountValue == null
                || discountValue.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Giá trị giảm giá không hợp lệ."
            );
        }

        // Đếm lượt sử dụng thông qua ORDER.customer_id.
        sql = "SELECT COUNT_BIG(*) AS total_used, "
                + "COALESCE(SUM( "
                + "CASE WHEN o.customer_id = ? "
                + "THEN CAST(1 AS BIGINT) "
                + "ELSE CAST(0 AS BIGINT) END "
                + "), 0) AS user_used "
                + "FROM dbo.VOUCHER_USAGE vu "
                + "INNER JOIN dbo.[ORDER] o "
                + "ON o.order_id = vu.order_id "
                + "WHERE vu.voucher_id = ? "
                + "AND o.order_status NOT IN "
                + "('CANCELLED', 'EXPIRED')";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);
            ps.setInt(2, voucherId);

            try (ResultSet rs = ps.executeQuery()) {

                rs.next();

                long totalUsed = rs.getLong("total_used");
                long userUsed = rs.getLong("user_used");

                if (usageLimit != null
                        && totalUsed >= usageLimit) {

                    throw new IllegalArgumentException(
                            "Voucher đã hết lượt sử dụng."
                    );
                }

                if (perUserLimit != null
                        && userUsed >= perUserLimit) {

                    throw new IllegalArgumentException(
                            "Bạn đã sử dụng hết lượt Voucher này."
                    );
                }
            }
        }

        BigDecimal discount
                = calculateVoucherDiscount(
                        subtotal,
                        discountType,
                        discountValue,
                        maxDiscount
                );

        return new VoucherResult(
                voucherId, discount
        );
    }

    public static BigDecimal calculateVoucherDiscount(BigDecimal subtotal, String discountType,
            BigDecimal discountValue, BigDecimal maxDiscount) {
        BigDecimal discount;

        if ("AMOUNT".equalsIgnoreCase(discountType)) {
            discount = discountValue;

        } else if ("PERCENT".equalsIgnoreCase(discountType)) {
            discount = subtotal
                    .multiply(discountValue)
                    .divide(
                            BigDecimal.valueOf(100),
                            2,
                            RoundingMode.HALF_UP
                    );

            if (maxDiscount != null) {
                discount = discount.min(maxDiscount);
            }

        } else {
            throw new IllegalArgumentException(
                    "Loại voucher không được hỗ trợ."
            );
        }

        return discount
                .max(BigDecimal.ZERO)
                .min(subtotal)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public String orderingRestriction(int userId) throws SQLException {
        try (Connection conn = connections.open()) {
            return policy.restriction(conn, userId);
        }
    }

    public List<Map<String, Object>> findHistory(
            int orderId,
            int userId
    ) throws SQLException {

        List<Map<String, Object>> history
                = orderDAO.findHistory(orderId, userId);

        for (Map<String, Object> entry : history) {
            String status = (String) entry.get("status");
            String label = statusLabel(status);

            if ("CANCELLED".equals(normalizeStatus(status))
                    && "STAFF".equals(entry.get("actorType"))) {
                label = "Nhân viên đã hủy";
            } else if (java.util.Objects.equals(status, entry.get("oldStatus"))) {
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

    public static String normalizeStatus(String status) {
        if (status == null) {
            return "";
        }

        String value = status
                .trim()
                .toUpperCase(Locale.ROOT)
                .replace(' ', '_');

        return "PENDING".equals(value)
                ? "PENDING_CONFIRMATION"
                : value;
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
                normalizeStatus(status),
                status
        );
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

    public static List<String> statusesForTab(String tab) {
        switch (tab) {
            case "PAYMENT":
                return Collections.singletonList("PENDING_PAYMENT");

            case "PENDING":
                return Arrays.asList(
                        "PENDING",
                        "PENDING_CONFIRMATION"
                );

            case "PREPARING":
                return Arrays.asList("CONFIRMED", "PACKING");

            case "SHIPPING":
                return Collections.singletonList("SHIPPING");

            case "COMPLETED":
                return Arrays.asList("DELIVERED", "COMPLETED");

            case "CANCELLED":
                return Collections.singletonList("CANCELLED");

            default:
                return Collections.emptyList();
        }
    }

    public static Map<String, Long> purchaseTabCounts(
            Map<String, Long> statuses
    ) {
        Map<String, Long> counts = new LinkedHashMap<>();

        for (String tab : purchaseTabs().keySet()) {
            counts.put(tab, 0L);
        }

        for (Map.Entry<String, Long> entry : statuses.entrySet()) {
            counts.put(
                    "ALL",
                    counts.get("ALL") + entry.getValue()
            );

            for (String tab : purchaseTabs().keySet()) {
                if (statusesForTab(tab).contains(
                        normalizeStatus(entry.getKey())
                )) {
                    counts.put(
                            tab,
                            counts.get(tab) + entry.getValue()
                    );
                }
            }
        }

        return counts;
    }

    public static List<Map<String, Object>> trackingSteps(
            Order order,
            List<Map<String, Object>> history
    ) {
        List<String> states = Arrays.asList(
                "PENDING_CONFIRMATION",
                "CONFIRMED",
                "PACKING",
                "SHIPPING",
                "COMPLETED"
        );

        String status = normalizeStatus(order.getOrderStatus());

        int current = states.indexOf(
                "DELIVERED".equals(status)
                ? "COMPLETED"
                : status
        );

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
                    ? order.getCreatedAt()
                    : null;

            for (Map<String, Object> entry : history) {
                if (java.util.Objects.equals(entry.get("status"), entry.get("oldStatus"))) {
                    continue; // A cancellation request/review did not advance the delivery timeline.
                }
                String recorded = normalizeStatus(
                        (String) entry.get("status")
                );

                if (states.get(i).equals(recorded)
                        || (i == 4 && "DELIVERED".equals(recorded))) {
                    timestamp = entry.get("updatedAt");
                }
            }

            step.put(
                    "at",
                    i <= current ? timestamp : null
            );

            steps.add(step);
        }

        return steps;
    }
}
