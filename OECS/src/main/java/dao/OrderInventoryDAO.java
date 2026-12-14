package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

public final class OrderInventoryDAO {

    /**
     * BR-57: Reserve available stock when an order is placed.
     * Physical stock remains unchanged.
     */
    public void reserve(Connection connection, int orderId)
            throws SQLException {

        changeReservation(connection, orderId, true);
    }

    /**
     * BR-60: Release reserved stock when an order is cancelled
     * before shipping.
     */
    public void releaseReservation(Connection connection, int orderId)
            throws SQLException {

        changeReservation(connection, orderId, false);
    }

    /**
     * Updates reserved quantities and prevents negative inventory.
     */
    private void changeReservation(Connection connection, int orderId,
            boolean reserve) throws SQLException {

        Map<Integer, Integer> items = getOrderVariants(connection, orderId);

        String sql;

        if (reserve) {

            sql = "UPDATE dbo.PRODUCT_VARIANT "
                    + "SET reserved_quantity = reserved_quantity + ? "
                    + "WHERE variant_id = ? "
                    + "AND stock_quantity - reserved_quantity >= ? "
                    + "AND is_active = 1 "
                    + "AND product_id IN ( "
                    + "    SELECT product_id FROM dbo.PRODUCT "
                    + "    WHERE is_active = 1 "
                    + "    AND category_id IN ( "
                    + "        SELECT category_id FROM dbo.CATEGORY "
                    + "        WHERE is_active = 1 "
                    + "    ) "
                    + "    AND brand_id IN ( "
                    + "        SELECT brand_id FROM dbo.BRAND "
                    + "        WHERE is_active = 1 "
                    + "    ) "
                    + ")";

        } else {

            sql = "UPDATE dbo.PRODUCT_VARIANT "
                    + "SET reserved_quantity = reserved_quantity - ? "
                    + "WHERE variant_id = ? "
                    + "AND reserved_quantity >= ?";
        }

        try (PreparedStatement ps = connection.prepareStatement(sql)) {

            for (Map.Entry<Integer, Integer> item : items.entrySet()) {

                int variantId = item.getKey();
                int quantity = item.getValue();

                ps.setInt(1, quantity);
                ps.setInt(2, variantId);
                ps.setInt(3, quantity);

                if (ps.executeUpdate() != 1) {

                    if (reserve) {
                        throw new IllegalArgumentException(
                                "Biến thể #" + variantId
                                + " không đủ hàng hoặc đã ngừng bán."
                        );
                    }

                    throw new SQLException(
                            "Không đủ hàng đang giữ cho biến thể #"
                            + variantId
                    );
                }
            }
        }
    }

    /**
     * BR-58: Deduct physical and reserved stock when the order
     * transitions from PACKING to SHIPPING.
     * Record the inventory movement in the same transaction.
     */
    public void deduct(Connection connection, int orderId,
            Integer employeeId) throws SQLException {

        Map<Integer, Integer> items = getOrderVariants(connection, orderId);

        String sql = "UPDATE dbo.PRODUCT_VARIANT "
                + "SET stock_quantity = stock_quantity - ?, "
                + "reserved_quantity = reserved_quantity - ? "
                + "WHERE variant_id = ? "
                + "AND stock_quantity >= ? "
                + "AND reserved_quantity >= ? "
                + "AND is_active = 1 "
                + "AND product_id IN ( "
                + "    SELECT product_id FROM dbo.PRODUCT "
                + "    WHERE is_active = 1 "
                + ")";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {

            for (Map.Entry<Integer, Integer> item : items.entrySet()) {

                int variantId = item.getKey();
                int quantity = item.getValue();

                ps.setInt(1, quantity);
                ps.setInt(2, quantity);
                ps.setInt(3, variantId);
                ps.setInt(4, quantity);
                ps.setInt(5, quantity);

                if (ps.executeUpdate() != 1) {
                    throw new SQLException(
                            "Không thể xuất kho biến thể #" + variantId
                    );
                }

                InventoryMovementHelper.recordAfterDelta(
                        connection,
                        variantId,
                        -quantity,
                        "OUT",
                        "Xuất kho giao đơn hàng #" + orderId,
                        employeeId
                );
            }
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
                + "FROM dbo.ORDER_PRODUCT op "
                + "JOIN dbo.PRODUCT_SKU s ON op.sku_id = s.sku_id "
                + "WHERE op.order_id = ? "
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