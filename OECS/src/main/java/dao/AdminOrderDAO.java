package dao;

import db.DBContext;
import model.Order;
import model.OrderItem;

import java.sql.*;
import java.util.*;

public class AdminOrderDAO extends DBContext {

    private static final String SUMMARY_COLUMNS =
            "o.order_id, o.customer_id, c.account_id, o.recipient_name, "
            + "o.total_amount, o.shipping_fee, o.order_status, "
            + "o.payment_status, o.cancel_request_status, o.created_at, "
            + "CASE WHEN o.order_status IN ('CANCELLED', 'EXPIRED') "
            + "AND ((o.payment_status = 'PAID' AND o.total_amount > 0) "
            + "OR EXISTS (SELECT 1 FROM dbo.PAYMENT_TRANSACTION t "
            + "WHERE t.order_id = o.order_id AND t.status = 'SUCCESS' AND t.amount > 0)) "
            + "THEN 1 ELSE 0 END AS needs_payment_review ";

    private static final String ORDER_TABLES =
            "FROM dbo.[ORDER] o "
            + "JOIN dbo.CUSTOMER c ON c.customer_id = o.customer_id ";

    private Connection openConnection() throws SQLException {

        Connection conn = getConnection();

        if (conn == null || conn.isClosed()) {
            throw new SQLException(
                    "Không kết nối được cơ sở dữ liệu."
            );
        }

        return conn;
    }

