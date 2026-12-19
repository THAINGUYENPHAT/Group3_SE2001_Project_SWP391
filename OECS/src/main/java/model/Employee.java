
package model;

import java.sql.Timestamp;

public class Employee extends Account {

    private int employeeId;
    private int roleId;
    private String fullName;
    private String phone;
    private String identityNumber;

    public Employee() {
        setAccountType("EMPLOYEE");
    }

    // Constructor cũ
    public Employee(int accountId, String username, String email,
            String passwordHash, Timestamp createdAt, boolean active,
            int failedLoginAttempts, Timestamp lockedUntil, Timestamp deletedAt,
            int employeeId, int roleId, String fullName, String phone) {

        super(accountId, username, email, passwordHash, "EMPLOYEE",
                createdAt, active, failedLoginAttempts, lockedUntil, deletedAt);

        this.employeeId = employeeId;
        this.roleId = roleId;
        this.fullName = fullName;
        this.phone = phone;
    }

    // Constructor mới có CCCD
    public Employee(int accountId, String username, String email,
            String passwordHash, Timestamp createdAt, boolean active,
            int failedLoginAttempts, Timestamp lockedUntil, Timestamp deletedAt,
            int employeeId, int roleId, String fullName, String phone,
            String identityNumber) {

        this(accountId, username, email, passwordHash, createdAt, active,
                failedLoginAttempts, lockedUntil, deletedAt,
                employeeId, roleId, fullName, phone);

        this.identityNumber = identityNumber;
    }

    public int getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(int employeeId) {
        this.employeeId = employeeId;
    }

    public String getEmployeeCode() {
        return String.format("EMP%04d", employeeId);
    }

    public int getRoleId() {
        return roleId;
    }

    public void setRoleId(int roleId) {
        this.roleId = roleId;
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

    public String getIdentityNumber() {
        return identityNumber;
    }

    public String getMaskedIdentityNumber() {
        if (identityNumber == null || identityNumber.length() < 4) return null;
        return "********" + identityNumber.substring(identityNumber.length() - 4);
    }

    public void setIdentityNumber(String identityNumber) {
        this.identityNumber = identityNumber;
    }

    public boolean isAdmin() {
        return roleId == 1;
    }

    public boolean isStaff() {
        return roleId == 2;
    }

    public boolean isCourier() {
        return roleId == 3;
    }

    public boolean isAdminOrStaff() {
        return isAdmin() || isStaff();
    }
}
