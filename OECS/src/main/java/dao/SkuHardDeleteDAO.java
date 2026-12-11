package dao;

import db.DBContext;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class SkuHardDeleteDAO extends DBContext {

    // =========================================
    // 1. DELETE SKU PERMANENTLY
    // =========================================

    public String deletePermanently(
            int productId,
            int skuId)
            throws SQLException {

        if (productId <= 0 || skuId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID hoặc SKU ID không hợp lệ."
            );
        }

        try (Connection conn = getConnection()) {

            conn.setTransactionIsolation(
                    Connection.TRANSACTION_SERIALIZABLE
            );

            conn.setAutoCommit(false);

            try {

                String skuCode = null;

                int variantId = 0;

                int stockQuantity = 0;

                int reservedQuantity = 0;

                // =====================================
                // LOCK SKU AND VARIANT
                // =====================================

                String sql
                        = "SELECT "
                        + "s.sku_code, "
                        + "s.variant_id, "
                        + "v.stock_quantity, "
                        + "v.reserved_quantity "
                        + "FROM dbo.PRODUCT_SKU s "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "INNER JOIN dbo.PRODUCT_VARIANT v "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "ON s.variant_id = v.variant_id "
                        + "WHERE s.sku_id = ? "
                        + "AND v.product_id = ?";

                try (PreparedStatement ps
                        = conn.prepareStatement(sql)) {

                    ps.setInt(1, skuId);
                    ps.setInt(2, productId);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (rs.next()) {

                            skuCode
                                    = rs.getString("sku_code");

                            variantId
                                    = rs.getInt("variant_id");

                            stockQuantity
                                    = rs.getInt("stock_quantity");

                            reservedQuantity
                                    = rs.getInt("reserved_quantity");
                        }
                    }
                }

                if (skuCode == null || variantId <= 0) {

                    throw new IllegalArgumentException(
                            "Không tìm thấy SKU thuộc sản phẩm này."
                    );
                }

                // =====================================
                // CHECK ORDER REFERENCES
                // =====================================

                if (exists(
                        conn,
                        "SELECT 1 FROM dbo.ORDER_PRODUCT "
                        + "WHERE sku_id = ?",
                        skuId)) {

                    throw new IllegalArgumentException(
                            "Không thể xóa SKU đã phát sinh đơn hàng. "
                            + "Hãy sử dụng chức năng ngừng bán."
                    );
                }

                // =====================================
                // CHECK REVIEW REFERENCES
                // =====================================

                if (exists(
                        conn,
                        "SELECT 1 FROM dbo.PRODUCT_REVIEW "
                        + "WHERE sku_id = ?",
                        skuId)) {

                    throw new IllegalArgumentException(
                            "Không thể xóa SKU đã có đánh giá."
                    );
                }

                // =====================================
                // CHECK RETURN REFERENCES
                // =====================================

                if (exists(
                        conn,
                        "SELECT 1 "
                        + "FROM dbo.RETURN_REQUEST_PRODUCT "
                        + "WHERE sku_id = ?",
                        skuId)) {

                    throw new IllegalArgumentException(
                            "Không thể xóa SKU đã phát sinh "
                            + "yêu cầu trả hàng."
                    );
                }

                // =====================================
                // CHECK STOCK
                // =====================================

                if (reservedQuantity > 0) {

                    throw new IllegalArgumentException(
                            "Phiên bản đang có hàng giữ chỗ. "
                            + "Không thể xóa SKU."
                    );
                }

                if (stockQuantity > 0) {

                    throw new IllegalArgumentException(
                            "Phiên bản vẫn còn tồn kho. "
                            + "Không thể xóa vĩnh viễn SKU."
                    );
                }

                // =====================================
                // COUNT SKU OF VARIANT
                // =====================================

                int totalSkus = countSkus(
                        conn,
                        variantId
                );

                // Nếu đây là SKU cuối cùng,
                // kiểm tra giỏ hàng của Variant.

                if (totalSkus == 1
                        && exists(
                                conn,
                                "SELECT 1 FROM dbo.CART_PRODUCT "
                                + "WHERE variant_id = ?",
                                variantId)) {

                    throw new IllegalArgumentException(
                            "Phiên bản vẫn đang nằm trong "
                            + "giỏ hàng của khách hàng."
                    );
                }

                // =====================================
                // DELETE PRODUCT_SKU ONLY
                // =====================================

                String deleteSql
                        = "DELETE FROM dbo.PRODUCT_SKU "
                        + "WHERE sku_id = ? "
                        + "AND variant_id = ?";

                int deleted;

                try (PreparedStatement ps
                        = conn.prepareStatement(deleteSql)) {

                    ps.setInt(1, skuId);
                    ps.setInt(2, variantId);

                    deleted = ps.executeUpdate();
                }

                if (deleted != 1) {

                    throw new SQLException(
                            "Không thể xóa PRODUCT_SKU."
                    );
                }

                // =====================================
                // UPDATE VARIANT STATUS
                // =====================================

                int activeSkuCount = countActiveSkus(
                        conn,
                        variantId
                );

                // Nếu không còn SKU hoạt động,
                // Variant phải ngừng kinh doanh.

                if (activeSkuCount == 0) {

                    String updateSql
                            = "UPDATE dbo.PRODUCT_VARIANT "
                            + "SET is_active = 0 "
                            + "WHERE variant_id = ?";

                    try (PreparedStatement ps
                            = conn.prepareStatement(updateSql)) {

                        ps.setInt(1, variantId);

                        if (ps.executeUpdate() != 1) {

                            throw new SQLException(
                                    "Không thể ngừng bán Variant."
                            );
                        }
                    }
                }

                /*
                 * Không xóa:
                 *
                 * PRODUCT_VARIANT
                 * VARIANT_ATTRIBUTE_VALUE
                 * PRODUCT_IMAGES
                 * INVENTORY_MOVEMENT
                 *
                 * Đây là dữ liệu thuộc Variant,
                 * không còn thuộc riêng từng SKU.
                 */

                conn.commit();

                return skuCode;

            } catch (SQLException ex) {

                rollback(conn, ex);

                if (ex.getErrorCode() == 547) {

                    throw new IllegalArgumentException(
                            "SKU vẫn được dữ liệu khác tham chiếu. "
                            + "Không thể xóa vĩnh viễn.",
                            ex
                    );
                }

                throw ex;

            } catch (RuntimeException ex) {

                rollback(conn, ex);

                throw ex;
            }
        }
    }

    // =========================================
    // 2. CHECK REFERENCES
    // =========================================

    private boolean exists(
            Connection conn,
            String sql,
            int id)
            throws SQLException {

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next();
            }
        }
    }

    // =========================================
    // 3. COUNT ALL SKU
    // =========================================

    private int countSkus(
            Connection conn,
            int variantId)
            throws SQLException {

        String sql
                = "SELECT COUNT(*) "
                + "FROM dbo.PRODUCT_SKU "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE variant_id = ?";

        return count(conn, sql, variantId);
    }

    // =========================================
    // 4. COUNT ACTIVE SKU
    // =========================================

    private int countActiveSkus(
            Connection conn,
            int variantId)
            throws SQLException {

        String sql
                = "SELECT COUNT(*) "
                + "FROM dbo.PRODUCT_SKU "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE variant_id = ? "
                + "AND is_active = 1";

        return count(conn, sql, variantId);
    }

    private int count(
            Connection conn,
            String sql,
            int variantId)
            throws SQLException {

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);

            try (ResultSet rs = ps.executeQuery()) {

                rs.next();

                return rs.getInt(1);
            }
        }
    }

    // =========================================
    // 5. ROLLBACK
    // =========================================

    private void rollback(
            Connection conn,
            Throwable cause) {

        try {

            conn.rollback();

        } catch (SQLException ex) {

            cause.addSuppressed(ex);
        }
    }
}