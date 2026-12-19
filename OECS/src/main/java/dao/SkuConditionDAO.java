package dao;

import db.DBContext;
import java.sql.*;
import java.util.*;

/**
 * Tracks the condition of physical SKUs while keeping variant balances in the
 * same transaction.
 */
public final class SkuConditionDAO {

    private SkuConditionDAO() {
    }

    // Cùng điều kiện loại SKU đã gán cho đơn hàng khi hiển thị và khi lưu.
    private static String occupiedSql(String skuExpression) {
        return "SELECT 1 FROM dbo.ORDER_PRODUCT op, dbo.[ORDER] o "
                + "WHERE op.order_id=o.order_id AND op.sku_id=" + skuExpression + " "
                + "AND (o.order_status NOT IN ('CANCELLED','EXPIRED') OR (o.order_status='CANCELLED' AND o.stock_restored_at IS NULL AND op.sku_code_snapshot IS NOT NULL)) "
                + "AND NOT (o.order_status IN ('PENDING_PAYMENT','PENDING_CONFIRMATION') AND op.sku_code_snapshot IS NULL) "
                + "AND NOT " + SkuAssignmentDAO.returnedToStock("op", "o");
    }

    public static Map<String, List<String>> listEligible(int variantId) throws SQLException {
        List<String> good = new ArrayList<>();
        List<String> defective = new ArrayList<>();

        String sql = "SELECT s.sku_code, s.is_defective FROM dbo.PRODUCT_SKU s "
                + "WHERE s.variant_id=? AND s.is_active=1 "
                + "AND LTRIM(RTRIM(s.sku_code)) <> '' "
                + "AND NOT EXISTS (" + occupiedSql("s.sku_id") + ") "
                + "ORDER BY s.sku_code";

        try (Connection c = new DBContext().getConnection()) {

            if (c == null) {
                throw new SQLException("Không thể kết nối cơ sở dữ liệu.");
            }

            try (PreparedStatement ps = c.prepareStatement(sql)) {

                ps.setInt(1, variantId);

                try (ResultSet rs = ps.executeQuery()) {

                    while (rs.next()) {

                        List<String> target = rs.getBoolean("is_defective")
                                ? defective
                                : good;

                        target.add(rs.getString("sku_code"));
                    }
                }
            }
        }

        return Map.of(
                "good", good,
                "defective", defective
        );
    }

    static void markInspected(Connection c, int skuId, int variantId, boolean defective) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE dbo.PRODUCT_SKU SET is_defective=? WHERE sku_id=? AND variant_id=? AND is_active=1 AND is_defective=0")) {
            ps.setBoolean(1, defective);
            ps.setInt(2, skuId);
            ps.setInt(3, variantId);
            if (ps.executeUpdate() != 1) {
                throw new IllegalArgumentException("SKU không còn ở trạng thái có thể kiểm tra. Vui lòng tải lại.");
            }
        }
    }

    static void adjust(Connection c, int variantId, String action, int quantity, String input) throws SQLException {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn mã SKU cần điều chỉnh.");
        }

        Set<String> codes = new LinkedHashSet<>();

        for (String code : input.split("[\r\n]+")) {
            code = code.trim();
            if (!code.isEmpty() && !codes.add(code)) {
                throw new IllegalArgumentException("Mã SKU bị trùng.");
            }
        }

        if (codes.size() != quantity) {
            throw new IllegalArgumentException("Số mã SKU phải bằng số lượng điều chỉnh.");
        }

        boolean mark = "MARK_DEFECTIVE".equals(action);
        boolean restore = "RESTORE_DEFECTIVE".equals(action);
        boolean supplier = "SUPPLIER_RETURN".equals(action);

        if (!mark && !restore && !supplier) {
            throw new IllegalArgumentException("Thao tác không hợp lệ.");
        }

        String occupied = occupiedSql("?");

        for (String code : codes) {
            int skuId;

            try (PreparedStatement ps = c.prepareStatement("SELECT sku_id,is_defective FROM dbo.PRODUCT_SKU WITH (UPDLOCK,HOLDLOCK) "
                    + "WHERE variant_id=? AND sku_code=? AND is_active=1")) {
                ps.setInt(1, variantId);
                ps.setString(2, code);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next() || rs.getBoolean(2) == mark) {
                        throw new IllegalArgumentException("SKU không thuộc phiên bản hoặc sai tình trạng: " + code);
                    }

                    skuId = rs.getInt(1);
                }
            }

            try (PreparedStatement ps = c.prepareStatement(occupied)) {
                ps.setInt(1, skuId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        throw new IllegalArgumentException("SKU đang gắn với đơn hàng: " + code);
                    }
                }
            }

            try (PreparedStatement ps = c.prepareStatement("UPDATE dbo.PRODUCT_SKU SET is_defective=?,is_active=? WHERE sku_id=?")) {
                ps.setBoolean(1, mark);
                ps.setBoolean(2, !supplier);
                ps.setInt(3, skuId);

                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Không cập nhật được SKU.");
                }
            }
        }
    }
}
