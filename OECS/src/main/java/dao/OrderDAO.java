package dao;

import db.CheckoutConnectionFactory;
import db.DBContext;
import model.Order;
import service.VariantTitleFormatter;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

public class OrderDAO {

    private final CheckoutConnectionFactory connections;
    private static final int MAX_PAGE_SIZE = 50;

    // A temporary SKU must not appear in search results or order details.
    private static final String VISIBLE_SKU =
            "CASE WHEN o.order_status IN ('PENDING','PENDING_PAYMENT','PENDING_CONFIRMATION') "
            + "THEN NULL "
            + "WHEN o.order_status IN ('CANCELLED','EXPIRED') THEN i.sku_code_snapshot "
            + "ELSE COALESCE(i.sku_code_snapshot, s.sku_code) END";

    private static final String SEARCH =
            "AND (? = N'' OR CONVERT(varchar(20), o.order_id) = ? "
            + "OR EXISTS (SELECT 1 "
            + "FROM dbo.ORDER_PRODUCT i, dbo.PRODUCT_SKU s, "
            + "dbo.PRODUCT_VARIANT v, dbo.PRODUCT p "
            + "WHERE i.sku_id = s.sku_id "
            + "AND s.variant_id = v.variant_id "
            + "AND v.product_id = p.product_id "
            + "AND i.order_id = o.order_id "
            + "AND (COALESCE(i.product_name_snapshot, p.product_name) LIKE ? ESCAPE '\\' "
            + "OR " + VISIBLE_SKU + " LIKE ? ESCAPE '\\'))) ";

    public OrderDAO() {
        this(() -> new DBContext().getConnection());
    }

    public OrderDAO(CheckoutConnectionFactory connections) {
        this.connections = connections;
    }

    private Connection getConnection() throws SQLException {
        Connection conn = connections.open();

        if (conn == null || conn.isClosed()) {
            throw new SQLException("Không kết nối được database.");
        }

        return conn;
    }

    // UC-08.2 - View Order History

    /**
     * UC-08.2 AF-01 matches an exact order ID or literal keywords in product names and assigned SKU
     * codes for the same account.
     */
    private int bindSearch(PreparedStatement ps, int accountId, String query)
            throws SQLException {

        String text = query == null ? "" : query.trim();

        String orderId = text.startsWith("#") ? text.substring(1) : text;

        String pattern = "%" + text.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
                .replace("[", "\\[") + "%";

        int index = 1;

        ps.setInt(index++, accountId);
        ps.setNString(index++, text);
        ps.setString(index++, orderId);
        ps.setNString(index++, pattern);
        ps.setNString(index++, pattern);

        return index;
    }

