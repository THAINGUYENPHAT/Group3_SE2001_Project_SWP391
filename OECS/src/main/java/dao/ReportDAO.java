package dao;

import db.DBContext;
import model.SalesReport;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

public class ReportDAO extends DBContext {

    private static final String SOLD_ORDER
            = "o.order_status = 'COMPLETED' "
            + "AND o.payment_status = 'PAID' ";

    // 1. TẢI TOÀN BỘ BÁO CÁO
    public SalesReport loadFullReport(
            LocalDate start, LocalDate end) {

        if (start == null || end == null
                || start.isAfter(end)) {

            throw new IllegalArgumentException(
                    "Khoảng ngày không hợp lệ.");
        }

        LocalDate endExclusive = end.plusDays(1);

        SalesReport report = new SalesReport();

        try (Connection conn = getConnection()) {

            if (conn == null || conn.isClosed()) {

                throw new SQLException(
                        "Không kết nối được SQL Server.");
            }

            conn.setTransactionIsolation(
                    Connection.TRANSACTION_SERIALIZABLE);

            conn.setAutoCommit(false);

            try {

                loadOrderStatistics(
                        conn, start, endExclusive, report);

                loadRevenueByDate(
                        conn, start, endExclusive, report);

                loadProductStatistics(
                        conn, start, endExclusive, report);

                loadInventory(conn, report);

                loadPayments(
                        conn, start, endExclusive, report);

                conn.commit();

                return report;

            } catch (SQLException | RuntimeException ex) {

                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    ex.addSuppressed(rollbackError);
                }

                throw ex;
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể tải báo cáo.", ex);
        }
    }

