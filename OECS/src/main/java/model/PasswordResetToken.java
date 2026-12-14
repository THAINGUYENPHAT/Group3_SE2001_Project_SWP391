package model;

import java.sql.Timestamp;

public class PasswordResetToken {

    private int resetId;
    private int accountId;

    private String tokenHash;

    private Timestamp expiresAt;
    private Timestamp usedAt;
    private Timestamp createdAt;

    public PasswordResetToken() {
    }

    public PasswordResetToken(
            int resetId,
            int accountId,
            String tokenHash,
            Timestamp expiresAt,
            Timestamp usedAt,
            Timestamp createdAt) {

        this.resetId = resetId;
        this.accountId = accountId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.usedAt = usedAt;
        this.createdAt = createdAt;
    }

    public PasswordResetToken(
            int accountId,
            String tokenHash,
            Timestamp expiresAt) {

        this.accountId = accountId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public int getResetId() {
        return resetId;
    }

    public void setResetId(int resetId) {
        this.resetId = resetId;
    }

    public int getAccountId() {
        return accountId;
    }

    public void setAccountId(int accountId) {
        this.accountId = accountId;
    }

    // Tương thích với các Controller cũ.
    @Deprecated
    public int getUserId() {
        return accountId;
    }

    @Deprecated
    public void setUserId(int userId) {
        this.accountId = userId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    public Timestamp getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Timestamp expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Timestamp getUsedAt() {
        return usedAt;
    }

    public void setUsedAt(Timestamp usedAt) {
        this.usedAt = usedAt;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    public boolean isExpired() {

        return expiresAt == null
                || expiresAt.getTime()
                <= System.currentTimeMillis();
    }

    public boolean isValid() {

        return !isUsed() && !isExpired();
    }
}