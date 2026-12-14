package dao;

import db.CheckoutConnectionFactory;
import db.DBContext;
import payment.PaymentGateway;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PaymentDAO {

    private static final boolean PAYMENT_ENABLED = true;

    public static boolean isPaymentEnabled() {
        return PAYMENT_ENABLED;
    }

    private static void requirePaymentEnabled() {

        if (!PAYMENT_ENABLED) {

            throw new IllegalStateException(
                    "Chức năng thanh toán đang được cập nhật."
            );
        }
    }
    private final CheckoutConnectionFactory connections;

    public PaymentDAO() {
        this(() -> new DBContext().getConnection());
    }

    public PaymentDAO(CheckoutConnectionFactory connections) {
        this.connections = connections;
    }

    private Connection open() throws SQLException {
        Connection connection = connections.open();

        if (connection == null) {
            throw new SQLException(
                    "Không kết nối được database."
            );
        }

        return connection;
    }

    public static final class Attempt {

        public final String ref;
        public final String method;
        public final String url;
        public final BigDecimal amount;
        public final long seconds;

        public Attempt(
                String ref,
                String method,
                String url,
                BigDecimal amount,
                long seconds
        ) {
            this.ref = ref;
            this.method = method;
            this.url = url;
            this.amount = amount;
            this.seconds = seconds;
        }
    }

    private static final class LockedOrder {

        int id;
        int owner;
        String status;
        String method;
        String payment;
        BigDecimal amount;
        long seconds;
        boolean restored;
    }

    private LockedOrder lock(
            Connection connection,
            int orderId)
            throws SQLException {

        if (connection.getAutoCommit()) {

            throw new SQLException(
                    "Xử lý thanh toán phải nằm trong Transaction."
            );
        }

        int accountId;

        String ownerSql
                = "SELECT c.account_id "
                + "FROM dbo.[ORDER] o "
                + "INNER JOIN dbo.CUSTOMER c "
                + "ON o.customer_id = c.customer_id "
                + "WHERE o.order_id = ?";

        try (PreparedStatement ps
                = connection.prepareStatement(ownerSql)) {

            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    throw new IllegalArgumentException(
                            "Không tìm thấy đơn hàng."
                    );
                }

                accountId = rs.getInt("account_id");
            }
        }

        // Khóa Customer trước, giống OrderWorkflowDAO.
        new OrderPolicyDAO().lockCustomer(
                connection,
                accountId
        );

        String sql
                = "SELECT o.*, "
                + "c.account_id AS owner_account_id, "
                + "DATEDIFF_BIG(SECOND, SYSUTCDATETIME(), "
                + "o.payment_expires_at) AS seconds_left "
                + "FROM dbo.[ORDER] o WITH (UPDLOCK, HOLDLOCK) "
                + "INNER JOIN dbo.CUSTOMER c "
                + "ON o.customer_id = c.customer_id "
                + "WHERE o.order_id = ? "
                + "AND c.account_id = ?";

        try (PreparedStatement ps
                = connection.prepareStatement(sql)) {

            ps.setInt(1, orderId);
            ps.setInt(2, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    throw new IllegalArgumentException(
                            "Không tìm thấy đơn hàng."
                    );
                }

                LockedOrder order = new LockedOrder();

                order.id = orderId;

                order.owner
                        = rs.getInt("owner_account_id");

                order.status
                        = rs.getString("order_status");

                order.method
                        = rs.getString("payment_method");

                order.payment
                        = rs.getString("payment_status");

                order.amount
                        = rs.getBigDecimal("total_amount");

                order.seconds
                        = rs.getLong("seconds_left");

                order.restored
                        = rs.getTimestamp("stock_restored_at") != null;

                return order;
            }
        }
    }

    private static int update(
            Connection connection,
            String sql,
            Object... values
    ) throws SQLException {

        try (PreparedStatement ps
                = connection.prepareStatement(sql)) {

            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }

            return ps.executeUpdate();
        }
    }

    private void history(
            Connection connection,
            int orderId,
            String status
    ) throws SQLException {
        if ("CANCELLED".equals(status)) {
            throw new SQLException("Cancellation history requires actor and reason.");
        }
        update(connection,
                "INSERT INTO dbo.ORDER_STATUS_HISTORY (order_id, status) VALUES (?, ?)",
                orderId, status);
    }

    private void cancellationHistory(
            Connection connection,
            LockedOrder order,
            boolean customerInitiated)
            throws SQLException {

        update(
                connection,
                "INSERT INTO dbo.ORDER_STATUS_HISTORY "
                + "(order_id, status, old_status, actor_type, "
                + "changed_by_account_id, reason) "
                + "VALUES (?, ?, ?, ?, ?, ?)",
                order.id,
                customerInitiated
                        ? "CANCELLED"
                        : "EXPIRED",
                order.status,
                customerInitiated
                        ? "CUSTOMER"
                        : "SYSTEM",
                customerInitiated
                        ? order.owner
                        : null,
                customerInitiated
                        ? "Khách hàng hủy đơn chờ thanh toán"
                        : "Hết hạn thanh toán online"
        );
    }

    private static void rollback(
            Connection connection,
            Exception original
    ) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            original.addSuppressed(rollbackError);
        }
    }

    private boolean expire(
            Connection connection,
            LockedOrder order)
            throws SQLException {

        if (!"PENDING_PAYMENT".equals(order.status)
                || order.seconds > 0
                || "PAID".equals(order.payment)) {

            return false;
        }

        cancel(
                connection,
                order,
                false
        );

        return true;
    }

    private void cancel(
            Connection connection,
            LockedOrder order,
            boolean customerInitiated)
            throws SQLException {

        if (!"PENDING_PAYMENT".equals(order.status)
                || "PAID".equals(order.payment)) {

            throw new IllegalArgumentException(
                    "Đơn hàng không đủ điều kiện hủy."
            );
        }

        String nextStatus = customerInitiated
                ? "CANCELLED"
                : "EXPIRED";

        // Giải phóng hàng đã giữ chỗ.
        new OrderInventoryDAO().releaseReservation(
                connection,
                order.id
        );

        int affected = update(
                connection,
                "UPDATE dbo.[ORDER] SET "
                + "order_status = ?, "
                + "payment_status = ?, "
                + "payment_expires_at = NULL, "
                + "cancellation_source = ?, "
                + "cancelled_at = CASE "
                + "WHEN ? = 1 THEN NULL "
                + "ELSE SYSUTCDATETIME() END "
                + "WHERE order_id = ? "
                + "AND order_status = 'PENDING_PAYMENT' "
                + "AND payment_status <> 'PAID'",
                nextStatus,
                nextStatus,
                customerInitiated
                        ? null
                        : "SYSTEM",
                customerInitiated ? 1 : 0,
                order.id
        );

        if (affected != 1) {

            throw new SQLException(
                    "Trạng thái đơn hàng đã thay đổi."
            );
        }

        // Hủy hoặc đánh dấu hết hạn giao dịch đang chờ.
        update(
                connection,
                "UPDATE dbo.PAYMENT_TRANSACTION "
                + "SET status = ?, "
                + "completed_at = SYSUTCDATETIME() "
                + "WHERE order_id = ? "
                + "AND status = 'PENDING'",
                nextStatus,
                order.id
        );

        cancellationHistory(
                connection,
                order,
                customerInitiated
        );

        if (!NotificationDAO.createOrderStatusNotification(connection, order.id, nextStatus)) {
            throw new SQLException("Không tạo được thông báo hủy/hết hạn đơn hàng.");
        }

        order.status = nextStatus;
        order.payment = nextStatus;
        order.seconds = 0;
    }

    public Attempt begin(
            int userId,
            int orderId
    ) throws SQLException {
        requirePaymentEnabled();
        try (Connection connection = open()) {
            connection.setAutoCommit(false);

            try {
                LockedOrder order = lock(connection, orderId);

                if (order.owner != userId) {
                    throw new IllegalArgumentException(
                            "Không tìm thấy đơn hàng."
                    );
                }

                if (expire(connection, order)) {
                    connection.commit();

                    throw new IllegalArgumentException(
                            "Đơn đã hết 15 phút thanh toán "
                            + "và được hủy."
                    );
                }

                if (!"PENDING_PAYMENT".equals(order.status)
                        || "PAID".equals(order.payment)
                        || order.restored) {

                    throw new IllegalArgumentException(
                            "Đơn không còn chờ thanh toán."
                    );
                }

                PaymentGateway.requireConfigured(order.method);
                BigDecimal payable = PaymentGateway.roundVnd(order.amount);
                if (payable.signum() <= 0) {
                    throw new IllegalArgumentException("Số tiền không hợp lệ để thanh toán online. Vui lòng đổi sang COD.");
                }

                String sql
                        = "SELECT TOP 1 transaction_code, pay_url, "
                        + "DATEDIFF(SECOND, created_at, "
                        + "SYSDATETIME()) AS age "
                        + "FROM dbo.PAYMENT_TRANSACTION "
                        + "WHERE order_id = ? "
                        + "AND payment_method = ? "
                        + "AND status = 'PENDING' AND amount = ? "
                        + "ORDER BY transaction_id DESC";

                try (PreparedStatement ps
                        = connection.prepareStatement(sql)) {

                    ps.setInt(1, orderId);
                    ps.setString(2, order.method);
                    ps.setBigDecimal(3, payable);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            String url = rs.getString("pay_url");

                            if (url != null) {
                                Attempt attempt = new Attempt(
                                        rs.getString("transaction_code"),
                                        order.method,
                                        url,
                                        payable,
                                        order.seconds
                                );

                                connection.commit();
                                return attempt;
                            }

                            if (rs.getInt("age") < 30) {
                                throw new IllegalArgumentException(
                                        "Đang tạo thanh toán. "
                                        + "Chờ vài giây rồi thử lại."
                                );
                            }
                        }
                    }
                }

                update(
                        connection,
                        "UPDATE dbo.PAYMENT_TRANSACTION "
                        + "SET status = 'EXPIRED', completed_at = SYSUTCDATETIME() "
                        + "WHERE order_id = ? AND status = 'PENDING'",
                        orderId
                );

                String ref = "OECS"
                        + orderId
                        + UUID.randomUUID()
                                .toString()
                                .replace("-", "");

                update(
                        connection,
                        "INSERT INTO dbo.PAYMENT_TRANSACTION "
                        + "(order_id, payment_method, amount, "
                        + "transaction_code) VALUES (?, ?, ?, ?)",
                        orderId,
                        order.method,
                        payable,
                        ref
                );

                connection.commit();

                return new Attempt(
                        ref,
                        order.method,
                        null,
                        payable,
                        order.seconds
                );

            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }
        }
    }

    public void saveUrl(
            String ref,
            String url)
            throws SQLException {

        requirePaymentEnabled();

        if (ref == null || ref.trim().isEmpty()
                || url == null || url.trim().isEmpty()
                || url.length() > 2048) {

            throw new IllegalArgumentException(
                    "Thông tin thanh toán không hợp lệ."
            );
        }

        String sql
                = "UPDATE pt "
                + "SET pt.pay_url = ? "
                + "FROM dbo.PAYMENT_TRANSACTION pt "
                + "JOIN dbo.[ORDER] o "
                + "ON o.order_id = pt.order_id "
                + "WHERE pt.transaction_code = ? "
                + "AND pt.status = 'PENDING' "
                + "AND o.order_status = 'PENDING_PAYMENT' "
                + "AND o.payment_status <> 'PAID' "
                + "AND o.payment_method = pt.payment_method "
                + "AND o.payment_expires_at > SYSUTCDATETIME()";

        try (Connection connection = open()) {

            if (update(connection, sql, url, ref) != 1) {

                throw new SQLException(
                        "Giao dịch không còn khả dụng."
                );
            }
        }
    }

    public void changeOrCancel(
            int userId,
            int orderId,
            boolean toCod
    ) throws SQLException {
        requirePaymentEnabled();
        try (Connection connection = open()) {
            connection.setAutoCommit(false);

            try {
                OrderPolicyDAO policy = new OrderPolicyDAO();
                LockedOrder order = lock(connection, orderId);

                if (order.owner != userId) {
                    throw new IllegalArgumentException(
                            "Không tìm thấy đơn hàng."
                    );
                }

                if (expire(connection, order)) {
                    connection.commit();
                    return;
                }

                if (toCod
                        && "COD".equals(order.method)
                        && "PENDING_CONFIRMATION".equals(order.status)) {

                    connection.commit();
                    return;
                }

                if (!toCod && "CANCELLED".equals(order.status)) {
                    connection.commit();
                    return;
                }

                if (!"PENDING_PAYMENT".equals(order.status)
                        || "PAID".equals(order.payment)
                        || order.restored) {

                    throw new IllegalArgumentException(
                            "Đơn không còn chờ thanh toán. "
                            + "Hãy tải lại trang."
                    );
                }

                if (toCod) {
                    update(
                            connection,
                            "UPDATE dbo.[ORDER] "
                            + "SET payment_method = 'COD', "
                            + "payment_expires_at = NULL, "
                            + "order_status = 'PENDING_CONFIRMATION', "
                            + "payment_status = 'UNPAID' "
                            + "WHERE order_id = ?",
                            orderId
                    );

                    update(
                            connection,
                            "UPDATE dbo.PAYMENT_TRANSACTION "
                            + "SET status = 'CANCELLED', completed_at = SYSUTCDATETIME() "
                            + "WHERE order_id = ? "
                            + "AND status = 'PENDING'",
                            orderId
                    );

                    history(
                            connection,
                            orderId,
                            "PENDING_CONFIRMATION"
                    );
                    if (!NotificationDAO.createOrderStatusNotification(
                            connection,
                            orderId,
                            "PENDING_CONFIRMATION")) {

                        throw new SQLException(
                                "Không tạo được thông báo thanh toán."
                        );
                    }

                } else {
                    cancel(connection, order, true);
                    policy.recordCancellation(connection, userId, orderId);
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }
        }
    }

    public String settle(
            String method,
            String ref,
            BigDecimal amount,
            String providerId,
            String code,
            boolean success
    ) throws SQLException {
        if (!PAYMENT_ENABLED) {

            throw new SQLException(
                    "Payment migration is not completed."
            );
        }
        try (Connection connection = open()) {
            connection.setAutoCommit(false);

            try {
                int orderId;

                String sql
                        = "SELECT order_id "
                        + "FROM dbo.PAYMENT_TRANSACTION "
                        + "WHERE transaction_code = ? "
                        + "AND payment_method = ?";

                try (PreparedStatement ps
                        = connection.prepareStatement(sql)) {

                    ps.setString(1, ref);
                    ps.setString(2, method);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            connection.rollback();
                            return "01";
                        }

                        orderId = rs.getInt("order_id");
                    }
                }

                LockedOrder order = lock(connection, orderId);

                long transactionId;
                String transactionStatus;
                BigDecimal expectedAmount;

                sql
                        = "SELECT transaction_id, status, amount "
                        + "FROM dbo.PAYMENT_TRANSACTION "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE transaction_code = ? "
                        + "AND payment_method = ?";

                try (PreparedStatement ps
                        = connection.prepareStatement(sql)) {

                    ps.setString(1, ref);
                    ps.setString(2, method);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException(
                                    "Không tìm thấy giao dịch."
                            );
                        }

                        transactionId = rs.getLong("transaction_id");
                        transactionStatus = rs.getString("status");
                        expectedAmount = rs.getBigDecimal("amount");
                    }
                }

                if (expectedAmount.compareTo(amount) != 0
                        || PaymentGateway.roundVnd(order.amount).compareTo(amount) != 0) {

                    connection.rollback();
                    return "04";
                }

                if ("SUCCESS".equals(transactionStatus)) {
                    connection.commit();
                    return "02";
                }

                if (success
                        && (providerId == null
                        || providerId.isEmpty()
                        || "0".equals(providerId))) {

                    connection.rollback();
                    return "99";
                }

                boolean expiredNow = expire(connection, order);

                if (!success) {
                    // Không ghi đè giao dịch đã hết hạn,
                    // đã hủy hoặc đã được xử lý trước đó.
                    if (expiredNow
                            || !"PENDING".equals(transactionStatus)) {

                        connection.commit();
                        return "02";
                    }

                    update(
                            connection,
                            "UPDATE dbo.PAYMENT_TRANSACTION "
                            + "SET status = 'FAILED', "
                            + "provider_response_code = ?, "
                            + "completed_at = SYSUTCDATETIME() "
                            + "WHERE transaction_id = ? "
                            + "AND status = 'PENDING'",
                            code,
                            transactionId
                    );

                    connection.commit();

                    return "00";
                }

                update(
                        connection,
                        "UPDATE dbo.PAYMENT_TRANSACTION "
                        + "SET status = 'SUCCESS', "
                        + "provider_transaction_id = ?, "
                        + "provider_response_code = ?, "
                        + "completed_at = SYSUTCDATETIME() "
                        + "WHERE transaction_id = ?",
                        providerId,
                        code,
                        transactionId
                );

                boolean canConfirm
                        = !expiredNow
                        && "PENDING".equals(transactionStatus)
                        && "PENDING_PAYMENT".equals(order.status)
                        && !"PAID".equals(order.payment)
                        && !order.restored
                        && method.equals(order.method)
                        && order.seconds > 0;

                if (canConfirm) {
                    update(
                            connection,
                            "UPDATE dbo.[ORDER] "
                            + "SET payment_status = 'PAID', "
                            + "order_status = 'PENDING_CONFIRMATION', "
                            + "payment_expires_at = NULL "
                            + "WHERE order_id = ?",
                            orderId
                    );

                    update(
                            connection,
                            "UPDATE dbo.PAYMENT_TRANSACTION "
                            + "SET status = 'CANCELLED', completed_at = SYSUTCDATETIME() "
                            + "WHERE order_id = ? "
                            + "AND transaction_id <> ? "
                            + "AND status = 'PENDING'",
                            orderId,
                            transactionId
                    );

                    history(
                            connection,
                            orderId,
                            "PENDING_CONFIRMATION"
                    );
                    if (!NotificationDAO.createOrderStatusNotification(connection, orderId, "PENDING_CONFIRMATION")) {
                        throw new SQLException("Không tạo được thông báo thanh toán thành công.");
                    }

                } else {

                    update(
                            connection,
                            "INSERT INTO dbo.AUDIT_LOG "
                            + "(action, entity_type, entity_id, description) "
                            + "VALUES ('PAYMENT_REVIEW', "
                            + "'PAYMENT_TRANSACTION', ?, "
                            + "N'Giao dịch đã thu tiền nhưng không thể "
                            + "xác nhận đơn. Cần đối soát và xử lý hoàn tiền.')",
                            transactionId
                    );
                }

                connection.commit();
                return "00";

            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }
        }
    }

    public void expireOrder(
            int userId,
            int orderId
    ) throws SQLException {
        if (!PAYMENT_ENABLED) {
            return;
        }
        try (Connection connection = open()) {
            connection.setAutoCommit(false);

            try {
                LockedOrder order = lock(connection, orderId);

                if (order.owner != userId) {
                    throw new IllegalArgumentException(
                            "Không tìm thấy đơn hàng."
                    );
                }

                expire(connection, order);
                connection.commit();

            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }
        }
    }

    public void expireBatch() throws SQLException {

        if (!PAYMENT_ENABLED) {
            return;
        }

        List<int[]> orders = new ArrayList<>();

        String sql
                = "SELECT TOP 200 "
                + "o.order_id, c.account_id "
                + "FROM dbo.[ORDER] o "
                + "INNER JOIN dbo.CUSTOMER c "
                + "ON o.customer_id = c.customer_id "
                + "WHERE o.order_status = 'PENDING_PAYMENT' "
                + "AND o.payment_status <> 'PAID' "
                + "AND o.payment_expires_at <= SYSUTCDATETIME() "
                + "ORDER BY o.order_id";

        try (Connection connection = open(); PreparedStatement ps
                = connection.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                orders.add(new int[]{
                    rs.getInt("order_id"),
                    rs.getInt("account_id")
                });
            }
        }

        SQLException firstError = null;

        for (int[] order : orders) {

            try {

                expireOrder(
                        order[1],
                        order[0]
                );

            } catch (SQLException | RuntimeException ex) {

                if (firstError == null) {

                    firstError = new SQLException(
                            "Không thể xử lý một số đơn hết hạn.",
                            ex
                    );

                } else {

                    firstError.addSuppressed(ex);
                }
            }
        }

        if (firstError != null) {
            throw firstError;
        }
    }
}
