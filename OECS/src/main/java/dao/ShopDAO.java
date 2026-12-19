package dao;

import db.DBContext;

import model.Brand;
import model.Category;
import model.Product;
import model.ProductImage;
import model.ProductVariant;
import model.ProductSpec;
import model.SkuAttributeValue;

import java.math.BigDecimal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.text.Normalizer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import java.util.logging.Level;
import java.util.logging.Logger;

public class ShopDAO extends DBContext {

    private static final String PRODUCT_COLUMNS =
            "p.product_id, "
                + "p.product_name, "
                + "p.description, "
                + "p.created_at, "
                + "p.image_url, "
                + "p.model_code, "
                + "p.is_active AS product_active, "
                + "p.is_archived AS product_archived, "
                + "c.category_id, "
                + "c.category_name, "
                + "b.brand_id, "
                + "b.brand_name ";

    private static final Logger LOGGER
            = Logger.getLogger(ShopDAO.class.getName());

    // =====================================================
    // 1. GET CATALOG PRODUCTS
    // =====================================================
    public List<Product> getCatalogProducts() {

        return getFilteredCatalog(
                null,
                null,
                null,
                null,
                null
        );
    }

    // =====================================================
    // 2. GET PRODUCT DETAIL
    // =====================================================
    public Product getProductDetail(int productId) {

        String sql
                = "SELECT "
                + PRODUCT_COLUMNS
                + "FROM dbo.PRODUCT p, dbo.CATEGORY c, dbo.BRAND b "
                + "WHERE p.category_id = c.category_id "
                + "AND p.brand_id = b.brand_id "
                + "AND p.product_id = ? "
                + "AND p.is_archived = 0 "
                + "AND c.is_active = 1 "
                + "AND b.is_active = 1";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    Product product = mapProduct(rs);

                    return product;
                }
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi lấy chi tiết sản phẩm",
                    ex
            );
            throw new IllegalStateException("Không thể tải dữ liệu sản phẩm.", ex);

        }

        return null;
    }

    // =====================================================
    // 3. GET PRODUCT VARIANTS
    // =====================================================
    public List<ProductVariant> getProductVariants(
            int productId) {

        return loadVariants(productId, false);
    }

    // Trang quản trị vẫn đọc trạng thái gốc của phiên bản.
    public List<ProductVariant> getShopVariants(int productId) {
        return loadVariants(productId, true);
    }

    private List<ProductVariant> loadVariants(int productId, boolean storefront) {
        List<ProductVariant> variants = new ArrayList<>();
        // Cùng điều kiện với CartDAO. Không lọc bỏ các phiên bản ngừng bán.
        String activeColumn = storefront
                ? "CASE WHEN v.is_active = 1 AND EXISTS ("
                    + "SELECT 1 FROM dbo.PRODUCT_SKU s "
                    + "WHERE s.variant_id = v.variant_id AND s.is_active = 1"
                    + ") THEN 1 ELSE 0 END AS is_active "
                : "v.is_active AS is_active ";

        String sql
                = "SELECT "
                + "variant_id, "
                + "product_id, "
                + "price, "
                + "original_price, "
                + "stock_quantity, "
                
                + "defective_quantity, "
                + activeColumn
                + "FROM dbo.PRODUCT_VARIANT v "
                + "WHERE product_id = ? "
                + "ORDER BY is_active DESC, "
                + "price ASC, variant_id ASC";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            Map<Integer, ProductVariant> variantMap
                    = new LinkedHashMap<>();

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    ProductVariant variant = new ProductVariant();

                    variant.setVariantId(
                            rs.getInt("variant_id")
                    );

                    variant.setProductId(
                            rs.getInt("product_id")
                    );

                    variant.setPrice(
                            rs.getDouble("price")
                    );

                    BigDecimal originalPrice
                            = rs.getBigDecimal("original_price");

                    if (originalPrice != null) {

                        variant.setOriginalPrice(
                                originalPrice.doubleValue()
                        );
                    }

                    variant.setStockQuantity(
                            rs.getInt("stock_quantity")
                    );

                    variant.setReservedQuantity(
                            0
                    );
                    variant.setDefectiveQuantity(
                            rs.getInt("defective_quantity")
                    );

                    variant.setActive(
                            rs.getBoolean("is_active")
                    );

                    variants.add(variant);

                    variantMap.put(
                            variant.getVariantId(),
                            variant
                    );
                }
            }

            if (!variantMap.isEmpty()) {

                loadVariantAttributeValues(
                        conn,
                        productId,
                        variantMap
                );
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi lấy danh sách phiên bản sản phẩm",
                    ex
            );

            throw new IllegalStateException(
                    "Không thể tải phiên bản sản phẩm",
                    ex
            );
        }

        return variants;
    }

    /** One representative storefront variant per product, with its own attribute values. */
    public Map<Integer, ProductVariant> getCatalogTitleVariants(List<Product> products) {
        Map<Integer, ProductVariant> result = new LinkedHashMap<>();
        if (products == null || products.isEmpty()) return result;
        String marks = String.join(",", java.util.Collections.nCopies(products.size(), "?"));
        String sql = "SELECT v.variant_id,v.product_id,v.price,v.stock_quantity,v.defective_quantity "
                + "FROM dbo.PRODUCT_VARIANT v WHERE v.is_active=1 AND v.product_id IN (" + marks + ") "
                + "AND EXISTS (SELECT 1 FROM dbo.PRODUCT_SKU s WHERE s.variant_id=v.variant_id AND s.is_active=1) "
                + "ORDER BY v.product_id,CASE WHEN v.stock_quantity>v.defective_quantity THEN 0 ELSE 1 END,"
                + "v.price,v.variant_id";
        Map<Integer, ProductVariant> byId = new LinkedHashMap<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < products.size(); i++) ps.setInt(i + 1, products.get(i).getProductId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int productId = rs.getInt("product_id");
                    if (result.containsKey(productId)) continue;
                    ProductVariant v = new ProductVariant();
                    v.setVariantId(rs.getInt("variant_id"));
                    v.setProductId(productId);
                    v.setPrice(rs.getDouble("price"));
                    v.setStockQuantity(rs.getInt("stock_quantity"));
                    v.setDefectiveQuantity(rs.getInt("defective_quantity"));
                    v.setActive(true);
                    result.put(productId, v);
                    byId.put(v.getVariantId(), v);
                }
            }
            if (byId.isEmpty()) return result;
            String ids = String.join(",", java.util.Collections.nCopies(byId.size(), "?"));
            String attrs = "SELECT v.variant_id,v.attribute_id,a.attribute_name,a.data_type,a.unit,"
                    + "v.text_value,v.numeric_value,v.boolean_value FROM dbo.VARIANT_ATTRIBUTE_VALUE v,dbo.ATTRIBUTE a "
                    + "WHERE a.attribute_id=v.attribute_id AND v.variant_id IN (" + ids + ") "
                    + "ORDER BY v.variant_id,v.attribute_id";
            try (PreparedStatement values = c.prepareStatement(attrs)) {
                int i = 1;
                for (Integer id : byId.keySet()) values.setInt(i++, id);
                try (ResultSet rs = values.executeQuery()) {
                    while (rs.next()) {
                        SkuAttributeValue a = new SkuAttributeValue();
                        a.setAttributeId(rs.getInt("attribute_id"));
                        a.setAttributeName(rs.getString("attribute_name"));
                        a.setDataType(rs.getString("data_type"));
                        a.setUnit(rs.getString("unit"));
                        a.setTextValue(rs.getString("text_value"));
                        a.setNumericValue(rs.getBigDecimal("numeric_value"));
                        boolean flag = rs.getBoolean("boolean_value");
                        if (!rs.wasNull()) a.setBooleanValue(flag);
                        byId.get(rs.getInt("variant_id")).getAttributeValues().add(a);
                    }
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Không thể tải cấu hình sản phẩm.", ex);
        }
        return result;
    }

    // =====================================================
    // 4. LOAD VARIANT ATTRIBUTE VALUES
    // =====================================================
    private void loadVariantAttributeValues(
            Connection conn,
            int productId,
            Map<Integer, ProductVariant> variantMap)
            throws SQLException {

        String sql
                = "SELECT "
                + "v.variant_id, "
                + "v.attribute_id, "
                + "a.attribute_name, "
                + "a.data_type, "
                + "a.unit, "
                + "v.text_value, "
                + "v.numeric_value, "
                + "v.boolean_value "
                + "FROM VARIANT_ATTRIBUTE_VALUE v, dbo.PRODUCT_VARIANT pv, ATTRIBUTE a "
                + "WHERE v.variant_id = pv.variant_id "
                + "AND v.attribute_id = a.attribute_id "
                + "AND pv.product_id = ? "
                + "ORDER BY v.variant_id, v.attribute_id";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    int variantId
                            = rs.getInt("variant_id");

                    ProductVariant variant
                            = variantMap.get(variantId);

                    if (variant != null) {
                        SkuAttributeValue value
                                = new SkuAttributeValue();

                        value.setAttributeId(
                                rs.getInt("attribute_id")
                        );

                        value.setAttributeName(
                                rs.getString("attribute_name")
                        );

                        value.setDataType(
                                rs.getString("data_type")
                        );

                        value.setUnit(
                                rs.getString("unit")
                        );

                        value.setTextValue(
                                rs.getString("text_value")
                        );

                        value.setNumericValue(
                                rs.getBigDecimal("numeric_value")
                        );

                        boolean bit
                                = rs.getBoolean("boolean_value");

                        if (!rs.wasNull()) {

                            value.setBooleanValue(bit);
                        }

                        variant.getAttributeValues().add(value);
                    }
                }
            }
        }
    }

    // =====================================================
    // 5. GET PRODUCT SPECIFICATIONS
    // =====================================================
    public Map<Integer, ProductSpec> getCategorySpecDefinitions(int categoryId) {
        Map<Integer, ProductSpec> definitions = new LinkedHashMap<>();
        String sql = "SELECT a.attribute_id, a.attribute_name, a.unit, "
                + "ca.group_name, ca.display_order "
                + "FROM dbo.CATEGORY_ATTRIBUTE ca, dbo.ATTRIBUTE a "
                + "WHERE ca.attribute_id = a.attribute_id AND ca.category_id = ? "
                + "ORDER BY ca.display_order, a.attribute_id";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("attribute_id");
                    definitions.put(id, new ProductSpec(0, id, rs.getString("attribute_name"),
                            null, null, null, rs.getString("group_name"),
                            rs.getString("unit"), rs.getInt("display_order")));
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Cannot load specification definitions", ex);
        }
        return definitions;
    }

    /** Loads specifications for the visible catalog page in one query. */
    public Map<Integer, List<ProductSpec>> getCatalogSpecs(List<Product> products) {
        Map<Integer, List<ProductSpec>> specs = new LinkedHashMap<>();
        if (products.isEmpty()) return specs;
        String placeholders = String.join(",", java.util.Collections.nCopies(products.size(), "?"));
        String sql = "SELECT ps.product_id, a.attribute_id, a.attribute_name, ps.value "
                + "FROM dbo.PRODUCT_SPECIFICATION ps, dbo.ATTRIBUTE a "
                + "WHERE ps.attribute_id = a.attribute_id AND ps.product_id IN (" + placeholders + ") "
                + "ORDER BY ps.product_id, a.attribute_id";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < products.size(); i++) ps.setInt(i + 1, products.get(i).getProductId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int productId = rs.getInt("product_id");
                    specs.computeIfAbsent(productId, key -> new ArrayList<>()).add(
                            new ProductSpec(rs.getInt("attribute_id"), rs.getString("attribute_name"),
                                    rs.getString("value")));
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Cannot load catalog specifications", ex);
        }
        return specs;
    }

    public List<ProductSpec> getProductSpecs(
            int productId) {

        List<ProductSpec> specs = new ArrayList<>();

        String sql
                = "SELECT "
                + "a.attribute_id, a.attribute_name, "
                + "ps.value "
                + "FROM PRODUCT_SPECIFICATION ps, ATTRIBUTE a "
                + "WHERE ps.attribute_id = a.attribute_id "
                + "AND ps.product_id = ? "
                + "ORDER BY a.attribute_name";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    specs.add(
                            new ProductSpec(
                                    rs.getInt("attribute_id"),
                                    rs.getString("attribute_name"),
                                    rs.getString("value")
                            )
                    );
                }
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi lấy thông số kỹ thuật",
                    ex
            );
            throw new IllegalStateException("Không thể tải dữ liệu sản phẩm.", ex);

        }

        return specs;
    }

    // =====================================================
    // 6. GET PRODUCT IMAGES
    // =====================================================
    public Map<Integer, List<ProductImage>> getAllProductImages(int productId) {
        Map<Integer, List<ProductImage>> images = new LinkedHashMap<>();
        String sql = "SELECT image_id, product_id, variant_id, image_url, "
                + "is_primary, display_order, alt_text FROM dbo.PRODUCT_IMAGES "
                + "WHERE product_id = ? ORDER BY variant_id, is_primary DESC, display_order, image_id";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Integer variantId = (Integer) rs.getObject("variant_id");
                    images.computeIfAbsent(variantId, key -> new ArrayList<>())
                            .add(mapProductImage(rs));
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Cannot load product images", ex);
        }
        return images;
    }

    public List<ProductImage> getProductImages(
            int productId) {

        List<ProductImage> images = new ArrayList<>();

        String sql
                = "SELECT "
                + "image_id, "
                + "product_id, "
                + "image_url, "
                + "is_primary, "
                + "display_order, "
                + "alt_text "
                + "FROM PRODUCT_IMAGES "
                + "WHERE product_id = ? "
                + "AND variant_id IS NULL "
                + "ORDER BY is_primary DESC, "
                + "display_order ASC, "
                + "image_id ASC";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    images.add(mapProductImage(rs));
                }
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi lấy gallery sản phẩm",
                    ex
            );
            throw new IllegalStateException("Không thể tải dữ liệu sản phẩm.", ex);

        }

        return images;
    }

    // =====================================================
    // 7. GET VARIANT IMAGES BY PRODUCT
    // =====================================================
    public Map<Integer, List<ProductImage>>
            getVariantImagesByProduct(int productId) {

        Map<Integer, List<ProductImage>> result
                = new LinkedHashMap<>();

        String sql
                = "SELECT "
                + "pi.image_id, "
                + "pi.product_id, "
                + "pi.variant_id, "
                + "pi.image_url, "
                + "pi.is_primary, "
                + "pi.display_order, "
                + "pi.alt_text "
                + "FROM PRODUCT_IMAGES pi, dbo.PRODUCT_VARIANT v "
                + "WHERE pi.variant_id = v.variant_id "
                + "AND pi.product_id = v.product_id "
                + "AND pi.product_id = ? "
                + "ORDER BY pi.variant_id, "
                + "pi.is_primary DESC, "
                + "pi.display_order ASC, "
                + "pi.image_id ASC";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    int variantId
                            = rs.getInt("variant_id");

                    ProductImage image
                            = mapProductImage(rs);

                    result.computeIfAbsent(
                            variantId,
                            key -> new ArrayList<>()
                    ).add(image);
                }
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi lấy ảnh riêng của phiên bản",
                    ex
            );
            throw new IllegalStateException("Không thể tải dữ liệu sản phẩm.", ex);

        }

        return result;
    }

    private ProductImage mapProductImage(ResultSet rs)
            throws SQLException {

        ProductImage image = new ProductImage(
                rs.getInt("image_id"),
                rs.getInt("product_id"),
                rs.getString("image_url")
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

        return image;
    }

    // =====================================================
    // 8. REMOVE ACCENTS
    // =====================================================
    private static String removeAccents(String text) {

        if (text == null) {
            return "";
        }

        return Normalizer.normalize(
                text,
                Normalizer.Form.NFD
        )
                .replaceAll(
                        "\\p{InCombiningDiacriticalMarks}+",
                        ""
                )
                .replace('đ', 'd')
                .replace('Đ', 'd')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    // =====================================================
    // 9. NORMALIZE SEARCH QUERY
    // =====================================================
    private static String normalizeUserQuery(
            String rawKeyword) {

        String keyword = removeAccents(rawKeyword);

        if (keyword.isEmpty()) {
            return "";
        }

        return keyword
                .replace(
                        "sac dien thoai",
                        "sac"
                )
                .replace(
                        "cap dien thoai",
                        "cap"
                )
                .replace(
                        "balo laptop",
                        "balo"
                )
                .replace(
                        "tui laptop",
                        "balo"
                )
                .replaceAll("\\s+", " ")
                .trim();
    }

    // =====================================================
    // 10. CATEGORY SYNONYMS
    // =====================================================
    private String getCategorySynonyms(
            String categoryName) {

        if ("smartphone".equals(categoryName) || "dien thoai".equals(categoryName)) {
            return "dien thoai smartphone "
                    + "di dong phone dt";
        } else if ("dong ho thong minh".equals(categoryName)) {
            return "dong ho thong minh "
                    + "smartwatch watch";
        } else if ("tai nghe".equals(categoryName)) {
            return "tai nghe headphone "
                    + "earphone airpods buds";
        } else if ("sac dien thoai".equals(categoryName)) {
            return "sac cu sac adapter "
                    + "charger fast charger";
        } else if ("cap sac".equals(categoryName)) {
            return "cap sac day sac "
                    + "day cap cable";
        } else if ("laptop van phong".equals(categoryName)) {
            return "laptop may tinh "
                    + "xach tay van phong";
        } else if ("laptop gaming".equals(categoryName)) {
            return "laptop may tinh "
                    + "xach tay gaming";
        } else if ("balo laptop".equals(categoryName)) {
            return "balo tui chong soc backpack";
        } else if ("chuot".equals(categoryName)) {
            return "chuot mouse";
        } else if ("ban phim".equals(categoryName)) {
            return "ban phim keyboard";
        } else if ("may anh".equals(categoryName) || "may anh mirrorless".equals(categoryName) || "may anh compact".equals(categoryName)) {
            return categoryName
                    + " may anh camera mirrorless compact";
        } else {
            return categoryName;
        }
    }

    // =====================================================
    // 11. CALCULATE SEARCH MATCH SCORE
    // =====================================================
    private int calculateMatchScore(
            Product product,
            String normalizedQuery) {

        if (normalizedQuery == null
                || normalizedQuery.isEmpty()) {

            return 0;
        }

        String[] queryWords
                = normalizedQuery.split(" ");

        String categoryName
                = product.getCategory() != null
                ? removeAccents(
                        product.getCategory().getCategoryName()
                )
                : "";

        String brandName
                = product.getBrand() != null
                ? removeAccents(
                        product.getBrand().getBrandName()
                )
                : "";

        String productName
                = removeAccents(
                        product.getProductName()
                );

        String cleanName
                = "balo laptop".equals(categoryName)
                ? productName
                        .replace("laptop", "")
                        .replaceAll("\\s+", " ")
                        .trim()
                : productName;

        String searchableText
                = (cleanName + " "
                        + getCategorySynonyms(categoryName)
                        + " "
                        + brandName).trim();

        String[] searchableTokens
                = searchableText.split(" ");

        String[] nameTokens
                = cleanName.split(" ");

        int score = 0;

        for (String word : queryWords) {

            boolean matched = false;

            for (int i = 0; i < searchableTokens.length && !matched; i++) {
                String token = searchableTokens[i];
                if (token.equals(word)) {
                    score += 30;
                    matched = true;
                } else if (token.startsWith(word)) {
                    score += 20;
                    matched = true;
                } else if (word.length() >= 3 && token.contains(word)) {
                    score += 10;
                    matched = true;
                }
            }
            if (!matched) {
                return 0;
            }
            boolean nameMatched = false;
            for (int i = 0; i < nameTokens.length && !nameMatched; i++) {
                String token = nameTokens[i];
                nameMatched = token.startsWith(word)
                        || (word.length() >= 3 && token.contains(word));
            }
            if (nameMatched) {
                score += 25;
            }
        }

        if (cleanName.contains(normalizedQuery)) {
            score += 50;
        }

        if (!"sac dien thoai".equals(categoryName)
                && !"cap sac".equals(categoryName)
                && !"balo laptop".equals(categoryName)) {

            score += 15;
        }

        return score;
    }

    // =====================================================
    // 12. SEARCH PRODUCTS
    // =====================================================
    public static boolean isSearchable(String keyword) {
        return keyword != null && !normalizeUserQuery(keyword).isEmpty();
    }

    public List<Product> searchProducts(
            String keyword) {

        if (keyword == null
                || keyword.trim().isEmpty()) {

            return new ArrayList<>();
        }

        List<Product> matched
                = getFilteredCatalog(
                        keyword,
                        null,
                        null,
                        null,
                        null
                );

        if (matched.size() <= 5) {
            return matched;
        }

        return new ArrayList<>(
                matched.subList(0, 5)
        );
    }

    // =====================================================
    // 13. GET FILTERED CATALOG
    // =====================================================
    public List<Product> getFilteredCatalog(
            String keyword,
            String[] categoryIds,
            String priceRange,
            String minRating,
            String sort) {

        List<Product> products = new ArrayList<>();

        StringBuilder sql = new StringBuilder(
                "SELECT "
                + PRODUCT_COLUMNS
                + ", "
                + "ISNULL(mp.min_price, 0) AS min_price, "
                + "ISNULL(rv.avg_rating, 0) AS avg_rating, "
                + "ISNULL(rv.review_count, 0) AS review_count "
                + "FROM dbo.CATEGORY c, dbo.BRAND b, dbo.PRODUCT p "
                + "OUTER APPLY ( "
                + "    SELECT product_id, "
                + "           MIN(price) AS min_price "
                + "    FROM dbo.PRODUCT_VARIANT "
                + "    WHERE product_id = p.product_id AND is_active = 1 "
                + "    GROUP BY product_id "
                + ") mp "
                + "OUTER APPLY ( "
                + "    SELECT v.product_id, "
                + "           AVG(CAST(r.rating AS FLOAT)) "
                + "               AS avg_rating, "
                + "           COUNT(r.review_id) "
                + "               AS review_count "
                + "    FROM dbo.PRODUCT_REVIEW r, dbo.PRODUCT_SKU s, dbo.PRODUCT_VARIANT v "
                + "    WHERE r.sku_id = s.sku_id "
                + "    AND s.variant_id = v.variant_id "
                + "    AND v.product_id = p.product_id "
                + "    AND r.is_hidden = 0 "
                + "    GROUP BY v.product_id "
                + ") rv "
                + "WHERE p.category_id = c.category_id "
                + "AND p.brand_id = b.brand_id "
                + "AND p.is_archived = 0 "
                + "AND c.is_active = 1 "
                + "AND b.is_active = 1 "
        );

        List<Integer> parameters = new ArrayList<>();

        List<Integer> validCategoryIds
                = new ArrayList<>();

        if (categoryIds != null) {

            for (String rawId : categoryIds) {

                try {

                    int id
                            = Integer.parseInt(rawId.trim());

                    if (id > 0
                            && !validCategoryIds.contains(id)) {

                        validCategoryIds.add(id);
                    }

                } catch (NumberFormatException
                        | NullPointerException ex) {

                    // Bỏ qua category ID không hợp lệ.
                }
            }
        }

        // Filter by category
        if (!validCategoryIds.isEmpty()) {

            StringBuilder placeholders
                    = new StringBuilder();

            for (int i = 0;
                    i < validCategoryIds.size(); i++) {

                if (i > 0) {
                    placeholders.append(", ");
                }

                placeholders.append("?");
            }

            sql.append(
                    "AND (c.category_id IN ("
            ).append(
                    placeholders
            ).append(
                    ") OR c.parent_id IN ("
            ).append(
                    placeholders
            ).append(
                    ")) "
            );

            parameters.addAll(validCategoryIds);
            parameters.addAll(validCategoryIds);
        }

        // Filter by price
        if ("under5".equals(priceRange)) {

            sql.append(
                    "AND mp.min_price > 0 "
                    + "AND mp.min_price < 5000000 "
            );

        } else if ("5to15".equals(priceRange)) {

            sql.append(
                    "AND mp.min_price BETWEEN "
                    + "5000000 AND 15000000 "
            );

        } else if ("over15".equals(priceRange)) {

            sql.append(
                    "AND mp.min_price > 15000000 "
            );
        }

        // Filter by rating
        if (minRating != null
                && !minRating.trim().isEmpty()) {

            try {

                int rating
                        = Integer.parseInt(minRating.trim());

                if (rating >= 1 && rating <= 5) {

                    sql.append(
                            "AND rv.review_count > 0 "
                            + "AND FLOOR(rv.avg_rating) = ? "
                    );

                    parameters.add(rating);
                }

            } catch (NumberFormatException ex) {

                // Bỏ qua rating không hợp lệ.
            }
        }

        // Sort products
        if ("priceAsc".equals(sort)) {

            sql.append(
                    "ORDER BY "
                    + "CASE WHEN mp.min_price IS NULL "
                    + "THEN 1 ELSE 0 END, "
                    + "mp.min_price ASC, "
                    + "p.product_id DESC"
            );

        } else if ("priceDesc".equals(sort)) {

            sql.append(
                    "ORDER BY "
                    + "CASE WHEN mp.min_price IS NULL "
                    + "THEN 1 ELSE 0 END, "
                    + "mp.min_price DESC, "
                    + "p.product_id DESC"
            );

        } else if ("ratingDesc".equals(sort)) {

            sql.append(
                    "ORDER BY "
                    + "ISNULL(rv.avg_rating, 0) DESC, "
                    + "ISNULL(rv.review_count, 0) DESC, "
                    + "p.product_id DESC"
            );

        } else {

            sql.append(
                    "ORDER BY p.product_id DESC"
            );
        }

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql.toString())) {

            for (int i = 0;
                    i < parameters.size(); i++) {

                ps.setInt(
                        i + 1,
                        parameters.get(i)
                );
            }

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Product product = mapProduct(rs);

                    product.setMinPrice(
                            rs.getDouble("min_price")
                    );

                    product.setAverageRating(
                            rs.getDouble("avg_rating")
                    );

                    product.setReviewCount(
                            rs.getInt("review_count")
                    );

                    products.add(product);
                }
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi lọc catalog",
                    ex
            );

            throw new IllegalStateException(
                    "Không thể tải danh sách sản phẩm",
                    ex
            );
        }

        // Search by keyword
        if (keyword != null
                && !keyword.trim().isEmpty()) {

            String normalizedQuery
                    = normalizeUserQuery(keyword);

            if (!normalizedQuery.isEmpty()) {

                Map<Product, Integer> scores
                        = new HashMap<>();

                products.removeIf(product -> {

                    int score
                            = calculateMatchScore(
                                    product,
                                    normalizedQuery
                            );

                    if (score <= 0) {
                        return true;
                    }

                    scores.put(product, score);

                    return false;
                });

                if (!"priceAsc".equals(sort)
                        && !"priceDesc".equals(sort)
                        && !"ratingDesc".equals(sort)) {

                    products.sort(
                            (first, second)
                            -> Integer.compare(
                                    scores.get(second),
                                    scores.get(first)
                            )
                    );
                }
            }
        }

        return products;
    }

    // =====================================================
    // 14. GET RELATED PRODUCTS
    // =====================================================
    public List<Product> getRelatedProducts(
            int productId,
            int categoryId) {

        List<Product> relatedProducts
                = new ArrayList<>();

        if (productId <= 0 || categoryId <= 0) {
            return relatedProducts;
        }

        String sql
                = "SELECT TOP (8) "
                + PRODUCT_COLUMNS
                + ", "
                + "s.min_price "
                + "FROM dbo.PRODUCT p, dbo.CATEGORY c, dbo.BRAND b, ( "
                + "    SELECT "
                + "        product_id, "
                + "        COALESCE( "
                + "            MIN( "
                + "                CASE "
                + "                    WHEN "
                + "                    stock_quantity "
                + "                    - defective_quantity > 0 "
                + "                    THEN price "
                + "                END "
                + "            ), "
                + "            MIN(price) "
                + "        ) AS min_price, "
                + "        SUM(CAST(stock_quantity AS BIGINT) "
                + "            - defective_quantity) AS total_stock "
                + "    FROM dbo.PRODUCT_VARIANT "
                + "    WHERE is_active = 1 "
                + "    GROUP BY product_id "
                + ") s "
                + "WHERE p.category_id = c.category_id "
                + "AND p.brand_id = b.brand_id "
                + "AND p.product_id = s.product_id "
                + "AND p.category_id = ? "
                + "AND p.product_id <> ? "
                + "AND p.is_archived = 0 "
                + "AND c.is_active = 1 "
                + "AND b.is_active = 1 "
                + "ORDER BY "
                + "CASE "
                + "    WHEN p.is_active = 1 AND s.total_stock > 0 "
                + "    THEN 0 "
                + "    ELSE 1 "
                + "END, "
                + "p.created_at DESC, "
                + "p.product_id DESC";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, categoryId);
            ps.setInt(2, productId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Product product = mapProduct(rs);

                    product.setMinPrice(
                            rs.getDouble("min_price")
                    );

                    relatedProducts.add(product);
                }
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi lấy sản phẩm tương tự, productId="
                    + productId
                    + ", categoryId="
                    + categoryId,
                    ex
            );
            throw new IllegalStateException("Không thể tải dữ liệu sản phẩm.", ex);

        }

        return relatedProducts;
    }

    // =====================================================
    // 15. MAP PRODUCT
    // =====================================================
    private Product mapProduct(ResultSet rs)
            throws SQLException {

        Category category = new Category(
                rs.getInt("category_id"),
                rs.getString("category_name"),
                null
        );

        Brand brand = new Brand(
                rs.getInt("brand_id"),
                rs.getString("brand_name"),
                null
        );

        Product product = new Product(
                rs.getInt("product_id"),
                rs.getInt("category_id"),
                rs.getInt("brand_id"),
                rs.getString("product_name"),
                rs.getString("description"),
                rs.getTimestamp("created_at"),
                category,
                brand
        );

        product.setModelCode(rs.getString("model_code"));
        product.setActive(rs.getBoolean("product_active"));
        product.setArchived(rs.getBoolean("product_archived"));
        product.setImageUrl(
                rs.getString("image_url")
        );

        return product;
    }

    // =====================================================
    // 16. GET PRODUCT SPECIFICATION GROUPS
    // =====================================================
    public Map<String, List<ProductSpec>>
            getProductSpecGroups(int productId) {

        Map<String, List<ProductSpec>> groups
                = new LinkedHashMap<>();

        String sql
                = "SELECT "
                + "COALESCE(NULLIF(LTRIM(RTRIM(ca.group_name)), ''), "
                + "N'Thông số khác') AS group_name, "
                + "a.attribute_name, "
                + "ps.value "
                + "FROM dbo.ATTRIBUTE a, ( "
                + "    SELECT src.product_id, src.attribute_id, src.value, p.category_id "
                + "    FROM dbo.PRODUCT_SPECIFICATION src, dbo.PRODUCT p "
                + "    WHERE p.product_id = src.product_id "
                + ") ps "
                + "OUTER APPLY ( "
                + "    SELECT cfg.group_name, cfg.display_order "
                + "    FROM dbo.CATEGORY_ATTRIBUTE cfg "
                + "    WHERE cfg.category_id = ps.category_id "
                + "    AND cfg.attribute_id = ps.attribute_id "
                + ") ca "
                + "WHERE a.attribute_id = ps.attribute_id "
                + "AND ps.product_id = ? "
                + "ORDER BY "
                + "COALESCE(ca.group_name, N'Thông số khác'), "
                + "COALESCE(ca.display_order, 9999), "
                + "a.attribute_name";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    String groupName
                            = rs.getString("group_name");

                    ProductSpec spec = new ProductSpec(
                            rs.getString("attribute_name"),
                            rs.getString("value")
                    );

                    groups.computeIfAbsent(
                            groupName,
                            k -> new ArrayList<>()
                    ).add(spec);
                }
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Không thể tải nhóm thông số sản phẩm",
                    ex
            );
        }

        return groups;
    }
}
