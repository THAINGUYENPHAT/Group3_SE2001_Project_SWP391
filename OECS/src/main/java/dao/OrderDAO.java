package dao;

import db.CheckoutConnectionFactory;
import db.DBContext;
import model.Order;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

public class OrderDAO {

    private final CheckoutConnectionFactory connections;
    private static final int MAX_PAGE_SIZE = 50;

    // BR-03: Only read orders owned by the signed-in account.
    private static final String MY_ORDERS =
            "FROM dbo.[ORDER] o "
            + "JOIN dbo.CUSTOMER c ON c.customer_id = o.customer_id "
            + "WHERE c.account_id = ? ";

    private static final String SELECT_ORDER =
            "SELECT o.*, c.account_id " + MY_ORDERS;

    private static final String NEWEST_FIRST =
            "ORDER BY o.created_at DESC, o.order_id DESC ";

    private static final String ITEM_TABLES =
            "FROM dbo.ORDER_PRODUCT i "
            + "JOIN dbo.PRODUCT_SKU s ON s.sku_id = i.sku_id "
            + "JOIN dbo.PRODUCT_VARIANT v ON v.variant_id = s.variant_id "
            + "JOIN dbo.PRODUCT p ON p.product_id = v.product_id ";

    // A temporary SKU must not appear in search results or order details.
    private static final String VISIBLE_SKU =
            "CASE WHEN o.order_status IN ('PENDING','PENDING_PAYMENT','PENDING_CONFIRMATION') "
            + "THEN NULL "
            + "WHEN o.order_status IN ('CANCELLED','EXPIRED') THEN i.sku_code_snapshot "
            + "ELSE COALESCE(i.sku_code_snapshot, s.sku_code) END";

    private static final String SEARCH =
            "AND (? = N'' OR CONVERT(varchar(20), o.order_id) = ? "
            + "OR EXISTS (SELECT 1 " + ITEM_TABLES
            + "WHERE i.order_id = o.order_id "
            + "AND (COALESCE(i.product_name_snapshot, p.product_name) LIKE ? ESCAPE '\\' "
            + "OR " + VISIBLE_SKU + " LIKE ? ESCAPE '\\'))) ";

    private static final String SELECT_ITEMS =
            "SELECT i.order_product_id, i.order_id, i.sku_id, v.variant_id, v.product_id, "
            + "i.price, i.quantity, o.order_status, "
            + VISIBLE_SKU + " AS sku_code, "
            + CartDAO.VARIANT_LABEL_SQL + ", "
            + "COALESCE(i.product_name_snapshot, p.product_name) AS product_name, "
            + "COALESCE((SELECT TOP (1) img.image_url FROM dbo.PRODUCT_IMAGES img "
            + "WHERE img.variant_id = v.variant_id AND img.product_id = p.product_id "
            + "ORDER BY img.is_primary DESC, img.display_order, img.image_id), "
            + "p.image_url) AS image_url "
            + ITEM_TABLES
            + "JOIN dbo.[ORDER] o ON o.order_id = i.order_id "
            + "JOIN dbo.CUSTOMER c ON c.customer_id = o.customer_id "
            + "WHERE c.account_id = ? ";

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

    // UC-8.2 - View Order History

    public List<Order> findByUser(int accountId) throws SQLException {
        try (Connection conn = getConnection()) {
            return findByUser(conn, accountId);
        }
    }

