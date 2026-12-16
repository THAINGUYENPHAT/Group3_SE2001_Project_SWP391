package service;

import dao.OrderDAO;
import dao.OrderDAO.CartLine;
import dao.OrderDAO.VoucherResult;
import dao.OrderPolicyDAO;
import db.CheckoutConnectionFactory;
import db.DBContext;
import model.Order;
import payment.PaymentGateway;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class OrderService {
    private static final boolean ORDER_WRITE_ENABLED = true;
    // BR-51: Online payment deadline in minutes.
    private static final int PAYMENT_TIMEOUT_MINUTES = 10;
    private static final BigDecimal SHIPPING_FEE = new BigDecimal("30000");
    private static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("5000000");

    private final OrderPolicyDAO policy = new OrderPolicyDAO();
    private final OrderDAO orderDAO;
    private final CheckoutConnectionFactory connections;

    public OrderService() {
        this(() -> new DBContext().getConnection());
    }

    public OrderService(CheckoutConnectionFactory connections) {
        this.connections = connections;
        this.orderDAO = new OrderDAO(connections);
    }

    public static BigDecimal calculateShippingFee(BigDecimal subtotal) {
        if (subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0) {
            return BigDecimal.ZERO;
        }

        return SHIPPING_FEE;
    }

    public static BigDecimal calculateTotalAmount(BigDecimal subtotal, BigDecimal shippingFee,
            BigDecimal discount) {
        return PaymentGateway.roundVnd(
                subtotal.add(shippingFee).subtract(discount).max(BigDecimal.ZERO));
    }

    /**
     * UC-8.1: Place an order atomically, reusing the order ID for a repeated checkout token.
     * Only a positive online balance starts the payment window (BR-51 and BR-52).
     */
    public int placeOrder(int userId, int addressId, String checkoutToken, String voucherCode,
            List<Integer> selectedCartItemIds, String paymentMethod) throws SQLException {
        if (!ORDER_WRITE_ENABLED) {
            throw new IllegalStateException("Chức năng đặt hàng đang được cập nhật.");
        }

        if (!"COD".equals(paymentMethod) && !"VNPAY".equals(paymentMethod)) {
            throw new IllegalArgumentException("Phương thức thanh toán không hợp lệ.");
        }

        if ("VNPAY".equals(paymentMethod) && !dao.PaymentDAO.isPaymentEnabled()) {
            throw new IllegalArgumentException("Thanh toán VNPay đang được cập nhật.");
        }

        PaymentGateway.requireConfigured(paymentMethod);
        if (userId <= 0 || addressId <= 0 || checkoutToken == null
                || !checkoutToken.matches("[0-9a-fA-F-]{36}")) {
            throw new IllegalArgumentException("Yêu cầu đặt hàng không hợp lệ.");
        }

        boolean selectedMode = selectedCartItemIds != null;
        List<Integer> selectedIds = new ArrayList<>();
        if (selectedMode) {
            for (Integer id : selectedCartItemIds) {
                if (id == null || id <= 0 || selectedIds.contains(id)) {
                    throw new IllegalArgumentException("Danh sách sản phẩm đặt hàng không hợp lệ.");
                }
                selectedIds.add(id);
            }
            if (selectedIds.isEmpty()) {
                throw new IllegalArgumentException("Vui lòng chọn sản phẩm để đặt hàng.");
            }
        }

        try (Connection conn = connections.open()) {
            if (conn == null) {
                throw new SQLException("Không kết nối được database.");
            }
            conn.setAutoCommit(false);
            try {
                // Lock and validate the customer.
                policy.lockCustomer(conn, userId);
                int customerId = orderDAO.requireActiveCustomer(conn, userId);

                // Return the original order on duplicate submissions.
                Integer existingOrderId = orderDAO.findIdByToken(conn, userId, checkoutToken);
                if (existingOrderId != null) {
                    conn.commit();
                    return existingOrderId;
                }
                policy.requireAllowed(conn, userId);

                Order order = new Order();
                order.setAccountId(userId);
                order.setCustomerId(customerId);
                order.setAddressId(addressId);

                orderDAO.loadShippingAddress(conn, order);

                List<CartLine> lines = orderDAO.lockCartItems(conn, customerId, selectedMode ? selectedIds : null);
                BigDecimal subtotal = BigDecimal.ZERO;
                long totalQuantity = 0;
                for (CartLine line : lines) {
                    subtotal = subtotal.add(line.price.multiply(BigDecimal.valueOf(line.quantity)));
                    totalQuantity += line.quantity;
                }

                if (lines.isEmpty()) {
                    throw new IllegalArgumentException("Không tìm thấy sản phẩm để đặt hàng.");
                }
                if (selectedMode && lines.size() != selectedIds.size()) {
                    throw new IllegalArgumentException("Giỏ hàng đã thay đổi. "
                            + "Vui lòng chọn lại sản phẩm.");
                }
                if (totalQuantity > 5) {
                    throw new IllegalArgumentException("Mỗi đơn được mua tối đa 5 sản phẩm.");
                }
                VoucherResult voucher = null;
                BigDecimal discount = BigDecimal.ZERO;
                if (voucherCode != null && !voucherCode.trim().isEmpty()) {
                    voucher = orderDAO.lockVoucher(conn, customerId, voucherCode, subtotal);
                    discount = calculateVoucherDiscount(subtotal, voucher.discountType,
                            voucher.discountValue, voucher.maxDiscount);
                }

                // Calculate totals and initial payment status.
                BigDecimal shippingFee = calculateShippingFee(subtotal);
                BigDecimal totalAmount = calculateTotalAmount(subtotal, shippingFee, discount);
                order.setShippingFee(shippingFee);
                order.setDiscountAmount(discount);
                order.setTotalAmount(totalAmount);
                order.setPaymentMethod(paymentMethod);

                // Only positive online payments require a deadline.
                boolean pendingPayment = !"COD".equals(paymentMethod) && totalAmount.signum() > 0;
                order.setOrderStatus(pendingPayment ? "PENDING_PAYMENT" : "PENDING_CONFIRMATION");
                order.setPaymentStatus(totalAmount.signum() == 0 ? "PAID" : "UNPAID");

                // Create the order and start the payment window.
                int orderId = orderDAO.insert(conn, order, checkoutToken);
                if (orderId <= 0) {
                    throw new SQLException("Không thể tạo đơn hàng.");
                }
                if (pendingPayment) {
                    orderDAO.setPaymentExpiration(conn, orderId, PAYMENT_TIMEOUT_MINUTES);
                }

                // Save items, reserve inventory and record the initial status.
                for (CartLine line : lines) {
                    orderDAO.insertItem(conn, orderId, line.skuId, line.price, line.quantity);
                }
                new dao.OrderInventoryDAO().reserve(conn, orderId);
                orderDAO.addHistory(conn, orderId, order.getOrderStatus(), userId);

                // Record voucher usage and remove only purchased items.
                if (voucher != null) {
                    orderDAO.recordVoucherUsage(conn, voucher.id, orderId);
                }
                orderDAO.removePurchasedItems(conn, customerId, lines);

                conn.commit();
                return orderId;
            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    ex.addSuppressed(rollbackError);
                }
                throw ex;
            }
        }
    }

    /** Caps the voucher discount at the merchandise subtotal. */
    public static BigDecimal calculateVoucherDiscount(BigDecimal subtotal, String discountType,
            BigDecimal discountValue, BigDecimal maxDiscount) {
        BigDecimal discount;
        if ("AMOUNT".equalsIgnoreCase(discountType)) {
            discount = discountValue;
        } else if ("PERCENT".equalsIgnoreCase(discountType)) {
            discount = subtotal.multiply(discountValue)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            if (maxDiscount != null) {
                discount = discount.min(maxDiscount);
            }
        } else {
            throw new IllegalArgumentException("Loại voucher không được hỗ trợ.");
        }

        return discount.max(BigDecimal.ZERO).min(subtotal).setScale(2, RoundingMode.HALF_UP);
    }

    public String orderingRestriction(int userId) throws SQLException {
        try (Connection conn = connections.open()) {
            return policy.restriction(conn, userId);
        }
    }

    /** Labels customer cancellation requests and staff decisions in the order history. */
    public List<Map<String, Object>> findHistory(int orderId, int userId) throws SQLException {
        List<Map<String, Object>> history = orderDAO.findHistory(orderId, userId);
        for (Map<String, Object> entry : history) {
            String status = (String) entry.get("status");
            String label = statusLabel(status);
            if ("CANCELLED".equals(OrderStatusPolicy.statusKey(status)) && "STAFF".equals(entry.get("actorType"))) {
                label = "Nhân viên đã hủy";
            } else if (java.util.Objects.equals(status, entry.get("oldStatus"))) {
                if ("CUSTOMER".equals(entry.get("actorType"))) {
                    label = "Đã gửi yêu cầu hủy";
                } else if ("STAFF".equals(entry.get("actorType"))) {
                    label = "Nhân viên đã từ chối yêu cầu hủy";
                }
            }
            entry.put("label", label);
        }

        return history;
    }

    public static Map<String, String> statusLabels() {
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put("PENDING_PAYMENT", "Chờ thanh toán");
        labels.put("PENDING_CONFIRMATION", "Chờ xác nhận");
        labels.put("CONFIRMED", "Đã xác nhận");
        labels.put("PACKING", "Đang đóng gói");
        labels.put("SHIPPING", "Đang giao hàng");
        labels.put("DELIVERED", "Đã giao hàng");
        labels.put("COMPLETED", "Hoàn tất");
        labels.put("CANCELLED", "Đã hủy");
        labels.put("EXPIRED", "Hết hạn");
        labels.put("RETURNED", "Đã trả hàng");
        return labels;
    }

    public static String statusLabel(String status) {
        return statusLabels().getOrDefault(OrderStatusPolicy.statusKey(status), status);
    }

    public static Map<String, String> purchaseTabs() {
        Map<String, String> tabs = new LinkedHashMap<>();
        tabs.put("ALL", "Tất cả");
        tabs.put("PAYMENT", "Chờ thanh toán");
        tabs.put("PENDING", "Chờ xác nhận");
        tabs.put("PREPARING", "Đang chuẩn bị hàng");
        tabs.put("SHIPPING", "Đang giao");
        tabs.put("COMPLETED", "Hoàn thành");
        tabs.put("CANCELLED", "Đã hủy");
        return tabs;
    }

    public static List<String> statusesForTab(String tab) {
        switch (tab) {
            case "PAYMENT":
                return Collections.singletonList("PENDING_PAYMENT");
            case "PENDING":
                return Arrays.asList("PENDING", "PENDING_CONFIRMATION");
            case "PREPARING":
                return Arrays.asList("CONFIRMED", "PACKING");
            case "SHIPPING":
                return Collections.singletonList("SHIPPING");
            case "COMPLETED":
                return Arrays.asList("DELIVERED", "COMPLETED");
            case "CANCELLED":
                return Collections.singletonList("CANCELLED");
            default:
                return Collections.emptyList();
        }
    }

    public static Map<String, Long> purchaseTabCounts(Map<String, Long> statuses) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String tab : purchaseTabs().keySet()) {
            counts.put(tab, 0L);
        }

        for (Map.Entry<String, Long> entry : statuses.entrySet()) {
            counts.put("ALL", counts.get("ALL") + entry.getValue());
            for (String tab : purchaseTabs().keySet()) {
                if (statusesForTab(tab).contains(OrderStatusPolicy.statusKey(entry.getKey()))) {
                    counts.put(tab, counts.get(tab) + entry.getValue());
                }
            }
        }

        return counts;
    }

    /** Builds delivery milestones without advancing the timeline for cancellation reviews. */
    public static List<Map<String, Object>> trackingSteps(
            Order order, List<Map<String, Object>> history) {
        List<String> states = Arrays.asList(
                "PENDING_CONFIRMATION", "CONFIRMED", "PACKING", "SHIPPING", "COMPLETED");
        String status = OrderStatusPolicy.statusKey(order.getOrderStatus());
        int current = states.indexOf("DELIVERED".equals(status) ? "COMPLETED" : status);
        if (current < 0) {
            return Collections.emptyList();
        }

        String[] labels = {
            "Đã đặt hàng", "Đã xác nhận", "Đang chuẩn bị", "Đang giao hàng", "Giao thành công"
        };
        String[] icons = { "receipt", "check2-circle", "box-seam", "truck", "house-check" };
        List<Map<String, Object>> steps = new ArrayList<>();
        for (int i = 0; i < states.size(); i++) {
            Map<String, Object> step = new LinkedHashMap<>();
            step.put("label", labels[i]);
            step.put("icon", icons[i]);
            step.put("done", i <= current);
            step.put("current", i == current);
            Object timestamp = i == 0 ? order.getCreatedAt() : null;
            for (Map<String, Object> entry : history) {
                // Ignore events without a status transition.
                if (java.util.Objects.equals(entry.get("status"), entry.get("oldStatus"))) {
                    continue;
                }
                String recorded = OrderStatusPolicy.statusKey((String) entry.get("status"));
                if (states.get(i).equals(recorded) || (i == 4 && "DELIVERED".equals(recorded))) {
                    timestamp = entry.get("updatedAt");
                }
            }
            step.put("at", i <= current ? timestamp : null);
            steps.add(step);
        }

        return steps;
    }
}
