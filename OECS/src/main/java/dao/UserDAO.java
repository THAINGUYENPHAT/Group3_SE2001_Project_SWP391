package dao;

import db.DBContext;
import model.Role;
import model.User;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UserDAO extends DBContext {

    private static final Logger LOGGER
            = Logger.getLogger(UserDAO.class.getName());

    private static final String ACTIVE
            = "(a.is_active = 1 "
            + "AND a.deleted_at IS NULL "
            + "AND (a.locked_until IS NULL "
            + "OR a.locked_until <= SYSDATETIME()))";

    private static final String VALID_PROFILE
            = "((a.account_type = 'CUSTOMER' "
            + "AND c.customer_id IS NOT NULL) "
            + "OR (a.account_type = 'EMPLOYEE' "
            + "AND e.employee_id IS NOT NULL "
            + "AND r.role_name IN ('ADMIN', 'STAFF')))";

    private static final String SELECT_USER
            = "SELECT a.account_id, "
            + "a.username, a.email, a.account_type, "
            + "a.created_at, c.customer_id, "
            + "e.employee_id, e.role_id, "
            + "COALESCE(c.full_name, e.full_name) AS full_name, "
            + "COALESCE(c.phone, e.phone) AS phone, "
            + "CASE WHEN a.account_type = 'CUSTOMER' "
            + "THEN 'CUSTOMER' ELSE r.role_name END AS role_name, "
            + "CASE WHEN " + ACTIVE
            + " THEN 1 ELSE 0 END AS is_active, "
            + "ca.address_line AS default_address "
            + "FROM dbo.ACCOUNT a "
            + "LEFT JOIN dbo.CUSTOMER c "
            + "ON c.account_id = a.account_id "
            + "AND a.account_type = 'CUSTOMER' "
            + "LEFT JOIN dbo.EMPLOYEE e "
            + "ON e.account_id = a.account_id "
            + "AND a.account_type = 'EMPLOYEE' "
            + "LEFT JOIN dbo.[ROLE] r "
            + "ON r.role_id = e.role_id "
            + "LEFT JOIN dbo.CUSTOMER_ADDRESS ca "
            + "ON ca.customer_id = c.customer_id "
            + "AND ca.is_default = 1 "
            + "AND ca.is_deleted = 0 "
            + "WHERE " + VALID_PROFILE + " ";

    // =====================================================
    // 1. MAP RESULTSET TO USER
    // =====================================================
    private User mapUser(ResultSet rs) throws SQLException {

        User user = new User();

        user.setAccountId(rs.getInt("account_id"));

        int customerId = rs.getInt("customer_id");
        user.setCustomerId(rs.wasNull() ? null : customerId);

        int employeeId = rs.getInt("employee_id");
        user.setEmployeeId(rs.wasNull() ? null : employeeId);

        user.setAccountType(rs.getString("account_type"));
        user.setUsername(rs.getString("username"));
        user.setEmail(rs.getString("email"));
        user.setFullName(rs.getString("full_name"));
        user.setPhone(rs.getString("phone"));
        user.setCreatedAt(rs.getTimestamp("created_at"));
        user.setActive(rs.getBoolean("is_active"));
        user.setRoleId(rs.getInt("role_id"));
        user.setRoleName(rs.getString("role_name"));
        user.setAddress(rs.getString("default_address"));

        return user;
    }

    private Connection openConnection() throws SQLException {

        Connection conn = getConnection();

        if (conn == null) {
            throw new SQLException("Database connection unavailable");
        }

        return conn;
    }

    // =====================================================
    // 2. LOGIN
    // =====================================================
    public User login(String account, String rawPassword) {

        if (account == null || rawPassword == null) {
            return null;
        }

        String sql = SELECT_USER
                + "AND (a.username = ? OR a.email = ?) "
                + "AND a.password_hash = ?";

        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, account.trim());
            ps.setString(2, account.trim());
            ps.setString(3, hashMd5(rawPassword));

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapUser(rs);
                }
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể truy vấn tài khoản đăng nhập", ex);
        }

        return null;
    }

    // =====================================================
    // 3. GET ACCOUNT BY ID
    // =====================================================
    public User getAccountById(int accountId) {

        String sql = SELECT_USER
                + "AND a.account_id = ?";

        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapUser(rs);
                }
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể truy vấn tài khoản", ex);
        }

        return null;
    }

    public User getUserById(int accountId) {
        return getAccountById(accountId);
    }

    public User getProfileById(int accountId) {
        return getAccountById(accountId);
    }

    // =====================================================
    // 4. CHECK USER EXIST
    // =====================================================
    public boolean checkUserExist(String username, String email) {

        String sql = "SELECT account_id "
                + "FROM dbo.ACCOUNT "
                + "WHERE username = ? OR email = ?";

        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, username);
            ps.setString(2, email);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể kiểm tra tài khoản", ex);
        }
    }

    // =====================================================
    // 5. REGISTER CUSTOMER
    // =====================================================
    public boolean register(
            String username,
            String email,
            String password,
            String phone,
            String fullName) {

        return createAccount(
                username,
                email,
                password,
                phone,
                fullName,
                null
        );
    }

    @Deprecated
    public boolean register(
            String username,
            String email,
            String password,
            String phone) {

        throw new IllegalArgumentException(
                "Đăng ký cần cung cấp fullName");
    }

    // =====================================================
    // 6. CREATE ACCOUNT AND PROFILE
    // =====================================================
    private boolean createAccount(
            String username,
            String email,
            String password,
            String phone,
            String fullName,
            Integer roleId) {

        if (username == null
                || email == null
                || password == null
                || fullName == null
                || fullName.trim().isEmpty()
                || fullName.trim().length() > 100) {

            return false;
        }

        String accountSql
                = "INSERT INTO dbo.ACCOUNT "
                + "(username, email, password_hash, account_type) "
                + "VALUES (?, ?, ?, ?)";

        String profileSql;

        if (roleId == null) {

            profileSql
                    = "INSERT INTO dbo.CUSTOMER "
                    + "(account_id, full_name, phone) "
                    + "VALUES (?, ?, ?)";

        } else {

            profileSql
                    = "INSERT INTO dbo.EMPLOYEE "
                    + "(account_id, full_name, phone, role_id) "
                    + "SELECT ?, ?, ?, role_id "
                    + "FROM dbo.[ROLE] "
                    + "WHERE role_id = ? "
                    + "AND role_name IN ('ADMIN', 'STAFF')";
        }

        try (Connection conn = openConnection()) {

            conn.setAutoCommit(false);

            try {

                int accountId;

                try (PreparedStatement ps = conn.prepareStatement(
                        accountSql,
                        Statement.RETURN_GENERATED_KEYS)) {

                    ps.setString(1, username.trim());
                    ps.setString(2, email.trim());
                    ps.setString(3, hashMd5(password));

                    ps.setString(
                            4,
                            roleId == null
                                    ? "CUSTOMER"
                                    : "EMPLOYEE"
                    );

                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("ACCOUNT insert failed");
                    }

                    try (ResultSet keys = ps.getGeneratedKeys()) {

                        if (!keys.next()) {
                            throw new SQLException(
                                    "No generated account_id");
                        }

                        accountId = keys.getInt(1);
                    }
                }

                try (PreparedStatement ps
                        = conn.prepareStatement(profileSql)) {

                    ps.setInt(1, accountId);
                    ps.setNString(2, fullName.trim());

                    ps.setString(
                            3,
                            phone == null ? null : phone.trim()
                    );

                    if (roleId != null) {
                        ps.setInt(4, roleId);
                    }

                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Profile insert failed");
                    }
                }

                conn.commit();

                return true;

            } catch (SQLException | RuntimeException ex) {

                conn.rollback();

                LOGGER.log(
                        Level.WARNING,
                        "Không thể tạo tài khoản và hồ sơ",
                        ex
                );

                return false;
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi transaction tạo tài khoản",
                    ex
            );
        }

        return false;
    }

    // =====================================================
    // 7. GET ALL USERS
    // =====================================================
    public List<User> getAllUsers(
            String keyword,
            Integer roleId,
            String status,
            String sort) {

        List<User> result = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        StringBuilder sql = new StringBuilder(SELECT_USER);

        if (keyword != null && !keyword.trim().isEmpty()) {

            sql.append(
                    "AND (a.username LIKE ? "
                    + "OR a.email LIKE ? "
                    + "OR COALESCE(c.phone, e.phone) LIKE ? "
                    + "OR COALESCE(c.full_name, e.full_name) LIKE ?) "
            );

            String key = "%" + keyword.trim() + "%";

            for (int i = 0; i < 4; i++) {
                params.add(key);
            }
        }

        if (roleId != null) {

            sql.append("AND e.role_id = ? ");
            params.add(roleId);
        }

        if ("active".equalsIgnoreCase(status)) {

            sql.append("AND ").append(ACTIVE).append(" ");

        } else if ("locked".equalsIgnoreCase(status)) {

            sql.append("AND NOT ").append(ACTIVE).append(" ");
        }

        if ("oldest".equals(sort)) {

            sql.append("ORDER BY a.created_at ASC, a.account_id ASC");

        } else if ("username_asc".equals(sort)) {

            sql.append("ORDER BY a.username ASC");

        } else if ("username_desc".equals(sort)) {

            sql.append("ORDER BY a.username DESC");

        } else {

            sql.append("ORDER BY a.created_at DESC, a.account_id DESC");
        }

        try (Connection conn = openConnection(); PreparedStatement ps
                = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {

                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    result.add(mapUser(rs));
                }
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi danh sách tài khoản",
                    ex
            );
        }

        return result;
    }

    // =====================================================
    // 8. GET ALL ROLES
    // =====================================================
    public List<Role> getAllRoles() {

        List<Role> roles = new ArrayList<>();

        String sql = "SELECT role_id, role_name "
                + "FROM dbo.[ROLE] "
                + "ORDER BY role_id";

        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                roles.add(new Role(
                        rs.getInt("role_id"),
                        rs.getString("role_name")
                ));
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi danh sách role",
                    ex
            );
        }

        return roles;
    }

    // =====================================================
    // 9. CREATE EMPLOYEE
    // =====================================================
    public boolean createUser(User user, String rawPassword) {

        if (user == null || user.getRoleId() <= 0) {
            return false;
        }

        return createAccount(
                user.getUsername(),
                user.getEmail(),
                rawPassword,
                user.getPhone(),
                user.getFullName(),
                user.getRoleId()
        );
    }

    // =====================================================
    // 10. UPDATE PROFILE
    // =====================================================
    public boolean updateProfile(
            int accountId,
            String email,
            String phone,
            String address,
            String fullName) {

        try (Connection conn = openConnection()) {

            conn.setAutoCommit(false);

            try {

                String type;

                String typeSql
                        = "SELECT account_type "
                        + "FROM dbo.ACCOUNT "
                        + "WHERE account_id = ?";

                try (PreparedStatement ps
                        = conn.prepareStatement(typeSql)) {

                    ps.setInt(1, accountId);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {
                            throw new SQLException("Account not found");
                        }

                        type = rs.getString("account_type");
                    }
                }

                String accountSql
                        = "UPDATE dbo.ACCOUNT "
                        + "SET email = ? "
                        + "WHERE account_id = ?";

                try (PreparedStatement ps
                        = conn.prepareStatement(accountSql)) {

                    ps.setString(1, email);
                    ps.setInt(2, accountId);

                    if (ps.executeUpdate() != 1) {

                        throw new SQLException("Account update failed");
                    }
                }

                boolean customer = "CUSTOMER".equals(type);

                if (!customer && !"EMPLOYEE".equals(type)) {
                    throw new SQLException("Unknown account type");
                }

                String profileSql;

                if (customer) {

                    profileSql
                            = "UPDATE dbo.CUSTOMER "
                            + "SET phone = ? "
                            + "WHERE account_id = ?";

                } else {

                    profileSql
                            = "UPDATE dbo.EMPLOYEE "
                            + "SET phone = ? "
                            + "WHERE account_id = ?";
                }

                try (PreparedStatement ps
                        = conn.prepareStatement(profileSql)) {

                    ps.setString(1, phone);
                    ps.setInt(2, accountId);

                    if (ps.executeUpdate() != 1) {

                        throw new SQLException("Profile update failed");
                    }
                }

                if (customer
                        && address != null
                        && !address.trim().isEmpty()) {

                    int customerId;
                    String actualName;

                    String customerSql
                            = "SELECT customer_id, full_name "
                            + "FROM dbo.CUSTOMER "
                            + "WHERE account_id = ?";

                    try (PreparedStatement ps
                            = conn.prepareStatement(customerSql)) {

                        ps.setInt(1, accountId);

                        try (ResultSet rs = ps.executeQuery()) {

                            if (!rs.next()) {

                                throw new SQLException(
                                        "Customer not found");
                            }

                            customerId = rs.getInt("customer_id");
                            actualName = rs.getString("full_name");
                        }
                    }

                    String updateAddressSql
                            = "UPDATE dbo.CUSTOMER_ADDRESS "
                            + "SET address_line = ?, phone_number = ? "
                            + "WHERE customer_id = ? "
                            + "AND is_default = 1 "
                            + "AND is_deleted = 0";

                    int rows;

                    try (PreparedStatement ps
                            = conn.prepareStatement(updateAddressSql)) {

                        ps.setNString(1, address.trim());
                        ps.setString(2, phone);
                        ps.setInt(3, customerId);

                        rows = ps.executeUpdate();
                    }

                    if (rows == 0) {

                        String insertAddressSql
                                = "INSERT INTO dbo.CUSTOMER_ADDRESS "
                                + "(customer_id, recipient_name, "
                                + "phone_number, address_line, is_default) "
                                + "VALUES (?, ?, ?, ?, 1)";

                        try (PreparedStatement ps
                                = conn.prepareStatement(insertAddressSql)) {

                            ps.setInt(1, customerId);
                            ps.setNString(2, actualName);
                            ps.setString(3, phone);
                            ps.setNString(4, address.trim());

                            if (ps.executeUpdate() != 1) {

                                throw new SQLException(
                                        "Address insert failed");
                            }
                        }
                    }
                }

                conn.commit();

                return true;

            } catch (SQLException | RuntimeException ex) {

                conn.rollback();

                LOGGER.log(
                        Level.WARNING,
                        "Lỗi cập nhật profile",
                        ex
                );

                return false;
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi transaction profile",
                    ex
            );
        }

        return false;
    }

    // =====================================================
    // 11. CHANGE PASSWORD
    // =====================================================
    public boolean changePassword(
            int accountId,
            String rawOldPassword,
            String rawNewPassword) {

        if (rawOldPassword == null
                || rawNewPassword == null
                || rawNewPassword.length() < 6
                || rawNewPassword.length() > 128) {

            return false;
        }

        String sql
                = "UPDATE dbo.ACCOUNT "
                + "SET password_hash = ? "
                + "WHERE account_id = ? "
                + "AND password_hash = ? "
                + "AND is_active = 1 "
                + "AND deleted_at IS NULL";

        try (Connection conn = openConnection()) {

            conn.setAutoCommit(false);

            try {

                try (PreparedStatement ps
                        = conn.prepareStatement(sql)) {

                    ps.setString(
                            1,
                            hashMd5(rawNewPassword)
                    );

                    ps.setInt(2, accountId);

                    ps.setString(
                            3,
                            hashMd5(rawOldPassword)
                    );

                    if (ps.executeUpdate() != 1) {

                        conn.rollback();
                        return false;
                    }
                }

                String invalidateSql
                        = "UPDATE dbo.PASSWORD_RESET_TOKEN "
                        + "SET used_at = SYSDATETIME() "
                        + "WHERE account_id = ? "
                        + "AND used_at IS NULL";

                try (PreparedStatement ps
                        = conn.prepareStatement(invalidateSql)) {

                    ps.setInt(1, accountId);
                    ps.executeUpdate();
                }

                conn.commit();
                return true;

            } catch (SQLException | RuntimeException ex) {

                conn.rollback();

                LOGGER.log(
                        Level.SEVERE,
                        "Lỗi đổi mật khẩu",
                        ex
                );

                return false;
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi kết nối database",
                    ex
            );

            return false;
        }
    }
    // =====================================================
    // 12. UPDATE ACCOUNT STATUS
    // =====================================================

    public boolean updateUserStatus(
            int accountId,
            boolean active) {

        String sql = "UPDATE dbo.ACCOUNT "
                + "SET is_active = ?, "
                + "locked_until = CASE WHEN ? = 1 "
                + "THEN NULL ELSE locked_until END, "
                + "failed_login_attempts = CASE WHEN ? = 1 "
                + "THEN 0 ELSE failed_login_attempts END "
                + "WHERE account_id = ? "
                + "AND deleted_at IS NULL";

        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setBoolean(1, active);
            ps.setBoolean(2, active);
            ps.setBoolean(3, active);
            ps.setInt(4, accountId);

            return ps.executeUpdate() == 1;

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi cập nhật trạng thái",
                    ex
            );
        }

        return false;
    }

    // =====================================================
    // 13. FIND BY EMAIL
    // =====================================================
    public User findByEmail(String email) throws SQLException {

        String sql = SELECT_USER
                + "AND a.email = ?";

        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, email);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapUser(rs);
                }
            }
        }

        return null;
    }

    // =====================================================
    // 14. RESET PASSWORD
    // =====================================================
   // =====================================================
