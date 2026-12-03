package com.hms.model;

/**
 * A digital medication prescription written onto a patient's record.
 * <p>
 * The prescription is authored by a doctor and <em>fulfilled</em> by the
 * pharmacy. Those are two different jobs, so the dispensing state lives here
 * beside the medication rather than in a parallel store: the doctor owns the
 * clinical fields, the pharmacy owns {@link DispenseStatus}, and neither can
 * reach the other's screens.
 */
public class Prescription implements Identifiable {

    /** Where a prescription has reached on its way through the dispensary. */
    public enum DispenseStatus {
        PENDING("Pending"),
        PROCESSING("Processing"),
        DISPENSED("Dispensed");

        private final String label;

        DispenseStatus(String label) { this.label = label; }

        public String getLabel() { return label; }

        /** Lenient lookup: an unknown or blank value falls back to PENDING. */
        public static DispenseStatus fromName(String s) {
            if (s != null) {
                String t = s.trim();
                for (DispenseStatus d : values()) {
                    if (d.name().equalsIgnoreCase(t) || d.label.equalsIgnoreCase(t)) return d;
                }
            }
            return PENDING;
        }

        @Override public String toString() { return label; }
    }

    private final String prescriptionId;
    private final String assessmentId;
    private final String patientId;
    private final String doctorId;
    private String medication;
    private String dosage;
    private String frequency;
    private int durationDays;
    private String instructions;
    private final String date;

    // ---- fulfilment, owned by the pharmacy ----
    private DispenseStatus dispenseStatus = DispenseStatus.PENDING;
    private String dispensedBy = "";
    private String dispensedDate = "";
    private String pharmacyNotes = "";

    public Prescription(String prescriptionId, String assessmentId, String patientId, String doctorId,
                        String medication, String dosage, String frequency, int durationDays,
                        String instructions, String date) {
        this.prescriptionId = prescriptionId;
        this.assessmentId = assessmentId;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.medication = medication == null ? "" : medication;
        this.dosage = dosage == null ? "" : dosage;
        this.frequency = frequency == null ? "" : frequency;
        this.durationDays = Math.max(1, durationDays);
        this.instructions = instructions == null ? "" : instructions;
        this.date = date;
    }

    @Override
    public String getId() { return prescriptionId; }

    public String getPrescriptionId() { return prescriptionId; }
    public String getAssessmentId() { return assessmentId; }
    public String getPatientId() { return patientId; }
    public String getDoctorId() { return doctorId; }
    public String getDate() { return date; }

    public String getMedication() { return medication; }
    public void setMedication(String medication) { this.medication = medication; }

    public String getDosage() { return dosage; }
    public void setDosage(String dosage) { this.dosage = dosage; }

    public String getFrequency() { return frequency; }
    public void setFrequency(String frequency) { this.frequency = frequency; }

    public int getDurationDays() { return durationDays; }
    public void setDurationDays(int durationDays) { this.durationDays = Math.max(1, durationDays); }

    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }

    // ---- fulfilment ----

    public DispenseStatus getDispenseStatus() { return dispenseStatus; }

    public void setDispenseStatus(DispenseStatus s) {
        if (s != null) this.dispenseStatus = s;
    }

    /** User id of the pharmacy account that dispensed this item, or empty. */
    public String getDispensedBy() { return dispensedBy; }
    public void setDispensedBy(String s) { this.dispensedBy = s == null ? "" : s; }

    public String getDispensedDate() { return dispensedDate; }
    public void setDispensedDate(String s) { this.dispensedDate = s == null ? "" : s; }

    /** Free-text note from the dispensary, e.g. a substitution or a counselling note. */
    public String getPharmacyNotes() { return pharmacyNotes; }
    public void setPharmacyNotes(String s) { this.pharmacyNotes = s == null ? "" : s; }

    /**
     * Marks the item handed to the patient.
     *
     * @param pharmacistUserId the dispensing account
     * @param today            the date of issue
     * @param notes            optional dispensary note
     */
    public void markDispensed(String pharmacistUserId, String today, String notes) {
        this.dispenseStatus = DispenseStatus.DISPENSED;
        this.dispensedBy = pharmacistUserId == null ? "" : pharmacistUserId;
        this.dispensedDate = today == null ? "" : today;
        if (notes != null && !notes.trim().isEmpty()) this.pharmacyNotes = notes.trim();
    }

    public boolean isDispensed() { return dispenseStatus == DispenseStatus.DISPENSED; }

    /** @return a pharmacy-style one-liner, e.g. "Amoxicillin 500mg - 3x daily for 7 day(s)". */
    public String getSummary() {
        return medication + " " + dosage + " - " + frequency + " for " + durationDays + " day(s)";
    }

    /**
     * Four fulfilment columns are appended after the original ten. Rows written
     * before the dispensary existed are ten fields long and still load - the
     * service treats the extra columns as optional and defaults them to
     * {@link DispenseStatus#PENDING}, which is exactly what an un-dispensed
     * prescription is.
     */
    @Override
    public String toFileString() {
        return String.join("|", prescriptionId, assessmentId, patientId, doctorId,
                c(medication), c(dosage), c(frequency), String.valueOf(durationDays),
                c(instructions), date,
                dispenseStatus.name(), dispensedBy, dispensedDate, c(pharmacyNotes));
    }

    private static String c(String s) {
        return s == null ? "" : s.replace("|", ";").replace("\n", " ").replace("\r", " ");
    }

    @Override
    public String toString() { return prescriptionId + " - " + medication; }
}
