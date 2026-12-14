package model;

import java.math.BigDecimal;
import java.sql.Timestamp;

public class Order {

    private int orderId;

// Account ID - tương thích với Controller cũ.
    private int userId;

// Customer ID - dùng cho Database mới.
    private int customerId;

    private int addressId;
    private Integer shippingPartnerId;
    private BigDecimal totalAmount;
    private BigDecimal shippingFee;
    private BigDecimal discountAmount;
    private String orderStatus;
    private String paymentMethod;
    private String paymentStatus;
    private String recipientName;
    private String recipientPhone;
    private String shippingAddress;
    private Timestamp createdAt;
    private Timestamp paymentExpiresAt;

    private String cancelRequestStatus;
    private String cancelRequestVersion;
    private String cancelRequestReason;
    private String cancelReviewNote;
    private boolean needsPaymentReview;

    public boolean isNeedsPaymentReview() {
        return needsPaymentReview;
    }

    public void setNeedsPaymentReview(boolean needsPaymentReview) {
        this.needsPaymentReview = needsPaymentReview;
    }

    public String getCancelRequestStatus() {
        return cancelRequestStatus;
    }

    public void setCancelRequestStatus(String value) {
        cancelRequestStatus = value;
    }

    public String getCancelRequestReason() {
        return cancelRequestReason;
    }

    public void setCancelRequestReason(String value) {
        cancelRequestReason = value;
    }

    public String getCancelReviewNote() {
        return cancelReviewNote;
    }

    public void setCancelReviewNote(String value) {
        cancelReviewNote = value;
    }

    public String getCancelRequestVersion() {
        return cancelRequestVersion;
    }

    public void setCancelRequestVersion(String cancelRequestVersion) {
        this.cancelRequestVersion = cancelRequestVersion;
    }

    public Order() {
    }

    public Order(int orderId, int userId, int addressId, Integer shippingPartnerId,
            BigDecimal totalAmount, BigDecimal shippingFee, BigDecimal discountAmount,
            String orderStatus, String paymentMethod, String paymentStatus,
            String recipientName, String recipientPhone, String shippingAddress,
            Timestamp createdAt, Timestamp paymentExpiresAt) {
        this.orderId = orderId;
        this.userId = userId;
        this.addressId = addressId;
        this.shippingPartnerId = shippingPartnerId;
        this.totalAmount = totalAmount;
        this.shippingFee = shippingFee;
        this.discountAmount = discountAmount;
        this.orderStatus = orderStatus;
        this.paymentMethod = paymentMethod;
        this.paymentStatus = paymentStatus;
        this.recipientName = recipientName;
        this.recipientPhone = recipientPhone;
        this.shippingAddress = shippingAddress;
        this.createdAt = createdAt;
        this.paymentExpiresAt = paymentExpiresAt;
    }

    public int getOrderId() {
        return orderId;
    }

    public void setOrderId(int orderId) {
        this.orderId = orderId;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public int getAddressId() {
        return addressId;
    }

    public void setAddressId(int addressId) {
        this.addressId = addressId;
    }

    public Integer getShippingPartnerId() {
        return shippingPartnerId;
    }

    public void setShippingPartnerId(Integer shippingPartnerId) {
        this.shippingPartnerId = shippingPartnerId;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public BigDecimal getShippingFee() {
        return shippingFee;
    }

    public void setShippingFee(BigDecimal shippingFee) {
        this.shippingFee = shippingFee;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        this.discountAmount = discountAmount;
    }

    public String getOrderStatus() {
        return orderStatus;
    }

    public void setOrderStatus(String orderStatus) {
        this.orderStatus = orderStatus;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public void setRecipientName(String recipientName) {
        this.recipientName = recipientName;
    }

    public String getRecipientPhone() {
        return recipientPhone;
    }

    public void setRecipientPhone(String recipientPhone) {
        this.recipientPhone = recipientPhone;
    }

    public String getShippingAddress() {
        return shippingAddress;
    }

    public void setShippingAddress(String shippingAddress) {
        this.shippingAddress = shippingAddress;
    }

    public int getAccountId() {
        return userId;
    }

    public void setAccountId(int accountId) {
        this.userId = accountId;
    }

    public int getCustomerId() {
        return customerId;
    }

    public void setCustomerId(int customerId) {
        this.customerId = customerId;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getPaymentExpiresAt() {
        return paymentExpiresAt;
    }

    public void setPaymentExpiresAt(Timestamp paymentExpiresAt) {
        this.paymentExpiresAt = paymentExpiresAt;
    }
}
