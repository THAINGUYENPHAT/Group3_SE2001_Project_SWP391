package dao;

import db.DBContext;
import java.sql.*;
import java.util.*;
import model.OrderWorkflowState;

/** Delivery events are stored in the order and return histories. */
public final class DeliveryDAO {
    private final OrderWorkflowDAO orders = new OrderWorkflowDAO();

    private static PreparedStatement statement(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
        return ps;
    }
    private static int update(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = statement(c, sql, args)) { return ps.executeUpdate(); }
    }
    private static void one(int count) throws SQLException {
        if (count != 1) throw new SQLException("Dữ liệu giao hàng đã thay đổi. Vui lòng tải lại.");
    }
    private static String receiptNote(String value) {
        String note = value == null ? "" : value.trim();
        if (note.length() > 400) throw new IllegalArgumentException("Ghi chú nhận hàng tối đa 400 ký tự.");
        return note.isEmpty() ? "Đã nhận đủ hàng về shop và kiểm tra tình trạng từng SKU." : note;
    }

    private static String reason(String value) {
        if (value == null || value.trim().isEmpty() || value.trim().length() > 500)
            throw new IllegalArgumentException("Vui lòng nhập lý do (tối đa 500 ký tự).");
        return value.trim();
    }
    private static String failureLabel(String category) {
        switch (category) {
            case "CUSTOMER_REFUSED": return "Khách từ chối nhận";
            case "UNREACHABLE": return "Không liên lạc được";
            case "SHOP_ERROR": return "Lỗi từ cửa hàng";
            default: return "Lý do khác";
        }
    }
    private static void orderEvent(Connection c, int id, int account, String event,
                                   String note, String category) throws SQLException {
        one(update(c, "INSERT INTO dbo.ORDER_STATUS_HISTORY "
                + "(order_id,old_status,status,actor_type,changed_by_account_id,reason,delivery_event,failure_category) "
                + "VALUES (?,'SHIPPING','SHIPPING','STAFF',?,?,?,?)",
                id, account, note, event, category));
    }
    private static void returnEvent(Connection c, int id, int employee, String event, String note) throws SQLException {
        one(update(c, "INSERT INTO dbo.RETURN_REQUEST_HISTORY "
                + "(request_product_id,status,updated_by_employee_id,note,delivery_event) VALUES (?,'QC_FAILED',?,?,?)",
                id, employee, note, event));
    }
    private static List<Map<String,Object>> attempts(Connection c, boolean item, int id) throws SQLException {
        String sql = item
                ? "SELECT history_id,delivery_event,note,updated_at,CAST(NULL AS varchar(24)) FROM dbo.RETURN_REQUEST_HISTORY WHERE request_product_id=? AND delivery_event IS NOT NULL ORDER BY history_id"
                : "SELECT status_id,delivery_event,reason,updated_at,failure_category FROM dbo.ORDER_STATUS_HISTORY WHERE order_id=? AND delivery_event IS NOT NULL ORDER BY status_id";
        List<Map<String,Object>> rows = new ArrayList<>();
        Map<String,Object> attempt = null;
        try (PreparedStatement ps = statement(c, sql, id); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String event = rs.getString(2);
                if ("IN_TRANSIT".equals(event)) {
                    attempt = new LinkedHashMap<>();
                    attempt.put("deliveryId", rs.getInt(1));
                    attempt.put("startedAt", rs.getTimestamp(4));
                    rows.add(attempt);
                }
                if (attempt != null) {
                    attempt.put("status", event);
                    attempt.put("reason", rs.getString(3));
                    attempt.put("failureCategory", rs.getString(5));
                    attempt.put("finishedAt", "IN_TRANSIT".equals(event) ? null : rs.getTimestamp(4));
                }
            }
        }
        Collections.reverse(rows);
        return rows;
    }
    private static Map<String,Object> current(Connection c, boolean item, int id) throws SQLException {
        List<Map<String,Object>> rows = attempts(c, item, id);
        return rows.isEmpty() ? Collections.emptyMap() : rows.get(0);
    }
    private static Map<String,Object> returnDelivery(Connection c, int id) throws SQLException {
        List<Map<String,Object>> rows = attempts(c, true, id);
        if (rows.isEmpty()) return Collections.emptyMap();
        Map<String,Object> latest = rows.get(0);
        latest.put("attemptCount", rows.size());
        // Existing failed attempts also obey the new limit.
        if ("FAILED".equals(latest.get("status")) && rows.size() >= 3) {
            latest.put("status", rows.size() >= 4 ? "PICKUP_WAIT" : "CONTACT_WAIT");
        }
        return latest;
    }

    public Map<String,Object> latest(boolean item, int id) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            return item ? returnDelivery(c, id) : current(c, false, id);
        }
    }
    public List<Map<String,Object>> history(boolean item, int id) throws SQLException {
        try (Connection c = new DBContext().getConnection()) { return attempts(c, item, id); }
    }
    public void dispatchOrder(Connection c, int id, int account) throws SQLException {
        if (!current(c, false, id).isEmpty()) throw new IllegalArgumentException("Đơn đã có lượt giao hàng.");
        orderEvent(c, id, account, "IN_TRANSIT", "Bắt đầu giao hàng.", null);
    }
    public void completeOrder(Connection c, int id, int account) throws SQLException {
        if (!"IN_TRANSIT".equals(current(c, false, id).get("status")))
            throw new IllegalArgumentException("Không có lượt giao đang thực hiện.");
        orderEvent(c, id, account, "DELIVERED", "Giao hàng thành công.", null);
    }
    public List<Map<String,Object>> orderLines(int id) throws SQLException {
        String sql = "SELECT s.variant_id,p.product_name,SUM(op.quantity) FROM dbo.ORDER_PRODUCT op, dbo.PRODUCT_SKU s, dbo.PRODUCT_VARIANT v, dbo.PRODUCT p WHERE op.sku_id=s.sku_id AND s.variant_id=v.variant_id AND v.product_id=p.product_id AND op.order_id=? GROUP BY s.variant_id,p.product_name ORDER BY s.variant_id";
        try (Connection c = new DBContext().getConnection()) {
            List<Map<String,Object>> rows = new ArrayList<>();
            try (PreparedStatement ps = statement(c, sql, id); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String,Object> row = new HashMap<>();
                    row.put("variantId", rs.getInt(1)); row.put("name", rs.getString(2));
                    row.put("quantity", rs.getInt(3)); row.put("skus", new ArrayList<Map<String,Object>>());
                    rows.add(row);
                }
            }
            Map<Integer,List<Map<String,Object>>> skus = new HashMap<>();
            try (PreparedStatement ps = statement(c, "SELECT s.variant_id,s.sku_id,s.sku_code,op.quantity FROM dbo.ORDER_PRODUCT op, dbo.PRODUCT_SKU s WHERE op.sku_id=s.sku_id AND op.order_id=? ORDER BY s.sku_code", id);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String,Object> sku = new HashMap<>();
                    sku.put("id", rs.getInt(2)); sku.put("code", rs.getString(3));
                    sku.put("quantity", rs.getInt(4));
                    skus.computeIfAbsent(rs.getInt(1), key -> new ArrayList<>()).add(sku);
                }
            }
            for (Map<String,Object> row : rows)
                row.put("skus", skus.getOrDefault((Integer) row.get("variantId"), Collections.emptyList()));
            return rows;
        }
    }


    public void orderAction(int account, int id, String action, String note,
                            Set<Integer> defectiveSkuIds, Set<Integer> inspectedSkuIds, String category, boolean customerResponsible) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            c.setAutoCommit(false);
            try {
                int employee = orders.requireOrderEmployeeId(c, account);
                OrderWorkflowState order = orders.lockOrder(c, id, null);
                if ("receiveCancelled".equals(action)) {
                    if (!"CANCELLED".equals(order.getOrderStatus()) || order.isStockRestored() || !ordersInventoryDeducted(c, id))
                        throw new IllegalArgumentException("Đơn không chờ kiểm tra nhập kho.");
                    restockInspected(c, id, employee, defectiveSkuIds, inspectedSkuIds, receiptNote(note));
                    one(update(c, "UPDATE dbo.[ORDER] SET stock_restored_at=SYSUTCDATETIME() WHERE order_id=? AND order_status='CANCELLED' AND stock_restored_at IS NULL", id));
                    c.commit(); return;
                }
                if (!"SHIPPING".equals(order.getOrderStatus()) || order.isStockRestored())
                    throw new IllegalArgumentException("Đơn không ở trạng thái đang giao.");
                Object state = current(c, false, id).get("status");
                switch (action) {
                    case "registerDelivery":
                        if (state != null) throw new IllegalArgumentException("Đơn đã có lượt giao.");
                        orderEvent(c, id, account, "IN_TRANSIT", "Bắt đầu giao hàng.", null); break;
                    case "failDelivery":
                        if (!"IN_TRANSIT".equals(state)) throw new IllegalArgumentException("Không có lượt giao đang thực hiện.");
                        if (!Set.of("CUSTOMER_REFUSED","UNREACHABLE","SHOP_ERROR","OTHER").contains(category == null ? "" : category))
                            throw new IllegalArgumentException("Vui lòng chọn nguyên nhân giao thất bại.");
                        String failureNote = note == null || note.isBlank() ? failureLabel(category) : reason(note);
                        orderEvent(c, id, account, "FAILED", failureNote, category);
                        AuditLogDAO.record(c, account, "DELIVERY_FAILED", "ORDER", id, "Order #" + id + ": " + category); break;
                    case "retryDelivery":
                        if (!"FAILED".equals(state)) throw new IllegalArgumentException("Chỉ giao lại khi lượt trước thất bại.");
                        orderEvent(c, id, account, "IN_TRANSIT", "Giao lại đơn hàng.", null); break;
                    case "receiveFailedDelivery":
                        if (!"FAILED".equals(state)) throw new IllegalArgumentException("Chưa có lượt giao thất bại.");
                        receiveOrder(c, order, employee, account, defectiveSkuIds, inspectedSkuIds, receiptNote(note), customerResponsible); break;
                    default: throw new IllegalArgumentException("Thao tác không hợp lệ.");
                }
                if ("failDelivery".equals(action) || "retryDelivery".equals(action)) {
                    String message = "failDelivery".equals(action)
                            ? "Giao hàng chưa thành công. Vui lòng liên hệ cửa hàng để hẹn giao lại."
                            : "Cửa hàng đang giao lại đơn hàng.";
                    one(update(c, "INSERT INTO dbo.NOTIFICATION(customer_id,order_id,title,message) SELECT customer_id,order_id,?,? FROM dbo.[ORDER] WHERE order_id=?",
                            "Cập nhật giao hàng #" + id, message, id));
                }
                c.commit();
            } catch (SQLException | RuntimeException ex) { c.rollback(); throw ex; }
        }
    }
    private void receiveOrder(Connection c, OrderWorkflowState order, int employee, int account,
                              Set<Integer> defectiveSkuIds, Set<Integer> inspectedSkuIds, String note, boolean customerResponsible) throws SQLException {
        int id = order.getOrderId();
        if (!ordersInventoryDeducted(c, id)) throw new IllegalArgumentException("Chưa ghi nhận trừ kho.");
        if (note.length() > 400) throw new IllegalArgumentException("Ghi chú nhận hàng tối đa 400 ký tự.");
        restockInspected(c, id, employee, defectiveSkuIds, inspectedSkuIds, note);
        if (customerResponsible && !"CUSTOMER_REFUSED".equals(current(c, false, id).get("failureCategory")))
            throw new IllegalArgumentException("Chỉ ghi nhận khách hủy khi đã xác minh khách từ chối nhận.");
        one(update(c, "UPDATE dbo.[ORDER] SET order_status='CANCELLED',cancellation_source=?,cancelled_at=CASE WHEN ?=1 THEN NULL ELSE SYSUTCDATETIME() END,stock_restored_at=SYSUTCDATETIME(),payment_status=CASE WHEN payment_status='PAID' THEN 'PAID' ELSE 'CANCELLED' END WHERE order_id=? AND order_status='SHIPPING' AND stock_restored_at IS NULL",
                customerResponsible ? null : "STAFF", customerResponsible ? 1 : 0, id));
        if (customerResponsible) new OrderPolicyDAO().recordCancellation(c, order.getAccountId(), id);
        orders.addHistory(c, order, "CANCELLED", "STAFF", account, note);
        if ("VNPAY".equals(order.getPaymentMethod()) && "PAID".equals(order.getPaymentStatus())
                && order.getTotalAmount().signum() > 0)
            RefundDAO.createOrderCancellationRefunds(c, id, employee);
        orderEvent(c, id, account, "RECEIVED_BACK", note, null);
        if (!NotificationDAO.createOrderStatusNotification(c, id, "CANCELLED"))
            throw new SQLException("Không tạo được thông báo đơn hàng.");
    }

    private void restockInspected(Connection c, int id, int employee, Set<Integer> bad, Set<Integer> inspectedSkuIds, String note) throws SQLException {
        if (bad == null || note.length() > 400) throw new IllegalArgumentException("Thông tin kiểm tra không hợp lệ.");
        Map<Integer,Integer> quantities = new TreeMap<>();
        Map<Integer,Integer> good = new HashMap<>();
        Map<Integer,int[]> inspected = new LinkedHashMap<>();
        Set<Integer> seen = new HashSet<>();
        String sql = "SELECT op.sku_id,s.variant_id,op.quantity FROM dbo.ORDER_PRODUCT op WITH (HOLDLOCK), "
                + "dbo.PRODUCT_SKU s WITH (UPDLOCK,HOLDLOCK) WHERE op.sku_id=s.sku_id AND op.order_id=? ORDER BY s.variant_id,s.sku_id";
        try (PreparedStatement ps = statement(c, sql, id); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int sku = rs.getInt(1), variant = rs.getInt(2), qty = rs.getInt(3);
                if (qty != 1 || !seen.add(sku))
                    throw new IllegalArgumentException("Dòng hàng không có SKU vật lý riêng. Cần kiểm tra dữ liệu đơn.");
                inspected.put(sku, new int[]{variant, bad.contains(sku) ? 1 : 0});
                quantities.merge(variant, qty, Math::addExact);
                if (!bad.contains(sku)) good.merge(variant, qty, Math::addExact);
            }
        }
        if (quantities.isEmpty() || !seen.containsAll(bad) || !seen.equals(inspectedSkuIds))
            throw new IllegalArgumentException("SKU kiểm tra không thuộc đơn hàng.");
        for (var entry : inspected.entrySet()) {
            int[] detail = entry.getValue();
            SkuConditionDAO.markInspected(c, entry.getKey(), detail[0], detail[1] == 1);
        }
        for (var entry : quantities.entrySet()) {
            int variant = entry.getKey(), qty = entry.getValue(), usable = good.getOrDefault(variant, 0);
            int stock, defective;
            try (PreparedStatement ps = statement(c, "SELECT stock_quantity,defective_quantity FROM dbo.PRODUCT_VARIANT WITH (UPDLOCK,HOLDLOCK) WHERE variant_id=?", variant);
                 ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Không tìm thấy biến thể.");
                stock = rs.getInt(1); defective = rs.getInt(2);
            }
            int next = Math.addExact(stock, qty), nextDefective = Math.addExact(defective, qty - usable);
            one(update(c, "UPDATE dbo.PRODUCT_VARIANT SET stock_quantity=?,defective_quantity=? WHERE variant_id=?", next, nextDefective, variant));
            String movementNote = "INSPECTION_RETURN#" + id + " " + note;
            if (usable > 0)
                InventoryMovementHelper.record(c, variant, "RETURN_GOOD", stock, stock + usable, null, null,
                        defective, defective, movementNote, employee);
            if (qty > usable)
                InventoryMovementHelper.record(c, variant, "RETURN_DEFECTIVE", stock + usable, next, null, null,
                        defective, nextDefective, movementNote, employee);
        }
    }

    public boolean pendingCancelledInspection(int id) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            c.setAutoCommit(false);
            try {
                OrderWorkflowState order = orders.lockOrder(c, id, null);
                boolean pending = "CANCELLED".equals(order.getOrderStatus()) && !order.isStockRestored() && ordersInventoryDeducted(c, id);
                c.rollback();
                return pending;
            } catch (SQLException | RuntimeException ex) { c.rollback(); throw ex; }
        }
    }

    private boolean ordersInventoryDeducted(Connection c, int id) throws SQLException {
        return new OrderInventoryDAO().wasDeducted(c, id);
    }


    /** QC-failed goods remain customer property. */
    public void returnAction(int account, int requestId, int itemId, String action, String note) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            c.setAutoCommit(false);
            try {
                int employee = orders.requireOrderEmployeeId(c, account);
                int orderId;
                String sql = "SELECT r.order_id FROM dbo.RETURN_REQUEST_PRODUCT p WITH (UPDLOCK,HOLDLOCK), dbo.RETURN_REQUEST r WHERE p.request_id=r.request_id AND p.request_product_id=? AND r.request_id=? AND r.request_status='APPROVED'";
                try (PreparedStatement ps = statement(c, sql, itemId, requestId); ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new IllegalArgumentException("Không tìm thấy sản phẩm trả hàng.");
                    orderId = rs.getInt(1);
                }
                try (PreparedStatement ps = statement(c, "SELECT TOP (1) status FROM dbo.RETURN_REQUEST_HISTORY WHERE request_product_id=? AND delivery_event IS NULL ORDER BY updated_at DESC,history_id DESC", itemId);
                     ResultSet rs = ps.executeQuery()) {
                    if (!rs.next() || !"QC_FAILED".equals(rs.getString(1)))
                        throw new IllegalArgumentException("Sản phẩm chưa có kết quả QC từ chối.");
                }
                Map<String,Object> delivery = returnDelivery(c, itemId);
                Object state = delivery.get("status");
                int attempts = ((Number) delivery.getOrDefault("attemptCount", 0)).intValue();
                switch (action) {
                    case "sendBack":
                        if (state != null && (!"FAILED".equals(state) || attempts >= 3))
                            throw new IllegalArgumentException("Vui lòng liên hệ khách trước khi xử lý tiếp.");
                        returnEvent(c, itemId, employee, "IN_TRANSIT", "Bắt đầu gửi lại hàng cho khách."); break;
                    case "backFailed":
                        if (!"IN_TRANSIT".equals(state)) throw new IllegalArgumentException("Không có lượt gửi đang thực hiện.");
                        returnEvent(c, itemId, employee, "FAILED", reason(note));
                        if (attempts >= 3) {
                            returnEvent(c, itemId, employee, attempts >= 4 ? "PICKUP_WAIT" : "CONTACT_WAIT",
                                    attempts >= 4 ? "Giao lần cuối thất bại. Chờ khách nhận tại shop."
                                            : "Đã giao thất bại 3 lần. Chờ liên hệ khách.");
                        }
                        AuditLogDAO.record(c, account, "DELIVERY_FAILED", "RETURN_REQUEST_PRODUCT", itemId, "Return shipment failed"); break;
                    case "backDelivered":
                        if (!"IN_TRANSIT".equals(state)) throw new IllegalArgumentException("Không có lượt gửi đang thực hiện.");
                        returnEvent(c, itemId, employee, "DELIVERED", "Đã giao lại hàng cho khách."); break;
                    case "contactFinal":
                        if (!"CONTACT_WAIT".equals(state) || attempts != 3)
                            throw new IllegalArgumentException("Không ở trạng thái chờ liên hệ để giao lần cuối.");
                        returnEvent(c, itemId, employee, "IN_TRANSIT", "Khách đồng ý giao lần cuối. " + reason(note)); break;
                    case "waitPickup":
                        if (!"CONTACT_WAIT".equals(state))
                            throw new IllegalArgumentException("Không ở trạng thái chờ liên hệ.");
                        returnEvent(c, itemId, employee, "PICKUP_WAIT", reason(note)); break;
                    case "pickupReceived":
                        if (!"PICKUP_WAIT".equals(state))
                            throw new IllegalArgumentException("Hàng chưa ở trạng thái chờ nhận tại shop.");
                        returnEvent(c, itemId, employee, "DELIVERED", "Khách đã nhận hàng tại shop."); break;
                    default: throw new IllegalArgumentException("Thao tác không hợp lệ.");
                }
                String message = "Đơn #" + orderId + ": " + ("backDelivered".equals(action) || "pickupReceived".equals(action) ? "Đã bàn giao lại sản phẩm."
                        : "waitPickup".equals(action) || ("backFailed".equals(action) && attempts >= 4) ? "Sản phẩm đang chờ nhận tại cửa hàng."
                        : "backFailed".equals(action) ? "Giao lại chưa thành công, cửa hàng sẽ liên hệ." : "Sản phẩm đang được gửi lại.");
                one(update(c, "INSERT INTO dbo.NOTIFICATION(customer_id,order_id,title,message) SELECT customer_id,order_id,?,? FROM dbo.[ORDER] WHERE order_id=?",
                        "Cập nhật gửi lại sản phẩm", message, orderId));
                c.commit();
            } catch (SQLException | RuntimeException ex) { c.rollback(); throw ex; }
        }
    }
}
