package service;

import db.DBContext;
import dao.BrandDAO;
import dao.AuditLogDAO;
import model.AuditLog;
import model.Brand;
import model.Employee;
import model.Product;
import model.ProductSpec;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import java.util.logging.Level;
import java.util.logging.Logger;

public class ProductCatalogService extends DBContext {

    private static final Logger LOGGER
            = Logger.getLogger(
                    ProductCatalogService.class.getName()
            );

    /**
     * UC-17.2, UC-17.3 and UC-17.4 (BR-02, BR-39) require an active Admin. Commit the brand
     * change and its audit record together, blocking deactivation of referenced brands.
     */
    public String saveBrand(Brand brand, boolean delete, Employee actor, String ip) throws SQLException {
        if (actor == null || !actor.isActive() || !actor.isAdmin()) {
            throw new IllegalArgumentException("Chỉ Admin được thay đổi thương hiệu.");
        }
        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không kết nối được database.");
            }
            conn.setAutoCommit(false);
            try {
                int id = brand.getBrandId();
                String action;
                if (delete) {
                    Brand current = BrandDAO.findBrand(conn, id, true);
                    if (current == null || !current.isActive()
                            || !current.getBrandName().equals(brand.getBrandName())
                            || !java.util.Objects.toString(current.getLogoUrl(), "").equals(brand.getLogoUrl())) {
                        conn.rollback();
                        return "changed";
                    }
                    if (!BrandDAO.delete(conn, id)) {
                        conn.rollback();
                        return "hasProducts";
                    }
                    action = "DELETE_BRAND";
                } else if (BrandDAO.isNameExists(conn, brand.getBrandName(), id)) {
                    conn.rollback();
                    return "duplicate";
                } else if (id == 0) {
                    id = BrandDAO.insert(conn, brand);
                    action = "CREATE_BRAND";
                } else {
                    if (!BrandDAO.edit(conn, brand)) {
                        boolean blocked = !brand.isActive() && BrandDAO.findBrand(conn, id, true) != null;
                        conn.rollback();
                        return blocked ? "hasProducts" : "notFound";
                    }
                    action = "UPDATE_BRAND";
                }

                String identifier = actor.getEmail() == null || actor.getEmail().isBlank()
                        ? actor.getUsername() : actor.getEmail();
                String details = action + " - " + brand.getBrandName();
                if ("UPDATE_BRAND".equals(action)) {
                    details += " (is_active=" + brand.isActive() + ")";
                }
                AuditLog event = new AuditLog(actor.getAccountId(), identifier, action, "BRAND",
                        (long) id, details, ip);
                if (!AuditLogDAO.insert(conn, event)) {
                    throw new SQLException("Không thể ghi nhật ký thương hiệu.");
                }
                conn.commit();
                if (brand.getBrandId() == 0) {
                    brand.setBrandId(id);
                }
                return "success";
            } catch (SQLException | RuntimeException ex) {
                rollback(conn, ex);
                throw ex;
            }
        }
    }

    public int createProduct(
            Product product,
            List<ProductSpec> specifications,
            List<String> galleryUrls,
            int actorAccountId,
            String ipAddress)
            throws SQLException {

        validateProduct(product);
        if (product.getImageUrl() == null || product.getImageUrl().isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn ảnh đại diện.");
        }
        validateGalleryUrls(galleryUrls);

        try (Connection conn = getConnection()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối cơ sở dữ liệu.");
            }
            boolean oldAutoCommit = conn.getAutoCommit();

            try {
                conn.setAutoCommit(false);
                requireUniqueName(conn, product.getProductName(), null);

                validateReferences(
                        conn,
                        product,
                        null
                );

                List<ValidatedSpec> validatedSpecs
                        = validateSpecifications(
                                conn,
                                product.getCategoryId(),
                                specifications
                        );

                int productId
                        = insertProduct(conn, product);

                insertSpecifications(
                        conn,
                        productId,
                        validatedSpecs
                );

                insertGalleryImages(
                        conn,
                        productId,
                        galleryUrls
                );

                auditProduct(conn, actorAccountId, productId, "CREATE_PRODUCT", ipAddress);
                conn.commit();

                product.setProductId(productId);

                return productId;

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);
                throw ex;

            } finally {

                restoreAutoCommit(
                        conn,
                        oldAutoCommit
                );
            }
        }
    }

    public boolean updateProduct(
            Product product,
            List<ProductSpec> specifications,
            List<String> newGalleryUrls,
            List<Integer> deleteImageIds,
            String expectedVersion,
            int actorAccountId,
            String ipAddress)
            throws SQLException {

        validateProduct(product);
        validateGalleryUrls(newGalleryUrls);
        validateDeleteImageIds(deleteImageIds);

        if (product.getProductId() <= 0) {

            throw new IllegalArgumentException(
                    "Product ID không hợp lệ."
            );
        }

        try (Connection conn = getConnection()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối cơ sở dữ liệu.");
            }
            boolean oldAutoCommit = conn.getAutoCommit();

            try {
                conn.setAutoCommit(false);
                requireUniqueName(conn, product.getProductName(), product.getProductId());

                ProductIdentity existing
                        = lockProduct(
                                conn,
                                product.getProductId()
                        );

                if (existing == null || !editVersion(product.getProductId(), existing.updatedAt)
                        .equals(expectedVersion)) {
                    conn.rollback();
                    return false;
                }

                if (existing.categoryId
                        != product.getCategoryId()) {

                    throw new IllegalArgumentException(
                            "Không thể đổi danh mục trực tiếp. "
                            + "Cần thực hiện quy trình chuyển "
                            + "danh mục riêng."
                    );
                }

                validateReferences(
                        conn,
                        product,
                        existing
                );

                List<ValidatedSpec> validatedSpecs
                        = validateSpecifications(
                                conn,
                                product.getCategoryId(),
                                specifications
                        );

                validateExistingSpecifications(
                        conn,
                        product.getProductId(),
                        specifications
                );

                int affected
                        = updateProductRow(conn, product);

                if (affected != 1) {

                    throw new SQLException(
                            "Không thể cập nhật PRODUCT."
                    );
                }

                deleteAllSpecifications(
                        conn,
                        product.getProductId()
                );

                insertSpecifications(
                        conn,
                        product.getProductId(),
                        validatedSpecs
                );

                deleteGalleryImages(
                        conn,
                        product.getProductId(),
                        deleteImageIds
                );

                insertGalleryImages(
                        conn,
                        product.getProductId(),
                        newGalleryUrls
                );

                auditProduct(conn, actorAccountId, product.getProductId(), "UPDATE_PRODUCT", ipAddress);
                conn.commit();

                return true;

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);
                throw ex;

            } finally {

                restoreAutoCommit(
                        conn,
                        oldAutoCommit
                );
            }
        }
    }

    // SQL Server DATETIME2 may be NULL until the first edit.
    public static String editVersion(int productId, java.sql.Timestamp updatedAt) {
        return productId + ":" + (updatedAt == null ? "initial" : updatedAt.toString());
    }

    private void requireUniqueName(Connection conn, String name, Integer excludedId)
            throws SQLException {
        // Keep the key range locked until commit, including when no matching row exists.
        String sql = "SELECT TOP (1) product_id FROM dbo.PRODUCT WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE product_name = ?" + (excludedId == null ? "" : " AND product_id <> ?");
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, name.trim());
            if (excludedId != null) {
                ps.setInt(2, excludedId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    throw new IllegalArgumentException("Tên sản phẩm đã tồn tại.");
                }
            }
        }
    }

    private void auditProduct(Connection conn, int actorAccountId, int productId,
            String action, String ipAddress) throws SQLException {
        String sql = "INSERT INTO dbo.AUDIT_LOG "
                + "(actor_account_id, action, entity_type, entity_id, description, ip_address) "
                + "VALUES (?, ?, 'PRODUCT', ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, actorAccountId);
            ps.setString(2, action);
            ps.setInt(3, productId);
            ps.setNString(4, ("CREATE_PRODUCT".equals(action) ? "Thêm" : "Cập nhật")
                    + " sản phẩm #" + productId);
            ps.setString(5, ipAddress);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("Không thể ghi nhật ký sản phẩm.");
            }
        }
    }

    private int insertProduct(
            Connection conn,
            Product product)
            throws SQLException {

        String sql
                = "INSERT INTO PRODUCT "
                + "(category_id, brand_id, "
                + "product_name, model_code, "
                + "description, image_url, is_active) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps
                = conn.prepareStatement(
                        sql,
                        Statement.RETURN_GENERATED_KEYS
                )) {

                    ps.setInt(1, product.getCategoryId());
                    ps.setInt(2, product.getBrandId());

                    ps.setNString(
                            3,
                            product.getProductName().trim()
                    );

                    setNullableString(
                            ps,
                            4,
                            product.getModelCode(),
                            Types.VARCHAR
                    );

                    setNullableString(
                            ps,
                            5,
                            product.getDescription(),
                            Types.NVARCHAR
                    );

                    setNullableString(
                            ps,
                            6,
                            product.getImageUrl(),
                            Types.VARCHAR
                    );

                    ps.setBoolean(7, product.isActive());

                    if (ps.executeUpdate() != 1) {

                        throw new SQLException(
                                "Không thể tạo PRODUCT."
                        );
                    }

                    try (ResultSet rs = ps.getGeneratedKeys()) {

                        if (rs.next()) {

                            int productId = rs.getInt(1);

                            if (productId > 0) {
                                return productId;
                            }
                        }
                    }
                }

                throw new SQLException(
                        "Không lấy được ID của PRODUCT mới."
                );
    }

    private int updateProductRow(
            Connection conn,
            Product product)
            throws SQLException {

        String sql
                = "UPDATE PRODUCT SET "
                + "product_name = ?, "
                + "brand_id = ?, "
                + "model_code = ?, "
                + "description = ?, "
                + "image_url = COALESCE(?, image_url), "
                + "updated_at = CASE WHEN updated_at >= SYSDATETIME() "
                + "THEN DATEADD(NANOSECOND, 100, updated_at) ELSE SYSDATETIME() END "
                + "WHERE product_id = ? "
                + "AND category_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setNString(
                    1,
                    product.getProductName().trim()
            );

            ps.setInt(2, product.getBrandId());

            setNullableString(
                    ps,
                    3,
                    product.getModelCode(),
                    Types.VARCHAR
            );

            setNullableString(
                    ps,
                    4,
                    product.getDescription(),
                    Types.NVARCHAR
            );

            setNullableString(
                    ps,
                    5,
                    product.getImageUrl(),
                    Types.VARCHAR
            );

            ps.setInt(6, product.getProductId());
            ps.setInt(7, product.getCategoryId());

            return ps.executeUpdate();
        }
    }

    private ProductIdentity lockProduct(
            Connection conn,
            int productId)
            throws SQLException {

        String sql
                = "SELECT category_id, brand_id, updated_at "
                + "FROM PRODUCT WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE product_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    return new ProductIdentity(
                            rs.getInt("category_id"),
                            rs.getInt("brand_id"),
                            rs.getTimestamp("updated_at")
                    );
                }
            }
        }

        return null;
    }

    private void validateProduct(Product product) {

        if (product == null) {

            throw new IllegalArgumentException(
                    "Product không được null."
            );
        }

        if (product.getCategoryId() <= 0
                || product.getBrandId() <= 0) {

            throw new IllegalArgumentException(
                    "Danh mục hoặc thương hiệu không hợp lệ."
            );
        }

        String name = product.getProductName();

        if (name == null
                || name.trim().isEmpty()
                || name.trim().length() > 255) {

            throw new IllegalArgumentException(
                    "Tên sản phẩm phải có từ 1 đến 255 ký tự."
            );
        }

        if (product.getModelCode() != null
                && product.getModelCode().length() > 100) {

            throw new IllegalArgumentException(
                    "Mã model vượt quá 100 ký tự."
            );
        }

        if (product.getImageUrl() != null
                && (product.getImageUrl().trim().isEmpty()
                || product.getImageUrl().length() > 2048)) {

            throw new IllegalArgumentException(
                    "Đường dẫn ảnh đại diện không hợp lệ."
            );
        }
    }

    /**
     * BR-39 holds the selected brand through the product write so deactivation cannot race with a
     * new product reference. Existing products may retain their current inactive brand.
     */
    private void validateReferences(
            Connection conn,
            Product product,
            ProductIdentity existing)
            throws SQLException {

        String sql
                = "SELECT "
                + "(SELECT is_active FROM CATEGORY "
                + "WHERE category_id = ?) AS category_active, "
                + "(SELECT is_active FROM BRAND WITH (HOLDLOCK) "
                + "WHERE brand_id = ?) AS brand_active";

        Boolean categoryActive;
        Boolean brandActive;

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, product.getCategoryId());
            ps.setInt(2, product.getBrandId());

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    throw new SQLException(
                            "Không kiểm tra được CATEGORY/BRAND."
                    );
                }

                categoryActive
                        = readNullableBoolean(
                                rs,
                                "category_active"
                        );

                brandActive
                        = readNullableBoolean(
                                rs,
                                "brand_active"
                        );
            }
        }

        if (categoryActive == null
                || brandActive == null) {

            throw new IllegalArgumentException(
                    "Danh mục hoặc thương hiệu không tồn tại."
            );
        }

        if (existing == null) {

            if (!categoryActive || !brandActive) {

                throw new IllegalArgumentException(
                        "Danh mục và thương hiệu "
                        + "phải đang hoạt động."
                );
            }

            return;
        }

        if (!brandActive
                && existing.brandId
                != product.getBrandId()) {

            throw new IllegalArgumentException(
                    "Không thể chuyển sang thương hiệu "
                    + "đã ngừng sử dụng."
            );
        }
    }

    private Boolean readNullableBoolean(
            ResultSet rs,
            String column)
            throws SQLException {

        boolean value = rs.getBoolean(column);

        return rs.wasNull() ? null : value;
    }

    private List<ValidatedSpec> validateSpecifications(
            Connection conn,
            int categoryId,
            List<ProductSpec> specifications)
            throws SQLException {

        List<ProductSpec> input
                = specifications == null
                        ? new ArrayList<>()
                        : specifications;

        Map<Integer, SpecConfig> configs
                = loadSpecificationConfigs(
                        conn,
                        categoryId
                );

        Set<Integer> submittedIds
                = new HashSet<>();

        Set<Integer> savedIds
                = new HashSet<>();

        List<ValidatedSpec> validated
                = new ArrayList<>();

        for (ProductSpec spec : input) {

            if (spec == null) {

                throw new IllegalArgumentException(
                        "Thông số kỹ thuật không hợp lệ."
                );
            }

            int attributeId = spec.getAttributeId();

            SpecConfig config
                    = configs.get(attributeId);

            if (config == null) {

                throw new IllegalArgumentException(
                        "Thuộc tính không thuộc danh mục: "
                        + attributeId
                );
            }

            if (!submittedIds.add(attributeId)) {

                throw new IllegalArgumentException(
                        "Thuộc tính bị trùng: "
                        + config.attributeName
                );
            }

            String rawValue = spec.getValue();

            String value = rawValue == null
                    ? ""
                    : rawValue.trim();

            if (value.isEmpty()) {

                if (config.required) {

                    throw new IllegalArgumentException(
                            "Thiếu thông số bắt buộc: "
                            + config.attributeName
                    );
                }

                continue;
            }

            if (value.length() > 255) {

                throw new IllegalArgumentException(
                        "Giá trị vượt quá 255 ký tự: "
                        + config.attributeName
                );
            }

            BigDecimal numericValue = null;
            Boolean booleanValue = null;

            if ("NUMBER".equals(config.dataType)) {

                try {

                    BigDecimal parsed
                            = new BigDecimal(value);

                    numericValue
                            = parsed.setScale(
                                    4,
                                    RoundingMode.UNNECESSARY
                            );

                    if (numericValue.precision() > 18) {

                        throw new IllegalArgumentException(
                                "Giá trị vượt DECIMAL(18,4): "
                                + config.attributeName
                        );
                    }

                } catch (NumberFormatException
                        | ArithmeticException ex) {

                    throw new IllegalArgumentException(
                            "Giá trị NUMBER không hợp lệ: "
                            + config.attributeName,
                            ex
                    );
                }

            } else if ("BOOLEAN".equals(config.dataType)) {

                booleanValue
                        = parseBooleanSpec(
                                value,
                                config.attributeName
                        );

                value = booleanValue
                        ? "true"
                        : "false";

            } else if (!"TEXT".equals(config.dataType)) {

                throw new IllegalArgumentException(
                        "Kiểu dữ liệu không hợp lệ: "
                        + config.attributeName
                );
            }

            savedIds.add(attributeId);

            validated.add(
                    new ValidatedSpec(
                            attributeId,
                            value,
                            numericValue,
                            booleanValue
                    )
            );
        }

        for (SpecConfig config : configs.values()) {

            if (config.required
                    && !savedIds.contains(
                            config.attributeId)) {

                throw new IllegalArgumentException(
                        "Thiếu thông số bắt buộc: "
                        + config.attributeName
                );
            }
        }

        return validated;
    }

    private boolean parseBooleanSpec(
            String value,
            String attributeName) {

        if ("true".equalsIgnoreCase(value)
                || "1".equals(value)
                || "Có".equalsIgnoreCase(value)) {

            return true;
        }

        if ("false".equalsIgnoreCase(value)
                || "0".equals(value)
                || "Không".equalsIgnoreCase(value)) {

            return false;
        }

        throw new IllegalArgumentException(
                "Giá trị BOOLEAN không hợp lệ: "
                + attributeName
        );
    }

    private Map<Integer, SpecConfig> loadSpecificationConfigs(
            Connection conn,
            int categoryId)
            throws SQLException {

        Map<Integer, SpecConfig> configs
                = new HashMap<>();

        String sql
                = "SELECT "
                + "ca.attribute_id, "
                + "ca.is_required, "
                + "a.attribute_name, "
                + "a.data_type "
                + "FROM CATEGORY_ATTRIBUTE ca WITH (HOLDLOCK) "
                + "JOIN ATTRIBUTE a WITH (HOLDLOCK) "
                + "ON a.attribute_id = ca.attribute_id "
                + "WHERE ca.category_id = ? "
                + "AND ca.attribute_type IN "
                + "('SPECIFICATION', 'BOTH') "
                + "AND a.is_active = 1";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, categoryId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    SpecConfig config
                            = new SpecConfig(
                                    rs.getInt("attribute_id"),
                                    rs.getString("attribute_name"),
                                    rs.getString("data_type"),
                                    rs.getBoolean("is_required")
                            );

                    configs.put(
                            config.attributeId,
                            config
                    );
                }
            }
        }

        return configs;
    }

    // validateSpecifications has checked the type, role and category of every
    // submitted ID. A blank optional field is intentional. A missing ID is not.
    private void validateExistingSpecifications(
            Connection conn,
            int productId,
            List<ProductSpec> specifications) throws SQLException {

        Set<Integer> submittedIds = new HashSet<>();
        if (specifications != null) {
            for (ProductSpec spec : specifications) {
                submittedIds.add(spec.getAttributeId());
            }
        }

        String sql = "SELECT attribute_id FROM dbo.PRODUCT_SPECIFICATION "
                + "WITH (UPDLOCK, HOLDLOCK) WHERE product_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("attribute_id");
                    if (!submittedIds.contains(id)) {
                        throw new IllegalArgumentException(
                                "Thiếu thông số đã lưu (ID " + id + "). "
                                + "Vui lòng tải lại sản phẩm và kiểm tra cấu hình danh mục."
                        );
                    }
                }
            }
        }
    }

    private void insertSpecifications(
            Connection conn,
            int productId,
            List<ValidatedSpec> specifications)
            throws SQLException {

        if (specifications.isEmpty()) {
            return;
        }

        String sql
                = "INSERT INTO PRODUCT_SPECIFICATION "
                + "(product_id, attribute_id, value, "
                + "numeric_value, boolean_value) "
                + "VALUES (?, ?, ?, ?, ?)";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            for (ValidatedSpec spec : specifications) {

                ps.setInt(1, productId);
                ps.setInt(2, spec.attributeId);

                ps.setNString(3, spec.value);

                if (spec.numericValue == null) {

                    ps.setNull(4, Types.DECIMAL);

                } else {

                    ps.setBigDecimal(
                            4,
                            spec.numericValue
                    );
                }

                if (spec.booleanValue == null) {

                    ps.setNull(5, Types.BIT);

                } else {

                    ps.setBoolean(
                            5,
                            spec.booleanValue
                    );
                }

                ps.addBatch();
            }

            ps.executeBatch();
        }
    }

    private void deleteAllSpecifications(
            Connection conn,
            int productId)
            throws SQLException {

        String sql
                = "DELETE FROM PRODUCT_SPECIFICATION "
                + "WHERE product_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);
            ps.executeUpdate();
        }
    }

    private void validateGalleryUrls(
            List<String> galleryUrls) {

        if (galleryUrls == null) {
            return;
        }

        for (String url : galleryUrls) {

            if (url == null
                    || url.trim().isEmpty()
                    || url.length() > 2048) {

                throw new IllegalArgumentException(
                        "Đường dẫn ảnh gallery không hợp lệ."
                );
            }
        }
    }

    private void insertGalleryImages(
            Connection conn,
            int productId,
            List<String> galleryUrls)
            throws SQLException {

        if (galleryUrls == null || galleryUrls.isEmpty()) {
            return;
        }

        int nextOrder
                = getNextGalleryOrder(
                        conn,
                        productId
                );

        String sql
                = "INSERT INTO PRODUCT_IMAGES "
                + "(product_id, variant_id, image_url, "
                + "is_primary, display_order) "
                + "VALUES (?, NULL, ?, 0, ?)";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            for (String url : galleryUrls) {

                ps.setInt(1, productId);
                ps.setString(2, url.trim());
                ps.setInt(3, nextOrder++);

                ps.addBatch();
            }

            ps.executeBatch();
        }
    }

    private int getNextGalleryOrder(
            Connection conn,
            int productId)
            throws SQLException {

        String sql
                = "SELECT ISNULL(MAX(display_order), -1) + 1 "
                + "AS next_order "
                + "FROM PRODUCT_IMAGES WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE product_id = ? "
                + "AND variant_id IS NULL";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt("next_order");
                }
            }
        }

        return 0;
    }

    private void validateDeleteImageIds(
            List<Integer> imageIds) {

        if (imageIds == null) {
            return;
        }

        for (Integer id : imageIds) {

            if (id == null || id <= 0) {

                throw new IllegalArgumentException(
                        "Image ID không hợp lệ."
                );
            }
        }
    }

    private void deleteGalleryImages(
            Connection conn,
            int productId,
            List<Integer> imageIds)
            throws SQLException {

        if (imageIds == null || imageIds.isEmpty()) {
            return;
        }

        Set<Integer> uniqueIds
                = new HashSet<>(imageIds);

        String sql
                = "DELETE FROM PRODUCT_IMAGES "
                + "WHERE image_id = ? "
                + "AND product_id = ? "
                + "AND variant_id IS NULL";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            for (Integer imageId : uniqueIds) {

                ps.setInt(1, imageId);
                ps.setInt(2, productId);

                if (ps.executeUpdate() != 1) {

                    throw new IllegalArgumentException(
                            "Ảnh không thuộc gallery chung "
                            + "hoặc không tồn tại. ID: "
                            + imageId
                    );
                }
            }
        }
    }

    private void setNullableString(
            PreparedStatement ps,
            int index,
            String value,
            int sqlType)
            throws SQLException {

        if (value == null) {

            ps.setNull(index, sqlType);

        } else if (sqlType == Types.NVARCHAR) {

            ps.setNString(index, value);

        } else {

            ps.setString(index, value);
        }
    }

    private void rollback(
            Connection conn,
            Exception originalException) {

        try {

            conn.rollback();

        } catch (SQLException rollbackException) {

            originalException.addSuppressed(
                    rollbackException
            );

            LOGGER.log(
                    Level.SEVERE,
                    "Rollback ProductCatalogService thất bại",
                    rollbackException
            );
        }
    }

    private void restoreAutoCommit(
            Connection conn,
            boolean oldAutoCommit) {

        try {

            conn.setAutoCommit(oldAutoCommit);

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.WARNING,
                    "Không khôi phục được autoCommit",
                    ex
            );
        }
    }

    private static class ProductIdentity {

        private final int categoryId;
        private final int brandId;

        private final java.sql.Timestamp updatedAt;

        private ProductIdentity(
                int categoryId,
                int brandId,
                java.sql.Timestamp updatedAt) {
            this.updatedAt = updatedAt;

            this.categoryId = categoryId;
            this.brandId = brandId;
        }
    }

    private static class SpecConfig {

        private final int attributeId;
        private final String attributeName;
        private final String dataType;
        private final boolean required;

        private SpecConfig(
                int attributeId,
                String attributeName,
                String dataType,
                boolean required) {

            this.attributeId = attributeId;
            this.attributeName = attributeName;
            this.dataType = dataType;
            this.required = required;
        }
    }

    private static class ValidatedSpec {

        private final int attributeId;
        private final String value;
        private final BigDecimal numericValue;
        private final Boolean booleanValue;

        private ValidatedSpec(
                int attributeId,
                String value,
                BigDecimal numericValue,
                Boolean booleanValue) {

            this.attributeId = attributeId;
            this.value = value;
            this.numericValue = numericValue;
            this.booleanValue = booleanValue;
        }
    }
}
