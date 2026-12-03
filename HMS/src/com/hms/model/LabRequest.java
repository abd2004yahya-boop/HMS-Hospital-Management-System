package com.hms.model;

/**
 * A doctor's request to Admin Staff for a lab test, X-ray or specialised imaging.
 * <p>
 * This class closes the clinical loop required by the brief: the doctor raises
 * the request ({@link Status#PENDING}), Admin Staff schedules it into a physical
 * Lab or Imaging Room ({@link Status#SCHEDULED}, {@code roomId} set), and then
 * keys in the finding ({@link Status#COMPLETED}, {@code resultNotes} set). The
 * completed result is written back onto the patient's assessment record so the
 * patient can read it in Medical History.
 */
public class LabRequest implements Identifiable {

    public enum Status {
        PENDING("Pending"),
        SCHEDULED("Scheduled"),
        COMPLETED("Completed"),
        CANCELLED("Cancelled");

        private final String label;

        Status(String label) { this.label = label; }

        public String getLabel() { return label; }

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

    /** The three request categories named in the brief. */
    public enum RequestType {
        LAB_TEST("Lab Test", Ward.AssetType.LAB),
        XRAY("X-ray", Ward.AssetType.IMAGING_ROOM),
        IMAGING("Specialised Imaging", Ward.AssetType.IMAGING_ROOM);

        private final String label;
        private final Ward.AssetType requiredAsset;

        RequestType(String label, Ward.AssetType requiredAsset) {
            this.label = label;
            this.requiredAsset = requiredAsset;
        }

        public String getLabel() { return label; }

        /** Which category of physical asset can fulfil this request. */
        public Ward.AssetType getRequiredAsset() { return requiredAsset; }

        public static RequestType fromString(String s, RequestType fallback) {
            if (s != null) {
                String t = s.trim();
                for (RequestType r : values()) {
                    if (r.name().equalsIgnoreCase(t) || r.label.equalsIgnoreCase(t)) return r;
                }
            }
            return fallback;
        }

        @Override
        public String toString() { return label; }
    }

    private final String requestId;
    private final String doctorId;
    private final String patientId;
    /** Assessment this result should be attached to; may be empty. */
    private final String assessmentId;
    private final RequestType type;
    private String clinicalNotes;
    private Status status;
    private final String requestDate;
    private String roomId;       // Lab / imaging room allocated by Admin
    private String resultNotes;  // finding keyed in by Admin on completion
    private String completedDate;

    public LabRequest(String requestId, String doctorId, String patientId, String assessmentId,
                      RequestType type, String clinicalNotes, Status status, String requestDate,
                      String roomId, String resultNotes, String completedDate) {
        this.requestId = requestId;
        this.doctorId = doctorId;
        this.patientId = patientId;
        this.assessmentId = assessmentId == null ? "" : assessmentId;
        this.type = type == null ? RequestType.LAB_TEST : type;
        this.clinicalNotes = clinicalNotes == null ? "" : clinicalNotes;
        this.status = status == null ? Status.PENDING : status;
        this.requestDate = requestDate;
        this.roomId = roomId == null ? "" : roomId;
        this.resultNotes = resultNotes == null ? "" : resultNotes;
        this.completedDate = completedDate == null ? "" : completedDate;
    }

    @Override
    public String getId() { return requestId; }

    public String getRequestId() { return requestId; }
    public String getDoctorId() { return doctorId; }
    public String getPatientId() { return patientId; }
    public String getAssessmentId() { return assessmentId; }
    public RequestType getType() { return type; }
    public String getRequestDate() { return requestDate; }

    public String getClinicalNotes() { return clinicalNotes; }
    public void setClinicalNotes(String s) { this.clinicalNotes = s == null ? "" : s; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { if (status != null) this.status = status; }

    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId == null ? "" : roomId; }

    public String getResultNotes() { return resultNotes; }
    public void setResultNotes(String s) { this.resultNotes = s == null ? "" : s; }

    public String getCompletedDate() { return completedDate; }

    /** Marks the request fulfilled and records the finding. */
    public void complete(String result, String today) {
        this.resultNotes = result == null ? "" : result;
        this.status = Status.COMPLETED;
        this.completedDate = today == null ? "" : today;
    }

    /** Books the request into a physical lab or imaging room. */
    public void schedule(String allocatedRoomId) {
        this.roomId = allocatedRoomId == null ? "" : allocatedRoomId;
        this.status = Status.SCHEDULED;
    }

    public boolean hasResult() { return !resultNotes.trim().isEmpty(); }

    @Override
    public String toFileString() {
        return String.join("|", requestId, doctorId, patientId, assessmentId, type.name(),
                c(clinicalNotes), status.name(), requestDate, roomId, c(resultNotes), completedDate);
    }

    private static String c(String s) {
        return s == null ? "" : s.replace("|", ";").replace("\n", " ").replace("\r", " ");
    }

    @Override
    public String toString() { return requestId + " - " + type.getLabel(); }
}
