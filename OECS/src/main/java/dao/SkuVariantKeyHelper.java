package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class SkuVariantKeyHelper {

    private SkuVariantKeyHelper() {
    }

    public static void refresh(
            Connection conn,
            int skuId)
            throws SQLException {

        if (conn == null || skuId <= 0) {
            throw new IllegalArgumentException(
                    "Connection hoặc SKU ID không hợp lệ.");
        }

        if (conn.getAutoCommit()) {
            throw new SQLException(
                    "Cập nhật Variant Key phải nằm trong Transaction.");
        }

        // Tìm Variant tương ứng với SKU.

        int variantId;

        String findSql =
                "SELECT variant_id "
                + "FROM dbo.PRODUCT_SKU "
                + "WHERE sku_id = ?";

        try (PreparedStatement ps =
                conn.prepareStatement(findSql)) {

            ps.setInt(1, skuId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    throw new SQLException("SKU không tồn tại.");
                }

                variantId = rs.getInt("variant_id");
            }
        }

        // Khóa Variant trước khi cập nhật.

        String lockSql =
                "SELECT variant_id "
                + "FROM dbo.PRODUCT_VARIANT "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE variant_id = ?";

        try (PreparedStatement ps =
                conn.prepareStatement(lockSql)) {

            ps.setInt(1, variantId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    throw new SQLException(
                            "Không tìm thấy Variant.");
                }
            }
        }

        // Tạo lại Variant Key từ tổ hợp thuộc tính.

        String sql =
                "UPDATE dbo.PRODUCT_VARIANT "
                + "SET variant_key = ( "
                + "SELECT HASHBYTES('SHA2_256', "
                + "COALESCE(STRING_AGG( "
                + "CAST(CONCAT(av.attribute_id, N'=', "
                + "CASE "
                + "WHEN av.text_value IS NOT NULL "
                + "THEN N'T:' + "
                + "UPPER(LTRIM(RTRIM(av.text_value))) "
                + "WHEN av.numeric_value IS NOT NULL "
                + "THEN N'N:' + "
                + "CONVERT(NVARCHAR(60), av.numeric_value) "
                + "ELSE N'B:' + "
                + "CONVERT(NVARCHAR(1), av.boolean_value) "
                + "END) AS NVARCHAR(MAX)), N'|') "
                + "WITHIN GROUP (ORDER BY av.attribute_id), N'')) "
                + "FROM dbo.VARIANT_ATTRIBUTE_VALUE av "
                + "WHERE av.variant_id = ? "
                + ") WHERE variant_id = ?";

        try (PreparedStatement ps =
                conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);
            ps.setInt(2, variantId);

            if (ps.executeUpdate() != 1) {
                throw new SQLException(
                        "Không thể cập nhật Variant Key.");
            }
        }
    }
}