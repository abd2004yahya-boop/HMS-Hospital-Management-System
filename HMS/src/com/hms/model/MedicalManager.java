package com.hms.model;

/**
 * OOP CONCEPT - INHERITANCE and METHOD OVERRIDING.
 * A Medical Manager is a {@link User} plus the department they oversee, so this
 * class adds one field and overrides {@link #toFileString()} to persist it.
 */
public class MedicalManager extends User {

    private String departmentId; // may be empty when not yet assigned a department

    public MedicalManager(String userId, String username, String password, String fullName,
                          String email, String phone, String departmentId) {
        super(userId, username, password, fullName, email, phone);
        this.departmentId = departmentId == null ? "" : departmentId;
    }

    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) {
        this.departmentId = departmentId == null ? "" : departmentId;
    }

    @Override
    public String getRole() { return "MedicalManager"; }

    @Override
    public String[] getMenuOptions() {
        return new String[]{
                "Dashboard", "Hospital Overview", "My Profile", "Departments",
                "Doctor Roster", "Doctor Workload", "Ward & Beds", "Emergency Cases",
                "Analytical Reports", "Audit Trail", "Notifications", "Hospital Assistant"
        };
    }

    @Override
    public String getRoleDescription() { return "Medical Manager"; }

    /** OVERRIDES {@link User#toFileString()} to append the manager-only column. */
    @Override
    public String toFileString() {
        return toBaseFileString() + "|" + departmentId;
    }
}
