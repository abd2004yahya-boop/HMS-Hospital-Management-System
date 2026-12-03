package com.hms.model;

/**
 * OOP CONCEPT - INHERITANCE and METHOD OVERRIDING.
 * A Patient is a {@link User} plus a date of birth and the insurance network
 * that determines the discount applied by {@code BillingService}.
 */
public class Patient extends User {

    private String dob;               // yyyy-MM-dd
    private String insuranceNetwork;  // "None", or the name of a configured network
    private String medicalHistorySummary;

    public Patient(String userId, String username, String password, String fullName,
                   String email, String phone, String dob, String insuranceNetwork) {
        super(userId, username, password, fullName, email, phone);
        this.dob = dob == null ? "" : dob;
        this.insuranceNetwork = (insuranceNetwork == null || insuranceNetwork.trim().isEmpty())
                ? "None" : insuranceNetwork;
        this.medicalHistorySummary = "";
    }

    public String getDob() { return dob; }
    public void setDob(String dob) { this.dob = dob == null ? "" : dob; }

    public String getInsuranceNetwork() { return insuranceNetwork; }
    public void setInsuranceNetwork(String insuranceNetwork) {
        this.insuranceNetwork = (insuranceNetwork == null || insuranceNetwork.trim().isEmpty())
                ? "None" : insuranceNetwork;
    }

    public String getMedicalHistorySummary() { return medicalHistorySummary; }
    public void setMedicalHistorySummary(String s) {
        this.medicalHistorySummary = s == null ? "" : s;
    }

    /** @return the patient's age in whole years, or {@code -1} if the DOB is unusable. */
    public int getAge() {
        try {
            return java.time.Period.between(
                    java.time.LocalDate.parse(dob), java.time.LocalDate.now()).getYears();
        } catch (RuntimeException e) {
            return -1;
        }
    }

    @Override
    public String getRole() { return "Patient"; }

    @Override
    public String[] getMenuOptions() {
        return new String[]{
                "Dashboard", "My Profile", "Book Appointment", "Check In",
                "My Journey", "Medical History", "Billing", "Discharge Summary",
                "Waiting List", "My Caregivers", "Give Feedback",
                "Notifications", "Hospital Assistant"
        };
    }

    @Override
    public String getRoleDescription() {
        int age = getAge();
        return age >= 0 ? "Patient, age " + age : "Patient";
    }

    /** Patients appear in doctor drop-downs by name and id, not by role. */
    @Override
    public String toString() {
        return getFullName() + " (" + getUserId() + ")";
    }

    /** OVERRIDES {@link User#toFileString()} to append the patient-only columns. */
    @Override
    public String toFileString() {
        return toBaseFileString() + "|" + dob + "|" + insuranceNetwork + "|"
                + medicalHistorySummary.replace("|", ";");
    }
}
