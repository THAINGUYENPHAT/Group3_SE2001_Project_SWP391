package dao;

import db.CheckoutConnectionFactory;
import db.DBContext;

import java.sql.*;
import java.util.*;

public class ReturnExchangeDAO {

    private final CheckoutConnectionFactory connections;

    private static final String ELIGIBLE_ORDER
            = "SELECT o.customer_id "
            + "FROM dbo.[ORDER] o "
            + "JOIN dbo.CUSTOMER c "
            + "ON c.customer_id = o.customer_id "
            + "JOIN dbo.ACCOUNT a "
            + "ON a.account_id = c.account_id "
            + "WHERE o.order_id = ? "
            + "AND c.account_id = ? "
            + "AND a.is_active = 1 "
            + "AND a.deleted_at IS NULL "
            + "AND (a.locked_until IS NULL "
            + "OR a.locked_until <= SYSDATETIME()) "
            + "AND o.order_status = 'COMPLETED' "
            + "AND o.delivered_at BETWEEN "
            + "DATEADD(DAY, -7, SYSDATETIME()) "
            + "AND SYSDATETIME() "
            + "AND EXISTS ( "
            + "SELECT 1 FROM dbo.ORDER_PRODUCT op "
            + "WHERE op.order_id = o.order_id) "
            + "AND NOT EXISTS ( "
            + "SELECT 1 FROM dbo.RETURN_REQUEST r "
            + "WHERE r.order_id = o.order_id "
            + "AND r.request_status IN "
            + "('PENDING', 'APPROVED')) "
            + "AND ( "
            + "SELECT COUNT(*) "
            + "FROM dbo.RETURN_REQUEST r "
            + "WHERE r.order_id = o.order_id "
            + "AND r.request_status = 'REJECTED') < 2";

    public ReturnExchangeDAO() {
        this(() -> new DBContext().getConnection());
    }

    public ReturnExchangeDAO(
            CheckoutConnectionFactory connections) {

        this.connections = Objects.requireNonNull(
                connections);
    }

    private Connection getConnection()
            throws SQLException {

        Connection conn = connections.open();

        if (conn == null || conn.isClosed()) {
            throw new SQLException(
                    "Không kết nối được database.");
        }

        return conn;
    }

    // =====================================================
    // 1. KIỂM TRA ĐIỀU KIỆN TRẢ HÀNG
    // =====================================================
    public boolean canRequest(
            int orderId,
            int accountId)
            throws SQLException {

        if (orderId <= 0 || accountId <= 0) {
            return false;
        }

        try (Connection conn = getConnection()) {

            return eligibleCustomer(
                    conn, orderId, accountId) != null;
        }
    }

    private Integer eligibleCustomer(
            Connection conn,
            int orderId,
            int accountId)
            throws SQLException {

        try (PreparedStatement ps = prepare(
                conn, ELIGIBLE_ORDER,
                orderId, accountId); ResultSet rs = ps.executeQuery()) {

            return rs.next()
                    ? rs.getInt("customer_id")
                    : null;
        }
    }

