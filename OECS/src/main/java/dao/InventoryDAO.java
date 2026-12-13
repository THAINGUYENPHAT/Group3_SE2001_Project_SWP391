package dao;

import db.DBContext;
import model.InventoryItem;
import model.InventoryMovement;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;

public class InventoryDAO extends DBContext {

    private static final String LAST_MOVEMENT =
            "COALESCE((SELECT MAX(mv.movement_id) FROM dbo.INVENTORY_MOVEMENT mv "
            + "WHERE mv.variant_id = v.variant_id), 0) AS last_movement_id ";

    private static final String EMPLOYEE_AUTH
            = "SELECT 1 "
            + "FROM dbo.ACCOUNT a "
            + "INNER JOIN dbo.EMPLOYEE e "
            + "ON a.account_id = e.account_id "
            + "INNER JOIN dbo.[ROLE] r "
            + "ON e.role_id = r.role_id "
            + "WHERE a.account_type = 'EMPLOYEE' "
            + "AND a.is_active = 1 "
            + "AND a.deleted_at IS NULL "
            + "AND (a.locked_until IS NULL "
            + "OR a.locked_until <= SYSDATETIME()) ";

    // =========================================
    // 1. DATABASE CONNECTION
    // =========================================

    private Connection openConnection()
            throws SQLException {

        Connection conn = getConnection();

        if (conn == null || conn.isClosed()) {

            throw new SQLException(
                    "Không thể kết nối database."
            );
        }

        return conn;
    }

    // =========================================
    // 2. CHECK AUTHORIZATION
    // =========================================

