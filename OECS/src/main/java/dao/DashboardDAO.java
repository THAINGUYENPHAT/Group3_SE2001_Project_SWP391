package dao;

import db.DBContext;
import model.OrderStatistics;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public class DashboardDAO extends DBContext {

    // 1. THỐNG KÊ ĐƠN HÀNG
    public OrderStatistics getOrderStatistics(
            LocalDate start,
            LocalDate end,
            boolean byMonth) {

        if (start == null || end == null
                || start.isAfter(end)) {

            throw new IllegalArgumentException(
                    "Khoảng ngày không hợp lệ.");
        }

        LocalDate endExclusive = end.plusDays(1);

        OrderStatistics statistics = new OrderStatistics();

        try (Connection conn = open()) {

            conn.setTransactionIsolation(
                    Connection.TRANSACTION_SERIALIZABLE);

            conn.setAutoCommit(false);

            try {

                loadOrderCounts(
                        conn, start, endExclusive, statistics);

                loadRevenue(
                        conn, start, endExclusive,
                        byMonth, statistics);

                loadTopProducts(
                        conn, start, endExclusive, statistics);

                conn.commit();

                return statistics;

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
                    "Không thể tải thống kê Dashboard.", ex);
        }
    }

    // 2. ĐẾM ĐƠN HÀNG
    private void loadOrderCounts(
            Connection conn,
            LocalDate start,
            LocalDate endExclusive,
            OrderStatistics statistics)
            throws SQLException {

        String sql = "SELECT COUNT(*) AS total_orders, "
                + "COUNT(CASE WHEN order_status = 'COMPLETED' "
                + "THEN 1 END) AS completed_orders, "
                + "COUNT(CASE WHEN order_status = 'CANCELLED' "
                + "THEN 1 END) AS cancelled_orders "
                + "FROM dbo.[ORDER] "
                + "WHERE created_at >= ? AND created_at < ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            setDateRange(ps, start, endExclusive);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    statistics.setTotalOrders(
                            rs.getInt("total_orders"));

                    statistics.setCompletedOrders(
                            rs.getInt("completed_orders"));

                    statistics.setCancelledOrders(
                            rs.getInt("cancelled_orders"));
                }
            }
        }
    }

    private void loadRevenue(
            Connection conn,
            LocalDate start,
            LocalDate endExclusive,
            boolean byMonth,
            OrderStatistics statistics)
            throws SQLException {

        String period = byMonth
                ? "CONVERT(CHAR(7), o.created_at, 126)"
                : "CAST(o.created_at AS DATE)";

        String sql = "SELECT " + period
                + " AS sale_period, "
                + "SUM(o.total_amount "
                + "- COALESCE(refunds.refunded_amount, 0)) "
                + "AS revenue "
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
                + "AND o.order_status = 'COMPLETED' "
                + "AND o.payment_status = 'PAID' "
                + "GROUP BY " + period
                + " ORDER BY sale_period";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            setDateRange(ps, start, endExclusive);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    BigDecimal revenue
                            = rs.getBigDecimal("revenue");

                    Object label = byMonth
                            ? rs.getString("sale_period")
                            : rs.getDate("sale_period");

                    statistics.addRevenueRow(new Object[]{
                        label, revenue
                    });

                    statistics.setRevenue(
                            statistics.getRevenue().add(revenue)
                    );
                }
            }
        }
    }

    private void loadTopProducts(
            Connection conn,
            LocalDate start,
            LocalDate endExclusive,
            OrderStatistics statistics)
            throws SQLException {

        String sql = "SELECT TOP 5 "
                + "p.product_name, p.image_url, "
                + "prices.min_price, "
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
                + "JOIN ( "
                + "SELECT product_id, MIN(price) AS min_price "
                + "FROM dbo.PRODUCT_VARIANT "
                + "GROUP BY product_id "
                + ") prices "
                + "ON prices.product_id = p.product_id "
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
                + "AND o.order_status = 'COMPLETED' "
                + "AND o.payment_status = 'PAID' "
                + "GROUP BY p.product_id, p.product_name, "
                + "p.image_url, prices.min_price "
                + "HAVING SUM(CAST(op.quantity AS BIGINT) "
                + "- COALESCE(returns.returned_quantity, 0)) > 0 "
                + "ORDER BY sold DESC, p.product_id";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            setDateRange(ps, start, endExclusive);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    statistics.addTopProduct(new Object[]{
                        rs.getString("product_name"),
                        rs.getString("image_url"),
                        rs.getBigDecimal("min_price"),
                        Math.toIntExact(rs.getLong("sold"))
                    });
                }
            }
        }
    }

    // 5. THỐNG KÊ TỒN KHO HIỆN TẠI
    // Phân loại dựa trên tồn khả dụng của Variant.
    public Map<String, Integer> getCurrentStockStatistics() {

        String sql = "SELECT "
                + "COUNT(CASE WHEN "
                + "stock_quantity - reserved_quantity > 5 "
                + "THEN 1 END) AS in_stock, "
                + "COUNT(CASE WHEN "
                + "stock_quantity - reserved_quantity "
                + "BETWEEN 1 AND 5 "
                + "THEN 1 END) AS low_stock, "
                + "COUNT(CASE WHEN "
                + "stock_quantity - reserved_quantity = 0 "
                + "THEN 1 END) AS out_stock, "
                + "COALESCE(SUM(CAST(stock_quantity "
                + "AS BIGINT)), 0) AS total_stock, "
                + "COALESCE(SUM(CAST(reserved_quantity "
                + "AS BIGINT)), 0) AS total_reserved "
                + "FROM dbo.PRODUCT_VARIANT";

        try (Connection conn = open(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            if (!rs.next()) {

                throw new SQLException(
                        "Không đọc được thống kê tồn kho.");
            }

            int totalStock = Math.toIntExact(
                    rs.getLong("total_stock"));

            int reservedStock = Math.toIntExact(
                    rs.getLong("total_reserved"));

            return Map.of(
                    "stockAvailable", rs.getInt("in_stock"),
                    "stockLow", rs.getInt("low_stock"),
                    "stockOut", rs.getInt("out_stock"),
                    "totalStock", totalStock,
                    "reservedStock", reservedStock,
                    "sellableStock", totalStock - reservedStock
            );

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể tải thống kê tồn kho.", ex);
        }
    }

    // 6. ĐƠN HÀNG ĐANG XỬ LÝ
    public Map<String, Integer> getProcessingOrderStatistics() {

        String sql = "SELECT "
                + "COUNT(CASE WHEN "
                + "order_status = 'PENDING_CONFIRMATION' "
                + "THEN 1 END) AS pending, "
                + "COUNT(CASE WHEN "
                + "order_status = 'CONFIRMED' "
                + "THEN 1 END) AS confirmed, "
                + "COUNT(CASE WHEN "
                + "order_status = 'PACKING' "
                + "THEN 1 END) AS packing "
                + "FROM dbo.[ORDER]";

        try (Connection conn = open(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            if (!rs.next()) {

                throw new SQLException(
                        "Không đọc được số đơn đang xử lý.");
            }

            int pending = rs.getInt("pending");
            int confirmed = rs.getInt("confirmed");
            int packing = rs.getInt("packing");

            return Map.of(
                    "pendingOrders", pending,
                    "confirmedOrders", confirmed,
                    "packingOrders", packing,
                    "processingOrders",
                    pending + confirmed + packing
            );

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể đếm đơn đang xử lý.", ex);
        }
    }

    // 7. DANH SÁCH VARIANT SẮP HẾT HÀNG
    public List<Object[]> getLowStockProducts() {

        List<Object[]> products = new ArrayList<>();

        String sql = "SELECT v.variant_id, "
                + "p.product_name, p.image_url, "
                + "v.stock_quantity - v.reserved_quantity "
                + "AS available, v.price "
                + "FROM dbo.PRODUCT_VARIANT v "
                + "JOIN dbo.PRODUCT p "
                + "ON p.product_id = v.product_id "
                + "WHERE v.stock_quantity "
                + "- v.reserved_quantity <= 5 "
                + "ORDER BY available, "
                + "p.product_name, v.variant_id";

        try (Connection conn = open(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                products.add(new Object[]{
                    "VAR-" + rs.getInt("variant_id"),
                    rs.getString("product_name"),
                    rs.getString("image_url"),
                    rs.getInt("available"),
                    rs.getBigDecimal("price")
                });
            }

            return products;

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể tải danh sách tồn kho thấp.", ex);
        }
    }

    /** Read-only work queue for Staff; all counters use the current database state. */
    public Map<String, Object> getStaffDashboard(String filter) {
        Map<String, Object> data = new LinkedHashMap<>();
        String counts = "SELECT "
                + "COUNT(CASE WHEN order_status = 'PENDING_CONFIRMATION' THEN 1 END) AS pending, "
                + "COUNT(CASE WHEN cancel_request_status = 'PENDING' THEN 1 END) AS cancellations, "
                + "COUNT(CASE WHEN order_status = 'SHIPPING' THEN 1 END) AS shipping, "
                + "(SELECT COUNT(*) FROM dbo.RETURN_REQUEST WHERE request_status = 'PENDING') AS pending_returns "
                + "FROM dbo.[ORDER]";
        String condition = "CANCEL_REQUEST".equals(filter)
                ? "o.cancel_request_status = 'PENDING'"
                : "PENDING_CONFIRMATION".equals(filter)
                        ? "o.order_status = 'PENDING_CONFIRMATION'"
                        : "(o.order_status = 'PENDING_CONFIRMATION' OR o.cancel_request_status = 'PENDING')";
        String orders = "SELECT TOP (8) o.order_id, "
                + "COALESCE(NULLIF(LTRIM(RTRIM(o.recipient_name)), N''), N'Khách hàng') AS customer_name, "
                + "o.payment_method, o.payment_status, o.total_amount, o.order_status, o.cancel_request_status "
                + "FROM dbo.[ORDER] o WHERE " + condition
                + " ORDER BY CASE WHEN o.cancel_request_status = 'PENDING' THEN 0 ELSE 1 END, "
                + "o.created_at, o.order_id";
        String returns = "SELECT TOP (8) r.request_id, r.order_id, r.reason "
                + "FROM dbo.RETURN_REQUEST r WHERE r.request_status = 'PENDING' "
                + "ORDER BY r.created_at, r.request_id";
        try (Connection conn = open()) {
            try (PreparedStatement ps = conn.prepareStatement(counts)) {
                ps.setQueryTimeout(30);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new SQLException("Không đọc được số lượng công việc.");
                    data.put("pendingOrders", rs.getInt("pending"));
                    data.put("pendingCancelOrders", rs.getInt("cancellations"));
                    data.put("shippingOrders", rs.getInt("shipping"));
                    data.put("pendingReturnRequests", rs.getInt("pending_returns"));
                }
            }
            List<Map<String, Object>> workOrders = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(orders)) {
                ps.setQueryTimeout(30);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("orderId", rs.getInt("order_id"));
                        row.put("customerName", rs.getString("customer_name"));
                        row.put("paymentMethod", rs.getString("payment_method"));
                        row.put("paymentStatus", rs.getString("payment_status"));
                        row.put("totalAmount", rs.getBigDecimal("total_amount"));
                        row.put("orderStatus", rs.getString("order_status"));
                        row.put("cancelPending", "PENDING".equals(rs.getString("cancel_request_status")));
                        workOrders.add(row);
                    }
                }
            }
            data.put("workOrders", workOrders);
            List<Map<String, Object>> returnRequests = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(returns)) {
                ps.setQueryTimeout(30);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("requestId", rs.getInt("request_id"));
                        row.put("orderId", rs.getInt("order_id"));
                        row.put("reason", rs.getString("reason"));
                        returnRequests.add(row);
                    }
                }
            }
            data.put("returnRequests", returnRequests);
            return data;
        } catch (SQLException ex) {
            throw new IllegalStateException("Không thể tải công việc Staff.", ex);
        }
    }

    // 8. DATABASE CONNECTION
    private Connection open() throws SQLException {

        Connection conn = getConnection();

        if (conn == null || conn.isClosed()) {

            throw new SQLException(
                    "Không kết nối được SQL Server.");
        }

        return conn;
    }

    // 9. DATE RANGE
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
