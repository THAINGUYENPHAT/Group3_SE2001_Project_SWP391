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
            + "p.is_archived AS product_archived, "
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
            + "FROM PRODUCT p, CATEGORY c, BRAND b "
            + "WHERE p.category_id = c.category_id "
            + "AND p.brand_id = b.brand_id ";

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

        product.setModelCode(
                rs.getString("model_code")
        );

        product.setActive(
                rs.getBoolean("product_active")
        );

        product.setArchived(
                rs.getBoolean("product_archived")
        );

        product.setUpdatedAt(
                rs.getTimestamp("updated_at")
        );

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

    /**
     * Home recommendations prioritize available products by completed units sold.
     * Review count and product ID provide stable tie breakers.
     */
    public List<Product> getFeaturedProducts() {
        String stock = "EXISTS (SELECT 1 FROM dbo.PRODUCT_VARIANT fv, dbo.PRODUCT_SKU fs "
                + "WHERE fv.product_id = p.product_id AND fs.variant_id = fv.variant_id "
                + "AND fv.is_active = 1 AND fs.is_active = 1 "
                + "AND fv.stock_quantity > fv.defective_quantity)";
        String sales = "(SELECT COALESCE(SUM(CAST(op.quantity AS BIGINT)), 0) "
                + "FROM dbo.ORDER_PRODUCT op, dbo.[ORDER] o, dbo.PRODUCT_SKU s, dbo.PRODUCT_VARIANT v "
                + "WHERE op.order_id = o.order_id AND op.sku_id = s.sku_id "
                + "AND s.variant_id = v.variant_id AND v.product_id = p.product_id "
                + "AND o.order_status = 'COMPLETED' AND o.payment_status = 'PAID')";
        String reviews = "FROM dbo.PRODUCT_REVIEW r, dbo.PRODUCT_SKU s, dbo.PRODUCT_VARIANT v "
                + "WHERE r.sku_id = s.sku_id AND s.variant_id = v.variant_id "
                + "AND v.product_id = p.product_id AND r.is_hidden = 0";
        String sql = "SELECT TOP (8) " + sales + " AS sold_quantity, "
                + "(SELECT COUNT(*) " + reviews + ") AS review_count, "
                + "(SELECT AVG(CAST(r.rating AS DECIMAL(10,2))) " + reviews + ") AS average_rating, "
                + PRODUCT_SELECT.substring("SELECT ".length())
                + "AND p.is_active = 1 AND p.is_archived = 0 "
                + "AND c.is_active = 1 AND b.is_active = 1 AND " + stock + " "
                + "ORDER BY sold_quantity DESC, review_count DESC, p.product_id DESC";
        List<Product> products = new ArrayList<>();
        try (Connection conn = openReadConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Product product = mapProduct(rs);
                product.setSoldQuantity(rs.getLong("sold_quantity"));
                product.setReviewCount(rs.getInt("review_count"));
                product.setAverageRating(rs.getDouble("average_rating"));
                products.add(product);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Khong the tai san pham noi bat.", ex);
        }
        return products;
    }

    public List<Product> getActiveProducts() {

        List<Product> list = new ArrayList<>();

        String sql = PRODUCT_SELECT
                + "AND p.is_archived = 0 "
                + "AND c.is_active = 1 "
                + "AND b.is_active = 1 "
                + "ORDER BY p.is_active DESC, p.product_id DESC";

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
                    "Lỗi lấy Product theo ID!",
                    ex
            );
            return null;
        }
    }

    private Product readProduct(int id) throws SQLException {

        String sql = PRODUCT_SELECT
                + "AND p.product_id = ?";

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
                    "Lỗi thêm Product!",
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
                    "Lỗi cập nhật Product!",
                    ex
            );
            return 0;
        }
    }

    // UC-19.5 / BR-28 / BR-42. Delete is a reversible soft delete.
    public enum StatusAction {
        DISCONTINUE("discontinue", false, false, "DEACTIVATE_PRODUCT"),
        DELETE("delete", false, true, "DELETE_PRODUCT"),
        RESTORE("restore", false, false, "RESTORE_PRODUCT"),
        REACTIVATE("reactivate", true, false, "REACTIVATE_PRODUCT");

        public final String key;
        private final boolean active, archived;
        private final String audit;

        StatusAction(String key, boolean active, boolean archived, String audit) {
            this.key = key;
            this.active = active;
            this.archived = archived;
            this.audit = audit;
        }

        public static StatusAction parse(String key) {
            for (StatusAction action : values()) {
                if (action.key.equals(key)) {
                    return action;
                }
            }
            return null;
        }

        public boolean accepts(boolean active, boolean archived) {
            if (active && archived) {
                return false;
            }
            if (this == DISCONTINUE) {
                return active;
            } else if (this == DELETE) {
                return !archived;
            } else if (this == RESTORE) {
                return archived;
            } else if (this == REACTIVATE) {
                return !active && !archived;
            } else {
                return false;
            }
        }
    }

    public Product getStatusTarget(int productId) throws SQLException {
        return readProduct(productId);
    }

    public boolean deactivateProduct(int id, java.sql.Timestamp version, int actor, String ip)
            throws SQLException {
        return changeStatus(id, version, actor, ip, StatusAction.DISCONTINUE);
    }

    public boolean archiveProduct(int id, java.sql.Timestamp version, int actor, String ip)
            throws SQLException {
        return deleteProduct(id, version, actor, ip);
    }

    public boolean deleteProduct(int id, java.sql.Timestamp version, int actor, String ip)
            throws SQLException {
        return changeStatus(id, version, actor, ip, StatusAction.DELETE);
    }

    public boolean restoreProduct(int id, java.sql.Timestamp version, int actor, String ip)
            throws SQLException {
        return changeStatus(id, version, actor, ip, StatusAction.RESTORE);
    }

    public boolean reactivateProduct(int id, java.sql.Timestamp version, int actor, String ip)
            throws SQLException {
        return changeStatus(id, version, actor, ip, StatusAction.REACTIVATE);
    }

    private void requireStatusAdmin(Connection conn, int accountId) throws SQLException {
        String sql = "SELECT 1 "
                + "FROM dbo.IDENTITY_DIRECTORY a WITH (HOLDLOCK), "
                + "dbo.EMPLOYEE e WITH (HOLDLOCK), "
                + "dbo.[ROLE] r WITH (HOLDLOCK) "
                + "WHERE e.account_id = a.account_id "
                + "AND r.role_id = e.role_id "
                + "AND a.account_id=? AND a.account_type='EMPLOYEE' "
                + "AND a.is_active=1 AND a.deleted_at IS NULL "
                + "AND (a.locked_until IS NULL OR a.locked_until<=SYSDATETIME()) "
                + "AND r.role_name='ADMIN'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SecurityException("Chỉ Admin được thay đổi trạng thái sản phẩm.");
                }
            }
        }
    }

    private boolean changeStatus(int id, java.sql.Timestamp expected, int actor, String ip,
            StatusAction action) throws SQLException {
        if (id <= 0 || actor <= 0 || action == null) {
            return false;
        }
        String lock = "SELECT is_active, is_archived, updated_at FROM dbo.PRODUCT "
                + "WITH (UPDLOCK,HOLDLOCK) WHERE product_id=?";
        String update = "UPDATE dbo.PRODUCT SET is_active=?, is_archived=?, "
                + "updated_at=CASE WHEN updated_at>=SYSDATETIME() "
                + "THEN DATEADD(NANOSECOND,100,updated_at) ELSE SYSDATETIME() END "
                + "WHERE product_id=? AND is_active=? AND is_archived=?";
        String audit = "INSERT INTO dbo.AUDIT_LOG "
                + "(actor_account_id,action,entity_type,entity_id,description,ip_address) "
                + "VALUES (?,?,'PRODUCT',?,?,?)";
        try (Connection conn = openReadConnection()) {
            conn.setAutoCommit(false);
            try {
                requireStatusAdmin(conn, actor);
                boolean active, archived;
                java.sql.Timestamp actual;
                try (PreparedStatement ps = conn.prepareStatement(lock)) {
                    ps.setInt(1, id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                        active = rs.getBoolean("is_active");
                        archived = rs.getBoolean("is_archived");
                        actual = rs.getTimestamp("updated_at");
                    }
                }
                if (!java.util.Objects.equals(actual, expected) || !action.accepts(active, archived)) {
                    conn.rollback();
                    return false;
                }
                long[] before = countProtectedReferences(conn, id);
                try (PreparedStatement ps = conn.prepareStatement(update)) {
                    ps.setBoolean(1, action.active);
                    ps.setBoolean(2, action.archived);
                    ps.setInt(3, id);
                    ps.setBoolean(4, active);
                    ps.setBoolean(5, archived);
                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Không thể cập nhật sản phẩm.");
                    }
                }
                if (!java.util.Arrays.equals(before, countProtectedReferences(conn, id))) {
                    throw new java.sql.SQLIntegrityConstraintViolationException(
                            "Tham chiếu SKU hoặc đơn hàng đã thay đổi.");
                }
                try (PreparedStatement ps = conn.prepareStatement(audit)) {
                    ps.setInt(1, actor);
                    ps.setString(2, action.audit);
                    ps.setInt(3, id);
                    ps.setNString(4, "Sản phẩm #" + id + " | active " + active + " → " + action.active
                            + " | archived " + archived + " → " + action.archived
                            + " | SKU " + before[0] + " | Dòng đơn hàng " + before[1]);
                    ps.setString(5, ip);
                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Không thể ghi nhật ký sản phẩm.");
                    }
                }
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollback) {
                    ex.addSuppressed(rollback);
                }
                throw ex;
            }
        }
    }

    private long[] countProtectedReferences(Connection conn, int productId) throws SQLException {
        String sql = "SELECT COUNT_BIG(DISTINCT s.sku_id), COUNT_BIG(op.order_product_id) "
                + "FROM dbo.PRODUCT_VARIANT v WITH (HOLDLOCK), "
                + "dbo.PRODUCT_SKU s WITH (HOLDLOCK) "
                + "OUTER APPLY ( "
                + "    SELECT opRef.order_product_id FROM dbo.ORDER_PRODUCT opRef WITH (HOLDLOCK) "
                + "    WHERE opRef.sku_id = s.sku_id "
                + ") op "
                + "WHERE s.variant_id = v.variant_id "
                + "AND v.product_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Cannot verify product references");
                }
                return new long[]{rs.getLong(1), rs.getLong(2)};
            }
        }
    }

    public List<Product> searchProducts(String keyword) {

        List<Product> list = new ArrayList<>();

        String sql = PRODUCT_SELECT
                + "AND ("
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
                    "Lỗi tìm kiếm Product!",
                    ex
            );
            throw new IllegalStateException("Không thể tìm kiếm sản phẩm.", ex);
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
                    "Lỗi kiểm tra trùng tên Product!",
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
                    "Lỗi kiểm tra trùng tên khi Edit!",
                    ex
            );
        }

        return false;
    }

    public void insertGalleryImages(
            int productId,
            List<String> imageUrls) {

        if (imageUrls != null && !imageUrls.isEmpty()) {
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

                    if (url != null && !url.trim().isEmpty()) {
                        String cleanUrl = url.trim();

                        ps.setInt(1, productId);
                        ps.setString(2, cleanUrl);
                        ps.setInt(3, order++);
                        ps.setInt(4, productId);
                        ps.setString(5, cleanUrl);

                        ps.addBatch();
                    }
                }

                ps.executeBatch();

            } catch (SQLException ex) {

                LOGGER.log(
                        Level.SEVERE,
                        "Lỗi lưu ảnh Gallery!",
                        ex
                );
            }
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
                    "Lỗi lấy ảnh Product!",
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
                    "Lỗi xóa ảnh Gallery!",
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
                    "Lỗi lấy danh sách Attribute!",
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

                if (attributeId != null
                        && !attributeId.trim().isEmpty()
                        && value != null
                        && !value.trim().isEmpty()) {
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
                                "Attribute ID không hợp lệ: "
                                + attributeId,
                                ex
                        );
                    }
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
                        "Lỗi lưu thông số kỹ thuật!",
                        ex
                );

            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ex) {
                    LOGGER.log(
                            Level.WARNING,
                            "Không khôi phục được autoCommit!",
                            ex
                    );
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi kết nối khi lưu thông số!",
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
                    "Lỗi lấy thông số Product!",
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
                + "FROM ATTRIBUTE a, ( "
                + "    SELECT src.product_id, src.attribute_id, src.value, src.numeric_value, src.boolean_value, p.category_id "
                + "    FROM PRODUCT_SPECIFICATION src, dbo.PRODUCT p "
                + "    WHERE p.product_id = src.product_id "
                + ") ps "
                + "OUTER APPLY ( "
                + "    SELECT cfg.group_name, cfg.display_order "
                + "    FROM CATEGORY_ATTRIBUTE cfg "
                + "    WHERE cfg.category_id = ps.category_id "
                + "    AND cfg.attribute_id = ps.attribute_id "
                + ") ca "
                + "WHERE a.attribute_id = ps.attribute_id "
                + "AND ps.product_id = ? "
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
