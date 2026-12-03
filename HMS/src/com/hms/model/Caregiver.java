package com.hms.model;

/**
 * A trusted contact nominated by a patient - a parent, spouse or carer - who is
 * allowed to see a deliberately narrow slice of that patient's record.
 * <p>
 * The two booleans below are the whole permission model, and both default to
 * off. Nothing here grants access to diagnoses, assessments, prescriptions or
 * results: a caregiver can be told that an appointment exists and what state it
 * is in, and nothing more.
 */
public class Caregiver implements Identifiable {

    private final String caregiverId;
    private final String patientId;
    private String fullName;
    private String relationship;
    private String phone;
    private boolean canViewAppointments;
    private boolean canViewReminders;

    public Caregiver(String caregiverId, String patientId, String fullName,
                     String relationship, String phone, boolean canViewAppointments,
                     boolean canViewReminders) {
        this.caregiverId = caregiverId;
        this.patientId = patientId == null ? "" : patientId;
        this.fullName = fullName == null ? "" : fullName;
        this.relationship = relationship == null ? "" : relationship;
        this.phone = phone == null ? "" : phone;
        this.canViewAppointments = canViewAppointments;
        this.canViewReminders = canViewReminders;
    }

    @Override public String getId() { return caregiverId; }
    public String getCaregiverId() { return caregiverId; }
    public String getPatientId() { return patientId; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName == null ? "" : fullName; }

    public String getRelationship() { return relationship; }
    public void setRelationship(String relationship) {
        this.relationship = relationship == null ? "" : relationship;
    }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone == null ? "" : phone; }

    public boolean canViewAppointments() { return canViewAppointments; }
    public void setCanViewAppointments(boolean v) { this.canViewAppointments = v; }

    public boolean canViewReminders() { return canViewReminders; }
    public void setCanViewReminders(boolean v) { this.canViewReminders = v; }

    /** Plain-language summary of exactly what this contact is permitted to see. */
    public String describeAccess() {
        if (canViewAppointments && canViewReminders) return "Appointments and reminders";
        if (canViewAppointments) return "Appointments only";
        if (canViewReminders) return "Reminders only";
        return "No access granted";
    }

    @Override
    public String toFileString() {
        return String.join("|", caregiverId, patientId, fullName, relationship, phone,
                String.valueOf(canViewAppointments), String.valueOf(canViewReminders));
    }

    @Override
    public String toString() { return fullName + " (" + relationship + ")"; }
}