// 14. RESET PASSWORD
// =====================================================
public boolean resetPassword(
        Connection connection,
        int accountId,
        String rawNewPassword)
        throws SQLException {

    if (rawNewPassword == null
            || rawNewPassword.length() < 6
            || rawNewPassword.length() > 128) {
        return false;
    }

    String sql
            = "UPDATE dbo.ACCOUNT "
            + "SET password_hash = ?, "
            + "failed_login_attempts = 0, "
            + "locked_until = NULL "
            + "WHERE account_id = ? "
            + "AND is_active = 1 "
            + "AND deleted_at IS NULL";

    try (PreparedStatement ps
            = connection.prepareStatement(sql)) {

        ps.setString(1, hashMd5(rawNewPassword));
        ps.setInt(2, accountId);

        return ps.executeUpdate() == 1;
    }
}

    // =====================================================
    // 15. HASH PASSWORD
    // =====================================================
    private String hashMd5(String raw) {

        if (raw == null) {
            throw new IllegalArgumentException("Password is null");
        }

        try {

            MessageDigest md
                    = MessageDigest.getInstance("MD5");

            byte[] digest = md.digest(
                    raw.getBytes(StandardCharsets.UTF_8)
            );

            StringBuilder result = new StringBuilder();

            for (byte b : digest) {

                result.append(String.format("%02x", b));
            }

            return result.toString();

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException(ex);
        }
    }
}
