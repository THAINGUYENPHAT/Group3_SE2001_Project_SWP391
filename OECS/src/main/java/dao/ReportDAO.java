package dao;

import db.DBContext;
import model.SalesReport;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

public class ReportDAO extends DBContext {

    public SalesReport loadRevenueReport(LocalDate start, LocalDate end) {
        service.ReportService.validateDateRange(start, end);
        try (Connection connection = getConnection()) {
            if (connection == null || connection.isClosed()) {
                throw new SQLException("Không kết nối được SQL Server.");
            }
            return loadRevenue(connection, start, end.plusDays(1));
        } catch (SQLException ex) {
            throw new IllegalStateException("Không thể tải báo cáo doanh thu.", ex);
        }
    }

    // Dùng chung số liệu doanh thu cho Report và Admin Dashboard.
    static SalesReport loadRevenue(Connection connection, LocalDate start, LocalDate endExclusive)
            throws SQLException {
        // delivered_at lưu giờ máy chủ Việt Nam; REFUND.processed_at lưu UTC.
        // Hai luồng phát sinh độc lập để tiền hoàn không bị trừ ngược vào kỳ giao đơn.
        String sql = "SELECT event_date, SUM(gross_revenue) AS gross_revenue, "
                + "SUM(refund_amount) AS refund_amount, SUM(order_count) AS order_count "
                + "FROM ("
                + "SELECT CAST(o.delivered_at AS DATE) AS event_date, "
                + "SUM(o.total_amount) AS gross_revenue, "
                + "CAST(0 AS DECIMAL(38,2)) AS refund_amount, COUNT_BIG(*) AS order_count "
                + "FROM dbo.[ORDER] o "
                + "WHERE o.order_status = 'COMPLETED' AND o.payment_status = 'PAID' "
                + "AND o.delivered_at >= ? AND o.delivered_at < ? "
                + "GROUP BY CAST(o.delivered_at AS DATE) "
                + "UNION ALL "
                + "SELECT CAST(DATEADD(HOUR, 7, f.processed_at) AS DATE), "
                + "CAST(0 AS DECIMAL(38,2)), SUM(f.refund_amount), CAST(0 AS BIGINT) "
                + "FROM dbo.REFUND f WHERE f.refund_status = 'SUCCESS' AND f.refund_reason = 'RETURN' "
                + "AND EXISTS (SELECT 1 FROM dbo.[ORDER] o WHERE o.order_id=f.order_id " +
                "AND o.order_status='COMPLETED' AND o.payment_status='PAID') " +
                "AND DATEADD(HOUR, 7, f.processed_at) >= ? "
                + "AND DATEADD(HOUR, 7, f.processed_at) < ? "
                + "GROUP BY CAST(DATEADD(HOUR, 7, f.processed_at) AS DATE)"
                + ") events GROUP BY event_date ORDER BY event_date";

        SalesReport report = new SalesReport();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setDate(1, Date.valueOf(start));
            statement.setDate(2, Date.valueOf(endExclusive));
            statement.setDate(3, Date.valueOf(start));
            statement.setDate(4, Date.valueOf(endExclusive));
            statement.setQueryTimeout(30);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    report.addRevenueRow(rows.getDate("event_date"),
                            rows.getBigDecimal("gross_revenue"),
                            rows.getBigDecimal("refund_amount"), rows.getLong("order_count"));
                }
            }
        }
        return report;
    }
}