    // =====================================================
    // 2. LẤY SẢN PHẨM TRONG ĐƠN
    // =====================================================
    public List<Map<String, Object>> getOrderItems(
            int orderId,
            int accountId)
            throws SQLException {

        List<Map<String, Object>> items
                = new ArrayList<>();

        String sql
                = "SELECT op.order_product_id, "
                + "op.sku_id, op.quantity, op.price, "
                + "s.variant_id, v.product_id, "
                + "COALESCE(op.sku_code_snapshot, "
                + "s.sku_code) AS sku_code, "
                + "COALESCE(op.product_name_snapshot, "
                + "p.product_name) AS product_name "
                + "FROM dbo.ORDER_PRODUCT op "
                + "JOIN dbo.[ORDER] o "
                + "ON o.order_id = op.order_id "
                + "JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = o.customer_id "
                + "JOIN dbo.PRODUCT_SKU s "
                + "ON s.sku_id = op.sku_id "
                + "JOIN dbo.PRODUCT_VARIANT v "
                + "ON v.variant_id = s.variant_id "
                + "JOIN dbo.PRODUCT p "
                + "ON p.product_id = v.product_id "
                + "WHERE o.order_id = ? "
                + "AND c.account_id = ? "
                + "ORDER BY op.order_product_id";

        try (Connection conn = getConnection(); PreparedStatement ps = prepare(
                conn, sql, orderId, accountId); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                Map<String, Object> item
                        = new LinkedHashMap<>();

                item.put("orderItemId",
                        rs.getInt("order_product_id"));

                item.put("orderProductId",
                        rs.getInt("order_product_id"));

                item.put("skuId",
                        rs.getInt("sku_id"));

                item.put("variantId",
                        rs.getInt("variant_id"));

                item.put("quantity",
                        rs.getInt("quantity"));

                item.put("price",
                        rs.getBigDecimal("price"));

                item.put("skuCode",
                        rs.getString("sku_code"));

                item.put("productId",
                        rs.getInt("product_id"));

                item.put("productName",
                        rs.getString("product_name"));

                items.add(item);
            }
        }

