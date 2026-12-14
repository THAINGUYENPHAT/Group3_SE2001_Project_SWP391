package dao;

import db.DBContext;
import db.CheckoutConnectionFactory;
import model.Order;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

public class OrderDAO {

    private final CheckoutConnectionFactory connections;

    private static final String ORDER_SELECT =
            "SELECT o.*, c.account_id AS user_id "
            + "FROM dbo.[ORDER] o "
            + "INNER JOIN dbo.CUSTOMER c "
            + "ON c.customer_id = o.customer_id ";

    private static final String PURCHASE_SEARCH =
            "FROM dbo.[ORDER] o "
            + "INNER JOIN dbo.CUSTOMER c "
            + "ON c.customer_id = o.customer_id "
            + "WHERE c.account_id = ? "
            + "AND (? = N'' "
            + "OR CONVERT(varchar(20), o.order_id) = ? "
            + "OR EXISTS ( "
            + "SELECT 1 FROM dbo.ORDER_PRODUCT si "
            + "INNER JOIN dbo.PRODUCT_SKU ss "
            + "ON ss.sku_id = si.sku_id "
            + "INNER JOIN dbo.PRODUCT_VARIANT sv "
            + "ON sv.variant_id = ss.variant_id "
            + "INNER JOIN dbo.PRODUCT sp "
            + "ON sp.product_id = sv.product_id "
            + "WHERE si.order_id = o.order_id "
            + "AND (COALESCE(si.product_name_snapshot, "
            + "sp.product_name) LIKE ? ESCAPE '\\' "
            + "OR (o.order_status NOT IN ('PENDING_PAYMENT','PENDING_CONFIRMATION') "
            + "AND (si.sku_code_snapshot IS NOT NULL OR o.order_status NOT IN ('CANCELLED','EXPIRED')) "
            + "AND COALESCE(si.sku_code_snapshot, "
            + "ss.sku_code) LIKE ? ESCAPE '\\')))) ";

    private static final String ITEM_SELECT =
            "SELECT i.order_product_id, i.order_id, "
            + "i.sku_id, s.variant_id, v.product_id, "
            + "i.price, i.quantity, "
            + "CASE WHEN o.order_status IN ('PENDING_PAYMENT','PENDING_CONFIRMATION') "
            + "THEN N'Chưa gán' WHEN o.order_status IN ('CANCELLED','EXPIRED') "
            + "AND i.sku_code_snapshot IS NULL THEN N'Không gán' "
            + "ELSE COALESCE(i.sku_code_snapshot, "
            + "s.sku_code) END AS sku_code, "
            + "COALESCE(i.product_name_snapshot, "
            + "p.product_name) AS product_name, "
            + "p.image_url "
            + "FROM dbo.ORDER_PRODUCT i "
            + "INNER JOIN dbo.[ORDER] o "
            + "ON o.order_id = i.order_id "
            + "INNER JOIN dbo.CUSTOMER c "
            + "ON c.customer_id = o.customer_id "
            + "INNER JOIN dbo.PRODUCT_SKU s "
            + "ON s.sku_id = i.sku_id "
            + "INNER JOIN dbo.PRODUCT_VARIANT v "
            + "ON v.variant_id = s.variant_id "
            + "INNER JOIN dbo.PRODUCT p "
            + "ON p.product_id = v.product_id ";

    public OrderDAO() {
        this(() -> new DBContext().getConnection());
    }

    public OrderDAO(CheckoutConnectionFactory connections) {
        this.connections = connections;
    }

    private Connection getConnection() throws SQLException {

        Connection conn = connections.open();

        if (conn == null || conn.isClosed()) {
            throw new SQLException(
                    "Không kết nối được database."
            );
        }

        return conn;
    }

    // 1. GET ALL ORDERS OF CUSTOMER

    public List<Order> findByUser(int userId)
            throws SQLException {

        try (Connection conn = getConnection()) {
            return findByUser(conn, userId);
        }
    }