    /**
     * UC-16.1: Load order summaries for the staff order list,
     * newest first.
     */
    public List<Order> getList() {

        String sql = "SELECT " + SUMMARY_COLUMNS + ORDER_TABLES
                + "ORDER BY o.created_at DESC, o.order_id DESC";

        List<Order> orders = new ArrayList<>();

        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                orders.add(mapSummary(rs));
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không tải được danh sách đơn hàng.", ex
            );
        }

        return orders;
    }

    /**
     * UC-16.2: Load order details and the version
     * of the cancellation request.
     */
    public Order getById(int orderId) {

        String sql = "SELECT " + SUMMARY_COLUMNS
                + ", o.address_id, o.recipient_phone, o.shipping_address, "
                + "o.discount_amount, o.payment_method, o.payment_expires_at, "
                + "o.cancel_request_reason, o.cancel_review_note, "
                + "CONVERT(VARCHAR(33), o.cancel_requested_at, 126) "
                + "AS cancel_request_version "
                + ORDER_TABLES
                + "WHERE o.order_id = ?";

        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    return null;
                }

                Order order = mapSummary(rs);

                order.setAddressId(
                        rs.getInt("address_id")
                );

                order.setRecipientPhone(
                        rs.getString("recipient_phone")
                );

                order.setShippingAddress(
                        rs.getString("shipping_address")
                );

                order.setDiscountAmount(
                        rs.getBigDecimal("discount_amount")
                );

                order.setPaymentMethod(
                        rs.getString("payment_method")
                );

                order.setCancelRequestReason(
                        rs.getString("cancel_request_reason")
                );

                order.setCancelReviewNote(
                        rs.getString("cancel_review_note")
                );

                order.setCancelRequestVersion(
                        rs.getString("cancel_request_version")
                );

                Calendar utc = Calendar.getInstance(
                        TimeZone.getTimeZone("UTC")
                );

                order.setPaymentExpiresAt(
                        rs.getTimestamp("payment_expires_at", utc)
                );

                return order;
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không tải được chi tiết đơn hàng.", ex
            );
        }
    }

    private Order mapSummary(ResultSet rs) throws SQLException {

        Order order = new Order();

        order.setOrderId(rs.getInt("order_id"));
        order.setCustomerId(rs.getInt("customer_id"));
        order.setAccountId(rs.getInt("account_id"));

        order.setRecipientName(rs.getString("recipient_name"));

        order.setTotalAmount(rs.getBigDecimal("total_amount"));
        order.setShippingFee(rs.getBigDecimal("shipping_fee"));

        order.setOrderStatus(rs.getString("order_status"));
        order.setPaymentStatus(rs.getString("payment_status"));
        order.setNeedsPaymentReview(rs.getBoolean("needs_payment_review"));

        order.setCancelRequestStatus(
                rs.getString("cancel_request_status")
        );

        order.setCreatedAt(rs.getTimestamp("created_at"));

        return order;
    }

    /**
     * Keep each order line separate and hide temporary
     * SKU codes before approval.
     */
    public List<OrderItem> getItemsByOrderId(int orderId) {

        String sql = "SELECT i.order_product_id, i.order_id, i.sku_id, "
                + "i.price, i.quantity, v.variant_id, v.stock_quantity, "
                + "COALESCE(i.product_name_snapshot, p.product_name) "
                + "AS product_name, "
                + "CASE "
                + "WHEN o.order_status IN "
                + "('PENDING', 'PENDING_PAYMENT', 'PENDING_CONFIRMATION') "
                + "THEN N'Chưa gán' "
                + "WHEN o.order_status IN ('CANCELLED', 'EXPIRED') "
                + "AND i.sku_code_snapshot IS NULL THEN N'Không gán' "
                + "ELSE COALESCE(i.sku_code_snapshot, N'Chưa xác định SKU vật lý') "
                + "END AS sku_code "
                + "FROM dbo.ORDER_PRODUCT i "
                + "JOIN dbo.[ORDER] o ON o.order_id = i.order_id "
                + "JOIN dbo.PRODUCT_SKU s ON s.sku_id = i.sku_id "
                + "JOIN dbo.PRODUCT_VARIANT v "
                + "ON v.variant_id = s.variant_id "
                + "JOIN dbo.PRODUCT p ON p.product_id = v.product_id "
                + "WHERE i.order_id = ? "
                + "ORDER BY i.order_product_id";

        List<OrderItem> items = new ArrayList<>();

        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    OrderItem item = new OrderItem();

                    item.setOrderProductId(
                            rs.getInt("order_product_id")
                    );

                    item.setOrderId(rs.getInt("order_id"));
                    item.setSkuId(rs.getInt("sku_id"));
                    item.setVariantId(rs.getInt("variant_id"));

                    item.setProductName(
                            rs.getString("product_name")
                    );

                    item.setSkuCode(rs.getString("sku_code"));
                    item.setPrice(rs.getBigDecimal("price"));
                    item.setQuantity(rs.getInt("quantity"));

                    item.setStockQuantity(
                            rs.getInt("stock_quantity")
                    );

                    items.add(item);
                }
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không tải được sản phẩm trong đơn.", ex
            );
        }

        return items;
    }

    /**
     * Load order events, including system events
     * without an account.
     */
    public List<Map<String, Object>> getHistory(int orderId) {

        String sql = "SELECT h.status, h.old_status, h.reason, "
                + "h.actor_type, h.changed_by_account_id, "
                + "h.updated_at, a.username "
                + "FROM dbo.ORDER_STATUS_HISTORY h "
                + "LEFT JOIN dbo.ACCOUNT a "
                + "ON a.account_id = h.changed_by_account_id "
                + "WHERE h.order_id = ? "
                + "ORDER BY h.updated_at DESC, h.status_id DESC";

        List<Map<String, Object>> history = new ArrayList<>();

        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> entry =
                            new LinkedHashMap<>();

                    entry.put("status", rs.getString("status"));
                    entry.put("oldStatus", rs.getString("old_status"));
                    entry.put("reason", rs.getString("reason"));
                    entry.put("actor", rs.getString("actor_type"));

                    entry.put(
                            "changedBy",
                            rs.getObject("changed_by_account_id")
                    );

                    entry.put("actorName", rs.getString("username"));

                    entry.put(
                            "updatedAt",
                            rs.getTimestamp("updated_at")
                    );

                    history.add(entry);
                }
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không tải được lịch sử đơn hàng.", ex
            );
        }

        return history;
    }

    /**
     * Return each successful payment separately
     * for reconciliation.
     */
    public List<Map<String, Object>> getSuccessfulPayments(
            int orderId) throws SQLException {

        String sql = "SELECT transaction_id, payment_method, amount, "
                + "transaction_code, provider_transaction_id "
                + "FROM dbo.PAYMENT_TRANSACTION "
                + "WHERE order_id = ? "
                + "AND status = 'SUCCESS' "
                + "AND amount > 0 "
                + "ORDER BY transaction_id";

        List<Map<String, Object>> payments = new ArrayList<>();

        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> payment =
                            new LinkedHashMap<>();

                    payment.put(
                            "transactionId",
                            rs.getLong("transaction_id")
                    );

                    payment.put(
                            "method",
                            rs.getString("payment_method")
                    );

                    payment.put(
                            "amount",
                            rs.getBigDecimal("amount")
                    );

                    payment.put(
                            "reference",
                            rs.getString("transaction_code")
                    );

                    payment.put(
                            "providerReference",
                            rs.getString("provider_transaction_id")
                    );

                    payments.add(payment);
                }
            }
        }

        return payments;
    }
}