    public List<Order> findByUser(Connection conn, int accountId)
            throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement(
                SELECT_ORDER + NEWEST_FIRST)) {

            ps.setInt(1, accountId);

            return readOrders(ps);
        }
    }

    /**
     * Binds the same search criteria for the tab counts and the order list.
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

    public Map<String, Long> countPurchasesByStatus(
            int accountId, String query) throws SQLException {

        String sql = "SELECT o.order_status, COUNT_BIG(*) AS total "
                + MY_ORDERS + SEARCH + "GROUP BY o.order_status";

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
     * Returns one page of matching orders.
     * An empty status list includes all statuses.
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

        String sql = SELECT_ORDER + SEARCH;

        if (!filter.isEmpty()) {
            sql += "AND o.order_status IN ("
                    + placeholders(filter.size()) + ") ";
        }

        sql += NEWEST_FIRST + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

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
     * Loads all items on the page in one query
     * and keeps each order line separate.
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

        String sql = SELECT_ITEMS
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

    // UC-8.3 - View My Order Detail

    /**
     * Returns null if the order does not exist
     * or belongs to another account.
     */
    public Order findByIdAndUser(int orderId, int accountId)
            throws SQLException {

        String sql = SELECT_ORDER + "AND o.order_id = ?";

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
     * Reads events in chronological order for the tracking timeline.
     */
    public List<Map<String, Object>> findHistory(
            int orderId, int accountId) throws SQLException {

        String sql = "SELECT h.status, h.old_status, h.reason, "
                + "h.actor_type, h.updated_at "
                + "FROM dbo.ORDER_STATUS_HISTORY h "
                + "JOIN dbo.[ORDER] o ON o.order_id = h.order_id "
                + "JOIN dbo.CUSTOMER c ON c.customer_id = o.customer_id "
                + "WHERE c.account_id = ? AND o.order_id = ? "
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

    // UC-8.1 - Place Order

    public Integer findIdByToken(int accountId, String checkoutToken)
            throws SQLException {

        try (Connection conn = getConnection()) {
            return findIdByToken(conn, accountId, checkoutToken);
        }
    }

    public Integer findIdByToken(
            Connection conn, int accountId, String checkoutToken)
            throws SQLException {

        String sql = "SELECT o.order_id "
                + MY_ORDERS + "AND o.checkout_token = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);
            ps.setString(2, checkoutToken);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("order_id") : null;
            }
        }
    }

    public int insert(Connection conn, Order order)
            throws SQLException {

        return insert(conn, order, null);
    }

    /**
     * Inserts the order using the checkout transaction
     * and returns its generated ID.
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
     * Saves the product name and price.
     * Staff assign physical SKUs at confirmation.
     */
    public void insertItem(
            Connection conn, int orderId, int skuId,
            BigDecimal price, int quantity) throws SQLException {

        String sql = "INSERT INTO dbo.ORDER_PRODUCT "
                + "(order_id, sku_id, price, quantity, "
                + "product_name_snapshot, sku_code_snapshot) "
                + "SELECT ?, s.sku_id, ?, ?, p.product_name, NULL "
                + "FROM dbo.PRODUCT_SKU s "
                + "JOIN dbo.PRODUCT_VARIANT v "
                + "ON v.variant_id = s.variant_id "
                + "JOIN dbo.PRODUCT p ON p.product_id = v.product_id "
                + "WHERE s.sku_id = ? "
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

    public void addHistory(Connection conn, int orderId, String status)
            throws SQLException {

        saveHistory(conn, orderId, status, null);
    }

    public void addHistory(
            Connection conn, int orderId, String status, int accountId)
            throws SQLException {

        saveHistory(conn, orderId, status, accountId);
    }

    private void saveHistory(
            Connection conn, int orderId, String status, Integer accountId)
            throws SQLException {

        String sql = "INSERT INTO dbo.ORDER_STATUS_HISTORY "
                + "(order_id, status, actor_type, changed_by_account_id) "
                + "VALUES (?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);
            ps.setNString(2, status);
            ps.setString(3, accountId == null ? null : "CUSTOMER");
            ps.setObject(4, accountId, Types.INTEGER);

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

        item.put("orderItemId", rs.getInt("order_product_id"));
        item.put("orderProductId", rs.getInt("order_product_id"));
        item.put("skuId", rs.getInt("sku_id"));
        item.put("variantId", rs.getInt("variant_id"));
        item.put("variantLabel", rs.getString("variant_label"));
        item.put("productId", rs.getInt("product_id"));
        item.put("imageUrl", rs.getString("image_url"));
        item.put("skuCode", sku);
        item.put("productName", rs.getString("product_name"));
        item.put("price", rs.getBigDecimal("price"));
        item.put("quantity", rs.getInt("quantity"));

        return item;
    }
}