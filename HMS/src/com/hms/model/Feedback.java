package com.hms.model;

/** A patient's rating and comments on a doctor and on the clinic visit itself. */
public class Feedback implements Identifiable {

    private final String feedbackId;
    private final String patientId;
    private final String doctorId;
    private final String appointmentId;
    private final int doctorRating;   // 1-5, the doctor
    private final int facilityRating; // 1-5, the clinic visit
    private final String comments;
    private final String date;

    public Feedback(String feedbackId, String patientId, String doctorId, String appointmentId,
                    int doctorRating, int facilityRating, String comments, String date) {
        this.feedbackId = feedbackId;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.appointmentId = appointmentId;
        this.doctorRating = clamp(doctorRating);
        this.facilityRating = clamp(facilityRating);
        this.comments = comments == null ? "" : comments;
        this.date = date;
    }

    private static int clamp(int r) { return Math.max(1, Math.min(5, r)); }

    @Override
    public String getId() { return feedbackId; }

    public String getFeedbackId() { return feedbackId; }
    public String getPatientId() { return patientId; }
    public String getDoctorId() { return doctorId; }
    public String getAppointmentId() { return appointmentId; }
    public int getDoctorRating() { return doctorRating; }
    public int getFacilityRating() { return facilityRating; }
    public String getComments() { return comments; }
    public String getDate() { return date; }

    /** @return the rating drawn as stars, e.g. "****-" for 4. */
    public String getStars() {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 5; i++) sb.append(i <= doctorRating ? '★' : '☆');
        return sb.toString();
    }

    @Override
    public String toFileString() {
        return String.join("|", feedbackId, patientId, doctorId, appointmentId,
                String.valueOf(doctorRating), String.valueOf(facilityRating),
                comments.replace("|", ";").replace("\n", " ").replace("\r", " "), date);
    }

    @Override
    public String toString() { return feedbackId + " - " + getStars(); }
}
