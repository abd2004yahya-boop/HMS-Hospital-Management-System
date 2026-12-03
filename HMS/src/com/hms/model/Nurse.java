package com.hms.model;

/**
 * A nursing staff account.
 * <p>
 * OOP CONCEPT - INHERITANCE: {@code Nurse} reuses every attribute and behaviour
 * of {@link User} and adds only what is genuinely specific to nursing, namely
 * the department the nurse belongs to, the ward they are assigned to and the
 * shift they normally work.
 * <p>
 * OOP CONCEPT - POLYMORPHISM: the three abstract methods below are what make a
 * nurse behave differently from a doctor or a patient without a single
 * {@code if (role.equals(...))} anywhere in the GUI. {@link #toFileString()}
 * appends the three extra columns, so one {@code users.txt} continues to hold
 * rows of several different widths.
 */
public class Nurse extends User {

    private String departmentId;
    private String wardId;
    private String shift;

    public Nurse(String userId, String username, String password, String fullName,
                 String email, String phone, String departmentId, String wardId,
                 String shift) {
        super(userId, username, password, fullName, email, phone);
        this.departmentId = departmentId == null ? "" : departmentId;
        this.wardId = wardId == null ? "" : wardId;
        this.shift = shift == null ? "" : shift;
    }

    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) {
        this.departmentId = departmentId == null ? "" : departmentId;
    }

    public String getWardId() { return wardId; }
    public void setWardId(String wardId) {
        this.wardId = wardId == null ? "" : wardId;
    }

    public String getShift() { return shift; }
    public void setShift(String shift) {
        this.shift = shift == null ? "" : shift;
    }

    /** @return {@code true} when this nurse has been posted to a ward. */
    public boolean hasWard() { return !wardId.isEmpty(); }

    @Override
    public String getRole() { return "Nurse"; }

    @Override
    public String[] getMenuOptions() {
        return new String[]{
                "Dashboard", "My Profile", "Assigned Patients", "Record Vital Signs",
                "Ward & Beds", "Emergency Cases", "Notifications", "Hospital Assistant"
        };
    }

    @Override
    public String getRoleDescription() {
        return shift.isEmpty() ? "Nurse" : "Nurse - " + shift + " shift";
    }

    @Override
    public String toFileString() {
        return toBaseFileString() + "|" + departmentId + "|" + wardId + "|" + shift;
    }
}
