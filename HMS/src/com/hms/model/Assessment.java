package com.hms.model;

/**
 * One completed clinical assessment: the vital signs the doctor recorded, their
 * consultation notes, the diagnosis, any lab results keyed in afterwards, and the
 * automatically-derived {@link MedicalGrade}.
 * <p>
 * OOP CONCEPT - ENCAPSULATION: {@code grade} has no setter. It is derived inside
 * the constructor from {@code severityScore} so that an assessment can never be
 * left in a state where its grade disagrees with its score.
 */
public class Assessment implements Identifiable {

    private final String assessmentId;
    private final String patientId;
    private final String doctorId;
    private final String assessmentTypeId;
    /** Links back to the appointment this consultation fulfilled; may be empty for walk-ins. */
    private final String appointmentId;
    private final String date;
    private final int severityScore;   // 0-100, entered by the doctor
    private final MedicalGrade grade;  // derived, never set directly
    private final String vitalSigns;
    private String labResults;
    private final String consultationNotes;
    private final String diagnosis;

    public Assessment(String assessmentId, String patientId, String doctorId, String assessmentTypeId,
                      String appointmentId, String date, int severityScore, String vitalSigns,
                      String labResults, String consultationNotes, String diagnosis) {
        this.assessmentId = assessmentId;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.assessmentTypeId = assessmentTypeId;
        this.appointmentId = appointmentId == null ? "" : appointmentId;
        this.date = date;
        this.severityScore = Math.max(0, Math.min(100, severityScore));
        this.grade = MedicalGrade.classify(this.severityScore);
        this.vitalSigns = vitalSigns == null ? "" : vitalSigns;
        this.labResults = labResults == null ? "" : labResults;
        this.consultationNotes = consultationNotes == null ? "" : consultationNotes;
        this.diagnosis = diagnosis == null ? "" : diagnosis;
    }

    @Override
    public String getId() { return assessmentId; }

    public String getAssessmentId() { return assessmentId; }
    public String getPatientId() { return patientId; }
    public String getDoctorId() { return doctorId; }
    public String getAssessmentTypeId() { return assessmentTypeId; }
    public String getAppointmentId() { return appointmentId; }
    public String getDate() { return date; }
    public int getSeverityScore() { return severityScore; }
    public MedicalGrade getGrade() { return grade; }
    public String getVitalSigns() { return vitalSigns; }
    public String getConsultationNotes() { return consultationNotes; }
    public String getDiagnosis() { return diagnosis; }

    public String getLabResults() { return labResults; }

    /** Lab and imaging findings arrive after the consultation, so this one field is mutable. */
    public void setLabResults(String labResults) {
        this.labResults = labResults == null ? "" : labResults;
    }

    /** Appends a completed lab/imaging result to whatever is already recorded. */
    public void appendLabResult(String line) {
        if (line == null || line.trim().isEmpty()) return;
        this.labResults = labResults.isEmpty() ? line.trim() : labResults + "; " + line.trim();
    }

    @Override
    public String toFileString() {
        return String.join("|", assessmentId, patientId, doctorId, assessmentTypeId, appointmentId,
                date, String.valueOf(severityScore), grade.name(),
                clean(vitalSigns), clean(labResults), clean(consultationNotes), clean(diagnosis));
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace("|", ";").replace("\n", " ").replace("\r", " ");
    }

    @Override
    public String toString() {
        return assessmentId + " - " + date + " (" + grade.getLabel() + ")";
    }
}
