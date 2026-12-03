package com.hms.model;

/**
 * OOP CONCEPT - INHERITANCE and METHOD OVERRIDING.
 * A Doctor is a {@link User} plus a department, a clinical specialty and the
 * Medical Manager they report to (assigned by Admin Staff).
 */
public class Doctor extends User {

    private String departmentId;
    private String specialty;
    private String managerId;

    public Doctor(String userId, String username, String password, String fullName,
                  String email, String phone, String departmentId, String specialty, String managerId) {
        super(userId, username, password, fullName, email, phone);
        this.departmentId = departmentId == null ? "" : departmentId;
        this.specialty = specialty == null ? "" : specialty;
        this.managerId = managerId == null ? "" : managerId;
    }

    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) {
        this.departmentId = departmentId == null ? "" : departmentId;
    }

    public String getSpecialty() { return specialty; }
    public void setSpecialty(String specialty) {
        this.specialty = specialty == null ? "" : specialty;
    }

    public String getManagerId() { return managerId; }
    public void setManagerId(String managerId) {
        this.managerId = managerId == null ? "" : managerId;
    }

    /** @return {@code true} when Admin Staff has assigned this doctor to a manager. */
    public boolean hasManager() { return !managerId.isEmpty(); }

    @Override
    public String getRole() { return "Doctor"; }

    @Override
    public String[] getMenuOptions() {
        // "Doctor Workload" and "Ward & Beds" are deliberately absent. Workload
        // banding across the whole hospital is a management view - it is how a
        // Medical Manager judges whether a clinic is overloaded - and bed
        // administration belongs to the ward and to administrative staff.
        // A doctor's own workload is on the dashboard, and the ward round is
        // reached through the patient, not through the bed register. The
        // functionality itself is untouched; only this role's route to it is.
        return new String[]{
                "Dashboard", "My Profile", "My Appointments", "Log Assessment",
                "Record Vital Signs", "Prescriptions & Feedback", "Lab / Imaging",
                "My Roster", "Emergency Cases",
                "Notifications", "Hospital Assistant"
        };
    }

    /** POLYMORPHISM: the description is built from this role's own extra fields. */
    @Override
    public String getRoleDescription() {
        return specialty.isEmpty() ? "Doctor" : "Doctor - " + specialty;
    }

    /** OVERRIDES {@link User#toFileString()} to append the doctor-only columns. */
    @Override
    public String toFileString() {
        return toBaseFileString() + "|" + departmentId + "|" + specialty + "|" + managerId;
    }
}
