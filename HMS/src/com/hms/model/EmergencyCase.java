package com.hms.model;

/**
 * An emergency attendance awaiting or receiving treatment, carrying the triage
 * priority assigned at the door.
 * <p>
 * This records an operational priority only. It is deliberately NOT a diagnosis:
 * the priority is entered by staff, never inferred by the system.
 */
public class EmergencyCase implements Identifiable {

    /** Standard three-level triage priority. */
    public enum Priority {
        CRITICAL("Critical", "Immediate attention required", 1),
        URGENT("Urgent", "To be seen soon", 2),
        NORMAL("Normal", "Routine emergency attendance", 3);

        private final String label;
        private final String note;
        private final int rank;

        Priority(String label, String note, int rank) {
            this.label = label; this.note = note; this.rank = rank;
        }

        public String getLabel() { return label; }
        public String getNote() { return note; }
        /** Lower rank sorts first, so CRITICAL always reaches the top of a list. */
        public int getRank() { return rank; }

        public static Priority fromString(String s) {
            if (s != null) {
                for (Priority p : values()) {
                    if (p.name().equalsIgnoreCase(s.trim())
                            || p.label.equalsIgnoreCase(s.trim())) return p;
                }
            }
            return NORMAL;
        }

        @Override public String toString() { return label; }
    }

    /** Where the case has got to. */
    public enum Status {
        WAITING("Waiting"),
        IN_TREATMENT("In Treatment"),
        ADMITTED("Admitted"),
        DISCHARGED("Discharged");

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

    private final String caseId;
    private final String patientId;
    private String doctorId;
    private final String arrivalDate;
    private final String arrivalTime;
    private Priority priority;
    private Status status;
    private final String complaint;
    private String bedId;

    public EmergencyCase(String caseId, String patientId, String doctorId,
                         String arrivalDate, String arrivalTime, Priority priority,
                         Status status, String complaint, String bedId) {
        this.caseId = caseId;
        this.patientId = patientId == null ? "" : patientId;
        this.doctorId = doctorId == null ? "" : doctorId;
        this.arrivalDate = arrivalDate == null ? "" : arrivalDate;
        this.arrivalTime = arrivalTime == null ? "" : arrivalTime;
        this.priority = priority == null ? Priority.NORMAL : priority;
        this.status = status == null ? Status.WAITING : status;
        this.complaint = complaint == null ? "" : complaint;
        this.bedId = bedId == null ? "" : bedId;
    }

    @Override public String getId() { return caseId; }
    public String getCaseId() { return caseId; }
    public String getPatientId() { return patientId; }

    public String getDoctorId() { return doctorId; }
    public void setDoctorId(String doctorId) {
        this.doctorId = doctorId == null ? "" : doctorId;
    }

    public String getArrivalDate() { return arrivalDate; }
    public String getArrivalTime() { return arrivalTime; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { if (priority != null) this.priority = priority; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { if (status != null) this.status = status; }

    public String getComplaint() { return complaint; }

    public String getBedId() { return bedId; }
    public void setBedId(String bedId) { this.bedId = bedId == null ? "" : bedId; }

    /** @return true while the case still needs somebody to act on it. */
    public boolean isOpen() {
        return status == Status.WAITING || status == Status.IN_TREATMENT;
    }

    @Override
    public String toFileString() {
        return String.join("|", caseId, patientId, doctorId, arrivalDate, arrivalTime,
                priority.name(), status.name(), complaint, bedId);
    }
}
