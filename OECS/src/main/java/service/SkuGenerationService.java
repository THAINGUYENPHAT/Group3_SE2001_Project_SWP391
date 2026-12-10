package service;

import db.DBContext;
import model.ProductSku;
import model.SkuAttributeValue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.util.*;

public class SkuGenerationService extends DBContext {

    private static final int MAX_COMBINATIONS = 200;
    private static final int MAX_SKU_CODE_LENGTH = 100;
    private static final int MAX_ATTRIBUTE_LENGTH = 255;

    // =========================================
    // 1. GENERATE PREVIEW
    // =========================================

    public List<ProductSku> generatePreview(
            int productId,
            Map<Integer, List<String>> options,
            String skuPrefix,
            double price,
            Double originalPrice,
            int stock,
            boolean active)
            throws SQLException {

        validateBasicInput(
                productId, options, skuPrefix,
                price, originalPrice, stock
        );

        try (Connection conn = getConnection()) {

            int categoryId
                    = getProductCategoryId(conn, productId);

            List<VariantConfig> configs
                    = loadVariantConfigs(conn, categoryId);

            if (configs.isEmpty()) {

                throw new IllegalArgumentException(
                        "Danh mục chưa cấu hình thuộc tính biến thể."
                );
            }

            List<VariantDimension> dimensions
                    = prepareDimensions(conn, configs, options);

            List<Map<Integer, NormalizedValue>> combinations
                    = new ArrayList<>();

            generateCombinations(
                    dimensions,
                    0,
                    new HashMap<>(),
                    combinations
            );

            Set<String> existingKeys
                    = loadExistingVariantKeys(conn, productId);

            Set<String> usedSkuCodes
                    = loadUsedSkuCodes(conn);

            List<ProductSku> preview = new ArrayList<>();

            String prefix = skuPrefix.trim();

            int nextSequence = 1;

            for (Map<Integer, NormalizedValue> combination
                    : combinations) {

                String combinationKey
                        = buildCombinationKey(combination);

                if (existingKeys.contains(combinationKey)) {
                    continue;
                }

                String skuCode;

                do {

                    skuCode = buildSkuCode(
                            prefix,
                            nextSequence++
                    );

                } while (usedSkuCodes.contains(
                        skuCode.toUpperCase(Locale.ROOT)
                ));

                usedSkuCodes.add(
                        skuCode.toUpperCase(Locale.ROOT)
                );

                ProductSku sku = new ProductSku(
                        0,
                        productId,
                        skuCode,
                        price,
                        stock
                );

                sku.setOriginalPrice(originalPrice);
                sku.setActive(active);
                sku.setVariantActive(active);
                sku.setReservedQuantity(0);

                List<Integer> attributeIds
                        = new ArrayList<>(combination.keySet());

                Collections.sort(attributeIds);

                for (Integer attributeId : attributeIds) {

                    NormalizedValue value
                            = combination.get(attributeId);

                    SkuAttributeValue attributeValue
                            = new SkuAttributeValue();

                    attributeValue.setAttributeId(attributeId);
                    attributeValue.setTextValue(value.textValue);
                    attributeValue.setNumericValue(value.numericValue);
                    attributeValue.setBooleanValue(value.booleanValue);

                    sku.getAttributeValues().add(attributeValue);
                }

                preview.add(sku);

                existingKeys.add(combinationKey);
            }

            return preview;
        }
    }

    // =========================================
    // 2. VALIDATE BASIC INPUT
    // =========================================

    private void validateBasicInput(
            int productId,
            Map<Integer, List<String>> options,
            String skuPrefix,
            double price,
            Double originalPrice,
            int stock) {

        if (productId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID không hợp lệ."
            );
        }

        if (options == null || options.isEmpty()) {

            throw new IllegalArgumentException(
                    "Chưa chọn thuộc tính để tạo phiên bản."
            );
        }

