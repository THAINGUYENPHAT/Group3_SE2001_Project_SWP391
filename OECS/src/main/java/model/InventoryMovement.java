package model;

import java.sql.Timestamp;

public class InventoryMovement {

    private final long movementId;
    private final int variantId;

    private final String productName;
    private final String movementType;

    private final int quantityDelta;
    private final int quantityBefore;
    private final int quantityAfter;

    private final Integer reservedBefore;
    private final Integer reservedAfter;

    private final Integer defectiveBefore;
    private final Integer defectiveAfter;

    private final String note;
    private final String actorName;

    private final Timestamp createdAt;

    // =====================================================
    // EXISTING CONSTRUCTOR
    // =====================================================
    public InventoryMovement(
            long movementId,
            int variantId,
            String productName,
            String movementType,
            int quantityDelta,
            int quantityBefore,
            int quantityAfter,
            String note,
            String actorName,
            Timestamp createdAt) {

        this(
                movementId,
                variantId,
                productName,
                movementType,
                quantityDelta,
                quantityBefore,
                quantityAfter,
                null,
                null,
                null,
                null,
                note,
                actorName,
                createdAt
        );
    }

    // =====================================================
    // FULL CONSTRUCTOR
    // =====================================================
    public InventoryMovement(
            long movementId,
            int variantId,
            String productName,
            String movementType,
            int quantityDelta,
            int quantityBefore,
            int quantityAfter,
            Integer reservedBefore,
            Integer reservedAfter,
            Integer defectiveBefore,
            Integer defectiveAfter,
            String note,
            String actorName,
            Timestamp createdAt) {

        this.movementId = movementId;
        this.variantId = variantId;

        this.productName = productName;
        this.movementType = movementType;

        this.quantityDelta = quantityDelta;
        this.quantityBefore = quantityBefore;
        this.quantityAfter = quantityAfter;

        this.reservedBefore = reservedBefore;
        this.reservedAfter = reservedAfter;

        this.defectiveBefore = defectiveBefore;
        this.defectiveAfter = defectiveAfter;

        this.note = note;
        this.actorName = actorName;
        this.createdAt = createdAt;
    }

    // =====================================================
    // MOVEMENT INFORMATION
    // =====================================================
    public long getMovementId() {
        return movementId;
    }

    public int getVariantId() {
        return variantId;
    }

    public String getProductName() {
        return productName;
    }

    public String getMovementType() {
        return movementType;
    }

    // =====================================================
    // PHYSICAL STOCK HISTORY
    // =====================================================
    public int getQuantityDelta() {
        return quantityDelta;
    }

    public int getQuantityBefore() {
        return quantityBefore;
    }

    public int getQuantityAfter() {
        return quantityAfter;
    }

    // =====================================================
    // RESERVED STOCK HISTORY
    // =====================================================
    public Integer getReservedBefore() {
        return reservedBefore;
    }

    public Integer getReservedAfter() {
        return reservedAfter;
    }

    public Integer getReservedDelta() {

        if (reservedBefore == null
                || reservedAfter == null) {

            return null;
        }

        return reservedAfter - reservedBefore;
    }

    // =====================================================
    // DEFECTIVE STOCK HISTORY
    // =====================================================
    public Integer getDefectiveBefore() {
        return defectiveBefore;
    }

    public Integer getDefectiveAfter() {
        return defectiveAfter;
    }

    public Integer getDefectiveDelta() {

        if (defectiveBefore == null
                || defectiveAfter == null) {

            return null;
        }

        return defectiveAfter - defectiveBefore;
    }

    // =====================================================
    // AVAILABLE STOCK HISTORY
    // =====================================================
    public Integer getAvailableBefore() {

        if (reservedBefore == null
                || defectiveBefore == null) {

            return null;
        }

        return quantityBefore
                - reservedBefore
                - defectiveBefore;
    }

    public Integer getAvailableAfter() {

        if (reservedAfter == null
                || defectiveAfter == null) {

            return null;
        }

        return quantityAfter
                - reservedAfter
                - defectiveAfter;
    }

    // =====================================================
    // AUDIT INFORMATION
    // =====================================================
    public String getNote() {
        return note;
    }

    public String getActorName() {
        return actorName;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    // =====================================================
    // MOVEMENT TYPE
    // =====================================================
    public String getMovementTypeName() {

        if (movementType == null) {
            return "Không xác định";
        }

        switch (movementType) {

            case "OPENING":
                return "Khởi tạo tồn kho";

            case "IN":
                return "Nhập kho";

            case "OUT":
                return "Xuất kho";

            case "SET":
                return "Kiểm kê";

            case "SYSTEM":
                return "Hệ thống";

            case "RESERVE":
                return "Giữ hàng";

            case "RELEASE":
                return "Giải phóng hàng giữ chỗ";

            case "SHIPPING":
                return "Xuất kho giao hàng";

            case "RETURN_GOOD":
                return "Nhận hàng trả đạt chất lượng";

            case "RETURN_DEFECTIVE":
                return "Nhận hàng trả bị lỗi";

            case "MARK_DEFECTIVE":
                return "Chuyển thành hàng lỗi";

            case "RESTORE_DEFECTIVE":
                return "Khôi phục hàng lỗi";

            case "SUPPLIER_RETURN":
                return "Trả hàng nhà cung cấp";

            default:
                return movementType;
        }
    }
}
