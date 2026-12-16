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

    // =====================================================
    // INVENTORY CONSTANTS
    // =====================================================
    private static final String AVAILABLE
            = "(v.stock_quantity "
            + "- v.reserved_quantity "
            + "- v.defective_quantity)";

    private static final String LAST_MOVEMENT
            = "COALESCE(( "
            + "SELECT MAX(mv.movement_id) "
            + "FROM dbo.INVENTORY_MOVEMENT mv "
            + "WHERE mv.variant_id = v.variant_id "
            + "), 0) AS last_movement_id ";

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
            + "OR a.locked_until <= SYSDATETIME()) "
            + "AND a.account_id = ? ";

    // =====================================================
    // 1. DATABASE CONNECTION
    // =====================================================
    private Connection openConnection()
            throws SQLException {

        Connection conn = getConnection();

        if (conn == null || conn.isClosed()) {

            throw new SQLException(
                    "Không thể kết nối cơ sở dữ liệu."
            );
        }

        return conn;
    }

    // =====================================================
    // 2. STAFF AND ADMIN AUTHORIZATION
    // =====================================================
    public boolean isAuthorizedStaff(int accountId)
            throws SQLException {

        String sql = EMPLOYEE_AUTH
                + "AND r.role_name IN ('STAFF', 'ADMIN')";

        try (Connection conn = openConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next();
            }
        }
    }

    // =====================================================
    // 3. ADMIN STOCK ADJUSTMENT AUTHORIZATION
    // =====================================================
    private void requireAdmin(
            Connection conn,
            int accountId,
            int employeeId)
            throws SQLException {

        String sql = EMPLOYEE_AUTH
                + "AND r.role_name = 'ADMIN' "
                + "AND e.employee_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            ps.setInt(2, employeeId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    throw new IllegalArgumentException(
                            "Chỉ Admin được phép điều chỉnh tồn kho."
                    );
                }
            }
        }
    }

    // =====================================================
    // 4. COUNT INVENTORY ITEMS
    // =====================================================
    public int countItems(
            String keyword,
            String status)
            throws SQLException {

        Filter filter = new Filter(keyword, status);

        String sql = "SELECT COUNT(*) " + filter.sql;

        try (Connection conn = openConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            filter.bind(ps);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next()
                        ? rs.getInt(1)
                        : 0;
            }
        }
    }

    // =====================================================
    // 5. UC-22.1: VIEW STOCK
    // BR-55, BR-56
    // =====================================================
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

        Filter filter = new Filter(keyword, status);

        String sql
                = "SELECT "
                + "v.variant_id, "
                + "v.product_id, "
                + "p.product_name, "
                + "v.stock_quantity, "
                + "v.reserved_quantity, "
                + "v.defective_quantity, "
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
                + "), N'Phiên bản tiêu chuẩn') "
                + "AS variant_label "
                + filter.sql
                + "ORDER BY "
                + "CASE WHEN v.is_active = 1 "
                + "AND p.is_active = 1 "
                + "THEN 0 ELSE 1 END, "
                + AVAILABLE + " ASC, "
                + "v.variant_id DESC "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        List<InventoryItem> result = new ArrayList<>();

        try (Connection conn = openConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            int index = filter.bind(ps);

            ps.setLong(
                    index++,
                    (page - 1L) * pageSize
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
                            rs.getInt("defective_quantity"),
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

    // =====================================================
    // 6. UC-22.2: RECENT INVENTORY MOVEMENTS
    // =====================================================
    public List<InventoryMovement> getRecentMovements(
            int limit)
            throws SQLException {

        return readMovements(
                null,
                0L,
                Math.max(1, Math.min(100, limit))
        );
    }

    // =====================================================
    // 7. GET HISTORY PRODUCT NAME
    // =====================================================
    public String getHistoryProductName(int variantId)
            throws SQLException {

        String sql
                = "SELECT p.product_name "
                + "FROM dbo.PRODUCT_VARIANT v "
                + "INNER JOIN dbo.PRODUCT p "
                + "ON p.product_id = v.product_id "
                + "WHERE v.variant_id = ?";

        try (Connection conn = openConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next()
                        ? rs.getString("product_name")
                        : null;
            }
        }
    }

    // =====================================================
    // 8. GET INVENTORY HISTORY BY VARIANT
    // =====================================================
    public List<InventoryMovement> getVariantMovements(
            int variantId,
            int page,
            int pageSize)
            throws SQLException {

        if (variantId <= 0
                || page <= 0
                || pageSize <= 0
                || pageSize > 100) {

            throw new IllegalArgumentException(
                    "Thông tin lịch sử kho không hợp lệ."
            );
        }

        return readMovements(
                variantId,
                (page - 1L) * pageSize,
                pageSize + 1
        );
    }

    // =====================================================
    // 9. BR-69: READ INVENTORY MOVEMENT HISTORY
    // =====================================================
    private List<InventoryMovement> readMovements(
            Integer variantId,
            long offset,
            int limit)
            throws SQLException {

        String sql
                = "SELECT "
                + "m.movement_id, "
                + "m.variant_id, "
                + "p.product_name, "
                + "m.movement_type, "
                + "m.quantity_delta, "
                + "m.quantity_before, "
                + "m.quantity_after, "
                + "m.reserved_before, "
                + "m.reserved_after, "
                + "m.defective_before, "
                + "m.defective_after, "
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
                + (variantId == null
                        ? ""
                        : "WHERE m.variant_id = ? ")
                + "ORDER BY m.movement_id DESC "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        List<InventoryMovement> result = new ArrayList<>();

        try (Connection conn = openConnection(); PreparedStatement ps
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
                                    rs.getObject(
                                            "reserved_before",
                                            Integer.class
                                    ),
                                    rs.getObject(
                                            "reserved_after",
                                            Integer.class
                                    ),
                                    rs.getObject(
                                            "defective_before",
                                            Integer.class
                                    ),
                                    rs.getObject(
                                            "defective_after",
                                            Integer.class
                                    ),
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

    // =====================================================
    // 10. BR-55, BR-56, BR-59, BR-68
    // CALCULATE NEW INVENTORY BALANCE
    // =====================================================
    static int[] calculate(
            String action,
            int quantity,
            int stock,
            int reserved,
            int defective) {

        if (action == null
                || quantity < 0
                || (quantity == 0
                && !"SET".equals(action))) {

            throw new IllegalArgumentException(
                    "Thao tác hoặc số lượng không hợp lệ."
            );
        }

        long newStock = stock;

        long newDefective = defective;

        switch (action) {

            // Nhập kho.
            case "IN":

                newStock += quantity;

                break;

            // Xuất hàng khả dụng.
            case "OUT":

                newStock -= quantity;

                break;

            // Kiểm kê tổng tồn kho vật lý.
            case "SET":

                newStock = quantity;

                break;

            // Chuyển hàng khả dụng thành hàng lỗi.
            case "MARK_DEFECTIVE":

                newDefective += quantity;

                break;

            // Khôi phục hàng lỗi thành hàng khả dụng.
            case "RESTORE_DEFECTIVE":

                newDefective -= quantity;

                break;

            // Trả hàng lỗi cho nhà cung cấp.
            case "SUPPLIER_RETURN":

                newDefective -= quantity;

                newStock -= quantity;

                break;

            default:

                throw new IllegalArgumentException(
                        "Thao tác điều chỉnh kho không hợp lệ."
                );
        }

        // BR-59: Không cho phép hàng lỗi âm.
        if (newDefective < 0) {

            throw new IllegalArgumentException(
                    "Không đủ hàng lỗi để thực hiện thao tác."
            );
        }

        // Kiểm tra giới hạn kiểu INT trong SQL Server.
        if (newStock > Integer.MAX_VALUE) {

            throw new IllegalArgumentException(
                    "Số lượng tồn kho vượt giới hạn."
            );
        }

        // BR-55, BR-56:
        // Physical >= Reserved + Defective.
        if (newStock < reserved + newDefective) {

            throw new IllegalArgumentException(
                    "Không đủ hàng khả dụng. "
                    + "Cần giữ đủ hàng đã đặt và hàng lỗi."
            );
        }

        // Không ghi lịch sử khi dữ liệu không thay đổi.
        if (newStock == stock
                && newDefective == defective) {

            throw new IllegalArgumentException(
                    "Số lượng tồn kho không thay đổi."
            );
        }

        return new int[]{
            (int) newStock,
            (int) newDefective
        };
    }

    // =====================================================
    // 11. UC-22.3: UPDATE STOCK QUANTITY
    // BR-55, BR-56, BR-59, BR-68, BR-69
    // =====================================================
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

        // ---------------------------------------------
        // 11.1. Validate input
        // ---------------------------------------------
        if (variantId <= 0
                || actorEmployeeId <= 0
                || actorAccountId <= 0) {

            throw new IllegalArgumentException(
                    "Phiên bản hoặc tài khoản không hợp lệ."
            );
        }

        if (note == null
                || note.isBlank()
                || note.strip().length() > 500) {

            throw new IllegalArgumentException(
                    "Cần nhập lý do, tối đa 500 ký tự."
            );
        }

        // ---------------------------------------------
        // 11.2. Read and lock inventory
        // ---------------------------------------------
        String readSql
                = "SELECT "
                + "v.stock_quantity, "
                + "v.reserved_quantity, "
                + "v.defective_quantity, "
                + LAST_MOVEMENT
                + "FROM dbo.PRODUCT_VARIANT v "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "INNER JOIN dbo.PRODUCT p "
                + "WITH (HOLDLOCK) "
                + "ON p.product_id = v.product_id "
                + "WHERE v.variant_id = ? "
                + "AND v.is_active = 1 "
                + "AND p.is_active = 1 "
                + "AND p.is_archived = 0";

        // ---------------------------------------------
        // 11.3. Update inventory SQL
        // ---------------------------------------------
        String updateSql
                = "UPDATE dbo.PRODUCT_VARIANT "
                + "SET stock_quantity = ?, "
                + "defective_quantity = ? "
                + "WHERE variant_id = ? "
                + "AND stock_quantity = ? "
                + "AND reserved_quantity = ? "
                + "AND defective_quantity = ?";

        try (Connection conn = openConnection()) {

            conn.setAutoCommit(false);

            try {

                // -----------------------------------------
                // 11.4. Validate Admin permission
                // -----------------------------------------
                requireAdmin(
                        conn,
                        actorAccountId,
                        actorEmployeeId
                );

                int oldStock;

                int reservedQuantity;

                int oldDefective;

                // -----------------------------------------
                // 11.5. Read current stock
                // -----------------------------------------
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

                        oldStock = rs.getInt(
                                "stock_quantity"
                        );

                        reservedQuantity = rs.getInt(
                                "reserved_quantity"
                        );

                        oldDefective = rs.getInt(
                                "defective_quantity"
                        );

                        // ---------------------------------
                        // 11.6. Check concurrent modification
                        // ---------------------------------
                        String currentVersion
                                = InventoryItem.versionOf(
                                        variantId,
                                        oldStock,
                                        reservedQuantity,
                                        oldDefective,
                                        rs.getLong("last_movement_id")
                                );

                        if (!currentVersion.equals(
                                expectedVersion)) {

                            throw new IllegalStateException(
                                    "Tồn kho đã thay đổi hoặc "
                                    + "biểu mẫu đã cũ. "
                                    + "Vui lòng tải lại trang "
                                    + "trước khi cập nhật."
                            );
                        }
                    }
                }

                // -----------------------------------------
                // 11.7. Calculate new inventory
                // -----------------------------------------
                int[] newBalance = calculate(
                        action,
                        quantity,
                        oldStock,
                        reservedQuantity,
                        oldDefective
                );

                int newStock = newBalance[0];

                int newDefective = newBalance[1];

                // -----------------------------------------
                // 11.8. Update PRODUCT_VARIANT
                // -----------------------------------------
                try (PreparedStatement ps
                        = conn.prepareStatement(updateSql)) {

                    ps.setInt(1, newStock);

                    ps.setInt(2, newDefective);

                    ps.setInt(3, variantId);

                    ps.setInt(4, oldStock);

                    ps.setInt(5, reservedQuantity);

                    ps.setInt(6, oldDefective);

                    if (ps.executeUpdate() != 1) {

                        throw new SQLException(
                                "Dữ liệu tồn kho đã thay đổi. "
                                + "Vui lòng tải lại trang."
                        );
                    }
                }

                // -----------------------------------------
                // 11.9. BR-69: Record inventory movement
                // -----------------------------------------
                InventoryMovementHelper.record(
                        conn,
                        variantId,
                        action,
                        oldStock,
                        newStock,
                        reservedQuantity,
                        reservedQuantity,
                        oldDefective,
                        newDefective,
                        note.strip(),
                        actorEmployeeId
                );

                // -----------------------------------------
                // 11.10. Record Audit Log
                // -----------------------------------------
                String description
                        = action
                        + " | Tồn kho: "
                        + oldStock
                        + " → "
                        + newStock
                        + " | Giữ chỗ: "
                        + reservedQuantity
                        + " | Hàng lỗi: "
                        + oldDefective
                        + " → "
                        + newDefective;

                recordStockAudit(
                        conn,
                        actorAccountId,
                        variantId,
                        description,
                        ipAddress
                );

                // -----------------------------------------
                // 11.11. Commit transaction
                // -----------------------------------------
                conn.commit();

                return newStock;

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

    // =====================================================
    // 12. RECORD STOCK AUDIT LOG
    // =====================================================
    private void recordStockAudit(
            Connection conn,
            int accountId,
            int variantId,
            String description,
            String ipAddress)
            throws SQLException {

        String sql
                = "INSERT INTO dbo.AUDIT_LOG "
                + "(actor_account_id, "
                + "action, "
                + "entity_type, "
                + "entity_id, "
                + "description, "
                + "ip_address) "
                + "VALUES ("
                + "?, "
                + "'UPDATE_STOCK_QUANTITY', "
                + "'PRODUCT_VARIANT', "
                + "?, ?, ?)";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            ps.setInt(2, variantId);

            ps.setNString(3, description);

            ps.setString(4, ipAddress);

            if (ps.executeUpdate() != 1) {

                throw new SQLException(
                        "Không thể ghi nhật ký cập nhật tồn kho."
                );
            }
        }
    }

    // =====================================================
    // 13. INVENTORY FILTER
    // =====================================================
    private static class Filter {

        private final String sql;

        private final String pattern;

        private Filter(
                String keyword,
                String status) {

            String normalized = keyword == null
                    ? ""
                    : keyword.trim();

            if (normalized.length() > 100) {

                normalized = normalized.substring(0, 100);
            }

            // Escape SQL LIKE special characters.
            pattern = normalized.isEmpty()
                    ? null
                    : "%"
                    + normalized
                            .replace("~", "~~")
                            .replace("%", "~%")
                            .replace("_", "~_")
                            .replace("[", "~[")
                    + "%";

            String query
                    = "FROM dbo.PRODUCT_VARIANT v "
                    + "INNER JOIN dbo.PRODUCT p "
                    + "ON p.product_id = v.product_id "
                    + "WHERE 1 = 1 ";

            // -----------------------------------------
            // Search by Product Name or SKU Code
            // -----------------------------------------
            if (pattern != null) {

                query += "AND ( "
                        + "p.product_name LIKE ? ESCAPE '~' "
                        + "OR EXISTS ( "
                        + "    SELECT 1 "
                        + "    FROM dbo.PRODUCT_SKU s "
                        + "    WHERE s.variant_id = v.variant_id "
                        + "    AND s.sku_code LIKE ? ESCAPE '~' "
                        + ") "
                        + ") ";
            }

            // -----------------------------------------
            // LOW STOCK / OUT OF STOCK
            // -----------------------------------------
            if ("LOW".equals(status)
                    || "OUT".equals(status)) {

                query += "AND v.is_active = 1 "
                        + "AND p.is_active = 1 "
                        + "AND " + AVAILABLE
                        + ("LOW".equals(status)
                        ? " BETWEEN 1 AND 5 "
                        : " = 0 ");

            } else if ("DEFECTIVE".equals(status)) {

                // -------------------------------------
                // DEFECTIVE STOCK
                // -------------------------------------
                query += "AND v.defective_quantity > 0 ";
            }

            this.sql = query;
        }

        private int bind(PreparedStatement ps)
                throws SQLException {

            if (pattern == null) {

                return 1;
            }

            ps.setNString(1, pattern);

            ps.setString(2, pattern);

            return 3;
        }
    }
}
