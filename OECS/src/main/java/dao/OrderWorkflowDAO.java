package dao;

import model.OrderWorkflowState;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;

public final class OrderWorkflowDAO {

    public static final class OrderNotFoundException
            extends IllegalArgumentException {

        private OrderNotFoundException() {
            super("Không tìm thấy đơn hàng.");
        }
    }

    // 1. LOCK ORDER
    public OrderWorkflowState lockOrder(
            Connection connection,
            int orderId,
            Integer accountId)
            throws SQLException {

        if (connection.getAutoCommit()) {
            throw new SQLException(
                    "Xử lý đơn hàng phải nằm trong Transaction.");
        }

        String ownerSql
                = "SELECT o.customer_id, c.account_id "
                + "FROM dbo.[ORDER] o "
                + "INNER JOIN dbo.CUSTOMER c "
                + "ON o.customer_id = c.customer_id "
                + "WHERE o.order_id = ? "
                + (accountId == null
                        ? ""
                        : "AND c.account_id = ?");

        int ownerAccountId;
        int customerId;

        try (PreparedStatement ps
                = connection.prepareStatement(ownerSql)) {

            ps.setInt(1, orderId);

            if (accountId != null) {
                ps.setInt(2, accountId);
            }

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    throw new OrderNotFoundException();
                }

                ownerAccountId
                        = rs.getInt("account_id");

                customerId
                        = rs.getInt("customer_id");
            }
        }

        // Khóa Customer trước, sau đó khóa Order.
        new OrderPolicyDAO().lockCustomer(
                connection,
                ownerAccountId
        );

        String orderSql
                = "SELECT order_status, payment_status, "
                + "payment_method, total_amount, "
                + "cancel_request_status, "
                + "CONVERT(VARCHAR(33), cancel_requested_at, 126) "
                + "AS cancel_request_version, stock_restored_at "
                + "FROM dbo.[ORDER] WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE order_id = ? AND customer_id = ?";

        try (PreparedStatement ps
                = connection.prepareStatement(orderSql)) {

            ps.setInt(1, orderId);
            ps.setInt(2, customerId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    throw new OrderNotFoundException();
                }

                return new OrderWorkflowState(
                        orderId,
                        ownerAccountId,
                        customerId,
                        normalize(rs.getString("order_status")),
                        normalize(rs.getString("payment_status")),
                        normalize(rs.getString("payment_method")),
                        rs.getBigDecimal("total_amount"),
                        normalize(rs.getString("cancel_request_status")),
                        rs.getString("cancel_request_version"),
                        rs.getTimestamp("stock_restored_at") != null
                );
            }
        }
    }

    // 2. CHECK STAFF PERMISSION
    public void requireStaff(
            Connection connection,
            int accountId)
            throws SQLException {

        requireStaffEmployeeId(connection, accountId);
    }

    public int requireStaffEmployeeId(
            Connection connection,
            int accountId)
            throws SQLException {

        String sql
                = "SELECT e.employee_id "
                + "FROM dbo.ACCOUNT a "
                + "INNER JOIN dbo.EMPLOYEE e "
                + "ON e.account_id = a.account_id "
                + "INNER JOIN dbo.[ROLE] r "
                + "ON r.role_id = e.role_id "
                + "WHERE a.account_id = ? "
                + "AND a.account_type = 'EMPLOYEE' "
                + "AND a.is_active = 1 "
                + "AND a.deleted_at IS NULL "
                + "AND (a.locked_until IS NULL "
                + "OR a.locked_until <= SYSDATETIME()) "
                + "AND r.role_name IN ('ADMIN', 'STAFF')";

        try (PreparedStatement ps
                = connection.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt("employee_id");
                }
            }
        }

        throw new IllegalArgumentException(
                "Chỉ Admin và Staff được phép xử lý đơn hàng.");
    }

    // 3. ADD ORDER HISTORY
    public void addHistory(
            Connection connection,
            OrderWorkflowState order,
            String status,
            String actorType,
            int actorId,
            String reason)
            throws SQLException {

        String sql
                = "INSERT INTO dbo.ORDER_STATUS_HISTORY "
                + "(order_id, old_status, status, actor_type, "
                + "changed_by_account_id, reason) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        requireOne(executeUpdate(
                connection,
                sql,
                order.getOrderId(),
                order.getOrderStatus(),
                status,
                actorType,
                actorId,
                reason
        ));
    }

    // 4. CUSTOMER REQUEST CANCELLATION
    public void requestCancellation(
            Connection connection,
            OrderWorkflowState order,
            String reason)
            throws SQLException {

        String sql
                = "UPDATE dbo.[ORDER] "
                + "SET cancel_request_status = 'PENDING', "
                + "cancel_request_reason = ?, "
                + "cancel_requested_at = SYSUTCDATETIME(), "
                + "cancel_reviewed_by_employee_id = NULL, "
                + "cancel_reviewed_at = NULL, "
                + "cancel_review_note = NULL "
                + "WHERE order_id = ? "
                + "AND customer_id = ? "
                + "AND order_status IN ('CONFIRMED', 'PACKING') "
                + "AND COALESCE(cancel_request_status, '') "
                + "<> 'PENDING'";

        requireOne(executeUpdate(
                connection,
                sql,
                reason,
                order.getOrderId(),
                order.getCustomerId()
        ));
    }

    // 5. STAFF REVIEW CANCELLATION
    public void reviewCancellation(
            Connection connection,
            OrderWorkflowState order,
            int staffAccountId,
            boolean approved,
            String note)
            throws SQLException {

        int employeeId = requireStaffEmployeeId(
                connection,
                staffAccountId
        );

        String sql
                = "UPDATE dbo.[ORDER] "
                + "SET cancel_request_status = ?, "
                + "cancel_reviewed_by_employee_id = ?, "
                + "cancel_reviewed_at = SYSUTCDATETIME(), "
                + "cancel_review_note = ? "
                + "WHERE order_id = ? "
                + "AND order_status = ? "
                + "AND cancel_request_status = 'PENDING'";

        String reviewStatus = approved
                ? "APPROVED"
                : "REJECTED";

        requireOne(executeUpdate(
                connection,
                sql,
                reviewStatus,
                employeeId,
                note,
                order.getOrderId(),
                order.getOrderStatus()
        ));
    }

    // 6. CANCEL ORDER
    public void cancel(
            Connection connection,
            OrderWorkflowState order,
            boolean customerSource,
            boolean deducted)
            throws SQLException {

        String sql
                = "UPDATE dbo.[ORDER] "
                + "SET order_status = 'CANCELLED', "
                + "cancellation_source = ?, "
                + "cancelled_at = CASE WHEN ? = 1 "
                + "THEN NULL ELSE SYSUTCDATETIME() END, "
                + "stock_restored_at = CASE WHEN ? = 1 "
                + "THEN SYSDATETIME() "
                + "ELSE stock_restored_at END, "
                + "payment_status = CASE "
                + "WHEN payment_status = 'PAID' "
                + "THEN 'PAID' ELSE 'CANCELLED' END, "
                + "payment_expires_at = NULL "
                + "WHERE order_id = ? "
                + "AND order_status = ? "
                + "AND stock_restored_at IS NULL "
                + "AND COALESCE(cancel_request_status, '') "
                + "<> 'PENDING'";

        requireOne(executeUpdate(
                connection,
                sql,
                customerSource ? null : "STAFF",
                customerSource ? 1 : 0,
                deducted ? 1 : 0,
                order.getOrderId(),
                order.getOrderStatus()
        ));

        // Hủy giao dịch online chưa hoàn tất.
        String paymentSql
                = "UPDATE dbo.PAYMENT_TRANSACTION "
                + "SET status = 'CANCELLED', "
                + "completed_at = SYSUTCDATETIME() "
                + "WHERE order_id = ? "
                + "AND status = 'PENDING'";

        executeUpdate(
                connection,
                paymentSql,
                order.getOrderId()
        );
    }
    // 7. ADVANCE ORDER STATUS

    public void advance(
            Connection connection,
            OrderWorkflowState order,
            String nextStatus)
            throws SQLException {

        String sql
                = "UPDATE dbo.[ORDER] "
                + "SET order_status = ?, "
                + "payment_status = CASE "
                + "WHEN ? = 'COMPLETED' "
                + "AND payment_method = 'COD' "
                + "THEN 'PAID' ELSE payment_status END, "
                + "delivered_at = CASE "
                + "WHEN ? = 'COMPLETED' "
                + "THEN COALESCE(delivered_at, SYSDATETIME()) "
                + "ELSE delivered_at END "
                + "WHERE order_id = ? "
                + "AND order_status = ? "
                + "AND COALESCE(cancel_request_status, '') "
                + "<> 'PENDING'";

        requireOne(executeUpdate(
                connection,
                sql,
                nextStatus,
                nextStatus,
                nextStatus,
                order.getOrderId(),
                order.getOrderStatus()
        ));
    }

    // 8. HELPERS
    private static void requireOne(int changed)
            throws SQLException {

        if (changed != 1) {
            throw new SQLException(
                    "Trạng thái đơn đã thay đổi, "
                    + "vui lòng tải lại đơn hàng.");
        }
    }

    private static String normalize(String value) {

        return value == null
                ? null
                : value.trim().toUpperCase(Locale.ROOT);
    }

    private static int executeUpdate(
            Connection connection,
            String sql,
            Object... values)
            throws SQLException {

        try (PreparedStatement ps
                = connection.prepareStatement(sql)) {

            for (int i = 0; i < values.length; i++) {

                Object value = values[i];

                if (value instanceof String) {
                    ps.setNString(i + 1, (String) value);
                } else {
                    ps.setObject(i + 1, value);
                }
            }

            return ps.executeUpdate();
        }
    }
}
