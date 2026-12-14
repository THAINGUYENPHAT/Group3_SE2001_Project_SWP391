package dao;

import db.DBContext;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Read-only reconciliation from existing tables. No refund completion is inferred. */
public class RefundDAO extends DBContext {
    public static final int PAGE_SIZE = 20;
    private static final String BASE = " FROM dbo.[ORDER] o "
            + "OUTER APPLY (SELECT COALESCE(SUM(t.amount), 0) AS collected, COUNT_BIG(*) AS payment_count "
            + "FROM dbo.PAYMENT_TRANSACTION t WHERE t.order_id = o.order_id "
            + "AND t.status = 'SUCCESS' AND t.amount > 0) payment "
            + "OUTER APPLY (SELECT COUNT_BIG(*) AS approved_count FROM dbo.RETURN_REQUEST r "
            + "WHERE r.order_id = o.order_id AND r.request_status = 'APPROVED') returned ";
    private static final String CLOSED = "(payment.collected > 0 AND o.order_status IN ('CANCELLED', 'EXPIRED'))";
    private static final String RETURNED = "(returned.approved_count > 0)";
    private static final String COD = "(payment.collected > 0 AND o.payment_method = 'COD')";
    private static final String EXCESS = "(payment.collected > o.total_amount)";
    private static final String CANDIDATE = "(" + CLOSED + " OR " + RETURNED + " OR " + COD + " OR " + EXCESS + ")";
    private static final String SELECT = "SELECT o.order_id, o.recipient_name, o.recipient_phone, "
            + "o.total_amount, o.payment_method, o.payment_status, o.order_status, o.created_at, "
            + "payment.collected, payment.payment_count, returned.approved_count, "
            + "CASE WHEN " + CLOSED + " THEN 1 ELSE 0 END AS closed_case, "
            + "CASE WHEN " + COD + " THEN 1 ELSE 0 END AS cod_case, "
            + "CASE WHEN " + EXCESS + " THEN 1 ELSE 0 END AS excess_case ";

    public static String normalizeReason(String reason) {
        return "CLOSED".equals(reason) || "RETURN".equals(reason)
                || "COD".equals(reason) || "EXCESS".equals(reason) ? reason : "ALL";
    }

    private static String condition(String reason) {
        switch (normalizeReason(reason)) {
            case "CLOSED": return CLOSED;
            case "RETURN": return RETURNED;
            case "COD": return COD;
            case "EXCESS": return EXCESS;
            default: return CANDIDATE;
        }
    }