    public List<Order> findByUser(
            Connection conn, int userId)
            throws SQLException {

        List<Order> orders = new ArrayList<>();

        String sql = ORDER_SELECT
                + "WHERE c.account_id = ? "
                + "ORDER BY o.created_at DESC, o.order_id DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    orders.add(mapOrder(rs));
                }
            }
        }

        return orders;
    }

    // 2. BIND PURCHASE SEARCH

    private int bindPurchaseSearch(
            PreparedStatement ps, int userId, String query)
            throws SQLException {

        String text = query == null ? "" : query.trim();

        String pattern = "%"
                + text.replace("\\", "\\\\")
                      .replace("%", "\\%")
                      .replace("_", "\\_")
                      .replace("[", "\\[")
                + "%";

        ps.setInt(1, userId);
        ps.setNString(2, text);
        ps.setString(3, text.startsWith("#")
                ? text.substring(1) : text);
        ps.setNString(4, pattern);
        ps.setNString(5, pattern);

        return 6;
    }

    // 3. COUNT ORDERS BY STATUS

    public Map<String, Long> countPurchasesByStatus(
            int userId, String query)
            throws SQLException {

        Map<String, Long> counts = new LinkedHashMap<>();

        String sql =
                "SELECT o.order_status, COUNT_BIG(*) AS total "
                + PURCHASE_SEARCH
                + "GROUP BY o.order_status";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            bindPurchaseSearch(ps, userId, query);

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

    // 4. FIND PURCHASE PAGE

    public List<Order> findPurchasePage(
            int userId, String query, List<String> statuses,
            long offset, int pageSize)
            throws SQLException {

        if (offset < 0 || pageSize < 1 || pageSize > 50) {
            throw new IllegalArgumentException(
                    "Thông tin phân trang không hợp lệ."
            );
        }

        List<String> filter = statuses == null
                ? Collections.emptyList() : statuses;

        String statusFilter = filter.isEmpty()
                ? ""
                : "AND o.order_status IN ("
                + String.join(",", Collections.nCopies(
                        filter.size(), "?"))
                + ") ";

        String sql = "SELECT o.*, c.account_id AS user_id "
                + PURCHASE_SEARCH
                + statusFilter
                + "ORDER BY o.created_at DESC, o.order_id DESC "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        List<Order> result = new ArrayList<>();

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            int index = bindPurchaseSearch(ps, userId, query);

            for (String status : filter) {
                ps.setString(index++, status);
            }

            ps.setLong(index++, offset);
            ps.setInt(index, pageSize);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    result.add(mapOrder(rs));
                }
            }
        }

        return result;
    }

    // 5. GET ITEMS FOR MULTIPLE ORDERS

    public Map<Integer, List<Map<String, Object>>> findItemsForOrders(
            int userId, List<Integer> ids)
            throws SQLException {

        Map<Integer, List<Map<String, Object>>> result =
                new LinkedHashMap<>();

        if (ids == null || ids.isEmpty()) {
            return result;
        }

        if (ids.size() > 50) {
            throw new IllegalArgumentException(
                    "Số lượng đơn hàng vượt giới hạn."
            );
        }

        String sql = ITEM_SELECT
                + "WHERE c.account_id = ? "
                + "AND o.order_id IN ("
                + String.join(",", Collections.nCopies(
                        ids.size(), "?"))
                + ") ORDER BY i.order_id, i.order_product_id";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);

            for (int i = 0; i < ids.size(); i++) {
                ps.setInt(i + 2, ids.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    result.computeIfAbsent(
                            rs.getInt("order_id"),
                            key -> new ArrayList<>()
                    ).add(mapItem(rs));
                }
            }
        }

        return result;
    }

    // 6. INSERT ORDER

    public int insert(Connection conn, Order order)
            throws SQLException {

        return insert(conn, order, null);
    }

    public int insert(
            Connection conn, Order order, String checkoutToken)
            throws SQLException {

        if (order.getCustomerId() <= 0) {
            throw new IllegalArgumentException(
                    "Customer ID không hợp lệ."
            );
        }

        String sql = "INSERT INTO dbo.[ORDER] "
                + "(customer_id, address_id, total_amount, "
                + "shipping_fee, order_status, payment_method, "
                + "payment_status, recipient_name, recipient_phone, "
                + "shipping_address, discount_amount, checkout_token) "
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

    // 7. INSERT ORDER PRODUCT

    public void insertItem(
            Connection conn, int orderId, int skuId,
            BigDecimal price, int quantity)
            throws SQLException {

        String sql = "INSERT INTO dbo.ORDER_PRODUCT "
                + "(order_id, sku_id, price, quantity, "
                + "product_name_snapshot, sku_code_snapshot) "
                + "SELECT ?, s.sku_id, ?, ?, "
                + "p.product_name, NULL "
                + "FROM dbo.PRODUCT_SKU s "
                + "INNER JOIN dbo.PRODUCT_VARIANT v "
                + "ON v.variant_id = s.variant_id "
                + "INNER JOIN dbo.PRODUCT p "
                + "ON p.product_id = v.product_id "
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

    // 8. ADD ORDER HISTORY

    public void addHistory(
            Connection conn, int orderId, String status)
            throws SQLException {

        String sql = "INSERT INTO dbo.ORDER_STATUS_HISTORY "
                + "(order_id, status) VALUES (?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);
            ps.setString(2, status);

            if (ps.executeUpdate() != 1) {
                throw new SQLException(
                        "Không thể lưu lịch sử đơn hàng."
                );
            }
        }
    }

    public void addHistory(
            Connection conn, int orderId,
            String status, int accountId)
            throws SQLException {

        String sql = "INSERT INTO dbo.ORDER_STATUS_HISTORY "
                + "(order_id, status, actor_type, "
                + "changed_by_account_id) "
                + "VALUES (?, ?, 'CUSTOMER', ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);
            ps.setString(2, status);
            ps.setInt(3, accountId);

            if (ps.executeUpdate() != 1) {
                throw new SQLException(
                        "Không thể lưu lịch sử tạo đơn hàng."
                );
            }
        }
    }

    // 9. FIND ORDER BY CHECKOUT TOKEN

    public Integer findIdByToken(
            Connection conn, int userId, String checkoutToken)
            throws SQLException {

        String sql = "SELECT o.order_id "
                + "FROM dbo.[ORDER] o "
                + "INNER JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = o.customer_id "
                + "WHERE c.account_id = ? "
                + "AND o.checkout_token = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setString(2, checkoutToken);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next()
                        ? rs.getInt("order_id") : null;
            }
        }
    }

    public Integer findIdByToken(
            int userId, String checkoutToken)
            throws SQLException {

        try (Connection conn = getConnection()) {

            return findIdByToken(
                    conn, userId, checkoutToken
            );
        }
    }

    // 10. FIND ORDER BY ID AND ACCOUNT

    public Order findByIdAndUser(int orderId, int userId)
            throws SQLException {

        String sql = ORDER_SELECT
                + "WHERE o.order_id = ? "
                + "AND c.account_id = ?";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);
            ps.setInt(2, userId);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next() ? mapOrder(rs) : null;
            }
        }
    }

    // 11. FIND ORDER ITEMS

    public List<Map<String, Object>> findItems(
            int orderId, int userId)
            throws SQLException {

        List<Map<String, Object>> items = new ArrayList<>();

        String sql = ITEM_SELECT
                + "WHERE o.order_id = ? "
                + "AND c.account_id = ? "
                + "ORDER BY i.order_product_id";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);
            ps.setInt(2, userId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    items.add(mapItem(rs));
                }
            }
        }

        return items;
    }

    // 12. FIND ORDER HISTORY

    public List<Map<String, Object>> findHistory(
            int orderId, int userId)
            throws SQLException {

        List<Map<String, Object>> history = new ArrayList<>();

        String sql = "SELECT h.status, h.old_status, "
                + "h.reason, h.actor_type, h.updated_at "
                + "FROM dbo.ORDER_STATUS_HISTORY h "
                + "INNER JOIN dbo.[ORDER] o "
                + "ON o.order_id = h.order_id "
                + "INNER JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = o.customer_id "
                + "WHERE o.order_id = ? "
                + "AND c.account_id = ? "
                + "ORDER BY h.updated_at, h.status_id";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);
            ps.setInt(2, userId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> entry =
                            new LinkedHashMap<>();

                    entry.put("status",
                            rs.getString("status"));

                    entry.put("oldStatus",
                            rs.getString("old_status"));

                    entry.put("reason",
                            rs.getString("reason"));

                    entry.put("actorType",
                            rs.getString("actor_type"));

                    entry.put("updatedAt",
                            rs.getTimestamp("updated_at"));

                    history.add(entry);
                }
            }
        }

        return history;
    }

    // 13. MAP ORDER

    private Order mapOrder(ResultSet rs)
            throws SQLException {

        Order order = new Order();

        order.setOrderId(rs.getInt("order_id"));
        order.setAccountId(rs.getInt("user_id"));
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

        order.setCancelRequestStatus(
                rs.getString("cancel_request_status"));

        order.setCancelRequestReason(
                rs.getString("cancel_request_reason"));

        order.setCancelReviewNote(
                rs.getString("cancel_review_note"));

        order.setCreatedAt(rs.getTimestamp("created_at"));

        order.setPaymentExpiresAt(
                rs.getTimestamp("payment_expires_at",
                        Calendar.getInstance(
                                TimeZone.getTimeZone("UTC")))
        );

        return order;
    }

    // 14. MAP ORDER PRODUCT

    private Map<String, Object> mapItem(ResultSet rs)
            throws SQLException {

        Map<String, Object> item = new LinkedHashMap<>();

        item.put("orderItemId",
                rs.getInt("order_product_id"));

        item.put("orderProductId",
                rs.getInt("order_product_id"));

        item.put("skuId", rs.getInt("sku_id"));
        item.put("variantId", rs.getInt("variant_id"));
        item.put("productId", rs.getInt("product_id"));

        item.put("imageUrl", rs.getString("image_url"));
        item.put("skuCode", rs.getString("sku_code"));
        item.put("productName", rs.getString("product_name"));

        item.put("price", rs.getBigDecimal("price"));
        item.put("quantity", rs.getInt("quantity"));

        return item;
    }
}
