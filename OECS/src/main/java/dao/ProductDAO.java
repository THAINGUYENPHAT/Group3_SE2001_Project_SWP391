package dao;

import db.DBContext;
import model.Attribute;
import model.Brand;
import model.Category;
import model.Product;
import model.ProductImage;
import model.ProductSpec;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import java.util.logging.Level;
import java.util.logging.Logger;

public class ProductDAO extends DBContext {

    private static final Logger LOGGER
            = Logger.getLogger(ProductDAO.class.getName());

    private static final String PRODUCT_SELECT
            = "SELECT "
            + "p.product_id, "
            + "p.category_id, "
            + "p.brand_id, "
            + "p.product_name, "
            + "p.description, "
            + "p.image_url, "
            + "p.created_at, "
            + "p.model_code, "
            + "p.is_active AS product_active, "
            + "p.updated_at, "
            + "c.category_name, "
            + "c.parent_id, "
            + "c.description AS category_description, "
            + "c.is_active AS category_active, "
            + "b.brand_name, "
            + "b.logo_url, "
            + "b.is_active AS brand_active, "
            + "(SELECT MIN(v.price) "
            + " FROM PRODUCT_VARIANT v "
            + " WHERE v.product_id = p.product_id "
            + " AND v.is_active = 1) AS min_price "
            + "FROM PRODUCT p "
            + "INNER JOIN CATEGORY c "
            + "ON p.category_id = c.category_id "
            + "INNER JOIN BRAND b "
            + "ON p.brand_id = b.brand_id ";

    private Product mapProduct(ResultSet rs)
            throws SQLException {

        Integer parentId = (Integer) rs.getObject("parent_id");

        Category category = new Category(
                rs.getInt("category_id"),
                rs.getString("category_name"),
                parentId,
                rs.getString("category_description"),
                rs.getBoolean("category_active")
        );

        Brand brand = new Brand(
                rs.getInt("brand_id"),
                rs.getString("brand_name"),
                rs.getString("logo_url"),
                rs.getBoolean("brand_active")
        );

        Product product = new Product(
                rs.getInt("product_id"),
                rs.getInt("category_id"),
                rs.getInt("brand_id"),
                rs.getString("product_name"),
                rs.getString("description"),
                rs.getTimestamp("created_at"),
                rs.getString("image_url"),
                category,
                brand
        );

        product.setModelCode(rs.getString("model_code"));
        product.setActive(rs.getBoolean("product_active"));
        product.setUpdatedAt(rs.getTimestamp("updated_at"));

        double minPrice = rs.getDouble("min_price");

        if (!rs.wasNull()) {
            product.setMinPrice(minPrice);
        }

        return product;
    }

    private Connection openReadConnection() throws SQLException {
        Connection connection = getConnection();
        if (connection == null) {
            throw new SQLException("Database connection unavailable");
        }
        return connection;
    }

    public List<Product> getList() {

        List<Product> list = new ArrayList<>();

        String sql = PRODUCT_SELECT
                + "ORDER BY p.product_id DESC";

        try (Connection conn = openReadConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapProduct(rs));
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Loi truy van danh sach san pham!",
                    ex
            );