    public Map<String, Object> getSummary() {
        String sql = "SELECT COUNT_BIG(*) AS total, "
                + "COUNT_BIG(CASE WHEN " + CLOSED + " THEN 1 END) AS closed_count, "
                + "COUNT_BIG(CASE WHEN " + RETURNED + " THEN 1 END) AS return_count, "
                + "COUNT_BIG(CASE WHEN " + COD + " THEN 1 END) AS cod_count, "
                + "COUNT_BIG(CASE WHEN " + EXCESS + " THEN 1 END) AS excess_count "
                + BASE + " WHERE " + CANDIDATE;
        try (Connection connection = open(); PreparedStatement ps = prepare(connection, sql);
                ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) throw new SQLException("Không đọc được thống kê đối soát.");
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("total", rs.getLong("total"));
            summary.put("closed", rs.getLong("closed_count"));
            summary.put("returns", rs.getLong("return_count"));
            summary.put("cod", rs.getLong("cod_count"));
            summary.put("excess", rs.getLong("excess_count"));
            return summary;
        } catch (SQLException ex) {
            throw new IllegalStateException("Không tải được thống kê đối soát hoàn tiền.", ex);
        }
    }

    public Map<String, Object> getCases(String keyword, String reason, int requestedPage) {
        String search = keyword == null ? "" : keyword.trim();
        if (search.length() > 100) search = search.substring(0, 100);
        String where = " WHERE " + condition(reason)
                + " AND (CONVERT(NVARCHAR(20), o.order_id) LIKE ? OR COALESCE(o.recipient_name, N'') LIKE ?) ";
        String pattern = "%" + search + "%";
        try (Connection connection = open()) {
            long total;
            try (PreparedStatement ps = prepare(connection, "SELECT COUNT_BIG(*) " + BASE + where, pattern, pattern);
                    ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Không đếm được hồ sơ đối soát.");
                total = rs.getLong(1);
            }
            long pages = Math.max(1L, (total + PAGE_SIZE - 1) / PAGE_SIZE);
            int page = (int) Math.min(pages, Math.max(1, Math.min(100000, requestedPage)));
            List<Map<String, Object>> cases = new ArrayList<>();
            String sql = SELECT + BASE + where + " ORDER BY o.created_at DESC, o.order_id DESC "
                    + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
            try (PreparedStatement ps = prepare(connection, sql, pattern, pattern, (page - 1) * PAGE_SIZE, PAGE_SIZE);
                    ResultSet rs = ps.executeQuery()) {
                while (rs.next()) cases.add(mapCase(rs));
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("refundCases", cases);
            result.put("totalCases", total);
            result.put("totalPages", pages);
            result.put("currentPage", page);
            return result;
        } catch (SQLException ex) {
            throw new IllegalStateException("Không tải được danh sách đối soát hoàn tiền.", ex);
        }
    }

    public Map<String, Object> getCase(int orderId) {
        try (Connection connection = open();
                PreparedStatement ps = prepare(connection, SELECT + BASE + " WHERE " + CANDIDATE + " AND o.order_id = ?", orderId);
                ResultSet rs = ps.executeQuery()) {
            return rs.next() ? mapCase(rs) : null;
        } catch (SQLException ex) {
            throw new IllegalStateException("Không tải được hồ sơ đối soát.", ex);
        }
    }

    public List<Map<String, Object>> getPayments(int orderId) {
        String sql = "SELECT TOP (50) transaction_id, payment_method, amount, transaction_code, "
                + "provider_transaction_id, status, created_at, completed_at "
                + "FROM dbo.PAYMENT_TRANSACTION WHERE order_id = ? ORDER BY created_at DESC, transaction_id DESC";
        try (Connection connection = open(); PreparedStatement ps = prepare(connection, sql, orderId);
                ResultSet rs = ps.executeQuery()) {
            List<Map<String, Object>> rows = new ArrayList<>();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getLong("transaction_id"));
                row.put("method", rs.getString("payment_method"));
                row.put("amount", rs.getBigDecimal("amount"));
                row.put("code", rs.getString("transaction_code"));
                row.put("providerCode", rs.getString("provider_transaction_id"));
                row.put("status", rs.getString("status"));
                row.put("createdAt", rs.getTimestamp("created_at"));
                row.put("completedAt", rs.getTimestamp("completed_at"));
                rows.add(row);
            }
            return rows;
        } catch (SQLException ex) {
            throw new IllegalStateException("Không tải được giao dịch thanh toán.", ex);
        }
    }

    public List<Map<String, Object>> getApprovedReturns(int orderId) {
        String sql = "SELECT request_id, reason, created_at, reviewed_at FROM dbo.RETURN_REQUEST "
                + "WHERE order_id = ? AND request_status = 'APPROVED' ORDER BY created_at DESC, request_id DESC";
        try (Connection connection = open(); PreparedStatement ps = prepare(connection, sql, orderId);
                ResultSet rs = ps.executeQuery()) {
            List<Map<String, Object>> rows = new ArrayList<>();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getInt("request_id"));
                row.put("reason", rs.getString("reason"));
                row.put("createdAt", rs.getTimestamp("created_at"));
                row.put("reviewedAt", rs.getTimestamp("reviewed_at"));
                rows.add(row);
            }
            return rows;
        } catch (SQLException ex) {
            throw new IllegalStateException("Không tải được yêu cầu trả hàng đã duyệt.", ex);
        }
    }

    private Map<String, Object> mapCase(ResultSet rs) throws SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("orderId", rs.getInt("order_id"));
        row.put("customerName", rs.getString("recipient_name"));
        row.put("phone", rs.getString("recipient_phone"));
        row.put("totalAmount", rs.getBigDecimal("total_amount"));
        row.put("paymentMethod", rs.getString("payment_method"));
        row.put("paymentStatus", rs.getString("payment_status"));
        row.put("orderStatus", rs.getString("order_status"));
        row.put("createdAt", rs.getTimestamp("created_at"));
        row.put("onlineCollected", rs.getBigDecimal("collected"));
        row.put("paymentCount", rs.getLong("payment_count"));
        row.put("approvedReturns", rs.getLong("approved_count"));
        row.put("closed", rs.getBoolean("closed_case"));
        row.put("cod", rs.getBoolean("cod_case"));
        row.put("excess", rs.getBoolean("excess_case"));
        return row;
    }

    private Connection open() throws SQLException {
        Connection connection = getConnection();
        if (connection == null || connection.isClosed()) throw new SQLException("Không kết nối được SQL Server.");
        return connection;
    }

    private PreparedStatement prepare(Connection connection, String sql, Object... args) throws SQLException {
        PreparedStatement ps = connection.prepareStatement(sql);
        ps.setQueryTimeout(30);
        for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
        return ps;
    }
}
