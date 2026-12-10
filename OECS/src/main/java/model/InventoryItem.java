package model;

public class InventoryItem {

    private final int variantId;
    private final int productId;

    private final String productName;
    private final String variantLabel;

    private final int stockQuantity;
    private final int reservedQuantity;

    private final boolean variantActive;
    private final boolean productActive;

    public InventoryItem(
            int variantId,
            int productId,
            String productName,
            String variantLabel,
            int stockQuantity,
            int reservedQuantity,
            boolean variantActive,
            boolean productActive) {

        this.variantId = variantId;
        this.productId = productId;
        this.productName = productName;
        this.variantLabel = variantLabel;
        this.stockQuantity = stockQuantity;
        this.reservedQuantity = reservedQuantity;
        this.variantActive = variantActive;
        this.productActive = productActive;
    }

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

    public int getStockQuantity() {
        return stockQuantity;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
    }

    public int getAvailableQuantity() {
        return stockQuantity - reservedQuantity;
    }

    public boolean isVariantActive() {
        return variantActive;
    }

    public boolean isProductActive() {
        return productActive;
    }

    public boolean isEditable() {
        return variantActive && productActive;
    }
}