package dao;

import db.DBContext;
import model.ProductSku;
import model.SkuAttributeValue;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import java.sql.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import java.util.logging.Level;
import java.util.logging.Logger;

public class ProductSkuDAO extends DBContext {

    private static final Logger LOGGER
            = Logger.getLogger(ProductSkuDAO.class.getName());

    private static final String SKU_SELECT
            = "SELECT "
            + "s.sku_id, "
            + "s.variant_id, "
            + "v.product_id, "
            + "s.sku_code, "
            + "v.price, "
            + "v.original_price, "
            + "v.stock_quantity, "
            + "v.reserved_quantity, "
            + "s.created_at, "
            + "s.is_active, "
            + "v.is_active AS variant_active, "
            + "v.variant_key, "
            + "av.attribute_id, "
            + "av.text_value, "
            + "av.numeric_value, "
            + "av.boolean_value, "
            + "a.attribute_name, "
            + "a.data_type, "
            + "a.unit "
            + "FROM dbo.PRODUCT_SKU s "
            + "INNER JOIN dbo.PRODUCT_VARIANT v "
            + "ON s.variant_id = v.variant_id "
            + "LEFT JOIN dbo.VARIANT_ATTRIBUTE_VALUE av "
            + "ON av.variant_id = v.variant_id "
            + "LEFT JOIN dbo.ATTRIBUTE a "
            + "ON a.attribute_id = av.attribute_id ";

    // =========================================
    // 1. MAP SKU
    // =========================================
    private ProductSku mapSku(ResultSet rs)
            throws SQLException {

        BigDecimal originalPrice
                = rs.getBigDecimal("original_price");

        ProductSku sku = new ProductSku(
                rs.getInt("sku_id"),
                rs.getInt("product_id"),
                rs.getString("sku_code"),
                rs.getDouble("price"),
                rs.getInt("stock_quantity"),
                rs.getTimestamp("created_at"),
                originalPrice == null
                        ? null
                        : originalPrice.doubleValue(),
                rs.getBoolean("is_active"),
                rs.getBytes("variant_key")
        );

        sku.setVariantId(
                rs.getInt("variant_id")
        );

        sku.setReservedQuantity(
                rs.getInt("reserved_quantity")
        );

        sku.setVariantActive(
                rs.getBoolean("variant_active")
        );

        return sku;
    }

    // =========================================
    // 2. MAP ATTRIBUTE VALUE
    // =========================================
    private SkuAttributeValue mapAttributeValue(
            ResultSet rs)
            throws SQLException {

        Boolean booleanValue = null;

        if (rs.getObject("boolean_value") != null) {

            booleanValue
                    = rs.getBoolean("boolean_value");
        }

        return new SkuAttributeValue(
                rs.getInt("sku_id"),
                rs.getInt("attribute_id"),
                rs.getString("text_value"),
                rs.getBigDecimal("numeric_value"),
                booleanValue,
                rs.getString("attribute_name"),
                rs.getString("data_type"),
                rs.getString("unit")
        );
    }

    // =========================================
    // 3. MAP SKU LIST
    // =========================================
    private List<ProductSku> mapSkuList(
            ResultSet rs)
            throws SQLException {

        Map<Integer, ProductSku> skuMap
                = new LinkedHashMap<>();

        while (rs.next()) {

            int skuId = rs.getInt("sku_id");

            ProductSku sku = skuMap.get(skuId);

            if (sku == null) {

                sku = mapSku(rs);

                skuMap.put(skuId, sku);
            }

            if (rs.getObject("attribute_id") != null) {

                sku.getAttributeValues().add(
                        mapAttributeValue(rs)
                );
            }
        }

        return new ArrayList<>(skuMap.values());
    }

    // =========================================
    // 4. GET SKU BY PRODUCT ID
    // =========================================
    public List<ProductSku> getByProductId(
            int productId) {

        String sql = SKU_SELECT
                + "WHERE v.product_id = ? "
                + "ORDER BY s.sku_id DESC, "
                + "av.attribute_id ASC";

        return querySkuList(sql, productId);
    }

    // =========================================
    // 5. GET SKU BY SKU ID
    // =========================================
    public ProductSku getBySkuId(int skuId) {

        String sql = SKU_SELECT
                + "WHERE s.sku_id = ? "
                + "ORDER BY av.attribute_id ASC";

        List<ProductSku> list
                = querySkuList(sql, skuId);

        return list.isEmpty()
                ? null
                : list.get(0);
    }

    // =========================================
    // 6. GET ACTIVE SKU BY PRODUCT ID
    // =========================================
    public List<ProductSku> getActiveByProductId(
            int productId) {

        String sql = SKU_SELECT
                + "WHERE v.product_id = ? "
                + "AND s.is_active = 1 "
                + "AND v.is_active = 1 "
                + "ORDER BY s.sku_id DESC, "
                + "av.attribute_id ASC";

        return querySkuList(sql, productId);
    }

