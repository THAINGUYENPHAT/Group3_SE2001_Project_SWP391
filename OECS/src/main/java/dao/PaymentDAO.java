package dao;

import db.CheckoutConnectionFactory;
import db.DBContext;
import payment.PaymentGateway;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Calendar;
import java.util.TimeZone;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PaymentDAO {

    private static final boolean PAYMENT_ENABLED = true;
    private static final int URL_WAIT_SECONDS = 30;

    // The single expiry worker resumes after this order on the next scan.
    private int scanAfter;

    private final CheckoutConnectionFactory connections;

    public PaymentDAO() {
        this(() -> new DBContext().getConnection());
    }

    public PaymentDAO(CheckoutConnectionFactory connections) {
        this.connections = connections;
    }

    public static boolean isPaymentEnabled() {
        return PAYMENT_ENABLED;
    }

    private static void requirePaymentEnabled() {
        if (!PAYMENT_ENABLED) {
            throw new IllegalStateException("Thanh toán đang được cập nhật.");
        }
    }

    private Connection open() throws SQLException {
        Connection c = connections.open();
        if (c == null) {
            throw new SQLException("Không kết nối được database.");
        }
        return c;
    }

    /**
     * UC-10 (BR-02, FR-05) matches the account, payment reference and amount to the saved result.
     * Late charges under BR-15 require review.
     */
    public String findPaymentResult(int accountId, String ref, String providerId, BigDecimal amount)
            throws SQLException {
        String sql = "SELECT pt.status, pt.provider_transaction_id, o.payment_method, "
                + "o.payment_status, o.order_status, "
                + "CASE WHEN EXISTS (SELECT 1 FROM dbo.REFUND f "
                + "WHERE f.transaction_id = pt.transaction_id AND f.refund_reason = 'PAYMENT_EXCEPTION') "
                + "THEN 1 ELSE 0 END AS exception_refund "
                + "FROM dbo.PAYMENT_TRANSACTION pt, dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE pt.order_id = o.order_id "
                + "AND o.customer_id = c.customer_id "
                + "AND c.account_id = ? AND pt.payment_method = 'VNPAY' "
                + "AND pt.transaction_code = ? AND pt.amount = ? AND pt.amount = o.total_amount";
        try (Connection conn = open(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, accountId);
            ps.setString(2, ref);
            ps.setBigDecimal(3, amount);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "UNKNOWN";
                }
                String status = rs.getString("status");
                if (!"SUCCESS".equals(status)) {
                    return status;
                }
                if (providerId == null || !providerId.equals(rs.getString("provider_transaction_id"))) {
                    return "UNKNOWN";
                }
                if (rs.getBoolean("exception_refund") || !"VNPAY".equals(rs.getString("payment_method"))
                        || !"PAID".equals(rs.getString("payment_status"))
                        || "CANCELLED".equals(rs.getString("order_status"))
                        || "EXPIRED".equals(rs.getString("order_status"))) {
                    return "REVIEW";
                }
                return "SUCCESS";
            }
        }
    }

    public static final class Attempt {

        public final String ref;
        public final String method;
        public final String url;
        public final BigDecimal amount;
        public final long seconds;

        public Attempt(String ref, String method, String url,
                BigDecimal amount, long seconds) {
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
        Instant deadline;
        boolean expired;
        boolean restored;

        boolean waiting() {
            return "PENDING_PAYMENT".equals(status)
                    && !"PAID".equals(payment) && !restored;
        }
    }

    private static int update(Connection c, String sql, Object... args)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps.executeUpdate();
        }
    }

    private static void rollback(Connection c, Exception original) {
        try {
            c.rollback();
        } catch (SQLException ex) {
            original.addSuppressed(ex);
        }
    }

    /**
     * UC-10 (BR-02, BR-14) locks the customer before the order and computes the remaining time from the
     * saved deadline. Only internal settlement may omit the expected account.
     */
    private LockedOrder lock(Connection c, int orderId, Integer userId)
            throws SQLException {
        if (c.getAutoCommit()) {
            throw new SQLException("Thiếu transaction thanh toán.");
        }

        String sql = "SELECT cu.account_id "
                + "FROM dbo.[ORDER] o, dbo.CUSTOMER cu "
                + "WHERE o.customer_id = cu.customer_id "
                + "AND o.order_id = ?";
        int owner;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Không tìm thấy đơn hàng.");
                }
                owner = rs.getInt(1);
            }
        }

        if (userId != null && userId != owner) {
            throw new IllegalArgumentException("Không tìm thấy đơn hàng.");
        }
        new OrderPolicyDAO().lockCustomer(c, owner);

        sql = "SELECT o.order_status, o.payment_method, o.payment_status, "
                + "o.total_amount, o.stock_restored_at, o.payment_expires_at, "
                + "DATEDIFF_BIG(MILLISECOND, SYSUTCDATETIME(), "
                + "o.payment_expires_at) AS ms_left, "
                + "CASE WHEN o.payment_expires_at <= SYSUTCDATETIME() "
                + "THEN 1 ELSE 0 END AS expired "
                + "FROM dbo.[ORDER] o WITH (UPDLOCK, HOLDLOCK), dbo.CUSTOMER cu "
                + "WHERE o.customer_id = cu.customer_id "
                + "AND o.order_id = ? AND cu.account_id = ?";

        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            ps.setInt(2, owner);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Không tìm thấy đơn hàng.");
                }
                LockedOrder o = new LockedOrder();
                o.id = orderId;
                o.owner = owner;
                o.status = rs.getString("order_status");
                o.method = rs.getString("payment_method");
                o.payment = rs.getString("payment_status");
                o.amount = rs.getBigDecimal("total_amount");
                Timestamp expiresAt = rs.getTimestamp("payment_expires_at",
                        Calendar.getInstance(TimeZone.getTimeZone("UTC")));
                o.deadline = expiresAt == null ? null : expiresAt.toInstant();
                o.seconds = Math.max(0L, rs.getLong("ms_left") / 1000L);
                o.expired = rs.getBoolean("expired");
                o.restored = rs.getTimestamp("stock_restored_at") != null;
                return o;
            }
        }
    }

    /**
     * UC-10 records a payment-related order transition and notifies the customer in the same
     * transaction.
     */
    private void history(Connection c, LockedOrder o, String next,
            boolean customer, String reason) throws SQLException {
        update(c, "INSERT INTO dbo.ORDER_STATUS_HISTORY "
                + "(order_id, status, old_status, actor_type, changed_by_account_id, reason) "
                + "VALUES (?, ?, ?, ?, ?, ?)",
                o.id, next, o.status, customer ? "CUSTOMER" : "SYSTEM",
                customer ? o.owner : null, reason);

        if (!NotificationDAO.createOrderStatusNotification(c, o.id, next)) {
            throw new SQLException("Không tạo được thông báo đơn hàng.");
        }
    }

    /**
     * UC-10 closes only outstanding payment attempts and preserves previously recorded results.
     */
    private void closePending(Connection c, int orderId, String status)
            throws SQLException {
        update(c, "UPDATE dbo.PAYMENT_TRANSACTION SET status = ?, "
                + "completed_at = SYSUTCDATETIME() "
                + "WHERE order_id = ? AND status = 'PENDING'", status, orderId);
    }

    /**
     * UC-10 (FR-06, BR-15): Wait for unresolved attempts before expiring an order.
     * A charge already allocated to an exception refund does not pay for the order.
     */
    private boolean canExpire(Connection c, LockedOrder o) throws SQLException {
        if (!o.waiting() || !o.expired || !"VNPAY".equals(o.method)) {
            return false;
        }

        String sql = "SELECT TOP 1 1 "
                + "FROM dbo.PAYMENT_TRANSACTION pt WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE pt.order_id = ? "
                + "AND (pt.status = 'SUCCESS' OR (pt.pay_url IS NOT NULL AND pt.status <> 'FAILED')) "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.REFUND f "
                + "WHERE f.transaction_id = pt.transaction_id AND f.order_id = pt.order_id "
                + "AND f.refund_reason = 'PAYMENT_EXCEPTION' AND f.refund_amount = pt.amount)";

        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, o.id);
            try (ResultSet rs = ps.executeQuery()) {
                return !rs.next();
            }
        }
    }

    /**
     * UC-10 (FR-06) and UC-08.4 (BR-17): Close an unpaid order without changing stock.
     * Only a customer cancellation counts toward the ordering restriction.
     */
    private void cancel(Connection c, LockedOrder o, boolean customer)
            throws SQLException {
        if (!o.waiting()) {
            throw new IllegalArgumentException("Đơn không còn chờ thanh toán.");
        }
        if (!customer && !canExpire(c, o)) {
            return;
        }

        String next = customer ? "CANCELLED" : "EXPIRED";
        int changed = update(c, "UPDATE dbo.[ORDER] SET order_status = ?, "
                + "payment_status = ?, payment_expires_at = NULL, "
                + "cancellation_source = ?, cancelled_at = CASE WHEN ? = 1 "
                + "THEN NULL ELSE SYSUTCDATETIME() END "
                + "WHERE order_id = ? AND order_status = 'PENDING_PAYMENT' "
                + "AND payment_status <> 'PAID' AND stock_restored_at IS NULL",
                next, next, customer ? null : "SYSTEM", customer ? 1 : 0, o.id);

        if (changed != 1) {
            throw new SQLException("Trạng thái đơn đã thay đổi.");
        }

        closePending(c, o.id, next);
        // recordCancellation sets the customer source and timestamp exactly once.
        if (customer) {
            new OrderPolicyDAO().recordCancellation(c, o.owner, o.id);
        }
        history(c, o, next, customer, customer
                ? "Khách hàng hủy đơn chờ thanh toán"
                : "Hết hạn thanh toán online");
    }

    /**
     * UC-10: Start or resume VNPay for both checkout and retry. Never send a
     * new URL to the browser before it has been saved.
     */
    public String getOrCreatePaymentUrl(int accountId, int orderId, String clientIp)
            throws SQLException {
        Attempt attempt = begin(accountId, orderId);
        if (attempt.url != null) {
            return attempt.url;
        }

        String url = PaymentGateway.create(attempt.method, attempt.ref,
                attempt.amount, attempt.seconds, clientIp);
        saveUrl(attempt.ref, url);
        return url;
    }

    /**
     * BR-14: Reuse an active payment URL or start a new attempt using
     * only the time remaining on the original order.
     */
    public Attempt begin(int userId, int orderId) throws SQLException {
        requirePaymentEnabled();
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try {
                LockedOrder o = lock(c, orderId, userId);
                if (!o.waiting() || !"VNPAY".equals(o.method)) {
                    throw new IllegalArgumentException("Đơn không còn chờ VNPay.");
                }
                if (o.expired || o.seconds <= 0) {
                    throw new IllegalArgumentException(
                            "Đã hết thời gian thanh toán. Hãy kiểm tra trạng thái đơn.");
                }

                PaymentGateway.requireConfigured(o.method);
                BigDecimal amount = PaymentGateway.roundVnd(o.amount);
                if (amount.signum() <= 0) {
                    throw new IllegalArgumentException("Số tiền không hợp lệ.");
                }

                Attempt attempt = findPending(c, o, amount);
                if (attempt == null) {
                    String ref = "OECS" + orderId
                            + UUID.randomUUID().toString().replace("-", "");
                    update(c, "INSERT INTO dbo.PAYMENT_TRANSACTION "
                            + "(order_id, payment_method, amount, transaction_code) "
                            + "VALUES (?, ?, ?, ?)", orderId, o.method, amount, ref);
                    attempt = new Attempt(ref, o.method, null, amount, o.seconds);
                }
                c.commit();
                return attempt;
            } catch (SQLException | RuntimeException ex) {
                rollback(c, ex);
                throw ex;
            }
        }
    }

    /**
     * UC-10 (BR-14) reuses the stored payment URL or waits for a concurrent request to finish
     * creating it. Only abandoned attempts without a URL can be replaced.
     */
    private Attempt findPending(Connection c, LockedOrder o, BigDecimal amount)
            throws SQLException {
        String sql = "SELECT transaction_code, payment_method, amount, pay_url, status, "
                + "DATEDIFF_BIG(SECOND, created_at, SYSDATETIME()) AS age "
                + "FROM dbo.PAYMENT_TRANSACTION WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE order_id = ? AND status IN ('PENDING', 'SUCCESS') "
                + "ORDER BY transaction_id DESC";

        Attempt active = null;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, o.id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if ("SUCCESS".equals(rs.getString("status"))
                            || !o.method.equals(rs.getString("payment_method"))
                            || amount.compareTo(rs.getBigDecimal("amount")) != 0
                            || (active != null && rs.getString("pay_url") != null)) {
                        throw new IllegalArgumentException("Đơn cần đối soát giao dịch.");
                    }
                    String url = rs.getString("pay_url");
                    if (url != null) {
                        active = new Attempt(rs.getString("transaction_code"),
                                o.method, url, amount, o.seconds);
                    } else if (rs.getLong("age") < URL_WAIT_SECONDS) {
                        throw new IllegalArgumentException("Đang tạo liên kết. Hãy thử lại sau.");
                    }
                }
            }
        }

        // Replace only abandoned attempts that never received a URL.
        update(c, "UPDATE dbo.PAYMENT_TRANSACTION SET status = 'EXPIRED', "
                + "completed_at = SYSUTCDATETIME() WHERE order_id = ? "
                + "AND status = 'PENDING' AND pay_url IS NULL "
                + "AND DATEDIFF_BIG(SECOND, created_at, SYSDATETIME()) >= ?",
                o.id, URL_WAIT_SECONDS);
        return active;
    }

    /**
     * UC-10 (BR-14) saves the URL once while both the order and attempt are still pending and the
     * original deadline has not passed.
     */
    public void saveUrl(String ref, String url) throws SQLException {
        requirePaymentEnabled();
        if (ref == null || ref.isBlank() || url == null || url.isBlank()
                || url.length() > 2048) {
            throw new IllegalArgumentException("Liên kết thanh toán không hợp lệ.");
        }

        String sql = "UPDATE pt SET pay_url = ? "
                + "FROM dbo.PAYMENT_TRANSACTION pt, dbo.[ORDER] o "
                + "WHERE pt.order_id = o.order_id "
                + "AND pt.transaction_code = ? AND pt.pay_url IS NULL "
                + "AND pt.status = 'PENDING' AND o.order_status = 'PENDING_PAYMENT' "
                + "AND o.payment_status <> 'PAID' AND o.payment_method = pt.payment_method "
                + "AND o.payment_expires_at > SYSUTCDATETIME()";

        try (Connection c = open()) {
            if (update(c, sql, url, ref) != 1) {
                throw new SQLException("Giao dịch không còn khả dụng.");
            }
        }
    }

    /**
     * UC-10 (BR-14, BR-16): Close pending attempts on cancellation or a timely switch
     * to COD. Neither operation changes physical stock before confirmation.
     */
    public void changeOrCancel(int userId, int orderId, boolean toCod)
            throws SQLException {
        requirePaymentEnabled();
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try {
                LockedOrder o = lock(c, orderId, userId);
                if ((toCod && "COD".equals(o.method)
                        && "PENDING_CONFIRMATION".equals(o.status))
                        || (!toCod && "CANCELLED".equals(o.status))) {
                    c.commit();
                    return;
                }
                if (!o.waiting()) {
                    throw new IllegalArgumentException("Đơn không còn chờ thanh toán.");
                }

                if (o.expired && canExpire(c, o)) {
                    cancel(c, o, false);
                } else if (toCod) {
                    int changed = update(c, "UPDATE dbo.[ORDER] SET payment_method = 'COD', "
                            + "order_status = 'PENDING_CONFIRMATION', payment_status = 'UNPAID', "
                            + "payment_expires_at = NULL WHERE order_id = ? "
                            + "AND payment_expires_at > SYSUTCDATETIME()", orderId);
                    if (changed != 1) {
                        throw new IllegalArgumentException("Đã hết thời gian đổi sang COD.");
                    }
                    closePending(c, orderId, "CANCELLED");
                    history(c, o, "PENDING_CONFIRMATION", true, "Khách chuyển sang COD");
                } else {
                    cancel(c, o, true);
                }
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                rollback(c, ex);
                throw ex;
            }
        }
    }

    /**
     * UC-10 (FR-05) processes a signed IPN. A non-success notification requires a QueryDR check
     * before an attempt can be marked as failed.
     */
    public String settle(String method, String ref, BigDecimal amount,
            String providerId, String code, boolean success, String payDate) throws SQLException {
        requirePaymentEnabled();
        if (!"VNPAY".equals(method) || ref == null || ref.isBlank()) {
            return "01";
        }
        if (amount == null || amount.signum() <= 0) {
            return "04";
        }
        if (success) {
            if (!"00".equals(code)) {
                return "99";
            }
            return applyResult(ref, amount, providerId, code, true, payDate);
        }

        String sql = "SELECT amount, pay_url, status FROM dbo.PAYMENT_TRANSACTION "
                + "WHERE transaction_code = ? AND payment_method = 'VNPAY'";
        String url;
        try (Connection c = open(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, ref);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "01";
                }
                if (amount.compareTo(rs.getBigDecimal("amount")) != 0) {
                    return "04";
                }
                if (!"PENDING".equals(rs.getString("status"))) {
                    return "02";
                }
                url = rs.getString("pay_url");
            }
        }
        return inquire(new Attempt(ref, method, url, amount, 0));
    }

    /**
     * UC-10 (FR-05, FR-06) applies a verified QueryDR result and leaves an uncertain attempt pending for
     * a later check.
     */
    private String inquire(Attempt a) throws SQLException {
        Map<String, String> result;
        try {
            result = PaymentGateway.queryTransaction(a.ref, a.amount, a.url);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new SQLException("Đã dừng đối soát VNPay.", ex);
        }

        if ("PAID".equals(result.get("status"))) {
            return applyResult(a.ref, a.amount, result.get("transactionNo"), "00", true,
                    result.get("payDate"));
        }
        if ("FAILED".equals(result.get("status"))) {
            // The QueryDR response code is not the original IPN failure code.
            return applyResult(a.ref, a.amount, null, null, false, null);
        }
        return "99";
    }

    /**
     * UC-10 (BR-14, BR-15, FR-05): Settle a verified transaction once under lock.
     * Compare the signed capture time with the original deadline, even on a delayed IPN.
     * Route late charges and charges on closed orders to manual refund review.
     */
    private String applyResult(String ref, BigDecimal amount, String providerId,
            String code, boolean paid, String payDate) throws SQLException {
        if (paid && (providerId == null || !providerId.matches("[0-9]{1,15}")
                || providerId.matches("0+"))) {
            return "99";
        }

        try (Connection c = open()) {
            c.setAutoCommit(false);
            try {
                int orderId;
                String sql = "SELECT order_id FROM dbo.PAYMENT_TRANSACTION "
                        + "WHERE transaction_code = ? AND payment_method = 'VNPAY'";
                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setString(1, ref);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            c.rollback();
                            return "01";
                        }
                        orderId = rs.getInt(1);
                    }
                }

                LockedOrder o = lock(c, orderId, null);
                long id;
                String status;
                BigDecimal expected;
                sql = "SELECT transaction_id, status, amount FROM dbo.PAYMENT_TRANSACTION "
                        + "WITH (UPDLOCK, HOLDLOCK) WHERE transaction_code = ? "
                        + "AND order_id = ? AND payment_method = 'VNPAY'";
                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setString(1, ref);
                    ps.setInt(2, orderId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Không tìm thấy giao dịch.");
                        }
                        id = rs.getLong("transaction_id");
                        status = rs.getString("status");
                        expected = rs.getBigDecimal("amount");
                    }
                }

                if (expected.compareTo(amount) != 0
                        || PaymentGateway.roundVnd(o.amount).compareTo(amount) != 0) {
                    c.rollback();
                    return "04";
                }
                if ("SUCCESS".equals(status) || (!paid && !"PENDING".equals(status))) {
                    c.commit();
                    return "02";
                }

                if (!paid) {
                    update(c, "UPDATE dbo.PAYMENT_TRANSACTION SET status = 'FAILED', "
                            + "provider_response_code = ?, completed_at = SYSUTCDATETIME() "
                            + "WHERE transaction_id = ? AND status = 'PENDING'", code, id);
                } else {
                    boolean pending = o.waiting() && "VNPAY".equals(o.method) && "PENDING".equals(status);
                    Instant paidAt = PaymentGateway.paymentTime(payDate);
                    if (pending && (paidAt == null || o.deadline == null)) {
                        c.rollback();
                        return "99";
                    }

                    update(c, "UPDATE dbo.PAYMENT_TRANSACTION SET status = 'SUCCESS', "
                            + "provider_transaction_id = ?, provider_response_code = ?, "
                            + "completed_at = SYSUTCDATETIME() WHERE transaction_id = ?",
                            providerId, code, id);

                    if (pending && paidAt.isBefore(o.deadline)) {
                        update(c, "UPDATE dbo.[ORDER] SET payment_status = 'PAID', "
                                + "order_status = 'PENDING_CONFIRMATION', "
                                + "payment_expires_at = NULL WHERE order_id = ?", orderId);
                        closePending(c, orderId, "CANCELLED");
                        history(c, o, "PENDING_CONFIRMATION", false, "VNPay đã xác nhận thu tiền");
                    } else {
                        RefundDAO.createPaymentExceptionRefund(c, orderId, id, expected);
                        if (pending && o.expired) {
                            cancel(c, o, false);
                        }

                        update(c, "INSERT INTO dbo.AUDIT_LOG "
                                + "(action, entity_type, entity_id, description) "
                                + "VALUES ('PAYMENT_REVIEW', 'PAYMENT_TRANSACTION', ?, "
                                + "N'Đã thu tiền nhưng không thể xác nhận đơn. "
                                + "Cần đối soát và kiểm tra hoàn tiền.')", id);
                    }
                }

                c.commit();
                return "00";
            } catch (SQLException | RuntimeException ex) {
                rollback(c, ex);
                throw ex;
            }
        }
    }

    /**
     * UC-10 (FR-06): Recheck the overdue order under lock. Keep it pending while
     * a payment attempt still needs verification.
     */
    public void expireOrder(int userId, int orderId) throws SQLException {
        if (!PAYMENT_ENABLED) {
            return;
        }
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try {
                LockedOrder o = lock(c, orderId, userId);
                if (o.waiting() && o.expired) {
                    cancel(c, o, false);
                }
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                rollback(c, ex);
                throw ex;
            }
        }
    }

    /**
     * UC-10 (FR-06) selects unresolved VNPay attempts with saved URLs for an overdue order before
     * the expiry decision.
     */
    private List<Attempt> pendingQueries(int orderId) throws SQLException {
        List<Attempt> list = new ArrayList<>();
        String sql = "SELECT pt.transaction_code, pt.amount, pt.pay_url "
                + "FROM dbo.PAYMENT_TRANSACTION pt, dbo.[ORDER] o "
                + "WHERE pt.order_id = o.order_id "
                + "AND pt.order_id = ? "
                + "AND o.order_status = 'PENDING_PAYMENT' AND o.payment_status <> 'PAID' "
                + "AND o.payment_expires_at <= SYSUTCDATETIME() "
                + "AND pt.status = 'PENDING' AND pt.payment_method = 'VNPAY' "
                + "AND pt.pay_url IS NOT NULL";
        try (Connection c = open(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Attempt(rs.getString("transaction_code"), "VNPAY",
                            rs.getString("pay_url"), rs.getBigDecimal("amount"), 0));
                }
            }
        }
        return list;
    }

    /**
     * UC-10 (FR-06): Query VNPay outside SQL transactions and then lock the order
     * to expire confirmed unpaid orders exactly once.
     */
    public void expireBatch() throws SQLException {
        if (!PAYMENT_ENABLED) {
            return;
        }

        List<int[]> orders = new ArrayList<>();
        String sql = "SELECT TOP 200 o.order_id, cu.account_id "
                + "FROM dbo.[ORDER] o, dbo.CUSTOMER cu "
                + "WHERE o.customer_id = cu.customer_id "
                + "AND o.order_status = 'PENDING_PAYMENT' AND o.payment_method = 'VNPAY' "
                + "AND o.payment_status <> 'PAID' AND o.stock_restored_at IS NULL "
                + "AND o.payment_expires_at <= SYSUTCDATETIME() "
                + "ORDER BY CASE WHEN o.order_id > ? THEN 0 ELSE 1 END, o.order_id";

        try (Connection c = open(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, scanAfter);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    orders.add(new int[]{rs.getInt("order_id"), rs.getInt("account_id")});
                }
            }
        }

        SQLException errors = null;
        for (int[] row : orders) {
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            scanAfter = row[0];
            try {
                for (Attempt a : pendingQueries(row[0])) {
                    inquire(a);
                }
                expireOrder(row[1], row[0]);
            } catch (SQLException | RuntimeException ex) {
                if (Thread.currentThread().isInterrupted()) {
                    return;
                }
                if (errors == null) {
                    errors = new SQLException("Có đơn chưa xử lý được khi quét hết hạn.");
                }
                errors.addSuppressed(ex);
            }
        }
        if (errors != null) {
            throw errors;
        }
    }
}
