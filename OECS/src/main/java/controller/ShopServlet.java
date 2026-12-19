package controller;

import dao.ShopDAO;
import dao.ProductReviewDAO;
import db.DBContext;

import model.Category;
import model.Product;
import model.ProductVariant;
import model.ProductSpec;
import model.SkuAttributeValue;
import model.ProductReview;
import model.ProductImage;

import service.ProductDescriptionFormatter;
import service.VariantTitleFormatter;



import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;



import java.text.Normalizer;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet(
        name = "ShopServlet",
        urlPatterns = {"/shop"}
)
public class ShopServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(ShopServlet.class.getName());

    private static final String CATALOG_JSP
            = "/WEB-INF/shop/catalog.jsp";

    private static final String DETAIL_JSP
            = "/WEB-INF/shop/detail.jsp";

    private static final int PAGE_SIZE = 12;



    // =========================================
    // 1. ĐIỀU HƯỚNG
    // =========================================
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String action = request.getParameter("action");

        try {
            if ("detail".equals(action)) {
                showProductDetail(request, response);
            } else {
                showCatalog(request, response);
            }
        } catch (RuntimeException ex) {
            if (response.isCommitted()) {
                throw ex;
            }
            LOGGER.log(Level.SEVERE, "Shop retrieval failed", ex);
            showMessage(request, response, 500, "Không thể tải dữ liệu sản phẩm. Vui lòng thử lại.");
        }
    }

    private void showMessage(HttpServletRequest request, HttpServletResponse response,
            int status, String message) throws ServletException, IOException {
        response.setStatus(status);
        request.setAttribute("shopMessage", message);
        request.setAttribute("canRetry", status == 500);
        request.getRequestDispatcher("/WEB-INF/shop/message.jsp").forward(request, response);
    }

    // =========================================
    // 2. CATALOG
    // =========================================
    private void showCatalog(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        String keyword = request.getParameter("keyword");
        if (keyword != null && !ShopDAO.isSearchable(keyword)) {
            showMessage(request, response, 400, "Vui lòng nhập từ khóa có chữ hoặc số để tìm sản phẩm.");
        } else {
            ShopDAO shopDAO = new ShopDAO();

            String[] categoryIds
                    = request.getParameterValues("categoryId");

            String priceRange
                    = request.getParameter("priceRange");

            String minRating
                    = request.getParameter("minRating");

            String sort
                    = request.getParameter("sort");

            List<Product> catalog
                    = shopDAO.getFilteredCatalog(
                            keyword,
                            categoryIds,
                            priceRange,
                            minRating,
                            sort
                    );

            List<Category> filterCategories;

            try {

                filterCategories
                        = new CategoryFilterReader()
                                .getActiveCategories();

            } catch (SQLException ex) {

                LOGGER.log(
                        Level.SEVERE,
                        "Không thể tải danh mục sản phẩm",
                        ex
                );

                throw new IllegalStateException(
                        "Không thể tải danh mục sản phẩm.",
                        ex
                );
            }

            catalog = visibleProducts(catalog);

            // Slice only after the DAO has applied all filters and relevance ordering.
            int total = catalog.size();
            int pages = Math.max(1, (int) ((total + (long) PAGE_SIZE - 1) / PAGE_SIZE));
            Integer requested = parsePositiveInt(request.getParameter("page"));
            int page = requested == null ? 1 : Math.min(requested, pages);
            int start = (page - 1) * PAGE_SIZE;
            int end = start + Math.min(PAGE_SIZE, total - start);
            List<Product> pageProducts = catalog.subList(start, end);
            Map<Integer, List<ProductSpec>> specs = shopDAO.getCatalogSpecs(pageProducts);
            Map<Integer, List<SpecificationPresenter.Row>> cardSpecs = new LinkedHashMap<>();
            Map<Integer, String> cardImages = new LinkedHashMap<>();
            Map<Integer, ProductVariant> cardVariants = shopDAO.getCatalogTitleVariants(pageProducts);
            Map<Integer, String> cardTitles = new LinkedHashMap<>();
            for (Product product : pageProducts) {
                ProductVariant titleVariant = cardVariants.get(product.getProductId());
                cardTitles.put(product.getProductId(), VariantTitleFormatter.format(product.getProductName(),
                        titleVariant == null ? null : titleVariant.getAttributeValues()));
                String category = product.getCategory() == null ? "" : product.getCategory().getCategoryName();
                List<SpecificationPresenter.Row> rows = SpecificationPresenter.baseRows(
                        specs.getOrDefault(product.getProductId(), Collections.emptyList()),
                        Collections.emptyMap(), category);
                List<SpecificationPresenter.Row> ranked = SpecificationPresenter.featured(rows);
                cardSpecs.put(product.getProductId(), new ArrayList<>(ranked.subList(0, Math.min(3, ranked.size()))));
                String image = product.getImageUrl();
                if (image != null && !image.startsWith("http://") && !image.startsWith("https://")) {
                    image = optimizedImagePath(image.replaceFirst("^/+", ""), true);
                }
                cardImages.put(product.getProductId(), image);
            }
            request.setAttribute("catalog", pageProducts);
            request.setAttribute("catalogSpecs", cardSpecs);
            request.setAttribute("catalogVariants", cardVariants);
            request.setAttribute("catalogTitles", cardTitles);
            request.setAttribute("catalogImages", cardImages);
            request.setAttribute("catalogTotal", total);
            request.setAttribute("catalogPage", page);
            request.setAttribute("catalogPages", pages);
            request.setAttribute("firstProduct", total == 0 ? 0 : start + 1);
            request.setAttribute("lastProduct", end);

            request.setAttribute(
                    "filterCategories",
                    filterCategories
            );

            request.setAttribute(
                    "searchKeyword",
                    keyword
            );

            request.setAttribute(
                    "selectedCats",
                    categoryIds == null
                            ? Collections.emptyList()
                            : Arrays.asList(categoryIds)
            );

            request.setAttribute(
                    "selectedPrice",
                    priceRange
            );

            request.setAttribute(
                    "selectedRating",
                    minRating
            );

            request.setAttribute(
                    "selectedSort",
                    sort
            );

            request.getRequestDispatcher(CATALOG_JSP)
                    .forward(request, response);
        }
    }

    // =========================================
    // 3. PRODUCT DETAIL
    // =========================================
    private String initialImageUrl(String contextPath, Integer variantId,
            Map<Integer, List<ProductImage>> variants, Product product,
            List<ProductImage> common) {
        List<String> candidates = new ArrayList<>();
        if (variantId != null) {
            for (ProductImage image : variants.getOrDefault(variantId, Collections.emptyList())) {
                candidates.add(image.getImageUrl());
            }
        }
        candidates.add(product.getImageUrl());
        for (ProductImage image : common) candidates.add(image.getImageUrl());
        for (String candidate : candidates) {
            if (candidate == null) continue;
            String path = candidate.trim();
            if (path.isEmpty() || path.startsWith("//") || path.indexOf(92) >= 0) continue;
            if (path.matches("(?i)^https?://.+")) {
                try {
                    java.net.URI uri = java.net.URI.create(path);
                    if (uri.getHost() != null) return path;
                } catch (IllegalArgumentException ignored) {
                    // Try the next image.
                }
            } else if (!path.matches("(?i)^[a-z][a-z0-9+.-]*:.*")) {
                return contextPath + "/" + optimizedImagePath(
                        path.replaceFirst("^/+", ""), false);
            }
        }
        return null;
    }

    private void showProductDetail(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        Integer productId
                = parsePositiveInt(
                        request.getParameter("id")
                );

        if (productId == null) {

            showMessage(request, response, 404, "Sản phẩm không tồn tại hoặc hiện không có trong danh mục.");
        } else {
            ShopDAO shopDAO = new ShopDAO();

            // -------------------------------------
            // 3.1. THÔNG TIN SẢN PHẨM
            // -------------------------------------
            Product product
                    = shopDAO.getProductDetail(productId);

            if (product == null || product.isArchived()) {

                showMessage(request, response, 404, "Sản phẩm không tồn tại hoặc hiện không có trong danh mục.");
            } else {
                // -------------------------------------
                // 3.2. ẢNH CHUNG CỦA PRODUCT
                // -------------------------------------
                Map<Integer, List<ProductImage>> variantImagesByVariantId
                        = shopDAO.getAllProductImages(productId);
                List<ProductImage> galleryImages
                        = variantImagesByVariantId.get(null);

                if (galleryImages == null) {

                    galleryImages = Collections.emptyList();
                }

                product.setGalleryImages(galleryImages);

                // -------------------------------------
                // 3.3. DANH SÁCH PRODUCT VARIANT
                // -------------------------------------
                List<ProductVariant> variants
                        = shopDAO.getShopVariants(productId);

                if (variants == null) {

                    variants = Collections.emptyList();
                }


                ProductVariant selectedVariant
                        = chooseDefaultVariant(variants);

                Integer requestedVariant = parsePositiveInt(request.getParameter("variantId"));
                if (requestedVariant != null) {
                    boolean found = false;
                    for (int i = 0; i < variants.size() && !found; i++) {
                        ProductVariant variant = variants.get(i);
                        if (variant != null && variant.getVariantId() == requestedVariant.intValue()) {
                            selectedVariant = variant;
                            found = true;
                        }
                    }
                }

                Integer selectedVariantId
                        = selectedVariant == null
                                ? null
                                : selectedVariant.getVariantId();

                boolean hasAvailableVariant
                        = product.isSellable() && hasAvailableVariant(variants);

                boolean hasActiveVariant
                        = hasActiveVariant(variants);

                // -------------------------------------
                // 3.5. ẢNH RIÊNG THEO VARIANT
                // -------------------------------------
                variantImagesByVariantId.remove(null);
                Map<String, String> displayImages = new LinkedHashMap<>();
                Map<String, String> thumbnailImages = new LinkedHashMap<>();
                List<ProductImage> allImages = new ArrayList<>(galleryImages);
                for (List<ProductImage> group : variantImagesByVariantId.values()) {
                    allImages.addAll(group);
                }
                List<String> imagePaths = new ArrayList<>();
                imagePaths.add(product.getImageUrl());
                for (ProductImage image : allImages) imagePaths.add(image.getImageUrl());
                for (String path : imagePaths) {
                    if (path != null) {
                        displayImages.put(path, optimizedImagePath(path, false));
                        thumbnailImages.put(path, optimizedImagePath(path, true));
                    }
                }
                request.setAttribute("displayImages", displayImages);
                request.setAttribute("thumbnailImages", thumbnailImages);
                request.setAttribute("initialImageUrl", initialImageUrl(
                        request.getContextPath(), selectedVariantId,
                        variantImagesByVariantId, product, galleryImages));

                // -------------------------------------
                // 3.6. THÔNG SỐ KỸ THUẬT
                // -------------------------------------
                List<ProductSpec> specs
                        = shopDAO.getProductSpecs(productId);

                if (specs == null) {

                    specs = Collections.emptyList();
                }

                String categoryName = product.getCategory().getCategoryName();
                Map<Integer, SpecificationPresenter.Row> specDefinitions
                        = SpecificationPresenter.definitions(categoryName,
                                shopDAO.getCategorySpecDefinitions(product.getCategoryId()));
                SpecificationPresenter.includeUnmapped(specDefinitions, specs, variants, categoryName);
                List<SpecificationPresenter.Row> baseSpecRows
                        = SpecificationPresenter.baseRows(specs, specDefinitions, categoryName);
                List<SpecificationPresenter.Row> currentSpecRows
                        = SpecificationPresenter.merge(baseSpecRows, selectedVariant, specDefinitions, categoryName);
                Map<String, List<SpecificationPresenter.Row>> specGroups
                        = SpecificationPresenter.groups(currentSpecRows);
                List<SpecificationPresenter.Row> featuredSpecs
                        = SpecificationPresenter.featured(currentSpecRows);
                request.setAttribute("baseSpecRows", baseSpecRows);
                request.setAttribute("specDefinitions", specDefinitions);

                // Mô tả HTML đã được xử lý an toàn.
                request.setAttribute(
                        "productDescriptionHtml",
                        ProductDescriptionFormatter.toSafeHtml(
                                product.getDescription()
                        )
                );

                // -------------------------------------
                // 3.7. ĐÁNH GIÁ SẢN PHẨM
                // -------------------------------------
                ProductReviewDAO reviewDAO
                        = new ProductReviewDAO();

                List<ProductReview> reviews
                        = reviewDAO.getReviewsByProductId(
                                productId
                        );

                if (reviews == null) {

                    reviews = Collections.emptyList();
                }

                int purchaseCount
                        = reviewDAO.getPurchaseCountByProductId(
                                productId
                        );

                int totalReviews = reviews.size();

                long ratingSum = 0;

                for (ProductReview review : reviews) {

                    if (review != null) {

                        ratingSum += review.getRating();
                    }
                }

                double averageRating
                        = totalReviews > 0
                                ? (double) ratingSum / totalReviews
                                : 0.0;

                // -------------------------------------
                // 3.8. SẢN PHẨM TƯƠNG TỰ
                // -------------------------------------
                List<Product> relatedProducts
                        = shopDAO.getRelatedProducts(
                                productId,
                                product.getCategoryId()
                        );

                relatedProducts = visibleProducts(relatedProducts);
                request.setAttribute("productDiscontinued", product.isDiscontinued());
                request.setAttribute("canBuyProduct", hasAvailableVariant);

                // -------------------------------------
                // 3.9. DỮ LIỆU CHO DETAIL JSP
                // -------------------------------------
                request.setAttribute(
                        "product",
                        product
                );

                request.setAttribute(
                        "variants",
                        variants
                );

                request.setAttribute(
                        "selectedVariant",
                        selectedVariant
                );

                request.setAttribute(
                        "selectedVariantId",
                        selectedVariantId
                );

                request.setAttribute(
                        "hasAvailableVariant",
                        hasAvailableVariant
                );

                request.setAttribute(
                        "hasActiveVariant",
                        hasActiveVariant
                );

                request.setAttribute(
                        "variantImagesByVariantId",
                        variantImagesByVariantId
                );

                request.setAttribute(
                        "specs",
                        specs
                );

                request.setAttribute(
                        "specGroups",
                        specGroups
                );

                request.setAttribute(
                        "featuredSpecs",
                        featuredSpecs
                );

                request.setAttribute(
                        "reviews",
                        reviews
                );

                request.setAttribute(
                        "purchaseCount",
                        purchaseCount
                );

                request.setAttribute(
                        "totalReviews",
                        totalReviews
                );

                request.setAttribute(
                        "averageRating",
                        averageRating
                );

                request.setAttribute(
                        "relatedProducts",
                        relatedProducts
                );

                // -------------------------------------
                // 3.10. FORWARD
                // -------------------------------------
                request.setAttribute(
                        "cartCsrfToken",
                        CartServlet.getOrCreateCsrfToken(
                                request.getSession()
                        )
                );

                request.getRequestDispatcher(DETAIL_JSP)
                        .forward(request, response);
            }
        }
    }

    // =========================================
    // 4. CHIA NHÓM THÔNG SỐ KỸ THUẬT
    // =========================================
    private static List<Product> visibleProducts(List<Product> products) {
        List<Product> visible = new ArrayList<>();
        if (products != null) {
            for (Product product : products) {
                if (product != null && product.isVisibleInShop()) {
                    visible.add(product);
                }
            }
        }
        return visible;
    }

    private ProductVariant chooseDefaultVariant(
            List<ProductVariant> variants) {

        if (variants == null || variants.isEmpty()) {

            return null;
        }

        // Ưu tiên Variant đang bán và còn hàng.
        for (ProductVariant variant : variants) {

            if (variant != null
                    && variant.isInStock()) {

                return variant;
            }
        }

        // Nếu hết hàng, vẫn hiển thị Variant đang bán.
        for (ProductVariant variant : variants) {

            if (variant != null
                    && variant.isActive()) {

                return variant;
            }
        }

        // Tất cả Variant ngừng kinh doanh.
        return variants.get(0);
    }

    // =========================================
    // 10. KIỂM TRA VARIANT CÒN HÀNG
    // =========================================
    private boolean hasAvailableVariant(
            List<ProductVariant> variants) {

        if (variants == null) {

            return false;
        }

        for (ProductVariant variant : variants) {

            if (variant != null
                    && variant.isInStock()) {

                return true;
            }
        }

        return false;
    }

    // =========================================
    // 11. KIỂM TRA VARIANT ĐANG KINH DOANH
    // =========================================
    private boolean hasActiveVariant(
            List<ProductVariant> variants) {

        if (variants == null) {

            return false;
        }

        for (ProductVariant variant : variants) {

            if (variant != null
                    && variant.isActive()) {

                return true;
            }
        }

        return false;
    }

    // =========================================
    // 12. PARSE ID
    // =========================================
    private Integer parsePositiveInt(
            String input) {

        if (input == null || input.trim().isEmpty()) {

            return null;
        }

        try {

            int id = Integer.parseInt(input.trim());

            return id > 0 ? id : null;

        } catch (NumberFormatException ex) {

            return null;
        }
    }

    // =========================================
    // 13. LẤY DANH MỤC ACTIVE
    // =========================================
    private static class CategoryFilterReader
            extends DBContext {

        public List<Category> getActiveCategories()
                throws SQLException {

            List<Category> categories
                    = new ArrayList<>();

            String sql
                    = "SELECT category_id, category_name "
                    + "FROM dbo.CATEGORY "
                    + "WHERE is_active = 1 "
                    + "ORDER BY category_name ASC, "
                    + "category_id ASC";

            try (Connection conn = getConnection(); PreparedStatement ps
                    = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Category category
                            = new Category(
                                    rs.getInt("category_id"),
                                    rs.getString("category_name"),
                                    null
                            );

                    categories.add(category);
                }
            }

            return categories;
        }
    }

    // =========================================
    // 14. ĐỌC GROUP_NAME TỪ DATABASE
    // =========================================

