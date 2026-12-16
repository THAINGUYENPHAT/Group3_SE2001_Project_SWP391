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

        String sql = "SELECT a.account_id, a.username, a.is_active, a.account_type, e.role_id "
                + "FROM dbo.ACCOUNT a "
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

                        Account authenticatedAccount;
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

                        return authenticatedAccount;

                    }
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Lỗi truy vấn tài khoản đăng nhập!", ex);
        }

        return null;
    }

    public Account getAccountById(int accountId) {

        String sql = "SELECT a.account_id, a.username, a.email, "
                + "a.account_type, a.is_active, a.created_at, "
                + "c.customer_id, e.employee_id, e.role_id, e.identity_number, "
                + "COALESCE(c.full_name, e.full_name) AS full_name, "
                + "COALESCE(c.phone, e.phone) AS phone "
                + "FROM dbo.ACCOUNT a "
                + "LEFT JOIN dbo.CUSTOMER c ON c.account_id = a.account_id "
                + "AND c.account_type = a.account_type "
                + "LEFT JOIN dbo.EMPLOYEE e ON e.account_id = a.account_id "
                + "AND e.account_type = a.account_type "
                + "WHERE a.account_id = ?";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, accountId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        Account account;
                        String accountType = rs.getString("account_type");

                        if ("CUSTOMER".equals(accountType)) {
                            int customerId = rs.getInt("customer_id");
                            if (customerId <= 0) {
                                return null;
                            }

                            Customer customer = new Customer();
                            customer.setCustomerId(customerId);
                            customer.setFullName(rs.getString("full_name"));
                            customer.setPhone(rs.getString("phone"));
                            account = customer;

                        } else if ("EMPLOYEE".equals(accountType)) {
                            int employeeId = rs.getInt("employee_id");
                            if (employeeId <= 0) {
                                return null;
                            }

                            Employee employee = new Employee();
                            employee.setEmployeeId(employeeId);
                            employee.setRoleId(rs.getInt("role_id"));
                            employee.setFullName(rs.getString("full_name"));
                            employee.setPhone(rs.getString("phone"));
                            employee.setIdentityNumber(rs.getString("identity_number"));
                            account = employee;
                        } else {
                            return null;
                        }

                        account.setAccountId(rs.getInt("account_id"));
                        account.setUsername(rs.getString("username"));
                        account.setEmail(rs.getString("email"));
                        account.setAccountType(accountType);
                        account.setActive(rs.getBoolean("is_active"));
                        account.setCreatedAt(rs.getTimestamp("created_at"));

                        return account;
                    }
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Không thể truy vấn tài khoản!", ex);
        }

        return null;
    }

    public boolean checkAccountExist(String username, String email) {

        String sql = "SELECT account_id FROM dbo.ACCOUNT "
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

        String accountSql = "INSERT INTO dbo.ACCOUNT "
                + "(username, email, password_hash, account_type) "
                + "OUTPUT INSERTED.account_id "
                + "VALUES (?, ?, ?, 'CUSTOMER')";

        String customerSql = "INSERT INTO dbo.CUSTOMER "
                + "(account_id, account_type, full_name, phone) "
                + "VALUES (?, 'CUSTOMER', ?, ?)";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            conn.setAutoCommit(false);

            try {
                int accountId;

                // Insert ACCOUNT
                try (PreparedStatement ps = conn.prepareStatement(accountSql)) {
                    ps.setString(1, customer.getUsername());
                    ps.setString(2, customer.getEmail());
                    ps.setString(3, hashMd5(rawPassword));

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Không thể tạo Account!");
                        }
                        accountId = rs.getInt("account_id");
                    }
                }

                // Insert CUSTOMER
                try (PreparedStatement ps = conn.prepareStatement(customerSql)) {
                    ps.setInt(1, accountId);
                    ps.setNString(2, customer.getFullName());
                    ps.setString(3, customer.getPhone());

                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Không thể tạo Customer!");
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Lỗi đăng ký tài khoản Customer!", ex);
        }

        return false;
    }

    public List<Employee> getAllStaff(String keyword, String status, String sort) {

        List<Employee> result = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        StringBuilder sql = new StringBuilder(
                "SELECT a.account_id, a.username, a.email, "
                + "a.is_active, a.created_at, e.employee_id, "
                + "e.full_name, e.phone, e.role_id, e.identity_number "
                + "FROM dbo.ACCOUNT a "
                + "JOIN dbo.EMPLOYEE e ON e.account_id = a.account_id "
                + "WHERE a.account_type = 'EMPLOYEE' AND e.role_id = 2 ");

        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append("AND (a.username LIKE ? OR a.email LIKE ? "
                    + "OR e.phone LIKE ? OR e.full_name LIKE ?) ");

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
                + "FROM dbo.ACCOUNT a "
                + "JOIN dbo.CUSTOMER c ON c.account_id = a.account_id "
                + "WHERE a.account_type = 'CUSTOMER' ");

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

    public boolean createStaff(Employee employee, String rawPassword) {

        String accountSql = "INSERT INTO dbo.ACCOUNT "
                + "(username, email, password_hash, account_type) "
                + "OUTPUT INSERTED.account_id "
                + "VALUES (?, ?, ?, 'EMPLOYEE')";

        String employeeSql = "INSERT INTO dbo.EMPLOYEE "
                + "(account_id, account_type, full_name, phone, role_id, identity_number) "
                + "VALUES (?, 'EMPLOYEE', ?, ?, 2, ?)";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            conn.setAutoCommit(false);

            try {
                int accountId;

                // Insert ACCOUNT
                try (PreparedStatement ps = conn.prepareStatement(accountSql)) {
                    ps.setString(1, employee.getUsername());
                    ps.setString(2, employee.getEmail());
                    ps.setString(3, hashMd5(rawPassword));

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Không thể tạo Account!");
                        }
                        accountId = rs.getInt("account_id");
                    }
                }

                // Insert EMPLOYEE
                try (PreparedStatement ps = conn.prepareStatement(employeeSql)) {
                    ps.setInt(1, accountId);
                    ps.setNString(2, employee.getFullName());
                    ps.setString(3, employee.getPhone());
                    ps.setString(4, employee.getIdentityNumber());

                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Không thể tạo Staff!");
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Lỗi tạo tài khoản Staff!", ex);
        }

        return false;
    }

    public boolean updateCustomerProfile(Customer customer) {

        String accountSql = "UPDATE dbo.ACCOUNT SET email = ? "
                + "WHERE account_id = ? AND account_type = 'CUSTOMER'";

        String customerSql = "UPDATE dbo.CUSTOMER SET full_name = ?, phone = ? "
                + "WHERE account_id = ?";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            conn.setAutoCommit(false);

            try {
                // Update ACCOUNT
                try (PreparedStatement ps = conn.prepareStatement(accountSql)) {
                    ps.setString(1, customer.getEmail());
                    ps.setInt(2, customer.getAccountId());

                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Không thể cập nhật Account!");
                    }
                }

                // Update CUSTOMER
                try (PreparedStatement ps = conn.prepareStatement(customerSql)) {
                    ps.setString(1, customer.getFullName());
                    ps.setString(2, customer.getPhone());
                    ps.setInt(3, customer.getAccountId());

                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Không thể cập nhật Customer!");
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Lỗi cập nhật Customer Profile!", ex);
        }

        return false;
    }

    public boolean updateEmployeeProfile(Employee employee) {

        String accountSql = "UPDATE dbo.ACCOUNT SET email = ? "
                + "WHERE account_id = ? AND account_type = 'EMPLOYEE'";

        String employeeSql = "UPDATE dbo.EMPLOYEE SET full_name = ?, phone = ? "
                + "WHERE account_id = ?";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            conn.setAutoCommit(false);

            try {
                // Update ACCOUNT
                try (PreparedStatement ps = conn.prepareStatement(accountSql)) {
                    ps.setString(1, employee.getEmail());
                    ps.setInt(2, employee.getAccountId());

                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Không thể cập nhật Account!");
                    }
                }

                // Update EMPLOYEE
                try (PreparedStatement ps = conn.prepareStatement(employeeSql)) {
                    ps.setString(1, employee.getFullName());
                    ps.setString(2, employee.getPhone());
                    ps.setInt(3, employee.getAccountId());

                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Không thể cập nhật Employee!");
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Lỗi cập nhật Employee Profile!", ex);
        }

        return false;
    }

    public boolean changePassword(int accountId,
            String rawOldPassword, String rawNewPassword) {

        String sql = "UPDATE dbo.ACCOUNT "
                + "SET password_hash = ? "
                + "WHERE account_id = ? "
                + "AND password_hash = ? "
                + "AND is_active = 1";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, hashMd5(rawNewPassword));
                ps.setInt(2, accountId);
                ps.setString(3, hashMd5(rawOldPassword));

                return ps.executeUpdate() == 1;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Lỗi đổi mật khẩu!", ex);
        }

        return false;
    }

    public boolean updateAccountStatus(int accountId, boolean active) {

        String sql = "UPDATE dbo.ACCOUNT "
                + "SET is_active = ? "
                + "WHERE account_id = ?";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setBoolean(1, active);
                ps.setInt(2, accountId);

                return ps.executeUpdate() == 1;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Lỗi cập nhật trạng thái tài khoản!", ex);
        }

        return false;
    }

    public Account findByEmail(String email) throws SQLException {

        String sql = "SELECT account_id, username, email, account_type, is_active "
                + "FROM dbo.ACCOUNT WHERE email = ?";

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
