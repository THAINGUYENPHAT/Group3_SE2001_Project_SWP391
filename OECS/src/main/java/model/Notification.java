package model;

import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;

public class Notification {

    private int notificationId;
    private int accountId;
    private int customerId;
    private Integer orderId;

    private String title;
    private String message;

    private boolean read;
    private Timestamp createdAt;

    public int getNotificationId() {
        return notificationId;
    }

    public void setNotificationId(int notificationId) {
        this.notificationId = notificationId;
    }

    public int getAccountId() {
        return accountId;
    }

    public void setAccountId(int accountId) {
        this.accountId = accountId;
    }

    public int getCustomerId() {
        return customerId;
    }

    public void setCustomerId(int customerId) {
        this.customerId = customerId;
    }

    // Tương thích với code cũ.
    public int getUserId() {
        return accountId;
    }

    public void setUserId(int userId) {
        this.accountId = userId;
    }

    public Integer getOrderId() {
        return orderId;
    }

    public void setOrderId(Integer orderId) {
        this.orderId = orderId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public String getFormattedCreatedAt() {
        return createdAt == null ? ""
                : createdAt.toLocalDateTime().format(
                        DateTimeFormatter.ofPattern(
                                "dd/MM/yyyy HH:mm"));
    }
}