    private List<ProductSku> querySkuList(
            String sql,
            int id) {

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                return mapSkuList(rs);
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể tải danh sách SKU.",
                    ex
            );
        }
    }

    // =========================================
    // 7. INSERT SKU WITHOUT ATTRIBUTES
    // =========================================
    public int insert(ProductSku sku) {

        int newSkuId = insertWithAttributes(
                sku,
                Collections.emptyList()
        );

        return newSkuId > 0 ? 1 : 0;
    }

    // =========================================
    // 8. INSERT VARIANT AND SKU
    // =========================================
    public int insertWithAttributes(
            ProductSku sku,
            List<SkuAttributeValue> attributeValues) {

        validateSku(sku);
        validateAttributeValues(attributeValues);

        try {

            List<Integer> ids = insertRows(
                    sku.getProductId(),
                    Collections.singletonList(sku),
                    Collections.singletonList(attributeValues),
                    false
            );

            return ids.get(0);

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Không thể tạo Variant và SKU.",
                    ex
            );

            if (ex.getErrorCode() == 2601
                    || ex.getErrorCode() == 2627) {

                throw new IllegalArgumentException(
                        "Mã SKU hoặc tổ hợp thuộc tính đã tồn tại.",
                        ex
                );
            }

            return 0;
        }
    }

    public List<Integer> insertBulk(
            int productId,
            List<ProductSku> skuList)
            throws SQLException {

        if (productId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID không hợp lệ."
            );
        }

        if (skuList == null
                || skuList.isEmpty()
                || skuList.size() > 200) {

            throw new IllegalArgumentException(
                    "Chỉ được tạo từ 1 đến 200 SKU trong một lần."
            );
        }

        List<List<SkuAttributeValue>> attributes
                = new ArrayList<>();

        for (ProductSku sku : skuList) {

            validateSku(sku);

            if (sku.getSkuId() != 0
                    || sku.getVariantId() != 0) {

                throw new IllegalArgumentException(
                        "Chỉ được tạo SKU và Variant mới."
                );
            }

            if (sku.getProductId() != productId) {

                throw new IllegalArgumentException(
                        "SKU không thuộc sản phẩm này."
                );
            }

            validateAttributeValues(
                    sku.getAttributeValues()
            );

            attributes.add(
                    sku.getAttributeValues()
            );
        }

        try {

            return insertRows(
                    productId,
                    skuList,
                    attributes,
                    true
            );

        } catch (SQLException ex) {

            if (ex.getErrorCode() == 2601
                    || ex.getErrorCode() == 2627) {

                throw new IllegalArgumentException(
                        "Danh sách chứa mã SKU hoặc phiên bản bị trùng. "
                        + "Toàn bộ thao tác đã được hủy.",
                        ex
                );
            }

            throw ex;
        }
    }private List<Integer> insertRows(
        int productId,
        List<ProductSku> skuList,
        List<List<SkuAttributeValue>> attributeLists,
        boolean bulk)
        throws SQLException {

    List<CreatedSku> created = new ArrayList<>();

    try (Connection conn = getConnection()) {

        conn.setAutoCommit(false);

        try {

            int categoryId = lockProduct(
                    conn,
                    productId
            );

            String activeProductSql
                    = "SELECT 1 "
                    + "FROM dbo.PRODUCT p "
                    + "INNER JOIN dbo.CATEGORY c "
                    + "ON p.category_id = c.category_id "
                    + "WHERE p.product_id = ? "
                    + "AND p.is_active = 1 "
                    + "AND c.is_active = 1";

            if (!exists(
                    conn,
                    activeProductSql,
                    productId)) {

                throw new IllegalArgumentException(
                        "Sản phẩm hoặc danh mục đã ngừng kinh doanh."
                );
            }

            if (bulk) {

                String configSql
                        = "SELECT 1 "
                        + "FROM dbo.CATEGORY_ATTRIBUTE ca "
                        + "INNER JOIN dbo.ATTRIBUTE a "
                        + "ON ca.attribute_id = a.attribute_id "
                        + "WHERE ca.category_id = ? "
                        + "AND ca.attribute_type "
                        + "IN ('VARIANT', 'BOTH') "
                        + "AND a.is_active = 1";

                if (!exists(
                        conn,
                        configSql,
                        categoryId)) {

                    throw new IllegalArgumentException(
                            "Danh mục chưa cấu hình thuộc tính biến thể."
                    );
                }
            }

            for (int i = 0; i < skuList.size(); i++) {

                ProductSku sku = skuList.get(i);

                List<SkuAttributeValue> values
                        = attributeLists.get(i);

                validateVariantConfig(
                        conn,
                        categoryId,
                        values
                );

                CreatedSku result
                        = insertVariantAndSku(
                                conn,
                                sku,
                                values
                        );

                created.add(result);
            }

            conn.commit();

        } catch (SQLException | RuntimeException ex) {

            rollback(conn, ex);

            throw ex;
        }
    }

    List<Integer> createdIds = new ArrayList<>();

    // Chỉ cập nhật Model sau khi COMMIT thành công.

    for (int i = 0; i < created.size(); i++) {

        ProductSku sku = skuList.get(i);

        CreatedSku result = created.get(i);

        sku.setSkuId(result.skuId);
        sku.setVariantId(result.variantId);
        sku.setVariantKey(result.variantKey);
        sku.setReservedQuantity(0);
        sku.setVariantActive(sku.isActive());

        createdIds.add(result.skuId);
    }

    return createdIds;
}private CreatedSku insertVariantAndSku(
        Connection conn,
        ProductSku sku,
        List<SkuAttributeValue> values)
        throws SQLException {

    byte[] variantKey = buildVariantKey(
            conn,
            values
    );

    if (variantExists(
            conn,
            sku.getProductId(),
            variantKey,
            0)) {

        throw new IllegalArgumentException(
                "Phiên bản sản phẩm đã tồn tại: "
                + sku.getSkuCode()
        );
    }

    // 1. INSERT PRODUCT_VARIANT

    String variantSql
            = "INSERT INTO dbo.PRODUCT_VARIANT "
            + "(product_id, variant_key, price, "
            + "original_price, stock_quantity, "
            + "reserved_quantity, is_active) "
            + "VALUES (?, ?, ?, ?, ?, 0, ?)";

    int variantId;

    try (PreparedStatement ps
            = conn.prepareStatement(
                    variantSql,
                    Statement.RETURN_GENERATED_KEYS)) {

        ps.setInt(1, sku.getProductId());

        ps.setBytes(2, variantKey);

        ps.setBigDecimal(
                3,
                BigDecimal.valueOf(sku.getPrice())
        );

        bindOriginalPrice(
                ps,
                4,
                sku.getOriginalPrice()
        );

        ps.setInt(5, sku.getStockQuantity());

        ps.setBoolean(6, sku.isActive());

        if (ps.executeUpdate() != 1) {

            throw new SQLException(
                    "Không thể tạo PRODUCT_VARIANT."
            );
        }

        variantId = getGeneratedId(ps);
    }

    // 2. INSERT VARIANT_ATTRIBUTE_VALUE

    replaceVariantAttributes(
            conn,
            variantId,
            values
    );

    // 3. INSERT PRODUCT_SKU

    String skuSql
            = "INSERT INTO dbo.PRODUCT_SKU "
            + "(variant_id, sku_code, is_active) "
            + "VALUES (?, ?, ?)";

    int skuId;

    try (PreparedStatement ps
            = conn.prepareStatement(
                    skuSql,
                    Statement.RETURN_GENERATED_KEYS)) {

        ps.setInt(1, variantId);

        ps.setString(
                2,
                sku.getSkuCode().trim()
        );

        ps.setBoolean(3, sku.isActive());

        if (ps.executeUpdate() != 1) {

            throw new SQLException(
                    "Không thể tạo PRODUCT_SKU."
            );
        }

        skuId = getGeneratedId(ps);
    }

    // 4. INSERT INVENTORY_MOVEMENT

    if (sku.getStockQuantity() > 0) {

        recordInventoryMovement(
                conn,
                variantId,
                "OPENING",
                0,
                sku.getStockQuantity(),
                "Khởi tạo tồn kho phiên bản"
        );
    }

    return new CreatedSku(
            skuId,
            variantId,
            variantKey
    );
}

    // =========================================
    // 9. UPDATE SKU
    // =========================================
    public int update(ProductSku sku) {

        return updateInternal(
                sku,
                null
        );
    }

    // =========================================
    // 10. UPDATE SKU WITH ATTRIBUTES
    // =========================================
    public int updateWithAttributes(
            ProductSku sku,
            List<SkuAttributeValue> attributeValues) {

        validateAttributeValues(attributeValues);

        return updateInternal(
                sku,
                attributeValues
        );
    }

    private int updateInternal(
            ProductSku sku,
            List<SkuAttributeValue> attributeValues) {

        validateSku(sku);

        if (sku.getSkuId() <= 0) {

            throw new IllegalArgumentException(
                    "SKU ID không hợp lệ."
            );
        }

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                int categoryId = lockProduct(
                        conn,
                        sku.getProductId()
                );

                VariantState state = lockVariantBySku(
                        conn,
                        sku.getSkuId()
                );

                if (state == null
                        || state.productId != sku.getProductId()) {

                    throw new IllegalArgumentException(
                            "SKU không thuộc sản phẩm này."
                    );
                }

                int variantId = state.variantId;

                // Form cũ sửa đồng thời SKU và Variant.
                // Không cho sửa chung nếu Variant có nhiều SKU.
                if (countSkus(conn, variantId) > 1) {

                    throw new IllegalArgumentException(
                            "Phiên bản có nhiều SKU. "
                            + "Cần cập nhật bằng chức năng quản lý "
                            + "Variant riêng."
                    );
                }

                if (sku.getStockQuantity()
                        < state.reservedQuantity) {

                    throw new IllegalArgumentException(
                            "Tồn kho không được nhỏ hơn "
                            + "số lượng đang giữ chỗ."
                    );
                }

                if (!sku.isActive()
                        && state.reservedQuantity > 0) {

                    throw new IllegalArgumentException(
                            "Phiên bản đang có hàng giữ chỗ."
                    );
                }

                byte[] variantKey = state.variantKey;

                boolean attributesChanged = false;

                // Kiểm tra thay đổi thuộc tính.
                if (attributeValues != null) {

                    validateVariantConfig(
                            conn,
                            categoryId,
                            attributeValues
                    );

                    variantKey = buildVariantKey(
                            conn,
                            attributeValues
                    );

                    attributesChanged = !Arrays.equals(
                            variantKey,
                            state.variantKey
                    );

                    if (variantExists(
                            conn,
                            sku.getProductId(),
                            variantKey,
                            variantId)) {

                        throw new IllegalArgumentException(
                                "Tổ hợp thuộc tính đã tồn tại."
                        );
                    }

                    if (attributesChanged
                            && hasVariantReferences(
                                    conn,
                                    variantId)) {

                        throw new IllegalArgumentException(
                                "Không thể thay đổi cấu hình "
                                + "phiên bản đã phát sinh giao dịch "
                                + "hoặc lịch sử kho."
                        );
                    }

                    if (attributesChanged
                            && state.stockQuantity > 0) {

                        throw new IllegalArgumentException(
                                "Không thể thay đổi thuộc tính "
                                + "khi phiên bản vẫn còn tồn kho."
                        );
                    }
                }

                String updateVariantSql
                        = "UPDATE dbo.PRODUCT_VARIANT "
                        + "SET price = ?, "
                        + "original_price = ?, "
                        + "stock_quantity = ?, "
                        + "variant_key = ?, "
                        + "is_active = ? "
                        + "WHERE variant_id = ?";

                try (PreparedStatement ps
                        = conn.prepareStatement(updateVariantSql)) {

                    ps.setBigDecimal(
                            1,
                            BigDecimal.valueOf(sku.getPrice())
                    );

                    bindOriginalPrice(
                            ps,
                            2,
                            sku.getOriginalPrice()
                    );

                    ps.setInt(3, sku.getStockQuantity());
                    ps.setBytes(4, variantKey);
                    ps.setBoolean(5, sku.isActive());
                    ps.setInt(6, variantId);

                    if (ps.executeUpdate() != 1) {

                        throw new SQLException(
                                "Không thể cập nhật Variant."
                        );
                    }
                }

                String updateSkuSql
                        = "UPDATE dbo.PRODUCT_SKU "
                        + "SET sku_code = ?, "
                        + "is_active = ? "
                        + "WHERE sku_id = ? "
                        + "AND variant_id = ?";

                try (PreparedStatement ps
                        = conn.prepareStatement(updateSkuSql)) {

                    ps.setString(1, sku.getSkuCode().trim());
                    ps.setBoolean(2, sku.isActive());
                    ps.setInt(3, sku.getSkuId());
                    ps.setInt(4, variantId);

                    if (ps.executeUpdate() != 1) {

                        throw new SQLException(
                                "Không thể cập nhật SKU."
                        );
                    }
                }

                if (attributeValues != null
                        && attributesChanged) {

                    replaceVariantAttributes(
                            conn,
                            variantId,
                            attributeValues
                    );
                }

                // Ghi lịch sử nếu số lượng tồn kho thay đổi.
                if (state.stockQuantity
                        != sku.getStockQuantity()) {

                    recordInventoryMovement(
                            conn,
                            variantId,
                            "SET",
                            state.stockQuantity,
                            sku.getStockQuantity(),
                            "Điều chỉnh tồn kho phiên bản"
                    );
                }

                conn.commit();

                sku.setVariantId(variantId);
                sku.setVariantKey(variantKey);
                sku.setReservedQuantity(state.reservedQuantity);
                sku.setVariantActive(sku.isActive());

                return 1;

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);

                throw ex;
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Không thể cập nhật Variant và SKU.",
                    ex
            );

            if (ex.getErrorCode() == 2601
                    || ex.getErrorCode() == 2627) {

                throw new IllegalArgumentException(
                        "Mã SKU hoặc phiên bản bị trùng.",
                        ex
                );
            }

            return 0;
        }
    }

    // =========================================
    // 11. SOFT DELETE SKU
    // =========================================
    public int delete(int skuId) {

        return setSkuActive(
                skuId,
                false
        );
    }

    // =========================================
    // 12. UPDATE SKU STATUS
    // =========================================
    public int setSkuActive(
            int skuId,
            boolean active) {

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                VariantState state
                        = lockVariantBySku(conn, skuId);

                if (state == null) {

                    conn.rollback();

                    return 0;
                }

                int variantId = state.variantId;

                if (!active
                        && state.reservedQuantity > 0
                        && countOtherActiveSkus(
                                conn,
                                variantId,
                                skuId) == 0) {

                    throw new IllegalArgumentException(
                            "Không thể ngừng bán SKU cuối cùng "
                            + "khi phiên bản đang giữ chỗ."
                    );
                }

                String sql
                        = "UPDATE dbo.PRODUCT_SKU "
                        + "SET is_active = ? "
                        + "WHERE sku_id = ?";

                try (PreparedStatement ps
                        = conn.prepareStatement(sql)) {

                    ps.setBoolean(1, active);
                    ps.setInt(2, skuId);

                    if (ps.executeUpdate() != 1) {

                        conn.rollback();

                        return 0;
                    }
                }

                // Nếu không còn SKU hoạt động,
                // Variant cũng phải ngừng bán.
                // Chỉ tự bật Variant lại với mô hình
                // một Variant - một SKU của form cũ.
                int totalSkus = countSkus(conn, variantId);

                int activeSkus = countActiveSkus(
                        conn,
                        variantId
                );

                if (activeSkus == 0
                        || (active && totalSkus == 1)) {

                    String updateVariantSql
                            = "UPDATE dbo.PRODUCT_VARIANT "
                            + "SET is_active = ? "
                            + "WHERE variant_id = ?";

                    try (PreparedStatement ps
                            = conn.prepareStatement(updateVariantSql)) {

                        ps.setBoolean(1, activeSkus > 0);
                        ps.setInt(2, variantId);

                        if (ps.executeUpdate() != 1) {

                            throw new SQLException(
                                    "Không thể cập nhật trạng thái Variant."
                            );
                        }
                    }
                }

                conn.commit();

                return 1;

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);

                throw ex;
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Không thể cập nhật trạng thái SKU.",
                    ex
            );

            return 0;
        }
    }

    // =========================================
    // 13. CHECK SKU CODE
    // =========================================
    public boolean checkSkuCodeExists(
            String skuCode) {

        return checkSkuCodeExistsForUpdate(
                skuCode,
                0
        );
    }

    public boolean checkSkuCodeExistsForUpdate(
            String skuCode,
            int excludeSkuId) {

        String sql
                = "SELECT 1 "
                + "FROM dbo.PRODUCT_SKU "
                + "WHERE sku_code = ? "
                + "AND sku_id <> ?";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, skuCode);
            ps.setInt(2, excludeSkuId);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next();
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể kiểm tra mã SKU.",
                    ex
            );
        }
    }

    // =========================================
    // 14. GET ATTRIBUTE VALUES
    // =========================================
    public List<SkuAttributeValue>
            getAttributeValuesBySkuId(int skuId) {

        ProductSku sku = getBySkuId(skuId);

        return sku == null
                ? new ArrayList<>()
                : sku.getAttributeValues();
    }

    // =========================================
    // 15. REPLACE VARIANT ATTRIBUTES
    // =========================================
    private void replaceVariantAttributes(
            Connection conn,
            int variantId,
            List<SkuAttributeValue> values)
            throws SQLException {

        String deleteSql
                = "DELETE FROM dbo.VARIANT_ATTRIBUTE_VALUE "
                + "WHERE variant_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(deleteSql)) {

            ps.setInt(1, variantId);

            ps.executeUpdate();
        }

        if (values.isEmpty()) {

            return;
        }

        String insertSql
                = "INSERT INTO dbo.VARIANT_ATTRIBUTE_VALUE "
                + "(variant_id, attribute_id, text_value, "
                + "numeric_value, boolean_value) "
                + "VALUES (?, ?, ?, ?, ?)";

        try (PreparedStatement ps
                = conn.prepareStatement(insertSql)) {

            for (SkuAttributeValue value : values) {

                ps.setInt(1, variantId);

                ps.setInt(2, value.getAttributeId());

                if (value.getTextValue() == null) {

                    ps.setNull(3, Types.NVARCHAR);

                } else {

                    ps.setNString(
                            3,
                            value.getTextValue().trim()
                    );
                }

                if (value.getNumericValue() == null) {

                    ps.setNull(4, Types.DECIMAL);

                } else {

                    ps.setBigDecimal(
                            4,
                            value.getNumericValue()
                                    .setScale(
                                            4,
                                            RoundingMode.UNNECESSARY
                                    )
                    );
                }

                if (value.getBooleanValue() == null) {

                    ps.setNull(5, Types.BIT);

                } else {

                    ps.setBoolean(
                            5,
                            value.getBooleanValue()
                    );
                }

                ps.addBatch();
            }

            ps.executeBatch();
        }
    }

    // =========================================
    // 16. GENERATE VARIANT KEY
    // =========================================
    private byte[] buildVariantKey(
            Connection conn,
            List<SkuAttributeValue> values)
            throws SQLException {

        List<SkuAttributeValue> sorted
                = new ArrayList<>(values);

        sorted.sort(
                Comparator.comparingInt(
                        SkuAttributeValue::getAttributeId
                )
        );

        List<String> parts = new ArrayList<>();

        for (SkuAttributeValue value : sorted) {

            String normalized;

            if (value.getTextValue() != null) {

                // Chuẩn hóa TEXT bằng SQL Server
                // để khớp quy tắc tạo key trong DB.
                normalized = "T:" + normalizeText(
                        conn,
                        value.getTextValue()
                );

            } else if (value.getNumericValue() != null) {

                normalized = "N:"
                        + value.getNumericValue()
                                .setScale(
                                        4,
                                        RoundingMode.UNNECESSARY
                                )
                                .toPlainString();

            } else {

                normalized = value.getBooleanValue()
                        ? "B:1"
                        : "B:0";
            }

            parts.add(
                    value.getAttributeId()
                    + "="
                    + normalized
            );
        }

        String canonical = String.join("|", parts);

        try {

            MessageDigest digest
                    = MessageDigest.getInstance("SHA-256");

            // SQL HASHBYTES trên NVARCHAR
            // sử dụng dữ liệu UTF-16LE.
            return digest.digest(
                    canonical.getBytes(
                            StandardCharsets.UTF_16LE
                    )
            );

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException(
                    "Không thể tạo Variant Key.",
                    ex
            );
        }
    }

    private String normalizeText(
            Connection conn,
            String value)
            throws SQLException {

        String sql
                = "SELECT UPPER("
                + "LTRIM(RTRIM(CAST(? AS NVARCHAR(255)))))";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setNString(1, value.trim());

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    return rs.getString(1);
                }
            }
        }

        throw new SQLException(
                "Không thể chuẩn hóa thuộc tính."
        );
    }

    // =========================================
    // 17. CHECK DUPLICATE VARIANT
    // =========================================
    private boolean variantExists(
            Connection conn,
            int productId,
            byte[] variantKey,
            int excludeVariantId)
            throws SQLException {

        String sql
                = "SELECT 1 "
                + "FROM dbo.PRODUCT_VARIANT "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE product_id = ? "
                + "AND variant_key = ? "
                + "AND variant_id <> ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);
            ps.setBytes(2, variantKey);
            ps.setInt(3, excludeVariantId);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next();
            }
        }
    }

    // =========================================
    // 18. LOCK PRODUCT
    // =========================================
    private int lockProduct(
            Connection conn,
            int productId)
            throws SQLException {

        String sql
                = "SELECT category_id "
                + "FROM dbo.PRODUCT "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE product_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    return rs.getInt("category_id");
                }
            }
        }

        throw new IllegalArgumentException(
                "Không tìm thấy sản phẩm."
        );
    }

    // =========================================
    // 19. LOCK VARIANT BY SKU
    // =========================================
    private VariantState lockVariantBySku(
            Connection conn,
            int skuId)
            throws SQLException {

        String sql
                = "SELECT v.variant_id, "
                + "v.product_id, "
                + "v.stock_quantity, "
                + "v.reserved_quantity, "
                + "v.variant_key "
                + "FROM dbo.PRODUCT_SKU s "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "INNER JOIN dbo.PRODUCT_VARIANT v "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "ON s.variant_id = v.variant_id "
                + "WHERE s.sku_id = ?";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, skuId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    return new VariantState(
                            rs.getInt("variant_id"),
                            rs.getInt("product_id"),
                            rs.getInt("stock_quantity"),
                            rs.getInt("reserved_quantity"),
                            rs.getBytes("variant_key")
                    );
                }
            }
        }

        return null;
    }

    // =========================================
    // 20. COUNT SKU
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

        return countByVariant(
                conn,
                sql,
                variantId
        );
    }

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

        return countByVariant(
                conn,
                sql,
                variantId
        );
    }

    private int countOtherActiveSkus(
            Connection conn,
            int variantId,
            int skuId)
            throws SQLException {

        String sql
                = "SELECT COUNT(*) "
                + "FROM dbo.PRODUCT_SKU "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE variant_id = ? "
                + "AND sku_id <> ? "
                + "AND is_active = 1";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);
            ps.setInt(2, skuId);

            try (ResultSet rs = ps.executeQuery()) {

                rs.next();

                return rs.getInt(1);
            }
        }
    }

    private int countByVariant(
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
    // 21. CHECK VARIANT REFERENCES
    // =========================================
    private boolean hasVariantReferences(
            Connection conn,
            int variantId)
            throws SQLException {

        String orderSql
                = "SELECT 1 "
                + "FROM dbo.ORDER_PRODUCT op "
                + "INNER JOIN dbo.PRODUCT_SKU s "
                + "ON op.sku_id = s.sku_id "
                + "WHERE s.variant_id = ?";

        String cartSql
                = "SELECT 1 "
                + "FROM dbo.CART_PRODUCT "
                + "WHERE variant_id = ?";

        String inventorySql
                = "SELECT 1 "
                + "FROM dbo.INVENTORY_MOVEMENT "
                + "WHERE variant_id = ? "
                + "AND movement_type <> 'OPENING'";

        return exists(conn, orderSql, variantId)
                || exists(conn, cartSql, variantId)
                || exists(conn, inventorySql, variantId);
    }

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
    // 22. RECORD INVENTORY MOVEMENT
    // =========================================
    private void recordInventoryMovement(
            Connection conn,
            int variantId,
            String movementType,
            int before,
            int after,
            String note)
            throws SQLException {

        String sql
                = "INSERT INTO dbo.INVENTORY_MOVEMENT "
                + "(variant_id, movement_type, "
                + "quantity_delta, quantity_before, "
                + "quantity_after, note) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);
            ps.setString(2, movementType);
            ps.setInt(3, after - before);
            ps.setInt(4, before);
            ps.setInt(5, after);
            ps.setNString(6, note);

            if (ps.executeUpdate() != 1) {

                throw new SQLException(
                        "Không thể ghi lịch sử tồn kho."
                );
            }
        }
    }

    // =========================================
    // 23. VALIDATE SKU
    // =========================================
    private void validateSku(ProductSku sku) {

        if (sku == null || sku.getProductId() <= 0) {

            throw new IllegalArgumentException(
                    "Product ID không hợp lệ."
            );
        }

        if (sku.getSkuCode() == null
                || sku.getSkuCode().trim().isEmpty()
                || sku.getSkuCode().trim().length() > 100) {

            throw new IllegalArgumentException(
                    "Mã SKU không hợp lệ."
            );
        }

        validateMoney(
                sku.getPrice(),
                "Giá bán"
        );

        if (sku.getOriginalPrice() != null) {

            validateMoney(
                    sku.getOriginalPrice(),
                    "Giá niêm yết"
            );
        }

        if (sku.getStockQuantity() < 0) {

            throw new IllegalArgumentException(
                    "Tồn kho không được âm."
            );
        }
    }

    private void validateMoney(
            double amount,
            String fieldName) {

        if (!Double.isFinite(amount)
                || amount < 0) {

            throw new IllegalArgumentException(
                    fieldName + " không hợp lệ."
            );
        }

        try {

            BigDecimal value = BigDecimal.valueOf(amount)
                    .setScale(
                            0,
                            RoundingMode.UNNECESSARY
                    );

            if (value.precision() > 16) {

                throw new IllegalArgumentException(
                        fieldName + " vượt giới hạn."
                );
            }

        } catch (ArithmeticException ex) {

            throw new IllegalArgumentException(
                    fieldName + " phải là số VNĐ nguyên.",
                    ex
            );
        }
    }

    // =========================================
    // 24. VALIDATE ATTRIBUTE VALUES
    // =========================================
    private void validateAttributeValues(
            List<SkuAttributeValue> values) {

        if (values == null) {

            throw new IllegalArgumentException(
                    "Danh sách thuộc tính không được null."
            );
        }

        Set<Integer> ids = new HashSet<>();

        for (SkuAttributeValue value : values) {

            if (value == null
                    || value.getAttributeId() <= 0
                    || !ids.add(value.getAttributeId())) {

                throw new IllegalArgumentException(
                        "Thuộc tính không hợp lệ hoặc bị trùng."
                );
            }

            int count = 0;

            if (value.getTextValue() != null) {

                String text = value.getTextValue().trim();

                if (text.isEmpty()
                        || text.length() > 255) {

                    throw new IllegalArgumentException(
                            "Giá trị TEXT không hợp lệ."
                    );
                }

                count++;
            }

            if (value.getNumericValue() != null) {

                BigDecimal number;

                try {

                    number = value.getNumericValue()
                            .setScale(
                                    4,
                                    RoundingMode.UNNECESSARY
                            );

                } catch (ArithmeticException ex) {

                    throw new IllegalArgumentException(
                            "Giá trị NUMBER vượt số chữ số thập phân.",
                            ex
                    );
                }

                if (number.precision() > 18) {

                    throw new IllegalArgumentException(
                            "Giá trị NUMBER vượt giới hạn."
                    );
                }

                count++;
            }

            if (value.getBooleanValue() != null) {

                count++;
            }

            if (count != 1) {

                throw new IllegalArgumentException(
                        "Mỗi thuộc tính phải có đúng "
                        + "một kiểu giá trị."
                );
            }
        }
    }

    // =========================================
    // 25. VALIDATE CATEGORY CONFIG
    // =========================================
    private void validateVariantConfig(
            Connection conn,
            int categoryId,
            List<SkuAttributeValue> values)
            throws SQLException {

        Map<Integer, SkuAttributeValue> submitted
                = new LinkedHashMap<>();

        for (SkuAttributeValue value : values) {

            submitted.put(
                    value.getAttributeId(),
                    value
            );
        }

        Set<Integer> allowed = new HashSet<>();

        String sql
                = "SELECT ca.attribute_id, "
                + "ca.is_required, "
                + "a.data_type "
                + "FROM dbo.CATEGORY_ATTRIBUTE ca "
                + "INNER JOIN dbo.ATTRIBUTE a "
                + "ON ca.attribute_id = a.attribute_id "
                + "WHERE ca.category_id = ? "
                + "AND ca.attribute_type "
                + "IN ('VARIANT', 'BOTH') "
                + "AND a.is_active = 1";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, categoryId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    int attributeId
                            = rs.getInt("attribute_id");

                    allowed.add(attributeId);

                    SkuAttributeValue value
                            = submitted.get(attributeId);

                    if (value == null) {

                        if (rs.getBoolean("is_required")) {

                            throw new IllegalArgumentException(
                                    "Thiếu thuộc tính biến thể bắt buộc."
                            );
                        }

                        continue;
                    }

                    String dataType
                            = rs.getString("data_type");

                    boolean valid
                            = ("TEXT".equals(dataType)
                            && value.getTextValue() != null)
                            || ("NUMBER".equals(dataType)
                            && value.getNumericValue() != null)
                            || ("BOOLEAN".equals(dataType)
                            && value.getBooleanValue() != null);

                    if (!valid) {

                        throw new IllegalArgumentException(
                                "Kiểu dữ liệu thuộc tính không hợp lệ."
                        );
                    }
                }
            }
        }

        if (!allowed.containsAll(submitted.keySet())) {

            throw new IllegalArgumentException(
                    "Thuộc tính không thuộc cấu hình "
                    + "biến thể của danh mục."
            );
        }
    }

    // =========================================
    // 26. BIND ORIGINAL PRICE
    // =========================================
    private void bindOriginalPrice(
            PreparedStatement ps,
            int index,
            Double originalPrice)
            throws SQLException {

        if (originalPrice == null) {

            ps.setNull(
                    index,
                    Types.DECIMAL
            );

        } else {

            ps.setBigDecimal(
                    index,
                    BigDecimal.valueOf(originalPrice)
            );
        }
    }

    // =========================================
    // 27. GET GENERATED ID
    // =========================================
    private int getGeneratedId(
            PreparedStatement ps)
            throws SQLException {

        try (ResultSet rs = ps.getGeneratedKeys()) {

            if (rs.next()) {

                int id = rs.getInt(1);

                if (id > 0) {

                    return id;
                }
            }
        }

        throw new SQLException(
                "Không thể lấy ID vừa được tạo."
        );
    }

    // =========================================
    // 28. ROLLBACK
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

    // =========================================
    // 29. VARIANT STATE
    // =========================================
    private static class VariantState {

        private final int variantId;
        private final int productId;

        private final int stockQuantity;
        private final int reservedQuantity;

        private final byte[] variantKey;

        private VariantState(
                int variantId,
                int productId,
                int stockQuantity,
                int reservedQuantity,
                byte[] variantKey) {

            this.variantId = variantId;
            this.productId = productId;
            this.stockQuantity = stockQuantity;
            this.reservedQuantity = reservedQuantity;
            this.variantKey = variantKey;
        }
    }private static class CreatedSku {

    private final int skuId;
    private final int variantId;
    private final byte[] variantKey;

    private CreatedSku(
            int skuId,
            int variantId,
            byte[] variantKey) {

        this.skuId = skuId;
        this.variantId = variantId;
        this.variantKey = variantKey;
    }
}
}
