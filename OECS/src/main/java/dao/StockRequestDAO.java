package dao;

import db.DBContext;
import java.sql.*;
import java.util.*;

public final class StockRequestDAO {
    public boolean request(int actorAccountId, int orderId, int variantId) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            if (c == null) throw new SQLException("Không có kết nối cơ sở dữ liệu.");
            c.setAutoCommit(false);
            try {
                int employeeId = new OrderWorkflowDAO().requireOrderEmployeeId(c, actorAccountId);
                SkuAssignmentDAO.Group group = new SkuAssignmentDAO().load(c, actorAccountId, orderId, true)
                        .stream().filter(g -> g.getVariantId() == variantId).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Biến thể không thuộc đơn hàng."));
                if (!group.isStockShort()) {
                    throw new IllegalArgumentException("Biến thể hiện không thiếu hàng hoặc SKU khả dụng.");
                }
                Integer existing = null;
                String find = "SELECT request_id, status FROM dbo.STOCK_REPLENISHMENT_REQUEST WITH (UPDLOCK,HOLDLOCK) "
                        + "WHERE order_id=? AND variant_id=?";
                try (PreparedStatement ps = c.prepareStatement(find)) {
                    ps.setInt(1, orderId);
                    ps.setInt(2, variantId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            if ("PENDING".equals(rs.getString("status"))) {
                                c.commit();
                                return false;
                            }
                            existing = rs.getInt("request_id");
                        }
                    }
                }
                String sql = existing == null
                        ? "INSERT INTO dbo.STOCK_REPLENISHMENT_REQUEST "
                        + "(order_id,variant_id,order_quantity,requested_by_employee_id) VALUES (?,?,?,?)"
                        : "UPDATE dbo.STOCK_REPLENISHMENT_REQUEST SET order_quantity=?, requested_by_employee_id=?, "
                        + "requested_at=SYSUTCDATETIME(), status='PENDING', acknowledged_by_employee_id=NULL, "
                        + "acknowledged_at=NULL WHERE request_id=?";
                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    if (existing == null) {
                        ps.setInt(1, orderId); ps.setInt(2, variantId);
                        ps.setInt(3, group.getQuantity()); ps.setInt(4, employeeId);
                    } else {
                        ps.setInt(1, group.getQuantity()); ps.setInt(2, employeeId); ps.setInt(3, existing);
                    }
                    ps.executeUpdate();
                }
                c.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    private int requireAdmin(Connection c, int accountId) throws SQLException {
        int employeeId = new OrderWorkflowDAO().requireOrderEmployeeId(c, accountId);
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT 1 FROM dbo.EMPLOYEE e, dbo.[ROLE] r "
                + "WHERE e.employee_id=? AND r.role_id=e.role_id AND r.role_name='ADMIN'")) {
            ps.setInt(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Chỉ Admin được tiếp nhận yêu cầu.");
            }
        }
        return employeeId;
    }

    public List<Map<String, Object>> list(int accountId) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            if (c == null) throw new SQLException("Không có kết nối cơ sở dữ liệu.");
            requireAdmin(c, accountId);
            String sql = "SELECT q.request_id,q.order_id,q.variant_id,q.order_quantity,q.requested_at,q.status, "
                    + "q.acknowledged_at,p.product_name,v.stock_quantity,v.defective_quantity,e.full_name "
                    + "FROM dbo.STOCK_REPLENISHMENT_REQUEST q, dbo.PRODUCT_VARIANT v, dbo.PRODUCT p, dbo.EMPLOYEE e "
                    + "WHERE q.variant_id=v.variant_id AND v.product_id=p.product_id "
                    + "AND q.requested_by_employee_id=e.employee_id "
                    + "ORDER BY CASE WHEN q.status='PENDING' THEN 0 ELSE 1 END, q.requested_at DESC";
            List<Map<String, Object>> result = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData meta = rs.getMetaData();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= meta.getColumnCount(); i++) row.put(meta.getColumnLabel(i), rs.getObject(i));
                    result.add(row);
                }
            }
            return result;
        }
    }

    public int pendingCount(int accountId) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            if (c == null) throw new SQLException("Không có kết nối cơ sở dữ liệu.");
            requireAdmin(c, accountId);
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM dbo.STOCK_REPLENISHMENT_REQUEST WHERE status='PENDING'");
                    ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public void acknowledge(int accountId, int requestId) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            if (c == null) throw new SQLException("Không có kết nối cơ sở dữ liệu.");
            int employeeId = requireAdmin(c, accountId);
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE dbo.STOCK_REPLENISHMENT_REQUEST SET status='ACKNOWLEDGED', "
                    + "acknowledged_by_employee_id=?, acknowledged_at=SYSUTCDATETIME() "
                    + "WHERE request_id=? AND status='PENDING'")) {
                ps.setInt(1, employeeId); ps.setInt(2, requestId);
                if (ps.executeUpdate() != 1) throw new IllegalArgumentException("Yêu cầu không còn chờ tiếp nhận.");
            }
        }
    }
}