    public boolean isAuthorizedStaff(int accountId)
            throws SQLException {

        String sql = EMPLOYEE_AUTH
                + "AND r.role_name IN ('STAFF', 'ADMIN') "
                + "AND a.account_id = ?";

        try (Connection conn = openConnection();
                PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next();
            }
        }
    }

    private boolean isAuthorizedStockAdmin(
            Connection conn,
            int employeeId, int accountId)
            throws SQLException {

        String sql = EMPLOYEE_AUTH
                + "AND r.role_name = 'ADMIN' "
                + "AND e.employee_id = ? AND a.account_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);
            ps.setInt(2, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next();
            }
        }
    }

    // =========================================
    // 3. COUNT INVENTORY ITEMS
    // =========================================

    public int countItems(
            String keyword,
            String status)
            throws SQLException {

        Filter filter = makeFilter(keyword, status);

        String sql
                = "SELECT COUNT(*) " + filter.sql;

        try (Connection conn = openConnection();
                PreparedStatement ps
                = conn.prepareStatement(sql)) {

            bindFilter(ps, filter);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next()
                        ? rs.getInt(1)
                        : 0;
            }
        }
    }

    // =========================================
    // 4. FIND INVENTORY ITEMS
    // =========================================

    public List<InventoryItem> findItems(
            String keyword,
            String status,
            int page,
            int pageSize)
            throws SQLException {

        if (page <= 0
                || pageSize <= 0
                || pageSize > 100) {

            throw new IllegalArgumentException(
                    "Thông tin phân trang không hợp lệ."
            );
        }

        Filter filter = makeFilter(keyword, status);

        String sql
                = "SELECT "
                + "v.variant_id, "
                + "v.product_id, "
                + "p.product_name, "
                + "v.stock_quantity, "
                + "v.reserved_quantity, "
                + "v.is_active AS variant_active, "
                + "p.is_active AS product_active, "
                + LAST_MOVEMENT + ", "

                + "COALESCE(( "
                + "    SELECT STRING_AGG( "
                + "        CAST(CONCAT( "
                + "            a.attribute_name, N': ', "
                + "            CASE "
                + "                WHEN av.text_value IS NOT NULL "
                + "                    THEN av.text_value "
                + "                WHEN av.numeric_value IS NOT NULL "
                + "                    THEN CONCAT( "
                + "                        av.numeric_value, "
                + "                        N' ', "
                + "                        COALESCE(a.unit, N'') "
                + "                    ) "
                + "                WHEN av.boolean_value = 1 "
                + "                    THEN N'Có' "
                + "                ELSE N'Không' "
                + "            END "
                + "        ) AS NVARCHAR(MAX)), N' | ' "
                + "    ) WITHIN GROUP "
                + "        (ORDER BY av.attribute_id) "
                + "    FROM dbo.VARIANT_ATTRIBUTE_VALUE av "
                + "    INNER JOIN dbo.ATTRIBUTE a "
                + "    ON av.attribute_id = a.attribute_id "
                + "    WHERE av.variant_id = v.variant_id "
                + "), N'Phiên bản tiêu chuẩn') AS variant_label "

                + filter.sql

                + " ORDER BY "
                + "CASE WHEN v.is_active = 1 "
                + "AND p.is_active = 1 "
                + "THEN 0 ELSE 1 END, "
                + "(v.stock_quantity - v.reserved_quantity) ASC, "
                + "v.variant_id DESC "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        List<InventoryItem> result = new ArrayList<>();

        try (Connection conn = openConnection();
                PreparedStatement ps
                = conn.prepareStatement(sql)) {

            int index = bindFilter(ps, filter);

            ps.setLong(
                    index++,
                    (long) (page - 1) * pageSize
            );

            ps.setInt(index, pageSize);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    InventoryItem item = new InventoryItem(
                            rs.getInt("variant_id"),
                            rs.getInt("product_id"),
                            rs.getString("product_name"),
                            rs.getString("variant_label"),
                            rs.getInt("stock_quantity"),
                            rs.getInt("reserved_quantity"),
                            rs.getBoolean("variant_active"),
                            rs.getBoolean("product_active"),
                            rs.getLong("last_movement_id")
                    );

                    result.add(item);
                }
            }
        }

        return result;
    }

    // =========================================
    // 5. GET RECENT INVENTORY MOVEMENTS
    // =========================================

    public List<InventoryMovement> getRecentMovements(
            int limit)
            throws SQLException {

        return readMovements(null, 0L, Math.max(1, Math.min(100, limit)));
    }

    public String getHistoryProductName(int variantId) throws SQLException {
        String sql = "SELECT p.product_name FROM dbo.PRODUCT_VARIANT v "
                + "JOIN dbo.PRODUCT p ON p.product_id = v.product_id WHERE v.variant_id = ?";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, variantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("product_name") : null;
            }
        }
    }

    public List<InventoryMovement> getVariantMovements(int variantId, int page, int pageSize)
            throws SQLException {
        if (variantId <= 0 || page <= 0 || pageSize <= 0 || pageSize > 100) {
            throw new IllegalArgumentException("Thông tin lịch sử kho không hợp lệ.");
        }
        // One extra row tells the controller whether another page exists.
        return readMovements(variantId, (page - 1L) * pageSize, pageSize + 1);
    }

    private List<InventoryMovement> readMovements(Integer variantId, long offset, int limit)
            throws SQLException {
        String sql = "SELECT "
                + "m.movement_id, "
                + "m.variant_id, "
                + "p.product_name, "
                + "m.movement_type, "
                + "m.quantity_delta, "
                + "m.quantity_before, "
                + "m.quantity_after, "
                + "m.note, "
                + "e.full_name AS actor_name, "
                + "m.created_at "
                + "FROM dbo.INVENTORY_MOVEMENT m "
                + "INNER JOIN dbo.PRODUCT_VARIANT v "
                + "ON m.variant_id = v.variant_id "
                + "INNER JOIN dbo.PRODUCT p "
                + "ON v.product_id = p.product_id "
                + "LEFT JOIN dbo.EMPLOYEE e "
                + "ON m.actor_employee_id = e.employee_id "
                + (variantId == null ? "" : "WHERE m.variant_id = ? ")
                + "ORDER BY m.movement_id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        List<InventoryMovement> result
                = new ArrayList<>();

        try (Connection conn = openConnection();
                PreparedStatement ps
                = conn.prepareStatement(sql)) {

            int index = 1;
            if (variantId != null) {
                ps.setInt(index++, variantId);
            }
            ps.setLong(index++, offset);
            ps.setInt(index, limit);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    InventoryMovement movement
                            = new InventoryMovement(
                                    rs.getLong("movement_id"),
                                    rs.getInt("variant_id"),
                                    rs.getString("product_name"),
                                    rs.getString("movement_type"),
                                    rs.getInt("quantity_delta"),
                                    rs.getInt("quantity_before"),
                                    rs.getInt("quantity_after"),
                                    rs.getString("note"),
                                    rs.getString("actor_name"),
                                    rs.getTimestamp("created_at")
                            );

                    result.add(movement);
                }
            }
        }

        return result;
    }

    // =========================================
    // 6. CHANGE STOCK
    // =========================================

    public int changeStock(
            int variantId,
            String action,
            int quantity,
            String note,
            int actorEmployeeId,
            int actorAccountId,
            String expectedVersion,
            String ipAddress)
            throws SQLException {

        validateStockInput(
                variantId,
                action,
                quantity,
                note,
                actorEmployeeId
        );

        try (Connection conn = openConnection()) {

            conn.setAutoCommit(false);

            try {

                if (!isAuthorizedStockAdmin(
                        conn,
                        actorEmployeeId, actorAccountId)) {

                    throw new IllegalArgumentException(
                            "Chỉ Admin được phép cập nhật tồn kho."
                    );
                }

                int oldQuantity;
                int reservedQuantity;

                // Khóa Variant để tránh hai nhân viên
                // cập nhật cùng lúc.

                String readSql
                        = "SELECT "
                        + "v.stock_quantity, "
                        + "v.reserved_quantity, "
                        + LAST_MOVEMENT
                        + "FROM dbo.PRODUCT_VARIANT v "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "INNER JOIN dbo.PRODUCT p "
                        + "ON v.product_id = p.product_id "
                        + "WHERE v.variant_id = ? "
                        + "AND v.is_active = 1 "
                        + "AND p.is_active = 1";

                try (PreparedStatement ps
                        = conn.prepareStatement(readSql)) {

                    ps.setInt(1, variantId);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {

                            throw new IllegalArgumentException(
                                    "Phiên bản không tồn tại "
                                    + "hoặc đã ngừng kinh doanh."
                            );
                        }

                        oldQuantity
                                = rs.getInt("stock_quantity");

                        reservedQuantity
                                = rs.getInt("reserved_quantity");
                        String currentVersion = InventoryItem.versionOf(variantId, oldQuantity,
                                reservedQuantity, rs.getLong("last_movement_id"));
                        if (!currentVersion.equals(expectedVersion)) {
                            throw new IllegalStateException("Tồn kho đã thay đổi hoặc biểu mẫu đã cũ. "
                                    + "Vui lòng kiểm tra số lượng mới trước khi lưu lại.");
                        }
                    }
                }

                // Tính số lượng tồn kho mới.

                long newQuantityLong;

                switch (action) {

                    case "IN":

                        newQuantityLong
                                = (long) oldQuantity + quantity;

                        break;

                    case "OUT":

                        newQuantityLong
                                = (long) oldQuantity - quantity;

                        break;

                    case "SET":

                        newQuantityLong = quantity;

                        break;

                    default:

                        throw new IllegalArgumentException(
                                "Thao tác không hợp lệ."
                        );
                }

                // Kiểm tra giới hạn tồn kho.

                if (newQuantityLong < 0
                        || newQuantityLong > Integer.MAX_VALUE) {

                    throw new IllegalArgumentException(
                            "Không đủ hàng hoặc "
                            + "vượt giới hạn tồn kho."
                    );
                }

                int newQuantity = (int) newQuantityLong;

                // Không được làm mất hàng đang giữ chỗ.

                if (newQuantity < reservedQuantity) {

                    throw new IllegalArgumentException(
                            "Tồn kho mới không được nhỏ hơn "
                            + "số lượng đang giữ chỗ: "
                            + reservedQuantity
                    );
                }

                if (newQuantity == oldQuantity) {

                    throw new IllegalArgumentException(
                            "Số lượng tồn kho không thay đổi."
                    );
                }

                // UPDATE PRODUCT_VARIANT.

                String updateSql
                        = "UPDATE dbo.PRODUCT_VARIANT "
                        + "SET stock_quantity = ? "
                        + "WHERE variant_id = ? "
                        + "AND stock_quantity = ? "
                        + "AND reserved_quantity <= ?";

                try (PreparedStatement ps
                        = conn.prepareStatement(updateSql)) {

                    ps.setInt(1, newQuantity);
                    ps.setInt(2, variantId);
                    ps.setInt(3, oldQuantity);
                    ps.setInt(4, newQuantity);

                    if (ps.executeUpdate() != 1) {

                        throw new SQLException(
                                "Dữ liệu tồn kho đã thay đổi. "
                                + "Vui lòng tải lại trang."
                        );
                    }
                }

                // Ghi lịch sử biến động kho.

                recordMovement(
                        conn,
                        variantId,
                        action,
                        oldQuantity,
                        newQuantity,
                        note.trim(),
                        actorEmployeeId
                );

                recordStockAudit(conn, actorAccountId, variantId, action,
                        oldQuantity, newQuantity, ipAddress);
                conn.commit();

                return newQuantity;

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

    // =========================================
    // 7. RECORD INVENTORY MOVEMENT
    // =========================================

    private void recordStockAudit(Connection conn, int accountId, int variantId,
            String action, int before, int after, String ipAddress) throws SQLException {
        String sql = "INSERT INTO dbo.AUDIT_LOG "
                + "(actor_account_id, action, entity_type, entity_id, description, ip_address) "
                + "VALUES (?, 'UPDATE_STOCK_QUANTITY', 'PRODUCT_VARIANT', ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, accountId);
            ps.setInt(2, variantId);
            ps.setNString(3, action + " | Tồn kho: " + before + " → " + after);
            ps.setString(4, ipAddress);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("Không thể ghi nhật ký cập nhật tồn kho.");
            }
        }
    }

    private void recordMovement(
            Connection conn,
            int variantId,
            String movementType,
            int before,
            int after,
            String note,
            int employeeId)
            throws SQLException {

        String sql
                = "INSERT INTO dbo.INVENTORY_MOVEMENT "
                + "(variant_id, movement_type, "
                + "quantity_delta, quantity_before, "
                + "quantity_after, note, actor_employee_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);
            ps.setString(2, movementType);

            ps.setInt(3, after - before);

            ps.setInt(4, before);
            ps.setInt(5, after);

            ps.setNString(6, note);

            ps.setInt(7, employeeId);

            if (ps.executeUpdate() != 1) {

                throw new SQLException(
                        "Không thể ghi lịch sử biến động kho."
                );
            }
        }
    }

    // =========================================
    // 8. VALIDATE STOCK INPUT
    // =========================================

    private void validateStockInput(
            int variantId,
            String action,
            int quantity,
            String note,
            int employeeId) {

        if (variantId <= 0 || employeeId <= 0) {

            throw new IllegalArgumentException(
                    "Variant hoặc nhân viên không hợp lệ."
            );
        }

        if (!"IN".equals(action)
                && !"OUT".equals(action)
                && !"SET".equals(action)) {

            throw new IllegalArgumentException(
                    "Loại điều chỉnh không hợp lệ."
            );
        }

        if (quantity < 0
                || (!"SET".equals(action)
                && quantity == 0)) {

            throw new IllegalArgumentException(
                    "Số lượng không hợp lệ."
            );
        }

        if (note == null
                || note.trim().isEmpty()
                || note.trim().length() > 500) {

            throw new IllegalArgumentException(
                    "Cần nhập lý do, tối đa 500 ký tự."
            );
        }
    }

    // =========================================
    // 9. CREATE FILTER
    // =========================================

    private Filter makeFilter(
            String keyword,
            String status) {

        StringBuilder sql = new StringBuilder(
                "FROM dbo.PRODUCT_VARIANT v "
                + "INNER JOIN dbo.PRODUCT p "
                + "ON v.product_id = p.product_id "
                + "WHERE 1 = 1"
        );

        String normalized = keyword == null
                ? ""
                : keyword.trim();

        if (normalized.length() > 100) {

            normalized = normalized.substring(0, 100);
        }

        // Tìm theo tên Product hoặc mã SKU
        // thuộc Variant.

        if (!normalized.isEmpty()) {

            sql.append(
                    " AND ( "
                    + "p.product_name LIKE ? ESCAPE '~' "
                    + "OR EXISTS ( "
                    + "    SELECT 1 "
                    + "    FROM dbo.PRODUCT_SKU s "
                    + "    WHERE s.variant_id = v.variant_id "
                    + "    AND s.sku_code LIKE ? ESCAPE '~' "
                    + ") "
                    + ")"
            );
        }

        // Lọc dựa trên tồn kho khả dụng.

        if ("LOW".equals(status)) {

            sql.append(
                    " AND v.is_active = 1 "
                    + " AND p.is_active = 1 "
                    + " AND (v.stock_quantity "
                    + "- v.reserved_quantity) BETWEEN 1 AND 5"
            );

        } else if ("OUT".equals(status)) {

            sql.append(
                    " AND v.is_active = 1 "
                    + " AND p.is_active = 1 "
                    + " AND (v.stock_quantity "
                    + "- v.reserved_quantity) = 0"
            );
        }

        return new Filter(
                sql.toString(),
                normalized
        );
    }

    // =========================================
    // 10. BIND FILTER PARAMETERS
    // =========================================

    private int bindFilter(
            PreparedStatement ps,
            Filter filter)
            throws SQLException {

        int index = 1;

        if (!filter.keyword.isEmpty()) {

            String pattern = "%"
                    + filter.keyword
                            .replace("~", "~~")
                            .replace("%", "~%")
                            .replace("_", "~_")
                            .replace("[", "~[")
                    + "%";

            ps.setNString(index++, pattern);
            ps.setString(index++, pattern);
        }

        return index;
    }

    // =========================================
    // 11. FILTER CLASS
    // =========================================

    private static class Filter {

        private final String sql;
        private final String keyword;

        private Filter(
                String sql,
                String keyword) {

            this.sql = sql;
            this.keyword = keyword;
        }
    }
}
