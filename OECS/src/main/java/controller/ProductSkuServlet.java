package controller;

import dao.CategoryAttributeDAO;
import dao.ProductDAO;
import dao.ShopDAO;
import dao.ProductSkuDAO;

import model.CategoryAttribute;
import model.Product;
import model.ProductImage;
import model.ProductSku;
import model.ProductVariant;
import model.SkuAttributeValue;
import model.Account;

import dao.SkuHardDeleteDAO;

import jakarta.servlet.http.HttpSession;

import java.util.UUID;

import service.AuditLogService;
import service.SkuImageService;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import java.util.logging.Level;
import java.util.logging.Logger;
import model.Employee;

@WebServlet(
        name = "ProductSkuServlet",
        urlPatterns = {"/product-sku"}
)
public class ProductSkuServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(ProductSkuServlet.class.getName());

    private final AuditLogService auditLogService
            = new AuditLogService();

    // ========================================
    // 1. HIỂN THỊ TRANG QUẢN LÝ SKU
    // ========================================
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {
        Employee user = getLoggedInUser(request);

        if (user == null
                || !user.isActive()
                || !user.isAdminOrStaff()) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN
            );

            return;
        }

        String view = request.getParameter("view");
        if ("create".equals(view) || "edit".equals(view)) {
            if (!user.isAdmin()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            if ("create".equals(view)) {
                showCreateSku(request, response);
            } else {
                showEditSku(request, response);
            }
            return;
        }

        Integer productId = parsePositiveInt(
                request.getParameter("productId")
        );

        if (productId == null) {
            if (trimToNull(request.getParameter("productId")) != null || request.getParameter("confirm") != null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã sản phẩm không hợp lệ.");
                return;
            }
            showSkuIndex(request, response, user);
            return;
        }

        String confirmation = request.getParameter("confirm");
        if (confirmation != null) {
            if (!user.isAdmin()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            showRemoval(request, response, user, productId, confirmation);
            return;
        }

        ProductDAO productDAO = new ProductDAO();

        Product product = productDAO.getById(productId);

        if (product == null) {
            redirectToSkuIndex(request, response);
            return;
        }

        ProductSkuDAO skuDAO = new ProductSkuDAO();

        List<CategoryAttribute> variantAttributes;
        Map<Integer, List<ProductImage>> skuImagesBySkuId = new HashMap<>();
        List<ProductSku> skuList;
        boolean availableOnly = !"all".equals(request.getParameter("scope"))
                && (!user.isAdmin() || "available".equals(request.getParameter("scope")));
        try {
            skuList = new ArrayList<>(skuDAO.getByProductId(productId));
            Map<Integer, String> states = skuDAO.getOrderStates(productId);
            for (ProductSku sku : skuList) {
                states.putIfAbsent(sku.getSkuId(), availability(product, sku));
            }
            request.setAttribute("skuTotalCount", skuList.size());
            request.setAttribute("skuAvailableCount", skuList.stream()
                    .filter(sku -> "AVAILABLE".equals(states.get(sku.getSkuId()))).count());
            List<ProductVariant> variants = new ShopDAO().getProductVariants(productId);
            request.setAttribute("variants", variants);
            Integer requestedVariant = parsePositiveInt(request.getParameter("variantId"));
            int selectedVariant = requestedVariant != null && variants.stream()
                    .anyMatch(v -> v.getVariantId() == requestedVariant) ? requestedVariant : 0;
            String search = trimToNull(request.getParameter("q"));
            if (search != null && search.length() > 100) search = search.substring(0, 100);
            final String query = search == null ? "" : search.toLowerCase(Locale.ROOT);
            if (availableOnly) {
                skuList.removeIf(sku -> !"AVAILABLE".equals(states.get(sku.getSkuId())));
            }
            skuList.removeIf(sku -> (selectedVariant > 0 && sku.getVariantId() != selectedVariant)
                    || (!query.isEmpty() && !sku.getSkuCode().toLowerCase(Locale.ROOT).contains(query)));
            skuList = paginateSkus(request, skuList);
            request.setAttribute("selectedVariantId", selectedVariant);
            request.setAttribute("skuSearch", search);
            request.setAttribute("skuStates", states);
            request.setAttribute("skuReferenced", skuDAO.getReferencedSkus(productId));
            request.setAttribute("availableOnly", availableOnly);
            request.setAttribute("canManageSku", user.isAdmin());
            variantAttributes = user.isAdmin()
                    ? new CategoryAttributeDAO().getVariantAttributes(product.getCategoryId())
                    : List.of();
            if (user.isAdmin() && !skuList.isEmpty()) {

                // Mot query lay anh cua tat ca SKU theo Product ID.
                skuImagesBySkuId
                        = new SkuImageService()
                                .getImagesByProductId(productId);

                // Giu danh sach rong cho SKU chua co anh.
                for (ProductSku sku : skuList) {

                    skuImagesBySkuId.putIfAbsent(
                            sku.getSkuId(),
                            new ArrayList<>()
                    );
                }
            }

        } catch (SQLException | RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Không thể tải SKU", ex);
            request.setAttribute("skuLoadError", true);
            request.setAttribute("product", product);
            request.setAttribute("availableOnly", availableOnly);
            request.getRequestDispatcher("/WEB-INF/sku/list.jsp").forward(request, response);
            return;
        }

        // Giữ các attribute cũ.
        request.setAttribute("product", product);
        request.setAttribute("skuList", skuList);

        // Cấu hình thuộc tính biến thể.
        request.setAttribute(
                "variantAttributes",
                variantAttributes
        );

        // Dữ liệu ảnh SKU mới.
        request.setAttribute(
                "skuImagesBySkuId",
                skuImagesBySkuId
        );

        request.getRequestDispatcher(
                "/WEB-INF/sku/list.jsp"
        ).forward(request, response);
    }

    private void showCreateSku(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Integer productId = parsePositiveInt(request.getParameter("productId"));
        if (productId == null && trimToNull(request.getParameter("productId")) != null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã sản phẩm không hợp lệ.");
            return;
        }
        try {
            List<Product> products = new ProductDAO().getList();
            Product selected = productId == null ? null : products.stream()
                    .filter(p -> p.getProductId() == productId && p.isActive()).findFirst().orElse(null);
            if (productId != null && selected == null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Sản phẩm không hợp lệ hoặc đã ngừng hoạt động.");
                return;
            }
            List<ProductVariant> variants = selected == null ? new ArrayList<>()
                    : new ArrayList<>(new ShopDAO().getProductVariants(productId));
            variants.removeIf(variant -> !variant.isActive());
            request.setAttribute("skuProducts", products);
            request.setAttribute("selectedProduct", selected);
            request.setAttribute("variants", variants);
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Không thể tải trang thêm SKU", ex);
            request.setAttribute("skuLoadError", true);
        }
        request.getRequestDispatcher("/WEB-INF/sku/create.jsp").forward(request, response);
    }

    private void showEditSku(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Integer skuId = parsePositiveInt(request.getParameter("skuId"));
        if (skuId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã SKU không hợp lệ.");
            return;
        }
        try {
            ProductSkuDAO dao = new ProductSkuDAO();
            ProductSku sku = dao.getBySkuId(skuId);
            if (sku == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy SKU.");
                return;
            }
            String state = dao.getOrderStates(sku.getProductId()).get(skuId);
            if ("ALLOCATED".equals(state) || "HISTORY".equals(state)) {
                response.sendError(HttpServletResponse.SC_CONFLICT,
                        "SKU đã gán cho đơn hàng hoặc có lịch sử cần bảo vệ, không thể chỉnh sửa.");
                return;
            }
            Product product = new ProductDAO().getById(sku.getProductId());
            if (product == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy sản phẩm của SKU.");
                return;
            }
            request.setAttribute("sku", sku);
            request.setAttribute("product", product);
        } catch (SQLException | RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Không thể tải trang chỉnh sửa SKU", ex);
            throw new ServletException("Không thể tải SKU để chỉnh sửa.", ex);
        }
        request.getRequestDispatcher("/WEB-INF/sku/edit.jsp").forward(request, response);
    }

    private void showSkuIndex(HttpServletRequest request, HttpServletResponse response, Employee user)
            throws ServletException, IOException {
        request.setAttribute("canManageSku", user.isAdmin());
        boolean availableOnly = !"all".equals(request.getParameter("scope"))
                && (!user.isAdmin() || "available".equals(request.getParameter("scope")));
        request.setAttribute("availableOnly", availableOnly);
        try {
            List<Product> products = new ProductDAO().getList();
            Map<Integer, Product> productMap = new HashMap<>();
            for (Product product : products) productMap.put(product.getProductId(), product);
            ProductSkuDAO dao = new ProductSkuDAO();
            List<ProductSku> skus = new ArrayList<>(dao.getAll());
            Map<Integer, String> states = dao.getOrderStates(0);
            for (ProductSku sku : skus) {
                Product product = productMap.get(sku.getProductId());
                states.putIfAbsent(sku.getSkuId(), product == null ? "INACTIVE" : availability(product, sku));
            }
            request.setAttribute("skuTotalCount", skus.size());
            request.setAttribute("skuAvailableCount", skus.stream()
                    .filter(sku -> "AVAILABLE".equals(states.get(sku.getSkuId()))).count());
            Integer productFilter = parsePositiveInt(request.getParameter("filterProductId"));
            int selected = productFilter != null && productMap.containsKey(productFilter) ? productFilter : 0;
            String search = trimToNull(request.getParameter("q"));
            if (search != null && search.length() > 100) search = search.substring(0, 100);
            final String query = search == null ? "" : search.toLowerCase(Locale.ROOT);
            skus.removeIf(sku -> (selected > 0 && sku.getProductId() != selected)
                    || (availableOnly && !"AVAILABLE".equals(states.get(sku.getSkuId())))
                    || (!query.isEmpty() && !sku.getSkuCode().toLowerCase(Locale.ROOT).contains(query)
                    && (productMap.get(sku.getProductId()) == null
                    || !productMap.get(sku.getProductId()).getProductName().toLowerCase(Locale.ROOT).contains(query))));
            request.setAttribute("skuProducts", products);
            request.setAttribute("skuProductMap", productMap);
            request.setAttribute("selectedProductId", selected);
            request.setAttribute("skuSearch", search);
            request.setAttribute("skuStates", states);
            request.setAttribute("skuReferenced", dao.getReferencedSkus(0));
            request.setAttribute("skuList", paginateSkus(request, skus));
        } catch (SQLException | RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Không thể tải danh sách mã SKU", ex);
            request.setAttribute("skuLoadError", true);
        }
        request.getRequestDispatcher("/WEB-INF/sku/index.jsp").forward(request, response);
    }

    private List<ProductSku> paginateSkus(HttpServletRequest request, List<ProductSku> skus) {
        int count = skus.size();
        int pages = Math.max(1, (count + 19) / 20);
        Integer requested = parsePositiveInt(request.getParameter("page"));
        int page = Math.min(requested == null ? 1 : requested, pages);
        int from = (page - 1) * 20;
        request.setAttribute("skuResultCount", count);
        request.setAttribute("skuPage", page);
        request.setAttribute("skuPageCount", pages);
        return new ArrayList<>(skus.subList(from, Math.min(from + 20, count)));
    }

    private String availability(Product product, ProductSku sku) {
        if (!product.isActive() || !sku.isVariantActive() || !sku.isActive()) {
            return "INACTIVE";
        }
        return sku.getAvailableQuantity() > 0 ? "AVAILABLE" : "NO_STOCK";
    }

    // ========================================
    // 2. XỬ LÝ POST
    // ========================================
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        Employee user = getLoggedInUser(request);

        if (user == null
                || !user.isActive()
                || !user.isAdmin()) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Admin được phép thay đổi SKU."
            );

            return;
        }

        Integer productId = parsePositiveInt(
                request.getParameter("productId")
        );

        if (productId == null) {

            setError(
                    request,
                    "Product ID không hợp lệ."
            );

            redirectToSkuIndex(request, response);
            return;
        }

        String action = request.getParameter("action");
        try {
            if ("delete".equals(action) || "hardDelete".equals(action)) {
                confirmRemoval(request, user, productId, action);
                redirectToSkuList(request, response, productId);
                return;
            }
            Product product = new ProductDAO().getById(productId);
            if (product == null) {
                setError(request, "Không tìm thấy sản phẩm.");
                redirectToSkuIndex(request, response);
                return;
            }

            switch (action == null ? "" : action) {

                case "create":
                case "update":
                    savePhysicalSku(request, product, user, "update".equals(action));
                    break;

                case "createVariant":
                    createVariantWithFirstSku(request, product);
                    break;

                default:

                    throw new IllegalArgumentException(
                            "Thao tác SKU không hợp lệ."
                    );
            }

        } catch (IllegalArgumentException ex) {

            LOGGER.log(
                    Level.WARNING,
                    "Dữ liệu SKU không hợp lệ",
                    ex
            );

            setError(request, ex.getMessage());

        } catch (Exception ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Không thể xử lý SKU",
                    ex
            );

            setError(
                    request,
                    "Không thể lưu SKU. "
                    + "Vui lòng kiểm tra dữ liệu "
                    + "hoặc nhật ký hệ thống."
            );
        }

        redirectToSkuList(
                request,
                response,
                productId
        );
    }

    // ========================================
    // 3. THÊM SKU
    // ========================================
    private void createVariantWithFirstSku(
            HttpServletRequest request,
            Product product) {

        ProductSkuDAO skuDAO = new ProductSkuDAO();

        ProductSku sku = readSkuFromRequest(request, product.getProductId());

        if (skuDAO.checkSkuCodeExists(
                sku.getSkuCode())) {

            throw new IllegalArgumentException(
                    "Mã SKU đã tồn tại: "
                    + sku.getSkuCode()
            );
        }

        List<CategoryAttribute> configs
                = new CategoryAttributeDAO()
                        .getVariantAttributes(
                                product.getCategoryId()
                        );

        int result;
        Long createdSkuId = null;

        if (hasVariantInput(request)) {

            List<SkuAttributeValue> values
                    = readVariantAttributes(
                            request,
                            configs
                    );

            /*
             * insertWithAttributes() trả về
             * ID SKU mới nếu thành công.
             *
             * DAO xử lý SKU, attribute values
             * và usp_OECS_RefreshSkuVariantKey
             * trong một transaction.
             */
            int newSkuId
                    = skuDAO.insertWithAttributes(
                            sku,
                            values
                    );

            result = newSkuId;

            if (newSkuId > 0) {
                createdSkuId = (long) newSkuId;
            }

        } else {

            /*
             * Nếu danh mục có thuộc tính biến thể,
             * không cho tạo SKU thiếu toàn bộ
             * thuộc tính bằng form cũ.
             */
            if (!configs.isEmpty()) {

                throw new IllegalArgumentException(
                        "Danh mục này có thuộc tính biến thể. "
                        + "Vui lòng nhập các thuộc tính SKU."
                );
            }

            // Tương thích danh mục không có biến thể.
            result = skuDAO.insert(sku);
        }

        if (result <= 0) {

            throw new IllegalStateException(
                    "Không thể thêm SKU."
            );
        }

        setSuccess(
                request,
                "Thêm phiên bản SKU thành công."
        );

        writeAuditLog(
                request,
                "CREATE_SKU",
                createdSkuId,
                "Created SKU: " + sku.getSkuCode()
        );
    }

    private void savePhysicalSku(HttpServletRequest request, Product product,
            Employee actor, boolean editing) throws SQLException {
        Integer variantId = parsePositiveInt(request.getParameter("variantId"));
        Integer skuId = editing ? parsePositiveInt(request.getParameter("skuId")) : null;
        if (variantId == null || (editing && skuId == null)) {
            throw new IllegalArgumentException("Vui lòng chọn đúng biến thể và SKU.");
        }
        boolean active = parseBoolean(request.getParameter("isActive"), "Trạng thái mã vật lý");
        if (editing) {
            boolean oldActive = parseBoolean(request.getParameter("oldActive"), "Trạng thái cũ");
            new ProductSkuDAO().savePhysicalSku(product.getProductId(), variantId, skuId,
                    request.getParameter("skuCode"), active, request.getParameter("oldCode"), oldActive,
                    actor.getAccountId(), request.getRemoteAddr());
            setSuccess(request, "Đã cập nhật mã hàng vật lý.");
        } else {
            String input = request.getParameter("skuCodes");
            if (input == null) input = request.getParameter("skuCode");
            List<String> codes = new ArrayList<>();
            if (input != null) {
                for (String line : input.split("\\R")) {
                    if (!line.isBlank()) codes.add(line);
                }
            }
            List<Integer> created = new ProductSkuDAO().createPhysicalSkus(product.getProductId(), variantId,
                    codes, active, actor.getAccountId(), request.getRemoteAddr());
            setSuccess(request, "Đã thêm " + created.size() + " mã hàng vật lý vào biến thể #" + variantId + ".");
        }
    }

    // UC-20.4. Each confirmation belongs to one account, operation and snapshot.
    private static final String PENDING = "skuRemoval.";
    private static final String CURRENT = "currentSkuRemovalToken";

    private void showRemoval(HttpServletRequest request, HttpServletResponse response,
            Employee actor, int productId, String action) throws ServletException, IOException {
        Integer id = parsePositiveInt(request.getParameter("skuId"));
        boolean permanent = "hardDelete".equals(action);
        if (id == null || (!permanent && !"delete".equals(action))) {
            setError(request, "Yêu cầu xác nhận SKU không hợp lệ.");
            redirectToSkuList(request, response, productId);
            return;
        }
        ProductSku sku;
        try {
            sku = new ProductSkuDAO().getBySkuId(id);
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Cannot load SKU confirmation", ex);
            setError(request, "Không thể tải SKU để xác nhận. Vui lòng thử lại.");
            redirectToSkuList(request, response, productId);
            return;
        }
        if (sku == null || sku.getProductId() != productId || (!permanent && !sku.isActive())) {
            setError(request, "SKU không còn hợp lệ. Hãy kiểm tra danh sách mới nhất.");
            redirectToSkuList(request, response, productId);
            return;
        }
        String token = UUID.randomUUID().toString();
        HttpSession session = request.getSession(false);
        synchronized (session) {
            String previous = (String) session.getAttribute(CURRENT);
            if (previous != null) {
                session.removeAttribute(PENDING + previous);
            }
            session.setAttribute(CURRENT, token);
            session.setAttribute(PENDING + token,
                    new SkuHardDeleteDAO.Target(actor.getAccountId(), sku, permanent));
        }
        request.setAttribute("sku", sku);
        request.setAttribute("permanent", permanent);
        request.setAttribute("deleteToken", token);
        request.setAttribute("returnToSkuIndex", "index".equals(request.getParameter("returnTo")));
        request.getRequestDispatcher("/WEB-INF/sku/confirm.jsp").forward(request, response);
    }

    private void confirmRemoval(HttpServletRequest request, Employee actor,
            int productId, String action) throws SQLException {
        Integer id = parsePositiveInt(request.getParameter("skuId"));
        String token = request.getParameter("deleteToken");
        if (id == null || token == null || !"yes".equals(request.getParameter("confirmed"))) {
            throw new IllegalArgumentException("Thiếu mã SKU hoặc xác nhận thao tác.");
        }
        HttpSession session = request.getSession(false);
        SkuHardDeleteDAO.Target target;
        synchronized (session) {
            if (!token.equals(session.getAttribute(CURRENT))) {
                throw new IllegalArgumentException("Xác nhận đã hết hiệu lực. Vui lòng chọn lại SKU.");
            }
            target = (SkuHardDeleteDAO.Target) session.getAttribute(PENDING + token);
            session.removeAttribute(PENDING + token);
            session.removeAttribute(CURRENT);
        }
        if (target == null || target.productId != productId || target.skuId != id
                || target.accountId != actor.getAccountId()
                || target.permanent != "hardDelete".equals(action)) {
            throw new IllegalArgumentException("Thông tin xác nhận không khớp. Hãy chọn lại SKU.");
        }
        new SkuHardDeleteDAO().executeConfirmed(target, actor.getAccountId(), request.getRemoteAddr());
        setSuccess(request, (target.permanent ? "Đã xóa vĩnh viễn SKU " : "Đã ngừng bán SKU ") + target.code);
    }

    // ========================================
    // 6. ĐỌC DỮ LIỆU SKU
    // ========================================
    private ProductSku readSkuFromRequest(HttpServletRequest request, int productId) {
        String code = trimToNull(request.getParameter("skuCode"));
        if (code == null || code.length() > 100) {
            throw new IllegalArgumentException("Mã SKU phải có từ 1 đến 100 ký tự.");
        }
        ProductSku sku = new ProductSku(0, productId, code,
                parseMoney(request.getParameter("priceStr"), "Giá bán"), 0);
        String original = trimToNull(request.getParameter("originalPriceStr"));
        sku.setOriginalPrice(original == null ? null : parseMoney(original, "Giá niêm yết"));
        String active = request.getParameter("isActive");
        sku.setActive(active == null || parseBoolean(active, "Trạng thái SKU"));
        return sku;
    }

    private boolean hasVariantInput(
            HttpServletRequest request) {

        return request.getParameterValues(
                "attributeIds"
        ) != null
                || request.getParameterValues(
                        "attributeValues"
                ) != null;
    }

    // ========================================
    // 8. ĐỌC THUỘC TÍNH BIẾN THỂ
    // ========================================
    private List<SkuAttributeValue> readVariantAttributes(
            HttpServletRequest request,
            List<CategoryAttribute> configs) {

        String[] ids
                = request.getParameterValues("attributeIds");

        String[] values
                = request.getParameterValues("attributeValues");

        if (ids == null
                || values == null
                || ids.length != values.length) {

            throw new IllegalArgumentException(
                    "Danh sách thuộc tính SKU không đồng bộ."
            );
        }

        Map<Integer, CategoryAttribute> allowed
                = new HashMap<>();

        for (CategoryAttribute config : configs) {

            allowed.put(
                    config.getAttributeId(),
                    config
            );
        }

        Set<Integer> submittedIds
                = new HashSet<>();

        Set<Integer> savedIds
                = new HashSet<>();

        List<SkuAttributeValue> result
                = new ArrayList<>();

        for (int i = 0; i < ids.length; i++) {

            Integer attributeId
                    = parsePositiveInt(ids[i]);

            if (attributeId == null
                    || !allowed.containsKey(attributeId)) {

                throw new IllegalArgumentException(
                        "Thuộc tính SKU không thuộc danh mục."
                );
            }

            if (!submittedIds.add(attributeId)) {

                throw new IllegalArgumentException(
                        "Thuộc tính SKU bị trùng."
                );
            }

            CategoryAttribute config
                    = allowed.get(attributeId);

            String value = values[i] == null
                    ? ""
                    : values[i].trim();

            if (value.isEmpty()) {

                if (config.isRequired()) {

                    throw new IllegalArgumentException(
                            "Thiếu thuộc tính bắt buộc: "
                            + config.getAttributeName()
                    );
                }

                continue;
            }

            SkuAttributeValue item
                    = new SkuAttributeValue();

            item.setAttributeId(attributeId);

            String type = config.getDataType();

            if ("TEXT".equals(type)) {

                if (value.length() > 255) {

                    throw new IllegalArgumentException(
                            "Giá trị vượt quá 255 ký tự: "
                            + config.getAttributeName()
                    );
                }

                item.setTextValue(value);

            } else if ("NUMBER".equals(type)) {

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
                            + config.getAttributeName(),
                            ex
                    );
                }

                if (number.precision() > 18) {

                    throw new IllegalArgumentException(
                            "Giá trị NUMBER vượt DECIMAL(18,4): "
                            + config.getAttributeName()
                    );
                }

                item.setNumericValue(number);

            } else if ("BOOLEAN".equals(type)) {

                item.setBooleanValue(
                        parseBoolean(
                                value,
                                config.getAttributeName()
                        )
                );

            } else {

                throw new IllegalArgumentException(
                        "Kiểu thuộc tính SKU không hợp lệ."
                );
            }

            result.add(item);
            savedIds.add(attributeId);
        }

        /*
         * Kiểm tra các thuộc tính bắt buộc.
         *
         * Dùng savedIds để tránh trường hợp
         * form gửi attributeId nhưng giá trị rỗng.
         */
        for (CategoryAttribute config : configs) {

            if (config.isRequired()
                    && !savedIds.contains(
                            config.getAttributeId())) {

                throw new IllegalArgumentException(
                        "Thiếu thuộc tính bắt buộc: "
                        + config.getAttributeName()
                );
            }
        }

        return result;
    }

    // ========================================
    // 9. PARSE GIÁ TIỀN
    // ========================================
    private double parseMoney(
            String input,
            String fieldName) {

        if (input == null || input.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    fieldName + " không được để trống."
            );
        }

        String value = input.trim();

        /*
         * Form JSP hiện tại định dạng VNĐ:
         *
         * 27.990.000 -> 27990000
         * 27990000   -> 27990000
         *
         * Hỗ trợ cả dấu phẩy ngăn cách
         * hàng nghìn từ formatNumber cũ.
         */
        if (value.matches(
                "\\d{1,3}([.,]\\d{3})+")) {

            value = value.replace(".", "")
                    .replace(",", "");

        } else if (!value.matches("\\d+")) {

            throw new IllegalArgumentException(
                    fieldName
                    + " phải là số VNĐ nguyên không âm."
            );
        }

        BigDecimal amount;

        try {

            amount = new BigDecimal(value);

        } catch (NumberFormatException ex) {

            throw new IllegalArgumentException(
                    fieldName + " không hợp lệ."
            );
        }

        /*
         * PRODUCT_VARIANT.price:
         * DECIMAL(18,2)
         */
        if (amount.signum() < 0
                || amount.precision() > 16) {

            throw new IllegalArgumentException(
                    fieldName
                    + " vượt giới hạn DECIMAL(18,2)."
            );
        }

        return amount.doubleValue();
    }

    // ========================================
    // PARSE BOOLEAN
    // ========================================
    private boolean parseBoolean(
            String input,
            String fieldName) {

        String value = input == null
                ? ""
                : input.trim();

        if ("true".equalsIgnoreCase(value)
                || "1".equals(value)) {

            return true;
        }

        if ("false".equalsIgnoreCase(value)
                || "0".equals(value)) {

            return false;
        }

        throw new IllegalArgumentException(
                fieldName + " không hợp lệ."
        );
    }

    // ========================================
    // 12. PARSE ID DƯƠNG
    // ========================================
    private Integer parsePositiveInt(String input) {

        if (input == null || input.trim().isEmpty()) {
            return null;
        }

        try {

            int value
                    = Integer.parseInt(input.trim());

            return value > 0 ? value : null;

        } catch (NumberFormatException ex) {

            return null;
        }
    }

    // ========================================
    // 13. CHUẨN HÓA CHUỖI
    // ========================================
    private String trimToNull(String input) {

        if (input == null || input.trim().isEmpty()) {
            return null;
        }

        return input.trim();
    }

    // ========================================
    // 14. GHI AUDIT LOG
    // ========================================
    private void writeAuditLog(
            HttpServletRequest request,
            String action,
            Long recordId,
            String description) {

        Account user = (Account) request.getSession()
                .getAttribute("loggedInUser");

        if (user == null) {

            LOGGER.warning(
                    "Không tìm thấy user để ghi audit log SKU."
            );

            return;
        }

        try {

            auditLogService.log(
                    user,
                    action,
                    "PRODUCT_SKU",
                    recordId,
                    description,
                    request
            );

        } catch (Exception ex) {

            /*
             * SKU đã lưu thành công.
             * Lỗi audit log không làm đảo ngược
             * transaction đã commit.
             */
            LOGGER.log(
                    Level.SEVERE,
                    "Không thể ghi audit log SKU",
                    ex
            );
        }
    }

    // ========================================
    // 15. THÔNG BÁO
    // ========================================
    private void setSuccess(
            HttpServletRequest request,
            String message) {

        request.getSession().removeAttribute(
                "errorMsg"
        );

        request.getSession().setAttribute(
                "successMsg",
                message
        );
    }

    private void setError(
            HttpServletRequest request,
            String message) {

        request.getSession().removeAttribute(
                "successMsg"
        );

        request.getSession().setAttribute(
                "errorMsg",
                message
        );
    }

    // ========================================
    // 16. REDIRECT VỀ SKU
    // ========================================
    private void redirectToSkuList(
            HttpServletRequest request,
            HttpServletResponse response,
            int productId)
            throws IOException {

        if ("index".equals(request.getParameter("returnTo"))) {
            response.sendRedirect(request.getContextPath() + "/product-sku");
            return;
        }
        Integer variantId = parsePositiveInt(request.getParameter("variantId"));
        response.sendRedirect(request.getContextPath() + "/product-sku?productId=" + productId
                + (variantId == null ? "" : "&variantId=" + variantId + "&scope=all"));
    }

    // ========================================
    // 17. REDIRECT VỀ PRODUCT
    // ========================================
    private void redirectToSkuIndex(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        response.sendRedirect(
                request.getContextPath()
                + "/product-sku"
        );
    }

    private Employee getLoggedInUser(
            HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return null;
        }

        Object value = session.getAttribute("loggedInUser");

        return value instanceof Employee
                ? (Employee) value
                : null;
    }
}
