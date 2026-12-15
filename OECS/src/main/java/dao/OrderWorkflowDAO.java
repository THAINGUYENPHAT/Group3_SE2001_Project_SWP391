package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import model.OrderWorkflowState;

public final class OrderWorkflowDAO {

    public static final class OrderNotFoundException extends IllegalArgumentException {

        private OrderNotFoundException() {
            super("Không tìm thấy đơn hàng.");
        }
    }

    /**
     * BR-03: Check ownership for customer requests.
     * Lock the customer before the order, as in checkout and payment.
     */
    public OrderWorkflowState lockOrder(Connection connection, int orderId,
            Integer accountId) throws SQLException {

        requireTransaction(connection);

        String ownerSql = "SELECT o.customer_id, c.account_id "
                + "FROM dbo.[ORDER] o "
                + "JOIN dbo.CUSTOMER c ON c.customer_id = o.customer_id "
                + "WHERE o.order_id = ?";

        if (accountId != null) {
            ownerSql += " AND c.account_id = ?";
        }

        int customerId;
        int ownerAccountId;

        try (PreparedStatement ps = connection.prepareStatement(ownerSql)) {

            ps.setInt(1, orderId);

            if (accountId != null) {
                ps.setInt(2, accountId);
            }

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    throw new OrderNotFoundException();
                }

                customerId = rs.getInt("customer_id");
                ownerAccountId = rs.getInt("account_id");
            }
        }

        new OrderPolicyDAO().lockCustomer(connection, ownerAccountId);

        String sql = "SELECT order_status, payment_status, payment_method, "
                + "total_amount, cancel_request_status, stock_restored_at, "
                + "CONVERT(VARCHAR(33), cancel_requested_at, 126) AS request_version "
                + "FROM dbo.[ORDER] WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE order_id = ? AND customer_id = ?";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {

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
                        rs.getString("request_version"),
                        rs.getTimestamp("stock_restored_at") != null
                );
            }
        }
    }

    public void requireStaff(Connection connection, int accountId)
            throws SQLException {

        requireStaffEmployeeId(connection, accountId);
    }

    /** BR-22: Staff and Admin may read the order list and detail. */
    public void requireOrderViewer(Connection connection, int accountId) throws SQLException {
        requireOrderEmployee(connection, accountId, false);
    }

    /** BR-22: Recheck the Staff role inside each order write transaction. */
    public int requireStaffEmployeeId(Connection connection, int accountId) throws SQLException {
        return requireOrderEmployee(connection, accountId, true);
    }

    private int requireOrderEmployee(Connection connection, int accountId,
            boolean staffOnly) throws SQLException {
        String sql = "SELECT e.employee_id "
                + "FROM dbo.EMPLOYEE e "
                + "JOIN dbo.ACCOUNT a ON a.account_id = e.account_id "
                + "JOIN dbo.[ROLE] r ON r.role_id = e.role_id "
                + "WHERE a.account_id = ? "
                + "AND a.account_type = 'EMPLOYEE' "
                + "AND a.is_active = 1 "
                + "AND a.deleted_at IS NULL "
                + "AND (a.locked_until IS NULL "
                + "OR a.locked_until <= SYSDATETIME()) "
                + (staffOnly ? "AND r.role_name = 'STAFF'"
                             : "AND r.role_name IN ('ADMIN', 'STAFF')");

        try (PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt("employee_id");
                }
            }
        }

        throw new IllegalArgumentException(
                staffOnly ? "Chỉ Staff được xử lý đơn hàng."
                          : "Chỉ Admin và Staff được xem đơn hàng."
        );
    }

    /**
     * BR-64: Record the previous status, new status, actor and reason.
     */
    public void addHistory(Connection connection, OrderWorkflowState order,
            String status, String actorType, int actorId,
            String reason) throws SQLException {

        String sql = "INSERT INTO dbo.ORDER_STATUS_HISTORY "
                + "(order_id, old_status, status, actor_type, "
                + "changed_by_account_id, reason) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        requireOne(executeUpdate(
                connection, sql,
                order.getOrderId(),
                order.getOrderStatus(),
                status,
                actorType,
                actorId,
                reason
        ));
    }

    /**
     * BR-13: Request cancellation without changing
     * the order status or stock.
     */
    public void requestCancellation(Connection connection,
            OrderWorkflowState order, String reason) throws SQLException {

        String sql = "UPDATE dbo.[ORDER] "
                + "SET cancel_request_status = 'PENDING', "
                + "cancel_request_reason = ?, "
                + "cancel_requested_at = SYSUTCDATETIME(), "
                + "cancel_reviewed_by_employee_id = NULL, "
                + "cancel_reviewed_at = NULL, "
                + "cancel_review_note = NULL "
                + "WHERE order_id = ? "
                + "AND customer_id = ? "
                + "AND order_status = ? "
                + "AND (order_status IN ('CONFIRMED', 'PACKING') "
                + "OR (order_status = 'PENDING_CONFIRMATION' "
                + "AND payment_method = 'VNPAY' AND payment_status = 'PAID' "
                + "AND total_amount > 0)) "
                + "AND stock_restored_at IS NULL "
                + "AND (cancel_request_status IS NULL "
                + "OR cancel_request_status = 'REJECTED')";

        requireOne(executeUpdate(
                connection, sql,
                reason,
                order.getOrderId(),
                order.getCustomerId(),
                order.getOrderStatus()
        ));
    }

    /**
     * BR-71: Review only the pending cancellation request
     * that was locked by the service.
     */
    public void reviewCancellation(Connection connection,
            OrderWorkflowState order, int staffAccountId,
            boolean approved, String note) throws SQLException {

        int employeeId = requireStaffEmployeeId(
                connection, staffAccountId
        );

        String decision = approved ? "APPROVED" : "REJECTED";

        String sql = "UPDATE dbo.[ORDER] "
                + "SET cancel_request_status = ?, "
                + "cancel_reviewed_by_employee_id = ?, "
                + "cancel_reviewed_at = SYSUTCDATETIME(), "
                + "cancel_review_note = ? "
                + "WHERE order_id = ? "
                + "AND order_status = ? "
                + "AND (order_status IN ('CONFIRMED', 'PACKING') "
                + "OR (order_status = 'PENDING_CONFIRMATION' "
                + "AND payment_method = 'VNPAY' AND payment_status = 'PAID' "
                + "AND total_amount > 0)) "
                + "AND cancel_request_status = 'PENDING' "
                + "AND CONVERT(VARCHAR(33), cancel_requested_at, 126) = ?";

        requireOne(executeUpdate(
                connection, sql,
                decision,
                employeeId,
                note,
                order.getOrderId(),
                order.getOrderStatus(),
                order.getCancelRequestVersion()
        ));
    }

    /**
     * BR-60 / BR-65: Cancel an eligible order before dispatch.
     * The service restores stock or releases the reservation in the same transaction.
     */
    public void cancel(Connection connection, OrderWorkflowState order,
            boolean customerSource, boolean deducted) throws SQLException {

        // OrderPolicyDAO.recordCancellation fills both fields
        // for customer cancellations.
        String sql = "UPDATE dbo.[ORDER] "
                + "SET order_status = 'CANCELLED', "
                + "cancellation_source = CASE "
                + "WHEN ? = 1 THEN NULL ELSE 'STAFF' END, "
                + "cancelled_at = CASE "
                + "WHEN ? = 1 THEN NULL ELSE SYSUTCDATETIME() END, "
                + "payment_status = CASE "
                + "WHEN payment_status = 'PAID' "
                + "THEN 'PAID' ELSE 'CANCELLED' END, "
                + "payment_expires_at = NULL, "
                + "stock_restored_at = CASE WHEN ? = 1 THEN SYSUTCDATETIME() "
                + "ELSE stock_restored_at END "
                + "WHERE order_id = ? "
                + "AND order_status = ? "
                + "AND order_status IN ( "
                + "'PENDING_PAYMENT', 'PENDING_CONFIRMATION', "
                + "'CONFIRMED', 'PACKING') "
                + "AND (payment_status <> 'PAID' OR total_amount = 0 "
                + "OR (payment_method = 'VNPAY' "
                + "AND order_status IN ('PENDING_CONFIRMATION', 'CONFIRMED'))) "
                + "AND stock_restored_at IS NULL "
                + "AND COALESCE(cancel_request_status, '') <> 'PENDING'";

        int fromCustomer = customerSource ? 1 : 0;

        requireOne(executeUpdate(
                connection, sql,
                fromCustomer,
                fromCustomer,
                deducted ? 1 : 0,
                order.getOrderId(),
                order.getOrderStatus()
        ));

        // Close unfinished online payment transactions.
        String paymentSql = "UPDATE dbo.PAYMENT_TRANSACTION "
                + "SET status = 'CANCELLED', "
                + "completed_at = SYSUTCDATETIME() "
                + "WHERE order_id = ? "
                + "AND status = 'PENDING'";

        executeUpdate(connection, paymentSql, order.getOrderId());
    }

    /**
     * BR-64 / BR-71: Apply the transition validated by OrderStatusPolicy.
     * Record delivery time and mark COD paid when the order is completed.
     */
    public void advance(Connection connection, OrderWorkflowState order,
            String nextStatus) throws SQLException {

        String sql = "UPDATE dbo.[ORDER] "
                + "SET order_status = ?, "
                + "payment_status = CASE "
                + "WHEN ? = 'COMPLETED' AND payment_method = 'COD' "
                + "THEN 'PAID' ELSE payment_status END, "
                + "delivered_at = CASE "
                + "WHEN ? = 'COMPLETED' "
                + "THEN COALESCE(delivered_at, SYSDATETIME()) "
                + "ELSE delivered_at END "
                + "WHERE order_id = ? "
                + "AND order_status = ? "
                + "AND stock_restored_at IS NULL "
                + "AND COALESCE(cancel_request_status, '') <> 'PENDING'";

        requireOne(executeUpdate(
                connection, sql,
                nextStatus,
                nextStatus,
                nextStatus,
                order.getOrderId(),
                order.getOrderStatus()
        ));
    }

    private static void requireTransaction(Connection connection)
            throws SQLException {

        if (connection == null || connection.getAutoCommit()) {
            throw new SQLException(
                    "Xử lý đơn hàng phải nằm trong transaction."
            );
        }
    }

    private static void requireOne(int changed) throws SQLException {

        if (changed != 1) {
            throw new SQLException(
                    "Không thể cập nhật đơn hàng. Vui lòng tải lại."
            );
        }
    }

    private static String normalize(String value) {

        return value == null
                ? null
                : value.trim().toUpperCase(Locale.ROOT);
    }

    private static int executeUpdate(Connection connection,
            String sql, Object... values) throws SQLException {

        requireTransaction(connection);

        try (PreparedStatement ps = connection.prepareStatement(sql)) {

            for (int i = 0; i < values.length; i++) {

                if (values[i] instanceof String) {
                    ps.setNString(i + 1, (String) values[i]);
                } else {
                    ps.setObject(i + 1, values[i]);
                }
            }

            return ps.executeUpdate();
        }
    }
}
