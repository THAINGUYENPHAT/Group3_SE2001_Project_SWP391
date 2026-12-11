package dao;

import db.CheckoutConnectionFactory;
import db.DBContext;
import java.math.BigDecimal;
import service.RefundCalculator;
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

    public List<Map<String, Object>> getRequestItems(
            int requestId)
            throws SQLException {

        List<Map<String, Object>> items
                = new ArrayList<>();

        String sql
                = "SELECT rp.request_product_id, "
                + "op.order_product_id, "
                + "rp.sku_id, "
                + "rp.quantity, "
                + "op.price, "
                + "op.quantity AS purchased_quantity, "
                + "s.variant_id, "
                + "o.total_amount, "
                + "o.discount_amount, "
                + "o.shipping_fee, "
                + "o.payment_status, "
                + "o.order_status, "
                + "r.request_status, "
                + "totals.subtotal, "
                + "previous_lines.gross_before, "
                + "f.refund_id, "
                + "f.refund_status, "
                + "f.refund_amount AS stored_refund_amount, "
                + "f.reference_code, "
                + "f.processed_at AS refund_processed_at, "
                + "f.note AS refund_note, "
                + "CASE WHEN EXISTS ( "
                + "SELECT 1 "
                + "FROM dbo.RETURN_REQUEST_PRODUCT rp2 "
                + "JOIN dbo.RETURN_REQUEST r2 "
                + "ON r2.request_id = rp2.request_id "
                + "JOIN dbo.RETURN_REQUEST_HISTORY h2 "
                + "ON h2.request_product_id "
                + "= rp2.request_product_id "
                + "WHERE r2.order_id = r.order_id "
                + "AND rp2.sku_id = rp.sku_id "
                + "AND rp2.request_product_id "
                + "<> rp.request_product_id "
                + "AND h2.status IN "
                + "('REFUND_PENDING', "
                + "'REFUND_DONE', 'REFUND_FAILED') "
                + ") THEN 1 ELSE 0 END "
                + "AS has_previous_return, "
                + "COALESCE(op.product_name_snapshot, "
                + "p.product_name) AS product_name, "
                + "COALESCE(op.sku_code_snapshot, "
                + "s.sku_code) AS original_sku_code, "
                + "COALESCE(h.status, r.request_status) "
                + "AS item_status, "
                + "h.note AS latest_note, "
                + "h.updated_at "
                + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                + "JOIN dbo.RETURN_REQUEST r "
                + "ON r.request_id = rp.request_id "
                + "JOIN dbo.[ORDER] o "
                + "ON o.order_id = r.order_id "
                + "JOIN dbo.ORDER_PRODUCT op "
                + "ON op.order_id = r.order_id "
                + "AND op.sku_id = rp.sku_id "
                + "JOIN dbo.PRODUCT_SKU s "
                + "ON s.sku_id = rp.sku_id "
                + "JOIN dbo.PRODUCT_VARIANT v "
                + "ON v.variant_id = s.variant_id "
                + "JOIN dbo.PRODUCT p "
                + "ON p.product_id = v.product_id "
                // Tính tổng tiền gốc của toàn bộ đơn.
                + "LEFT JOIN dbo.REFUND f "
                + "ON f.request_product_id = rp.request_product_id "
                + "CROSS APPLY ( "
                + "SELECT COALESCE(SUM(x.price * x.quantity), 0) "
                + "AS subtotal "
                + "FROM dbo.ORDER_PRODUCT x "
                + "WHERE x.order_id = o.order_id "
                + ") totals "
                + "CROSS APPLY ( "
                + "SELECT COALESCE(SUM(x.price * x.quantity), 0) "
                + "AS gross_before "
                + "FROM dbo.ORDER_PRODUCT x "
                + "WHERE x.order_id = o.order_id "
                + "AND x.order_product_id < op.order_product_id "
                + ") previous_lines "
                + "OUTER APPLY ( "
                + "SELECT TOP 1 status, note, updated_at "
                + "FROM dbo.RETURN_REQUEST_HISTORY "
                + "WHERE request_product_id "
                + "= rp.request_product_id "
                + "ORDER BY updated_at DESC, "
                + "history_id DESC "
                + ") h "
                + "WHERE rp.request_id = ? "
                + "ORDER BY rp.request_product_id";

        try (Connection conn = getConnection(); PreparedStatement ps = prepare(
                conn, sql, requestId); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                Map<String, Object> item
                        = new LinkedHashMap<>();

                int quantity = rs.getInt("quantity");

                BigDecimal price = rs.getBigDecimal("price");

                String itemStatus = rs.getString(
                        "item_status"
                );

                // =====================================
                // 1. THÔNG TIN SẢN PHẨM
                // =====================================
                item.put(
                        "requestItemId",
                        rs.getInt("request_product_id")
                );

                item.put(
                        "requestProductId",
                        rs.getInt("request_product_id")
                );

                item.put(
                        "orderItemId",
                        rs.getInt("order_product_id")
                );

                item.put(
                        "skuId",
                        rs.getInt("sku_id")
                );

                item.put(
                        "variantId",
                        rs.getInt("variant_id")
                );

                item.put("quantity", quantity);

                item.put("price", price);

                item.put(
                        "productName",
                        rs.getString("product_name")
                );

                item.put(
                        "originalSkuCode",
                        rs.getString("original_sku_code")
                );

                item.put("itemStatus", itemStatus);

                item.put(
                        "latestNote",
                        rs.getString("latest_note")
                );

                item.put(
                        "updatedAt",
                        rs.getTimestamp("updated_at")
                );

                // =====================================
                // 2. GIÁ TRỊ HÀNG TRẢ
                // =====================================
                BigDecimal returnGross = price.multiply(
                        BigDecimal.valueOf(quantity)
                );

                item.put("returnGross", returnGross);

                // Chưa đủ điều kiện thì không hiển thị
                // khoản hoàn dự kiến.
                item.put("refundAmount", null);

                item.put("allocatedDiscount", null);

                item.put("refundCalculationError", null);

                // =====================================
                // 3. TÍNH TIỀN HOÀN DỰ KIẾN
                // =====================================
                if ("REFUND_PENDING".equals(itemStatus)) {

                    try {

                        if (!"APPROVED".equals(
                                rs.getString("request_status"))
                                || !"COMPLETED".equals(
                                        rs.getString("order_status"))
                                || !"PAID".equals(
                                        rs.getString("payment_status"))) {

                            throw new IllegalArgumentException(
                                    "Đơn hàng chưa đủ điều kiện "
                                    + "hoàn tiền."
                            );
                        }

                        // Chưa hỗ trợ nhiều lần hoàn tiền
                        // cho cùng SKU trong cùng đơn.
                        if (rs.getBoolean(
                                "has_previous_return")) {

                            throw new IllegalArgumentException(
                                    "SKU đã có lần xử lý trả hàng "
                                    + "trước đó. Cần đối soát "
                                    + "trước khi tính tiền hoàn."
                            );
                        }

                        BigDecimal refundAmount
                                = RefundCalculator.calculate(
                                        rs.getBigDecimal(
                                                "subtotal"),
                                        rs.getBigDecimal(
                                                "discount_amount"),
                                        rs.getBigDecimal(
                                                "shipping_fee"),
                                        rs.getBigDecimal(
                                                "total_amount"),
                                        rs.getBigDecimal(
                                                "gross_before"),
                                        price,
                                        rs.getInt(
                                                "purchased_quantity"),
                                        0,
                                        quantity
                                );

                        item.put(
                                "refundAmount",
                                refundAmount
                        );

                        item.put(
                                "allocatedDiscount",
                                returnGross.subtract(refundAmount)
                        );

                    } catch (IllegalArgumentException
                            | IllegalStateException
                            | ArithmeticException ex) {

                        item.put(
                                "refundCalculationError",
                                ex.getMessage()
                        );
                    }
                }
                item.put("refundId", rs.getObject("refund_id"));

                item.put(
                        "refundStatus",
                        rs.getString("refund_status")
                );

                item.put(
                        "storedRefundAmount",
                        rs.getBigDecimal("stored_refund_amount")
                );

                item.put(
                        "refundReference",
                        rs.getString("reference_code")
                );

                item.put(
                        "refundProcessedAt",
                        rs.getTimestamp("refund_processed_at")
                );

                item.put(
                        "refundNote",
                        rs.getString("refund_note")
                );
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

                int employeeId = requireReturnOperator(
                        conn, staffAccountId
                );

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
                
                if ("APPROVED".equals(newStatus)) {

                    String waitingSql
                            = "INSERT INTO dbo.RETURN_REQUEST_HISTORY "
                            + "(request_product_id, status, "
                            + "updated_by_employee_id, note) "
                            + "SELECT request_product_id, "
                            + "'WAITING_CUSTOMER_SHIP', ?, ? "
                            + "FROM dbo.RETURN_REQUEST_PRODUCT "
                            + "WHERE request_id = ?";

                    int waitingCount = update(
                            conn,
                            waitingSql,
                            employeeId,
                            "Chờ khách hàng gửi sản phẩm trả lại.",
                            requestId
                    );

                    if (waitingCount != historyCount) {

                        throw new SQLException(
                                "Không thể cập nhật trạng thái "
                                + "chờ khách gửi hàng."
                        );
                    }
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
// STAFF XÁC NHẬN ĐÃ NHẬN SẢN PHẨM TRẢ LẠI
// =====================================================
    public boolean receiveReturnProduct(
            int requestId,
            int requestProductId,
            int staffAccountId,
            String note)
            throws SQLException {

        if (requestId <= 0
                || requestProductId <= 0
                || staffAccountId <= 0) {

            throw new IllegalArgumentException(
                    "Thông tin tiếp nhận hàng không hợp lệ."
            );
        }

        String normalizedNote = note == null
                ? ""
                : note.trim();

        if (normalizedNote.length() > 1000) {

            throw new IllegalArgumentException(
                    "Ghi chú tối đa 1000 ký tự."
            );
        }

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                // 1. Kiểm tra quyền Staff.
                int employeeId = requireStaff(
                        conn,
                        staffAccountId
                );

                // 2. Khóa yêu cầu trả hàng.
                String requestSql
                        = "SELECT request_status, "
                        + "customer_id, order_id "
                        + "FROM dbo.RETURN_REQUEST "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE request_id = ?";

                int customerId;
                int orderId;

                try (PreparedStatement ps = prepare(
                        conn,
                        requestSql,
                        requestId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {

                        throw new IllegalArgumentException(
                                "Không tìm thấy yêu cầu trả hàng."
                        );
                    }

                    if (!"APPROVED".equals(
                            rs.getString("request_status"))) {

                        throw new IllegalArgumentException(
                                "Yêu cầu trả hàng chưa được chấp nhận."
                        );
                    }

                    customerId = rs.getInt("customer_id");

                    orderId = rs.getInt("order_id");
                }

                // 3. Kiểm tra sản phẩm thuộc yêu cầu.
                String itemSql
                        = "SELECT rp.request_product_id, "
                        + "rp.quantity, "
                        + "COALESCE(h.status, 'APPROVED') "
                        + "AS current_status "
                        + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "OUTER APPLY ( "
                        + "SELECT TOP 1 status "
                        + "FROM dbo.RETURN_REQUEST_HISTORY "
                        + "WHERE request_product_id "
                        + "= rp.request_product_id "
                        + "ORDER BY updated_at DESC, "
                        + "history_id DESC "
                        + ") h "
                        + "WHERE rp.request_product_id = ? "
                        + "AND rp.request_id = ?";

                String currentStatus;

                int returnQuantity;

                try (PreparedStatement ps = prepare(
                        conn,
                        itemSql,
                        requestProductId,
                        requestId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {

                        throw new IllegalArgumentException(
                                "Sản phẩm không thuộc yêu cầu trả hàng."
                        );
                    }

                    currentStatus = rs.getString(
                            "current_status"
                    );

                    returnQuantity = rs.getInt("quantity");
                }

                // 4. Kiểm tra trạng thái hiện tại.
                //
                // APPROVED được giữ để tương thích
                // với các yêu cầu cũ trong Database.
                if (!"WAITING_CUSTOMER_SHIP".equals(currentStatus)
                        && !"APPROVED".equals(currentStatus)) {

                    throw new IllegalArgumentException(
                            "Sản phẩm không ở trạng thái "
                            + "chờ tiếp nhận."
                    );
                }

                // 5. Ghi nhận đã nhận đủ số lượng hàng trả.
                // Chưa nhập lại kho ở bước này.
                String historyNote = normalizedNote.isEmpty()
                        ? "Đã nhận đủ "
                        + returnQuantity
                        + " sản phẩm trả lại, chờ kiểm tra."
                        : normalizedNote;

                insertHistory(
                        conn,
                        requestProductId,
                        "RECEIVED_PENDING_QC",
                        employeeId,
                        historyNote
                );

                // 6. Gửi thông báo cho Customer.
                String notificationSql
                        = "INSERT INTO dbo.NOTIFICATION "
                        + "(customer_id, order_id, "
                        + "title, message) "
                        + "VALUES (?, ?, ?, ?)";

                requireOne(update(
                        conn,
                        notificationSql,
                        customerId,
                        orderId,
                        "Đã nhận sản phẩm trả hàng",
                        "Sản phẩm trả lại của đơn #"
                        + orderId
                        + " đã được tiếp nhận "
                        + "và đang chờ kiểm tra chất lượng."
                ));

                // 7. Hoàn tất Transaction.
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
                "Chỉ Staff được phép duyệt yêu cầu trả hàng."
        );
    }

    // =====================================================
    // 9. KIỂM TRA QUYỀN STAFF
    // =====================================================
    private int requireReturnOperator(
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
                + "AND r.role_name IN ('ADMIN', 'STAFF')";

        try (PreparedStatement ps = prepare(
                conn, sql, accountId); ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {

                return rs.getInt("employee_id");
            }
        }

        throw new IllegalArgumentException(
                "Bạn không có quyền xử lý trả hàng "
                + "và hoàn tiền."
        );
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
            int accountId)
            throws SQLException {

        List<Map<String, Object>> requests
                = new ArrayList<>();

        if (orderId <= 0 || accountId <= 0) {
            return requests;
        }

        String sql = "SELECT r.*, "
                + "rp.request_product_id, "
                + "rp.quantity AS return_quantity, "
                + "rp.sku_id, "
                + "COALESCE(op.product_name_snapshot, "
                + "p.product_name) AS product_name, "
                + "COALESCE(op.sku_code_snapshot, "
                + "s.sku_code) AS sku_code, "
                + "COALESCE(h.status, r.request_status) "
                + "AS item_status, "
                + "h.updated_at AS item_updated_at, "
                + "f.refund_status, "
                + "f.refund_amount "
                + "FROM dbo.RETURN_REQUEST r "
                + "JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = r.customer_id "
                + "LEFT JOIN dbo.RETURN_REQUEST_PRODUCT rp "
                + "ON rp.request_id = r.request_id "
                + "LEFT JOIN dbo.ORDER_PRODUCT op "
                + "ON op.order_id = r.order_id "
                + "AND op.sku_id = rp.sku_id "
                + "LEFT JOIN dbo.PRODUCT_SKU s "
                + "ON s.sku_id = rp.sku_id "
                + "LEFT JOIN dbo.PRODUCT_VARIANT v "
                + "ON v.variant_id = s.variant_id "
                + "LEFT JOIN dbo.PRODUCT p "
                + "ON p.product_id = v.product_id "
                + "LEFT JOIN dbo.REFUND f "
                + "ON f.request_product_id = rp.request_product_id "
                + "OUTER APPLY ( "
                + "SELECT TOP 1 status, updated_at "
                + "FROM dbo.RETURN_REQUEST_HISTORY "
                + "WHERE request_product_id "
                + "= rp.request_product_id "
                + "ORDER BY updated_at DESC, history_id DESC "
                + ") h "
                + "WHERE r.order_id = ? "
                + "AND c.account_id = ? "
                + "ORDER BY r.created_at DESC, "
                + "r.request_id DESC, "
                + "rp.request_product_id";

        try (Connection conn = getConnection(); PreparedStatement ps = prepare(
                conn, sql, orderId, accountId); ResultSet rs = ps.executeQuery()) {

            int currentRequestId = -1;

            List<Map<String, Object>> currentItems = null;

            while (rs.next()) {

                int requestId = rs.getInt("request_id");

                // 1. Tạo Map cho mỗi yêu cầu trả hàng.
                if (requestId != currentRequestId) {

                    Map<String, Object> returnRequest
                            = mapRequest(rs);

                    returnRequest.put(
                            "orderId",
                            rs.getInt("order_id")
                    );

                    returnRequest.put(
                            "customerId",
                            rs.getInt("customer_id")
                    );

                    currentItems = new ArrayList<>();

                    returnRequest.put(
                            "items",
                            currentItems
                    );

                    requests.add(returnRequest);

                    currentRequestId = requestId;
                }

                // 2. Kiểm tra dòng sản phẩm.
                int requestProductId = rs.getInt(
                        "request_product_id"
                );

                if (rs.wasNull()) {
                    continue;
                }

                // 3. Map thông tin sản phẩm trả hàng.
                Map<String, Object> item
                        = new LinkedHashMap<>();

                item.put(
                        "requestProductId",
                        requestProductId
                );

                item.put(
                        "skuId",
                        rs.getInt("sku_id")
                );

                item.put(
                        "productName",
                        rs.getString("product_name")
                );

                item.put(
                        "skuCode",
                        rs.getString("sku_code")
                );

                item.put(
                        "quantity",
                        rs.getInt("return_quantity")
                );

                item.put(
                        "itemStatus",
                        rs.getString("item_status")
                );

                item.put(
                        "updatedAt",
                        rs.getTimestamp("item_updated_at")
                );

                // 4. Thông tin hoàn tiền.
                String refundStatus = rs.getString(
                        "refund_status"
                );

                item.put(
                        "refundStatus",
                        refundStatus
                );

                // Chỉ hiển thị tiền đã hoàn thành công.
                item.put(
                        "refundAmount",
                        "SUCCESS".equals(refundStatus)
                        ? rs.getBigDecimal("refund_amount")
                        : null
                );

                currentItems.add(item);
            }
        }

        return requests;
    }

    public boolean inspectReturnProduct(
            int requestId,
            int requestProductId,
            int staffAccountId,
            boolean passed,
            boolean restock,
            String note)
            throws SQLException {

        if (requestId <= 0
                || requestProductId <= 0
                || staffAccountId <= 0) {

            throw new IllegalArgumentException(
                    "Thông tin kiểm tra hàng không hợp lệ."
            );
        }

        String normalizedNote = note == null
                ? ""
                : note.trim();

        if (normalizedNote.isEmpty()
                || normalizedNote.length() > 900) {

            throw new IllegalArgumentException(
                    "Ghi chú QC phải từ 1 đến 900 ký tự."
            );
        }

        if (!passed && restock) {

            throw new IllegalArgumentException(
                    "Hàng không đạt QC không được nhập kho."
            );
        }

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                int employeeId = requireReturnOperator(
                        conn,
                        staffAccountId
                );

                // 2. Xác định đơn hàng.
                int orderId;

                try (PreparedStatement ps = prepare(
                        conn,
                        "SELECT order_id "
                        + "FROM dbo.RETURN_REQUEST "
                        + "WHERE request_id = ?",
                        requestId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {

                        throw new IllegalArgumentException(
                                "Không tìm thấy yêu cầu trả hàng."
                        );
                    }

                    orderId = rs.getInt("order_id");
                }

                // 3. Khóa đơn hàng.
                String orderSql
                        = "SELECT order_status, payment_status "
                        + "FROM dbo.[ORDER] "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE order_id = ?";

                try (PreparedStatement ps = prepare(
                        conn, orderSql, orderId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()
                            || !"COMPLETED".equals(
                                    rs.getString("order_status"))) {

                        throw new IllegalArgumentException(
                                "Đơn hàng chưa đủ điều kiện trả hàng."
                        );
                    }

                    if (passed && !"PAID".equals(
                            rs.getString("payment_status"))) {

                        throw new IllegalArgumentException(
                                "Cần đối soát thanh toán trước khi "
                                + "chuyển sang hoàn tiền."
                        );
                    }
                }

                // 4. Khóa yêu cầu trả hàng.
                String requestSql
                        = "SELECT customer_id, request_status "
                        + "FROM dbo.RETURN_REQUEST "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE request_id = ? "
                        + "AND order_id = ?";

                int customerId;

                try (PreparedStatement ps = prepare(
                        conn,
                        requestSql,
                        requestId,
                        orderId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()
                            || !"APPROVED".equals(
                                    rs.getString("request_status"))) {

                        throw new IllegalArgumentException(
                                "Yêu cầu trả hàng chưa được chấp nhận."
                        );
                    }

                    customerId = rs.getInt("customer_id");
                }

                // 5. Lấy thông tin SKU và trạng thái hiện tại.
                String itemSql
                        = "SELECT rp.sku_id, rp.quantity, "
                        + "s.variant_id, "
                        + "op.quantity AS purchased_quantity, "
                        + "h.status AS current_status "
                        + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "JOIN dbo.PRODUCT_SKU s "
                        + "ON s.sku_id = rp.sku_id "
                        + "JOIN dbo.ORDER_PRODUCT op "
                        + "ON op.sku_id = rp.sku_id "
                        + "AND op.order_id = ? "
                        + "OUTER APPLY ( "
                        + "SELECT TOP 1 status "
                        + "FROM dbo.RETURN_REQUEST_HISTORY "
                        + "WHERE request_product_id "
                        + "= rp.request_product_id "
                        + "ORDER BY updated_at DESC, "
                        + "history_id DESC "
                        + ") h "
                        + "WHERE rp.request_id = ? "
                        + "AND rp.request_product_id = ?";

                int skuId;
                int variantId;
                int quantity;
                int purchasedQuantity;
                String currentStatus;

                try (PreparedStatement ps = prepare(
                        conn,
                        itemSql,
                        orderId,
                        requestId,
                        requestProductId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {

                        throw new IllegalArgumentException(
                                "Sản phẩm không thuộc yêu cầu trả hàng."
                        );
                    }

                    skuId = rs.getInt("sku_id");
                    variantId = rs.getInt("variant_id");
                    quantity = rs.getInt("quantity");

                    purchasedQuantity = rs.getInt(
                            "purchased_quantity"
                    );

                    currentStatus = rs.getString(
                            "current_status"
                    );
                }

                // 6. Chỉ kiểm tra sản phẩm đã được tiếp nhận.
                if (!"RECEIVED_PENDING_QC".equals(currentStatus)) {

                    throw new IllegalArgumentException(
                            "Sản phẩm chưa được nhận "
                            + "hoặc đã được kiểm tra."
                    );
                }

                if (quantity <= 0
                        || quantity > purchasedQuantity) {

                    throw new IllegalArgumentException(
                            "Số lượng trả hàng không hợp lệ."
                    );
                }

                // 7. Kiểm tra tổng số lượng đã đạt QC.
                // Ngăn xử lý vượt quá số lượng mua ban đầu.
                if (passed) {

                    String processedSql
                            = "SELECT COALESCE("
                            + "SUM(CAST(rp.quantity AS BIGINT)), 0) "
                            + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                            + "JOIN dbo.RETURN_REQUEST r "
                            + "ON r.request_id = rp.request_id "
                            + "WHERE r.order_id = ? "
                            + "AND rp.sku_id = ? "
                            + "AND rp.request_product_id <> ? "
                            + "AND EXISTS ( "
                            + "SELECT 1 "
                            + "FROM dbo.RETURN_REQUEST_HISTORY h "
                            + "WHERE h.request_product_id "
                            + "= rp.request_product_id "
                            + "AND h.status = 'REFUND_PENDING')";

                    try (PreparedStatement ps = prepare(
                            conn,
                            processedSql,
                            orderId,
                            skuId,
                            requestProductId); ResultSet rs = ps.executeQuery()) {

                        rs.next();

                        long processed = rs.getLong(1);

                        if (processed + quantity
                                > purchasedQuantity) {

                            throw new IllegalArgumentException(
                                    "Tổng số lượng trả vượt "
                                    + "số lượng đã mua."
                            );
                        }
                    }
                }

                // 8. Chỉ nhập kho nếu đạt QC
                // và Staff xác nhận còn bán được.
                if (passed && restock) {

                    String stockSql
                            = "SELECT stock_quantity, is_active "
                            + "FROM dbo.PRODUCT_VARIANT "
                            + "WITH (UPDLOCK, HOLDLOCK) "
                            + "WHERE variant_id = ?";

                    int before;

                    try (PreparedStatement ps = prepare(
                            conn,
                            stockSql,
                            variantId); ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {

                            throw new SQLException(
                                    "Không tìm thấy Variant."
                            );
                        }

                        if (!rs.getBoolean("is_active")) {

                            throw new IllegalArgumentException(
                                    "Variant đã ngừng kinh doanh. "
                                    + "Không thể nhập vào kho bán."
                            );
                        }

                        before = rs.getInt("stock_quantity");
                    }

                    if ((long) before + quantity
                            > Integer.MAX_VALUE) {

                        throw new IllegalArgumentException(
                                "Số lượng tồn kho vượt giới hạn."
                        );
                    }

                    int after = before + quantity;

                    requireOne(update(
                            conn,
                            "UPDATE dbo.PRODUCT_VARIANT "
                            + "SET stock_quantity = ? "
                            + "WHERE variant_id = ?",
                            after,
                            variantId
                    ));

                    // Ghi lịch sử nhập kho.
                    InventoryMovementHelper.record(
                            conn,
                            variantId,
                            "IN",
                            before,
                            after,
                            "Return #" + requestId
                            + ", return product #"
                            + requestProductId,
                            employeeId
                    );
                }

                // 9. Xác định kết quả QC.
                String nextStatus = passed
                        ? "REFUND_PENDING"
                        : "QC_FAILED";

                String historyNote;

                if (!passed) {

                    historyNote = "QC FAIL: "
                            + normalizedNote;

                } else if (restock) {

                    historyNote = "QC PASS - Đã nhập kho: "
                            + normalizedNote;

                } else {

                    historyNote = "QC PASS - Không nhập kho: "
                            + normalizedNote;
                }

                // 10. Ghi lịch sử trả hàng.
                insertHistory(
                        conn,
                        requestProductId,
                        nextStatus,
                        employeeId,
                        historyNote
                );

                // 11. Gửi thông báo cho Customer.
                String title = passed
                        ? "Sản phẩm đạt kiểm tra trả hàng"
                        : "Sản phẩm không đạt kiểm tra trả hàng";

                String message = passed
                        ? "Sản phẩm trả lại của đơn #"
                        + orderId
                        + " đủ điều kiện hoàn tiền "
                        + "và đang chờ xử lý."
                        : "Sản phẩm trả lại của đơn #"
                        + orderId
                        + " không đủ điều kiện hoàn tiền. "
                        + "Vui lòng liên hệ cửa hàng.";

                requireOne(update(
                        conn,
                        "INSERT INTO dbo.NOTIFICATION "
                        + "(customer_id, order_id, title, message) "
                        + "VALUES (?, ?, ?, ?)",
                        customerId,
                        orderId,
                        title,
                        message
                ));

                // 12. Hoàn tất Transaction.
                conn.commit();

                return true;

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);

                throw ex;
            }
        }
    }

    public void processRefund(
            int requestId,
            int requestProductId,
            int staffAccountId,
            String action,
            String referenceCode,
            String note)
            throws SQLException {

        if (requestId <= 0
                || requestProductId <= 0
                || staffAccountId <= 0) {

            throw new IllegalArgumentException(
                    "Thông tin hoàn tiền không hợp lệ."
            );
        }

        boolean create = "createRefund".equals(action);
        boolean success = "refundSuccess".equals(action);
        boolean failed = "refundFail".equals(action);

        if (!create && !success && !failed) {
            throw new IllegalArgumentException(
                    "Thao tác hoàn tiền không hợp lệ."
            );
        }

        String reference = referenceCode == null
                ? "" : referenceCode.trim();

        String normalizedNote = note == null
                ? "" : note.trim();

        if (reference.length() > 150
                || normalizedNote.length() > 900
                || (!create && normalizedNote.isEmpty())) {

            throw new IllegalArgumentException(
                    "Mã đối soát hoặc ghi chú không hợp lệ."
            );
        }

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                int employeeId = requireReturnOperator(
                        conn,
                        staffAccountId
                );

                // 2. Xác định Order.
                int orderId;

                try (PreparedStatement ps = prepare(
                        conn,
                        "SELECT order_id "
                        + "FROM dbo.RETURN_REQUEST "
                        + "WHERE request_id = ?",
                        requestId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {
                        throw new IllegalArgumentException(
                                "Không tìm thấy yêu cầu trả hàng."
                        );
                    }

                    orderId = rs.getInt("order_id");
                }

                // 3. Khóa Order trước khi xử lý Refund.
                BigDecimal totalAmount;
                BigDecimal discountAmount;
                BigDecimal shippingFee;

                String paymentMethod;

                String orderSql
                        = "SELECT total_amount, discount_amount, "
                        + "shipping_fee, payment_method, "
                        + "payment_status, order_status "
                        + "FROM dbo.[ORDER] "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE order_id = ?";

                try (PreparedStatement ps = prepare(
                        conn, orderSql, orderId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()
                            || !"COMPLETED".equals(
                                    rs.getString("order_status"))
                            || !"PAID".equals(
                                    rs.getString("payment_status"))) {

                        throw new IllegalArgumentException(
                                "Đơn chưa đủ điều kiện hoàn tiền."
                        );
                    }

                    totalAmount = rs.getBigDecimal("total_amount");

                    discountAmount = rs.getBigDecimal(
                            "discount_amount"
                    );

                    shippingFee = rs.getBigDecimal("shipping_fee");

                    paymentMethod = rs.getString("payment_method");
                }

                if (!"COD".equals(paymentMethod)
                        && !"VNPAY".equals(paymentMethod)) {

                    throw new IllegalArgumentException(
                            "Phương thức hoàn tiền chưa được hỗ trợ."
                    );
                }

                // 4. Khóa yêu cầu trả hàng.
                int customerId;

                try (PreparedStatement ps = prepare(
                        conn,
                        "SELECT customer_id "
                        + "FROM dbo.RETURN_REQUEST "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE request_id = ? "
                        + "AND order_id = ? "
                        + "AND request_status = 'APPROVED'",
                        requestId, orderId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {

                        throw new IllegalArgumentException(
                                "Yêu cầu chưa được chấp nhận."
                        );
                    }

                    customerId = rs.getInt("customer_id");
                }

                // 5. Kiểm tra SKU và trạng thái QC.
                int orderProductId;
                int skuId;
                int quantity;
                int purchasedQuantity;

                BigDecimal price;

                String itemSql
                        = "SELECT op.order_product_id, "
                        + "rp.sku_id, rp.quantity, op.price, "
                        + "op.quantity AS purchased_quantity, "
                        + "h.status AS item_status "
                        + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "JOIN dbo.ORDER_PRODUCT op "
                        + "ON op.sku_id = rp.sku_id "
                        + "AND op.order_id = ? "
                        + "OUTER APPLY ( "
                        + "SELECT TOP 1 status "
                        + "FROM dbo.RETURN_REQUEST_HISTORY "
                        + "WHERE request_product_id "
                        + "= rp.request_product_id "
                        + "ORDER BY updated_at DESC, "
                        + "history_id DESC "
                        + ") h "
                        + "WHERE rp.request_id = ? "
                        + "AND rp.request_product_id = ?";

                try (PreparedStatement ps = prepare(
                        conn, itemSql,
                        orderId, requestId, requestProductId); ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()
                            || !"REFUND_PENDING".equals(
                                    rs.getString("item_status"))) {

                        throw new IllegalArgumentException(
                                "Sản phẩm chưa đạt QC "
                                + "hoặc đã được xử lý hoàn tiền."
                        );
                    }

                    orderProductId = rs.getInt("order_product_id");

                    skuId = rs.getInt("sku_id");

                    quantity = rs.getInt("quantity");

                    purchasedQuantity = rs.getInt(
                            "purchased_quantity"
                    );

                    price = rs.getBigDecimal("price");
                }

                // 6. Chặn hoàn tiền nhiều lần cho cùng SKU
                // trong cùng đơn hàng ở phiên bản hiện tại.
                String previousSql
                        = "SELECT TOP 1 rp.request_product_id "
                        + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                        + "JOIN dbo.RETURN_REQUEST r "
                        + "ON r.request_id = rp.request_id "
                        + "WHERE r.order_id = ? "
                        + "AND rp.sku_id = ? "
                        + "AND rp.request_product_id <> ? "
                        + "AND EXISTS ( "
                        + "SELECT 1 "
                        + "FROM dbo.RETURN_REQUEST_HISTORY h "
                        + "WHERE h.request_product_id "
                        + "= rp.request_product_id "
                        + "AND h.status IN "
                        + "('REFUND_PENDING', 'REFUND_DONE', "
                        + "'REFUND_FAILED'))";

                try (PreparedStatement ps = prepare(
                        conn, previousSql,
                        orderId, skuId, requestProductId); ResultSet rs = ps.executeQuery()) {

                    if (rs.next()) {
                        throw new IllegalArgumentException(
                                "SKU đã có yêu cầu hoàn tiền khác. "
                                + "Cần đối soát trước khi xử lý."
                        );
                    }
                }

                // 7. Tính lại số tiền từ Database.
                BigDecimal subtotal;
                BigDecimal grossBefore;

                String totalsSql
                        = "SELECT "
                        + "COALESCE(SUM(price * quantity), 0) "
                        + "AS subtotal, "
                        + "COALESCE(SUM(CASE "
                        + "WHEN order_product_id < ? "
                        + "THEN price * quantity ELSE 0 END), 0) "
                        + "AS gross_before "
                        + "FROM dbo.ORDER_PRODUCT "
                        + "WHERE order_id = ?";

                try (PreparedStatement ps = prepare(
                        conn, totalsSql,
                        orderProductId, orderId); ResultSet rs = ps.executeQuery()) {

                    rs.next();

                    subtotal = rs.getBigDecimal("subtotal");

                    grossBefore = rs.getBigDecimal("gross_before");
                }

                BigDecimal amount = RefundCalculator.calculate(
                        subtotal,
                        discountAmount,
                        shippingFee,
                        totalAmount,
                        grossBefore,
                        price,
                        purchasedQuantity,
                        0,
                        quantity
                );

                // 8. Xác minh giao dịch thanh toán gốc.
                Long transactionId = null;

                if ("VNPAY".equals(paymentMethod)
                        && totalAmount.signum() > 0) {

                    String paymentSql
                            = "SELECT transaction_id, amount, "
                            + "payment_method "
                            + "FROM dbo.PAYMENT_TRANSACTION "
                            + "WITH (UPDLOCK, HOLDLOCK) "
                            + "WHERE order_id = ? "
                            + "AND status = 'SUCCESS'";

                    try (PreparedStatement ps = prepare(
                            conn, paymentSql, orderId); ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()
                                || !"VNPAY".equals(
                                        rs.getString("payment_method"))
                                || rs.getBigDecimal("amount")
                                        .compareTo(totalAmount) != 0) {

                            throw new IllegalArgumentException(
                                    "Không xác minh được "
                                    + "giao dịch thanh toán gốc."
                            );
                        }

                        transactionId = rs.getLong("transaction_id");

                        if (rs.next()) {

                            throw new IllegalArgumentException(
                                    "Đơn có nhiều giao dịch thành công. "
                                    + "Cần đối soát."
                            );
                        }
                    }
                }

                // 9. Kiểm tra tổng tiền Refund của đơn.
                String capSql
                        = "SELECT COALESCE("
                        + "SUM(f.refund_amount), 0) "
                        + "FROM dbo.REFUND f "
                        + "JOIN dbo.RETURN_REQUEST_PRODUCT rp "
                        + "ON rp.request_product_id "
                        + "= f.request_product_id "
                        + "JOIN dbo.RETURN_REQUEST r "
                        + "ON r.request_id = rp.request_id "
                        + "WHERE r.order_id = ? "
                        + "AND f.request_product_id <> ? "
                        + "AND f.refund_status IN "
                        + "('PENDING', 'SUCCESS')";

                try (PreparedStatement ps = prepare(
                        conn, capSql,
                        orderId, requestProductId); ResultSet rs = ps.executeQuery()) {

                    rs.next();

                    BigDecimal allocated = rs.getBigDecimal(1);

                    BigDecimal maximum = totalAmount.subtract(
                            shippingFee
                    );

                    if (allocated.add(amount)
                            .compareTo(maximum) > 0) {

                        throw new IllegalArgumentException(
                                "Tổng số tiền hoàn vượt giới hạn."
                        );
                    }
                }

                // 10. Kiểm tra bản ghi Refund hiện tại.
                Long refundId = null;
                String refundStatus = null;

                BigDecimal storedAmount = null;
                String storedMethod = null;
                Long storedTransactionId = null;

                String refundSql
                        = "SELECT refund_id, refund_status, "
                        + "refund_amount, refund_method, transaction_id "
                        + "FROM dbo.REFUND "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE request_product_id = ?";

                try (PreparedStatement ps = prepare(
                        conn, refundSql, requestProductId); ResultSet rs = ps.executeQuery()) {

                    if (rs.next()) {

                        refundId = rs.getLong("refund_id");

                        refundStatus = rs.getString("refund_status");

                        storedAmount = rs.getBigDecimal("refund_amount");

                        storedMethod = rs.getString("refund_method");

                        long tx = rs.getLong("transaction_id");

                        storedTransactionId = rs.wasNull()
                                ? null : tx;
                    }
                }

                // =========================================
                // 11. CREATE REFUND
                // =========================================
                if (create) {

                    if (refundId != null) {

                        throw new IllegalArgumentException(
                                "Sản phẩm đã có bản ghi Refund."
                        );
                    }

                    requireOne(update(
                            conn,
                            "INSERT INTO dbo.REFUND "
                            + "(request_product_id, transaction_id, "
                            + "refund_amount, refund_method, "
                            + "refund_status, created_by_employee_id) "
                            + "VALUES (?, ?, ?, ?, 'PENDING', ?)",
                            requestProductId,
                            transactionId,
                            amount,
                            paymentMethod,
                            employeeId
                    ));

                    conn.commit();
                    return;
                }

                // =========================================
                // 12. UPDATE REFUND RESULT
                // =========================================
                if (refundId == null
                        || !"PENDING".equals(refundStatus)) {

                    throw new IllegalArgumentException(
                            "Refund chưa được tạo hoặc đã xử lý."
                    );
                }

                if (storedAmount.compareTo(amount) != 0
                        || !paymentMethod.equals(storedMethod)
                        || !Objects.equals(
                                storedTransactionId, transactionId)) {

                    throw new IllegalArgumentException(
                            "Dữ liệu hoàn tiền đã thay đổi. "
                            + "Cần đối soát."
                    );
                }

                if (success
                        && amount.signum() > 0
                        && reference.isEmpty()) {

                    throw new IllegalArgumentException(
                            "Vui lòng nhập mã đối soát hoàn tiền."
                    );
                }

                String newRefundStatus = success
                        ? "SUCCESS" : "FAILED";

                String itemStatus = success
                        ? "REFUND_DONE" : "REFUND_FAILED";

                // Chỉ ghi nhận kết quả đã được xác minh.
                // Không gọi API hoặc thực hiện chuyển tiền.
                requireOne(update(
                        conn,
                        "UPDATE dbo.REFUND "
                        + "SET refund_status = ?, "
                        + "reference_code = ?, "
                        + "processed_by_employee_id = ?, "
                        + "processed_at = SYSUTCDATETIME(), "
                        + "note = ? "
                        + "WHERE refund_id = ? "
                        + "AND refund_status = 'PENDING'",
                        newRefundStatus,
                        reference.isEmpty() ? null : reference,
                        employeeId,
                        normalizedNote,
                        refundId
                ));

                // 13. Ghi lịch sử Return.
                insertHistory(
                        conn,
                        requestProductId,
                        itemStatus,
                        employeeId,
                        normalizedNote
                );

                // 14. Notification cho Customer.
                String title = success
                        ? "Đã xử lý hoàn tiền"
                        : "Hoàn tiền chưa thành công";

                String message = success
                        ? "Khoản hoàn của đơn #" + orderId
                        + " đã được xác nhận: "
                        + amount.toPlainString() + " VND."
                        : "Khoản hoàn của đơn #" + orderId
                        + " chưa thành công và cần đối soát.";

                requireOne(update(
                        conn,
                        "INSERT INTO dbo.NOTIFICATION "
                        + "(customer_id, order_id, title, message) "
                        + "VALUES (?, ?, ?, ?)",
                        customerId,
                        orderId,
                        title,
                        message
                ));

                // 15. Commit.
                conn.commit();

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);
                throw ex;
            }
        }
    }
}