    /** UC-08.2 / BR-02: Count matching orders for the signed-in customer only. */
    public Map<String, Long> countPurchasesByStatus(
            int accountId, String query) throws SQLException {

        String sql = "SELECT o.order_status, COUNT_BIG(*) AS total "
                + "FROM dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE o.customer_id = c.customer_id "
                + "AND c.account_id = ? "
                + SEARCH
                + "GROUP BY o.order_status";

        Map<String, Long> counts = new LinkedHashMap<>();

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            bindSearch(ps, accountId, query);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    counts.put(
                            rs.getString("order_status"),
                            rs.getLong("total")
                    );
                }
            }
        }

        return counts;
    }

    /**
     * UC-08.2 (BR-02) returns the customer's matching orders by creation time and ID, newest
     * first. An empty status list includes all statuses.
     */
    public List<Order> findPurchasePage(
            int accountId, String query, List<String> statuses,
            long offset, int pageSize) throws SQLException {

        if (offset < 0 || pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Thông tin phân trang không hợp lệ."
            );
        }

        List<String> filter = statuses == null
                ? Collections.emptyList() : statuses;

        String sql = "SELECT o.*, c.account_id "
                + "FROM dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE o.customer_id = c.customer_id "
                + "AND c.account_id = ? "
                + SEARCH;

        if (!filter.isEmpty()) {
            sql += "AND o.order_status IN ("
                    + placeholders(filter.size()) + ") ";
        }

        sql += "ORDER BY o.created_at DESC, o.order_id DESC "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            int index = bindSearch(ps, accountId, query);

            for (String status : filter) {
                ps.setString(index++, status);
            }

            ps.setLong(index++, offset);
            ps.setInt(index, pageSize);

            return readOrders(ps);
        }
    }

    /**
     * UC-08.2 and UC-08.3 (BR-02) load saved quantities and prices for owned orders. Only
     * unreviewed lines within seven days of completed delivery can be reviewed.
     */
    public Map<Integer, List<Map<String, Object>>> findItemsForOrders(
            int accountId, List<Integer> ids) throws SQLException {

        Map<Integer, List<Map<String, Object>>> result =
                new LinkedHashMap<>();

        if (ids == null || ids.isEmpty()) {
            return result;
        }

        if (ids.size() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Số lượng đơn hàng vượt giới hạn."
            );
        }

        String sql = "SELECT i.order_product_id, i.order_id, i.sku_id, v.variant_id, v.product_id, "
                + "i.price, i.quantity, o.order_status, "
                // UC-12.1: Check each purchased unit without a query per item.
                + "CASE WHEN o.order_status = 'COMPLETED' "
                + "AND o.delivered_at BETWEEN DATEADD(DAY, -7, SYSDATETIME()) AND SYSDATETIME() "
                + "AND NOT EXISTS (SELECT 1 "
                + "FROM dbo.RETURN_REQUEST_PRODUCT rp, dbo.RETURN_REQUEST r "
                + "WHERE r.request_id = rp.request_id "
                + "AND r.order_id = i.order_id "
                + "AND rp.sku_id = i.sku_id AND r.request_status <> 'CANCELLED') "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.PRODUCT_REVIEW pr "
                + "WHERE pr.order_product_id = i.order_product_id) THEN 1 ELSE 0 END AS can_review, "
                + VISIBLE_SKU + " AS sku_code, "
                + CartDAO.VARIANT_LABEL_SQL + ", "
                + "COALESCE(i.product_name_snapshot, p.product_name) AS product_name, "
                + "COALESCE((SELECT TOP (1) img.image_url FROM dbo.PRODUCT_IMAGES img "
                + "WHERE img.variant_id = v.variant_id AND img.product_id = p.product_id "
                + "ORDER BY img.is_primary DESC, img.display_order, img.image_id), "
                + "p.image_url) AS image_url "
                + "FROM dbo.ORDER_PRODUCT i, dbo.PRODUCT_SKU s, "
                + "dbo.PRODUCT_VARIANT v, dbo.PRODUCT p, dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE i.sku_id = s.sku_id "
                + "AND s.variant_id = v.variant_id "
                + "AND v.product_id = p.product_id "
                + "AND i.order_id = o.order_id "
                + "AND o.customer_id = c.customer_id "
                + "AND c.account_id = ? "
                + "AND o.order_id IN (" + placeholders(ids.size()) + ") "
                + "ORDER BY i.order_id, i.order_product_id";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            int index = 2;

            for (int id : ids) {
                ps.setInt(index++, id);
            }

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    int orderId = rs.getInt("order_id");

                    result.computeIfAbsent(
                            orderId, key -> new ArrayList<>()
                    ).add(mapItem(rs));
                }
            }
        }

        return result;
    }

    private String placeholders(int size) {
        return String.join(", ", Collections.nCopies(size, "?"));
    }

    /** UC-08.3 / BR-02: Return null if the order is missing or belongs to another account. */
    public Order findByIdAndUser(int orderId, int accountId)
            throws SQLException {

        String sql = "SELECT o.*, c.account_id "
                + "FROM dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE o.customer_id = c.customer_id "
                + "AND c.account_id = ? "
                + "AND o.order_id = ?";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);
            ps.setInt(2, orderId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapOrder(rs) : null;
            }
        }
    }

    public List<Map<String, Object>> findItems(
            int orderId, int accountId) throws SQLException {

        return findItemsForOrders(accountId, List.of(orderId))
                .getOrDefault(orderId, new ArrayList<>());
    }

    /**
     * UC-08.3 (BR-02) reads the owned order's events in chronological order to build the tracking
     * timeline.
     */
    public List<Map<String, Object>> findHistory(
            int orderId, int accountId) throws SQLException {

        String sql = "SELECT h.status, h.old_status, h.reason, "
                + "h.actor_type, h.updated_at "
                + "FROM dbo.ORDER_STATUS_HISTORY h, dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE h.order_id = o.order_id "
                + "AND o.customer_id = c.customer_id "
                + "AND c.account_id = ? AND o.order_id = ? "
                + "AND h.delivery_event IS NULL "
                + "ORDER BY h.updated_at, h.status_id";

        List<Map<String, Object>> history = new ArrayList<>();

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);
            ps.setInt(2, orderId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> entry = new LinkedHashMap<>();

                    entry.put("status", rs.getString("status"));
                    entry.put("oldStatus", rs.getString("old_status"));
                    entry.put("reason", rs.getString("reason"));
                    entry.put("actorType", rs.getString("actor_type"));
                    entry.put("updatedAt", rs.getTimestamp("updated_at"));

                    history.add(entry);
                }
            }
        }

        return history;
    }

    // UC-08.1 - Place Order

    public static final class CartLine {
        public final int cartItemId;
        public final int variantId;
        public final int skuId;
        public final int quantity;
        public final BigDecimal price;
        public final String productName;

        CartLine(int cartItemId, int variantId, int skuId, int quantity, BigDecimal price, String productName) {
            this.cartItemId = cartItemId;
            this.variantId = variantId;
            this.skuId = skuId;
            this.quantity = quantity;
            this.price = price;
            this.productName = productName;
        }
    }

    public static final class VoucherResult {
        public final int id;
        public final String discountType;
        public final BigDecimal discountValue;
        public final BigDecimal maxDiscount;

        VoucherResult(int id, String discountType, BigDecimal discountValue, BigDecimal maxDiscount) {
            this.id = id;
            this.discountType = discountType;
            this.discountValue = discountValue;
            this.maxDiscount = maxDiscount;
        }
    }

    /**
     * UC-08.1 (BR-01, BR-02) resolves the customer ID only for an active account that is neither deleted
     * nor currently locked.
     */
    public int requireActiveCustomer(Connection conn, int userId) throws SQLException {
        String sql = "SELECT c.customer_id FROM dbo.CUSTOMER c, dbo.IDENTITY_DIRECTORY a "
                + "WHERE c.account_id = a.account_id AND a.account_id = ? "
                + "AND a.account_type = 'CUSTOMER' AND a.is_active = 1 AND a.deleted_at IS NULL "
                + "AND (a.locked_until IS NULL OR a.locked_until <= SYSDATETIME())";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Tài khoản khách hàng không hợp lệ.");
                }
                return rs.getInt("customer_id");
            }
        }
    }

    /**
     * UC-08.1 (BR-02, FR-03) reads an owned delivery address under lock and copies its recipient details
     * into the order.
     */
    public void loadShippingAddress(Connection conn, Order order) throws SQLException {
        String sql = "SELECT recipient_name, phone_number, address_line FROM dbo.CUSTOMER_ADDRESS "
                + "WITH (HOLDLOCK) WHERE address_id = ? AND customer_id = ? AND is_deleted = 0";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, order.getAddressId());
            ps.setInt(2, order.getCustomerId());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Địa chỉ không hợp lệ.");
                }
                order.setRecipientName(rs.getString("recipient_name"));
                order.setRecipientPhone(rs.getString("phone_number"));
                order.setShippingAddress(rs.getString("address_line"));
            }
        }
    }

    /**
     * UC-08.1 (BR-07, BR-08, BR-09, BR-28): Lock selected cart lines and validate
     * current prices and usable stock (physical stock minus defective units).
     */
    public List<CartLine> lockCartItems(Connection conn, int customerId, List<Integer> selectedIds)
            throws SQLException {
        boolean selectedMode = selectedIds != null;
        List<CartLine> lines = new ArrayList<>();
        List<String> unavailable = new ArrayList<>();
        StringBuilder itemsSql = new StringBuilder("SELECT ci.CART_PRODUCT_id, ci.variant_id, "
                + "ci.quantity, p.product_name, v.price, v.stock_quantity, v.defective_quantity, "
                + "v.is_active AS variant_active, p.is_active AS product_active, p.is_archived, "
                + "c.is_active AS category_active, b.is_active AS brand_active, "
                // BR-07: Keep the cart line visible even when no active SKU exists.
                + "(SELECT MIN(s.sku_id) "
                + "FROM dbo.PRODUCT_SKU s WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE s.variant_id = v.variant_id AND s.is_active = 1) AS sku_id "
                + "FROM dbo.CART_PRODUCT ci WITH (UPDLOCK, HOLDLOCK), "
                + "dbo.PRODUCT_VARIANT v WITH (UPDLOCK, HOLDLOCK), "
                + "dbo.PRODUCT p, dbo.CATEGORY c, dbo.BRAND b "
                + "WHERE ci.variant_id = v.variant_id "
                + "AND v.product_id = p.product_id "
                + "AND p.category_id = c.category_id "
                + "AND p.brand_id = b.brand_id "
                + "AND ci.customer_id = ? ");
        if (selectedMode) {
            itemsSql.append("AND ci.CART_PRODUCT_id IN (").append(placeholders(selectedIds.size())).append(") ");
        }
        itemsSql.append("ORDER BY v.variant_id, ci.CART_PRODUCT_id");
        try (PreparedStatement ps = conn.prepareStatement(itemsSql.toString())) {
            int index = 1;
            ps.setInt(index++, customerId);
            if (selectedMode) {
                for (Integer id : selectedIds) {
                    ps.setInt(index++, id);
                }
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int cartItemId = rs.getInt("CART_PRODUCT_id");
                    int variantId = rs.getInt("variant_id");
                    int quantity = rs.getInt("quantity");
                    BigDecimal price = rs.getBigDecimal("price");
                    int available = rs.getInt("stock_quantity")
                            - rs.getInt("defective_quantity");
                    String name = rs.getString("product_name");
                    int skuId = rs.getInt("sku_id");
                    boolean active = rs.getBoolean("variant_active") && rs.getBoolean("product_active")
                            && !rs.getBoolean("is_archived") && rs.getBoolean("category_active")
                            && rs.getBoolean("brand_active") && skuId > 0;
                    if (!active || quantity <= 0 || quantity > available || price == null || price.signum() < 0) {
                        unavailable.add(name + " (biến thể #" + variantId + ")");
                    } else {
                        // BR-18: This provisional SKU identifies the variant until confirmation.
                        lines.add(new CartLine(cartItemId, variantId, skuId, quantity, price, name));
                    }
                }
            }
        }
        if (!unavailable.isEmpty()) {
            throw new IllegalArgumentException("Sản phẩm không còn khả dụng hoặc không đủ hàng: "
                    + String.join(", ", unavailable) + ".");
        }
        return lines;
    }

    /**
     * UC-08.1 (BR-11, BR-13) locks the voucher and checks validity, minimum spend and usage
     * limits. Cancelled and expired orders no longer consume a use.
     */
    public VoucherResult lockVoucher(Connection conn, int customerId, String voucherCode,
            BigDecimal subtotal) throws SQLException {
        String sql = "SELECT voucher_id, discount_type, discount_value, "
                + "max_discount, usage_limit, per_user_limit FROM dbo.VOUCHER WITH (UPDLOCK, HOLDLOCK) "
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
                    throw new IllegalArgumentException("Voucher hết hạn hoặc chưa đủ điều kiện.");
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
            throw new IllegalArgumentException("Giá trị giảm giá không hợp lệ.");
        }

        // Count global and per-customer voucher usage.
        sql = "SELECT COUNT_BIG(*) AS total_used, COALESCE(SUM( CASE WHEN o.customer_id = ? "
                + "THEN CAST(1 AS BIGINT) ELSE CAST(0 AS BIGINT) END ), 0) AS user_used "
                + "FROM dbo.VOUCHER_USAGE vu, dbo.[ORDER] o "
                + "WHERE vu.order_id = o.order_id AND vu.voucher_id = ? "
                + "AND o.order_status NOT IN ('CANCELLED', 'EXPIRED')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setInt(2, voucherId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                long totalUsed = rs.getLong("total_used");
                long userUsed = rs.getLong("user_used");
                if (usageLimit != null && totalUsed >= usageLimit) {
                    throw new IllegalArgumentException("Voucher đã hết lượt sử dụng.");
                }
                if (perUserLimit != null && userUsed >= perUserLimit) {
                    throw new IllegalArgumentException("Bạn đã sử dụng hết lượt Voucher này.");
                }
            }
        }
        return new VoucherResult(voucherId, discountType, discountValue, maxDiscount);
    }

    /**
     * BR-14: Set the initial deadline once, relative to order creation.
     * SQL Server stores created_at in local time and payment_expires_at in UTC.
     */
    public void setPaymentExpiration(Connection conn, int orderId, int minutes) throws SQLException {
        String sql = "UPDATE dbo.[ORDER] SET payment_expires_at = DATEADD(MINUTE, "
                + "? - DATEPART(TZOFFSET, SYSDATETIMEOFFSET()), created_at) WHERE order_id = ? "
                + "AND order_status = 'PENDING_PAYMENT' AND payment_expires_at IS NULL";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, minutes);
            ps.setInt(2, orderId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("Không thể thiết lập thời hạn thanh toán.");
            }
        }
    }

    /**
     * UC-08.1 (BR-13): Save voucher usage with the order. Cancelled and expired
     * orders retain the record but no longer consume a use.
     */
    public void recordVoucherUsage(Connection conn, int voucherId, int orderId) throws SQLException {
        String sql = "INSERT INTO dbo.VOUCHER_USAGE (voucher_id, order_id, used_at) "
                + "VALUES (?, ?, DATEADD(HOUR, 7, SYSUTCDATETIME()))";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, voucherId);
            ps.setInt(2, orderId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("Không lưu được lượt sử dụng Voucher.");
            }
        }
    }

    /**
     * UC-08.1 removes only the purchased lines owned by this customer. A missing line aborts the
     * transaction.
     */
    public void removePurchasedItems(Connection conn, int customerId, List<CartLine> lines) throws SQLException {
        String sql = "DELETE FROM dbo.CART_PRODUCT WHERE customer_id = ? AND CART_PRODUCT_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (CartLine line : lines) {
                ps.setInt(1, customerId);
                ps.setInt(2, line.cartItemId);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Không thể xóa sản phẩm đã đặt khỏi giỏ hàng.");
                }
            }
        }
    }

    /**
     * UC-08.1 (BR-02) finds the saved order for the same account and checkout token,
     * including its current payment state.
     */
    public Order findByToken(
            Connection conn, int accountId, String checkoutToken)
            throws SQLException {

        String sql = "SELECT o.*, c.account_id "
                + "FROM dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE o.customer_id = c.customer_id "
                + "AND c.account_id = ? "
                + "AND o.checkout_token = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);
            ps.setString(2, checkoutToken);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapOrder(rs) : null;
            }
        }
    }

    /**
     * UC-08.1 saves the delivery details, totals, initial statuses and checkout token in the
     * caller's transaction and returns the generated order ID.
     */
    public int insert(Connection conn, Order order, String checkoutToken)
            throws SQLException {

        if (order.getCustomerId() <= 0) {
            throw new IllegalArgumentException(
                    "Customer ID không hợp lệ."
            );
        }

        String sql = "INSERT INTO dbo.[ORDER] "
                + "(customer_id, address_id, total_amount, shipping_fee, "
                + "order_status, payment_method, payment_status, "
                + "recipient_name, recipient_phone, shipping_address, "
                + "discount_amount, checkout_token) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(
                sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, order.getCustomerId());
            ps.setInt(2, order.getAddressId());
            ps.setBigDecimal(3, order.getTotalAmount());
            ps.setBigDecimal(4, order.getShippingFee());
            ps.setString(5, order.getOrderStatus());
            ps.setString(6, order.getPaymentMethod());
            ps.setString(7, order.getPaymentStatus());
            ps.setNString(8, order.getRecipientName());
            ps.setString(9, order.getRecipientPhone());
            ps.setNString(10, order.getShippingAddress());
            ps.setBigDecimal(11, order.getDiscountAmount());
            ps.setString(12, checkoutToken);

            if (ps.executeUpdate() != 1) {
                throw new SQLException("Không thể tạo đơn hàng.");
            }

            try (ResultSet rs = ps.getGeneratedKeys()) {

                if (!rs.next()) {
                    throw new SQLException(
                            "Không lấy được mã đơn hàng."
                    );
                }

                return rs.getInt(1);
            }
        }
    }

    /**
     * UC-08.1 saves the original name, price and quantity with a provisional SKU. Physical units
     * are assigned at confirmation under BR-18.
     */
    public void insertItem(
            Connection conn, int orderId, int skuId,
            BigDecimal price, int quantity) throws SQLException {

        String sql = "INSERT INTO dbo.ORDER_PRODUCT "
                + "(order_id, sku_id, price, quantity, "
                + "product_name_snapshot, sku_code_snapshot) "
                + "SELECT ?, s.sku_id, ?, ?, p.product_name, NULL "
                + "FROM dbo.PRODUCT_SKU s, dbo.PRODUCT_VARIANT v, dbo.PRODUCT p "
                + "WHERE s.variant_id = v.variant_id "
                + "AND v.product_id = p.product_id "
                + "AND s.sku_id = ? "
                + "AND s.is_active = 1 "
                + "AND v.is_active = 1 "
                + "AND p.is_active = 1";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);
            ps.setBigDecimal(2, price);
            ps.setInt(3, quantity);
            ps.setInt(4, skuId);

            if (ps.executeUpdate() != 1) {
                throw new SQLException(
                        "Không lưu được sản phẩm trong đơn hàng."
                );
            }
        }
    }

    /**
     * UC-08.1 records the initial status and customer account in the same transaction as the
     * order.
     */
    public void addHistory(Connection conn, int orderId, String status, int accountId)
            throws SQLException {
        String sql = "INSERT INTO dbo.ORDER_STATUS_HISTORY "
                + "(order_id, status, actor_type, changed_by_account_id) "
                + "VALUES (?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);
            ps.setNString(2, status);
            ps.setString(3, "CUSTOMER");
            ps.setInt(4, accountId);

            if (ps.executeUpdate() != 1) {
                throw new SQLException(
                        "Không thể lưu lịch sử tạo đơn hàng."
                );
            }
        }
    }

    // Result mapping

    private List<Order> readOrders(PreparedStatement ps)
            throws SQLException {

        List<Order> orders = new ArrayList<>();

        try (ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                orders.add(mapOrder(rs));
            }
        }

        return orders;
    }

    private Order mapOrder(ResultSet rs) throws SQLException {

        Order order = new Order();

        order.setOrderId(rs.getInt("order_id"));
        order.setAccountId(rs.getInt("account_id"));
        order.setCustomerId(rs.getInt("customer_id"));
        order.setAddressId(rs.getInt("address_id"));

        order.setTotalAmount(rs.getBigDecimal("total_amount"));
        order.setShippingFee(rs.getBigDecimal("shipping_fee"));
        order.setDiscountAmount(rs.getBigDecimal("discount_amount"));

        order.setOrderStatus(rs.getString("order_status"));
        order.setPaymentMethod(rs.getString("payment_method"));
        order.setPaymentStatus(rs.getString("payment_status"));

        order.setRecipientName(rs.getString("recipient_name"));
        order.setRecipientPhone(rs.getString("recipient_phone"));
        order.setShippingAddress(rs.getString("shipping_address"));

        order.setCancelRequestStatus(rs.getString("cancel_request_status"));
        order.setCancelRequestReason(rs.getString("cancel_request_reason"));
        order.setCancelReviewNote(rs.getString("cancel_review_note"));

        order.setCreatedAt(rs.getTimestamp("created_at"));

        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));

        order.setPaymentExpiresAt(
                rs.getTimestamp("payment_expires_at", utc)
        );

        return order;
    }

    /**
     * UC-08.2 and UC-08.3 map an order line for the customer's order history and detail views.
     * Adds the same title and color used at checkout while retaining the original fields
     * for the order success page.
     *
     * @param rs the current row of the order item query
     * @return the order line with display fields, price, quantity and SKU information
     * @throws SQLException if a column cannot be read
     */
    private Map<String, Object> mapItem(ResultSet rs)
            throws SQLException {

        String sku = rs.getString("sku_code");

        if (sku == null) {

            String status = rs.getString("order_status");

            boolean closed = "CANCELLED".equals(status)
                    || "EXPIRED".equals(status);

            sku = closed ? "Không gán" : "Chưa gán";
        }

        Map<String, Object> item = new LinkedHashMap<>();

        item.put("canReview", rs.getBoolean("can_review"));
        item.put("orderItemId", rs.getInt("order_product_id"));
        item.put("orderProductId", rs.getInt("order_product_id"));
        item.put("skuId", rs.getInt("sku_id"));
        item.put("variantId", rs.getInt("variant_id"));
        String productName = rs.getString("product_name");
        String variantLabel = rs.getString("variant_label");
        item.put("productName", productName);
        item.put("variantLabel", variantLabel);
        item.putAll(VariantTitleFormatter.formatOrderItem(productName, variantLabel));
        item.put("productId", rs.getInt("product_id"));
        item.put("imageUrl", rs.getString("image_url"));
        item.put("skuCode", sku);
        item.put("price", rs.getBigDecimal("price"));
        item.put("quantity", rs.getInt("quantity"));

        return item;
    }
}
