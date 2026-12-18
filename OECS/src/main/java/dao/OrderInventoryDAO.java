package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

public final class OrderInventoryDAO {

    /**
     * UC-8.1 (BR-25, BR-41) reserves variant quantities inside the order transaction without
     * reducing physical stock.
     */
    public void reserve(Connection connection, int orderId) throws SQLException {
        apply(connection, orderId, "RESERVE", null);
    }

    /**
     * BR-18 and BR-26 release outstanding reservations for expired or cancelled orders without
     * increasing physical stock.
     */
    public void releaseReservation(Connection connection, int orderId) throws SQLException {
        apply(connection, orderId, "RELEASE", null);
    }

    /**
     * BR-23 and BR-41 reduce physical and reserved quantities together once at confirmation.
     */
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
            ps.setNString(1, "Đơn hàng #" + orderId);
            ps.setNString(2, "Xuất kho xác nhận đơn hàng #" + orderId);
            ps.setNString(3, "Xuất kho giao đơn hàng #" + orderId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * UC-8.4 (BR-26) restores a recorded stock deduction in the same transaction as the
     * cancellation.
     */
    public void restore(Connection connection, int orderId, int employeeId) throws SQLException {
        if (!wasDeducted(connection, orderId)) {
            throw new SQLException("Đơn hàng chưa có biến động trừ kho để hoàn lại.");
        }
        apply(connection, orderId, "IN", employeeId);
    }

    /**
     * BR-41 and BR-43 lock the order and its variants, reject duplicate movements and record each
     * balance change in the caller's transaction.
     */
    private void apply(Connection c, int orderId, String type, Integer employeeId)
            throws SQLException {
        if (c == null || c.getAutoCommit() || orderId <= 0) {
            throw new SQLException("Thao tác kho cần mã đơn hợp lệ và transaction.");
        }
        String orderSql = "SELECT order_status, stock_restored_at FROM dbo.[ORDER] "
                + "WITH (UPDLOCK,HOLDLOCK) WHERE order_id=?";
        try (PreparedStatement ps = c.prepareStatement(orderSql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || (rs.getTimestamp("stock_restored_at") != null && !"IN".equals(type))) {
                    throw new SQLException("Đơn không tồn tại hoặc đã hoàn kho.");
                }
                String status = rs.getString("order_status");
                boolean valid = "RESERVE".equals(type)
                        ? "PENDING_PAYMENT".equals(status) || "PENDING_CONFIRMATION".equals(status)
                        : "RELEASE".equals(type)
                        ? "CANCELLED".equals(status) || "EXPIRED".equals(status)
                        : "IN".equals(type) ? "CANCELLED".equals(status)
                        : "OUT".equals(type) && "PENDING_CONFIRMATION".equals(status);
                if (!valid) throw new SQLException("Trạng thái đơn không phù hợp với " + type);
            }
        }

        String note = "Đơn hàng #" + orderId;
        String read = "SELECT v.stock_quantity,v.reserved_quantity,v.defective_quantity "
                + "FROM dbo.PRODUCT_VARIANT v WITH (UPDLOCK,HOLDLOCK) WHERE v.variant_id=? ";
        // BR-08 applies to new reservations. Existing orders can still be fulfilled or cancelled.
        if ("RESERVE".equals(type)) {
            read += "AND v.is_active=1 AND EXISTS (SELECT 1 "
                    + "FROM dbo.PRODUCT p WITH (HOLDLOCK), dbo.CATEGORY ct WITH (HOLDLOCK), "
                    + "dbo.BRAND b WITH (HOLDLOCK) "
                    + "WHERE ct.category_id=p.category_id AND b.brand_id=p.brand_id "
                    + "AND p.product_id=v.product_id AND p.is_active=1 AND p.is_archived=0 "
                    + "AND ct.is_active=1 AND b.is_active=1) "
                    + "AND EXISTS (SELECT 1 FROM dbo.PRODUCT_SKU s WITH (HOLDLOCK) "
                    + "WHERE s.variant_id=v.variant_id AND s.is_active=1) ";
        }
        String duplicate = "SELECT TOP (1) 1 FROM dbo.INVENTORY_MOVEMENT "
                + "WHERE variant_id=? AND movement_type=? AND note=?";
        String update = "UPDATE dbo.PRODUCT_VARIANT SET stock_quantity=?,reserved_quantity=? "
                + "WHERE variant_id=? AND stock_quantity=? AND reserved_quantity=? AND defective_quantity=?";
        Map<Integer,Integer> items = getOrderVariants(c, orderId);
        try (PreparedStatement lock = c.prepareStatement(read);
             PreparedStatement check = c.prepareStatement(duplicate);
             PreparedStatement write = c.prepareStatement(update)) {
            for (Map.Entry<Integer,Integer> item : items.entrySet()) {
                int id = item.getKey(), quantity = item.getValue();
                int stock, reserved, defective;
                lock.setInt(1, id);
                try (ResultSet rs = lock.executeQuery()) {
                    if (!rs.next()) throw new IllegalArgumentException("Phiên bản #" + id + " không còn hợp lệ.");
                    stock = rs.getInt("stock_quantity");
                    reserved = rs.getInt("reserved_quantity");
                    defective = rs.getInt("defective_quantity");
                }
                check.setInt(1, id);
                check.setString(2, type);
                check.setNString(3, note);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) throw new SQLException("Biến động đã được ghi cho " + note);
                }
                int[] next = balance(type, stock, reserved, defective, quantity);
                write.setInt(1, next[0]);
                write.setInt(2, next[1]);
                write.setInt(3, id);
                write.setInt(4, stock);
                write.setInt(5, reserved);
                write.setInt(6, defective);
                if (write.executeUpdate() != 1) throw new SQLException("Tồn kho đã thay đổi.");
                InventoryMovementHelper.record(c, id, type, stock, next[0],
                        reserved, next[1], defective, defective, note, employeeId);
            }
        }
        if ("RELEASE".equals(type)) {
            String sql = "UPDATE dbo.[ORDER] SET stock_restored_at=SYSUTCDATETIME() "
                    + "WHERE order_id=? AND stock_restored_at IS NULL AND order_status IN ('CANCELLED','EXPIRED')";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, orderId);
                if (ps.executeUpdate()!=1) throw new SQLException("Không thể xác nhận giải phóng giữ chỗ.");
            }
        }
    }

    /**
     * BR-41 defines the next physical and reserved quantities while keeping defective
     * units unavailable and all balances nonnegative.
     */
    static int[] balance(String type, int stock, int reserved, int defective, int quantity) {
        if (quantity <= 0 || reserved < 0 || defective < 0 || (long) reserved + defective > stock) {
            throw new IllegalArgumentException("Số lượng tồn kho không hợp lệ.");
        }
        switch (type) {
            case "RESERVE":
                if (quantity > stock - reserved - defective)
                    throw new IllegalArgumentException("Không đủ hàng khả dụng để giữ chỗ.");
                return new int[]{stock, reserved + quantity};
            case "IN":
                if ((long) stock + quantity > Integer.MAX_VALUE)
                    throw new IllegalArgumentException("Số lượng tồn kho vượt giới hạn.");
                return new int[]{stock + quantity, reserved};
            case "RELEASE":
            case "OUT":
            case "SHIPPING":
                if (quantity > reserved)
                    throw new IllegalArgumentException("Không đủ hàng đã giữ chỗ.");
                return new int[]{"RELEASE".equals(type) ? stock : stock - quantity, reserved - quantity};
            default:
                throw new IllegalArgumentException("Biến động đơn hàng không hợp lệ.");
        }
    }

    /**
     * Retrieves the total ordered quantity for each product variant.
     * Variants are processed in a consistent order to reduce deadlock risk.
     */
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
