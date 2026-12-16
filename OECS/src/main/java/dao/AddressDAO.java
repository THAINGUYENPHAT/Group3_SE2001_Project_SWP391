package dao;

import db.DBContext;
import db.CheckoutConnectionFactory;
import model.Address;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AddressDAO {

    private static final Logger LOGGER = Logger.getLogger(AddressDAO.class.getName());
    private final CheckoutConnectionFactory connections;

    private static final String ADDRESS_SELECT = "SELECT ca.address_id, "
            + "c.account_id AS user_id, ca.recipient_name, ca.phone_number, "
            + "ca.address_line, ca.is_default "
            + "FROM dbo.CUSTOMER_ADDRESS ca, dbo.CUSTOMER c "
            + "WHERE ca.customer_id = c.customer_id "
            + "AND ca.is_deleted = 0 ";

    private static final String CUSTOMER_LOOKUP = "(SELECT customer_id "
            + "FROM dbo.CUSTOMER WHERE account_id = ?)";

    public AddressDAO() {
        this(() -> new DBContext().getConnection());
    }

    public AddressDAO(CheckoutConnectionFactory connections) {
        this.connections = connections;
    }

    public List<Address> getAddressesByUser(int accountId) {

        List<Address> addresses = new ArrayList<>();

        String sql = ADDRESS_SELECT
                + "AND c.account_id = ? "
                + "ORDER BY ca.is_default DESC, ca.address_id DESC";

        try (Connection conn = connections.open()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, accountId);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        addresses.add(mapAddress(rs));
                    }
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Lỗi tải danh sách địa chỉ", ex);
        }

        return addresses;
    }

    public Address getDefaultAddress(int accountId) throws SQLException {

        String sql = ADDRESS_SELECT
                + "AND c.account_id = ? "
                + "AND ca.is_default = 1";

        Address address = null;

        try (Connection conn = connections.open()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, accountId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        address = mapAddress(rs);
                    }
                }
            }
        }

        return address;
    }

    public Address getAddressById(int addressId, int accountId) {

        String sql = ADDRESS_SELECT
                + "AND ca.address_id = ? "
                + "AND c.account_id = ?";

        Address address = null;

        try (Connection conn = connections.open()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, addressId);
                ps.setInt(2, accountId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        address = mapAddress(rs);
                    }
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Lỗi lấy địa chỉ theo ID", ex);
            address = null;
        }

        return address;
    }

    public int insertAddress(int accountId, String recipientName,
            String phoneNumber, String addressLine) {

        String sql = "INSERT INTO dbo.CUSTOMER_ADDRESS "
                + "(customer_id, recipient_name, phone_number, address_line, is_default, is_deleted) "
                + "SELECT customer_id, ?, ?, ?, 0, 0 "
                + "FROM dbo.CUSTOMER "
                + "WHERE account_id = ?";

        int addressId = -1;

        if (accountId > 0 && validAddress(recipientName, phoneNumber, addressLine)) {

            try (Connection conn = connections.open()) {

                if (conn == null) {
                    throw new SQLException("Không thể kết nối Database!");
                }

                try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setNString(1, recipientName.trim());
                    ps.setString(2, phoneNumber.trim());
                    ps.setNString(3, addressLine.trim());
                    ps.setInt(4, accountId);

                    if (ps.executeUpdate() == 1) {
                        try (ResultSet rs = ps.getGeneratedKeys()) {
                            if (rs.next()) {
                                addressId = rs.getInt(1);
                            }
                        }
                    }
                }

            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Lỗi thêm địa chỉ", ex);
                addressId = -1;
            }
        }

        return addressId;
    }

    public boolean updateAddress(int addressId, int accountId, String recipientName,
            String phoneNumber, String addressLine) throws SQLException {

        if (addressId <= 0 || accountId <= 0
                || !validAddress(recipientName, phoneNumber, addressLine)) {
            throw new IllegalArgumentException("Thông tin địa chỉ không hợp lệ.");
        }

        String sql = "UPDATE dbo.CUSTOMER_ADDRESS "
                + "SET recipient_name = ?, phone_number = ?, address_line = ? "
                + "WHERE address_id = ? "
                + "AND customer_id = " + CUSTOMER_LOOKUP + " "
                + "AND is_deleted = 0";

        boolean success;

        try (Connection conn = connections.open()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setNString(1, recipientName.trim());
                ps.setString(2, phoneNumber.trim());
                ps.setNString(3, addressLine.trim());
                ps.setInt(4, addressId);
                ps.setInt(5, accountId);

                success = ps.executeUpdate() == 1;
            }
        }

        return success;
    }

    public boolean deleteAddress(int addressId, int accountId) {

        String sql = "UPDATE dbo.CUSTOMER_ADDRESS "
                + "SET is_deleted = 1, is_default = 0 "
                + "WHERE address_id = ? "
                + "AND customer_id = " + CUSTOMER_LOOKUP + " "
                + "AND is_deleted = 0";

        boolean success = false;

        if (addressId > 0 && accountId > 0) {

            try (Connection conn = connections.open()) {

                if (conn == null) {
                    throw new SQLException("Không thể kết nối Database!");
                }

                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, addressId);
                    ps.setInt(2, accountId);
                    success = ps.executeUpdate() == 1;
                }

            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Lỗi xóa địa chỉ", ex);
                success = false;
            }
        }

        return success;
    }

    public boolean setDefaultAddress(int addressId, int accountId) throws SQLException {

        String checkSql = "SELECT address_id FROM dbo.CUSTOMER_ADDRESS "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE address_id = ? AND customer_id = ? AND is_deleted = 0";

        String clearSql = "UPDATE dbo.CUSTOMER_ADDRESS SET is_default = 0 "
                + "WHERE customer_id = ? AND is_default = 1 AND is_deleted = 0";

        String setSql = "UPDATE dbo.CUSTOMER_ADDRESS SET is_default = 1 "
                + "WHERE address_id = ? AND customer_id = ? AND is_deleted = 0";

        boolean success = false;

        if (addressId > 0 && accountId > 0) {

            try (Connection conn = connections.open()) {

                if (conn == null) {
                    throw new SQLException("Không thể kết nối Database!");
                }

                conn.setAutoCommit(false);

                try {
                    Integer customerId = lockCustomer(conn, accountId);

                    if (customerId != null) {

                        boolean addressExists;

                        try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
                            ps.setInt(1, addressId);
                            ps.setInt(2, customerId);

                            try (ResultSet rs = ps.executeQuery()) {
                                addressExists = rs.next();
                            }
                        }

                        if (addressExists) {

                            try (PreparedStatement ps = conn.prepareStatement(clearSql)) {
                                ps.setInt(1, customerId);
                                ps.executeUpdate();
                            }

                            try (PreparedStatement ps = conn.prepareStatement(setSql)) {
                                ps.setInt(1, addressId);
                                ps.setInt(2, customerId);

                                success = ps.executeUpdate() == 1;
                            }
                        }
                    }

                    if (success) {
                        conn.commit();
                    } else {
                        conn.rollback();
                    }

                } catch (SQLException | RuntimeException ex) {
                    try {
                        conn.rollback();
                    } catch (SQLException rollbackError) {
                        ex.addSuppressed(rollbackError);
                    }
                    throw ex;
                }
            }
        }

        return success;
    }

    private Integer lockCustomer(Connection conn, int accountId) throws SQLException {

        String sql = "SELECT customer_id FROM dbo.CUSTOMER "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE account_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("customer_id") : null;
            }
        }
    }

    private Address mapAddress(ResultSet rs) throws SQLException {

        Address address = new Address();
        address.setAddressId(rs.getInt("address_id"));
        address.setUserId(rs.getInt("user_id"));
        address.setRecipientName(rs.getString("recipient_name"));
        address.setPhoneNumber(rs.getString("phone_number"));
        address.setAddressLine(rs.getString("address_line"));
        address.setDefaultAddress(rs.getBoolean("is_default"));

        return address;
    }

    private boolean validAddress(String recipientName, String phoneNumber, String addressLine) {

        return recipientName != null
                && !recipientName.trim().isEmpty()
                && recipientName.trim().length() <= 100
                && phoneNumber != null
                && phoneNumber.trim().matches("[0-9]{9,11}")
                && addressLine != null
                && !addressLine.trim().isEmpty();
    }
}
