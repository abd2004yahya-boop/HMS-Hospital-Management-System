package com.hms.model;

/**
 * A patient's booking against one of a doctor's rostered consultation slots.
 * When a doctor confirms the booking, Admin's consultation-room inventory is
 * consulted and an available room id is written into {@code roomId}.
 */
public class Appointment implements Identifiable {

    /**
     * The lifecycle a booking moves through.
     * <p>
     * CHECKED_IN, WAITING and IN_CONSULTATION were added so the patient journey
     * can be tracked from arrival to completion. They sit between CONFIRMED and
     * COMPLETED and are treated as active, because a patient who has arrived is
     * still occupying the doctor's slot. Adding constants is backward
     * compatible: {@link #fromName(String, Status)} already falls back for any
     * value it does not recognise, so appointment rows written before this
     * change continue to load unaltered.
     */
    public enum Status {
        PENDING("Awaiting confirmation", 0),
        CONFIRMED("Confirmed", 1),
        CHECKED_IN("Checked In", 2),
        WAITING("Waiting", 3),
        IN_CONSULTATION("In Consultation", 4),
        COMPLETED("Completed", 5),
        CANCELLED("Cancelled", -1);

        private final String label;
        private final int step;

        Status(String label, int step) { this.label = label; this.step = step; }

        public String getLabel() { return label; }

        /**
         * Position along the patient journey, used to drive the progress
         * tracker. CANCELLED is -1 because it leaves the journey entirely.
         */
        public int getStep() { return step; }

        /** @return true when the booking still occupies the doctor's slot. */
        public boolean isActive() {
            return this == PENDING || this == CONFIRMED || this == CHECKED_IN
                    || this == WAITING || this == IN_CONSULTATION;
        }

        /** @return true once the patient has physically arrived. */
        public boolean hasArrived() {
            return this == CHECKED_IN || this == WAITING || this == IN_CONSULTATION
                    || this == COMPLETED;
        }

        public static Status fromName(String name, Status fallback) {
            if (name != null) {
                for (Status s : values()) {
                    if (s.name().equalsIgnoreCase(name.trim())) return s;
                }
            }
            return fallback;
        }

        @Override
        public String toString() { return label; }
    }

    private final String appointmentId;
    private final String patientId;
    private final String doctorId;
    private String date;   // yyyy-MM-dd
    private String time;   // HH:mm
    private Status status;
    private String roomId; // allocated consultation room, empty until confirmed
    private String reason;

    public Appointment(String appointmentId, String patientId, String doctorId, String date,
                       String time, Status status, String roomId, String reason) {
        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.date = date;
        this.time = time;
        this.status = status == null ? Status.PENDING : status;
        this.roomId = roomId == null ? "" : roomId;
        this.reason = reason == null ? "" : reason;
    }

    @Override
    public String getId() { return appointmentId; }

    public String getAppointmentId() { return appointmentId; }
    public String getPatientId() { return patientId; }
    public String getDoctorId() { return doctorId; }

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { if (status != null) this.status = status; }

    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId == null ? "" : roomId; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason == null ? "" : reason; }

    /** @return true when a patient is still allowed to reschedule or cancel this booking. */
    public boolean isChangeable() { return status.isActive(); }

    @Override
    public String toFileString() {
        return String.join("|", appointmentId, patientId, doctorId, date, time,
                status.name(), roomId, reason.replace("|", ";"));
    }

    @Override
    public String toString() { return appointmentId + " - " + date + " " + time; }
}
