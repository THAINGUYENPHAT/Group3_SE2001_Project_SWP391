package dao;

import db.DBContext;
import model.Brand;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import java.util.logging.Level;
import java.util.logging.Logger;

public class BrandDAO extends DBContext {

    private static final Logger LOGGER
            = Logger.getLogger(BrandDAO.class.getName());

    // FR-14 applies to deactivation from both the edit and delete forms.
    private static final String NO_LINKED_PRODUCTS =
            "NOT EXISTS (SELECT 1 FROM dbo.PRODUCT WITH (UPDLOCK, HOLDLOCK) WHERE brand_id = ?)";

    private static Brand mapBrand(ResultSet rs)
            throws SQLException {

        return new Brand(
                rs.getInt("brand_id"),
                rs.getString("brand_name"),
                rs.getString("logo_url"),
                rs.getBoolean("is_active")
        );
    }

    public List<Brand> getList() {

        List<Brand> list = new ArrayList<>();

        String sql = "SELECT brand_id, brand_name, logo_url, is_active "
                + "FROM BRAND "
                + "ORDER BY brand_id";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapBrand(rs));
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Cannot load brand list",
                    ex
            );
        }

        return list;
    }

    public List<Brand> getActiveBrands() {

        List<Brand> list = new ArrayList<>();

        String sql = "SELECT brand_id, brand_name, logo_url, is_active "
                + "FROM BRAND "
                + "WHERE is_active = 1 "
                + "ORDER BY brand_name, brand_id";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapBrand(rs));
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Cannot load active brands",
                    ex
            );
        }

        return list;
    }

    /**
     * UC-17.3 and UC-17.4 return null for a missing brand and propagate SQL errors so the
     * controller can report a technical failure.
     */
    public Brand getById(int id) throws SQLException {
        try (Connection conn = getConnection()) {
            return findBrand(conn, id, false);
        }
    }

    /**
     * UC-17.4 optionally locks the current brand while the service compares it with the
     * confirmed name and logo.
     */
    public static Brand findBrand(Connection conn, int id, boolean lock) throws SQLException {
        String sql = "SELECT brand_id, brand_name, logo_url, is_active FROM dbo.BRAND "
                + (lock ? "WITH (UPDLOCK, HOLDLOCK) " : "")
                + "WHERE brand_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapBrand(rs) : null;
            }
        }
    }

    /**
     * UC-17.2 and UC-17.3 lock the name check until commit and exclude the brand being edited to
     * prevent duplicate names during concurrent saves.
     */
    public static boolean isNameExists(Connection conn, String name, int excludeId) throws SQLException {
        String sql = "SELECT 1 FROM dbo.BRAND WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE LOWER(LTRIM(RTRIM(brand_name))) = LOWER(?) AND brand_id <> ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, name.trim());
            ps.setInt(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * UC-17.4 counts all product references for the confirmation page. Deactivation checks
     * them again inside the write transaction.
     */
    public int countProductsByBrandId(int brandId) {

        String sql
                = "SELECT COUNT(*) "
                + "FROM PRODUCT "
                + "WHERE brand_id = ?";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, brandId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Cannot count products by brand",
                    ex
            );

            throw new RuntimeException(
                    "Cannot count products",
                    ex
            );
        }
    }

    /**
     * UC-17.1 loads product counts for the current page in one query and shows zero for brands
     * without products.
     */
    public Map<Integer, Integer> getProductCounts(
            List<Brand> brandList) {

        Map<Integer, Integer> productCounts
                = new HashMap<>();

        if (brandList == null || brandList.isEmpty()) {
            return productCounts;
        }

        for (Brand brand : brandList) {
            productCounts.put(brand.getBrandId(), 0);
        }

        StringBuilder sql = new StringBuilder(
                "SELECT brand_id, COUNT(*) AS total "
                + "FROM PRODUCT "
                + "WHERE brand_id IN ("
        );

        appendPlaceholders(sql, brandList.size());

        sql.append(") GROUP BY brand_id");

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < brandList.size(); i++) {

                ps.setInt(
                        i + 1,
                        brandList.get(i).getBrandId()
                );
            }

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    productCounts.put(
                            rs.getInt("brand_id"),
                            rs.getInt("total")
                    );
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Cannot count products by brands",
                    ex
            );

            throw new RuntimeException(
                    "Cannot count products by brands",
                    ex
            );
        }

        return productCounts;
    }

    /**
     * UC-17.2 creates an active brand and returns its generated ID for the audit event in the
     * same transaction.
     */
    public static int insert(Connection conn, Brand brand) throws SQLException {
        String sql = "INSERT INTO dbo.BRAND (brand_name, logo_url, is_active) "
                + "OUTPUT INSERTED.brand_id VALUES (?, ?, 1)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, brand.getBrandName());
            ps.setString(2, brand.getLogoUrl());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Không tạo được thương hiệu.");
                }
                return rs.getInt(1);
            }
        }
    }

    /**
     * UC-17.3 saves the brand fields together. FR-14 blocks active-to-inactive changes with linked products.
     */
    public static boolean edit(Connection conn, Brand brand) throws SQLException {
        String sql = "UPDATE dbo.BRAND SET brand_name = ?, logo_url = ?, is_active = ? "
                + "WHERE brand_id = ? AND (? = 1 OR is_active = 0 OR " + NO_LINKED_PRODUCTS + ")";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, brand.getBrandName());
            ps.setString(2, brand.getLogoUrl());
            ps.setBoolean(3, brand.isActive());
            ps.setInt(4, brand.getBrandId());
            ps.setBoolean(5, brand.isActive());
            ps.setInt(6, brand.getBrandId());
            return ps.executeUpdate() == 1;
        }
    }

    /**
     * UC-17.4 (FR-14) deactivates an active brand only if no product references it. Hold the
     * reference check until the audit event and change commit together.
     */
    public static boolean delete(Connection conn, int id) throws SQLException {
        String sql = "UPDATE dbo.BRAND SET is_active = 0 WHERE brand_id = ? AND is_active = 1 "
                + "AND " + NO_LINKED_PRODUCTS;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.setInt(2, id);
            return ps.executeUpdate() == 1;
        }
    }

    public List<Brand> searchByName(String keyword) {

        List<Brand> list = new ArrayList<>();

        String sql = "SELECT brand_id, brand_name, logo_url, is_active "
                + "FROM BRAND "
                + "WHERE LOWER(brand_name) LIKE LOWER(?) ESCAPE '\\' "
                + "ORDER BY brand_id";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setNString(1, searchPattern(keyword));

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    list.add(mapBrand(rs));
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Cannot search brands",
                    ex
            );

            throw new RuntimeException(
                    "Cannot search brands",
                    ex
            );
        }

        return list;
    }

    /** UC-17.1 lists brands in ID order, including inactive records retained for history. */
    public List<Brand> getListByPage(
            int page,
            int pageSize) {

        List<Brand> list = new ArrayList<>();

        validatePage(page, pageSize);

        String sql = "SELECT brand_id, brand_name, logo_url, is_active "
                + "FROM BRAND "
                + "ORDER BY brand_id "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, calculateOffset(page, pageSize));
            ps.setInt(2, pageSize);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    list.add(mapBrand(rs));
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Cannot load brands by page",
                    ex
            );

            throw new RuntimeException(
                    "Cannot load brands by page",
                    ex
            );
        }

        return list;
    }

    /**
     * UC-17.1 applies the name filter before pagination so each page contains only matching
     * brands.
     */
    public List<Brand> searchByNameAndPage(
            String keyword,
            int page,
            int pageSize) {

        List<Brand> list = new ArrayList<>();

        validatePage(page, pageSize);

        String sql = "SELECT brand_id, brand_name, logo_url, is_active "
                + "FROM BRAND "
                + "WHERE LOWER(brand_name) LIKE LOWER(?) ESCAPE '\\' "
                + "ORDER BY brand_id "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setNString(1, searchPattern(keyword));
            ps.setInt(2, calculateOffset(page, pageSize));
            ps.setInt(3, pageSize);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    list.add(mapBrand(rs));
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Cannot search brands by page",
                    ex
            );

            throw new RuntimeException(
                    "Cannot search brands by page",
                    ex
            );
        }

        return list;
    }

    public int countSearchResults(String keyword) {

        String sql
                = "SELECT COUNT(*) "
                + "FROM BRAND "
                + "WHERE LOWER(brand_name) LIKE LOWER(?) ESCAPE '\\'";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setNString(1, searchPattern(keyword));

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next()
                        ? rs.getInt(1)
                        : 0;
            }

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Cannot count searched brands",
                    ex
            );

            throw new RuntimeException(
                    "Cannot count searched brands",
                    ex
            );
        }
    }

    /** UC-17.1: Count brands with products using the same rule as the list badge. */
    public int countTradingBrands(String keyword) {
        String sql = "SELECT COUNT(*) FROM BRAND b "
                + "WHERE LOWER(b.brand_name) LIKE LOWER(?) ESCAPE '\\' "
                + "AND EXISTS (SELECT 1 FROM PRODUCT p WHERE p.brand_id = b.brand_id)";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, searchPattern(keyword));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Không thể đếm thương hiệu đang kinh doanh.", ex);
        }
    }

    /**
     * UC-17.2 and UC-17.3: Locate a saved brand in the list ordered by ID.
     * Counting earlier rows also works when identity values have gaps.
     */
    public int countBrandsBefore(int brandId) {
        String sql = "SELECT COUNT(*) FROM dbo.BRAND WHERE brand_id < ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, brandId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Cannot locate the saved brand", ex);
        }
    }

    public int countBrands() {

        String sql
                = "SELECT COUNT(*) FROM BRAND";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            return rs.next()
                    ? rs.getInt(1)
                    : 0;

        } catch (SQLException ex) {
            LOGGER.log(
                    Level.SEVERE,
                    "Cannot count brands",
                    ex
            );

            throw new RuntimeException(
                    "Cannot count brands",
                    ex
            );
        }
    }

    private void appendPlaceholders(
            StringBuilder sql,
            int count) {

        for (int i = 0; i < count; i++) {

            if (i > 0) {
                sql.append(", ");
            }

            sql.append("?");
        }
    }

    /** UC-17.1: Treat SQL Server LIKE wildcards as literal characters in a brand name. */
    private String searchPattern(String keyword) {
        String value = keyword == null ? "" : keyword.trim();
        return "%" + value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
                .replace("[", "\\[") + "%";
    }

    private void validatePage(
            int page,
            int pageSize) {

        if (page <= 0 || pageSize <= 0) {
            throw new IllegalArgumentException(
                    "Page và pageSize phải lớn hơn 0."
            );
        }
    }

    private int calculateOffset(
            int page,
            int pageSize) {

        long offset
                = ((long) page - 1) * pageSize;

        if (offset > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "Giá trị phân trang quá lớn."
            );
        }

        return (int) offset;
    }
}
