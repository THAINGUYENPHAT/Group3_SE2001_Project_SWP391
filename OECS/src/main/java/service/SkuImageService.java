package service;

import db.DBContext;
import model.ProductImage;

import java.sql.*;
import java.util.*;

public class SkuImageService extends DBContext {

    private static final String IMAGE_SELECT
            = "SELECT "
            + "i.image_id, "
            + "i.product_id, "
            + "s.sku_id, "
            + "i.image_url, "
            + "i.is_primary, "
            + "i.display_order, "
            + "i.alt_text, "
            + "i.created_at "
            + "FROM dbo.PRODUCT_IMAGES i "
            + "INNER JOIN dbo.PRODUCT_SKU s "
            + "ON i.variant_id = s.variant_id "
            + "INNER JOIN dbo.PRODUCT_VARIANT v "
            + "ON v.variant_id = s.variant_id "
            + "AND v.product_id = i.product_id ";

    // =========================================
    // 1. GET IMAGES BY SKU ID
    // =========================================

    public List<ProductImage> getImagesBySkuId(
            int productId,
            int skuId)
            throws SQLException {

        validateIds(productId, skuId);

        List<ProductImage> images = new ArrayList<>();

        String sql = IMAGE_SELECT
                + "WHERE i.product_id = ? "
                + "AND s.sku_id = ? "
                + "ORDER BY i.is_primary DESC, "
                + "i.display_order ASC, i.image_id ASC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);
            ps.setInt(2, skuId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    images.add(mapImage(rs));
                }
            }
        }

        return images;
    }

    // =========================================
    // 2. GET IMAGES BY PRODUCT ID
    // =========================================

    public Map<Integer, List<ProductImage>>
            getImagesByProductId(int productId)
            throws SQLException {

        if (productId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID không hợp lệ."
            );
        }

        Map<Integer, List<ProductImage>> result
                = new LinkedHashMap<>();

        String sql = IMAGE_SELECT
                + "WHERE i.product_id = ? "
                + "ORDER BY s.sku_id, "
                + "i.is_primary DESC, "
                + "i.display_order ASC, "
                + "i.image_id ASC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    int skuId = rs.getInt("sku_id");

                    ProductImage image = mapImage(rs);

                    result.computeIfAbsent(
                            skuId,
                            key -> new ArrayList<>()
                    ).add(image);
                }
            }
        }

        return result;
    }

    // =========================================
    // 3. MAP PRODUCT IMAGE
    // =========================================

    private ProductImage mapImage(ResultSet rs)
            throws SQLException {

        ProductImage image = new ProductImage(
                rs.getInt("image_id"),
                rs.getInt("product_id"),
                rs.getString("image_url")
        );

        image.setSkuId(
                rs.getInt("sku_id")
        );

        image.setPrimary(
                rs.getBoolean("is_primary")
        );

        image.setDisplayOrder(
                rs.getInt("display_order")
        );

        image.setAltText(
                rs.getString("alt_text")
        );

        image.setCreatedAt(
                rs.getTimestamp("created_at")
        );

        return image;
    }

    // =========================================
    // 4. ADD IMAGES
    // =========================================

    public int addImages(
            int productId,
            int skuId,
            List<String> imageUrls)
            throws SQLException {

        validateIds(productId, skuId);
        validateImageUrls(imageUrls);

        if (imageUrls == null || imageUrls.isEmpty()) {
            return 0;
        }

        return withVariant(
                productId,
                skuId,
                (conn, variantId) -> {

            int nextOrder = getNextDisplayOrder(
                    conn,
                    productId,
                    variantId
            );

            if ((long) nextOrder + imageUrls.size() - 1
                    > Integer.MAX_VALUE) {

                throw new IllegalArgumentException(
                        "Thứ tự ảnh vượt giới hạn."
                );
            }

            String sql
                    = "INSERT INTO dbo.PRODUCT_IMAGES "
                    + "(product_id, variant_id, image_url, "
                    + "is_primary, display_order) "
                    + "VALUES (?, ?, ?, 0, ?)";

            try (PreparedStatement ps
                    = conn.prepareStatement(sql)) {

                for (String url : imageUrls) {

                    ps.setInt(1, productId);
                    ps.setInt(2, variantId);
                    ps.setString(3, url.trim());
                    ps.setInt(4, nextOrder++);

                    ps.addBatch();
                }

                ps.executeBatch();
            }

            ensurePrimaryImage(
                    conn,
                    productId,
                    variantId
            );

            return imageUrls.size();
        });
    }

    // =========================================
    // 5. SET PRIMARY IMAGE
    // =========================================

    public boolean setPrimaryImage(
            int productId,
            int skuId,
            int imageId)
            throws SQLException {

        validateIds(productId, skuId);
        validateImageId(imageId);

        return withVariant(
                productId,
                skuId,
                (conn, variantId) -> {

            if (!imageExists(
                    conn,
                    productId,
                    variantId,
                    imageId)) {

                return false;
            }

            String clearSql
                    = "UPDATE dbo.PRODUCT_IMAGES "
                    + "SET is_primary = 0 "
                    + "WHERE product_id = ? "
                    + "AND variant_id = ? "
                    + "AND is_primary = 1";

            try (PreparedStatement ps
                    = conn.prepareStatement(clearSql)) {

                ps.setInt(1, productId);
                ps.setInt(2, variantId);

                ps.executeUpdate();
            }

            String setSql
                    = "UPDATE dbo.PRODUCT_IMAGES "
                    + "SET is_primary = 1 "
                    + "WHERE image_id = ? "
                    + "AND product_id = ? "
                    + "AND variant_id = ?";

            try (PreparedStatement ps
                    = conn.prepareStatement(setSql)) {

                ps.setInt(1, imageId);
                ps.setInt(2, productId);
                ps.setInt(3, variantId);

                if (ps.executeUpdate() != 1) {

                    throw new SQLException(
                            "Không thể đặt ảnh chính cho Variant."
                    );
                }
            }

            return true;
        });
    }

    // =========================================
    // 6. REORDER IMAGES
    // =========================================

    public boolean reorderImages(
            int productId,
            int skuId,
            List<Integer> orderedImageIds)
            throws SQLException {

        validateIds(productId, skuId);

        if (orderedImageIds == null) {

            throw new IllegalArgumentException(
                    "Danh sách ảnh không được null."
            );
        }

        Set<Integer> submitted = new HashSet<>();

        for (Integer id : orderedImageIds) {

            if (id == null
                    || id <= 0
                    || !submitted.add(id)) {

                throw new IllegalArgumentException(
                        "Danh sách ảnh chứa ID không hợp lệ "
                        + "hoặc bị trùng."
                );
            }
        }

        return withVariant(
                productId,
                skuId,
                (conn, variantId) -> {

            Set<Integer> existing = getImageIds(
                    conn,
                    productId,
                    variantId
            );

            // Danh sách gửi lên phải chứa đúng
            // toàn bộ ảnh hiện tại của Variant.

            if (!existing.equals(submitted)) {

                return false;
            }

            String sql
                    = "UPDATE dbo.PRODUCT_IMAGES "
                    + "SET display_order = ? "
                    + "WHERE image_id = ? "
                    + "AND product_id = ? "
                    + "AND variant_id = ?";

            try (PreparedStatement ps
                    = conn.prepareStatement(sql)) {

                for (int i = 0;
                        i < orderedImageIds.size(); i++) {

                    ps.setInt(1, i);
                    ps.setInt(2, orderedImageIds.get(i));
                    ps.setInt(3, productId);
                    ps.setInt(4, variantId);

                    if (ps.executeUpdate() != 1) {

                        throw new SQLException(
                                "Không thể sắp xếp ảnh Variant."
                        );
                    }
                }
            }

            return true;
        });
    }

    // =========================================
    // 7. DELETE IMAGE
    // =========================================

    public boolean deleteImage(
            int productId,
            int skuId,
            int imageId)
            throws SQLException {

        validateIds(productId, skuId);
        validateImageId(imageId);

        return withVariant(
                productId,
                skuId,
                (conn, variantId) -> {

            String sql
                    = "DELETE FROM dbo.PRODUCT_IMAGES "
                    + "WHERE image_id = ? "
                    + "AND product_id = ? "
                    + "AND variant_id = ?";

            int affected;

            try (PreparedStatement ps
                    = conn.prepareStatement(sql)) {

                ps.setInt(1, imageId);
                ps.setInt(2, productId);
                ps.setInt(3, variantId);

                affected = ps.executeUpdate();
            }

            if (affected != 1) {

                return false;
            }

            // Nếu ảnh chính bị xóa,
            // tự chọn ảnh chính mới.

            ensurePrimaryImage(
                    conn,
                    productId,
                    variantId
            );

            return true;
        });
    }

    // =========================================
    // 8. RESOLVE AND LOCK VARIANT
    // =========================================

    private int lockVariantBySku(
            Connection conn,
            int productId,
            int skuId)
            throws SQLException {

        String sql
                = "SELECT v.variant_id "
                + "FROM dbo.PRODUCT_VARIANT v "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "INNER JOIN dbo.PRODUCT_SKU s "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "ON s.variant_id = v.variant_id "
                + "WHERE v.product_id = ? "
                + "AND s.sku_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);
            ps.setInt(2, skuId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    return rs.getInt("variant_id");
                }
            }
        }

        throw new IllegalArgumentException(
                "SKU không tồn tại hoặc không thuộc sản phẩm."
        );
    }

    // =========================================
    // 9. CHECK IMAGE EXISTS
    // =========================================

    private boolean imageExists(
            Connection conn,
            int productId,
            int variantId,
            int imageId)
            throws SQLException {

        String sql
                = "SELECT 1 "
                + "FROM dbo.PRODUCT_IMAGES "
                + "WHERE image_id = ? "
                + "AND product_id = ? "
                + "AND variant_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, imageId);
            ps.setInt(2, productId);
            ps.setInt(3, variantId);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next();
            }
        }
    }

    // =========================================
    // 10. GET IMAGE IDS
    // =========================================

    private Set<Integer> getImageIds(
            Connection conn,
            int productId,
            int variantId)
            throws SQLException {

        Set<Integer> ids = new HashSet<>();

        String sql
                = "SELECT image_id "
                + "FROM dbo.PRODUCT_IMAGES "
                + "WHERE product_id = ? "
                + "AND variant_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);
            ps.setInt(2, variantId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    ids.add(rs.getInt("image_id"));
                }
            }
        }

        return ids;
    }

    // =========================================
    // 11. GET NEXT DISPLAY ORDER
    // =========================================

    private int getNextDisplayOrder(
            Connection conn,
            int productId,
            int variantId)
            throws SQLException {

        String sql
                = "SELECT MAX(display_order) AS max_order "
                + "FROM dbo.PRODUCT_IMAGES "
                + "WHERE product_id = ? "
                + "AND variant_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);
            ps.setInt(2, variantId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    int maxOrder = rs.getInt("max_order");

                    if (rs.wasNull()) {

                        return 0;
                    }

                    if (maxOrder == Integer.MAX_VALUE) {

                        throw new IllegalArgumentException(
                                "Đã đạt giới hạn thứ tự ảnh."
                        );
                    }

                    return maxOrder + 1;
                }
            }
        }

        return 0;
    }

    // =========================================
    // 12. ENSURE PRIMARY IMAGE
    // =========================================

    private void ensurePrimaryImage(
            Connection conn,
            int productId,
            int variantId)
            throws SQLException {

        String sql
                = "SELECT TOP (1) "
                + "image_id, is_primary "
                + "FROM dbo.PRODUCT_IMAGES "
                + "WHERE product_id = ? "
                + "AND variant_id = ? "
                + "ORDER BY is_primary DESC, "
                + "display_order ASC, image_id ASC";

        Integer selectedId = null;

        boolean hasPrimary = false;

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);
            ps.setInt(2, variantId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    selectedId = rs.getInt("image_id");

                    hasPrimary = rs.getBoolean("is_primary");
                }
            }
        }

        if (selectedId == null || hasPrimary) {

            return;
        }

        String updateSql
                = "UPDATE dbo.PRODUCT_IMAGES "
                + "SET is_primary = 1 "
                + "WHERE image_id = ? "
                + "AND product_id = ? "
                + "AND variant_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(updateSql)) {

            ps.setInt(1, selectedId);
            ps.setInt(2, productId);
            ps.setInt(3, variantId);

            if (ps.executeUpdate() != 1) {

                throw new SQLException(
                        "Không thể thiết lập ảnh chính Variant."
                );
            }
        }
    }

    // =========================================
    // 13. TRANSACTION HELPER
    // =========================================

    @FunctionalInterface
    private interface VariantAction<T> {

        T execute(
                Connection conn,
                int variantId)
                throws SQLException;
    }

    private <T> T withVariant(
            int productId,
            int skuId,
            VariantAction<T> action)
            throws SQLException {

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                int variantId = lockVariantBySku(
                        conn,
                        productId,
                        skuId
                );

                T result = action.execute(
                        conn,
                        variantId
                );

                conn.commit();

                return result;

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);

                throw ex;
            }
        }
    }

    // =========================================
    // 14. VALIDATE IDS
    // =========================================

    private void validateIds(
            int productId,
            int skuId) {

        if (productId <= 0 || skuId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID hoặc SKU ID không hợp lệ."
            );
        }
    }

    private void validateImageId(int imageId) {

        if (imageId <= 0) {

            throw new IllegalArgumentException(
                    "Image ID không hợp lệ."
            );
        }
    }

    // =========================================
    // 15. VALIDATE IMAGE URLS
    // =========================================

    private void validateImageUrls(
            List<String> imageUrls) {

        if (imageUrls == null) {

            return;
        }

        for (String url : imageUrls) {

            if (url == null
                    || url.trim().isEmpty()
                    || url.trim().length() > 2048) {

                throw new IllegalArgumentException(
                        "Đường dẫn ảnh Variant không hợp lệ."
                );
            }
        }
    }

    // =========================================
    // 16. ROLLBACK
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