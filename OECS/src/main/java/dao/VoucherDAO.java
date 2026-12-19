package dao;

import db.DBContext;
import model.Voucher;
import model.VoucherUsage;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class VoucherDAO extends DBContext {

    public List<Voucher> getAllVouchers() {
        List<Voucher> list = new ArrayList<>();

        String sql = "SELECT v.*, DATEADD(HOUR, 7, SYSUTCDATETIME()) AS db_now, "
                + "(SELECT COUNT(*) "
                + "FROM dbo.VOUCHER_USAGE vu, dbo.[ORDER] o "
                + "WHERE vu.order_id = o.order_id "
                + "AND vu.voucher_id = v.voucher_id "
                + "AND o.order_status NOT IN ('CANCELLED', 'EXPIRED')) AS used_count, "
                + "CASE WHEN EXISTS (SELECT 1 FROM dbo.VOUCHER_USAGE h "
                + "WHERE h.voucher_id = v.voucher_id) THEN 1 ELSE 0 END AS has_usage_history "
                + "FROM VOUCHER v "
                + "ORDER BY v.voucher_id DESC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Voucher voucher = mapVoucher(rs);

                int usedCount = rs.getInt("used_count");
                Timestamp now = rs.getTimestamp("db_now");

                voucher.setUsedCount(usedCount);
                voucher.setUsageHistoryExists(
                        rs.getBoolean("has_usage_history"));

                if (voucher.getUsageLimit() != null
                        && usedCount >= voucher.getUsageLimit()) {

                    voucher.setAvailabilityStatus("EXHAUSTED");

                } else if (voucher.getValidFrom().after(now)) {

                    voucher.setAvailabilityStatus("UPCOMING");

                } else if (voucher.getValidTo().before(now)) {

                    voucher.setAvailabilityStatus("EXPIRED");

                } else {

                    voucher.setAvailabilityStatus("AVAILABLE");
                }

                list.add(voucher);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    public Voucher getVoucherById(int voucherId) {

        String sql = "SELECT * FROM VOUCHER WHERE voucher_id = ?";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, voucherId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapVoucher(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public List<Voucher> getAvailableVouchers(double orderTotal, int userId) {

        List<Voucher> list = new ArrayList<>();

        String sql = "SELECT v.* FROM VOUCHER v "
                + "WHERE DATEADD(HOUR, 7, SYSUTCDATETIME()) BETWEEN v.valid_from AND v.valid_to "
                + "AND v.min_order_value <= ? "
                + "AND (v.usage_limit IS NULL OR ( "
                + "SELECT COUNT(*) "
                + "FROM VOUCHER_USAGE vu, dbo.[ORDER] o "
                + "WHERE vu.order_id = o.order_id "
                + "AND vu.voucher_id = v.voucher_id "
                + "AND o.order_status NOT IN ('CANCELLED', 'EXPIRED') "
                + ") < v.usage_limit) "
                + "AND (v.per_user_limit IS NULL OR ( "
                + "SELECT COUNT(*) "
                + "FROM VOUCHER_USAGE vu, dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE vu.order_id = o.order_id "
                + "AND o.customer_id = c.customer_id "
                + "AND vu.voucher_id = v.voucher_id "
                + "AND c.account_id = ? "
                + "AND o.order_status NOT IN ('CANCELLED', 'EXPIRED') "
                + ") < v.per_user_limit "
                + ") "
                + "ORDER BY v.discount_value DESC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDouble(1, orderTotal);
            ps.setInt(2, userId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapVoucher(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    public Voucher getValidVoucher(String code, double orderTotal, int userId) {

        if (code == null || code.trim().isEmpty()) {
            return null;
        }

        String sql = "SELECT v.* FROM VOUCHER v "
                + "WHERE UPPER(v.code) = UPPER(?) "
                + "AND DATEADD(HOUR, 7, SYSUTCDATETIME()) BETWEEN v.valid_from AND v.valid_to "
                + "AND v.min_order_value <= ? "
                + "AND (v.usage_limit IS NULL OR ( "
                + "SELECT COUNT(*) "
                + "FROM VOUCHER_USAGE vu, dbo.[ORDER] o "
                + "WHERE vu.order_id = o.order_id "
                + "AND vu.voucher_id = v.voucher_id "
                + "AND o.order_status NOT IN ('CANCELLED', 'EXPIRED') "
                + ") < v.usage_limit) "
                + "AND (v.per_user_limit IS NULL OR ( "
                + "SELECT COUNT(*) "
                + "FROM VOUCHER_USAGE vu, dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE vu.order_id = o.order_id "
                + "AND o.customer_id = c.customer_id "
                + "AND vu.voucher_id = v.voucher_id "
                + "AND c.account_id = ? "
                + "AND o.order_status NOT IN ('CANCELLED', 'EXPIRED') "
                + ") < v.per_user_limit "
                + ")";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, code.trim());
            ps.setDouble(2, orderTotal);
            ps.setInt(3, userId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapVoucher(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public Voucher getAvailableVoucherById(
            int voucherId, double orderTotal, int userId) {

        Voucher voucher = getVoucherById(voucherId);

        if (voucher == null || voucher.getCode() == null
                || voucher.getCode().trim().isEmpty()
                || voucher.getCode().length() > 50) {
            return null;
        }

        return getValidVoucher(voucher.getCode(), orderTotal, userId);
    }

    public boolean existsCode(String code) {

        if (code == null || code.trim().isEmpty()) {
            return false;
        }

        String sql = "SELECT 1 "
                + "FROM VOUCHER "
                + "WHERE UPPER(code) = UPPER(?)";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, code.trim());

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    public boolean existsCodeExceptId(String code, int voucherId) {

        if (code == null || code.trim().isEmpty()) {
            return false;
        }

        String sql = "SELECT 1 "
                + "FROM VOUCHER "
                + "WHERE UPPER(code) = UPPER(?) "
                + "AND voucher_id <> ?";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, code.trim());
            ps.setInt(2, voucherId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    public boolean insertVoucher(Voucher voucher) {

        if (voucher == null || voucher.getCode() == null
                || voucher.getCode().trim().isEmpty()
                || voucher.getCode().length() > 50) {
            return false;
        }

        String sql = "INSERT INTO VOUCHER "
                + "(code, min_order_value, valid_from, valid_to, "
                + "discount_type, discount_value, max_discount, "
                + "usage_limit, per_user_limit) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(
                        sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, voucher.getCode());
            ps.setDouble(2, voucher.getMinOrderValue());
            ps.setTimestamp(3, voucher.getValidFrom());
            ps.setTimestamp(4, voucher.getValidTo());
            ps.setString(5, voucher.getDiscountType());
            ps.setDouble(6, voucher.getDiscountValue());

            if (voucher.getMaxDiscount() == null) {
                ps.setNull(7, Types.DECIMAL);
            } else {
                ps.setDouble(7, voucher.getMaxDiscount());
            }

            if (voucher.getUsageLimit() == null) {
                ps.setNull(8, Types.INTEGER);
            } else {
                ps.setInt(8, voucher.getUsageLimit());
            }

            if (voucher.getPerUserLimit() == null) {
                ps.setNull(9, Types.INTEGER);
            } else {
                ps.setInt(9, voucher.getPerUserLimit());
            }

            if (ps.executeUpdate() != 1) return false;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) voucher.setVoucherId(keys.getInt(1));
            }
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    public boolean updateVoucher(Voucher voucher) {

        if (voucher == null || voucher.getCode() == null
                || voucher.getCode().trim().isEmpty()
                || voucher.getCode().length() > 50) {
            return false;
        }

        String sql = "UPDATE v SET "
                + "code = ?, "
                + "min_order_value = ?, "
                + "valid_from = ?, "
                + "valid_to = ?, "
                + "discount_type = ?, "
                + "discount_value = ?, "
                + "max_discount = ?, "
                + "usage_limit = ?, "
                + "per_user_limit = ? "
                + "FROM dbo.VOUCHER v "
                + "WHERE v.voucher_id = ? "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.VOUCHER_USAGE vu "
                + "WHERE vu.voucher_id = v.voucher_id)";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, voucher.getCode());
            ps.setDouble(2, voucher.getMinOrderValue());
            ps.setTimestamp(3, voucher.getValidFrom());
            ps.setTimestamp(4, voucher.getValidTo());
            ps.setString(5, voucher.getDiscountType());
            ps.setDouble(6, voucher.getDiscountValue());

            if (voucher.getMaxDiscount() == null) {
                ps.setNull(7, Types.DECIMAL);
            } else {
                ps.setDouble(7, voucher.getMaxDiscount());
            }

            if (voucher.getUsageLimit() == null) {
                ps.setNull(8, Types.INTEGER);
            } else {
                ps.setInt(8, voucher.getUsageLimit());
            }

            if (voucher.getPerUserLimit() == null) {
                ps.setNull(9, Types.INTEGER);
            } else {
                ps.setInt(9, voucher.getPerUserLimit());
            }

            ps.setInt(10, voucher.getVoucherId());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    public boolean deleteVoucher(int voucherId) {

        // Chỉ xóa Voucher chưa có lịch sử sử dụng.
        String sql = "DELETE FROM dbo.VOUCHER "
                + "WHERE voucher_id = ? "
                + "AND NOT EXISTS ( "
                + "SELECT 1 "
                + "FROM dbo.VOUCHER_USAGE "
                + "WHERE voucher_id = ? "
                + ")";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            // ID Voucher cần xóa.
            ps.setInt(1, voucherId);

            // ID Voucher để kiểm tra lịch sử.
            ps.setInt(2, voucherId);

            // Chỉ thành công nếu xóa đúng 1 dòng.
            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    @Deprecated
    public boolean saveVoucherUsage(int voucherId, int orderId, int userId) {

        throw new IllegalStateException(
                "Voucher Usage phải được lưu trong Transaction đặt hàng."
        );
    }

    public int countUsedVouchers() {

        String sql = "SELECT COUNT(DISTINCT voucher_id) "
                + "FROM VOUCHER_USAGE";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                return rs.getInt(1);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return 0;
    }

    public int countAllVoucherUsages() {

        String sql = "SELECT COUNT(*) FROM VOUCHER_USAGE";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                return rs.getInt(1);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return 0;
    }

    public int countVoucherUsageLast7Days() {

        String sql = "SELECT COUNT(*) "
                + "FROM VOUCHER_USAGE "
                + "WHERE used_at >= DATEADD(DAY, -7, DATEADD(HOUR, 7, SYSUTCDATETIME()))";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                return rs.getInt(1);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return 0;
    }

    public List<VoucherUsage> getRecentVoucherUsages() {

        List<VoucherUsage> list = new ArrayList<>();

        String sql = "SELECT vu.usage_id, vu.voucher_id, "
                + "v.code AS voucher_code, vu.order_id, "
                + "c.account_id AS user_id, vu.used_at "
                + "FROM VOUCHER_USAGE vu, VOUCHER v, "
                + "dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE vu.voucher_id = v.voucher_id "
                + "AND vu.order_id = o.order_id "
                + "AND o.customer_id = c.customer_id "
                + "AND vu.used_at >= DATEADD(DAY, -7, DATEADD(HOUR, 7, SYSUTCDATETIME())) "
                + "ORDER BY vu.used_at DESC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapVoucherUsage(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    public List<VoucherUsage> getAllVoucherUsages() {

        List<VoucherUsage> list = new ArrayList<>();

        String sql = "SELECT vu.usage_id, vu.voucher_id, "
                + "v.code AS voucher_code, vu.order_id, "
                + "c.account_id AS user_id, vu.used_at "
                + "FROM VOUCHER_USAGE vu, VOUCHER v, "
                + "dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE vu.voucher_id = v.voucher_id "
                + "AND vu.order_id = o.order_id "
                + "AND o.customer_id = c.customer_id "
                + "ORDER BY vu.used_at DESC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapVoucherUsage(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    public List<VoucherUsage> getVoucherUsagesByVoucherId(int voucherId) {

        List<VoucherUsage> list = new ArrayList<>();

        String sql = "SELECT vu.usage_id, vu.voucher_id, "
                + "v.code AS voucher_code, vu.order_id, "
                + "c.account_id AS user_id, vu.used_at "
                + "FROM VOUCHER_USAGE vu, VOUCHER v, "
                + "dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE vu.voucher_id = v.voucher_id "
                + "AND vu.order_id = o.order_id "
                + "AND o.customer_id = c.customer_id "
                + "AND vu.voucher_id = ? "
                + "ORDER BY vu.used_at DESC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, voucherId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapVoucherUsage(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    public int countUsageByVoucherId(int voucherId) {

        String sql = "SELECT COUNT(*) "
                + "FROM VOUCHER_USAGE "
                + "WHERE voucher_id = ?";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, voucherId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return 0;
    }

    public int countUsageByUser(int voucherId, int accountId) {

        String sql = "SELECT COUNT(*) "
                + "FROM dbo.VOUCHER_USAGE vu, dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE vu.order_id = o.order_id "
                + "AND o.customer_id = c.customer_id "
                + "AND vu.voucher_id = ? "
                + "AND c.account_id = ? "
                + "AND o.order_status NOT IN ('CANCELLED', 'EXPIRED')";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, voucherId);
            ps.setInt(2, accountId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Không thể kiểm tra lượt sử dụng Voucher.", ex
            );
        }

        return 0;
    }

    private Voucher mapVoucher(ResultSet rs) throws SQLException {

        Voucher voucher = new Voucher();

        voucher.setVoucherId(rs.getInt("voucher_id"));
        voucher.setCode(rs.getString("code"));
        voucher.setMinOrderValue(rs.getDouble("min_order_value"));
        voucher.setValidFrom(rs.getTimestamp("valid_from"));
        voucher.setValidTo(rs.getTimestamp("valid_to"));
        voucher.setDiscountType(rs.getString("discount_type"));
        voucher.setDiscountValue(rs.getDouble("discount_value"));

        Object maxDiscount = rs.getObject("max_discount");

        voucher.setMaxDiscount(maxDiscount == null
                ? null : rs.getDouble("max_discount"));

        Object usageLimit = rs.getObject("usage_limit");

        voucher.setUsageLimit(usageLimit == null
                ? null : rs.getInt("usage_limit"));

        Object perUserLimit = rs.getObject("per_user_limit");

        voucher.setPerUserLimit(perUserLimit == null
                ? null : rs.getInt("per_user_limit"));

        return voucher;
    }

    private VoucherUsage mapVoucherUsage(ResultSet rs)
            throws SQLException {

        VoucherUsage usage = new VoucherUsage();

        usage.setUsageId(rs.getInt("usage_id"));
        usage.setVoucherId(rs.getInt("voucher_id"));
        usage.setVoucherCode(rs.getString("voucher_code"));
        usage.setOrderId(rs.getInt("order_id"));
        usage.setUserId(rs.getInt("user_id"));
        usage.setUsedAt(rs.getTimestamp("used_at"));

        return usage;
    }
}
