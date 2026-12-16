package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Set;

public final class InventoryMovementHelper {

    private InventoryMovementHelper() {
    }

    // =====================================================
    // BR-69: SUPPORTED INVENTORY MOVEMENTS
    // =====================================================
    private static final Set<String> TYPES = Set.of(
            "OPENING",
            "IN",
            "OUT",
            "SET",
            "SYSTEM",
            "RESERVE",
            "RELEASE",
            "SHIPPING",
            "RETURN_GOOD",
            "RETURN_DEFECTIVE",
            "MARK_DEFECTIVE",
            "RESTORE_DEFECTIVE",
            "SUPPLIER_RETURN"
    );

    // =====================================================
    // 1. RECORD MOVEMENT - EXISTING MODULES
    // =====================================================
    public static void record(
            Connection conn,
            int variantId,
            String movementType,
            int before,
            int after,
            String note,
            Integer actorEmployeeId)
            throws SQLException {

        record(
                conn,
                variantId,
                movementType,
                before,
                after,
                null,
                null,
                null,
                null,
                note,
                actorEmployeeId
        );
    }

    // =====================================================
    // 2. RECORD FULL INVENTORY MOVEMENT
    // =====================================================
    public static void record(
            Connection conn,
            int variantId,
            String movementType,
            int before,
            int after,
            Integer reservedBefore,
            Integer reservedAfter,
            Integer defectiveBefore,
            Integer defectiveAfter,
            String note,
            Integer actorEmployeeId)
            throws SQLException {

        if (conn == null
                || variantId <= 0
                || movementType == null
                || !TYPES.contains(movementType)) {

            throw new IllegalArgumentException(
                    "Thông tin biến động kho không hợp lệ."
            );
        }

        if (note != null && note.length() > 500) {

            throw new IllegalArgumentException(
                    "Ghi chú không được vượt quá 500 ký tự."
            );
        }

        // BR-59: Validate inventory balances.
        validateBalance(
                before,
                reservedBefore,
                defectiveBefore
        );

        validateBalance(
                after,
                reservedAfter,
                defectiveAfter
        );

        String sql
                = "INSERT INTO dbo.INVENTORY_MOVEMENT "
                + "(variant_id, "
                + "movement_type, "
                + "quantity_delta, "
                + "quantity_before, "
                + "quantity_after, "
                + "reserved_before, "
                + "reserved_after, "
                + "defective_before, "
                + "defective_after, "
                + "note, "
                + "actor_employee_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);

            ps.setString(2, movementType);

            ps.setInt(3, after - before);

            ps.setInt(4, before);

            ps.setInt(5, after);

            ps.setObject(
                    6,
                    reservedBefore,
                    Types.INTEGER
            );

            ps.setObject(
                    7,
                    reservedAfter,
                    Types.INTEGER
            );

            ps.setObject(
                    8,
                    defectiveBefore,
                    Types.INTEGER
            );

            ps.setObject(
                    9,
                    defectiveAfter,
                    Types.INTEGER
            );

            ps.setNString(10, note);

            ps.setObject(
                    11,
                    actorEmployeeId,
                    Types.INTEGER
            );

            if (ps.executeUpdate() != 1) {

                throw new SQLException(
                        "Không thể lưu lịch sử biến động kho."
                );
            }
        }
    }

    // =====================================================
    // 3. BR-55, BR-56, BR-59: VALIDATE STOCK BALANCE
    // =====================================================
    private static void validateBalance(
            int stock,
            Integer reserved,
            Integer defective) {

        int reservedQuantity
                = reserved == null ? 0 : reserved;

        int defectiveQuantity
                = defective == null ? 0 : defective;

        if (stock < 0
                || reservedQuantity < 0
                || defectiveQuantity < 0) {

            throw new IllegalArgumentException(
                    "Số lượng tồn kho không được âm."
            );
        }

        if ((long) reservedQuantity
                + defectiveQuantity > stock) {

            throw new IllegalArgumentException(
                    "Tổng hàng giữ chỗ và hàng lỗi "
                    + "không được vượt quá tồn kho vật lý."
            );
        }
    }

    // =====================================================
    // 4. RECORD AFTER STOCK DELTA
    // =====================================================
    public static void recordAfterDelta(
            Connection conn,
            int variantId,
            int delta,
            String movementType,
            String note,
            Integer actorEmployeeId)
            throws SQLException {

        if (conn == null || variantId <= 0) {

            throw new IllegalArgumentException(
                    "Thông tin phiên bản không hợp lệ."
            );
        }

        String sql
                = "SELECT stock_quantity "
                + "FROM dbo.PRODUCT_VARIANT "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE variant_id = ?";

        int after;

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    throw new SQLException(
                            "Không tìm thấy phiên bản #"
                            + variantId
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
