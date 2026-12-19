package dao;

import model.Refund;

import db.DBContext;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RefundDAO extends DBContext {

    public static final int PAGE_SIZE = 20;

    public static String normalizeReason(String reason) {
        return "CLOSED".equals(reason) || "RETURN".equals(reason)
                || "COD".equals(reason) || "EXCESS".equals(reason) ? reason : "ALL";
    }

    private static String condition(String reason) {
        switch (normalizeReason(reason)) {
            case "CLOSED":
                return "(payment.collected > 0 AND o.order_status IN ('CANCELLED', 'EXPIRED'))";
            case "RETURN":
                return "(returned.approved_count > 0)";
            case "COD":
                return "(payment.collected > 0 AND o.payment_method = 'COD')";
            case "EXCESS":
                return "(payment.collected > o.total_amount)";
            default:
                return "((payment.collected > 0 AND o.order_status IN ('CANCELLED', 'EXPIRED')) "
                        + "OR (returned.approved_count > 0) "
                        + "OR (payment.collected > 0 AND o.payment_method = 'COD') "
                        + "OR (payment.collected > o.total_amount))";
        }
    }

    public Map<String, Object> getSummary() {
        String sql = "SELECT COUNT_BIG(*) AS total, "
                + "COUNT_BIG(CASE WHEN (payment.collected > 0 AND o.order_status IN ('CANCELLED', 'EXPIRED')) THEN 1 END) AS closed_count, "
                + "COUNT_BIG(CASE WHEN (returned.approved_count > 0) THEN 1 END) AS return_count, "
                + "COUNT_BIG(CASE WHEN (payment.collected > 0 AND o.payment_method = 'COD') THEN 1 END) AS cod_count, "
                + "COUNT_BIG(CASE WHEN (payment.collected > o.total_amount) THEN 1 END) AS excess_count "
                + " FROM dbo.[ORDER] o "
                + "OUTER APPLY (SELECT COALESCE(SUM(t.amount), 0) AS collected, COUNT_BIG(*) AS payment_count "
                + "FROM dbo.PAYMENT_TRANSACTION t WHERE t.order_id = o.order_id "
                + "AND t.status = 'SUCCESS' AND t.amount > 0) payment "
                + "OUTER APPLY (SELECT COUNT_BIG(*) AS approved_count FROM dbo.RETURN_REQUEST r "
                + "WHERE r.order_id = o.order_id AND r.request_status = 'APPROVED') returned "
                + "WHERE ((payment.collected > 0 AND o.order_status IN ('CANCELLED', 'EXPIRED')) "
                + "OR (returned.approved_count > 0) "
                + "OR (payment.collected > 0 AND o.payment_method = 'COD') "
                + "OR (payment.collected > o.total_amount))";
        try (Connection connection = open(); PreparedStatement ps = prepare(connection, sql); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                throw new SQLException("Không đọc được thống kê đối soát.");
            }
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
        if (search.length() > 100) {
            search = search.substring(0, 100);
        }
        String base = " FROM dbo.[ORDER] o "
                + "OUTER APPLY (SELECT COALESCE(SUM(t.amount), 0) AS collected, COUNT_BIG(*) AS payment_count "
                + "FROM dbo.PAYMENT_TRANSACTION t WHERE t.order_id = o.order_id "
                + "AND t.status = 'SUCCESS' AND t.amount > 0) payment "
                + "OUTER APPLY (SELECT COUNT_BIG(*) AS approved_count FROM dbo.RETURN_REQUEST r "
                + "WHERE r.order_id = o.order_id AND r.request_status = 'APPROVED') returned ";
        String where = " WHERE " + condition(reason)
                + " AND (CONVERT(NVARCHAR(20), o.order_id) LIKE ? OR COALESCE(o.recipient_name, N'') LIKE ?) ";
        String pattern = "%" + search + "%";
        try (Connection connection = open()) {
            long total;
            try (PreparedStatement ps = prepare(connection, "SELECT COUNT_BIG(*) " + base + where, pattern, pattern); ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Không đếm được hồ sơ đối soát.");
                }
                total = rs.getLong(1);
            }
            long pages = Math.max(1L, (total + PAGE_SIZE - 1) / PAGE_SIZE);
            int page = (int) Math.min(pages, Math.max(1, Math.min(100000, requestedPage)));
            List<Map<String, Object>> cases = new ArrayList<>();
            String sql = "SELECT o.order_id, o.recipient_name, o.recipient_phone, "
                    + "o.total_amount, o.payment_method, o.payment_status, o.order_status, o.created_at, "
                    + "payment.collected, payment.payment_count, returned.approved_count, "
                    + "CASE WHEN (payment.collected > 0 AND o.order_status IN ('CANCELLED', 'EXPIRED')) THEN 1 ELSE 0 END AS closed_case, "
                    + "CASE WHEN (payment.collected > 0 AND o.payment_method = 'COD') THEN 1 ELSE 0 END AS cod_case, "
                    + "CASE WHEN (payment.collected > o.total_amount) THEN 1 ELSE 0 END AS excess_case "
                    + base + where + " ORDER BY o.created_at DESC, o.order_id DESC "
                    + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
            try (PreparedStatement ps = prepare(connection, sql, pattern, pattern, (page - 1) * PAGE_SIZE, PAGE_SIZE); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    cases.add(mapCase(rs));
                }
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
        String sql = "SELECT o.order_id, o.recipient_name, o.recipient_phone, "
                + "o.total_amount, o.payment_method, o.payment_status, o.order_status, o.created_at, "
                + "payment.collected, payment.payment_count, returned.approved_count, "
                + "CASE WHEN (payment.collected > 0 AND o.order_status IN ('CANCELLED', 'EXPIRED')) THEN 1 ELSE 0 END AS closed_case, "
                + "CASE WHEN (payment.collected > 0 AND o.payment_method = 'COD') THEN 1 ELSE 0 END AS cod_case, "
                + "CASE WHEN (payment.collected > o.total_amount) THEN 1 ELSE 0 END AS excess_case "
                + " FROM dbo.[ORDER] o "
                + "OUTER APPLY (SELECT COALESCE(SUM(t.amount), 0) AS collected, COUNT_BIG(*) AS payment_count "
                + "FROM dbo.PAYMENT_TRANSACTION t WHERE t.order_id = o.order_id "
                + "AND t.status = 'SUCCESS' AND t.amount > 0) payment "
                + "OUTER APPLY (SELECT COUNT_BIG(*) AS approved_count FROM dbo.RETURN_REQUEST r "
                + "WHERE r.order_id = o.order_id AND r.request_status = 'APPROVED') returned "
                + "WHERE ((payment.collected > 0 AND o.order_status IN ('CANCELLED', 'EXPIRED')) "
                + "OR (returned.approved_count > 0) "
                + "OR (payment.collected > 0 AND o.payment_method = 'COD') "
                + "OR (payment.collected > o.total_amount))"
                + " AND o.order_id = ?";
        try (Connection connection = open(); PreparedStatement ps = prepare(connection, sql, orderId); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? mapCase(rs) : null;
        } catch (SQLException ex) {
            throw new IllegalStateException("Không tải được hồ sơ đối soát.", ex);
        }
    }

    public List<Map<String, Object>> getPayments(int orderId) {
        String sql = "SELECT TOP (50) transaction_id, payment_method, amount, transaction_code, "
                + "provider_transaction_id, status, created_at, completed_at "
                + "FROM dbo.PAYMENT_TRANSACTION WHERE order_id = ? ORDER BY created_at DESC, transaction_id DESC";
        try (Connection connection = open(); PreparedStatement ps = prepare(connection, sql, orderId); ResultSet rs = ps.executeQuery()) {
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
        try (Connection connection = open(); PreparedStatement ps = prepare(connection, sql, orderId); ResultSet rs = ps.executeQuery()) {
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
        if (connection == null || connection.isClosed()) {
            throw new SQLException("Không kết nối được SQL Server.");
        }
        return connection;
    }

    private static PreparedStatement prepare(Connection connection, String sql, Object... args) throws SQLException {
        PreparedStatement ps = connection.prepareStatement(sql);
        ps.setQueryTimeout(30);
        for (int i = 0; i < args.length; i++) {
            ps.setObject(i + 1, args[i]);
        }
        return ps;
    }

    private Refund mapRefund(ResultSet rs) throws SQLException {
        Refund refund = new Refund();

        refund.setRefundId(rs.getLong("refund_id"));
        refund.setOrderId(rs.getInt("order_id"));
        refund.setRequestProductId(rs.getObject("request_product_id", Integer.class));
        refund.setTransactionId(rs.getObject("transaction_id", Long.class));
        refund.setRefundReason(rs.getString("refund_reason"));
        refund.setRefundAmount(rs.getBigDecimal("refund_amount"));
        refund.setRefundMethod(rs.getString("refund_method"));
        refund.setRefundStatus(rs.getString("refund_status"));
        refund.setReferenceCode(rs.getString("reference_code"));
        refund.setCreatedByEmployeeId(rs.getObject("created_by_employee_id", Integer.class));
        refund.setProcessedByEmployeeId(rs.getObject("processed_by_employee_id", Integer.class));
        refund.setCreatedAt(rs.getTimestamp("created_at"));
        refund.setProcessedAt(rs.getTimestamp("processed_at"));
        refund.setNote(rs.getString("note"));

        return refund;
    }

    private Map<String, Object> mapReturnProduct(ResultSet rs) throws SQLException {

        Integer requestId = rs.getObject("return_request_id", Integer.class);
        Integer orderProductId = rs.getObject("order_product_id", Integer.class);
        if (requestId == null || orderProductId == null) {
            return null;
        }
        Map<String, Object> product = new LinkedHashMap<>();
        BigDecimal price = rs.getBigDecimal("purchase_price");
        int quantity = rs.getInt("return_quantity");
        product.put("requestId", requestId);
        product.put("requestProductId", rs.getInt("request_product_id"));
        product.put("orderProductId", orderProductId);
        product.put("skuId", rs.getInt("return_sku_id"));
        product.put("skuCode", rs.getString("return_sku_code"));
        product.put("productName", rs.getString("return_product_name"));
        product.put("quantity", quantity);
        product.put("purchasePrice", price);
        product.put("returnGross", price.multiply(BigDecimal.valueOf(quantity)));
        product.put("refundAmount", rs.getBigDecimal("refund_amount"));
        return product;
    }

    public Map<String, Object> getRefunds(String keyword, String reason,
            String status, int requestedPage) {

        String search = keyword == null ? "" : keyword.trim();
        String reasonFilter = reason == null || reason.equals("ALL") ? "" : reason;
        String statusFilter = status == null || status.equals("ALL") ? "" : status;
        String pattern = "%" + search + "%";

        // Base query: search by refund, order, customer, product, SKU and transaction.
        String base = " FROM dbo.[ORDER] o, dbo.REFUND f "
                + "LEFT JOIN dbo.PAYMENT_TRANSACTION pt "
                + "ON pt.transaction_id = f.transaction_id "
                + " LEFT JOIN dbo.RETURN_REQUEST_PRODUCT rp ON f.refund_reason = 'RETURN' "
                + "AND rp.request_product_id = f.request_product_id "
                + "LEFT JOIN dbo.RETURN_REQUEST r ON r.request_id = rp.request_id AND r.order_id = f.order_id "
                + "LEFT JOIN dbo.ORDER_PRODUCT op ON op.order_id = r.order_id AND op.sku_id = rp.sku_id "
                + "LEFT JOIN dbo.PRODUCT_SKU s ON s.sku_id = op.sku_id "
                + "LEFT JOIN dbo.PRODUCT_VARIANT v ON v.variant_id = s.variant_id "
                + "LEFT JOIN dbo.PRODUCT p ON p.product_id = v.product_id "
                + "WHERE f.order_id = o.order_id AND ("
                + "CONVERT(VARCHAR(20), f.refund_id) LIKE ? "
                + "OR CONVERT(VARCHAR(20), f.order_id) LIKE ? "
                + "OR o.recipient_name LIKE ? "
                + "OR COALESCE(op.sku_code_snapshot, s.sku_code) LIKE ? "
                + "OR COALESCE(op.product_name_snapshot, p.product_name) LIKE ? "
                + "OR CONVERT(VARCHAR(20), f.transaction_id) LIKE ? "
                + "OR COALESCE(pt.transaction_code, '') LIKE ? "
                + "OR COALESCE(pt.provider_transaction_id, '') LIKE ?) "
                + "AND (? = '' OR f.refund_reason = ?) "
                + "AND (? = '' OR f.refund_status = ?) ";

        try (Connection conn = open()) {

            long total;

            try (PreparedStatement ps = prepare(conn,
                    "SELECT COUNT_BIG(*) " + base,
                    pattern, pattern, pattern, pattern,
                    pattern, pattern, pattern, pattern,
                    reasonFilter, reasonFilter,
                    statusFilter, statusFilter); ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    throw new SQLException(
                            "Không đếm được hồ sơ hoàn tiền.");
                }

                total = rs.getLong(1);
            }
      
            long totalPages = Math.max(
                    1, (total + PAGE_SIZE - 1) / PAGE_SIZE
            );

            int page = (int) Math.min(
                    totalPages, Math.max(1, requestedPage)
            );

            String sql = "SELECT f.*, "
                    + "r.request_id AS return_request_id, rp.sku_id AS return_sku_id, "
                    + "rp.quantity AS return_quantity, op.order_product_id, op.price AS purchase_price, "
                    + "COALESCE(op.sku_code_snapshot, s.sku_code) AS return_sku_code, "
                    + "COALESCE(op.product_name_snapshot, p.product_name) AS return_product_name "
                    + base
                    + "ORDER BY f.created_at DESC, f.refund_id DESC "
                    + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

            List<Refund> refunds = new ArrayList<>();

            Map<Long, Map<String, Object>> refundProducts
                    = new LinkedHashMap<>();

            try (PreparedStatement ps = prepare(conn, sql,
                    pattern, pattern, pattern, pattern,
                    pattern, pattern, pattern, pattern,
                    reasonFilter, reasonFilter,
                    statusFilter, statusFilter,
                    ((long) page - 1) * PAGE_SIZE,
                    PAGE_SIZE); ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Refund refund = mapRefund(rs);
                    refunds.add(refund);

                    Map<String, Object> product = mapReturnProduct(rs);

                    if (product != null) {
                        refundProducts.put(
                                refund.getRefundId(), product
                        );
                    }
                }
            }

            Map<String, Object> result = new LinkedHashMap<>();

            result.put("refundCases", refunds);
            result.put("refundProducts", refundProducts);
            result.put("totalCases", total);
            result.put("totalPages", totalPages);
            result.put("currentPage", page);

            return result;

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không tải được danh sách hoàn tiền.", ex
            );
        }
    }

    public Refund getRefundById(long refundId) {

        String sql = "SELECT * FROM dbo.REFUND WHERE refund_id = ?";

        try (Connection conn = open(); PreparedStatement ps = prepare(conn, sql, refundId); ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                return mapRefund(rs);
            }

        } catch (SQLException ex) {
            throw new IllegalStateException("Không tải được thông tin hoàn tiền.", ex);
        }

        return null;
    }

    public Map<String, Object> getRefundProduct(long refundId) {
        String sql = "SELECT f.request_product_id, f.refund_amount, "
                + "r.request_id AS return_request_id, rp.sku_id AS return_sku_id, "
                + "rp.quantity AS return_quantity, op.order_product_id, op.price AS purchase_price, "
                + "COALESCE(op.sku_code_snapshot, s.sku_code) AS return_sku_code, "
                + "COALESCE(op.product_name_snapshot, p.product_name) AS return_product_name "
                + ", CASE WHEN allocation.last_refund_id = f.refund_id "
                + "AND allocation.first_request_id = r.request_id "
                + "AND allocation.last_request_id = r.request_id "
                + "AND allocation.units = original_order.total_units "
                + "AND allocation.amount = o.total_amount AND o.shipping_fee > 0 "
                + "THEN o.shipping_fee ELSE 0 END AS shipping_refund "
                + "FROM dbo.[ORDER] o, dbo.REFUND f "
                + " LEFT JOIN dbo.RETURN_REQUEST_PRODUCT rp ON f.refund_reason = 'RETURN' "
                + "AND rp.request_product_id = f.request_product_id "
                + "LEFT JOIN dbo.RETURN_REQUEST r ON r.request_id = rp.request_id AND r.order_id = f.order_id "
                + "LEFT JOIN dbo.ORDER_PRODUCT op ON op.order_id = r.order_id AND op.sku_id = rp.sku_id "
                + "LEFT JOIN dbo.PRODUCT_SKU s ON s.sku_id = op.sku_id "
                + "LEFT JOIN dbo.PRODUCT_VARIANT v ON v.variant_id = s.variant_id "
                + "LEFT JOIN dbo.PRODUCT p ON p.product_id = v.product_id "
                + "OUTER APPLY (SELECT COALESCE(SUM(CONVERT(bigint, p0.quantity)), 0) AS total_units "
                + "FROM dbo.ORDER_PRODUCT p0 WHERE p0.order_id = f.order_id) original_order "
                + "OUTER APPLY (SELECT MAX(f0.refund_id) AS last_refund_id, "
                + "MIN(r0.request_id) AS first_request_id, MAX(r0.request_id) AS last_request_id, "
                + "COALESCE(SUM(CONVERT(bigint, rp0.quantity)), 0) AS units, "
                + "COALESCE(SUM(f0.refund_amount), 0) AS amount "
                + "FROM dbo.REFUND f0, dbo.RETURN_REQUEST_PRODUCT rp0, dbo.RETURN_REQUEST r0 "
                + "WHERE rp0.request_product_id = f0.request_product_id "
                + "AND r0.request_id = rp0.request_id AND r0.order_id = f0.order_id "
                + "AND f0.order_id = f.order_id AND f0.refund_reason = 'RETURN') allocation "
                + "WHERE o.order_id = f.order_id "
                + "AND f.refund_id = ? AND f.refund_reason = 'RETURN'";

        try (Connection conn = open(); PreparedStatement ps = prepare(conn, sql, refundId); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                return null;
            }
            Map<String, Object> product = mapReturnProduct(rs);
            if (product == null) {
                return null;
            }
            BigDecimal shipping = rs.getBigDecimal("shipping_refund");
            BigDecimal merchandise = ((BigDecimal) product.get("refundAmount")).subtract(shipping);
            BigDecimal allocatedDiscount = ((BigDecimal) product.get("returnGross")).subtract(merchandise);
            boolean consistent = merchandise.signum() >= 0 && allocatedDiscount.signum() >= 0;
            product.put("shippingRefund", consistent ? shipping : null);
            product.put("merchandiseRefund", consistent ? merchandise : null);
            product.put("allocatedDiscount", consistent ? allocatedDiscount : null);
            product.put("refundCalculationError", consistent ? null
                    : "Số tiền hoàn đã lưu không khớp giá trị SKU. Cần đối soát.");
            return product;
        } catch (SQLException ex) {
            throw new IllegalStateException("Không tải được sản phẩm hoàn tiền.", ex);
        }
    }

    public Map<String, Object> getRefundSummary() {
        String sql = "SELECT COUNT_BIG(*) AS total, "
                + "COUNT_BIG(CASE WHEN refund_status = 'PENDING' THEN 1 END) AS pending_count, "
                + "COUNT_BIG(CASE WHEN refund_status = 'SUCCESS' THEN 1 END) AS success_count, "
                + "COUNT_BIG(CASE WHEN refund_status = 'FAILED' THEN 1 END) AS failed_count "
                + "FROM dbo.REFUND";
        try (Connection conn = open(); PreparedStatement ps = prepare(conn, sql); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                throw new SQLException("Không đọc được thống kê hoàn tiền.");
            }
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("total", rs.getLong("total"));
            summary.put("pending", rs.getLong("pending_count"));
            summary.put("success", rs.getLong("success_count"));
            summary.put("failed", rs.getLong("failed_count"));
            return summary;
        } catch (SQLException ex) {
            throw new IllegalStateException("Không tải được thống kê hoàn tiền.", ex);
        }
    }

    public boolean updateRefundStatus(long refundId, String currentStatus,
            String newStatus, int employeeId, String referenceCode,
            String note, String ipAddress) throws SQLException {

        referenceCode = referenceCode == null ? "" : referenceCode.trim();
        note = note == null ? "" : note.trim();
        boolean success = "SUCCESS".equals(newStatus);
        boolean failed = "FAILED".equals(newStatus);

        if (referenceCode.length() > 150 || note.length() > 1000) {
            throw new IllegalArgumentException("Mã giao dịch hoàn tiền hoặc ghi chú quá dài.");
        }
        if (!success && !failed) {
            throw new IllegalArgumentException("Trạng thái hoàn tiền không hợp lệ.");
        }
        if (failed && note.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập lý do hoàn tiền thất bại.");
        }

        Refund initialRefund = getRefundById(refundId);
        if (initialRefund == null) {
            return false;
        }

        try (Connection conn = open()) {
            conn.setAutoCommit(false);
            try {
                int orderId = initialRefund.getOrderId();
                int customerId;
                BigDecimal totalAmount;
                String paymentStatus;
                String orderStatus;
                String paymentMethod;

                String orderSql = "SELECT customer_id, total_amount, payment_status, order_status, payment_method "
                        + "FROM dbo.[ORDER] WITH (UPDLOCK, HOLDLOCK) WHERE order_id = ?";
                try (PreparedStatement ps = prepare(conn, orderSql, orderId); ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("Không tìm thấy đơn hàng.");
                    }
                    customerId = rs.getInt("customer_id");
                    totalAmount = rs.getBigDecimal("total_amount");
                    paymentStatus = rs.getString("payment_status");
                    orderStatus = rs.getString("order_status");
                    paymentMethod = rs.getString("payment_method");
                }

                Refund refund;
                String refundSql = "SELECT * FROM dbo.REFUND WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE refund_id = ? AND order_id = ?";
                try (PreparedStatement ps = prepare(conn, refundSql, refundId, orderId); ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        conn.rollback();
                        return false;
                    }
                    refund = mapRefund(rs);
                }

                String oldStatus = refund.getRefundStatus();
                boolean validTransition = ("PENDING".equals(oldStatus) && (success || failed))
                        || ("FAILED".equals(oldStatus) && success);
                if (!oldStatus.equals(currentStatus) || !validTransition) {
                    throw new IllegalArgumentException("Trạng thái hoàn tiền không hợp lệ hoặc đã thay đổi.");
                }
                if (success && refund.getRefundAmount().signum() > 0 && referenceCode.isEmpty()) {
                    throw new IllegalArgumentException("Vui lòng nhập mã giao dịch hoàn tiền.");
                }

                if (success) {
                    validateRefundBalance(conn, refund, totalAmount, paymentStatus);
                }

                if (refund.getRequestProductId() != null) {
                    String itemSql = "SELECT TOP 1 h.status FROM dbo.RETURN_REQUEST_PRODUCT rp, "
                            + "dbo.RETURN_REQUEST r, dbo.RETURN_REQUEST_HISTORY h "
                            + "WHERE r.request_id = rp.request_id "
                            + "AND h.request_product_id = rp.request_product_id "
                            + "AND rp.request_product_id = ? AND r.order_id = ? AND r.request_status = 'APPROVED' "
                            + "ORDER BY h.updated_at DESC, h.history_id DESC";
                    try (PreparedStatement ps = prepare(conn, itemSql, refund.getRequestProductId(), orderId); ResultSet rs = ps.executeQuery()) {
                        String expectedStatus = "FAILED".equals(oldStatus) ? "REFUND_FAILED" : "REFUND_PENDING";
                        if (!"COMPLETED".equals(orderStatus) || !"PAID".equals(paymentStatus)
                                || !paymentMethod.equals(refund.getRefundMethod())
                                || !rs.next() || !expectedStatus.equals(rs.getString("status"))) {
                            throw new IllegalArgumentException("Sản phẩm trả lại không đủ điều kiện xử lý hoàn tiền.");
                        }
                    }
                } else if ("ORDER_CANCELLED".equals(refund.getRefundReason())
                        && !"CANCELLED".equals(orderStatus) && !"EXPIRED".equals(orderStatus)) {
                    throw new IllegalArgumentException("Đơn hàng chưa bị hủy hoặc hết hạn.");
                }

                String updateSql = "UPDATE dbo.REFUND SET refund_status = ?, reference_code = ?, "
                        + "processed_by_employee_id = ?, processed_at = SYSUTCDATETIME(), note = ? "
                        + "WHERE refund_id = ? AND refund_status = ?";
                try (PreparedStatement ps = prepare(conn, updateSql, newStatus,
                        success && !referenceCode.isEmpty() ? referenceCode : null,
                        employeeId, note, refundId, oldStatus)) {
                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                if (refund.getRequestProductId() != null) {
                    String itemStatus = success ? "REFUND_DONE" : "REFUND_FAILED";
                    String historyNote = note.isEmpty() ? "Đã xác nhận hoàn tiền thành công." : note;
                    String historySql = "INSERT INTO dbo.RETURN_REQUEST_HISTORY "
                            + "(request_product_id, status, updated_by_employee_id, note) VALUES (?, ?, ?, ?)";
                    try (PreparedStatement ps = prepare(conn, historySql, refund.getRequestProductId(),
                            itemStatus, employeeId, historyNote)) {
                        ps.executeUpdate();
                    }
                }

                String title = success ? "Đã xử lý hoàn tiền" : "Hoàn tiền chưa thành công";
                String message = success
                        ? "Khoản hoàn của đơn #" + orderId + " đã được xác nhận: "
                        + refund.getRefundAmount().toPlainString() + " VND."
                        : "Khoản hoàn của đơn #" + orderId + " chưa thành công và cần đối soát.";
                String notificationSql = "INSERT INTO dbo.NOTIFICATION "
                        + "(customer_id, order_id, title, message) VALUES (?, ?, ?, ?)";
                try (PreparedStatement ps = prepare(conn, notificationSql, customerId, orderId, title, message)) {
                    ps.executeUpdate();
                }

                String auditSql = "INSERT INTO dbo.AUDIT_LOG (actor_account_id, actor_identifier, action, entity_type, "
                        + "entity_id, description, ip_address) "
                        + "SELECT a.account_id, COALESCE(NULLIF(a.email, ''), a.username), "
                        + "'UPDATE_REFUND_STATUS', 'REFUND', ?, ?, ? "
                        + "FROM dbo.EMPLOYEE e, dbo.IDENTITY_DIRECTORY a "
                        + "WHERE a.account_id = e.account_id AND e.employee_id = ?";
                try (PreparedStatement ps = prepare(conn, auditSql, refundId,
                        "Refund status changed: " + oldStatus + " -> " + newStatus, ipAddress, employeeId)) {
                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Không ghi được Audit Log hoàn tiền.");
                    }
                }

                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            }
        }
    }

    /**
     * BR-20 checks refund allocations against the verified payment or paid COD total before
     * settlement.
     */
    private void validateRefundBalance(Connection conn, Refund refund,
            BigDecimal totalAmount, String paymentStatus) throws SQLException {
        BigDecimal maximum;
        BigDecimal allocated;

        if (refund.getTransactionId() != null) {
            String paymentSql = "SELECT amount FROM dbo.PAYMENT_TRANSACTION WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE transaction_id = ? AND order_id = ? AND status = 'SUCCESS' AND payment_method = ?";
            try (PreparedStatement ps = prepare(conn, paymentSql, refund.getTransactionId(),
                    refund.getOrderId(), refund.getRefundMethod()); ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Không xác minh được giao dịch thanh toán gốc.");
                }
                maximum = rs.getBigDecimal("amount");
            }
            String sql = "SELECT COALESCE(SUM(refund_amount), 0) FROM dbo.REFUND WHERE transaction_id = ?";
            try (PreparedStatement ps = prepare(conn, sql, refund.getTransactionId()); ResultSet rs = ps.executeQuery()) {
                rs.next();
                allocated = rs.getBigDecimal(1);
            }
        } else if ("COD".equals(refund.getRefundMethod())) {
            if (!"PAID".equals(paymentStatus)) {
                throw new IllegalArgumentException("Đơn hàng COD chưa được thanh toán.");
            }
            maximum = totalAmount;
            String sql = "SELECT COALESCE(SUM(refund_amount), 0) FROM dbo.REFUND "
                    + "WHERE order_id = ? AND refund_method = 'COD' AND transaction_id IS NULL";
            try (PreparedStatement ps = prepare(conn, sql, refund.getOrderId()); ResultSet rs = ps.executeQuery()) {
                rs.next();
                allocated = rs.getBigDecimal(1);
            }
        } else {
            if (refund.getRefundAmount().signum() != 0) {
                throw new IllegalArgumentException("Không tìm thấy giao dịch thanh toán gốc.");
            }
            maximum = BigDecimal.ZERO;
            allocated = refund.getRefundAmount();
        }
        if (allocated.compareTo(maximum) > 0) {
            throw new IllegalArgumentException("Tổng số tiền hoàn vượt quá số tiền đã thanh toán.");
        }
    }

    /**
     * UC-08.4 (BR-20) opens a refund for each verified VNPay charge on cancellation. A charge
     * already covered by a full payment exception keeps its own case under BR-15.
     */
    public static void createOrderCancellationRefunds(Connection conn, int orderId,
            int employeeId) throws SQLException {
        if (conn == null || conn.isClosed() || conn.getAutoCommit()) {
            throw new SQLException("Tạo Refund phải thực hiện trong transaction hủy đơn.");
        }
        Map<Long, BigDecimal> payments = new LinkedHashMap<>();
        String sql = "SELECT transaction_id, amount FROM dbo.PAYMENT_TRANSACTION pt "
                + "WITH (UPDLOCK, HOLDLOCK) WHERE order_id = ? "
                + "AND payment_method = 'VNPAY' AND status = 'SUCCESS' AND amount > 0 "
                // BR-15 and BR-20 keep a separate refund for a late charge.
                + "AND NOT EXISTS (SELECT 1 FROM dbo.REFUND f WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE f.transaction_id = pt.transaction_id AND f.order_id = pt.order_id "
                + "AND f.refund_reason = 'PAYMENT_EXCEPTION' AND f.refund_amount = pt.amount) "
                + "ORDER BY transaction_id";
        try (PreparedStatement ps = prepare(conn, sql, orderId); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                payments.put(rs.getLong("transaction_id"), rs.getBigDecimal("amount"));
            }
        }
        if (payments.isEmpty()) {
            throw new IllegalArgumentException(
                    "Chưa xác minh được giao dịch VNPay thành công để lập hồ sơ hoàn tiền.");
        }
        for (Map.Entry<Long, BigDecimal> payment : payments.entrySet()) {
            createOrderCancellationRefund(conn, orderId, payment.getKey(),
                    payment.getValue(), employeeId);
        }
    }

    /**
     * UC-08.4 (BR-20) links the cancellation refund to the original payment and the employee
     * handling the cancellation.
     */
    public static boolean createOrderCancellationRefund(Connection conn, int orderId,
            long transactionId, BigDecimal refundAmount, int employeeId) throws SQLException {

        if (employeeId <= 0) {
            throw new IllegalArgumentException("Nhân viên tạo hoàn tiền không hợp lệ.");
        }

        return createRefund(conn, orderId, transactionId, refundAmount, "ORDER_CANCELLED", employeeId);
    }

    /**
     * UC-10 EX-03 (BR-15) records a pending refund for a late VNPay charge without changing the
     * order's status or payment method.
     */
    public static boolean createPaymentExceptionRefund(Connection conn, int orderId,
            long transactionId, BigDecimal refundAmount) throws SQLException {

        return createRefund(conn, orderId, transactionId, refundAmount, "PAYMENT_EXCEPTION", null);
    }

    /**
     * BR-15 and BR-20 lock the payment and existing refunds, reuse a matching obligation and
     * reject allocations above the captured amount.
     */
    private static boolean createRefund(Connection conn, int orderId, long transactionId,
            BigDecimal refundAmount, String reason, Integer employeeId) throws SQLException {

        if (conn == null || conn.isClosed() || conn.getAutoCommit()) {
            throw new SQLException("Tạo Refund phải thực hiện trong transaction hiện tại.");
        }

        if (orderId <= 0 || transactionId <= 0 || refundAmount == null
                || refundAmount.signum() <= 0 || refundAmount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Thông tin hoặc số tiền hoàn không hợp lệ.");
        }

        String orderSql = "SELECT order_status, payment_method FROM dbo.[ORDER] "
                + "WITH (UPDLOCK, HOLDLOCK) WHERE order_id = ?";

        try (PreparedStatement ps = prepare(conn, orderSql, orderId); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                throw new IllegalArgumentException("Không tìm thấy đơn hàng.");
            }

            if ("ORDER_CANCELLED".equals(reason)
                    && (!"CANCELLED".equals(rs.getString("order_status"))
                    || !"VNPAY".equals(rs.getString("payment_method")))) {
                throw new IllegalArgumentException("Đơn hàng chưa đủ điều kiện hoàn tiền do hủy đơn.");
            }
        }

        BigDecimal paymentAmount;
        String paymentSql = "SELECT amount FROM dbo.PAYMENT_TRANSACTION WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE transaction_id = ? AND order_id = ? AND status = 'SUCCESS' AND payment_method = 'VNPAY'";

        try (PreparedStatement ps = prepare(conn, paymentSql, transactionId, orderId); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                throw new IllegalArgumentException("Không xác minh được giao dịch thanh toán gốc.");
            }

            paymentAmount = rs.getBigDecimal("amount");
        }

        BigDecimal allocated = BigDecimal.ZERO;
        boolean exists = false;

        String refundSql = "SELECT order_id, refund_reason, refund_amount FROM dbo.REFUND "
                + "WITH (UPDLOCK, HOLDLOCK) WHERE transaction_id = ?";

        try (PreparedStatement ps = prepare(conn, refundSql, transactionId); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                BigDecimal amount = rs.getBigDecimal("refund_amount");
                allocated = allocated.add(amount);

                if (rs.getInt("order_id") != orderId) {
                    throw new IllegalStateException("Hồ sơ hoàn tiền không khớp với đơn hàng.");
                }

                if (reason.equals(rs.getString("refund_reason"))) {
                    if (exists || amount.compareTo(refundAmount) != 0) {
                        throw new IllegalStateException("Hồ sơ hoàn tiền đã tồn tại nhưng cần đối soát lại.");
                    }
                    exists = true;
                }
            }
        }

        if (allocated.compareTo(paymentAmount) > 0) {
            throw new IllegalStateException("Tổng số tiền đã phân bổ vượt quá giao dịch gốc.");
        }

        if (exists) {
            return false;
        }

        if (allocated.add(refundAmount).compareTo(paymentAmount) > 0) {
            throw new IllegalArgumentException("Tổng số tiền hoàn vượt quá số tiền đã thanh toán.");
        }

        insertPendingRefund(conn, orderId, null, transactionId, reason, refundAmount, "VNPAY", employeeId);
        return true;
    }

    static void insertPendingRefund(Connection conn, int orderId, Integer requestProductId,
            Long transactionId, String reason, BigDecimal refundAmount, String method,
            Integer employeeId) throws SQLException {
        String insertSql = "INSERT INTO dbo.REFUND "
                + "(order_id, request_product_id, transaction_id, refund_reason, refund_amount, "
                + "refund_method, refund_status, created_by_employee_id) "
                + "OUTPUT INSERTED.refund_id VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?)";
        long refundId;
        try (PreparedStatement ps = prepare(conn, insertSql, orderId, requestProductId,
                transactionId, reason, refundAmount, method, employeeId); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) throw new SQLException("Không tạo được hồ sơ hoàn tiền.");
            refundId = rs.getLong(1);
        }
        Integer accountId = null;
        if (employeeId != null) {
            try (PreparedStatement ps = prepare(conn, "SELECT account_id FROM dbo.EMPLOYEE WHERE employee_id=?", employeeId);
                    ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Unknown refund employee");
                accountId = rs.getInt(1);
            }
        }
        AuditLogDAO.record(conn, accountId, "CREATE_REFUND", "REFUND", refundId,
                "Order #" + orderId + ": " + reason + ", PENDING, " + refundAmount.toPlainString() + " VND");
    }
}
