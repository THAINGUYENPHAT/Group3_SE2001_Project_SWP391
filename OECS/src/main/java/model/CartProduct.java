package model;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

public class CartProduct {

    private int cartItemId;
    private int customerId;
    private int variantId;
    private int productId;

    private String productName;
    private String variantLabel;
    private String displayName;
    private String color;
    private String imageUrl;

    private BigDecimal price = BigDecimal.ZERO;

    private int quantity;
    private int stockQuantity;
    private int reservedQuantity;
    private int defectiveQuantity;

    private boolean active;

    public CartProduct() {
    }

    public int getDefectiveQuantity() {
        return defectiveQuantity;
    }

    public void setDefectiveQuantity(int defectiveQuantity) {
        this.defectiveQuantity = defectiveQuantity;
    }

    public int getCartItemId() {
        return cartItemId;
    }

    public void setCartItemId(int cartItemId) {
        this.cartItemId = cartItemId;
    }

    public int getCustomerId() {
        return customerId;
    }

    public void setCustomerId(int customerId) {
        this.customerId = customerId;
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

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public String getVariantLabel() {
        return variantLabel;
    }

    public void setVariantLabel(String variantLabel) {
        this.variantLabel = variantLabel;
    }

    /** Product title for compact cart rows: keep RAM/storage in the title. */
    public String getDisplayProductName() {
        String name = productName == null ? "" : productName.trim();
        for (String attribute : getVariantAttributes()) {
            int separator = attribute.indexOf(':');
            if (separator < 0 || !isMemoryAttribute(attribute.substring(0, separator))) {
                continue;
            }

            String value = attribute.substring(separator + 1).trim();
            if (!value.isEmpty() && !name.toLowerCase().contains(value.toLowerCase())) {
                name = name.isEmpty() ? value : name + " " + value;
            }
        }
        return name;
    }

    /** Variant details shown below the title, excluding RAM/storage attributes. */
    public String getDisplayVariantLabel() {
        List<String> details = new ArrayList<>();
        for (String attribute : getVariantAttributes()) {
            int separator = attribute.indexOf(':');
            if (separator >= 0 && isMemoryAttribute(attribute.substring(0, separator))) {
                continue;
            }
            details.add(attribute.trim());
        }
        return String.join(" | ", details);
    }

    private List<String> getVariantAttributes() {
        List<String> attributes = new ArrayList<>();
        if (variantLabel == null || variantLabel.trim().isEmpty()) {
            return attributes;
        }
        for (String part : variantLabel.split("\\s*\\|\\s*")) {
            if (!part.trim().isEmpty()) {
                attributes.add(part.trim());
            }
        }
        return attributes;
    }

    private boolean isMemoryAttribute(String attributeName) {
        String normalized = Normalizer.normalize(attributeName, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase()
                .trim();
        return normalized.contains("ram")
                || normalized.contains("rom")
                || normalized.contains("bo nho")
                || normalized.contains("dung luong")
                || normalized.contains("storage")
                || normalized.contains("memory");
    }

    public double getPrice() {
        return price.doubleValue();
    }

    public void setPrice(double price) {
        this.price = BigDecimal.valueOf(price);
    }

    public BigDecimal getPriceAmount() {
        return price;
    }

    public void setPriceAmount(BigDecimal price) {
        this.price = price;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(int stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
    }

    public void setReservedQuantity(int reservedQuantity) {
        this.reservedQuantity = reservedQuantity;
    }

    public int getAvailableQuantity() {

        return Math.max(
                0,
                stockQuantity
                - reservedQuantity
                - defectiveQuantity
        );
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isPurchasable() {
        return active
                && quantity > 0
                && quantity <= getAvailableQuantity();
    }

    public BigDecimal getSubtotal() {
        return price.multiply(
                BigDecimal.valueOf(quantity)
        );
    }
}
