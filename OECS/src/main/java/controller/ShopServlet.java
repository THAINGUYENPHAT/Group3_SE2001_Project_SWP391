package controller;

import dao.ShopDAO;
import dao.ProductReviewDAO;
import db.DBContext;

import model.Category;
import model.Product;
import model.ProductVariant;
import model.ProductSpec;
import model.ProductReview;
import model.ProductImage;

import service.ProductDescriptionFormatter;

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

    private static final int MAX_FEATURED_SPECS = 6;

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
            request.setAttribute("catalog", catalog.subList(start, end));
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
                List<ProductImage> galleryImages
                        = shopDAO.getProductImages(productId);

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

                // -------------------------------------
                // 3.4. VARIANT MẶC ĐỊNH
                // -------------------------------------
                // Chỉ thay đổi danh sách hiển thị của request này, không ghi vào DB.
                // JSP hiện tại dùng variant.active để bật các nút mua.
                if (!product.isSellable()) {
                    for (ProductVariant variant : variants) {
                        if (variant != null) {
                            variant.setActive(false);
                        }
                    }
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
                Map<Integer, List<ProductImage>> variantImagesByVariantId
                        = shopDAO.getVariantImagesByProduct(
                                productId
                        );

                if (variantImagesByVariantId == null) {

                    variantImagesByVariantId
                            = Collections.emptyMap();
                }

                // -------------------------------------
                // 3.6. THÔNG SỐ KỸ THUẬT
                // -------------------------------------
                List<ProductSpec> specs
                        = shopDAO.getProductSpecs(productId);

                if (specs == null) {

                    specs = Collections.emptyList();
                }

                Map<String, List<ProductSpec>> specGroups
                        = buildSpecGroups(
                                product.getCategoryId(),
                                specs
                        );

                List<ProductSpec> featuredSpecs
                        = buildFeaturedSpecs(
                                product,
                                specs
                        );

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
    private Map<String, List<ProductSpec>>
            buildSpecGroups(
                    int categoryId,
                    List<ProductSpec> specs) {

        Map<String, List<ProductSpec>> groups
                = new LinkedHashMap<>();

        if (specs == null || specs.isEmpty()) {

            return groups;
        }

        Map<String, String> groupNames
                = Collections.emptyMap();

        try {

            groupNames
                    = new SpecGroupReader()
                            .getGroupNames(categoryId);

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.WARNING,
                    "Không thể tải nhóm thông số",
                    ex
            );
            throw new IllegalStateException("Không thể tải nhóm thông số", ex);
        }

        for (ProductSpec spec : specs) {

            if (spec != null) {
                String attributeName
                        = spec.getAttributeName();

                String value
                        = spec.getValue();

                if (attributeName != null
                        && !attributeName.trim().isEmpty()
                        && value != null
                        && !value.trim().isEmpty()) {
                    String groupName
                            = groupNames.get(
                                    normalizeText(attributeName)
                            );

                    if (groupName == null
                            || groupName.trim().isEmpty()) {

                        groupName
                                = guessSpecGroup(attributeName);
                    }

                    groups.computeIfAbsent(
                            groupName,
                            key -> new ArrayList<>()
                    ).add(spec);
                }
            }
        }

        return groups;
    }

    // =========================================
    // 5. TỰ PHÂN NHÓM THÔNG SỐ
    // =========================================
    private String guessSpecGroup(
            String attributeName) {

        String name
                = normalizeText(attributeName);

        if (containsAny(
                name,
                "man hinh",
                "do phan giai man",
                "tan so quet",
                "kich thuoc man",
                "loai tam nen",
                "oled",
                "ips")) {

            return "Màn hình";
        }

        if (containsAny(
                name,
                "cpu",
                "chip xu ly",
                "bo xu ly",
                "gpu",
                "card do hoa",
                "ram",
                "o cung",
                "ssd",
                "bo nho",
                "luu tru",
                "hieu nang")) {

            return "Hiệu năng và bộ nhớ";
        }

        if (containsAny(
                name,
                "camera",
                "cam bien",
                "lay net",
                "khau do",
                "ong kinh",
                "chup anh",
                "quay video",
                "chong rung")) {

            return "Camera và hình ảnh";
        }

        if (containsAny(
                name,
                "pin",
                "sac",
                "thoi luong",
                "cong suat",
                "mah",
                "wh")) {

            return "Pin và sạc";
        }

        if (containsAny(
                name,
                "am thanh",
                "chong on",
                "micro",
                "loa",
                "tan so dap ung",
                "driver")) {

            return "Âm thanh";
        }

        if (containsAny(
                name,
                "bluetooth",
                "wifi",
                "wi-fi",
                "ket noi",
                "nfc",
                "usb",
                "hdmi",
                "cong giao tiep",
                "gps",
                "sim",
                "mang di dong")) {

            return "Kết nối";
        }

        if (containsAny(
                name,
                "trong luong",
                "kich thuoc",
                "chat lieu",
                "mau sac",
                "thiet ke",
                "chong nuoc",
                "khang nuoc")) {

            return "Thiết kế và trọng lượng";
        }

        if (containsAny(
                name,
                "he dieu hanh",
                "bao mat",
                "van tay",
                "face id",
                "nhan dien",
                "phan mem")) {

            return "Phần mềm và bảo mật";
        }

        return "Thông số khác";
    }

    // =========================================
    // 6. CHỌN THÔNG SỐ NỔI BẬT
    // =========================================
    private List<ProductSpec> buildFeaturedSpecs(
            Product product,
            List<ProductSpec> specs) {

        List<ProductSpec> featured
                = new ArrayList<>();

        if (product == null
                || specs == null
                || specs.isEmpty()) {

            return featured;
        }

        String categoryName = "";

        if (product.getCategory() != null) {

            categoryName
                    = normalizeText(
                            product.getCategory()
                                    .getCategoryName()
                    );
        }

        List<String> preferred;

        // Smartphone
        if (categoryName.contains("smartphone")
                || categoryName.contains("dien thoai")) {

            preferred = Arrays.asList(
                    "Chip xử lý (CPU)",
                    "Kích thước màn hình",
                    "Màn hình",
                    "Tần số quét",
                    "Camera sau",
                    "Camera chính",
                    "Dung lượng pin",
                    "Công suất sạc",
                    "Kết nối NFC"
            );

            // Laptop
        } else if (categoryName.contains("laptop")) {

            preferred = Arrays.asList(
                    "Chip xử lý (CPU)",
                    "Card đồ họa (GPU)",
                    "Kích thước màn hình",
                    "Màn hình",
                    "Tần số quét",
                    "Trọng lượng",
                    "Kết nối không dây",
                    "Cổng kết nối"
            );

            // Tai nghe
        } else if (categoryName.contains("tai nghe")) {

            preferred = Arrays.asList(
                    "Chống ồn chủ động",
                    "Chống ồn",
                    "Bluetooth",
                    "Kiểu tai nghe",
                    "Thời lượng pin",
                    "Thời gian sử dụng",
                    "Công nghệ âm thanh",
                    "Chuẩn kháng nước"
            );

            // Đồng hồ
        } else if (categoryName.contains("dong ho")) {

            preferred = Arrays.asList(
                    "Kích thước màn hình",
                    "Công nghệ màn hình",
                    "Màn hình",
                    "GPS",
                    "Cảm biến sức khỏe",
                    "Thời lượng pin",
                    "Chống nước",
                    "Bluetooth"
            );

            // Máy ảnh
        } else if (categoryName.contains("may anh")
                || categoryName.contains("camera")) {

            preferred = Arrays.asList(
                    "Độ phân giải hữu dụng",
                    "Cảm biến máy ảnh",
                    "Kích thước cảm biến",
                    "Độ phân giải video",
                    "Chống rung",
                    "Lấy nét tự động",
                    "Màn hình",
                    "Trọng lượng"
            );

            // Sạc, cáp
        } else if (categoryName.contains("sac")
                || categoryName.contains("cap")) {

            preferred = Arrays.asList(
                    "Công suất tối đa",
                    "Công suất sạc",
                    "Cổng kết nối",
                    "Chuẩn sạc",
                    "Chiều dài",
                    "Khả năng tương thích"
            );

            // Chuột, bàn phím
        } else if (categoryName.contains("chuot")
                || categoryName.contains("ban phim")) {

            preferred = Arrays.asList(
                    "Kiểu kết nối",
                    "Công nghệ kết nối",
                    "DPI",
                    "Loại switch",
                    "Số phím",
                    "Đèn nền",
                    "Trọng lượng",
                    "Tương thích"
            );

        } else {

            preferred = Arrays.asList(
                    "Màn hình",
                    "Độ phân giải",
                    "Công suất",
                    "Kết nối",
                    "Chất liệu",
                    "Kích thước",
                    "Trọng lượng",
                    "Tính năng"
            );
        }

        // Ưu tiên thông số theo danh mục
        for (int i = 0; i < preferred.size() && featured.size() < MAX_FEATURED_SPECS; i++) {
            String expected = normalizeText(preferred.get(i));
            boolean found = false;
            for (int j = 0; j < specs.size() && !found; j++) {
                ProductSpec spec = specs.get(j);
                if (spec != null && spec.getAttributeName() != null
                        && spec.getValue() != null && !spec.getValue().trim().isEmpty()
                        && !featured.contains(spec)
                        && normalizeText(spec.getAttributeName()).equals(expected)) {
                    featured.add(spec);
                    found = true;
                }
            }
        }

        // Bổ sung nếu chưa đủ 6 thông số
        for (int i = 0; i < specs.size() && featured.size() < MAX_FEATURED_SPECS; i++) {
            ProductSpec spec = specs.get(i);
            if (spec != null && spec.getAttributeName() != null
                    && spec.getValue() != null && !spec.getValue().trim().isEmpty()
                    && !featured.contains(spec)) {
                featured.add(spec);
            }
        }

        return featured;
    }

    // =========================================
    // 7. CHUẨN HÓA VĂN BẢN
    // =========================================
    private static String normalizeText(
            String input) {

        if (input == null) {

            return "";
        }

        return Normalizer.normalize(
                input.trim(),
                Normalizer.Form.NFD
        )
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }

    // =========================================
    // 8. KIỂM TRA CỤM TỪ
    // =========================================
    private static boolean containsAny(
            String text,
            String... keywords) {

        if (text == null) {

            return false;
        }

        for (String keyword : keywords) {

            if (text.contains(keyword)) {

                return true;
            }
        }

        return false;
    }

    // =========================================
    // 9. CHỌN VARIANT MẶC ĐỊNH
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
    private static class SpecGroupReader
            extends DBContext {

        public Map<String, String> getGroupNames(
                int categoryId)
                throws SQLException {

            Map<String, String> names
                    = new LinkedHashMap<>();

            String sql
                    = "SELECT "
                    + "a.attribute_name, "
                    + "ca.group_name "
                    + "FROM dbo.CATEGORY_ATTRIBUTE ca, dbo.ATTRIBUTE a "
                    + "WHERE a.attribute_id = ca.attribute_id "
                    + "AND ca.category_id = ? "
                    + "ORDER BY ca.display_order ASC, "
                    + "a.attribute_name ASC";

            try (Connection conn = getConnection(); PreparedStatement ps
                    = conn.prepareStatement(sql)) {

                ps.setInt(1, categoryId);

                try (ResultSet rs = ps.executeQuery()) {

                    while (rs.next()) {

                        String attributeName
                                = rs.getString("attribute_name");

                        String groupName
                                = rs.getString("group_name");

                        if (attributeName != null
                                && !attributeName.trim().isEmpty()) {
                            if (groupName == null
                                    || groupName.trim().isEmpty()) {

                                groupName = "Thông số khác";
                            }

                            names.put(
                                    normalizeText(attributeName),
                                    groupName
                            );
                        }
                    }
                }
            }

            return names;
        }
    }
}
