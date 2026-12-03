package com.hms.model;

/**
 * A patient queued for a doctor whose clinic is already full on a given date.
 * <p>
 * Position in the queue is derived from the order entries were joined rather
 * than stored, so it can never drift out of step when somebody is removed.
 */
public class WaitingListEntry implements Identifiable {

    public enum Status {
        WAITING("Waiting"),
        OFFERED("Slot Offered"),
        BOOKED("Booked"),
        CANCELLED("Cancelled");

        private final String label;
        Status(String label) { this.label = label; }
        public String getLabel() { return label; }

        public static Status fromString(String s) {
            if (s != null) {
                for (Status st : values()) {
                    if (st.name().equalsIgnoreCase(s.trim())
                            || st.label.equalsIgnoreCase(s.trim())) return st;
                }
            }
            return WAITING;
        }

        @Override public String toString() { return label; }
    }

    private final String entryId;
    private final String patientId;
    private final String doctorId;
    private final String requestedDate;
    private final String joinedOn;
    private Status status;
    private final String reason;

    public WaitingListEntry(String entryId, String patientId, String doctorId,
                            String requestedDate, String joinedOn, Status status,
                            String reason) {
        this.entryId = entryId;
        this.patientId = patientId == null ? "" : patientId;
        this.doctorId = doctorId == null ? "" : doctorId;
        this.requestedDate = requestedDate == null ? "" : requestedDate;
        this.joinedOn = joinedOn == null ? "" : joinedOn;
        this.status = status == null ? Status.WAITING : status;
        this.reason = reason == null ? "" : reason;
    }

    @Override public String getId() { return entryId; }
    public String getEntryId() { return entryId; }
    public String getPatientId() { return patientId; }
    public String getDoctorId() { return doctorId; }
    public String getRequestedDate() { return requestedDate; }
    public String getJoinedOn() { return joinedOn; }
    public String getReason() { return reason; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { if (status != null) this.status = status; }

    public boolean isActive() {
        return status == Status.WAITING || status == Status.OFFERED;
    }

    @Override
    public String toFileString() {
        return String.join("|", entryId, patientId, doctorId, requestedDate,
                joinedOn, status.name(), reason);
    }
}
