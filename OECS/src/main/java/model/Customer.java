package model;

import java.sql.Timestamp;

public class Customer extends Account {

    private int customerId;
    private String fullName;
    private String phone;

    public Customer() {
        setAccountType("CUSTOMER");
    }

    public Customer(int accountId, String username, String email,
            String passwordHash, Timestamp createdAt, boolean active,
            int failedLoginAttempts, Timestamp lockedUntil, Timestamp deletedAt,
            int customerId, String fullName, String phone) {
        super(accountId, username, email, passwordHash, "CUSTOMER",
                createdAt, active, failedLoginAttempts, lockedUntil, deletedAt);
        this.customerId = customerId;
        this.fullName = fullName;
        this.phone = phone;
    }

    public int getCustomerId() {
        return customerId;
    }

    public void setCustomerId(int customerId) {
        this.customerId = customerId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }
}