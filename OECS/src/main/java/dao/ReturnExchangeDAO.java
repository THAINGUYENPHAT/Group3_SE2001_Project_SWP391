package dao;

import db.CheckoutConnectionFactory;
import db.DBContext;
import java.math.BigDecimal;
import service.RefundCalculator;
import java.sql.*;
import java.util.*;

public class ReturnExchangeDAO {

    private final CheckoutConnectionFactory connections;

    // BR-47: mỗi SKU vật lý chỉ được yêu cầu trả một lần trong cùng đơn.
    // Kiểm tra cả yêu cầu đã bị từ chối; không lọc theo request_status.
    private static final String RETURNABLE_SKU
            = "AND op.quantity = 1 "
            + "AND NULLIF(LTRIM(RTRIM(op.sku_code_snapshot)), '') IS NOT NULL "
            + "AND NOT EXISTS ( "
            + "SELECT 1 FROM dbo.RETURN_REQUEST_PRODUCT rp "
            + "JOIN dbo.RETURN_REQUEST r ON r.request_id = rp.request_id "
            + "WHERE r.order_id = op.order_id AND rp.sku_id = op.sku_id "
            + ") ";

    // BR-03 / BR-18: đơn thuộc Customer, hoàn thành và còn trong 7 ngày.
    private static final String ELIGIBLE_ORDER_CONDITIONS
            = "AND a.is_active = 1 "
            + "AND a.deleted_at IS NULL "
            + "AND (a.locked_until IS NULL "
            + "OR a.locked_until <= SYSDATETIME()) "
            + "AND o.order_status = 'COMPLETED' "
            + "AND o.delivered_at BETWEEN "
            + "DATEADD(DAY, -7, SYSDATETIME()) AND SYSDATETIME() ";

    private static final String ELIGIBLE_ORDER
            = "SELECT o.customer_id "
            + "FROM dbo.[ORDER] o "
            + "JOIN dbo.CUSTOMER c ON c.customer_id = o.customer_id "
            + "JOIN dbo.ACCOUNT a ON a.account_id = c.account_id "
            + "WHERE o.order_id = ? AND c.account_id = ? "
            + ELIGIBLE_ORDER_CONDITIONS
            + "AND EXISTS (SELECT 1 FROM dbo.ORDER_PRODUCT op "
            + "WHERE op.order_id = o.order_id "
            + RETURNABLE_SKU + ")";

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
                + "p.product_name) AS product_name, "
                + "COALESCE((SELECT TOP (1) img.image_url "
                + "FROM dbo.PRODUCT_IMAGES img "
                + "WHERE img.variant_id = v.variant_id AND img.product_id = p.product_id "
                + "ORDER BY img.is_primary DESC, img.display_order, img.image_id), "
                + "p.image_url) AS image_url, "
                + "(SELECT COALESCE(SUM(CONVERT(bigint, x.quantity)), 0) "
                + "FROM dbo.ORDER_PRODUCT x WHERE x.order_id = o.order_id) "
                + "AS total_order_skus "
                + "FROM dbo.ORDER_PRODUCT op "
                + "JOIN dbo.[ORDER] o "
                + "ON o.order_id = op.order_id "
                + "JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = o.customer_id "
                + "JOIN dbo.ACCOUNT a ON a.account_id = c.account_id "
                + "JOIN dbo.PRODUCT_SKU s "
                + "ON s.sku_id = op.sku_id "
                + "JOIN dbo.PRODUCT_VARIANT v "
                + "ON v.variant_id = s.variant_id "
                + "JOIN dbo.PRODUCT p "
                + "ON p.product_id = v.product_id "
                + "WHERE o.order_id = ? "
                + "AND c.account_id = ? "
                + ELIGIBLE_ORDER_CONDITIONS
                + RETURNABLE_SKU
                + "ORDER BY op.order_product_id";