    // 2. THỐNG KÊ ĐƠN HÀNG
    private void loadOrderStatistics(
            Connection conn,
            LocalDate start,
            LocalDate endExclusive,
            SalesReport report)
            throws SQLException {

        String sql = "SELECT o.order_status, "
                + "COUNT(*) AS total "
                + "FROM dbo.[ORDER] o "
                + "WHERE o.created_at >= ? "
                + "AND o.created_at < ? "
                + "GROUP BY o.order_status "
                + "ORDER BY total DESC, o.order_status";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            setDateRange(ps, start, endExclusive);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    String status
                            = rs.getString("order_status");

                    int total = rs.getInt("total");

                    report.addStatus(new Object[]{
                        status, total
                    });

                    report.setTotalOrders(
                            report.getTotalOrders() + total);

                    if ("COMPLETED".equals(status)) {
                        report.setCompletedOrders(total);
                    }
                }
            }
        }
    }

    // 3. DOANH THU THEO NGÀY
    private void loadRevenueByDate(
            Connection conn,
            LocalDate start,
            LocalDate endExclusive,
            SalesReport report)
            throws SQLException {

        String sql = "SELECT "
                + "CAST(o.created_at AS DATE) AS sale_date, "
                + "SUM(o.total_amount "
                + "- COALESCE(refunds.refunded_amount, 0)) "
                + "AS revenue, "
                + "COUNT(*) AS order_count "
                + "FROM dbo.[ORDER] o "
                + "OUTER APPLY ( "
                + "SELECT CAST(COALESCE(SUM(f.refund_amount), 0) "
                + "AS DECIMAL(18,2)) AS refunded_amount "
                + "FROM dbo.REFUND f "
                + "JOIN dbo.RETURN_REQUEST_PRODUCT rp "
                + "ON rp.request_product_id = f.request_product_id "
                + "JOIN dbo.RETURN_REQUEST r "
                + "ON r.request_id = rp.request_id "
                + "WHERE r.order_id = o.order_id "
                + "AND f.refund_status = 'SUCCESS' "
                + ") refunds "
                + "WHERE o.created_at >= ? "
                + "AND o.created_at < ? "
                + "AND " + SOLD_ORDER
                + "GROUP BY CAST(o.created_at AS DATE) "
                + "ORDER BY sale_date";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            setDateRange(ps, start, endExclusive);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    BigDecimal revenue
                            = rs.getBigDecimal("revenue");

                    int count = rs.getInt("order_count");

                    report.addRevenueRow(new Object[]{
                        rs.getDate("sale_date"),
                        revenue,
                        count
                    });

                    report.setRevenue(
                            report.getRevenue().add(revenue));

                    report.setRevenueOrders(
                            report.getRevenueOrders() + count);
                }
            }
        }
    }

    private void loadProductStatistics(
            Connection conn,
            LocalDate start,
            LocalDate endExclusive,
            SalesReport report)
            throws SQLException {

        String sql = "SELECT p.product_name, "
                + "SUM(CAST(op.quantity AS BIGINT) "
                + "- COALESCE(returns.returned_quantity, 0)) "
                + "AS sold "
                + "FROM dbo.ORDER_PRODUCT op "
                + "JOIN dbo.[ORDER] o "
                + "ON o.order_id = op.order_id "
                + "JOIN dbo.PRODUCT_SKU s "
                + "ON s.sku_id = op.sku_id "
                + "JOIN dbo.PRODUCT_VARIANT v "
                + "ON v.variant_id = s.variant_id "
                + "JOIN dbo.PRODUCT p "
                + "ON p.product_id = v.product_id "
                + "OUTER APPLY ( "
                + "SELECT SUM(CAST(rp.quantity AS BIGINT)) "
                + "AS returned_quantity "
                + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                + "JOIN dbo.RETURN_REQUEST r "
                + "ON r.request_id = rp.request_id "
                + "JOIN dbo.REFUND f "
                + "ON f.request_product_id = rp.request_product_id "
                + "WHERE r.order_id = op.order_id "
                + "AND rp.sku_id = op.sku_id "
                + "AND f.refund_status = 'SUCCESS' "
                + ") returns "
                + "WHERE o.created_at >= ? "
                + "AND o.created_at < ? "
                + "AND " + SOLD_ORDER
                + "GROUP BY p.product_id, p.product_name "
                + "HAVING SUM(CAST(op.quantity AS BIGINT) "
                + "- COALESCE(returns.returned_quantity, 0)) > 0 "
                + "ORDER BY sold DESC, p.product_id";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            setDateRange(ps, start, endExclusive);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    int sold = Math.toIntExact(
                            rs.getLong("sold")
                    );

                    report.setProductsSold(
                            Math.addExact(
                                    report.getProductsSold(),
                                    sold
                            )
                    );

                    if (sold > 0
                            && report.getTopProducts().size() < 5) {

                        report.addTopProduct(new Object[]{
                            rs.getString("product_name"),
                            sold
                        });
                    }
                }
            }
        }
    }

    // 5. THỐNG KÊ TỒN KHO HIỆN TẠI
    // Mỗi dòng tương ứng một Variant.
    private void loadInventory(
            Connection conn,
            SalesReport report)
            throws SQLException {

        String sql = "SELECT "
                + "v.variant_id, p.product_name, "
                + "v.stock_quantity, v.reserved_quantity, "
                + "v.stock_quantity - v.reserved_quantity "
                + "AS available "
                + "FROM dbo.PRODUCT_VARIANT v "
                + "JOIN dbo.PRODUCT p "
                + "ON p.product_id = v.product_id "
                + "ORDER BY p.product_name, v.variant_id";

        try (PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                report.addInventoryRow(new Object[]{
                    "VAR-" + rs.getInt("variant_id"),
                    rs.getString("product_name"),
                    rs.getInt("stock_quantity"),
                    rs.getInt("reserved_quantity"),
                    rs.getInt("available")
                });
            }
        }
    }

    // 6. THỐNG KÊ THANH TOÁN
    private void loadPayments(
            Connection conn,
            LocalDate start,
            LocalDate endExclusive,
            SalesReport report)
            throws SQLException {

        String sql = "SELECT o.payment_method, "
                + "o.payment_status, COUNT(*) AS total, "
                + "SUM(o.total_amount) AS order_value "
                + "FROM dbo.[ORDER] o "
                + "WHERE o.created_at >= ? "
                + "AND o.created_at < ? "
                + "GROUP BY o.payment_method, o.payment_status "
                + "ORDER BY o.payment_method, o.payment_status";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            setDateRange(ps, start, endExclusive);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    report.addPaymentRow(new Object[]{
                        rs.getString("payment_method"),
                        rs.getString("payment_status"),
                        rs.getInt("total"),
                        rs.getBigDecimal("order_value")
                    });
                }
            }
        }
    }

    // 7. GÁN KHOẢNG NGÀY
    private void setDateRange(
            PreparedStatement ps,
            LocalDate start,
            LocalDate endExclusive)
            throws SQLException {

        ps.setDate(1, Date.valueOf(start));
        ps.setDate(2, Date.valueOf(endExclusive));
        ps.setQueryTimeout(30);
    }
}
