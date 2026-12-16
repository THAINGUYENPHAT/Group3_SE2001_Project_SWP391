package model;

public class InventoryItem {

    private final int variantId;
    private final int productId;

    private final String productName;
    private final String variantLabel;

    private final int stockQuantity;
    private final int reservedQuantity;
    private final int defectiveQuantity;

    private final boolean variantActive;
    private final boolean productActive;

    private final long lastMovementId;

    // =====================================================
    // STOCK VERSION
    // =====================================================
    public String getStockVersion() {

        return versionOf(
                variantId,
                stockQuantity,
                reservedQuantity,
                defectiveQuantity,
                lastMovementId
        );
    }

    public static String versionOf(
            int variantId,
            int stock,
            int reserved,
            int defective,
            long movementId) {

        return variantId
                + ":" + stock
                + ":" + reserved
                + ":" + defective
                + ":" + movementId;
    }

    // Compatibility with existing DAO
    public static String versionOf(
            int variantId,
            int stock,
            int reserved,
            long movementId) {

        return versionOf(
                variantId,
                stock,
                reserved,
                0,
                movementId
        );
    }

    // =====================================================
    // CONSTRUCTORS
    // =====================================================
    public InventoryItem(
            int variantId,
            int productId,
            String productName,
            String variantLabel,
            int stockQuantity,
            int reservedQuantity,
            boolean variantActive,
            boolean productActive) {

        this(
                variantId,
                productId,
                productName,
                variantLabel,
                stockQuantity,
                reservedQuantity,
                0,
                variantActive,
                productActive,
                0L
        );
    }

    public InventoryItem(
            int variantId,
            int productId,
            String productName,
            String variantLabel,
            int stockQuantity,
            int reservedQuantity,
            boolean variantActive,
            boolean productActive,
            long lastMovementId) {

        this(
                variantId,
                productId,
                productName,
                variantLabel,
                stockQuantity,
                reservedQuantity,
                0,
                variantActive,
                productActive,
                lastMovementId
        );
    }

    public InventoryItem(
            int variantId,
            int productId,
            String productName,
            String variantLabel,
            int stockQuantity,
            int reservedQuantity,
            int defectiveQuantity,
            boolean variantActive,
            boolean productActive,
            long lastMovementId) {

        this.variantId = variantId;
        this.productId = productId;

        this.productName = productName;
        this.variantLabel = variantLabel;

        this.stockQuantity = stockQuantity;
        this.reservedQuantity = reservedQuantity;
        this.defectiveQuantity = defectiveQuantity;

        this.variantActive = variantActive;
        this.productActive = productActive;

        this.lastMovementId = lastMovementId;
    }

    // =====================================================
    // PRODUCT INFORMATION
    // =====================================================
    public int getVariantId() {
        return variantId;
    }

    public int getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public String getVariantLabel() {
        return variantLabel;
    }

    // =====================================================
    // BR-55: INVENTORY QUANTITIES
    // =====================================================
    public int getStockQuantity() {
        return stockQuantity;
    }

    public int getPhysicalQuantity() {
        return stockQuantity;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
    }

    public int getDefectiveQuantity() {
        return defectiveQuantity;
    }

    // =====================================================
    // BR-56: AVAILABLE STOCK
    // =====================================================
    public int getAvailableQuantity() {

        return stockQuantity
                - reservedQuantity
                - defectiveQuantity;
    }

    // =====================================================
    // BR-59: STOCK VALIDATION
    // =====================================================
    public boolean isStockValid() {

        return stockQuantity >= 0
                && reservedQuantity >= 0
                && defectiveQuantity >= 0
                && (long) reservedQuantity
                + defectiveQuantity <= stockQuantity;
    }

    public boolean isOutOfStock() {
        return getAvailableQuantity() == 0;
    }

    public boolean isLowStock() {

        return getAvailableQuantity() > 0
                && getAvailableQuantity() <= 5;
    }

    public boolean hasDefectiveStock() {
        return defectiveQuantity > 0;
    }

    // =====================================================
    // STATUS
    // =====================================================
    public boolean isVariantActive() {
        return variantActive;
    }

    public boolean isProductActive() {
        return productActive;
    }

    public boolean isEditable() {

        return variantActive
                && productActive
                && isStockValid();
    }

    public long getLastMovementId() {
        return lastMovementId;
    }
}
