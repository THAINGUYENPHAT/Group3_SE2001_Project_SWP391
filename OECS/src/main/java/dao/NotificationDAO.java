package dao;

import db.DBContext;
import model.Notification;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

public class NotificationDAO extends DBContext {

    private static final Logger LOGGER =
            Logger.getLogger(NotificationDAO.class.getName());

    private Connection open() throws SQLException {
        Connection conn = getConnection();
        if (conn == null || conn.isClosed()) {
            throw new SQLException("Không kết nối được database.");
        }
        return conn;
    }

    // 1. TẠO THÔNG BÁO TRẠNG THÁI ĐƠN HÀNG

    public boolean createOrderStatusNotification(
            int orderId, String status) {

        try (Connection conn = open()) {
            return createOrderStatusNotification(
                    conn, orderId, status);
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Không thể tạo thông báo đơn hàng.", ex);
            return false;
        }
    }

    public static boolean createOrderStatusNotification(
            Connection conn, int orderId, String status)
            throws SQLException {

        if (conn == null || conn.isClosed()) {
            throw new SQLException("Connection không hợp lệ.");
        }

        if (orderId <= 0) {
            throw new IllegalArgumentException(
                    "Mã đơn hàng không hợp lệ.");
        }

        String normalized = status == null ? ""
                : status.trim().toUpperCase(Locale.ROOT);

        String title;
        String message;

        switch (normalized) {

            case "CONFIRMED":
                title = "Đơn hàng đã được xác nhận";
                message = "Đơn hàng #" + orderId
                        + " đã được xác nhận và đang được chuẩn bị.";
                break;

            case "PACKING":
                title = "Đơn hàng đang được đóng gói";
                message = "Đơn hàng #" + orderId
                        + " đang trong quá trình đóng gói.";
                break;

            case "SHIPPING":
            case "SHIPPED":
                title = "Đơn hàng đang được vận chuyển";
                message = "Đơn hàng #" + orderId
                        + " đang được giao. Vui lòng chú ý điện thoại.";
                break;

            case "DELIVERED":
            case "COMPLETED":
                title = "Đơn hàng đã hoàn tất";
                message = "Đơn hàng #" + orderId
                        + " đã hoàn tất. Cảm ơn bạn đã mua sắm tại OECS!";
                break;

            case "CANCELLED":
            case "CANCELED":
                title = "Đơn hàng đã bị hủy";
                message = "Đơn hàng #" + orderId
                        + " đã bị hủy.";
                break;

            case "EXPIRED":
                title = "Đơn hàng đã hết hạn";
                message = "Đơn hàng #" + orderId
                        + " đã quá thời hạn thanh toán.";
                break;

            case "PENDING_CONFIRMATION":
                title = "Đơn hàng đang chờ xác nhận";
                message = "Đơn hàng #" + orderId
                        + " đang chờ nhân viên xác nhận.";
                break;

            case "RETURNED":
                title = "Đơn hàng đã được trả lại";
                message = "Đơn hàng #" + orderId
                        + " đã được cập nhật trạng thái trả hàng.";
                break;

            default:
                return false;
        }

        String sql = "INSERT INTO dbo.NOTIFICATION "
                + "(customer_id, order_id, title, message) "
                + "SELECT o.customer_id, o.order_id, ?, ? "
                + "FROM dbo.[ORDER] o "
                + "WHERE o.order_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, title);
            ps.setNString(2, message);
            ps.setInt(3, orderId);

            return ps.executeUpdate() == 1;
        }
    }

    // 2. TẠO THÔNG BÁO TRẢ HÀNG

    public void createReturnExchangeNotification(
            Connection conn, int accountId, int orderId,
            String requestType, String status)
            throws SQLException {

        if (conn == null || conn.isClosed()) {
            throw new SQLException("Connection không hợp lệ.");
        }

        if (accountId <= 0 || orderId <= 0
                || !"RETURN".equals(requestType)) {
            throw new IllegalArgumentException(
                    "Thông tin trả hàng không hợp lệ.");
        }

        String title = "Cập nhật yêu cầu trả hàng";
        String message;

        if ("APPROVED".equals(status)) {
            message = "Yêu cầu trả hàng cho đơn #"
                    + orderId + " đã được chấp nhận.";
        } else if ("REJECTED".equals(status)) {
            message = "Yêu cầu trả hàng cho đơn #"
                    + orderId + " đã bị từ chối. "
                    + "Vui lòng xem chi tiết đơn hàng.";
        } else {
            throw new IllegalArgumentException(
                    "Trạng thái trả hàng không hợp lệ.");
        }

        String sql = "INSERT INTO dbo.NOTIFICATION "
                + "(customer_id, order_id, title, message) "
                + "SELECT o.customer_id, o.order_id, ?, ? "
                + "FROM dbo.[ORDER] o "
                + "JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = o.customer_id "
                + "WHERE o.order_id = ? "
                + "AND c.account_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, title);
            ps.setNString(2, message);
            ps.setInt(3, orderId);
            ps.setInt(4, accountId);

            if (ps.executeUpdate() != 1) {
                throw new SQLException(
                        "Không thể tạo thông báo trả hàng.");
            }
        }
    }

    // 3. ĐẾM THÔNG BÁO CHƯA ĐỌC

    public int countUnread(int accountId) {

        String sql = "SELECT COUNT(*) "
                + "FROM dbo.NOTIFICATION n "
                + "JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = n.customer_id "
                + "WHERE c.account_id = ? "
                + "AND n.is_read = 0";

        try (Connection conn = open();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Không thể đếm thông báo.", ex);
        }
    }

    // 4. LẤY 20 THÔNG BÁO MỚI NHẤT

    public List<Notification> findLatest(int accountId) {

        List<Notification> list = new ArrayList<>();

        String sql = "SELECT TOP 20 "
                + "n.notification_id, n.customer_id, "
                + "c.account_id, n.order_id, n.title, "
                + "n.message, n.is_read, n.created_at "
                + "FROM dbo.NOTIFICATION n "
                + "JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = n.customer_id "
                + "WHERE c.account_id = ? "
                + "ORDER BY n.created_at DESC, "
                + "n.notification_id DESC";

        try (Connection conn = open();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Notification n = new Notification();

                    n.setNotificationId(
                            rs.getInt("notification_id"));

                    n.setAccountId(rs.getInt("account_id"));
                    n.setCustomerId(rs.getInt("customer_id"));

                    int orderId = rs.getInt("order_id");
                    n.setOrderId(rs.wasNull() ? null : orderId);

                    n.setTitle(rs.getString("title"));
                    n.setMessage(rs.getString("message"));
                    n.setRead(rs.getBoolean("is_read"));
                    n.setCreatedAt(rs.getTimestamp("created_at"));

                    list.add(n);
                }
            }

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Không thể tải thông báo.", ex);
        }

        return list;
    }

    // 5. ĐÁNH DẤU ĐÃ ĐỌC

    public boolean markAsRead(
            int notificationId, int accountId) {

        if (notificationId <= 0 || accountId <= 0) {
            return false;
        }

        String sql = "UPDATE dbo.NOTIFICATION "
                + "SET is_read = 1 "
                + "WHERE notification_id = ? "
                + "AND customer_id = ( "
                + "SELECT customer_id "
                + "FROM dbo.CUSTOMER "
                + "WHERE account_id = ?)";

        try (Connection conn = open();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, notificationId);
            ps.setInt(2, accountId);

            return ps.executeUpdate() == 1;

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Không thể cập nhật thông báo.", ex);
        }
    }
}