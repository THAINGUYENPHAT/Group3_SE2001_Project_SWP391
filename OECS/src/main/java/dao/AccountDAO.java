package dao;

import db.DBContext;
import model.Role;
import model.Account;
import model.Customer;
import model.Employee;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AccountDAO extends DBContext {

    private static final Logger LOGGER
            = Logger.getLogger(AccountDAO.class.getName());

    public Account login(String account, String rawPassword) {

        Account authenticatedAccount = null;

        String sql = "SELECT a.account_id, a.username, a.is_active, a.account_type, e.role_id "
                + "FROM dbo.IDENTITY_DIRECTORY a "
                + "LEFT JOIN dbo.EMPLOYEE e ON e.account_id = a.account_id "
                + "AND e.account_type = a.account_type "
                + "WHERE (a.username = ? OR a.email = ?) "
                + "AND a.password_hash = ?";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement statement = conn.prepareStatement(sql)) {
                statement.setString(1, account.trim());
                statement.setString(2, account.trim());
                statement.setString(3, hashMd5(rawPassword));

                try (ResultSet rs = statement.executeQuery()) {
                    if (rs.next()) {

                        String accountType = rs.getString("account_type");
                        if ("CUSTOMER".equals(accountType)) {
                            authenticatedAccount = new Customer();
                        } else {
                            Employee employee = new Employee();
                            employee.setRoleId(rs.getInt("role_id"));
                            authenticatedAccount = employee;
                        }
                        authenticatedAccount.setAccountId(rs.getInt("account_id"));
                        authenticatedAccount.setUsername(rs.getString("username"));
                        authenticatedAccount.setActive(rs.getBoolean("is_active"));
                        authenticatedAccount.setAccountType(accountType);

                    }
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Lỗi truy vấn tài khoản đăng nhập!", ex);
        }

        return authenticatedAccount;
    }

    public Account getAccountById(int accountId) {

        String sql = "SELECT a.account_id, a.username, a.email, "
                + "a.account_type, a.is_active, a.created_at, "
                + "c.customer_id, e.employee_id, e.role_id, e.identity_number, "
                + "COALESCE(c.full_name, e.full_name) AS full_name, "
                + "COALESCE(c.phone, e.phone) AS phone "
                + "FROM dbo.IDENTITY_DIRECTORY a "
                + "LEFT JOIN dbo.CUSTOMER c ON c.account_id = a.account_id "
                + "AND c.account_type = a.account_type "
                + "LEFT JOIN dbo.EMPLOYEE e ON e.account_id = a.account_id "
                + "AND e.account_type = a.account_type "
                + "WHERE a.account_id = ?";

        Account account = null;

        try (Connection conn = getConnection()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, accountId);

                try (ResultSet rs = ps.executeQuery()) {

                    if (rs.next()) {

                        String accountType = rs.getString("account_type");

                        if ("CUSTOMER".equals(accountType)) {

                            int customerId = rs.getInt("customer_id");

                            if (customerId > 0) {
                                Customer customer = new Customer();
                                customer.setCustomerId(customerId);
                                customer.setFullName(rs.getString("full_name"));
                                customer.setPhone(rs.getString("phone"));
                                account = customer;
                            }

                        } else if ("EMPLOYEE".equals(accountType)) {

                            int employeeId = rs.getInt("employee_id");

                            if (employeeId > 0) {
                                Employee employee = new Employee();
                                employee.setEmployeeId(employeeId);
                                employee.setRoleId(rs.getInt("role_id"));
                                employee.setFullName(rs.getString("full_name"));
                                employee.setPhone(rs.getString("phone"));
                                employee.setIdentityNumber(rs.getString("identity_number"));
                                account = employee;
                            }
                        }

                        if (account != null) {
                            account.setAccountId(rs.getInt("account_id"));
                            account.setUsername(rs.getString("username"));
                            account.setEmail(rs.getString("email"));
                            account.setAccountType(accountType);
                            account.setActive(rs.getBoolean("is_active"));
                            account.setCreatedAt(rs.getTimestamp("created_at"));
                        }
                    }
                }
            }

        } catch (SQLException ex) {
            throw new IllegalStateException("Không thể truy vấn tài khoản!", ex);
        }

        return account;
    }

    public boolean checkAccountExist(String username, String email) {

        String sql = "SELECT account_id FROM dbo.IDENTITY_DIRECTORY "
                + "WHERE username = ? OR email = ?";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, username);
                ps.setString(2, email);

                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Không thể kiểm tra tài khoản!", ex);
        }
    }

    public boolean register(Customer customer, String rawPassword) {
        String sql = "INSERT INTO dbo.CUSTOMER (username,email,password_hash,full_name,phone) VALUES (?,?,?,?,?)";
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Database unavailable");
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, customer.getUsername());
                ps.setString(2, customer.getEmail());
                ps.setString(3, hashMd5(rawPassword));
                ps.setNString(4, customer.getFullName());
                ps.setString(5, customer.getPhone());
                return ps.executeUpdate() == 1;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot register customer", ex);
            return false;
        }
    }

    public List<Role> getAllRoles() {

        List<Role> roles = new ArrayList<>();

        String sql = "SELECT role_id, role_name "
                + "FROM dbo.[ROLE] "
                + "ORDER BY role_id";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    roles.add(new Role(
                            rs.getInt("role_id"),
                            rs.getString("role_name")
                    ));
                }
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Lỗi lấy danh sách Role!", ex);
        }

        return roles;
    }

    public boolean updateCustomerProfile(Customer customer, String address) {
        String sql = "UPDATE dbo.CUSTOMER SET email=?, full_name=?, phone=? WHERE account_id=?";
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Database unavailable");
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, customer.getEmail());
                    ps.setNString(2, customer.getFullName());
                    ps.setString(3, customer.getPhone());
                    ps.setInt(4, customer.getAccountId());
                    if (ps.executeUpdate() != 1) throw new SQLException("Customer not found");
                }
                if (address != null && !address.trim().isEmpty()) saveDefaultAddress(conn, customer, address.trim());
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                try { conn.rollback(); } catch (SQLException rollbackEx) { ex.addSuppressed(rollbackEx); }
                throw ex;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot update customer", ex);
            return false;
        }
    }

    private void saveDefaultAddress(Connection conn, Customer customer, String address)
            throws SQLException {

        String updateSql = "UPDATE dbo.CUSTOMER_ADDRESS WITH (UPDLOCK, HOLDLOCK) "
                + "SET recipient_name = ?, phone_number = ?, address_line = ? "
                + "WHERE customer_id = (SELECT customer_id FROM dbo.CUSTOMER WHERE account_id = ?) "
                + "AND is_default = 1 AND is_deleted = 0";

        String insertSql = "INSERT INTO dbo.CUSTOMER_ADDRESS "
                + "(customer_id, recipient_name, phone_number, address_line, is_default, is_deleted) "
                + "SELECT customer_id, ?, ?, ?, 1, 0 "
                + "FROM dbo.CUSTOMER WHERE account_id = ?";

        int rows;

        try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
            ps.setNString(1, customer.getFullName());
            ps.setString(2, customer.getPhone());
            ps.setNString(3, address);
            ps.setInt(4, customer.getAccountId());
            rows = ps.executeUpdate();
        }

        if (rows == 0) {
            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setNString(1, customer.getFullName());
                ps.setString(2, customer.getPhone());
                ps.setNString(3, address);
                ps.setInt(4, customer.getAccountId());
                rows = ps.executeUpdate();
            }
        }

        if (rows != 1) {
            throw new SQLException("Không thể lưu địa chỉ mặc định!");
        }
    }

    public boolean updateEmployeeProfile(Employee employee) {
        String sql = "UPDATE dbo.EMPLOYEE SET email=?, full_name=?, phone=? WHERE account_id=?";
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Database unavailable");
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, employee.getEmail());
                ps.setNString(2, employee.getFullName());
                ps.setString(3, employee.getPhone());
                ps.setInt(4, employee.getAccountId());
                return ps.executeUpdate() == 1;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot update employee", ex);
            return false;
        }
    }

    public List<Employee> getAllStaff(String keyword, String status, String sort) {
        List<Employee> result = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        StringBuilder sql = new StringBuilder(
                "SELECT e.account_id, e.username, e.email, "
                + "e.is_active, e.created_at, e.employee_id, "
                + "e.full_name, e.phone, e.role_id, e.identity_number "
                + "FROM dbo.EMPLOYEE e "
                + "WHERE e.account_id IS NOT NULL "
                + "AND e.account_type = 'EMPLOYEE' "
                + "AND e.role_id IN (2,3) ");

        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append("AND (e.username LIKE ? OR e.email LIKE ? "
                    + "OR e.phone LIKE ? OR e.full_name LIKE ?) ");

            String key = "%" + keyword.trim() + "%";

            for (int i = 0; i < 4; i++) {
                params.add(key);
            }
        }

        if ("active".equalsIgnoreCase(status)) {
            sql.append("AND e.is_active = 1 ");
        } else if ("locked".equalsIgnoreCase(status)) {
            sql.append("AND e.is_active = 0 ");
        }

        if ("oldest".equals(sort)) {
            sql.append("ORDER BY e.created_at ASC, e.account_id ASC");
        } else if ("username_asc".equals(sort)) {
            sql.append("ORDER BY e.username ASC");
        } else if ("username_desc".equals(sort)) {
            sql.append("ORDER BY e.username DESC");
        } else {
            sql.append("ORDER BY e.created_at DESC, e.account_id DESC");
        }

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Employee employee = new Employee();

                        employee.setAccountId(rs.getInt("account_id"));
                        employee.setUsername(rs.getString("username"));
                        employee.setEmail(rs.getString("email"));
                        employee.setActive(rs.getBoolean("is_active"));
                        employee.setCreatedAt(rs.getTimestamp("created_at"));
                        employee.setEmployeeId(rs.getInt("employee_id"));
                        employee.setFullName(rs.getString("full_name"));
                        employee.setPhone(rs.getString("phone"));
                        employee.setRoleId(rs.getInt("role_id"));
                        employee.setIdentityNumber(rs.getString("identity_number"));

                        result.add(employee);
                    }
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Lỗi lấy danh sách Staff!", ex);
        }

        return result;
    }

    public List<Customer> getAllCustomers(String keyword, String status, String sort) {
        List<Customer> result = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        StringBuilder sql = new StringBuilder(
                "SELECT a.account_id, a.username, a.email, "
                + "a.is_active, a.created_at, c.customer_id, "
                + "c.full_name, c.phone "
                + "FROM dbo.IDENTITY_DIRECTORY a, dbo.CUSTOMER c "
                + "WHERE a.account_id = c.account_id "
                + "AND a.account_type = 'CUSTOMER' ");

        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append("AND (a.username LIKE ? OR a.email LIKE ? "
                    + "OR c.phone LIKE ? OR c.full_name LIKE ?) ");

            String key = "%" + keyword.trim() + "%";

            for (int i = 0; i < 4; i++) {
                params.add(key);
            }
        }

        if ("active".equalsIgnoreCase(status)) {
            sql.append("AND a.is_active = 1 ");
        } else if ("locked".equalsIgnoreCase(status)) {
            sql.append("AND a.is_active = 0 ");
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

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Customer customer = new Customer();

                        customer.setAccountId(rs.getInt("account_id"));
                        customer.setUsername(rs.getString("username"));
                        customer.setEmail(rs.getString("email"));
                        customer.setActive(rs.getBoolean("is_active"));
                        customer.setCreatedAt(rs.getTimestamp("created_at"));
                        customer.setCustomerId(rs.getInt("customer_id"));
                        customer.setFullName(rs.getString("full_name"));
                        customer.setPhone(rs.getString("phone"));

                        result.add(customer);
                    }
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Lỗi lấy danh sách Customer!", ex);
        }

        return result;
    }

    public boolean createStaff(Employee employee, String rawPassword) {
        String sql = "INSERT INTO dbo.EMPLOYEE (username,email,password_hash,full_name,phone,role_id,identity_number) "
                + "VALUES (?,?,?,?,?,?,?)";
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Database unavailable");
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, employee.getUsername());
                ps.setString(2, employee.getEmail());
                ps.setString(3, hashMd5(rawPassword));
                ps.setNString(4, employee.getFullName());
                ps.setString(5, employee.getPhone());
                ps.setInt(6, 2);
                ps.setString(7, employee.getIdentityNumber());
                return ps.executeUpdate() == 1;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot create staff", ex);
            return false;
        }
    }

    public int createCourier(String fullName, String phone, String identityNumber) {
        String sql = "INSERT INTO dbo.EMPLOYEE (username,email,password_hash,full_name,phone,role_id,identity_number) VALUES (NULL,NULL,NULL,?,?,3,?)";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setNString(1, fullName);
            ps.setString(2, phone);
            ps.setString(3, identityNumber);
            if (ps.executeUpdate() == 1) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) return keys.getInt(1);
                }
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot create courier", ex);
        }
        return 0;
    }

    public boolean identityNumberExists(String number) throws SQLException {
        String sql = "SELECT 1 FROM dbo.EMPLOYEE WHERE identity_number=?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, number);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    public boolean updateEmployeeIdentity(int employeeId, String number) throws SQLException {
        String sql = "UPDATE dbo.EMPLOYEE SET identity_number=? WHERE employee_id=? AND role_id IN (2,3) AND deleted_at IS NULL";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, number);
            ps.setInt(2, employeeId);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean updateAccountStatus(int accountId, boolean active) {
        String sql = "UPDATE dbo.EMPLOYEE SET is_active=? WHERE account_id=? AND role_id IN (2,3) AND is_active<>?";
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Database unavailable");
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setBoolean(1, active); ps.setInt(2, accountId); ps.setBoolean(3, active);
                return ps.executeUpdate() == 1;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot change staff status", ex);
            return false;
        }
    }

    /** Update the concrete account row. The caller may supply a transaction for password resets. */
    public static boolean updatePassword(Connection conn, int accountId, String hash, String oldHash) throws SQLException {
        for (String table : new String[]{"CUSTOMER", "EMPLOYEE"}) {
            String sql = "UPDATE dbo." + table + " SET password_hash=? WHERE account_id=? "
                    + "AND is_active=1 AND deleted_at IS NULL" + (oldHash == null ? "" : " AND password_hash=?");
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, hash); ps.setInt(2, accountId);
                if (oldHash != null) ps.setString(3, oldHash);
                if (ps.executeUpdate() == 1) return true;
            }
        }
        return false;
    }

    public boolean changePassword(int accountId, String rawOldPassword, String rawNewPassword) {
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Database unavailable");
            return updatePassword(conn, accountId, hashMd5(rawNewPassword), hashMd5(rawOldPassword));
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot change password", ex);
            return false;
        }
    }

    public Account findByEmail(String email) throws SQLException {

        String sql = "SELECT account_id, username, email, account_type, is_active "
                + "FROM dbo.IDENTITY_DIRECTORY WHERE email = ?";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, email);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        Account account = new Account();

                        account.setAccountId(rs.getInt("account_id"));
                        account.setUsername(rs.getString("username"));
                        account.setEmail(rs.getString("email"));
                        account.setAccountType(rs.getString("account_type"));
                        account.setActive(rs.getBoolean("is_active"));

                        return account;
                    }
                }
            }
        }

        return null;
    }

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
