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
import java.util.Locale;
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
    public List<ProductSku> getAll() {
        return querySkuList(SKU_SELECT + "ORDER BY s.sku_id DESC, av.attribute_id ASC", null);
    }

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
            Integer id) {

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            if (id != null) ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                return mapSkuList(rs);
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "KhÃ´ng thá»ƒ táº£i danh sÃ¡ch SKU.",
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
                    "KhÃ´ng thá»ƒ táº¡o Variant vÃ  SKU.",
                    ex
            );

            if (ex.getErrorCode() == 2601
                    || ex.getErrorCode() == 2627) {

                throw new IllegalArgumentException(
                        "MÃ£ SKU hoáº·c tá»• há»£p thuá»™c tÃ­nh Ä‘Ã£ tá»“n táº¡i.",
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
                    "Product ID khÃ´ng há»£p lá»‡."
            );
        }

        if (skuList == null
                || skuList.isEmpty()
                || skuList.size() > 200) {

            throw new IllegalArgumentException(
                    "Chá»‰ Ä‘Æ°á»£c táº¡o tá»« 1 Ä‘áº¿n 200 SKU trong má»™t láº§n."
            );
        }

        List<List<SkuAttributeValue>> attributes
                = new ArrayList<>();

        for (ProductSku sku : skuList) {

            validateSku(sku);

            if (sku.getSkuId() != 0
                    || sku.getVariantId() != 0) {

                throw new IllegalArgumentException(
                        "Chá»‰ Ä‘Æ°á»£c táº¡o SKU vÃ  Variant má»›i."
                );
            }

            if (sku.getProductId() != productId) {

                throw new IllegalArgumentException(
                        "SKU khÃ´ng thuá»™c sáº£n pháº©m nÃ y."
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
                        "Danh sÃ¡ch chá»©a mÃ£ SKU hoáº·c phiÃªn báº£n bá»‹ trÃ¹ng. "
                        + "ToÃ n bá»™ thao tÃ¡c Ä‘Ã£ Ä‘Æ°á»£c há»§y.",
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
                        "Sáº£n pháº©m hoáº·c danh má»¥c Ä‘Ã£ ngá»«ng kinh doanh."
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
                            "Danh má»¥c chÆ°a cáº¥u hÃ¬nh thuá»™c tÃ­nh biáº¿n thá»ƒ."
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

    // Chá»‰ cáº­p nháº­t Model sau khi COMMIT thÃ nh cÃ´ng.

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
                "PhiÃªn báº£n sáº£n pháº©m Ä‘Ã£ tá»“n táº¡i: "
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
                    "KhÃ´ng thá»ƒ táº¡o PRODUCT_VARIANT."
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
                    "KhÃ´ng thá»ƒ táº¡o PRODUCT_SKU."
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
                "Khá»Ÿi táº¡o tá»“n kho phiÃªn báº£n"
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
                    "SKU ID khÃ´ng há»£p lá»‡."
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
                            "SKU khÃ´ng thuá»™c sáº£n pháº©m nÃ y."
                    );
                }

                int variantId = state.variantId;

                // Form cÅ© sá»­a Ä‘á»“ng thá»i SKU vÃ  Variant.
                // KhÃ´ng cho sá»­a chung náº¿u Variant cÃ³ nhiá»u SKU.
                if (countSkus(conn, variantId) > 1) {

                    throw new IllegalArgumentException(
                            "PhiÃªn báº£n cÃ³ nhiá»u SKU. "
                            + "Cáº§n cáº­p nháº­t báº±ng chá»©c nÄƒng quáº£n lÃ½ "
                            + "Variant riÃªng."
                    );
                }

                if (sku.getStockQuantity()
                        < state.reservedQuantity) {

                    throw new IllegalArgumentException(
                            "Tá»“n kho khÃ´ng Ä‘Æ°á»£c nhá» hÆ¡n "
                            + "sá»‘ lÆ°á»£ng Ä‘ang giá»¯ chá»—."
                    );
                }

                if (!sku.isActive()
                        && state.reservedQuantity > 0) {

                    throw new IllegalArgumentException(
                            "PhiÃªn báº£n Ä‘ang cÃ³ hÃ ng giá»¯ chá»—."
                    );
                }

                byte[] variantKey = state.variantKey;

                boolean attributesChanged = false;

                // Kiá»ƒm tra thay Ä‘á»•i thuá»™c tÃ­nh.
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
                                "Tá»• há»£p thuá»™c tÃ­nh Ä‘Ã£ tá»“n táº¡i."
                        );
                    }

                    if (attributesChanged
                            && hasVariantReferences(
                                    conn,
                                    variantId)) {

                        throw new IllegalArgumentException(
                                "KhÃ´ng thá»ƒ thay Ä‘á»•i cáº¥u hÃ¬nh "
                                + "phiÃªn báº£n Ä‘Ã£ phÃ¡t sinh giao dá»‹ch "
                                + "hoáº·c lá»‹ch sá»­ kho."
                        );
                    }

                    if (attributesChanged
                            && state.stockQuantity > 0) {

                        throw new IllegalArgumentException(
                                "KhÃ´ng thá»ƒ thay Ä‘á»•i thuá»™c tÃ­nh "
                                + "khi phiÃªn báº£n váº«n cÃ²n tá»“n kho."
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
                                "KhÃ´ng thá»ƒ cáº­p nháº­t Variant."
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
                                "KhÃ´ng thá»ƒ cáº­p nháº­t SKU."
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

                // Ghi lá»‹ch sá»­ náº¿u sá»‘ lÆ°á»£ng tá»“n kho thay Ä‘á»•i.
                if (state.stockQuantity
                        != sku.getStockQuantity()) {

                    recordInventoryMovement(
                            conn,
                            variantId,
                            "SET",
                            state.stockQuantity,
                            sku.getStockQuantity(),
                            "Äiá»u chá»‰nh tá»“n kho phiÃªn báº£n"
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
                    "KhÃ´ng thá»ƒ cáº­p nháº­t Variant vÃ  SKU.",
                    ex
            );

            if (ex.getErrorCode() == 2601
                    || ex.getErrorCode() == 2627) {

                throw new IllegalArgumentException(
                        "MÃ£ SKU hoáº·c phiÃªn báº£n bá»‹ trÃ¹ng.",
                        ex
                );
            }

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
                    "KhÃ´ng thá»ƒ kiá»ƒm tra mÃ£ SKU.",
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

                // Chuáº©n hÃ³a TEXT báº±ng SQL Server
                // Ä‘á»ƒ khá»›p quy táº¯c táº¡o key trong DB.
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

            // SQL HASHBYTES trÃªn NVARCHAR
            // sá»­ dá»¥ng dá»¯ liá»‡u UTF-16LE.
            return digest.digest(
                    canonical.getBytes(
                            StandardCharsets.UTF_16LE
                    )
            );

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException(
                    "KhÃ´ng thá»ƒ táº¡o Variant Key.",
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
                "KhÃ´ng thá»ƒ chuáº©n hÃ³a thuá»™c tÃ­nh."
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
                "KhÃ´ng tÃ¬m tháº¥y sáº£n pháº©m."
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
    static int countSkus(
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

    static int countOtherActiveSkus(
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

    private static int countByVariant(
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
                        "KhÃ´ng thá»ƒ ghi lá»‹ch sá»­ tá»“n kho."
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
                    "Product ID khÃ´ng há»£p lá»‡."
            );
        }

        if (sku.getSkuCode() == null
                || sku.getSkuCode().trim().isEmpty()
                || sku.getSkuCode().trim().length() > 100) {

            throw new IllegalArgumentException(
                    "MÃ£ SKU khÃ´ng há»£p lá»‡."
            );
        }

        validateMoney(
                sku.getPrice(),
                "GiÃ¡ bÃ¡n"
        );

        if (sku.getOriginalPrice() != null) {

            validateMoney(
                    sku.getOriginalPrice(),
                    "GiÃ¡ niÃªm yáº¿t"
            );
        }

        if (sku.getStockQuantity() < 0) {

            throw new IllegalArgumentException(
                    "Tá»“n kho khÃ´ng Ä‘Æ°á»£c Ã¢m."
            );
        }
    }

    private void validateMoney(
            double amount,
            String fieldName) {

        if (!Double.isFinite(amount)
                || amount < 0) {

            throw new IllegalArgumentException(
                    fieldName + " khÃ´ng há»£p lá»‡."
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
                        fieldName + " vÆ°á»£t giá»›i háº¡n."
                );
            }

        } catch (ArithmeticException ex) {

            throw new IllegalArgumentException(
                    fieldName + " pháº£i lÃ  sá»‘ VNÄ nguyÃªn.",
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
                    "Danh sÃ¡ch thuá»™c tÃ­nh khÃ´ng Ä‘Æ°á»£c null."
            );
        }

        Set<Integer> ids = new HashSet<>();

        for (SkuAttributeValue value : values) {

            if (value == null
                    || value.getAttributeId() <= 0
                    || !ids.add(value.getAttributeId())) {

                throw new IllegalArgumentException(
                        "Thuá»™c tÃ­nh khÃ´ng há»£p lá»‡ hoáº·c bá»‹ trÃ¹ng."
                );
            }

            int count = 0;

            if (value.getTextValue() != null) {

                String text = value.getTextValue().trim();

                if (text.isEmpty()
                        || text.length() > 255) {

                    throw new IllegalArgumentException(
                            "GiÃ¡ trá»‹ TEXT khÃ´ng há»£p lá»‡."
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
                            "GiÃ¡ trá»‹ NUMBER vÆ°á»£t sá»‘ chá»¯ sá»‘ tháº­p phÃ¢n.",
                            ex
                    );
                }

                if (number.precision() > 18) {

                    throw new IllegalArgumentException(
                            "GiÃ¡ trá»‹ NUMBER vÆ°á»£t giá»›i háº¡n."
                    );
                }

                count++;
            }

            if (value.getBooleanValue() != null) {

                count++;
            }

            if (count != 1) {

                throw new IllegalArgumentException(
                        "Má»—i thuá»™c tÃ­nh pháº£i cÃ³ Ä‘Ãºng "
                        + "má»™t kiá»ƒu giÃ¡ trá»‹."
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
                                    "Thiáº¿u thuá»™c tÃ­nh biáº¿n thá»ƒ báº¯t buá»™c."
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
                                "Kiá»ƒu dá»¯ liá»‡u thuá»™c tÃ­nh khÃ´ng há»£p lá»‡."
                        );
                    }
                }
            }
        }

        if (!allowed.containsAll(submitted.keySet())) {

            throw new IllegalArgumentException(
                    "Thuá»™c tÃ­nh khÃ´ng thuá»™c cáº¥u hÃ¬nh "
                    + "biáº¿n thá»ƒ cá»§a danh má»¥c."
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
                "KhÃ´ng thá»ƒ láº¥y ID vá»«a Ä‘Æ°á»£c táº¡o."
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
    // UC-20.1. A cancelled/expired order releases its unit. Keep sold/returned
    // units separate from open orders. No allocation column exists in this schema.
    private static final String ORDER_STATE =
            "MAX(CASE WHEN o.order_status IN ('CANCELLED','EXPIRED') THEN 0 "
            + "WHEN o.order_status IN ('PENDING_PAYMENT','PENDING_CONFIRMATION') "
            + "AND op.sku_code_snapshot IS NULL THEN 0 "
            + "WHEN o.order_status IN ('COMPLETED','RETURNED') THEN 1 ELSE 2 END)";

    public Map<Integer, String> getOrderStates(int productId) throws SQLException {
        String sql = "SELECT s.sku_id, " + ORDER_STATE
                + " FROM dbo.PRODUCT_VARIANT v JOIN dbo.PRODUCT_SKU s ON s.variant_id=v.variant_id "
                + "JOIN dbo.ORDER_PRODUCT op ON op.sku_id=s.sku_id "
                + "JOIN dbo.[ORDER] o ON o.order_id=op.order_id "
                + "WHERE (?=0 OR v.product_id=?) GROUP BY s.sku_id";
        Map<Integer, String> states = new LinkedHashMap<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            ps.setInt(2, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int state = rs.getInt(2);
                    if (state > 0) {
                        states.put(rs.getInt(1), state == 2 ? "ALLOCATED" : "HISTORY");
                    }
                }
            }
        }
        String history = "SELECT s.sku_id FROM dbo.PRODUCT_SKU s "
                + "JOIN dbo.PRODUCT_VARIANT v ON v.variant_id=s.variant_id "
                + "WHERE (?=0 OR v.product_id=?) AND (EXISTS (SELECT 1 FROM dbo.PRODUCT_REVIEW r WHERE r.sku_id=s.sku_id) "
                + "OR EXISTS (SELECT 1 FROM dbo.RETURN_REQUEST_PRODUCT t WHERE t.sku_id=s.sku_id))";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(history)) {
            ps.setInt(1, productId);
            ps.setInt(2, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) states.putIfAbsent(rs.getInt(1), "HISTORY");
            }
        }
        return states;
    }

    public Map<Integer, Boolean> getReferencedSkus(int productId) throws SQLException {
        String sql = "SELECT s.sku_id FROM dbo.PRODUCT_SKU s "
                + "JOIN dbo.PRODUCT_VARIANT v ON v.variant_id=s.variant_id "
                + "WHERE (?=0 OR v.product_id=?) AND ("
                + "EXISTS (SELECT 1 FROM dbo.ORDER_PRODUCT op WHERE op.sku_id=s.sku_id) "
                + "OR EXISTS (SELECT 1 FROM dbo.PRODUCT_REVIEW r WHERE r.sku_id=s.sku_id) "
                + "OR EXISTS (SELECT 1 FROM dbo.RETURN_REQUEST_PRODUCT r WHERE r.sku_id=s.sku_id))";
        Map<Integer, Boolean> referenced = new LinkedHashMap<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            ps.setInt(2, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) referenced.put(rs.getInt(1), true);
            }
        }
        return referenced;
    }

    public List<Integer> createPhysicalSkus(int productId, int variantId, List<String> codes,
            boolean active, int actorId, String ip) throws SQLException {
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Không có kết nối Database.");
            if (codes == null || codes.isEmpty() || codes.size() > 200) {
                throw new IllegalArgumentException("Nhập từ 1 đến 200 mã hàng vật lý, mỗi dòng một mã.");
            }
            List<String> normalized = new ArrayList<>();
            Set<String> unique = new HashSet<>();
            for (String input : codes) {
                String code = normalizePhysicalCode(input);
                if (!unique.add(code.toUpperCase(Locale.ROOT))) {
                    throw new IllegalArgumentException("Mã hàng vật lý bị trùng trong danh sách: " + code);
                }
                normalized.add(code);
            }
            conn.setAutoCommit(false);
            try {
                requireActiveAdmin(conn, actorId);
                checkVariant(conn, productId, variantId, true);
                List<Integer> ids = new ArrayList<>();
                for (String code : normalized) {
                    int id = writePhysicalSku(conn, variantId, null, code, active);
                    auditPhysicalSku(conn, actorId, id, variantId, code, active, true, ip);
                    ids.add(id);
                }
                conn.commit();
                return ids;
            } catch (SQLException | RuntimeException ex) {
                rollback(conn, ex);
                throw ex;
            }
        }
    }

    private String normalizePhysicalCode(String input) {
        String code = input == null ? "" : input.trim();
        if (code.isEmpty() || code.length() > 100 || code.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Mã hàng vật lý phải có từ 1 đến 100 ký tự và nằm trên một dòng.");
        }
        return code;
    }

    // UC-20.2 / UC-20.3. One physical unit. Only the variant owns price and stock.
    public int savePhysicalSku(int productId, int variantId, Integer skuId,
            String code, boolean active, String oldCode, boolean oldActive,
            int actorId, String ip) throws SQLException {
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Không có kết nối Database.");
            code = normalizePhysicalCode(code);
            conn.setAutoCommit(false);
            try {
                requireActiveAdmin(conn, actorId);
                int reserved = checkVariant(conn, productId, variantId, skuId == null || active);
                if (skuId != null) {
                    checkPhysicalChange(conn, variantId, skuId, oldCode, oldActive);
                    if (oldActive && !active) {
                        requireReservationCoverage(conn, variantId, skuId, reserved);
                    }
                }
                int id = writePhysicalSku(conn, variantId, skuId, code, active);
                auditPhysicalSku(conn, actorId, id, variantId, code, active, skuId == null, ip);
                conn.commit();
                return id;
            } catch (SQLException | RuntimeException ex) {
                rollback(conn, ex);
                throw ex;
            }
        }
    }

    private void auditPhysicalSku(Connection conn, int actorId, int skuId, int variantId,
            String code, boolean active, boolean created, String ip) throws SQLException {
        String sql = "INSERT INTO dbo.AUDIT_LOG "
                + "(actor_account_id,action,entity_type,entity_id,description,ip_address) "
                + "VALUES (?,?,'PRODUCT_SKU',?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, actorId);
            ps.setString(2, created ? "CREATE_SKU" : "UPDATE_SKU");
            ps.setInt(3, skuId);
            ps.setNString(4, "Variant #" + variantId + ", physical SKU " + code + ", active=" + active);
            ps.setString(5, ip);
            if (ps.executeUpdate() != 1) throw new SQLException("Không thể ghi nhật ký mã hàng vật lý.");
        }
    }

    static void requireActiveAdmin(Connection conn, int actorId) throws SQLException {
        String sql = "SELECT 1 FROM dbo.ACCOUNT a WITH (HOLDLOCK) "
                + "JOIN dbo.EMPLOYEE e WITH (HOLDLOCK) ON e.account_id=a.account_id "
                + "JOIN dbo.[ROLE] r WITH (HOLDLOCK) ON r.role_id=e.role_id "
                + "WHERE a.account_id=? AND r.role_name='ADMIN' AND a.is_active=1 "
                + "AND a.deleted_at IS NULL AND (a.locked_until IS NULL OR a.locked_until<=SYSDATETIME())";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, actorId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Tài khoản không còn quyền quản lý mã hàng vật lý.");
            }
        }
    }


    private int checkVariant(Connection conn, int productId, int variantId,
            boolean requireActive) throws SQLException {
        String sql = "SELECT v.reserved_quantity,v.is_active,p.is_active,b.is_active,c.is_active "
                + "FROM dbo.PRODUCT_VARIANT v WITH (UPDLOCK,HOLDLOCK) "
                + "JOIN dbo.PRODUCT p WITH (HOLDLOCK) ON p.product_id=v.product_id "
                + "JOIN dbo.BRAND b WITH (HOLDLOCK) ON b.brand_id=p.brand_id "
                + "JOIN dbo.CATEGORY c WITH (HOLDLOCK) ON c.category_id=p.category_id "
                + "WHERE v.product_id=? AND v.variant_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            ps.setInt(2, variantId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || (requireActive && (!rs.getBoolean(2) || !rs.getBoolean(3)
                        || !rs.getBoolean(4) || !rs.getBoolean(5)))) {
                    throw new IllegalArgumentException("Biến thể không hợp lệ hoặc đã ngừng kinh doanh.");
                }
                return rs.getInt(1);
            }
        }
    }

    private void checkPhysicalChange(Connection conn, int variantId, int skuId,
            String oldCode, boolean oldActive) throws SQLException {
        String current = "SELECT sku_code,is_active FROM dbo.PRODUCT_SKU WITH (UPDLOCK,HOLDLOCK) "
                + "WHERE variant_id=? AND sku_id=?";
        try (PreparedStatement ps = conn.prepareStatement(current)) {
            ps.setInt(1, variantId);
            ps.setInt(2, skuId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || !rs.getString(1).equals(oldCode) || rs.getBoolean(2) != oldActive) {
                    throw new IllegalArgumentException("SKU đã thay đổi hoặc không còn tồn tại. Hãy tải lại.");
                }
            }
        }
        checkOrderProtection(conn, skuId);
    }

    static void requireReservationCoverage(Connection conn, int variantId, int excludedSku,
            int reserved) throws SQLException {
        if (reserved <= 0) return;
        String sql = "SELECT COUNT(*) FROM dbo.PRODUCT_SKU s WITH (HOLDLOCK) "
                + "WHERE s.variant_id=? AND s.sku_id<>? AND s.is_active=1 "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.ORDER_PRODUCT op WITH (HOLDLOCK) "
                + "JOIN dbo.[ORDER] o WITH (HOLDLOCK) ON o.order_id=op.order_id "
                + "WHERE op.sku_id=s.sku_id AND o.order_status NOT IN ('CANCELLED','EXPIRED') "
                + "AND NOT (o.order_status IN ('PENDING_PAYMENT','PENDING_CONFIRMATION') "
                + "AND op.sku_code_snapshot IS NULL)) "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.PRODUCT_REVIEW r WITH (HOLDLOCK) WHERE r.sku_id=s.sku_id) "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.RETURN_REQUEST_PRODUCT r WITH (HOLDLOCK) WHERE r.sku_id=s.sku_id)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, variantId);
            ps.setInt(2, excludedSku);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int remaining = rs.getInt(1);
                if (remaining < reserved) {
                    throw new IllegalArgumentException("Không thể ngừng mã này: chỉ còn " + remaining
                            + " mã vật lý chưa gán, trong khi có " + reserved + " chiếc đang giữ chỗ.");
                }
            }
        }
    }

    static void checkOrderProtection(Connection conn, int skuId) throws SQLException {
        String history = "SELECT 1 FROM dbo.PRODUCT_REVIEW WITH (HOLDLOCK) WHERE sku_id=? "
                + "UNION ALL SELECT 1 FROM dbo.RETURN_REQUEST_PRODUCT WITH (HOLDLOCK) WHERE sku_id=?";
        try (PreparedStatement ps = conn.prepareStatement(history)) {
            ps.setInt(1, skuId);
            ps.setInt(2, skuId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) throw new IllegalArgumentException("SKU đã có đánh giá hoặc yêu cầu trả hàng.");
            }
        }
        String refs = "SELECT " + ORDER_STATE + " FROM dbo.ORDER_PRODUCT op WITH (HOLDLOCK) "
                + "JOIN dbo.[ORDER] o WITH (HOLDLOCK) ON o.order_id=op.order_id WHERE op.sku_id=?";
        try (PreparedStatement ps = conn.prepareStatement(refs)) {
            ps.setInt(1, skuId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    throw new IllegalArgumentException("SKU đã gán cho đơn hàng hoặc có lịch sử cần bảo vệ.");
                }
            }
        }
    }

    private int writePhysicalSku(Connection conn, int variantId, Integer skuId,
            String code, boolean active) throws SQLException {
        // UQ_PRODUCT_SKU_Code is the final uniqueness check, including concurrent submissions.
        String sql = skuId == null
                ? "INSERT INTO dbo.PRODUCT_SKU (sku_code,is_active,variant_id) VALUES (?,?,?)"
                : "UPDATE dbo.PRODUCT_SKU SET sku_code=?,is_active=? WHERE variant_id=? AND sku_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql,
                skuId == null ? Statement.RETURN_GENERATED_KEYS : Statement.NO_GENERATED_KEYS)) {
            ps.setString(1, code);
            ps.setBoolean(2, active);
            ps.setInt(3, variantId);
            if (skuId != null) ps.setInt(4, skuId);
            if (ps.executeUpdate() != 1) throw new SQLException("Không thể lưu SKU.");
            int id = skuId == null ? getGeneratedId(ps) : skuId;
            // VARCHAR(100) may lose characters under the database collation.
            try (PreparedStatement check = conn.prepareStatement(
                    "SELECT sku_code FROM dbo.PRODUCT_SKU WHERE sku_id=?")) {
                check.setInt(1, id);
                try (ResultSet rs = check.executeQuery()) {
                    if (!rs.next() || !code.equals(rs.getString(1))) {
                        throw new IllegalArgumentException("Mã SKU có ký tự Database không hỗ trợ.");
                    }
                }
            }
            return id;
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627) {
                throw new IllegalArgumentException("Mã SKU đã tồn tại.", ex);
            }
            throw ex;
        }
    }
}
