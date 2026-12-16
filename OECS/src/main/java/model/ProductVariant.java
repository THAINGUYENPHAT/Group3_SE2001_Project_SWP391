package model;

import java.util.ArrayList;
import java.util.List;

public class ProductVariant {

    private int variantId;
    private int productId;

    private double price;
    private Double originalPrice;

    private int stockQuantity;
    private int reservedQuantity;
    private int defectiveQuantity;

    private boolean active;

    private List<SkuAttributeValue> attributeValues
            = new ArrayList<>();

    public ProductVariant() {
    }

    public int getVariantId() {
        return variantId;
    }

    public void setVariantId(int variantId) {
        this.variantId = variantId;
    }

    public int getProductId() {
        return productId;
    }

    public void setProductId(int productId) {
        this.productId = productId;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public Double getOriginalPrice() {
        return originalPrice;
    }

    public void setOriginalPrice(Double originalPrice) {
        this.originalPrice = originalPrice;
    }

    // BR-55: Physical Stock
    public int getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(int stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public int getPhysicalQuantity() {
        return stockQuantity;
    }

    // Reserved Stock
    public int getReservedQuantity() {
        return reservedQuantity;
    }

    public void setReservedQuantity(int reservedQuantity) {
        this.reservedQuantity = reservedQuantity;
    }

    // Defective Stock
    public int getDefectiveQuantity() {
        return defectiveQuantity;
    }

    public void setDefectiveQuantity(int defectiveQuantity) {
        this.defectiveQuantity = defectiveQuantity;
    }

    // BR-56: Available Stock
    public int getAvailableQuantity() {

        return stockQuantity
                - reservedQuantity
                - defectiveQuantity;
    }

    // BR-59: Validate Inventory
    public boolean isStockValid() {

        return stockQuantity >= 0
                && reservedQuantity >= 0
                && defectiveQuantity >= 0
                && (long) reservedQuantity
                + defectiveQuantity <= stockQuantity;
    }

    public boolean isInStock() {

        return active
                && isStockValid()
                && getAvailableQuantity() > 0;
    }

    public boolean hasEnoughStock(int quantity) {

        return quantity > 0
                && isInStock()
                && quantity <= getAvailableQuantity();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public List<SkuAttributeValue> getAttributeValues() {
        return attributeValues;
    }

    public void setAttributeValues(
            List<SkuAttributeValue> attributeValues) {

        this.attributeValues = attributeValues == null
                ? new ArrayList<>()
                : attributeValues;
    }
}
