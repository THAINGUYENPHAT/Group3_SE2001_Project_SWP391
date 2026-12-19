package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

public final class OrderInventoryDAO {

    /** Deduct physical stock only on confirmation. */
    public void deduct(Connection connection, int orderId, Integer employeeId) throws SQLException {
        if (wasDeducted(connection, orderId)) {
            throw new SQLException("Đơn hàng đã được trừ kho.");
        }
        apply(connection, orderId, "OUT", employeeId);
    }

    /** Recognize approval deductions and movements from the former dispatch rule. */
    public boolean wasDeducted(Connection connection, int orderId) throws SQLException {
        if (connection == null || connection.getAutoCommit() || orderId <= 0) {
            throw new SQLException("Kiểm tra kho cần mã đơn hợp lệ và transaction.");
        }
        String sql = "SELECT TOP (1) 1 FROM dbo.INVENTORY_MOVEMENT "
                + "WHERE quantity_delta < 0 AND ((movement_type IN ('OUT','SHIPPING') AND note=?) "
                + "OR (movement_type='OUT' AND note IN (?,?)))";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setNString(1, "ORDER#" + orderId);
            ps.setNString(2, "Xuất kho xác nhận đơn hàng #" + orderId);
            ps.setNString(3, "Xuất kho giao đơn hàng #" + orderId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * UC-08.4 (BR-19) restores a recorded stock deduction in the same transaction as the
     * cancellation.
     */
    public void restore(Connection connection, int orderId, int employeeId) throws SQLException {
        if (!wasDeducted(connection, orderId)) {
            throw new SQLException("Đơn hàng chưa có biến động trừ kho để hoàn lại.");
        }
        apply(connection, orderId, "IN", employeeId);
    }

    /**
     * BR-28 and BR-29 lock the order and its variants, reject duplicate movements and record each
     * balance change in the caller's transaction.
     */
    private void apply(Connection c, int orderId, String type, Integer employeeId) throws SQLException {
        if (c == null || c.getAutoCommit() || orderId <= 0) throw new SQLException("Transaction không hợp lệ.");
        String orderSql = "SELECT order_status FROM dbo.[ORDER] WITH (UPDLOCK,HOLDLOCK) WHERE order_id=?";
        try (PreparedStatement ps = c.prepareStatement(orderSql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Không tìm thấy đơn hàng.");
                String status = rs.getString(1);
                if (!("OUT".equals(type) && "PENDING_CONFIRMATION".equals(status))
                        && !("IN".equals(type) && "CANCELLED".equals(status)))
                    throw new SQLException("Trạng thái đơn không phù hợp với thao tác kho.");
            }
        }
        String note = "ORDER#" + orderId;
        String read = "SELECT stock_quantity,defective_quantity FROM dbo.PRODUCT_VARIANT WITH (UPDLOCK,HOLDLOCK) WHERE variant_id=?";
        String duplicate = "SELECT 1 FROM dbo.INVENTORY_MOVEMENT WHERE variant_id=? AND movement_type=? AND note=?";
        String update = "UPDATE dbo.PRODUCT_VARIANT SET stock_quantity=? WHERE variant_id=? AND stock_quantity=? AND defective_quantity=?";
        Map<Integer,Integer> items = getOrderVariants(c, orderId);
        try (PreparedStatement lock = c.prepareStatement(read); PreparedStatement check = c.prepareStatement(duplicate);
                PreparedStatement write = c.prepareStatement(update)) {
            for (Map.Entry<Integer,Integer> item : items.entrySet()) {
                int id = item.getKey(), quantity = item.getValue(), stock, defective;
                lock.setInt(1, id);
                try (ResultSet rs = lock.executeQuery()) {
                    if (!rs.next()) throw new IllegalArgumentException("Biến thể không tồn tại.");
                    stock = rs.getInt(1); defective = rs.getInt(2);
                }
                check.setInt(1, id); check.setString(2, type); check.setNString(3, note);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) throw new SQLException("Biến động kho đã được ghi.");
                }
                int next = balance(type, stock, defective, quantity);
                write.setInt(1, next); write.setInt(2, id); write.setInt(3, stock); write.setInt(4, defective);
                if (write.executeUpdate() != 1) throw new SQLException("Tồn kho đã thay đổi.");
                InventoryMovementHelper.record(c, id, type, stock, next, null, null, defective, defective, note, employeeId);
            }
        }
    }

    static int balance(String type, int stock, int defective, int quantity) {
        if (quantity <= 0 || defective < 0 || stock < defective)
            throw new IllegalArgumentException("Tồn kho không hợp lệ.");
        if ("OUT".equals(type)) {
            if (quantity > stock - defective) throw new IllegalArgumentException("Không đủ hàng khả dụng để xác nhận đơn.");
            return stock - quantity;
        }
        if ("IN".equals(type) && (long) stock + quantity <= Integer.MAX_VALUE) return stock + quantity;
        throw new IllegalArgumentException("Biến động kho không hợp lệ.");
    }

    private Map<Integer, Integer> getOrderVariants(Connection connection,
            int orderId) throws SQLException {

        if (connection == null || connection.getAutoCommit()) {
            throw new SQLException(
                    "Thao tác kho phải nằm trong transaction."
            );
        }

        String sql = "SELECT s.variant_id, "
                + "SUM(CAST(op.quantity AS BIGINT)) AS qty "
                + "FROM dbo.ORDER_PRODUCT op, dbo.PRODUCT_SKU s "
                + "WHERE op.sku_id = s.sku_id "
                + "AND op.order_id = ? "
                + "GROUP BY s.variant_id "
                + "ORDER BY s.variant_id";

        Map<Integer, Integer> items = new LinkedHashMap<>();

        try (PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    long quantity = rs.getLong("qty");

                    if (quantity <= 0 || quantity > Integer.MAX_VALUE) {
                        throw new SQLException(
                                "Số lượng trong đơn không hợp lệ."
                        );
                    }

                    items.put(
                            rs.getInt("variant_id"),
                            (int) quantity
                    );
                }
            }
        }

        if (items.isEmpty()) {
            throw new SQLException(
                    "Đơn hàng không có sản phẩm."
            );
        }

        return items;
    }
}
