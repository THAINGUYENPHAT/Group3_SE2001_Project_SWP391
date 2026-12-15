package model;

import java.math.BigDecimal;
import java.sql.Timestamp;

public class Refund {

    private long refundId;
    private int orderId;
    private Integer requestProductId;
    private Long transactionId;
    private String refundReason;
    private BigDecimal refundAmount;
    private String refundMethod;
    private String refundStatus;
    private String referenceCode;
    private Integer createdByEmployeeId;
    private Integer processedByEmployeeId;
    private Timestamp createdAt;
    private Timestamp processedAt;
    private String note;

    public Refund() {
    }

    public Refund(long refundId, int orderId, Integer requestProductId,
            Long transactionId, String refundReason, BigDecimal refundAmount,
            String refundMethod, String refundStatus, String referenceCode,
            Integer createdByEmployeeId, Integer processedByEmployeeId,
            Timestamp createdAt, Timestamp processedAt, String note) {
        this.refundId = refundId;
        this.orderId = orderId;
        this.requestProductId = requestProductId;
        this.transactionId = transactionId;
        this.refundReason = refundReason;
        this.refundAmount = refundAmount;
        this.refundMethod = refundMethod;
        this.refundStatus = refundStatus;
        this.referenceCode = referenceCode;
        this.createdByEmployeeId = createdByEmployeeId;
        this.processedByEmployeeId = processedByEmployeeId;
        this.createdAt = createdAt;
        this.processedAt = processedAt;
        this.note = note;
    }

    public long getRefundId() {
        return refundId;
    }

    public void setRefundId(long refundId) {
        this.refundId = refundId;
    }

    public int getOrderId() {
        return orderId;
    }

    public void setOrderId(int orderId) {
        this.orderId = orderId;
    }

    public Integer getRequestProductId() {
        return requestProductId;
    }

    public void setRequestProductId(Integer requestProductId) {
        this.requestProductId = requestProductId;
    }

    public Long getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(Long transactionId) {
        this.transactionId = transactionId;
    }

    public String getRefundReason() {
        return refundReason;
    }

    public void setRefundReason(String refundReason) {
        this.refundReason = refundReason;
    }

    public BigDecimal getRefundAmount() {
        return refundAmount;
    }

    public void setRefundAmount(BigDecimal refundAmount) {
        this.refundAmount = refundAmount;
    }

    public String getRefundMethod() {
        return refundMethod;
    }

    public void setRefundMethod(String refundMethod) {
        this.refundMethod = refundMethod;
    }

    public String getRefundStatus() {
        return refundStatus;
    }

    public void setRefundStatus(String refundStatus) {
        this.refundStatus = refundStatus;
    }

    public String getReferenceCode() {
        return referenceCode;
    }

    public void setReferenceCode(String referenceCode) {
        this.referenceCode = referenceCode;
    }

    public Integer getCreatedByEmployeeId() {
        return createdByEmployeeId;
    }

    public void setCreatedByEmployeeId(Integer createdByEmployeeId) {
        this.createdByEmployeeId = createdByEmployeeId;
    }

    public Integer getProcessedByEmployeeId() {
        return processedByEmployeeId;
    }

    public void setProcessedByEmployeeId(Integer processedByEmployeeId) {
        this.processedByEmployeeId = processedByEmployeeId;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(Timestamp processedAt) {
        this.processedAt = processedAt;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}