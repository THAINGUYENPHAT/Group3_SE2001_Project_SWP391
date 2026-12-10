package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Arrays;

public final class InventoryMovementHelper {

    private InventoryMovementHelper() {
    }

    public static void record(
            Connection conn,
            int variantId,
            String movementType,
            int before,
            int after,
            String note,
            Integer actorEmployeeId)
            throws SQLException {

        if (conn == null
                || variantId <= 0
                || before < 0
                || after < 0) {

            throw new IllegalArgumentException(
                    "Thông tin biến động kho không hợp lệ."
            );
        }

        if (!Arrays.asList(
                "OPENING", "IN", "OUT", "SET", "SYSTEM"
        ).contains(movementType)) {

            throw new IllegalArgumentException(
                    "Loại biến động kho không hợp lệ."
            );
        }

        if (note != null && note.length() > 500) {

            throw new IllegalArgumentException(
                    "Ghi chú không được vượt quá 500 ký tự."
            );
        }

        String sql
                = "INSERT INTO dbo.INVENTORY_MOVEMENT "
                + "(variant_id, movement_type, quantity_delta, "
                + "quantity_before, quantity_after, "
                + "note, actor_employee_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps =
                conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);
            ps.setString(2, movementType);
            ps.setInt(3, after - before);
            ps.setInt(4, before);
            ps.setInt(5, after);
            ps.setNString(6, note);

            if (actorEmployeeId == null) {

                ps.setNull(7, Types.INTEGER);

            } else {

                ps.setInt(7, actorEmployeeId);
            }

            if (ps.executeUpdate() != 1) {

                throw new SQLException(
                        "Không thể lưu lịch sử biến động kho."
                );
            }
        }
    }

    public static void recordAfterDelta(
            Connection conn,
            int variantId,
            int delta,
            String movementType,
            String note,
            Integer actorEmployeeId)
            throws SQLException {

        String sql
                = "SELECT stock_quantity "
                + "FROM dbo.PRODUCT_VARIANT "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE variant_id = ?";

        int after;

        try (PreparedStatement ps =
                conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    throw new SQLException(
                            "Không tìm thấy Variant #" + variantId
                    );
                }

                after = rs.getInt("stock_quantity");
            }
        }

        long before = (long) after - delta;

        if (before < 0 || before > Integer.MAX_VALUE) {

            throw new SQLException(
                    "Số tồn kho trước đó không hợp lệ."
            );
        }

        record(
                conn,
                variantId,
                movementType,
                (int) before,
                after,
                note,
                actorEmployeeId
        );
    }
}