        if (skuPrefix == null
                || skuPrefix.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Tiền tố mã SKU không được để trống."
            );
        }

        if (skuPrefix.trim().length() > 95) {

            throw new IllegalArgumentException(
                    "Tiền tố SKU quá dài."
            );
        }

        validateMoney(price, "Giá bán");

        if (originalPrice != null) {

            validateMoney(
                    originalPrice,
                    "Giá niêm yết"
            );
        }

        if (stock < 0) {

            throw new IllegalArgumentException(
                    "Tồn kho không được âm."
            );
        }
    }

    // =========================================
    // 3. VALIDATE MONEY
    // =========================================

    private void validateMoney(
            double amount,
            String fieldName) {

        if (!Double.isFinite(amount) || amount < 0) {

            throw new IllegalArgumentException(
                    fieldName + " không hợp lệ."
            );
        }

        BigDecimal decimal;

        try {

            decimal = BigDecimal.valueOf(amount)
                    .setScale(0, RoundingMode.UNNECESSARY);

        } catch (ArithmeticException ex) {

            throw new IllegalArgumentException(
                    fieldName + " phải là số VNĐ nguyên."
            );
        }

        if (decimal.precision() > 16) {

            throw new IllegalArgumentException(
                    fieldName + " vượt giới hạn SQL."
            );
        }
    }

    // =========================================
    // 4. GET PRODUCT CATEGORY ID
    // =========================================

    private int getProductCategoryId(
            Connection conn,
            int productId)
            throws SQLException {

        String sql
                = "SELECT category_id, is_active "
                + "FROM dbo.PRODUCT "
                + "WHERE product_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    throw new IllegalArgumentException(
                            "Không tìm thấy sản phẩm."
                    );
                }

                if (!rs.getBoolean("is_active")) {

                    throw new IllegalArgumentException(
                            "Sản phẩm đã ngừng kinh doanh. "
                            + "Không thể tạo phiên bản."
                    );
                }

                return rs.getInt("category_id");
            }
        }
    }

    // =========================================
    // 5. LOAD VARIANT CONFIGS
    // =========================================

    private List<VariantConfig> loadVariantConfigs(
            Connection conn,
            int categoryId)
            throws SQLException {

        List<VariantConfig> configs = new ArrayList<>();

        String sql
                = "SELECT ca.attribute_id, "
                + "ca.is_required, "
                + "a.attribute_name, "
                + "a.data_type "
                + "FROM dbo.CATEGORY_ATTRIBUTE ca "
                + "JOIN dbo.ATTRIBUTE a "
                + "ON a.attribute_id = ca.attribute_id "
                + "WHERE ca.category_id = ? "
                + "AND ca.attribute_type IN ('VARIANT', 'BOTH') "
                + "AND a.is_active = 1 "
                + "ORDER BY ca.display_order, ca.attribute_id";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, categoryId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    configs.add(new VariantConfig(
                            rs.getInt("attribute_id"),
                            rs.getString("attribute_name"),
                            rs.getString("data_type"),
                            rs.getBoolean("is_required")
                    ));
                }
            }
        }

        return configs;
    }

    // =========================================
    // 6. PREPARE DIMENSIONS
    // =========================================

    private List<VariantDimension> prepareDimensions(
            Connection conn,
            List<VariantConfig> configs,
            Map<Integer, List<String>> options)
            throws SQLException {

        Map<Integer, VariantConfig> allowed
                = new HashMap<>();

        for (VariantConfig config : configs) {

            allowed.put(config.attributeId, config);
        }

        for (Integer attributeId : options.keySet()) {

            if (attributeId == null
                    || !allowed.containsKey(attributeId)) {

                throw new IllegalArgumentException(
                        "Thuộc tính không thuộc cấu hình biến thể: "
                        + attributeId
                );
            }
        }

        List<VariantDimension> dimensions = new ArrayList<>();

        long combinationCount = 1;

        for (VariantConfig config : configs) {

            List<String> rawValues
                    = options.get(config.attributeId);

            if (rawValues == null || rawValues.isEmpty()) {

                if (config.required) {

                    throw new IllegalArgumentException(
                            "Thiếu thuộc tính bắt buộc: "
                            + config.attributeName
                    );
                }

                continue;
            }

            List<NormalizedValue> normalized
                    = new ArrayList<>();

            Set<String> uniqueValues = new HashSet<>();

            for (String rawValue : rawValues) {

                NormalizedValue value
                        = normalizeValue(conn, config, rawValue);

                if (uniqueValues.add(value.canonicalValue)) {

                    normalized.add(value);
                }
            }

            if (normalized.isEmpty()) {

                if (config.required) {

                    throw new IllegalArgumentException(
                            "Thiếu giá trị: " + config.attributeName
                    );
                }

                continue;
            }

            if (combinationCount
                    > MAX_COMBINATIONS / normalized.size()) {

                throw new IllegalArgumentException(
                        "Số tổ hợp vượt giới hạn "
                        + MAX_COMBINATIONS + " phiên bản/lần."
                );
            }

            combinationCount *= normalized.size();

            dimensions.add(new VariantDimension(
                    config.attributeId,
                    normalized
            ));
        }

        if (dimensions.isEmpty()) {

            throw new IllegalArgumentException(
                    "Không có giá trị biến thể hợp lệ."
            );
        }

        return dimensions;
    }

    // =========================================
    // 7. NORMALIZE ATTRIBUTE VALUE
    // =========================================

    private NormalizedValue normalizeValue(
            Connection conn,
            VariantConfig config,
            String rawValue)
            throws SQLException {

        if (rawValue == null || rawValue.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Giá trị không được trống: "
                    + config.attributeName
            );
        }

        String value = rawValue.trim();

        if ("TEXT".equals(config.dataType)) {

            if (value.length() > MAX_ATTRIBUTE_LENGTH) {

                throw new IllegalArgumentException(
                        "Giá trị vượt 255 ký tự: "
                        + config.attributeName
                );
            }

            return new NormalizedValue(
                    value,
                    null,
                    null,
                    "T:" + normalizeText(conn, value)
            );
        }

        if ("NUMBER".equals(config.dataType)) {

            BigDecimal number;

            try {

                number = new BigDecimal(value)
                        .setScale(
                                4,
                                RoundingMode.UNNECESSARY
                        );

            } catch (NumberFormatException
                    | ArithmeticException ex) {

                throw new IllegalArgumentException(
                        "Giá trị NUMBER không hợp lệ: "
                        + config.attributeName,
                        ex
                );
            }

            if (number.precision() > 18) {

                throw new IllegalArgumentException(
                        "Giá trị vượt DECIMAL(18,4)."
                );
            }

            return new NormalizedValue(
                    null,
                    number,
                    null,
                    "N:" + number.stripTrailingZeros()
                            .toPlainString()
            );
        }

        if ("BOOLEAN".equals(config.dataType)) {

            boolean booleanValue;

            if ("true".equalsIgnoreCase(value)
                    || "1".equals(value)
                    || "Có".equalsIgnoreCase(value)) {

                booleanValue = true;

            } else if ("false".equalsIgnoreCase(value)
                    || "0".equals(value)
                    || "Không".equalsIgnoreCase(value)) {

                booleanValue = false;

            } else {

                throw new IllegalArgumentException(
                        "Giá trị BOOLEAN không hợp lệ: "
                        + config.attributeName
                );
            }

            return new NormalizedValue(
                    null,
                    null,
                    booleanValue,
                    booleanValue ? "B:1" : "B:0"
            );
        }

        throw new IllegalArgumentException(
                "Kiểu thuộc tính không hợp lệ: "
                + config.attributeName
        );
    }

    private String normalizeText(
            Connection conn,
            String value)
            throws SQLException {

        String sql
                = "SELECT UPPER("
                + "LTRIM(RTRIM(CAST(? AS NVARCHAR(255)))))";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setNString(1, value);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getString(1);
                }
            }
        }

        throw new SQLException(
                "Không thể chuẩn hóa giá trị TEXT."
        );
    }

    // =========================================
    // 8. GENERATE COMBINATIONS
    // =========================================

    private void generateCombinations(
            List<VariantDimension> dimensions,
            int index,
            Map<Integer, NormalizedValue> current,
            List<Map<Integer, NormalizedValue>> results) {

        if (index == dimensions.size()) {

            results.add(new HashMap<>(current));

            return;
        }

        VariantDimension dimension = dimensions.get(index);

        for (NormalizedValue value : dimension.values) {

            current.put(dimension.attributeId, value);

            generateCombinations(
                    dimensions,
                    index + 1,
                    current,
                    results
            );
        }

        current.remove(dimension.attributeId);
    }

    // =========================================
    // 9. LOAD EXISTING PRODUCT VARIANTS
    // =========================================

    private Set<String> loadExistingVariantKeys(
            Connection conn,
            int productId)
            throws SQLException {

        Map<Integer, Map<Integer, NormalizedValue>> byVariant
                = new HashMap<>();

        String sql
                = "SELECT pv.variant_id, "
                + "av.attribute_id, "
                + "av.text_value, "
                + "av.numeric_value, "
                + "av.boolean_value, "
                + "UPPER(LTRIM(RTRIM(av.text_value))) "
                + "AS normalized_text "
                + "FROM dbo.PRODUCT_VARIANT pv "
                + "LEFT JOIN dbo.VARIANT_ATTRIBUTE_VALUE av "
                + "ON av.variant_id = pv.variant_id "
                + "WHERE pv.product_id = ? "
                + "ORDER BY pv.variant_id, av.attribute_id";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    int variantId = rs.getInt("variant_id");

                    Map<Integer, NormalizedValue> attributes
                            = byVariant.computeIfAbsent(
                                    variantId,
                                    key -> new HashMap<>()
                            );

                    int attributeId = rs.getInt("attribute_id");

                    if (rs.wasNull()) {
                        continue;
                    }

                    String textValue
                            = rs.getString("text_value");

                    BigDecimal numericValue
                            = rs.getBigDecimal("numeric_value");

                    boolean bit = rs.getBoolean("boolean_value");

                    Boolean booleanValue
                            = rs.wasNull() ? null : bit;

                    String canonical;

                    if (textValue != null) {

                        canonical = "T:"
                                + rs.getString("normalized_text");

                    } else if (numericValue != null) {

                        canonical = "N:"
                                + numericValue.stripTrailingZeros()
                                        .toPlainString();

                    } else if (booleanValue != null) {

                        canonical
                                = booleanValue ? "B:1" : "B:0";

                    } else {

                        continue;
                    }

                    attributes.put(
                            attributeId,
                            new NormalizedValue(
                                    textValue,
                                    numericValue,
                                    booleanValue,
                                    canonical
                            )
                    );
                }
            }
        }

        Set<String> keys = new HashSet<>();

        for (Map<Integer, NormalizedValue> attributes
                : byVariant.values()) {

            keys.add(buildCombinationKey(attributes));
        }

        return keys;
    }

    // =========================================
    // 10. BUILD COMBINATION KEY
    // =========================================

    private String buildCombinationKey(
            Map<Integer, NormalizedValue> attributes) {

        List<Integer> ids
                = new ArrayList<>(attributes.keySet());

        Collections.sort(ids);

        StringBuilder key = new StringBuilder();

        for (Integer attributeId : ids) {

            String value
                    = attributes.get(attributeId).canonicalValue;

            key.append(attributeId)
                    .append(':')
                    .append(value.length())
                    .append(':')
                    .append(value)
                    .append(';');
        }

        return key.toString();
    }

    // =========================================
    // 11. LOAD USED SKU CODES
    // =========================================

    private Set<String> loadUsedSkuCodes(
            Connection conn)
            throws SQLException {

        Set<String> codes = new HashSet<>();

        String sql
                = "SELECT sku_code FROM dbo.PRODUCT_SKU";

        try (PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                String code = rs.getString("sku_code");

                if (code != null) {

                    codes.add(
                            code.toUpperCase(Locale.ROOT)
                    );
                }
            }
        }

        return codes;
    }

    // =========================================
    // 12. BUILD SKU CODE
    // =========================================

    private String buildSkuCode(
            String prefix,
            int sequence) {

        String code = prefix
                + "-"
                + String.format(
                        Locale.ROOT,
                        "%03d",
                        sequence
                );

        if (code.length() > MAX_SKU_CODE_LENGTH) {

            throw new IllegalArgumentException(
                    "Mã SKU vượt giới hạn 100 ký tự."
            );
        }

        return code;
    }

    // =========================================
    // 13. INNER CLASSES
    // =========================================

    private static class VariantConfig {

        private final int attributeId;
        private final String attributeName;
        private final String dataType;
        private final boolean required;

        private VariantConfig(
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

    private static class VariantDimension {

        private final int attributeId;

        private final List<NormalizedValue> values;

        private VariantDimension(
                int attributeId,
                List<NormalizedValue> values) {

            this.attributeId = attributeId;
            this.values = values;
        }
    }

    private static class NormalizedValue {

        private final String textValue;
        private final BigDecimal numericValue;
        private final Boolean booleanValue;
        private final String canonicalValue;

        private NormalizedValue(
                String textValue,
                BigDecimal numericValue,
                Boolean booleanValue,
                String canonicalValue) {

            this.textValue = textValue;
            this.numericValue = numericValue;
            this.booleanValue = booleanValue;
            this.canonicalValue = canonicalValue;
        }
    }
}