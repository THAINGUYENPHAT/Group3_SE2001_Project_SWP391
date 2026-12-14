package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class OrderInventoryDAO {

    public void reserve(
            Connection connection,
            int orderId) throws SQLException {

        changeReservation(connection, orderId, true);
    }

    public void releaseReservation(
            Connection connection,
            int orderId) throws SQLException {

        changeReservation(connection, orderId, false);
    }

    public void deduct(
            Connection connection,
            int orderId)
            throws SQLException {

        deduct(connection, orderId, null);
    }

    public void deduct(
            Connection connection,
            int orderId,
            Integer employeeId)
            throws SQLException {

        adjust(connection, orderId, true, employeeId);
    }

    public void restore(
            Connection connection,
            int orderId)
            throws SQLException {

        restore(connection, orderId, null);
    }

    public void restore(
            Connection connection,
            int orderId,
            Integer employeeId)
            throws SQLException {

        adjust(connection, orderId, false, employeeId);
    }

    // DB mới luôn hỗ trợ reserved_quantity.
    public boolean usesReservations(
            Connection connection) throws SQLException {

        return true;
    }

    // Lấy tổng số lượng theo Variant.
    private List<long[]> getOrderVariants(
            Connection connection,
            int orderId) throws SQLException {

        if (connection.getAutoCommit()) {

            throw new SQLException(
                    "Thao tác kho phải nằm trong Transaction."
            );
        }

        String sql
                = "SELECT s.variant_id, "
                + "SUM(CAST(op.quantity AS BIGINT)) AS qty "
                + "FROM dbo.ORDER_PRODUCT op "
                + "INNER JOIN dbo.PRODUCT_SKU s "
                + "ON op.sku_id = s.sku_id "
                + "WHERE op.order_id = ? "
                + "GROUP BY s.variant_id "
                + "ORDER BY s.variant_id";

        List<long[]> items = new ArrayList<>();

        try (PreparedStatement ps
                = connection.prepareStatement(sql)) {

            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    long quantity = rs.getLong("qty");

                    if (quantity <= 0
                            || quantity > Integer.MAX_VALUE) {

                        throw new SQLException(
                                "Số lượng trong đơn không hợp lệ."
                        );
                    }

                    items.add(new long[]{
                        rs.getInt("variant_id"),
                        quantity
                    });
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

    // Giữ chỗ hoặc giải phóng giữ chỗ.
    private void changeReservation(
            Connection connection,
            int orderId,
            boolean reserve)
            throws SQLException {

        List<long[]> items
                = getOrderVariants(connection, orderId);

        String sql;

        if (reserve) {

            sql = "UPDATE dbo.PRODUCT_VARIANT "
                    + "SET reserved_quantity = reserved_quantity + ? "
                    + "WHERE variant_id = ? "
                    + "AND stock_quantity - reserved_quantity >= ? "
                    + "AND is_active = 1 "
                    + "AND EXISTS ( "
                    + "SELECT 1 FROM dbo.PRODUCT p "
                    + "INNER JOIN dbo.CATEGORY c "
                    + "ON p.category_id = c.category_id "
                    + "INNER JOIN dbo.BRAND b "
                    + "ON p.brand_id = b.brand_id "
                    + "WHERE p.product_id = PRODUCT_VARIANT.product_id "
                    + "AND p.is_active = 1 "
                    + "AND c.is_active = 1 "
                    + "AND b.is_active = 1)";

        } else {

            sql = "UPDATE dbo.PRODUCT_VARIANT "
                    + "SET reserved_quantity = reserved_quantity - ? "
                    + "WHERE variant_id = ? "
                    + "AND reserved_quantity >= ?";
        }

        try (PreparedStatement ps
                = connection.prepareStatement(sql)) {

            for (long[] item : items) {

                int variantId = (int) item[0];
                int quantity = (int) item[1];

                ps.setInt(1, quantity);
                ps.setInt(2, variantId);
                ps.setInt(3, quantity);

                if (ps.executeUpdate() != 1) {

                    throw new IllegalArgumentException(
                            "Variant #" + variantId
                            + (reserve
                                    ? " không đủ hàng khả dụng hoặc đã ngừng bán."
                                    : " không đủ số lượng giữ chỗ.")
                    );
                }
            }
        }
    }

    // Trừ tồn thực tế hoặc hoàn kho.
    private void adjust(
            Connection connection,
            int orderId,
            boolean deduct,
            Integer employeeId)
            throws SQLException {

        List<long[]> items
                = getOrderVariants(connection, orderId);

        String sql;

        if (deduct) {

            sql = "UPDATE dbo.PRODUCT_VARIANT "
                    + "SET stock_quantity = stock_quantity - ?, "
                    + "reserved_quantity = reserved_quantity - ? "
                    + "WHERE variant_id = ? "
                    + "AND stock_quantity >= ? "
                    + "AND reserved_quantity >= ? "
                    + "AND is_active = 1 "
                    + "AND EXISTS ( "
                    + "SELECT 1 FROM dbo.PRODUCT p "
                    + "WHERE p.product_id = PRODUCT_VARIANT.product_id "
                    + "AND p.is_active = 1)";

        } else {

            sql = "UPDATE dbo.PRODUCT_VARIANT "
                    + "SET stock_quantity = stock_quantity + ? "
                    + "WHERE variant_id = ? "
                    + "AND stock_quantity <= 2147483647 - ?";
        }

        try (PreparedStatement ps
                = connection.prepareStatement(sql)) {

            for (long[] item : items) {

                int variantId = (int) item[0];
                int quantity = (int) item[1];

                if (deduct) {

                    ps.setInt(1, quantity);
                    ps.setInt(2, quantity);
                    ps.setInt(3, variantId);
                    ps.setInt(4, quantity);
                    ps.setInt(5, quantity);

                } else {

                    ps.setInt(1, quantity);
                    ps.setInt(2, variantId);
                    ps.setInt(3, quantity);
                }

                if (ps.executeUpdate() != 1) {

                    throw new SQLException(
                            "Không thể cập nhật tồn kho Variant #"
                            + variantId
                    );
                }

                InventoryMovementHelper.recordAfterDelta(
                        connection,
                        variantId,
                        deduct ? -quantity : quantity,
                        deduct ? "OUT" : "IN",
                        (deduct
                                ? "Xác nhận đơn hàng #"
                                : "Hoàn kho đơn hàng #")
                        + orderId,
                        employeeId
                );
            }
        }
    }
}