            throw new IllegalStateException(
                    "Khong the tai danh sach san pham tu database.",
                    ex
            );
        }

        return list;
    }

    public List<Product> getActiveProducts() {

        List<Product> list = new ArrayList<>();

        String sql = PRODUCT_SELECT
                + "WHERE p.is_active = 1 "
                + "AND c.is_active = 1 "
                + "AND b.is_active = 1 "
                + "ORDER BY p.product_id DESC";

        try (Connection conn = this.getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapProduct(rs));
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Loi truy van danh sach san pham dang ban!",
                    ex
            );

            throw new IllegalStateException(
                    "Khong the tai san pham dang ban tu database.",
                    ex
            );
        }

        return list;
    }

    public Product getById(int id) {
        try {
            return readProduct(id);
        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i láº¥y Product theo ID!",
                    ex
            );
            return null;
        }
    }

    private Product readProduct(int id) throws SQLException {

        String sql = PRODUCT_SELECT
                + "WHERE p.product_id = ?";

        try (Connection conn = openReadConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapProduct(rs);
                }
            }

        }
        return null;
    }

    // UC-19.2: no public catalog filter; distinguish missing rows from SQL failures.
    public Product getStaffDetail(int productId) throws SQLException {
        Product product = readProduct(productId);
        if (product != null) {
            product.setSpecifications(readSpecs(productId));
        }
        return product;
    }

    public Map<Integer, List<ProductImage>> getStaffImages(int productId) throws SQLException {
        Map<Integer, List<ProductImage>> images = new LinkedHashMap<>();
        String sql = "SELECT image_id, variant_id, image_url, is_primary, display_order, alt_text, created_at "
                + "FROM dbo.PRODUCT_IMAGES WHERE product_id = ? "
                + "ORDER BY variant_id, is_primary DESC, display_order, image_id";
        try (Connection conn = openReadConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    // null key = shared product image. A variant ID is not a physical SKU ID.
                    Integer variantId = (Integer) rs.getObject("variant_id");
                    ProductImage image = new ProductImage(rs.getInt("image_id"), productId,
                            null, rs.getString("image_url"), rs.getBoolean("is_primary"),
                            rs.getInt("display_order"), rs.getString("alt_text"), rs.getTimestamp("created_at"));
                    images.computeIfAbsent(variantId, key -> new ArrayList<>()).add(image);
                }
            }
        }
        return images;
    }

    public int insertReturnId(Product product) {

        String sql
                = "INSERT INTO PRODUCT "
                + "(product_name, description, "
                + "category_id, brand_id, image_url, "
                + "model_code, is_active) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = this.getConnection(); PreparedStatement ps = conn.prepareStatement(
                sql,
                Statement.RETURN_GENERATED_KEYS
        )) {

            ps.setNString(1, product.getProductName());
            ps.setNString(2, product.getDescription());
            ps.setInt(3, product.getCategoryId());
            ps.setInt(4, product.getBrandId());
            ps.setString(5, product.getImageUrl());
            ps.setString(6, product.getModelCode());
            ps.setBoolean(7, product.isActive());

            if (ps.executeUpdate() > 0) {

                try (ResultSet rs = ps.getGeneratedKeys()) {

                    if (rs.next()) {
                        return rs.getInt(1);
                    }
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i thÃªm Product!",
                    ex
            );
        }

        return 0;
    }

    public int update(Product product) {

        String sql
                = "UPDATE PRODUCT SET "
                + "product_name = ?, "
                + "description = ?, "
                + "category_id = ?, "
                + "brand_id = ?, "
                + "image_url = COALESCE(?, image_url), "
                + "model_code = COALESCE(?, model_code), "
                + "updated_at = GETDATE() "
                + "WHERE product_id = ?";

        try (Connection conn = this.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setNString(1, product.getProductName());
            ps.setNString(2, product.getDescription());
            ps.setInt(3, product.getCategoryId());
            ps.setInt(4, product.getBrandId());
            ps.setString(5, product.getImageUrl());
            ps.setString(6, product.getModelCode());
            ps.setInt(7, product.getProductId());

            return ps.executeUpdate();

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i cáº­p nháº­t Product!",
                    ex
            );
            return 0;
        }
    }

    // UC-19.5, BR-28. Existing SKU and order links are protected, not grounds for deletion.
    public boolean deactivateProduct(int productId, java.sql.Timestamp expectedUpdatedAt,
            int actorAccountId, String ipAddress) throws SQLException {
        String update = "UPDATE dbo.PRODUCT SET is_active = 0, updated_at = SYSDATETIME() "
                + "WHERE product_id = ? AND is_active = 1 AND "
                + (expectedUpdatedAt == null ? "updated_at IS NULL" : "updated_at = ?");
        String audit = "INSERT INTO dbo.AUDIT_LOG "
                + "(actor_account_id, action, entity_type, entity_id, description, ip_address) "
                + "VALUES (?, 'DEACTIVATE_PRODUCT', 'PRODUCT', ?, ?, ?)";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Database connection unavailable");
            }
            conn.setAutoCommit(false);
            try {
                long[] before = countProtectedReferences(conn, productId);
                int changed;
                try (PreparedStatement ps = conn.prepareStatement(update)) {
                    ps.setInt(1, productId);
                    if (expectedUpdatedAt != null) {
                        ps.setTimestamp(2, expectedUpdatedAt);
                    }
                    changed = ps.executeUpdate();
                }
                if (changed != 1) {
                    conn.rollback();
                    return false;
                }
                if (!java.util.Arrays.equals(before, countProtectedReferences(conn, productId))) {
                    throw new SQLException("Product references changed during deactivation");
                }
                try (PreparedStatement ps = conn.prepareStatement(audit)) {
                    ps.setInt(1, actorAccountId);
                    ps.setInt(2, productId);
                    ps.setNString(3, "Ngá»«ng hoáº¡t Ä‘á»™ng sáº£n pháº©m #" + productId);
                    ps.setString(4, ipAddress);
                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Product audit was not saved");
                    }
                }
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    private long[] countProtectedReferences(Connection conn, int productId) throws SQLException {
        String sql = "SELECT COUNT_BIG(DISTINCT s.sku_id), COUNT_BIG(op.order_product_id) "
                + "FROM dbo.PRODUCT_VARIANT v WITH (HOLDLOCK) "
                + "JOIN dbo.PRODUCT_SKU s WITH (HOLDLOCK) ON s.variant_id = v.variant_id "
                + "LEFT JOIN dbo.ORDER_PRODUCT op WITH (HOLDLOCK) ON op.sku_id = s.sku_id "
                + "WHERE v.product_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Cannot verify product references");
                }
                return new long[] {rs.getLong(1), rs.getLong(2)};
            }
        }
    }

    public int delete(int productId) {

        String sql = "DELETE FROM PRODUCT WHERE product_id = ?";

        try (Connection conn = this.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            return ps.executeUpdate();

        } catch (SQLException ex) {

            LOGGER.log(Level.SEVERE, "Lá»—i xÃ³a sáº£n pháº©m!", ex);

            if (ex.getErrorCode() == 547) {
                throw new IllegalArgumentException(
                        "KhÃ´ng thá»ƒ xÃ³a sáº£n pháº©m vÃ¬ cÃ³ dá»¯ liá»‡u liÃªn quan."
                );
            }

            return 0;
        }
    }

    public int setProductActive(int productId, boolean active) {

        String sql
                = "UPDATE PRODUCT "
                + "SET is_active = ?, "
                + "updated_at = GETDATE() "
                + "WHERE product_id = ?";

        try (Connection conn = this.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setBoolean(1, active);
            ps.setInt(2, productId);

            return ps.executeUpdate();

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i cáº­p nháº­t tráº¡ng thÃ¡i Product!",
                    ex
            );

            return 0;
        }
    }

    public List<Product> searchProducts(String keyword) {

        List<Product> list = new ArrayList<>();

        String sql = PRODUCT_SELECT
                + "WHERE ("
                + "p.product_name LIKE ? "
                + "OR p.model_code LIKE ? "
                + "OR c.category_name LIKE ? "
                + "OR b.brand_name LIKE ?"
                + ") "
                + "ORDER BY p.product_id DESC";

        String searchPattern
                = "%" + (keyword == null ? "" : keyword.trim()) + "%";

        try (Connection conn = openReadConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setNString(1, searchPattern);
            ps.setNString(2, searchPattern);
            ps.setNString(3, searchPattern);
            ps.setNString(4, searchPattern);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    list.add(mapProduct(rs));
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i tÃ¬m kiáº¿m Product!",
                    ex
            );
            throw new IllegalStateException("KhÃ´ng thá»ƒ tÃ¬m kiáº¿m sáº£n pháº©m.", ex);
        }

        return list;
    }

    public boolean checkProductNameExists(String productName) {

        String sql
                = "SELECT 1 FROM PRODUCT "
                + "WHERE product_name = ?";

        try (Connection conn = this.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setNString(1, productName);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i kiá»ƒm tra trÃ¹ng tÃªn Product!",
                    ex
            );
        }

        return false;
    }

    public boolean checkProductNameExistsForUpdate(
            String productName,
            int excludeProductId) {

        String sql
                = "SELECT 1 FROM PRODUCT "
                + "WHERE product_name = ? "
                + "AND product_id <> ?";

        try (Connection conn = this.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setNString(1, productName);
            ps.setInt(2, excludeProductId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i kiá»ƒm tra trÃ¹ng tÃªn khi Edit!",
                    ex
            );
        }

        return false;
    }

    public void insertGalleryImages(
            int productId,
            List<String> imageUrls) {

        if (imageUrls == null || imageUrls.isEmpty()) {
            return;
        }

        String sql
                = "INSERT INTO PRODUCT_IMAGES "
                + "(product_id, variant_id, image_url, "
                + "is_primary, display_order) "
                + "SELECT ?, NULL, ?, 0, ? "
                + "WHERE NOT EXISTS ("
                + "SELECT 1 FROM PRODUCT_IMAGES "
                + "WHERE product_id = ? "
                + "AND variant_id IS NULL "
                + "AND image_url = ?"
                + ")";

        try (Connection conn = this.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            int order = 0;

            for (String url : imageUrls) {

                if (url == null || url.trim().isEmpty()) {
                    continue;
                }

                String cleanUrl = url.trim();

                ps.setInt(1, productId);
                ps.setString(2, cleanUrl);
                ps.setInt(3, order++);
                ps.setInt(4, productId);
                ps.setString(5, cleanUrl);

                ps.addBatch();
            }

            ps.executeBatch();

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i lÆ°u áº£nh Gallery!",
                    ex
            );
        }
    }

    public List<ProductImage> getProductImages(int productId) {

        List<ProductImage> list = new ArrayList<>();

        String sql
                = "SELECT image_id, product_id, "
                + "image_url, is_primary, display_order, "
                + "alt_text, created_at "
                + "FROM PRODUCT_IMAGES "
                + "WHERE product_id = ? "
                + "AND variant_id IS NULL "
                + "ORDER BY is_primary DESC, "
                + "display_order ASC, image_id ASC";

        try (Connection conn = this.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    ProductImage image = new ProductImage(
                            rs.getInt("image_id"),
                            rs.getInt("product_id"),
                            null,
                            rs.getString("image_url"),
                            rs.getBoolean("is_primary"),
                            rs.getInt("display_order"),
                            rs.getString("alt_text"),
                            rs.getTimestamp("created_at")
                    );

                    list.add(image);
                }
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i láº¥y áº£nh Product!",
                    ex
            );
        }

        return list;
    }

    public void deleteGalleryImageById(int imageId) {

        String sql
                = "DELETE FROM PRODUCT_IMAGES "
                + "WHERE image_id = ? "
                + "AND variant_id IS NULL";

        try (Connection conn = this.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, imageId);

            ps.executeUpdate();

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i xÃ³a áº£nh Gallery!",
                    ex
            );
        }
    }

    public List<Attribute> getAllAttributes() {

        List<Attribute> list = new ArrayList<>();

        String sql
                = "SELECT attribute_id, attribute_name, "
                + "data_type, unit, is_active "
                + "FROM ATTRIBUTE "
                + "ORDER BY attribute_id";

        try (Connection conn = this.getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                Attribute attribute = new Attribute(
                        rs.getInt("attribute_id"),
                        rs.getString("attribute_name"),
                        rs.getString("data_type"),
                        rs.getString("unit"),
                        rs.getBoolean("is_active")
                );

                list.add(attribute);
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i láº¥y danh sÃ¡ch Attribute!",
                    ex
            );
        }

        return list;
    }

    public void saveProductSpecs(
            int productId,
            String[] attributeIds,
            String[] specValues) {

        Map<Integer, String> uniqueSpecs
                = new LinkedHashMap<>();

        if (attributeIds != null && specValues != null) {

            int len = Math.min(
                    attributeIds.length,
                    specValues.length
            );

            for (int i = 0; i < len; i++) {

                String attributeId = attributeIds[i];
                String value = specValues[i];

                if (attributeId == null
                        || attributeId.trim().isEmpty()
                        || value == null
                        || value.trim().isEmpty()) {
                    continue;
                }

                try {
                    int id = Integer.parseInt(
                            attributeId.trim()
                    );

                    if (id > 0) {
                        uniqueSpecs.put(id, value.trim());
                    }

                } catch (NumberFormatException ex) {
                    LOGGER.log(
                            Level.WARNING,
                            "Attribute ID khÃ´ng há»£p lá»‡: "
                            + attributeId,
                            ex
                    );
                }
            }
        }

        String sqlDelete
                = "DELETE FROM PRODUCT_SPECIFICATION "
                + "WHERE product_id = ?";

        String sqlInsert
                = "INSERT INTO PRODUCT_SPECIFICATION "
                + "(product_id, attribute_id, value) "
                + "VALUES (?, ?, ?)";

        try (Connection conn = this.getConnection()) {

            boolean originalAutoCommit
                    = conn.getAutoCommit();

            try {
                conn.setAutoCommit(false);

                try (PreparedStatement psDel
                        = conn.prepareStatement(sqlDelete)) {

                    psDel.setInt(1, productId);
                    psDel.executeUpdate();
                }

                if (!uniqueSpecs.isEmpty()) {

                    try (PreparedStatement psIns
                            = conn.prepareStatement(sqlInsert)) {

                        for (Map.Entry<Integer, String> entry
                                : uniqueSpecs.entrySet()) {

                            psIns.setInt(1, productId);
                            psIns.setInt(2, entry.getKey());
                            psIns.setNString(3, entry.getValue());

                            psIns.addBatch();
                        }

                        psIns.executeBatch();
                    }
                }

                conn.commit();

            } catch (SQLException ex) {

                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }

                LOGGER.log(
                        Level.SEVERE,
                        "Lá»—i lÆ°u thÃ´ng sá»‘ ká»¹ thuáº­t!",
                        ex
                );

            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ex) {
                    LOGGER.log(
                            Level.WARNING,
                            "KhÃ´ng khÃ´i phá»¥c Ä‘Æ°á»£c autoCommit!",
                            ex
                    );
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i káº¿t ná»‘i khi lÆ°u thÃ´ng sá»‘!",
                    ex
            );
        }
    }

    public List<ProductSpec> getProductSpecsForAdmin(
            int productId) {
        try {
            return readSpecs(productId);
        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Lá»—i láº¥y thÃ´ng sá»‘ Product!",
                    ex
            );
            return new ArrayList<>();
        }
    }

    private List<ProductSpec> readSpecs(int productId) throws SQLException {

        List<ProductSpec> list = new ArrayList<>();

        String sql
                = "SELECT "
                + "ps.product_id, "
                + "ps.attribute_id, "
                + "ps.value, "
                + "ps.numeric_value, "
                + "ps.boolean_value, "
                + "a.attribute_name, "
                + "a.unit, "
                + "ca.group_name, "
                + "ca.display_order "
                + "FROM PRODUCT_SPECIFICATION ps "
                + "INNER JOIN PRODUCT p "
                + "ON p.product_id = ps.product_id "
                + "INNER JOIN ATTRIBUTE a "
                + "ON a.attribute_id = ps.attribute_id "
                + "LEFT JOIN CATEGORY_ATTRIBUTE ca "
                + "ON ca.category_id = p.category_id "
                + "AND ca.attribute_id = ps.attribute_id "
                + "WHERE ps.product_id = ? "
                + "ORDER BY ca.display_order, "
                + "ps.attribute_id";

        try (Connection conn = openReadConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    ProductSpec spec = new ProductSpec();

                    spec.setProductId(
                            rs.getInt("product_id")
                    );

                    spec.setAttributeId(
                            rs.getInt("attribute_id")
                    );

                    spec.setAttributeName(
                            rs.getString("attribute_name")
                    );

                    spec.setValue(
                            rs.getString("value")
                    );

                    spec.setNumericValue(
                            rs.getBigDecimal("numeric_value")
                    );

                    Object booleanObject
                            = rs.getObject("boolean_value");

                    spec.setBooleanValue(
                            booleanObject == null
                                    ? null
                                    : rs.getBoolean("boolean_value")
                    );

                    spec.setGroupName(
                            rs.getString("group_name")
                    );

                    spec.setUnit(
                            rs.getString("unit")
                    );

                    spec.setDisplayOrder(
                            rs.getInt("display_order")
                    );

                    list.add(spec);
                }
            }

        }
        return list;
    }


}
