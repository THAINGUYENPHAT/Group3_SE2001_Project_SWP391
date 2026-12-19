package dao;

import db.DBContext;
import java.sql.*;
import java.util.*;
import model.OrderWorkflowState;

/** Internal delivery attempts for orders and items returned after failed QC. */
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

    public List<Map<String,Object>> couriers() throws SQLException {
        try (Connection c = new DBContext().getConnection();
             PreparedStatement ps = statement(c, "SELECT e.employee_id,e.full_name FROM dbo.EMPLOYEE e WHERE e.role_id=3 AND e.is_active=1 AND e.deleted_at IS NULL ORDER BY e.full_name");
             ResultSet rs = ps.executeQuery()) {
            List<Map<String,Object>> list = new ArrayList<>();
            while (rs.next()) list.add(Map.of("id", rs.getInt(1), "name", rs.getString(2)));
            return list;
        }
    }

    public Map<String,Object> latest(boolean returnedItem, int id) throws SQLException {
        String column = returnedItem ? "request_product_id" : "order_id";
        String sql = "SELECT TOP (1) d.status,d.reason,d.started_at,d.finished_at,e.full_name,d.failure_category "
                + "FROM dbo.DELIVERY_ATTEMPT d, dbo.EMPLOYEE e WHERE d.employee_id=e.employee_id AND d."
                + column + "=? ORDER BY d.delivery_id DESC";
        try (Connection c = new DBContext().getConnection(); PreparedStatement ps = statement(c, sql, id);
             ResultSet rs = ps.executeQuery()) {
            Map<String,Object> row = new HashMap<>();
            if (rs.next()) {
                row.put("status", rs.getString(1)); row.put("reason", rs.getString(2));
                row.put("startedAt", rs.getTimestamp(3)); row.put("finishedAt", rs.getTimestamp(4));
                row.put("courier", rs.getString(5)); row.put("failureCategory", rs.getString(6));
            }
            return row;
        }
    }

    public List<Map<String,Object>> history(boolean returnedItem, int id) throws SQLException {
        String column = returnedItem ? "request_product_id" : "order_id";
        String sql = "SELECT d.status,d.reason,d.started_at,d.finished_at,e.full_name,d.failure_category "
                + "FROM dbo.DELIVERY_ATTEMPT d, dbo.EMPLOYEE e WHERE d.employee_id=e.employee_id AND d."
                + column + "=? ORDER BY d.delivery_id DESC";
        try (Connection c = new DBContext().getConnection(); PreparedStatement ps = statement(c, sql, id);
             ResultSet rs = ps.executeQuery()) {
            List<Map<String,Object>> rows = new ArrayList<>();
            while (rs.next()) {
                Map<String,Object> row = new HashMap<>();
                row.put("status", rs.getString(1)); row.put("reason", rs.getString(2));
                row.put("startedAt", rs.getTimestamp(3)); row.put("finishedAt", rs.getTimestamp(4));
                row.put("courier", rs.getString(5)); row.put("failureCategory", rs.getString(6)); rows.add(row);
            }
            return rows;
        }
    }

    public List<Map<String,Object>> orderLines(int id) throws SQLException {
        String sql = "SELECT s.variant_id,p.product_name,SUM(op.quantity) FROM dbo.ORDER_PRODUCT op, dbo.PRODUCT_SKU s, dbo.PRODUCT_VARIANT v, dbo.PRODUCT p WHERE op.sku_id=s.sku_id AND s.variant_id=v.variant_id AND v.product_id=p.product_id AND op.order_id=? GROUP BY s.variant_id,p.product_name ORDER BY s.variant_id";
        try (Connection c = new DBContext().getConnection()) {
            List<Map<String,Object>> rows = new ArrayList<>();
            try (PreparedStatement ps = statement(c, sql, id); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String,Object> row = new HashMap<>();
                    row.put("variantId", rs.getInt(1)); row.put("name", rs.getString(2));
                    row.put("quantity", rs.getInt(3)); row.put("skuCodes", new ArrayList<String>());
                    rows.add(row);
                }
            }
            Map<Integer,List<String>> codes = new HashMap<>();
            try (PreparedStatement codesQuery = statement(c, "SELECT s.variant_id,s.sku_code FROM dbo.ORDER_PRODUCT op, dbo.PRODUCT_SKU s WHERE op.sku_id=s.sku_id AND op.order_id=? ORDER BY s.sku_code", id);
                 ResultSet codeRows = codesQuery.executeQuery()) {
                while (codeRows.next()) codes.computeIfAbsent(codeRows.getInt(1), key -> new ArrayList<>()).add(codeRows.getString(2));
            }
            for (Map<String,Object> row : rows)
                row.put("skuCodes", codes.getOrDefault((Integer) row.get("variantId"), Collections.emptyList()));
            return rows;
        }
    }

    private static String current(Connection c, boolean item, int id) throws SQLException {
        String column = item ? "request_product_id" : "order_id";
        try (PreparedStatement ps = statement(c, "SELECT TOP (1) status FROM dbo.DELIVERY_ATTEMPT WITH (UPDLOCK,HOLDLOCK) WHERE " + column + "=? ORDER BY delivery_id DESC", id);
             ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getString(1) : null; }
    }

    private static void start(Connection c, boolean item, int id, int courier) throws SQLException {
        if (courier <= 0) throw new IllegalArgumentException("Vui lòng chọn nhân viên giao hàng.");
        try (PreparedStatement ps = statement(c, "SELECT 1 FROM dbo.EMPLOYEE e WHERE e.role_id=3 AND e.employee_id=? AND e.is_active=1 AND e.deleted_at IS NULL", courier);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) throw new IllegalArgumentException("Nhân viên giao hàng không còn hoạt động.");
        }
        one(update(c, "INSERT INTO dbo.DELIVERY_ATTEMPT(order_id,request_product_id,employee_id,status) VALUES (?,?,?,'IN_TRANSIT')",
                item ? null : id, item ? id : null, courier));
    }

    /** Called inside the order confirmation transaction when dispatching. */
    public void dispatchOrder(Connection c, int id, int courier) throws SQLException {
        if (current(c, false, id) != null) throw new IllegalArgumentException("Đơn đã có lượt giao hàng.");
        start(c, false, id, courier);
    }

    /** Called inside the order completion transaction. */
    public void completeOrder(Connection c, int id) throws SQLException {
        finish(c, false, id, "DELIVERED", null);
    }

    private static int finish(Connection c, boolean item, int id, String status, String reason) throws SQLException {
        if (!"IN_TRANSIT".equals(current(c, item, id)))
            throw new IllegalArgumentException("Không có lượt giao đang thực hiện.");
        String column = item ? "request_product_id" : "order_id";
        String sql = "UPDATE dbo.DELIVERY_ATTEMPT SET status=?,reason=?,finished_at=SYSDATETIME() "
                + "OUTPUT INSERTED.delivery_id WHERE delivery_id=(SELECT TOP (1) delivery_id "
                + "FROM dbo.DELIVERY_ATTEMPT WHERE " + column + "=? ORDER BY delivery_id DESC) AND status='IN_TRANSIT'";
        try (PreparedStatement ps = statement(c, sql, status, reason, id); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) throw new SQLException("Cannot finish delivery");
            return rs.getInt(1);
        }
    }

    private static String reason(String value) {
        if (value == null || value.trim().isEmpty() || value.trim().length() > 500)
            throw new IllegalArgumentException("Vui lòng nhập lý do (tối đa 500 ký tự).");
        return value.trim();
    }

    /** Order actions lock the same order row as the normal workflow. */
    public void orderAction(int account, int id, String action, int courier, String note,
                            Map<Integer,Integer> goodQuantities, String category, boolean customerResponsible) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            c.setAutoCommit(false);
            try {
                int employee = orders.requireOrderEmployeeId(c, account);
                OrderWorkflowState order = orders.lockOrder(c, id, null);
                if ("receiveCancelled".equals(action)) {
                    if (!"CANCELLED".equals(order.getOrderStatus()) || order.isStockRestored() || !ordersInventoryDeducted(c, id))
                        throw new IllegalArgumentException("Đơn không chờ kiểm tra nhập kho.");
                    String inspection = reason(note);
                    restockInspected(c, id, employee, goodQuantities, inspection);
                    one(update(c, "UPDATE dbo.[ORDER] SET stock_restored_at=SYSUTCDATETIME() WHERE order_id=? AND order_status='CANCELLED' AND stock_restored_at IS NULL", id));
                    c.commit();
                    return;
                }
                if (!"SHIPPING".equals(order.getOrderStatus()) || order.isStockRestored())
                    throw new IllegalArgumentException("Đơn không ở trạng thái đang giao.");
                String state = current(c, false, id);
                switch (action) {
                    case "registerDelivery":
                        if (state != null) throw new IllegalArgumentException("Đơn đã có lượt giao.");
                        start(c, false, id, courier); break;
                    case "failDelivery":
                        if (!Set.of("CUSTOMER_REFUSED","UNREACHABLE","SHOP_ERROR","OTHER").contains(category == null ? "" : category))
                            throw new IllegalArgumentException("Vui lòng chọn nguyên nhân giao thất bại.");
                        String failureNote = note;
                        if (failureNote == null || failureNote.trim().isEmpty()) {
                            switch (category) {
                                case "CUSTOMER_REFUSED": failureNote = "Khách từ chối nhận"; break;
                                case "UNREACHABLE": failureNote = "Không liên lạc được"; break;
                                case "SHOP_ERROR": failureNote = "Lỗi từ cửa hàng"; break;
                                default: failureNote = "Lý do khác";
                            }
                        } else {
                            failureNote = reason(failureNote);
                        }
                        int failedId = finish(c, false, id, "FAILED", failureNote);
                        one(update(c, "UPDATE dbo.DELIVERY_ATTEMPT SET failure_category=? WHERE delivery_id=?", category, failedId));
                        AuditLogDAO.record(c, account, "DELIVERY_FAILED", "DELIVERY_ATTEMPT", failedId,
                                "Order #" + id + ": " + category);
                        break;
                    case "retryDelivery":
                        if (!"FAILED".equals(state)) throw new IllegalArgumentException("Chỉ giao lại khi lượt trước thất bại.");
                        start(c, false, id, courier); break;
                    case "receiveFailedDelivery":
                        if (!"FAILED".equals(state)) throw new IllegalArgumentException("Chưa có lượt giao thất bại.");
                        receiveOrder(c, order, employee, account, goodQuantities, reason(note), customerResponsible);
                        break;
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
                              Map<Integer,Integer> good, String note, boolean customerResponsible) throws SQLException {
        int id = order.getOrderId();
        if (!ordersInventoryDeducted(c, id)) throw new IllegalArgumentException("Chưa ghi nhận trừ kho.");
        if (note.length() > 400) throw new IllegalArgumentException("Ghi chú nhận hàng tối đa 400 ký tự.");
        restockInspected(c, id, employee, good, note);
        if (customerResponsible) {
            try (PreparedStatement ps = statement(c, "SELECT failure_category FROM dbo.DELIVERY_ATTEMPT WHERE delivery_id=(SELECT MAX(delivery_id) FROM dbo.DELIVERY_ATTEMPT WHERE order_id=?)", id); ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || !"CUSTOMER_REFUSED".equals(rs.getString(1)))
                    throw new IllegalArgumentException("Chỉ ghi nhận khách hủy khi đã xác minh khách từ chối nhận.");
            }
        }
        one(update(c, "UPDATE dbo.[ORDER] SET order_status='CANCELLED',cancellation_source=?,cancelled_at=CASE WHEN ?=1 THEN NULL ELSE SYSUTCDATETIME() END,stock_restored_at=SYSUTCDATETIME(),payment_status=CASE WHEN payment_status='PAID' THEN 'PAID' ELSE 'CANCELLED' END WHERE order_id=? AND order_status='SHIPPING' AND stock_restored_at IS NULL",
                customerResponsible ? null : "STAFF", customerResponsible ? 1 : 0, id));
        if (customerResponsible) new OrderPolicyDAO().recordCancellation(c, order.getAccountId(), id);
        orders.addHistory(c, order, "CANCELLED", "STAFF", account, note);
        if ("VNPAY".equals(order.getPaymentMethod()) && "PAID".equals(order.getPaymentStatus())
                && order.getTotalAmount().signum() > 0)
            RefundDAO.createOrderCancellationRefunds(c, id, employee);
        one(update(c, "UPDATE dbo.DELIVERY_ATTEMPT SET status='RECEIVED_BACK',finished_at=SYSDATETIME() WHERE delivery_id=(SELECT TOP (1) delivery_id FROM dbo.DELIVERY_ATTEMPT WHERE order_id=? ORDER BY delivery_id DESC) AND status='FAILED'", id));
        if (!NotificationDAO.createOrderStatusNotification(c, id, "CANCELLED"))
            throw new SQLException("Không tạo được thông báo đơn hàng.");
    }

    private void restockInspected(Connection c, int id, int employee, Map<Integer,Integer> good, String note) throws SQLException {
        if (good == null || note.length() > 400) throw new IllegalArgumentException("Thông tin kiểm tra không hợp lệ.");
        Map<Integer,Integer> quantities = new LinkedHashMap<>();
        try (PreparedStatement ps = statement(c, "SELECT s.variant_id,SUM(op.quantity) FROM dbo.ORDER_PRODUCT op, dbo.PRODUCT_SKU s WHERE op.sku_id=s.sku_id AND op.order_id=? GROUP BY s.variant_id ORDER BY s.variant_id", id);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) quantities.put(rs.getInt(1), rs.getInt(2));
        }
        if (quantities.isEmpty() || !quantities.keySet().equals(good.keySet()))
            throw new IllegalArgumentException("Vui lòng kiểm tra đủ các biến thể hàng về.");
        for (var entry : quantities.entrySet()) {
            int variant = entry.getKey(), qty = entry.getValue(), usable = good.get(variant);
            if (usable < 0 || usable > qty) throw new IllegalArgumentException("Số lượng hàng tốt không hợp lệ.");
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

    /** QC-failed goods remain customer property and never enter shop inventory. */
    public void returnAction(int account, int requestId, int itemId, String action, int courier, String note) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            c.setAutoCommit(false);
            try {
                orders.requireOrderEmployeeId(c, account);
                int orderId;
                String sql = "SELECT r.order_id FROM dbo.RETURN_REQUEST_PRODUCT p WITH (UPDLOCK,HOLDLOCK), dbo.RETURN_REQUEST r WHERE p.request_id=r.request_id AND p.request_product_id=? AND r.request_id=? AND r.request_status='APPROVED'";
                try (PreparedStatement ps = statement(c, sql, itemId, requestId); ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new IllegalArgumentException("Không tìm thấy sản phẩm trả hàng.");
                    orderId = rs.getInt(1);
                }
                try (PreparedStatement ps = statement(c, "SELECT TOP (1) status FROM dbo.RETURN_REQUEST_HISTORY WHERE request_product_id=? ORDER BY updated_at DESC,history_id DESC", itemId);
                     ResultSet rs = ps.executeQuery()) {
                    if (!rs.next() || !"QC_FAILED".equals(rs.getString(1)))
                        throw new IllegalArgumentException("Sản phẩm chưa có kết quả QC từ chối.");
                }
                String state = current(c, true, itemId);
                switch (action) {
                    case "sendBack":
                        if (state != null && !"FAILED".equals(state)) throw new IllegalArgumentException("Hàng đã được gửi lại.");
                        start(c, true, itemId, courier); break;
                    case "backFailed":
                        int failedId = finish(c, true, itemId, "FAILED", reason(note));
                        AuditLogDAO.record(c, account, "DELIVERY_FAILED", "DELIVERY_ATTEMPT", failedId,
                                "Return shipment failed for request product #" + itemId);
                        break;
                    case "backDelivered": finish(c, true, itemId, "DELIVERED", null); break;
                    default: throw new IllegalArgumentException("Thao tác không hợp lệ.");
                }
                String title = "Cập nhật gửi lại sản phẩm";
                String message = "Đơn #" + orderId + ": " + ("backDelivered".equals(action) ? "Đã giao lại sản phẩm." : "backFailed".equals(action) ? "Giao lại chưa thành công, cửa hàng sẽ liên hệ." : "Sản phẩm đang được gửi lại.");
                one(update(c, "INSERT INTO dbo.NOTIFICATION(customer_id,order_id,title,message) SELECT customer_id,order_id,?,? FROM dbo.[ORDER] WHERE order_id=?", title, message, orderId));
                c.commit();
            } catch (SQLException | RuntimeException ex) { c.rollback(); throw ex; }
        }
    }
}