public static final class SpecificationPresenter {
    private SpecificationPresenter() {}

    public static final class Row {
        private final int id, order, rank;
        private final String name, value, group;
        Row(int id, String name, String value, String group, int order, int rank) {
            this.id = id;
            this.name = name;
            this.value = value;
            this.group = group;
            this.order = order;
            this.rank = rank;
        }
        public int getId() { return id; }
        public String getName() { return name; }
        public String getValue() { return value; }
        public String getGroup() { return group; }
        public int getOrder() { return order; }
        public int getRank() { return rank; }
        Row withValue(String next) { return new Row(id, name, next, group, order, rank); }
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT).trim();
    }

    private static int rank(String category, String name) {
        String c = normalize(category), n = normalize(name);
        String[] priorities;
        if (c.contains("laptop")) {
            priorities = new String[]{"cpu|chip xu ly|bo xu ly", "ram", "ssd|luu tru|o cung|rom",
                "man hinh", "gpu|do hoa", "pin", "trong luong"};
        } else if (c.contains("dien thoai") || c.contains("smartphone")) {
            priorities = new String[]{"cpu|chip xu ly|bo xu ly", "ram", "luu tru|bo nho trong|rom",
                "man hinh", "camera sau|camera chinh", "pin", "sac"};
        } else if (c.contains("tai nghe")) {
            priorities = new String[]{"kieu tai nghe", "ket noi|bluetooth", "driver", "pin|thoi luong",
                "chong on", "khang nuoc"};
        } else if (c.contains("may anh") || c.contains("camera")) {
            priorities = new String[]{"cam bien", "do phan giai", "ong kinh", "video", "chong rung", "man hinh"};
        } else if (c.contains("dong ho")) {
            priorities = new String[]{"man hinh", "gps", "pin", "cam bien", "bluetooth", "chong nuoc"};
        } else {
            priorities = new String[]{"cong suat", "ket noi", "tuong thich", "kich thuoc",
                "chat lieu", "trong luong", "tinh nang"};
        }
        for (int i = 0; i < priorities.length; i++) {
            for (String alias : priorities[i].split("\\|")) {
                if (n.contains(alias)) return i;
            }
        }
        return 1000;
    }

    public static Map<Integer, Row> definitions(String category, Map<Integer, ProductSpec> specs) {
        Map<Integer, Row> result = new LinkedHashMap<>();
        for (ProductSpec spec : specs.values()) {
            String group = spec.getGroupName();
            if (group == null || group.trim().isEmpty()) group = "Th\u00f4ng s\u1ed1 kh\u00e1c";
            result.put(spec.getAttributeId(), new Row(spec.getAttributeId(), spec.getAttributeName(),
                    null, group, spec.getDisplayOrder(), rank(category, spec.getAttributeName())));
        }
        return result;
    }

    private static Row row(Map<Integer, Row> definitions, int id, String name, String value, String category) {
        Row definition = definitions.get(id);
        if (definition == null) {
            definition = new Row(id, name, null, "Th\u00f4ng s\u1ed1 kh\u00e1c", 9999, rank(category, name));
        }
        return definition.withValue(value);
    }

    public static List<Row> baseRows(List<ProductSpec> specs, Map<Integer, Row> definitions, String category) {
        List<Row> rows = new ArrayList<>();
        for (ProductSpec spec : specs) {
            if (spec.getValue() != null && !spec.getValue().trim().isEmpty()) {
                rows.add(row(definitions, spec.getAttributeId(), spec.getAttributeName(), spec.getValue(), category));
            }
        }
        return rows;
    }

    public static void includeUnmapped(Map<Integer, Row> definitions, List<ProductSpec> specs,
            List<ProductVariant> variants, String category) {
        for (ProductSpec spec : specs) {
            definitions.putIfAbsent(spec.getAttributeId(), row(definitions, spec.getAttributeId(),
                    spec.getAttributeName(), null, category));
        }
        for (ProductVariant variant : variants) {
            for (SkuAttributeValue attr : variant.getAttributeValues()) {
                definitions.putIfAbsent(attr.getAttributeId(), row(definitions, attr.getAttributeId(),
                        attr.getAttributeName(), null, category));
            }
        }
    }

    public static List<Row> merge(List<Row> base, ProductVariant variant,
            Map<Integer, Row> definitions, String category) {
        Map<Integer, Row> rows = new LinkedHashMap<>();
        for (Row row : base) rows.put(row.getId(), row);
        if (variant != null) {
            for (SkuAttributeValue attr : variant.getAttributeValues()) {
                String value = attr.getDisplayValue();
                if (value != null && !value.trim().isEmpty()) {
                    rows.put(attr.getAttributeId(), row(definitions, attr.getAttributeId(),
                            attr.getAttributeName(), value, category));
                }
            }
        }
        List<Row> sorted = new ArrayList<>(rows.values());
        sorted.sort(Comparator.comparingInt(Row::getOrder).thenComparingInt(Row::getId));
        return sorted;
    }

    public static List<Row> featured(List<Row> rows) {
        List<Row> sorted = new ArrayList<>(rows);
        sorted.sort(Comparator.comparingInt(Row::getRank)
                .thenComparingInt(Row::getOrder).thenComparingInt(Row::getId));
        return new ArrayList<>(sorted.subList(0, Math.min(6, sorted.size())));
    }

    public static Map<String, List<Row>> groups(List<Row> rows) {
        Map<String, List<Row>> groups = new LinkedHashMap<>();
        for (Row row : rows) groups.computeIfAbsent(row.getGroup(), key -> new ArrayList<>()).add(row);
        return groups;
    }
}

private String optimizedImagePath(String original, boolean thumbnail) {
    if (original == null || !original.startsWith("assets/images/")
            || original.contains("..") || original.indexOf(92) >= 0) return original;
    String candidate = "assets/images/optimized/" + original.substring("assets/images/".length())
            + (thumbnail ? ".thumb.jpg" : ".display.jpg");
    try {
        return getServletContext().getResource("/" + candidate) != null ? candidate : original;
    } catch (java.net.MalformedURLException ex) {
        return original;
    }
}
}