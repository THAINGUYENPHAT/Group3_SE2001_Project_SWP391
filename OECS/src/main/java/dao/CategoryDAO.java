package dao;

import db.DBContext;
import model.Category;
import model.Product;
import model.Brand;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import java.util.logging.Level;
import java.util.logging.Logger;

public class CategoryDAO extends DBContext {
    private static final Logger LOGGER = Logger.getLogger(CategoryDAO.class.getName());

    private Category mapCategory(ResultSet rs) throws SQLException {
        Object parentValue = rs.getObject("parent_id");

        Integer parentId = parentValue == null
                ? null
                : ((Number) parentValue).intValue();

        return new Category(
                rs.getInt("category_id"),
                rs.getString("category_name"),
                parentId,
                rs.getString("description"),
                rs.getBoolean("is_active")
        );
    }

    public List<Category> getList() {
        List<Category> list = new ArrayList<>();

        String sql = "SELECT category_id, category_name, parent_id, description, is_active "
                + "FROM CATEGORY "
                + "ORDER BY parent_id ASC, "
                + "category_name ASC, category_id ASC";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapCategory(rs));
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot get category list", ex);
            throw new RuntimeException("Cannot get category list", ex);
        }

        return list;
    }

    public List<Category> getActiveCategories() {
        List<Category> list = new ArrayList<>();

        String sql = "SELECT category_id, category_name, parent_id, description, is_active "
                + "FROM CATEGORY "
                + "WHERE is_active = 1 "
                + "ORDER BY parent_id ASC, "
                + "category_name ASC, category_id ASC";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapCategory(rs));
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot get active categories", ex);
            throw new RuntimeException("Cannot get active categories", ex);
        }

        return list;
    }

    public Category getById(int id) {
        Category result = null;
        String sql = "SELECT category_id, category_name, parent_id, description, is_active "
                + "FROM CATEGORY "
                + "WHERE category_id = ?";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    result = mapCategory(rs);
                }
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot get category by ID", ex);
            throw new RuntimeException("Cannot get category by ID", ex);
        }

        return result;
    }

    public boolean isCategoryNameExists(String categoryName) throws SQLException {
        return isCategoryNameExists(categoryName, 0);
    }

    public boolean isCategoryNameExists(
            String categoryName,
            int excludeCategoryId) throws SQLException {
        boolean exists = false;

        if (categoryName != null && !categoryName.trim().isEmpty()) {
            String sql = "SELECT 1 FROM CATEGORY "
                    + "WHERE LOWER(LTRIM(RTRIM(category_name))) "
                    + "= LOWER(LTRIM(RTRIM(?))) "
                    + "AND category_id <> ?";

            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setNString(1, categoryName.trim());
                ps.setInt(2, excludeCategoryId);

                try (ResultSet rs = ps.executeQuery()) {
                    exists = rs.next();
                }
            }
        }

        return exists;
    }

    public int insert(Category category) {
        int result = 0;

        if (isValidCategory(category)) {
            String sql = "INSERT INTO CATEGORY "
                    + "(category_name, parent_id, "
                    + "description, is_active) "
                    + "VALUES (?, ?, ?, ?)";

            try (Connection conn = getConnection()) {
                if (isValidParent(conn, category.getParentId(), null)) {
                    try (PreparedStatement ps = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
                        ps.setNString(1, category.getCategoryName().trim());

                        setParentId(ps, 2, category.getParentId());

                        ps.setNString(3, category.getDescription());

                        ps.setBoolean(4, category.isActive());

                        result = ps.executeUpdate();
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (keys.next()) category.setCategoryId(keys.getInt(1));
                        }
                    }
                }
            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Cannot insert category", ex);
                result = 0;
            }
        }

        return result;
    }

    public int edit(Category category) {
        int result = 0;

        if (isValidCategory(category) && category.getCategoryId() > 0) {
            String sql = "UPDATE CATEGORY "
                    + "SET category_name = ?, parent_id = ?, description = ?, is_active = ? "
                    + "WHERE category_id = ?";

            try (Connection conn = getConnection()) {
                boolean oldAutoCommit = conn.getAutoCommit();

                try {
                    conn.setAutoCommit(false);

                    if (!isValidParent(conn, category.getParentId(), category.getCategoryId())) {
                        conn.rollback();
                    } else {
                        try (PreparedStatement ps = conn.prepareStatement(sql)) {
                            ps.setNString(1, category.getCategoryName().trim());
                            setParentId(ps, 2, category.getParentId());
                            ps.setNString(3, category.getDescription());
                            ps.setBoolean(4, category.isActive());
                            ps.setInt(5, category.getCategoryId());
                            result = ps.executeUpdate();
                        }

                        conn.commit();
                    }
                } catch (SQLException ex) {
                    try {
                        conn.rollback();
                    } catch (SQLException rollbackEx) {
                        ex.addSuppressed(rollbackEx);
                    }

                    LOGGER.log(Level.SEVERE, "Cannot update category", ex);
                    result = 0;
                } finally {
                    try {
                        conn.setAutoCommit(oldAutoCommit);
                    } catch (SQLException ex) {
                        LOGGER.log(Level.WARNING, "Cannot restore autoCommit", ex);
                    }
                }
            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Cannot connect to update category", ex);
                result = 0;
            }
        }

        return result;
    }

    private boolean isValidCategory(Category category) {
        boolean valid = false;

        if (category != null && category.getCategoryName() != null) {
            String name = category.getCategoryName().trim();

            if (!name.isEmpty() && name.length() <= 100) {
                valid = category.getDescription() == null || category.getDescription().length() <= 500;
            }
        }

        return valid;
    }

    private boolean isValidParent(Connection conn, Integer parentId, Integer categoryId) throws SQLException {
        boolean valid = parentId == null;

        if (parentId != null && parentId > 0 && (categoryId == null || !parentId.equals(categoryId))) {
            String sql = "SELECT parent_id FROM CATEGORY WHERE category_id = ?";
            Set<Integer> visited = new HashSet<>();
            Integer currentId = parentId;
            valid = true;

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                while (valid && currentId != null) {
                    if (!visited.add(currentId) || (categoryId != null && currentId.equals(categoryId))) {
                        valid = false;
                    } else {
                        ps.setInt(1, currentId);

                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                Object value = rs.getObject("parent_id");
                                currentId = value == null ? null : ((Number) value).intValue();
                            } else {
                                valid = false;
                            }
                        }
                    }
                }
            }
        }

        return valid;
    }

    private void setParentId(
            PreparedStatement ps,
            int index,
            Integer parentId) throws SQLException {
        if (parentId == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, parentId);
        }
    }

    public int countCategories() {
        String sql = "SELECT COUNT(*) FROM CATEGORY";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot count categories", ex);
            throw new RuntimeException("Cannot count categories", ex);
        }
    }

    public List<Category> searchByName(String keyword) {
        List<Category> list = new ArrayList<>();

        String sql = "SELECT category_id, category_name, parent_id, description, is_active "
                + "FROM CATEGORY "
                + "WHERE category_name LIKE ? "
                + "ORDER BY parent_id ASC, "
                + "category_name ASC, category_id ASC";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, searchPattern(keyword));

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapCategory(rs));
                }
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot search categories", ex);
            throw new RuntimeException("Cannot search categories", ex);
        }

        return list;
    }

    public int countSearchResults(String keyword) {
        String sql = "SELECT COUNT(*) FROM CATEGORY "
                + "WHERE category_name LIKE ?";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, searchPattern(keyword));

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot count category search results", ex);
            throw new RuntimeException("Cannot count category search results", ex);
        }
    }

    public List<Category> getListByPage(
            int page,
            int pageSize) {
        List<Category> list = new ArrayList<>();

        validatePage(page, pageSize);

        String sql = "SELECT category_id, category_name, parent_id, description, is_active "
                + "FROM CATEGORY "
                + "ORDER BY parent_id ASC, "
                + "category_name ASC, category_id ASC "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, offset(page, pageSize));
            ps.setInt(2, pageSize);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapCategory(rs));
                }
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot get categories by page", ex);
            throw new RuntimeException("Cannot get categories by page", ex);
        }

        return list;
    }

    public List<Category> searchByNameAndPage(
            String keyword,
            int page,
            int pageSize) {
        List<Category> list = new ArrayList<>();

        validatePage(page, pageSize);

        String sql = "SELECT category_id, category_name, parent_id, description, is_active "
                + "FROM CATEGORY "
                + "WHERE category_name LIKE ? "
                + "ORDER BY parent_id ASC, "
                + "category_name ASC, category_id ASC "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, searchPattern(keyword));
            ps.setInt(2, offset(page, pageSize));
            ps.setInt(3, pageSize);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapCategory(rs));
                }
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot search categories by page", ex);
            throw new RuntimeException("Cannot search categories by page", ex);
        }

        return list;
    }


    // Reuse the same tree for the category count and the linked product list.
    static String categoryTreeCte(int rootCount) {
        if (rootCount < 1) {
            throw new IllegalArgumentException("Cần ít nhất một danh mục.");
        }
        StringBuilder sql = new StringBuilder(
                "WITH CategoryTree AS ( "
                + "SELECT c.category_id AS root_id, "
                + "c.category_id AS descendant_id, "
                + "CAST('/' + CAST(c.category_id AS VARCHAR(20)) "
                + "+ '/' AS VARCHAR(MAX)) AS category_path "
                + "FROM CATEGORY c "
                + "WHERE c.category_id IN ("
        );

        appendPlaceholders(sql, rootCount);

        sql.append(
                ") "
                + "UNION ALL "
                + "SELECT ct.root_id, child.category_id, "
                + "CAST(ct.category_path "
                + "+ CAST(child.category_id AS VARCHAR(20)) "
                + "+ '/' AS VARCHAR(MAX)) "
                + "FROM CATEGORY child, CategoryTree ct "
                + "WHERE child.parent_id = ct.descendant_id "
                + "AND CHARINDEX( "
                + "'/' + CAST(child.category_id AS VARCHAR(20)) "
                + "+ '/', ct.category_path) = 0 "
                + ") ");
        return sql.toString();
    }

    public Map<Integer, Integer> getProductCounts(
            List<Category> categories) {
        Map<Integer, Integer> counts = new HashMap<>();

        if (categories != null && !categories.isEmpty()) {
            for (Category category : categories) {
                counts.put(category.getCategoryId(), 0);
            }

            StringBuilder sql = new StringBuilder(categoryTreeCte(categories.size()));
            sql.append("SELECT ct.root_id, "
                    + "COUNT(p.product_id) AS total "
                    + "FROM CategoryTree ct "
                    + "LEFT JOIN PRODUCT p "
                    + "ON p.category_id = ct.descendant_id "
                    + "GROUP BY ct.root_id "
                    + "OPTION (MAXRECURSION 32767)"
            );

            try (Connection conn = getConnection(); PreparedStatement ps
                    = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < categories.size(); i++) {
                    ps.setInt(i + 1, categories.get(i).getCategoryId());
                }

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        counts.put(rs.getInt("root_id"), rs.getInt("total"));
                    }
                }
            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Cannot get product counts", ex);
                throw new RuntimeException("Cannot get product counts", ex);
            }
        }

        return counts;
    }

    /**
     * One row per product. Leaf categories use direct equality. For a parent,
     * use the exact subtree and status rules used by getProductCounts.
     */
    public List<Product> getCategoryProducts(int categoryId, boolean includeChildren) {
        if (categoryId <= 0) {
            throw new IllegalArgumentException("Mã danh mục không hợp lệ.");
        }
        String sql = (includeChildren ? categoryTreeCte(1) : "")
                + "SELECT p.product_id, p.product_name, p.model_code, p.image_url, "
                + "p.category_id, p.brand_id, b.brand_name, p.is_active, p.is_archived "
                + "FROM PRODUCT p JOIN BRAND b ON b.brand_id = p.brand_id "
                + (includeChildren
                    ? "WHERE p.category_id IN (SELECT descendant_id FROM CategoryTree) "
                    : "WHERE p.category_id = ? ")
                + "ORDER BY p.category_id, p.product_name, p.product_id "
                + (includeChildren ? "OPTION (MAXRECURSION 32767)" : "");

        List<Product> products = new ArrayList<>();
        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Product product = new Product();
                    product.setProductId(rs.getInt("product_id"));
                    product.setProductName(rs.getString("product_name"));
                    product.setModelCode(rs.getString("model_code"));
                    product.setImageUrl(rs.getString("image_url"));
                    product.setCategoryId(rs.getInt("category_id"));
                    product.setActive(rs.getBoolean("is_active"));
                    product.setArchived(rs.getBoolean("is_archived"));

                    Brand brand = new Brand();
                    brand.setBrandId(rs.getInt("brand_id"));
                    brand.setBrandName(rs.getString("brand_name"));
                    product.setBrandId(brand.getBrandId());
                    product.setBrand(brand);
                    products.add(product);
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Không thể tải sản phẩm của danh mục.", ex);
        }
        return products;
    }

    public Map<Integer, Integer> getChildCounts(
            List<Category> categories) {
        Map<Integer, Integer> counts = new HashMap<>();

        if (categories != null && !categories.isEmpty()) {
            for (Category category : categories) {
                counts.put(category.getCategoryId(), 0);
            }

            StringBuilder sql = new StringBuilder(
                    "SELECT parent_id, COUNT(*) AS total "
                    + "FROM CATEGORY "
                    + "WHERE parent_id IN ("
            );

            appendPlaceholders(sql, categories.size());

            sql.append(") GROUP BY parent_id");

            try (Connection conn = getConnection(); PreparedStatement ps
                    = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < categories.size(); i++) {
                    ps.setInt(i + 1, categories.get(i).getCategoryId());
                }

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        counts.put(rs.getInt("parent_id"), rs.getInt("total"));
                    }
                }
            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Cannot get child counts", ex);
                throw new RuntimeException("Cannot get child counts", ex);
            }
        }

        return counts;
    }

    public int countProductsByCategoryId(int categoryId) {
        String sql = "SELECT COUNT(*) FROM PRODUCT "
                + "WHERE category_id = ?";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot count category products", ex);
            throw new RuntimeException("Cannot count category products", ex);
        }
    }

    public int countChildCategories(int categoryId) {
        String sql = "SELECT COUNT(*) FROM CATEGORY "
                + "WHERE parent_id = ?";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot count child categories", ex);
            throw new RuntimeException("Cannot count child categories", ex);
        }
    }

    public int delete(Category category) {
        int result = 0;

        if (category != null && category.getCategoryId() > 0) {
            result = setCategoryActive(category.getCategoryId(), false);
        }

        return result;
    }

    public int setCategoryActive(
            int categoryId,
            boolean active) {
        int result = 0;

        if (categoryId > 0) {
            String sql = "UPDATE CATEGORY "
                    + "SET is_active = ? "
                    + "WHERE category_id = ?";

            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setBoolean(1, active);
                ps.setInt(2, categoryId);

                result = ps.executeUpdate();
            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Cannot change category status", ex);
                result = 0;
            }
        }

        return result;
    }

    private static void appendPlaceholders(
            StringBuilder sql,
            int count) {
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                sql.append(", ");
            }

            sql.append("?");
        }
    }

    private String searchPattern(String keyword) {
        return "%" + (keyword == null
                ? ""
                : keyword.trim()) + "%";
    }

    private void validatePage(int page, int pageSize) {
        if (page <= 0 || pageSize <= 0) {
            throw new IllegalArgumentException("Page và pageSize phải lớn hơn 0.");
        }
    }

    private int offset(int page, int pageSize) {
        long value = ((long) page - 1) * pageSize;

        if (value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Giá trị phân trang quá lớn.");
        }

        return (int) value;
    }
}
