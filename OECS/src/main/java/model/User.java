package model;

import java.sql.Timestamp;

public class User {

    private int accountId;
    private Integer customerId;
    private Integer employeeId;
    private String accountType;
    private String fullName;

    private String username;
    private String email;
    private String passwordHash;
    private String phone;
    private Timestamp createdAt;

    private int roleId;
    private String roleName;
    private boolean active;
    private String address;

    public User() {
    }

    public User(int userId, String username, String email,
            String passwordHash, String phone,
            Timestamp createdAt) {

        this.accountId = userId;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.phone = phone;
        this.createdAt = createdAt;
    }

    public User(int userId, String username, String email,
            String passwordHash, String phone,
            Timestamp createdAt, int roleId,
            String roleName, boolean active) {

        this.accountId = userId;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.phone = phone;
        this.createdAt = createdAt;
        this.roleId = roleId;
        this.roleName = roleName;
        this.active = active;
    }

    public int getAccountId() {
        return accountId;
    }

    public void setAccountId(int accountId) {
        this.accountId = accountId;
    }

    public Integer getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Integer customerId) {
        this.customerId = customerId;
    }

    public Integer getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Integer employeeId) {
        this.employeeId = employeeId;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    @Deprecated
    public int getUserId() {
        return accountId;
    }

    @Deprecated
    public void setUserId(int userId) {
        this.accountId = userId;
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

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public int getRoleId() {
        return roleId;
    }

    public void setRoleId(int roleId) {
        this.roleId = roleId;
    }

    public String getRoleName() {
        return roleName;
    }

    public void setRoleName(String roleName) {
        this.roleName = roleName;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public boolean hasRole(String role) {
        return roleName != null
                && roleName.equalsIgnoreCase(role);
    }

    public boolean isAdmin() {
        return "EMPLOYEE".equalsIgnoreCase(accountType)
                && employeeId != null
                && hasRole("ADMIN");
    }

    public boolean isStaff() {
        return "EMPLOYEE".equalsIgnoreCase(accountType)
                && employeeId != null
                && hasRole("STAFF");
    }

    public boolean isAdminOrStaff() {
        return isAdmin() || isStaff();
    }

    public boolean isCustomer() {
        return "CUSTOMER".equalsIgnoreCase(accountType)
                && customerId != null;
    }

    public boolean isLocked() {
        return !active;
    }

    @Override
    public String toString() {
        return "User{"
                + "accountId=" + accountId
                + ", customerId=" + customerId
                + ", employeeId=" + employeeId
                + ", username=" + username
                + ", email=" + email
                + ", roleName=" + roleName
                + ", active=" + active
                + '}';
    }
}