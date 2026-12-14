package dao;

import db.DBContext;
import model.Order;
import model.OrderItem;

import java.sql.*;
import java.util.*;

public class AdminOrderDAO extends DBContext {

    private static final String ORDER_SELECT
            = "SELECT o.*, c.account_id AS user_id, "
            + "CONVERT(VARCHAR(33), "
            + "o.cancel_requested_at, 126) AS cancel_request_version "
            + "FROM dbo.[ORDER] o "
            + "INNER JOIN dbo.CUSTOMER c "
            + "ON o.customer_id = c.customer_id ";

    // 1. GET ORDER LIST

    public List<Order> getList() {

        List<Order> list = new ArrayList<>();

        String sql = ORDER_SELECT
                + "ORDER BY o.created_at DESC, o.order_id DESC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapOrder(rs));
            }

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Không tải được danh sách đơn hàng.", ex);
        }

        return list;
    }

    // 2. GET ORDER DETAIL

    public Order getById(int id) {

        String sql = ORDER_SELECT
                + "WHERE o.order_id = ?";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next()
                        ? mapOrder(rs)
                        : null;
            }

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Không tải được chi tiết đơn hàng.", ex);
        }
    }

    // 3. GET ORDER PRODUCTS

    public List<OrderItem> getItemsByOrderId(int orderId) {

        List<OrderItem> list = new ArrayList<>();

        String sql
                = "SELECT op.order_product_id, op.order_id, "
                + "op.sku_id, op.price, op.quantity, "
                + "s.variant_id, "
                + "COALESCE(op.product_name_snapshot, "
                + "p.product_name) AS product_name, "
                + "CASE WHEN ord.order_status IN ('PENDING_PAYMENT','PENDING_CONFIRMATION') "
                + "THEN N'Chưa gán' WHEN ord.order_status IN ('CANCELLED','EXPIRED') "
                + "AND op.sku_code_snapshot IS NULL THEN N'Không gán' "
                + "ELSE COALESCE(op.sku_code_snapshot, "
                + "N'Chưa xác định SKU vật lý') END AS sku_code, "
                + "v.stock_quantity "
                + "FROM dbo.ORDER_PRODUCT op "
                + "INNER JOIN dbo.[ORDER] ord ON ord.order_id=op.order_id "
                + "INNER JOIN dbo.PRODUCT_SKU s "
                + "ON op.sku_id = s.sku_id "
                + "INNER JOIN dbo.PRODUCT_VARIANT v "
                + "ON s.variant_id = v.variant_id "
                + "INNER JOIN dbo.PRODUCT p "
                + "ON v.product_id = p.product_id "
                + "WHERE op.order_id = ? "
                + "ORDER BY op.order_product_id";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    OrderItem item = new OrderItem();

                    item.setOrderProductId(
                            rs.getInt("order_product_id"));

                    item.setOrderId(rs.getInt("order_id"));
                    item.setSkuId(rs.getInt("sku_id"));
                    item.setVariantId(rs.getInt("variant_id"));
                    item.setPrice(rs.getBigDecimal("price"));
                    item.setQuantity(rs.getInt("quantity"));

                    item.setProductName(
                            rs.getString("product_name"));

                    item.setSkuCode(
                            rs.getString("sku_code"));

                    item.setStockQuantity(
                            rs.getInt("stock_quantity"));

                    list.add(item);
                }
            }

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Không tải được sản phẩm trong đơn.", ex);
        }

        return list;
    }

    // 4. MAP ORDER

    private Order mapOrder(ResultSet rs)
            throws SQLException {

        Order order = new Order();

        order.setOrderId(rs.getInt("order_id"));
        order.setAccountId(rs.getInt("user_id"));
        order.setCustomerId(rs.getInt("customer_id"));
        order.setAddressId(rs.getInt("address_id"));

        order.setRecipientName(
                rs.getString("recipient_name"));

        order.setRecipientPhone(
                rs.getString("recipient_phone"));

        order.setShippingAddress(
                rs.getString("shipping_address"));

        order.setTotalAmount(
                rs.getBigDecimal("total_amount"));

        order.setShippingFee(
                rs.getBigDecimal("shipping_fee"));

        order.setDiscountAmount(
                rs.getBigDecimal("discount_amount"));

        order.setOrderStatus(
                rs.getString("order_status"));

        order.setPaymentStatus(
                rs.getString("payment_status"));

        order.setPaymentMethod(
                rs.getString("payment_method"));

        order.setCreatedAt(
                rs.getTimestamp("created_at"));

        order.setPaymentExpiresAt(
                rs.getTimestamp("payment_expires_at",
                        Calendar.getInstance(
                                TimeZone.getTimeZone("UTC"))));

        order.setCancelRequestStatus(
                rs.getString("cancel_request_status"));

        order.setCancelRequestReason(
                rs.getString("cancel_request_reason"));

        order.setCancelReviewNote(
                rs.getString("cancel_review_note"));

        order.setCancelRequestVersion(
                rs.getString("cancel_request_version"));

        return order;
    }

    // 5. GET SUCCESSFUL PAYMENTS

    public List<Map<String, Object>> getSuccessfulPayments(
            int orderId) throws SQLException {

        List<Map<String, Object>> payments
                = new ArrayList<>();

        String sql
                = "SELECT payment_method, amount, "
                + "transaction_code, provider_transaction_id "
                + "FROM dbo.PAYMENT_TRANSACTION "
                + "WHERE order_id = ? "
                + "AND status = 'SUCCESS' "
                + "AND amount > 0 "
                + "ORDER BY transaction_id";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> payment
                            = new LinkedHashMap<>();

                    payment.put("method",
                            rs.getString("payment_method"));

                    payment.put("amount",
                            rs.getBigDecimal("amount"));

                    payment.put("reference",
                            rs.getString("transaction_code"));

                    payment.put("providerReference",
                            rs.getString("provider_transaction_id"));

                    payments.add(payment);
                }
            }
        }

        return payments;
    }

    // 6. GET ORDER HISTORY

    public List<Map<String, Object>> getHistory(int orderId) {

        List<Map<String, Object>> history
                = new ArrayList<>();

        String sql
                = "SELECT h.status, h.old_status, "
                + "h.reason, h.actor_type, "
                + "h.changed_by_account_id, "
                + "h.updated_at, a.username "
                + "FROM dbo.ORDER_STATUS_HISTORY h "
                + "LEFT JOIN dbo.ACCOUNT a "
                + "ON h.changed_by_account_id = a.account_id "
                + "WHERE h.order_id = ? "
                + "ORDER BY h.updated_at DESC, h.status_id DESC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> entry
                            = new LinkedHashMap<>();

                    entry.put("status",
                            rs.getString("status"));

                    entry.put("oldStatus",
                            rs.getString("old_status"));

                    entry.put("reason",
                            rs.getString("reason"));

                    entry.put("actor",
                            rs.getString("actor_type"));

                    entry.put("changedBy",
                            rs.getObject("changed_by_account_id"));

                    entry.put("actorName",
                            rs.getString("username"));

                    entry.put("updatedAt",
                            rs.getTimestamp("updated_at"));

                    history.add(entry);
                }
            }

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Không tải được lịch sử đơn hàng.", ex);
        }

        return history;
    }
}
