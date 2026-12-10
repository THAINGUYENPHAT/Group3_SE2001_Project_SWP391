package model;

import java.math.BigDecimal;

public class OrderItem {

    private int orderProductId;
    private int orderId;

    private int skuId;
    private int variantId;

    private BigDecimal price;
    private int quantity;

    private String productName;
    private String skuCode;

    private int stockQuantity;

    public OrderItem() {
    }

    public OrderItem(int orderItemId, int orderId,
            int skuId, BigDecimal price, int quantity) {

        this.orderProductId = orderItemId;
        this.orderId = orderId;
        this.skuId = skuId;
        this.price = price;
        this.quantity = quantity;
    }

    public int getOrderProductId() {
        return orderProductId;
    }

    public void setOrderProductId(int orderProductId) {
        this.orderProductId = orderProductId;
    }

    // Giữ tương thích với code cũ.
    public int getOrderItemId() {
        return orderProductId;
    }

    public void setOrderItemId(int orderItemId) {
        this.orderProductId = orderItemId;
    }

    public int getOrderId() {
        return orderId;
    }

    public void setOrderId(int orderId) {
        this.orderId = orderId;
    }

    public int getSkuId() {
        return skuId;
    }

    public void setSkuId(int skuId) {
        this.skuId = skuId;
    }

    public int getVariantId() {
        return variantId;
    }

    public void setVariantId(int variantId) {
        this.variantId = variantId;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getSkuCode() {
        return skuCode;
    }

    public void setSkuCode(String skuCode) {
        this.skuCode = skuCode;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(int stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public BigDecimal getSubtotal() {
        return price == null
                ? BigDecimal.ZERO
                : price.multiply(
                        BigDecimal.valueOf(quantity)
                );
    }
}