        return items;
    }

    // =====================================================
    // 3. CUSTOMER TẠO YÊU CẦU TRẢ HÀNG
    // =====================================================
    public int createRequest(
            int orderId,
            int accountId,
            String requestType,
            String reason,
            List<Map<String, Integer>> items)
            throws SQLException {

        if (orderId <= 0 || accountId <= 0) {
            throw new IllegalArgumentException(
                    "Đơn hàng hoặc tài khoản không hợp lệ.");
        }

        if (!"RETURN".equals(requestType)) {
            throw new IllegalArgumentException(
                    "Hệ thống chỉ hỗ trợ trả hàng.");
        }

        if (reason == null
                || reason.trim().isEmpty()
                || reason.trim().length() > 1000) {

            throw new IllegalArgumentException(
                    "Lý do trả hàng phải từ 1 đến 1000 ký tự.");
        }

        if (items == null || items.isEmpty()) {

            throw new IllegalArgumentException(
                    "Vui lòng chọn sản phẩm muốn trả.");
        }

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                // Khóa đơn hàng để tránh tạo hai yêu cầu
                // cùng lúc cho một đơn.
                String lockSql
                        = "SELECT o.order_id "
                        + "FROM dbo.[ORDER] o "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "JOIN dbo.CUSTOMER c "
                        + "ON o.customer_id = c.customer_id "
                        + "WHERE o.order_id = ? "
                        + "AND c.account_id = ?";

                try (PreparedStatement ps = prepare(
                        conn, lockSql, orderId, accountId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {
                        throw new IllegalArgumentException(
                                "Không tìm thấy đơn hàng.");
                    }
                }

                // Kiểm tra lại điều kiện trong Transaction.
                Integer customerId = eligibleCustomer(
                        conn, orderId, accountId);

                if (customerId == null) {

                    throw new IllegalArgumentException(
                            "Đơn hàng không đủ điều kiện trả hàng.");
                }

                Set<Integer> selectedIds = new HashSet<>();

                List<int[]> validatedItems
                        = new ArrayList<>();

                String itemSql
                        = "SELECT sku_id, quantity "
                        + "FROM dbo.ORDER_PRODUCT "
                        + "WITH (HOLDLOCK) "
                        + "WHERE order_product_id = ? "
                        + "AND order_id = ?";

                for (Map<String, Integer> item : items) {

                    if (item == null) {

                        throw new IllegalArgumentException(
                                "Sản phẩm không hợp lệ.");
                    }

                    Integer orderItemId
                            = item.get("orderItemId");

                    Integer quantity
                            = item.get("quantity");

                    if (orderItemId == null
                            || quantity == null
                            || orderItemId <= 0
                            || quantity <= 0) {

                        throw new IllegalArgumentException(
                                "Thông tin sản phẩm không hợp lệ.");
                    }

                    if (!selectedIds.add(orderItemId)) {

                        throw new IllegalArgumentException(
                                "Sản phẩm bị chọn trùng.");
                    }

                    int skuId;
                    int orderedQuantity;

                    try (PreparedStatement ps = prepare(
                            conn, itemSql,
                            orderItemId, orderId); ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {

                            throw new IllegalArgumentException(
                                    "Sản phẩm không thuộc đơn hàng.");
                        }

                        skuId = rs.getInt("sku_id");

                        orderedQuantity
                                = rs.getInt("quantity");
                    }

                    if (quantity > orderedQuantity) {

                        throw new IllegalArgumentException(
                                "Số lượng trả vượt số lượng đã mua.");
                    }

                    validatedItems.add(new int[]{
                        skuId, quantity
                    });
                }

                // INSERT RETURN_REQUEST.
                int requestId = insertAndGetId(
                        conn,
                        "INSERT INTO dbo.RETURN_REQUEST "
                        + "(order_id, customer_id, reason, "
                        + "request_status) "
                        + "VALUES (?, ?, ?, 'PENDING')",
                        orderId,
                        customerId,
                        reason.trim()
                );

                // INSERT từng sản phẩm trả hàng.
                for (int[] item : validatedItems) {

                    int requestProductId = insertAndGetId(
                            conn,
                            "INSERT INTO "
                            + "dbo.RETURN_REQUEST_PRODUCT "
                            + "(request_id, sku_id, quantity) "
                            + "VALUES (?, ?, ?)",
                            requestId,
                            item[0],
                            item[1]
                    );

                    // Customer không có employee_id,
                    // nên người cập nhật lịch sử là NULL.
                    insertHistory(
                            conn,
                            requestProductId,
                            "PENDING",
                            null,
                            "Khách hàng gửi yêu cầu trả hàng."
                    );
                }

                conn.commit();

                return requestId;

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);
                throw ex;
            }
        }
    }

    // =====================================================
    // 4. STAFF XEM DANH SÁCH YÊU CẦU
    // =====================================================
    public List<Map<String, Object>> getAllRequests()
            throws SQLException {

        List<Map<String, Object>> requests
                = new ArrayList<>();

        String sql
                = "SELECT r.*, c.account_id AS user_id, "
                + "a.username, c.full_name, "
                + "COALESCE(NULLIF(o.recipient_phone, ''), "
                + "c.phone) AS phone, "
                + "o.recipient_name, o.shipping_address, "
                + "e.full_name AS reviewer_name "
                + "FROM dbo.RETURN_REQUEST r "
                + "JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = r.customer_id "
                + "JOIN dbo.ACCOUNT a "
                + "ON a.account_id = c.account_id "
                + "JOIN dbo.[ORDER] o "
                + "ON o.order_id = r.order_id "
                + "LEFT JOIN dbo.EMPLOYEE e "
                + "ON r.reviewed_by_employee_id = e.employee_id "
                + "ORDER BY "
                + "CASE WHEN r.request_status = 'PENDING' "
                + "THEN 0 ELSE 1 END, "
                + "r.created_at DESC, r.request_id DESC";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                Map<String, Object> item = mapRequest(rs);

                item.put("orderId", rs.getInt("order_id"));
                item.put("userId", rs.getInt("user_id"));

                item.put("customerId",
                        rs.getInt("customer_id"));

                item.put("username",
                        rs.getString("username"));

                item.put("fullName",
                        rs.getString("full_name"));

                item.put("phone",
                        rs.getString("phone"));

                item.put("recipientName",
                        rs.getString("recipient_name"));

                item.put("shippingAddress",
                        rs.getString("shipping_address"));

                item.put("reviewerName",
                        rs.getString("reviewer_name"));

                requests.add(item);
            }
        }

        return requests;
    }

    // =====================================================
    // 5. XEM CHI TIẾT SẢN PHẨM TRẢ HÀNG
    // =====================================================
    public List<Map<String, Object>> getRequestItems(
            int requestId)
            throws SQLException {

        List<Map<String, Object>> items
                = new ArrayList<>();

        String sql
                = "SELECT rp.request_product_id, "
                + "op.order_product_id, rp.sku_id, "
                + "rp.quantity, op.price, "
                + "s.variant_id, "
                + "COALESCE(op.product_name_snapshot, "
                + "p.product_name) AS product_name, "
                + "COALESCE(op.sku_code_snapshot, "
                + "s.sku_code) AS original_sku_code, "
                + "COALESCE(h.status, "
                + "r.request_status) AS item_status, "
                + "h.note AS latest_note, "
                + "h.updated_at "
                + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                + "JOIN dbo.RETURN_REQUEST r "
                + "ON r.request_id = rp.request_id "
                + "JOIN dbo.ORDER_PRODUCT op "
                + "ON op.order_id = r.order_id "
                + "AND op.sku_id = rp.sku_id "
                + "JOIN dbo.PRODUCT_SKU s "
                + "ON s.sku_id = rp.sku_id "
                + "JOIN dbo.PRODUCT_VARIANT v "
                + "ON v.variant_id = s.variant_id "
                + "JOIN dbo.PRODUCT p "
                + "ON p.product_id = v.product_id "
                + "OUTER APPLY ( "
                + "SELECT TOP 1 status, note, updated_at "
                + "FROM dbo.RETURN_REQUEST_HISTORY "
                + "WHERE request_product_id = "
                + "rp.request_product_id "
                + "ORDER BY updated_at DESC, history_id DESC "
                + ") h "
                + "WHERE rp.request_id = ? "
                + "ORDER BY rp.request_product_id";

        try (Connection conn = getConnection(); PreparedStatement ps = prepare(
                conn, sql, requestId); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                Map<String, Object> item
                        = new LinkedHashMap<>();

                item.put("requestItemId",
                        rs.getInt("request_product_id"));

                item.put("requestProductId",
                        rs.getInt("request_product_id"));

                item.put("orderItemId",
                        rs.getInt("order_product_id"));

                item.put("skuId",
                        rs.getInt("sku_id"));

                item.put("variantId",
                        rs.getInt("variant_id"));

                item.put("quantity",
                        rs.getInt("quantity"));

                item.put("price",
                        rs.getBigDecimal("price"));

                item.put("productName",
                        rs.getString("product_name"));

                item.put("originalSkuCode",
                        rs.getString("original_sku_code"));

                item.put("itemStatus",
                        rs.getString("item_status"));

                item.put("latestNote",
                        rs.getString("latest_note"));

                item.put("updatedAt",
                        rs.getTimestamp("updated_at"));

                items.add(item);
            }
        }

        return items;
    }

    // =====================================================
    // 6. STAFF DUYỆT / TỪ CHỐI
    // =====================================================
    public boolean reviewRequest(
            int requestId,
            int staffAccountId,
            String newStatus,
            String staffNote)
            throws SQLException {

        if (requestId <= 0 || staffAccountId <= 0) {

            throw new IllegalArgumentException(
                    "Thông tin yêu cầu không hợp lệ.");
        }

        if (!"APPROVED".equals(newStatus)
                && !"REJECTED".equals(newStatus)) {

            throw new IllegalArgumentException(
                    "Trạng thái xử lý không hợp lệ.");
        }

        String note = staffNote == null
                ? "" : staffNote.trim();

        if (note.length() > 1000
                || ("REJECTED".equals(newStatus)
                && note.isEmpty())) {

            throw new IllegalArgumentException(
                    "Ghi chú hoặc lý do từ chối không hợp lệ.");
        }

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                int employeeId = requireStaff(
                        conn, staffAccountId);

                int customerId;
                int orderId;

                String lockSql
                        = "SELECT customer_id, order_id, "
                        + "request_status "
                        + "FROM dbo.RETURN_REQUEST "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE request_id = ?";

                try (PreparedStatement ps = prepare(
                        conn, lockSql, requestId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()
                            || !"PENDING".equals(
                                    rs.getString("request_status"))) {

                        conn.rollback();
                        return false;
                    }

                    customerId = rs.getInt("customer_id");
                    orderId = rs.getInt("order_id");
                }

                // Chỉ cập nhật yêu cầu đang PENDING.
                String updateSql
                        = "UPDATE dbo.RETURN_REQUEST "
                        + "SET request_status = ?, "
                        + "reviewed_by_employee_id = ?, "
                        + "reviewed_at = SYSDATETIME(), "
                        + "staff_note = ? "
                        + "WHERE request_id = ? "
                        + "AND request_status = 'PENDING'";

                requireOne(update(
                        conn,
                        updateSql,
                        newStatus,
                        employeeId,
                        note,
                        requestId
                ));

                // Ghi lịch sử cho tất cả sản phẩm
                // thuộc yêu cầu trả hàng.
                String historySql
                        = "INSERT INTO dbo.RETURN_REQUEST_HISTORY "
                        + "(request_product_id, status, "
                        + "updated_by_employee_id, note) "
                        + "SELECT request_product_id, ?, ?, ? "
                        + "FROM dbo.RETURN_REQUEST_PRODUCT "
                        + "WHERE request_id = ?";

                int historyCount = update(
                        conn,
                        historySql,
                        newStatus,
                        employeeId,
                        note,
                        requestId
                );

                if (historyCount <= 0) {

                    throw new SQLException(
                            "Yêu cầu không có sản phẩm trả hàng.");
                }

                // Tạo Notification theo customer_id.
                String message
                        = "APPROVED".equals(newStatus)
                        ? "Yêu cầu trả hàng cho đơn #"
                        + orderId + " đã được chấp nhận."
                        : "Yêu cầu trả hàng cho đơn #"
                        + orderId + " đã bị từ chối. "
                        + "Vui lòng xem chi tiết yêu cầu.";

                requireOne(update(
                        conn,
                        "INSERT INTO dbo.NOTIFICATION "
                        + "(customer_id, order_id, title, message) "
                        + "VALUES (?, ?, ?, ?)",
                        customerId,
                        orderId,
                        "Cập nhật yêu cầu trả hàng",
                        message
                ));

                // Không hoàn tiền hoặc cộng tồn kho
                // chỉ vì yêu cầu được APPROVED.
                conn.commit();

                return true;

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);
                throw ex;
            }
        }
    }

    // =====================================================
    // 7. LẤY YÊU CẦU MỚI NHẤT CỦA ĐƠN
    // =====================================================
    public Map<String, Object> getLatestRequestByOrder(
            int orderId,
            int accountId)
            throws SQLException {

        String sql
                = "SELECT TOP 1 r.* "
                + "FROM dbo.RETURN_REQUEST r "
                + "JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = r.customer_id "
                + "WHERE r.order_id = ? "
                + "AND c.account_id = ? "
                + "ORDER BY r.created_at DESC, "
                + "r.request_id DESC";

        try (Connection conn = getConnection(); PreparedStatement ps = prepare(
                conn, sql, orderId, accountId); ResultSet rs = ps.executeQuery()) {

            return rs.next()
                    ? mapRequest(rs)
                    : null;
        }
    }

    // =====================================================
    // 8. MAP REQUEST
    // =====================================================
    private Map<String, Object> mapRequest(
            ResultSet rs)
            throws SQLException {

        Map<String, Object> request
                = new LinkedHashMap<>();

        request.put("requestId",
                rs.getInt("request_id"));

        request.put("requestType", "RETURN");

        request.put("requestStatus",
                rs.getString("request_status"));

        request.put("reason",
                rs.getString("reason"));

        request.put("createdAt",
                rs.getTimestamp("created_at"));

        request.put("reviewedAt",
                rs.getTimestamp("reviewed_at"));

        request.put("staffNote",
                rs.getString("staff_note"));

        return request;
    }

    // =====================================================
    // 9. KIỂM TRA QUYỀN STAFF
    // =====================================================
    private int requireStaff(
            Connection conn,
            int accountId)
            throws SQLException {

        String sql
                = "SELECT e.employee_id "
                + "FROM dbo.ACCOUNT a "
                + "JOIN dbo.EMPLOYEE e "
                + "ON e.account_id = a.account_id "
                + "JOIN dbo.[ROLE] r "
                + "ON r.role_id = e.role_id "
                + "WHERE a.account_id = ? "
                + "AND a.account_type = 'EMPLOYEE' "
                + "AND a.is_active = 1 "
                + "AND a.deleted_at IS NULL "
                + "AND (a.locked_until IS NULL "
                + "OR a.locked_until <= SYSDATETIME()) "
                + "AND r.role_name = 'STAFF'";

        try (PreparedStatement ps = prepare(
                conn, sql, accountId); ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                return rs.getInt("employee_id");
            }
        }

        throw new IllegalArgumentException(
                "Chỉ Staff được phép duyệt yêu cầu trả hàng.");
    }

    // =====================================================
    // 10. GHI LỊCH SỬ SẢN PHẨM TRẢ HÀNG
    // =====================================================
    private void insertHistory(
            Connection conn,
            int requestProductId,
            String status,
            Integer employeeId,
            String note)
            throws SQLException {

        String sql
                = "INSERT INTO dbo.RETURN_REQUEST_HISTORY "
                + "(request_product_id, status, "
                + "updated_by_employee_id, note) "
                + "VALUES (?, ?, ?, ?)";

        requireOne(update(
                conn,
                sql,
                requestProductId,
                status,
                employeeId,
                note
        ));
    }

    // =====================================================
    // 11. SQL HELPERS
    // =====================================================
    private PreparedStatement prepare(
            Connection conn,
            String sql,
            Object... params)
            throws SQLException {

        PreparedStatement ps
                = conn.prepareStatement(sql);

        try {

            bindParams(ps, params);

            return ps;

        } catch (SQLException | RuntimeException ex) {

            try {
                ps.close();
            } catch (SQLException closeError) {
                ex.addSuppressed(closeError);
            }

            throw ex;
        }
    }

    private void bindParams(
            PreparedStatement ps,
            Object... params)
            throws SQLException {

        for (int i = 0; i < params.length; i++) {

            Object value = params[i];

            if (value instanceof String) {

                ps.setNString(i + 1, (String) value);

            } else {

                ps.setObject(i + 1, value);
            }
        }
    }

    private int update(
            Connection conn,
            String sql,
            Object... params)
            throws SQLException {

        try (PreparedStatement ps
                = prepare(conn, sql, params)) {

            return ps.executeUpdate();
        }
    }

    private int insertAndGetId(
            Connection conn,
            String sql,
            Object... params)
            throws SQLException {

        try (PreparedStatement ps
                = conn.prepareStatement(
                        sql,
                        Statement.RETURN_GENERATED_KEYS)) {

            bindParams(ps, params);

            requireOne(ps.executeUpdate());

            try (ResultSet rs = ps.getGeneratedKeys()) {

                if (!rs.next()) {

                    throw new SQLException(
                            "Không lấy được ID vừa tạo.");
                }

                return rs.getInt(1);
            }
        }
    }

    private void requireOne(int rows)
            throws SQLException {

        if (rows != 1) {

            throw new SQLException(
                    "Không thể lưu dữ liệu trả hàng.");
        }
    }

    private void rollback(
            Connection conn,
            Throwable cause) {

        try {

            conn.rollback();

        } catch (SQLException ex) {

            cause.addSuppressed(ex);
        }
    }

    public List<Map<String, Object>> getRequestsByOrder(
            int orderId,
            int accountId) throws SQLException {

        List<Map<String, Object>> requests = new ArrayList<>();

        String sql = "SELECT r.* "
                + "FROM dbo.RETURN_REQUEST r "
                + "INNER JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = r.customer_id "
                + "WHERE r.order_id = ? "
                + "AND c.account_id = ? "
                + "ORDER BY r.created_at DESC, r.request_id DESC";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);
            ps.setInt(2, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> request = mapRequest(rs);

                    request.put("orderId", rs.getInt("order_id"));
                    request.put("customerId", rs.getInt("customer_id"));

                    requests.add(request);
                }
            }
        }

        return requests;
    }
}
