package model;

import java.sql.Timestamp;

public class Account {

    private int accountId;
    private String username;
    private String email;
    private String passwordHash;
    private String accountType;
    private Timestamp createdAt;
    private boolean active;
    private int failedLoginAttempts;
    private Timestamp lockedUntil;
    private Timestamp deletedAt;

    public Account() {
    }

    public Account(int accountId, String username, String email,
            String passwordHash, String accountType, Timestamp createdAt,
            boolean active, int failedLoginAttempts, Timestamp lockedUntil,
            Timestamp deletedAt) {
        this.accountId = accountId;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.accountType = accountType;
        this.createdAt = createdAt;
        this.active = active;
        this.failedLoginAttempts = failedLoginAttempts;
        this.lockedUntil = lockedUntil;
        this.deletedAt = deletedAt;
    }

    public int getAccountId() {
        return accountId;
    }

    public void setAccountId(int accountId) {
        this.accountId = accountId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public int getFailedLoginAttempts() {
        return failedLoginAttempts;
    }

    public void setFailedLoginAttempts(int failedLoginAttempts) {
        this.failedLoginAttempts = failedLoginAttempts;
    }

    public Timestamp getLockedUntil() {
        return lockedUntil;
    }

    public void setLockedUntil(Timestamp lockedUntil) {
        this.lockedUntil = lockedUntil;
    }

    public Timestamp getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(Timestamp deletedAt) {
        this.deletedAt = deletedAt;
    }

    public boolean isCustomer() {
        return "CUSTOMER".equalsIgnoreCase(accountType);
    }

    public boolean isEmployee() {
        return "EMPLOYEE".equalsIgnoreCase(accountType);
    }

    @Override
    public String toString() {
        return "Account{"
                + "accountId=" + accountId
                + ", username='" + username + '\''
                + ", email='" + email + '\''
                + ", accountType='" + accountType + '\''
                + ", active=" + active
                + '}';
    }
}