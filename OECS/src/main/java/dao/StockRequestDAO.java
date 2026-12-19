package dao;

import db.DBContext;
import java.sql.*;
import java.util.*;

/** Stock shortages are delivered to each active Admin through NOTIFICATION. */
public final class StockRequestDAO {
    private int requireAdmin(Connection c, int accountId) throws SQLException {
        int employeeId = new OrderWorkflowDAO().requireOrderEmployeeId(c, accountId);
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT 1 FROM dbo.EMPLOYEE e JOIN dbo.[ROLE] r ON r.role_id=e.role_id "
                + "WHERE e.employee_id=? AND r.role_name='ADMIN'")) {
            ps.setInt(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Chỉ Admin được tiếp nhận yêu cầu.");
            }
        }
        return employeeId;
    }

    public boolean request(int actorAccountId, int orderId, int variantId) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            if (c == null) throw new SQLException("Không kết nối được cơ sở dữ liệu.");
            c.setAutoCommit(false);
            try {
                int employeeId = new OrderWorkflowDAO().requireOrderEmployeeId(c, actorAccountId);
                SkuAssignmentDAO.Group group = new SkuAssignmentDAO().load(c, actorAccountId, orderId, true)
                        .stream().filter(g -> g.getVariantId() == variantId).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Biến thể không thuộc đơn hàng."));
                if (!group.isStockShort()) throw new IllegalArgumentException("Biến thể hiện không thiếu hàng hoặc SKU.");
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT 1 FROM dbo.NOTIFICATION WITH (UPDLOCK,HOLDLOCK) WHERE order_id=? AND variant_id=? AND is_read=0")) {
                    ps.setInt(1, orderId); ps.setInt(2, variantId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) { c.commit(); return false; }
                    }
                }
                String title = "Thiếu hàng cho đơn #" + orderId;
                String message = "Biến thể #" + variantId + " · " + group.getName() + " · Cần " + group.getQuantity() + " sản phẩm.";
                if (message.length() > 500) message = message.substring(0, 500);
                String admins = "SELECT e.employee_id FROM dbo.EMPLOYEE e JOIN dbo.[ROLE] r ON r.role_id=e.role_id "
                        + "WHERE r.role_name='ADMIN' AND e.is_active=1 AND e.deleted_at IS NULL";
                try (PreparedStatement ps = c.prepareStatement(admins); ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new IllegalArgumentException("Không có Admin đang hoạt động để nhận thông báo.");
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE dbo.NOTIFICATION SET is_read=0,requested_by_employee_id=?,title=?,message=?,created_at=SYSDATETIME() "
                        + "WHERE order_id=? AND variant_id=? AND employee_id IN (" + admins + ")")) {
                    ps.setInt(1, employeeId); ps.setNString(2, title); ps.setNString(3, message);
                    ps.setInt(4, orderId); ps.setInt(5, variantId); ps.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO dbo.NOTIFICATION(employee_id,variant_id,requested_by_employee_id,order_id,title,message) "
                        + "SELECT a.employee_id,?,?,?,?,? FROM (" + admins + ") a WHERE NOT EXISTS "
                        + "(SELECT 1 FROM dbo.NOTIFICATION n WHERE n.employee_id=a.employee_id AND n.order_id=? AND n.variant_id=?)")) {
                    ps.setInt(1, variantId); ps.setInt(2, employeeId); ps.setInt(3, orderId);
                    ps.setNString(4, title); ps.setNString(5, message); ps.setInt(6, orderId); ps.setInt(7, variantId);
                    ps.executeUpdate();
                }
                c.commit(); return true;
            } catch (SQLException | RuntimeException ex) { c.rollback(); throw ex; }
        }
    }

    public List<Map<String,Object>> list(int accountId) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            int employeeId = requireAdmin(c, accountId);
            String sql = "SELECT n.notification_id AS request_id,n.order_id,n.variant_id, "
                    + "COALESCE(q.quantity,0) AS order_quantity,n.created_at AS requested_at, "
                    + "CASE WHEN n.is_read=0 THEN 'PENDING' ELSE 'ACKNOWLEDGED' END AS status, "
                    + "p.product_name,e.full_name FROM dbo.NOTIFICATION n "
                    + "JOIN dbo.PRODUCT_VARIANT v ON v.variant_id=n.variant_id "
                    + "JOIN dbo.PRODUCT p ON p.product_id=v.product_id "
                    + "JOIN dbo.EMPLOYEE e ON e.employee_id=n.requested_by_employee_id "
                    + "OUTER APPLY (SELECT SUM(op.quantity) AS quantity FROM dbo.ORDER_PRODUCT op "
                    + "JOIN dbo.PRODUCT_SKU s ON s.sku_id=op.sku_id WHERE op.order_id=n.order_id AND s.variant_id=n.variant_id) q "
                    + "WHERE n.employee_id=? AND n.variant_id IS NOT NULL ORDER BY n.is_read,n.created_at DESC,n.notification_id DESC";
            List<Map<String,Object>> result = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, employeeId);
                try (ResultSet rs = ps.executeQuery()) {
                    ResultSetMetaData meta = rs.getMetaData();
                    while (rs.next()) {
                        Map<String,Object> row = new LinkedHashMap<>();
                        for (int i = 1; i <= meta.getColumnCount(); i++) row.put(meta.getColumnLabel(i), rs.getObject(i));
                        result.add(row);
                    }
                }
            }
            return result;
        }
    }

    public int pendingCount(int accountId) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            int employeeId = requireAdmin(c, accountId);
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM dbo.NOTIFICATION WHERE employee_id=? AND variant_id IS NOT NULL AND is_read=0")) {
                ps.setInt(1, employeeId);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
            }
        }
    }

    public void acknowledge(int accountId, int requestId) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            int employeeId = requireAdmin(c, accountId);
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE dbo.NOTIFICATION SET is_read=1 WHERE notification_id=? AND employee_id=? AND variant_id IS NOT NULL AND is_read=0")) {
                ps.setInt(1, requestId); ps.setInt(2, employeeId);
                if (ps.executeUpdate() != 1) throw new IllegalArgumentException("Yêu cầu không còn chờ tiếp nhận.");
            }
        }
    }
}
