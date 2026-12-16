package dao;

import db.DBContext;
import model.Notification;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NotificationDAO {

    private Connection open() throws SQLException {
        Connection conn = new DBContext().getConnection();
        if (conn == null || conn.isClosed()) {
            throw new SQLException("Không kết nối được database.");
        }
        return conn;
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

    public static boolean createCancellationRejectionNotification(
            Connection conn, int orderId, String reason) throws SQLException {
        if (conn == null || conn.isClosed() || conn.getAutoCommit()) {
            throw new SQLException("Thông báo quyết định hủy phải nằm trong transaction.");
        }
        if (orderId <= 0 || reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Thiếu đơn hàng hoặc lý do từ chối.");
        }
        String sql = "INSERT INTO dbo.NOTIFICATION (customer_id, order_id, title, message) "
                + "SELECT customer_id, order_id, ?, ? FROM dbo.[ORDER] WHERE order_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, "Yêu cầu hủy đơn bị từ chối");
            ps.setNString(2, "Yêu cầu hủy đơn hàng #" + orderId
                    + " đã bị từ chối. Lý do: " + reason.trim());
            ps.setInt(3, orderId);
            return ps.executeUpdate() == 1;
        }
    }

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

    public List<Notification> findLatest(int accountId) {

        List<Notification> list = new ArrayList<>();

        String sql = "SELECT TOP 20 "
                + "n.notification_id, n.order_id, n.title, "
                + "n.message, n.is_read, n.created_at "
                + "FROM dbo.NOTIFICATION n "
                + "JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = n.customer_id "
                + "WHERE c.account_id = ? "
                + "ORDER BY n.is_read ASC, n.created_at DESC, "
                + "n.notification_id DESC";

        try (Connection conn = open();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Notification n = new Notification();

                    n.setNotificationId(
                            rs.getInt("notification_id"));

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