        try (Connection conn = getConnection()) {
            try (PreparedStatement ps = prepare(conn, sql, orderId, accountId);
                    ResultSet rs = ps.executeQuery()) {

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

                    item.put("totalOrderSkuCount",
                            rs.getLong("total_order_skus"));

                    item.put("imageUrl", rs.getString("image_url"));
                    items.add(item);
                }
            }
            Map<Integer, String> labels = new HashMap<>();
            for (Map<String, Object> item : items) {
                int variantId = ((Number) item.get("variantId")).intValue();
                if (!labels.containsKey(variantId)) {
                    labels.put(variantId, readReturnVariantLabel(conn, variantId));
                }
                item.put("variantLabel", labels.get(variantId));
            }
        }

        return items;
    }

    // Display only: attributes for customer identification, not return eligibility.
    private String readReturnVariantLabel(Connection conn, int variantId)
            throws SQLException {
        String sql = "SELECT a.attribute_name, a.unit, av.text_value, "
                + "av.numeric_value, av.boolean_value "
                + "FROM dbo.VARIANT_ATTRIBUTE_VALUE av "
                + "JOIN dbo.ATTRIBUTE a ON a.attribute_id = av.attribute_id "
                + "WHERE av.variant_id = ? ORDER BY a.attribute_id";
        StringJoiner label = new StringJoiner(" | ");
        try (PreparedStatement ps = prepare(conn, sql, variantId);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String name = rs.getString("attribute_name");
                String value = rs.getString("text_value");
                BigDecimal number = rs.getBigDecimal("numeric_value");
                if (value == null && number != null) {
                    value = number.stripTrailingZeros().toPlainString();
                    String unit = rs.getString("unit");
                    if (unit != null && !unit.trim().isEmpty()) {
                        value += " " + unit.trim();
                    }
                } else if (value == null) {
                    boolean flag = rs.getBoolean("boolean_value");
                    if (!rs.wasNull()) value = flag ? "Có" : "Không";
                }
                if (name != null && !name.trim().isEmpty()
                        && value != null && !value.trim().isEmpty()) {
                    label.add(name.trim() + ": " + value.trim());
                }
            }
        }
        return label.toString();
    }

    // BR-48/50: read original prices and every allocated refund (all statuses).
    private static final class RefundBasis {
        BigDecimal subtotal, discount, shipping, total, previousGross, previousMerchandise;
        long totalUnits, allocatedUnits, sameRequestUnits;
        RefundCalculator.Amounts calculate(BigDecimal gross, boolean full) {
            // A new allocation is possible only while units remain. Under BR-48,
            // no previous allocation can contain original shipping at that point:
            // shipping is added only to the last eligible unit of a full-order request.
            if (allocatedUnits >= totalUnits) {
                throw new IllegalArgumentException("Đơn hàng đã phân bổ hoàn tiền cho toàn bộ sản phẩm.");
            }
            return RefundCalculator.calculateCumulative(subtotal, discount, shipping, total,
                    previousGross, previousMerchandise, BigDecimal.ZERO, gross, full);
        }
    }

    private RefundBasis readRefundBasis(Connection conn, int orderId, int requestId)
            throws SQLException {
        String sql = "SELECT o.discount_amount, o.shipping_fee, o.total_amount, "
                + "totals.subtotal, totals.total_units, allocated.gross, allocated.merchandise, "
                + "allocated.units, allocated.same_request_units "
                + "FROM dbo.[ORDER] o CROSS APPLY (SELECT "
                + "COALESCE(SUM(op.price * op.quantity), 0) AS subtotal, "
                + "COALESCE(SUM(CONVERT(bigint, op.quantity)), 0) AS total_units "
                + "FROM dbo.ORDER_PRODUCT op WHERE op.order_id=o.order_id) totals "
                + "CROSS APPLY (SELECT COALESCE(SUM(op.price * rp.quantity), 0) AS gross, "
                + "COALESCE(SUM(f.refund_amount), 0) AS merchandise, "
                + "COALESCE(SUM(CONVERT(bigint, rp.quantity)), 0) AS units, "
                + "COALESCE(SUM(CASE WHEN r.request_id=? THEN CONVERT(bigint, rp.quantity) ELSE 0 END), 0) AS same_request_units "
                + "FROM dbo.REFUND f JOIN dbo.RETURN_REQUEST_PRODUCT rp ON rp.request_product_id=f.request_product_id "
                + "JOIN dbo.RETURN_REQUEST r ON r.request_id=rp.request_id AND r.order_id=f.order_id "
                + "JOIN dbo.ORDER_PRODUCT op ON op.order_id=f.order_id AND op.sku_id=rp.sku_id "
                + "WHERE f.order_id=o.order_id AND f.refund_reason='RETURN') allocated "
                + "WHERE o.order_id=? AND o.order_status='COMPLETED' AND o.payment_status='PAID'";
        try (PreparedStatement ps = prepare(conn, sql, requestId, orderId);
                ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) throw new IllegalArgumentException("Đơn hàng chưa đủ điều kiện hoàn tiền.");
            RefundBasis b = new RefundBasis();
            b.subtotal=rs.getBigDecimal("subtotal"); b.discount=rs.getBigDecimal("discount_amount");
            b.shipping=rs.getBigDecimal("shipping_fee"); b.total=rs.getBigDecimal("total_amount");
            b.previousGross=rs.getBigDecimal("gross"); b.previousMerchandise=rs.getBigDecimal("merchandise");
            b.totalUnits=rs.getLong("total_units");
            b.allocatedUnits=rs.getLong("units"); b.sameRequestUnits=rs.getLong("same_request_units");
            if (b.totalUnits <= 0 || b.allocatedUnits > b.totalUnits) {
                throw new IllegalArgumentException("Dữ liệu sản phẩm đã hoàn cần đối soát.");
            }
            return b;
        }
    }

    private boolean allOrderUnitsEligible(Connection conn, int orderId, int requestId,
            int currentRequestProductId) throws SQLException {
        String sql = "SELECT 1 WHERE NOT EXISTS (SELECT 1 FROM dbo.ORDER_PRODUCT op "
                + "WHERE op.order_id=? AND (op.quantity<>1 OR NOT EXISTS (SELECT 1 "
                + "FROM dbo.RETURN_REQUEST_PRODUCT rp WHERE rp.request_id=? AND rp.sku_id=op.sku_id "
                + "AND rp.quantity=1 AND (rp.request_product_id=? OR EXISTS (SELECT 1 FROM dbo.REFUND f "
                + "WHERE f.request_product_id=rp.request_product_id AND f.order_id=op.order_id "
                + "AND f.refund_reason='RETURN')))))";
        try (PreparedStatement ps = prepare(conn, sql, orderId, requestId, currentRequestProductId);
                ResultSet rs = ps.executeQuery()) {
            return rs.next();
        }
    }

    // Read-only estimate: the server verifies each selected physical device.
    public Map<String, Object> previewRefund(int orderId, int accountId, Set<Integer> selected)
            throws SQLException {
        if (orderId <= 0 || accountId <= 0 || selected == null || selected.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn sản phẩm muốn trả.");
        }
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Serialize with creation/QC so the estimate uses one allocation state.
                String lockSql = "SELECT o.order_id FROM dbo.[ORDER] o WITH (UPDLOCK,HOLDLOCK) "
                        + "JOIN dbo.CUSTOMER c ON c.customer_id=o.customer_id "
                        + "WHERE o.order_id=? AND c.account_id=?";
                try (PreparedStatement ps = prepare(conn, lockSql, orderId, accountId);
                        ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new IllegalArgumentException("Không tìm thấy đơn hàng.");
                }
                if (eligibleCustomer(conn, orderId, accountId) == null) {
                    throw new IllegalArgumentException("Đơn hàng không còn đủ điều kiện trả hàng.");
                }
                RefundBasis b = readRefundBasis(conn, orderId, 0);
                boolean full = selected.size() == b.totalUnits;
                if (!full && selected.size() > 5) {
                    throw new IllegalArgumentException("Trả một phần chỉ được chọn tối đa 5 sản phẩm.");
                }
                String sql = "SELECT op.order_product_id, op.price FROM dbo.ORDER_PRODUCT op "
                        + "WHERE op.order_id=? " + RETURNABLE_SKU;
                Set<Integer> remaining = new HashSet<>(selected);
                BigDecimal gross = BigDecimal.ZERO;
                try (PreparedStatement ps = prepare(conn, sql, orderId); ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        if (remaining.remove(rs.getInt("order_product_id"))) gross = gross.add(rs.getBigDecimal("price"));
                    }
                }
                if (!remaining.isEmpty()) throw new IllegalArgumentException("Sản phẩm đã chọn không còn đủ điều kiện trả.");
                RefundCalculator.Amounts amounts = b.calculate(gross, full && b.allocatedUnits == 0);
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("gross", amounts.gross); result.put("discount", amounts.discount);
                result.put("merchandise", amounts.merchandise); result.put("shipping", amounts.shipping);
                result.put("total", amounts.total); result.put("fullOrder", full);
                conn.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                rollback(conn, ex);
                throw ex;
            }
        }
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

                // Khóa đơn hàng để tuần tự hóa các yêu cầu trả.
                // Hai request đồng thời không được chọn trùng SKU.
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
                        = "SELECT op.sku_id, op.quantity "
                        + "FROM dbo.ORDER_PRODUCT op WITH (HOLDLOCK) "
                        + "WHERE op.order_product_id = ? "
                        + "AND op.order_id = ? "
                        + RETURNABLE_SKU;

                Set<Integer> selectedSkuIds = new HashSet<>();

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
                            || quantity != 1) {

                        throw new IllegalArgumentException(
                                "Mỗi SKU vật lý phải có số lượng trả bằng 1.");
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
                                    "SKU không hợp lệ, không thuộc đơn hàng "
                                    + "hoặc đã từng được yêu cầu trả.");
                        }

                        skuId = rs.getInt("sku_id");

                        orderedQuantity
                                = rs.getInt("quantity");
                    }

                    if (skuId <= 0 || orderedQuantity != 1) {
                        throw new IllegalArgumentException(
                                "Dòng sản phẩm chưa được gán SKU vật lý hợp lệ.");
                    }

                    if (!selectedSkuIds.add(skuId)) {
                        throw new IllegalArgumentException(
                                "Không được chọn trùng SKU vật lý.");
                    }

                    validatedItems.add(new int[]{
                        skuId, quantity
                    });
                }

                // BR-47: tối đa 5 SKU cho trả một phần; trả toàn bộ
                // phải gồm mọi đơn vị đã mua trong một yêu cầu duy nhất.
                long totalOrderSkus;
                String countSql
                        = "SELECT COALESCE(SUM(CONVERT(bigint, quantity)), 0) "
                        + "AS total FROM dbo.ORDER_PRODUCT WITH (HOLDLOCK) "
                        + "WHERE order_id = ?";

                try (PreparedStatement ps = prepare(conn, countSql, orderId);
                        ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Không thể kiểm tra số SKU của đơn hàng.");
                    }
                    totalOrderSkus = rs.getLong("total");
                }

                int selectedSkuCount = selectedSkuIds.size();
                if (selectedSkuCount == 0 || selectedSkuCount > totalOrderSkus) {
                    throw new IllegalArgumentException("Số SKU trả hàng không hợp lệ.");
                }

                boolean fullOrderReturn = selectedSkuCount == totalOrderSkus;
                if (!fullOrderReturn && selectedSkuCount > 5) {
                    throw new IllegalArgumentException(
                            "Trả một phần chỉ được chọn tối đa 5 SKU. "
                            + "Trả toàn bộ phải chọn tất cả SKU đã mua trong đơn.");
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
                + "s.variant_id, r.order_id, r.request_status, "
                + "COALESCE((SELECT TOP (1) img.image_url "
                + "FROM dbo.PRODUCT_IMAGES img "
                + "WHERE img.variant_id = v.variant_id AND img.product_id = p.product_id "
                + "ORDER BY img.is_primary DESC, img.display_order, img.image_id), "
                + "p.image_url) AS image_url, "
                + "f.refund_id, "
                + "f.refund_status, "
                + "f.refund_amount AS stored_refund_amount, "
                + "CASE WHEN f.refund_id IS NULL THEN NULL "
                + "WHEN allocation.last_refund_id=f.refund_id "
                + "AND allocation.first_request_id=r.request_id "
                + "AND allocation.last_request_id=r.request_id "
                + "AND allocation.units=original_order.total_units "
                + "AND allocation.amount=o.total_amount "
                + "AND o.shipping_fee>0 THEN o.shipping_fee ELSE 0 END AS display_shipping_refund, "
                + "f.reference_code, "
                + "f.processed_at AS refund_processed_at, "
                + "f.note AS refund_note, "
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
                + "OUTER APPLY (SELECT COALESCE(SUM(CONVERT(bigint, p0.quantity)),0) AS total_units "
                + "FROM dbo.ORDER_PRODUCT p0 WHERE p0.order_id=o.order_id) original_order "
                + "OUTER APPLY (SELECT MAX(f0.refund_id) AS last_refund_id, "
                + "MIN(r0.request_id) AS first_request_id, MAX(r0.request_id) AS last_request_id, "
                + "COALESCE(SUM(CONVERT(bigint, rp0.quantity)),0) AS units, "
                + "COALESCE(SUM(f0.refund_amount),0) AS amount "
                + "FROM dbo.REFUND f0 "
                + "JOIN dbo.RETURN_REQUEST_PRODUCT rp0 ON rp0.request_product_id=f0.request_product_id "
                + "JOIN dbo.RETURN_REQUEST r0 ON r0.request_id=rp0.request_id AND r0.order_id=f0.order_id "
                + "WHERE f0.order_id=o.order_id AND f0.refund_reason='RETURN') allocation "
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
                item.put("purchasePrice", price);
                item.put("orderId", rs.getInt("order_id"));
                item.put("requestStatus", rs.getString("request_status"));
                item.put("imageUrl", rs.getString("image_url"));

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

                // Stored total is authoritative. The shipping component is reconstructed
                // for a complete single-request return, using this version's last-unit rule.
                BigDecimal stored = rs.getBigDecimal("stored_refund_amount");
                item.put("allocatedRefundAmount", stored);
                BigDecimal shippingRefund = rs.getBigDecimal("display_shipping_refund");
                item.put("originalShippingRefund", shippingRefund);
                if (stored != null && shippingRefund != null) {
                    BigDecimal merchandise = stored.subtract(shippingRefund);
                    item.put("refundAmount", stored);
                    item.put("merchandiseRefund", merchandise);
                    item.put("allocatedDiscount", returnGross.subtract(merchandise));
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

        // Reuse the same dynamic variant attributes as the customer form.
        // Close the first result set before querying labels (no MARS required).
        if (!items.isEmpty()) {
            try (Connection conn = getConnection()) {
                Map<Integer, String> labels = new HashMap<>();
                for (Map<String, Object> item : items) {
                    int variantId = ((Number) item.get("variantId")).intValue();
                    if (!labels.containsKey(variantId)) {
                        labels.put(variantId, readReturnVariantLabel(conn, variantId));
                    }
                    item.put("variantLabel", labels.get(variantId));
                }
            }
        }
        return items;
    }

    // Staff detail view only: reuse the customer summary calculation, without
    // creating any refund. The caller must enforce staff/admin view permissions.
    public Map<String, Object> getStaffRequestDetail(int requestId) throws SQLException {
        List<Map<String, Object>> items = getRequestItems(requestId);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("items", items);
        if (!items.isEmpty()) {
            detail.put("requestId", requestId);
            detail.put("orderId", items.get(0).get("orderId"));
            detail.put("requestStatus", items.get(0).get("requestStatus"));
            try (Connection conn = getConnection()) {
                addRefundSummary(conn, detail);
            }
        }
        return detail;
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
                int employeeId = requireReturnOperator(conn, staffAccountId);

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
                + "AND r.role_name = 'STAFF'";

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

        if (orderId <= 0 || accountId <= 0) {
            return Collections.emptyList();
        }
        return findCustomerRequests(accountId, orderId, null);
    }

    // UC-13.2: All return requests of the signed-in customer.
    public List<Map<String, Object>> getCustomerRequests(int accountId)
            throws SQLException {
        if (accountId <= 0) {
            return Collections.emptyList();
        }
        return findCustomerRequests(accountId, null, null);
    }

    // UC-13.3: Ownership is enforced in the same query as the lookup.
    public Map<String, Object> getCustomerRequestDetail(int requestId, int accountId)
            throws SQLException {
        if (requestId <= 0 || accountId <= 0) {
            return null;
        }
        List<Map<String, Object>> requests = findCustomerRequests(accountId, null, requestId);
        return requests.isEmpty() ? null : requests.get(0);
    }

    private List<Map<String, Object>> findCustomerRequests(
            int accountId, Integer orderId, Integer requestIdFilter)
            throws SQLException {
        List<Map<String, Object>> requests = new ArrayList<>();

        String sql = "SELECT r.*, "
                + "rp.request_product_id, "
                + "rp.quantity AS return_quantity, "
                + "rp.sku_id, op.order_product_id, op.price AS purchase_price, "
                + "COALESCE(op.product_name_snapshot, "
                + "p.product_name) AS product_name, "
                + "COALESCE(op.sku_code_snapshot, "
                + "s.sku_code) AS sku_code, "
                + "COALESCE(h.status, r.request_status) "
                + "AS item_status, "
                + "h.updated_at AS item_updated_at, h.note AS item_note, "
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
                + "AND f.order_id = r.order_id AND f.refund_reason = 'RETURN' "
                + "OUTER APPLY ( "
                + "SELECT TOP 1 status, updated_at, note "
                + "FROM dbo.RETURN_REQUEST_HISTORY "
                + "WHERE request_product_id "
                + "= rp.request_product_id "
                + "ORDER BY updated_at DESC, history_id DESC "
                + ") h "
                + "WHERE c.account_id = ? "
                + (orderId != null ? "AND r.order_id = ? " : "")
                + (requestIdFilter != null ? "AND r.request_id = ? " : "")
                + "ORDER BY r.created_at DESC, "
                + "r.request_id DESC, "
                + "rp.request_product_id";

        List<Object> parameters = new ArrayList<>();
        parameters.add(accountId);
        if (orderId != null) {
            parameters.add(orderId);
        }
        if (requestIdFilter != null) {
            parameters.add(requestIdFilter);
        }
        try (Connection conn = getConnection(); PreparedStatement ps = prepare(
                conn, sql, parameters.toArray()); ResultSet rs = ps.executeQuery()) {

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

                item.put("latestNote", rs.getString("item_note"));

                item.put("orderItemId", rs.getInt("order_product_id"));
                item.put("purchasePrice", rs.getBigDecimal("purchase_price"));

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

                // Keep refundAmount as SUCCESS-only for existing callers.
                item.put("allocatedRefundAmount", rs.getBigDecimal("refund_amount"));
                item.put("displayStatus", customerReturnItemLabel(
                        (String) item.get("itemStatus"), refundStatus));
                currentItems.add(item);
            }
        }

        // Only detail views need the live estimate; keep the list lightweight.
        if (orderId != null || requestIdFilter != null) {
            try (Connection conn = getConnection()) {
                for (Map<String, Object> request : requests) {
                    addRefundSummary(conn, request);
                }
            }
        }
        return requests;
    }

    private static String customerReturnItemLabel(String status, String refundStatus) {
        if ("SUCCESS".equals(refundStatus)) return "Đã hoàn tiền";
        if ("FAILED".equals(refundStatus)) return "Hoàn tiền chưa thành công";
        if ("PROCESSING".equals(refundStatus)) return "Đang hoàn tiền";
        if ("PENDING".equals(refundStatus)) return "Chờ hoàn tiền";
        if (status == null) return "Đang xác minh";
        switch (status) {
            case "PENDING": return "Chờ duyệt trả hàng";
            case "APPROVED": case "ACCEPTED": case "WAITING_CUSTOMER_SHIP":
                return "Chờ gửi hàng về cửa hàng";
            case "RECEIVED_PENDING_QC": case "PENDING_INSPECTION":
                return "Đã nhận hàng, chờ kiểm tra";
            case "QC_FAILED": case "INSPECTION_REJECTED": return "Không đạt điều kiện hoàn tiền";
            case "REJECTED": return "Đã từ chối trả hàng";
            case "REFUND_PENDING": return "Chờ ghi nhận hoàn tiền";
            case "REFUND_FAILED": return "Hoàn tiền chưa thành công";
            default: return "Đang xác minh trạng thái";
        }
    }

    private static boolean awaitingRefundEligibility(String status) {
        return "PENDING".equals(status) || "APPROVED".equals(status)
                || "ACCEPTED".equals(status) || "WAITING_CUSTOMER_SHIP".equals(status)
                || "RECEIVED_PENDING_QC".equals(status) || "PENDING_INSPECTION".equals(status)
                || "REFUND_PENDING".equals(status);
    }

    @SuppressWarnings("unchecked")
    private void addRefundSummary(Connection conn, Map<String, Object> request)
            throws SQLException {
        List<Map<String, Object>> items = (List<Map<String, Object>>) request.get("items");
        BigDecimal gross = BigDecimal.ZERO, allocated = BigDecimal.ZERO, paid = BigDecimal.ZERO;
        BigDecimal candidateGross = BigDecimal.ZERO;
        long candidateUnits = 0;
        boolean pricesKnown = true;
        boolean candidatePricesKnown = true;
        for (Map<String, Object> item : items) {
            BigDecimal price = (BigDecimal) item.get("purchasePrice");
            int quantity = ((Number) item.get("quantity")).intValue();
            BigDecimal lineGross = price == null || quantity <= 0 ? null
                    : price.multiply(BigDecimal.valueOf(quantity));
            item.put("purchaseGross", lineGross);
            if (lineGross == null) pricesKnown = false;
            else gross = gross.add(lineGross);
            BigDecimal stored = (BigDecimal) item.get("allocatedRefundAmount");
            if (stored != null) {
                allocated = allocated.add(stored);
                if ("SUCCESS".equals(item.get("refundStatus"))) paid = paid.add(stored);
            } else if (!"REJECTED".equals(request.get("requestStatus"))
                    && awaitingRefundEligibility((String) item.get("itemStatus"))) {
                candidateUnits += Math.max(1, quantity);
                if (lineGross == null) candidatePricesKnown = false;
                else candidateGross = candidateGross.add(lineGross);
            }
        }
        request.put("purchaseGross", pricesKnown ? gross : null);
        request.put("allocatedRefundTotal", allocated);
        request.put("paidRefundTotal", paid);
        request.put("unpaidAllocatedTotal", allocated.subtract(paid));
        request.put("hasPendingEstimate", candidateUnits > 0);
        request.put("estimatedRefundTotal", null);
        if (candidateUnits == 0 || !candidatePricesKnown) return;

        int orderId = ((Number) request.get("orderId")).intValue();
        int requestId = ((Number) request.get("requestId")).intValue();
        try {
            // Same formula as QC allocation. This is a live, read-only estimate,
            // not a new allocation and not a guarantee of the final refund.
            RefundBasis basis = readRefundBasis(conn, orderId, requestId);
            boolean full = basis.allocatedUnits == basis.sameRequestUnits
                    && basis.sameRequestUnits + candidateUnits == basis.totalUnits;
            RefundCalculator.Amounts amounts = basis.calculate(candidateGross, full);
            request.put("estimatedRefundTotal", allocated.add(amounts.total));
            request.put("pendingEstimateGross", amounts.gross);
            request.put("pendingEstimateDiscount", amounts.discount);
            request.put("pendingEstimateShipping", amounts.shipping);
        } catch (IllegalArgumentException ex) {
            // Legacy/inconsistent data or an allocation changed during page load.
            // Never invent a refund amount; the actual stored amounts remain visible.
        }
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

                // UC-24.5: QC đạt phải tạo hồ sơ hoàn tiền trong cùng transaction.
                // Nếu tạo Refund thất bại, rollback cả QC, tồn kho và lịch sử.
                if (passed) {
                    createReturnRefund(conn, requestId, requestProductId, employeeId);
                }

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

        if (!"createRefund".equals(action)) {
            throw new IllegalArgumentException(
                    "Vui lòng cập nhật trạng thái tại chức năng quản lý hoàn tiền."
            );
        }

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                int employeeId = requireReturnOperator(
                        conn,
                        staffAccountId
                );

                createReturnRefund(conn, requestId, requestProductId, employeeId);

                conn.commit();

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);
                throw ex;
            }
        }
    }

    // Tạo Refund trong transaction hiện tại. Không tự commit/rollback tại đây.
    private void createReturnRefund(Connection conn, int requestId,
            int requestProductId, int employeeId) throws SQLException {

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

        String paymentMethod;

        String orderSql
                = "SELECT total_amount, payment_method, "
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

            paymentMethod = rs.getString("payment_method");
        }

        if (!"COD".equals(paymentMethod)
                && !"VNPAY".equals(paymentMethod)) {

            throw new IllegalArgumentException(
                    "Phương thức hoàn tiền chưa được hỗ trợ."
            );
        }

        // 4. Khóa yêu cầu trả hàng.
        try (PreparedStatement ps = prepare(
                conn,
                "SELECT request_id "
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

        }

        // 5. Kiểm tra SKU và trạng thái QC.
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

        // 7. BR-48/50: allocate money in QC order under the existing order lock.
        if (quantity != 1 || purchasedQuantity != 1) {
            throw new IllegalArgumentException("Chỉ hoàn tiền cho từng SKU vật lý đã được gán.");
        }
        RefundBasis basis = readRefundBasis(conn, orderId, requestId);
        // Only the last eligible unit of ONE full-order request gets original shipping.
        boolean fullRequestEligible = basis.sameRequestUnits + quantity == basis.totalUnits
                && basis.allocatedUnits == basis.sameRequestUnits
                && allOrderUnitsEligible(conn, orderId, requestId, requestProductId);
        RefundCalculator.Amounts breakdown = basis.calculate(price.multiply(BigDecimal.valueOf(quantity)),
                fullRequestEligible);
        BigDecimal amount = breakdown.total;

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

        // 9. Kiểm tra sản phẩm đã có Refund hay chưa.
        String refundSql = "SELECT refund_id FROM dbo.REFUND "
                + "WITH (UPDLOCK, HOLDLOCK) WHERE request_product_id = ?";

        try (PreparedStatement ps = prepare(conn, refundSql, requestProductId);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                throw new IllegalArgumentException("Sản phẩm đã có bản ghi Refund.");
            }
        }

        // 10. Merchandise and original shipping are capped independently by the shared calculator.
        // The payment cap below also includes non-return refund obligations.

        // 11. Kiểm tra cả các nghĩa vụ hoàn tiền khác trên cùng nguồn thanh toán.
        String paymentCapSql = "SELECT COALESCE(SUM(refund_amount), 0) "
                + "FROM dbo.REFUND WHERE order_id = ? "
                + (transactionId == null
                        ? "AND transaction_id IS NULL AND refund_method = ?"
                        : "AND transaction_id = ?");

        try (PreparedStatement ps = prepare(conn, paymentCapSql, orderId,
                transactionId == null ? paymentMethod : transactionId);
                ResultSet rs = ps.executeQuery()) {
            rs.next();
            if (rs.getBigDecimal(1).add(amount).compareTo(totalAmount) > 0) {
                throw new IllegalArgumentException("Tổng số tiền hoàn vượt số tiền đã thanh toán.");
            }
        }

        // 12. Tạo hồ sơ; kết quả được cập nhật tại Manage Refund.
        requireOne(update(conn,
                "INSERT INTO dbo.REFUND "
                + "(order_id, request_product_id, transaction_id, refund_reason, "
                + "refund_amount, refund_method, refund_status, created_by_employee_id) "
                + "VALUES (?, ?, ?, 'RETURN', ?, ?, 'PENDING', ?)",
                orderId, requestProductId, transactionId, amount, paymentMethod, employeeId));
    }

}
