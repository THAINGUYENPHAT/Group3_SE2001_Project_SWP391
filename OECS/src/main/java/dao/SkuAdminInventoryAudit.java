package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class SkuAdminInventoryAudit {

    private SkuAdminInventoryAudit() {
    }

    // 1. Khóa và lấy tồn kho hiện tại.

    public static int lockCurrentStock(
            Connection conn,
            int productId,
            int skuId)
            throws SQLException {

        if (conn == null || productId <= 0 || skuId <= 0) {

            throw new IllegalArgumentException(
                    "Thông tin sản phẩm không hợp lệ.");
        }

        if (conn.getAutoCommit()) {

            throw new SQLException(
                    "Thao tác kho phải nằm trong Transaction.");
        }

        String sql =
                "SELECT v.stock_quantity "
                + "FROM dbo.PRODUCT_VARIANT v "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "INNER JOIN dbo.PRODUCT_SKU s "
                + "ON s.variant_id = v.variant_id "
                + "WHERE v.product_id = ? "
                + "AND s.sku_id = ?";

        try (PreparedStatement ps =
                conn.prepareStatement(sql)) {

            ps.setInt(1, productId);
            ps.setInt(2, skuId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    throw new SQLException(
                            "SKU không tồn tại hoặc "
                            + "không thuộc sản phẩm.");
                }

                return rs.getInt("stock_quantity");
            }
        }
    }

    // 2. Tìm Variant từ SKU.

    private static int findVariantId(
            Connection conn,
            int skuId)
            throws SQLException {

        String sql =
                "SELECT variant_id "
                + "FROM dbo.PRODUCT_SKU "
                + "WHERE sku_id = ?";

        try (PreparedStatement ps =
                conn.prepareStatement(sql)) {

            ps.setInt(1, skuId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    throw new SQLException(
                            "Không tìm thấy SKU.");
                }

                return rs.getInt("variant_id");
            }
        }
    }

    // 3. Ghi lịch sử khởi tạo tồn kho.

    public static void recordOpening(
            Connection conn,
            int skuId,
            int quantity)
            throws SQLException {

        if (quantity < 0) {

            throw new IllegalArgumentException(
                    "Tồn kho khởi tạo không được âm.");
        }

        int variantId = findVariantId(conn, skuId);

        InventoryMovementHelper.record(
                conn,
                variantId,
                "OPENING",
                0,
                quantity,
                "Khởi tạo tồn kho Variant",
                null
        );
    }

    // 4. Ghi lịch sử điều chỉnh tồn kho.

    public static void recordAdminCorrection(
            Connection conn,
            int skuId,
            int before,
            int after)
            throws SQLException {

        if (before == after) {
            return;
        }

        if (before < 0 || after < 0) {

            throw new IllegalArgumentException(
                    "Tồn kho không hợp lệ.");
        }

        int variantId = findVariantId(conn, skuId);

        InventoryMovementHelper.record(
                conn,
                variantId,
                "SET",
                before,
                after,
                "Điều chỉnh tồn kho Variant từ quản lý SKU",
                null
        );
    }
}