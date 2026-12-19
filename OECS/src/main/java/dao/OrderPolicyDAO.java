package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.ZoneOffset;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class OrderPolicyDAO {

    private int resolveCustomerId(
            Connection connection,
            int accountId,
            boolean lock)
            throws SQLException {

        String sql
                = "SELECT customer_id "
                + "FROM dbo.CUSTOMER "
                + (lock ? "WITH (UPDLOCK, HOLDLOCK) " : "")
                + "WHERE account_id = ?";

        try (PreparedStatement ps =
                connection.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    return rs.getInt("customer_id");
                }
            }
        }

        throw new IllegalArgumentException(
                "Không tìm thấy khách hàng."
        );
    }

    /**
     * BR-17 serializes order placement and cancellation for the same customer before checking or
     * changing the ordering restriction.
     */
    public void lockCustomer(
            Connection connection,
            int accountId)
            throws SQLException {

        resolveCustomerId(connection, accountId, true);
    }

    /** UC-08.1 EX-03 (BR-17) rejects new orders during an active or permanent ordering block. */
    public void requireAllowed(
            Connection connection,
            int accountId)
            throws SQLException {

        String message = restriction(
                connection,
                accountId
        );

        if (message != null) {

            throw new IllegalArgumentException(message);
        }
    }

    /**
     * BR-17 returns the temporary block end in Vietnam time, a permanent restriction message or
     * null when ordering is allowed.
     */
    public String restriction(
            Connection connection,
            int accountId)
            throws SQLException {

        int customerId = resolveCustomerId(
                connection,
                accountId,
                false
        );

        String sql
                = "SELECT violation_count, blocked_until "
                + "FROM dbo.ORDER_CUSTOMER_POLICY "
                + "WHERE customer_id = ? "
                + "AND (violation_count >= 3 "
                + "OR blocked_until > SYSUTCDATETIME())";

        try (PreparedStatement ps =
                connection.prepareStatement(sql)) {

            ps.setInt(1, customerId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    return null;
                }

                if (rs.getInt("violation_count") >= 3) {

                    return "Bạn đã bị khóa đặt hàng vĩnh viễn "
                            + "do vi phạm chính sách hủy đơn lần thứ 3.";
                }

                Timestamp until =
                        rs.getTimestamp("blocked_until");

                String local = until.toLocalDateTime()
                        .atOffset(ZoneOffset.UTC)
                        .atZoneSameInstant(
                                ZoneId.of("Asia/Ho_Chi_Minh")
                        )
                        .format(
                                DateTimeFormatter.ofPattern(
                                        "dd/MM/yyyy HH:mm"
                                )
                        );

                return "Bạn đang bị khóa đặt hàng đến "
                        + local
                        + " (giờ Việt Nam) do hủy hơn "
                        + "5 sản phẩm trong 7 ngày.";
            }
        }
    }

    /**
     * UC-08.4 (BR-17): Count completed customer cancellations, approved requests and
     * verified refusals since the last block ended, within the last seven days.
     * More than five units trigger a three-day, seven-day or permanent block.
     */
    public void recordCancellation(
            Connection connection,
            int accountId,
            int orderId)
            throws SQLException {

        if (connection.getAutoCommit()) {

            throw new SQLException(
                    "Ghi nhận hủy đơn phải nằm trong Transaction."
            );
        }

        int customerId = resolveCustomerId(
                connection,
                accountId,
                true
        );

        // Record each completed customer cancellation once, including approved requests.

        String markSql
                = "UPDATE dbo.[ORDER] "
                + "SET cancellation_source = 'CUSTOMER', "
                + "cancelled_at = SYSUTCDATETIME() "
                + "WHERE order_id = ? "
                + "AND customer_id = ? "
                + "AND order_status = 'CANCELLED' "
                + "AND cancellation_source IS NULL "
                + "AND cancelled_at IS NULL";

        try (PreparedStatement ps =
                connection.prepareStatement(markSql)) {

            ps.setInt(1, orderId);
            ps.setInt(2, customerId);

            if (ps.executeUpdate() != 1) {
                return;
            }
        }


        String createPolicySql
                = "IF NOT EXISTS ( "
                + "SELECT 1 FROM dbo.ORDER_CUSTOMER_POLICY "
                + "WHERE customer_id = ?) "
                + "INSERT INTO dbo.ORDER_CUSTOMER_POLICY "
                + "(customer_id) VALUES (?)";

        try (PreparedStatement ps =
                connection.prepareStatement(createPolicySql)) {

            ps.setInt(1, customerId);
            ps.setInt(2, customerId);

            ps.executeUpdate();
        }

        // Ignore units from a previous block and do not add violations while a block is active.

        String updatePolicySql
                = "UPDATE p "
                + "SET violation_count = violation_count + 1, "
                + "blocked_until = CASE violation_count "
                + "WHEN 0 THEN DATEADD(DAY, 3, SYSUTCDATETIME()) "
                + "WHEN 1 THEN DATEADD(DAY, 7, SYSUTCDATETIME()) "
                + "ELSE NULL END "
                + "FROM dbo.ORDER_CUSTOMER_POLICY p "
                + "WHERE p.customer_id = ? "
                + "AND p.violation_count < 3 "
                + "AND (p.blocked_until IS NULL "
                + "OR p.blocked_until <= SYSUTCDATETIME()) "
                + "AND ( "
                + "SELECT COALESCE(SUM(CAST(i.quantity AS BIGINT)), 0) "
                + "FROM dbo.[ORDER] o, dbo.ORDER_PRODUCT i "
                + "WHERE i.order_id = o.order_id "
                + "AND o.customer_id = p.customer_id "
                + "AND o.order_status = 'CANCELLED' "
                + "AND o.cancellation_source = 'CUSTOMER' "
                + "AND o.cancelled_at > "
                + "DATEADD(DAY, -7, SYSUTCDATETIME()) "
                + "AND (p.blocked_until IS NULL "
                + "OR o.cancelled_at >= p.blocked_until) "
                + ") > 5";

        try (PreparedStatement ps =
                connection.prepareStatement(updatePolicySql)) {

            ps.setInt(1, customerId);

            ps.executeUpdate();
        }
    }
}