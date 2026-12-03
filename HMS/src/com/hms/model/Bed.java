package com.hms.model;

/**
 * One physical bed inside a {@link Ward}.
 * <p>
 * The existing {@code Ward} class records only a capacity number, which is
 * enough to say how big a ward is but not which beds are free. {@code Bed}
 * adds that detail without altering {@code Ward}, so every existing screen that
 * reads wards keeps working exactly as before.
 */
public class Bed implements Identifiable {

    /** The four states a bed can be in on a real ward board. */
    public enum Status {
        AVAILABLE("Available"),
        OCCUPIED("Occupied"),
        RESERVED("Reserved"),
        CLEANING("Cleaning");

        private final String label;
        Status(String label) { this.label = label; }
        public String getLabel() { return label; }

        /** Lenient lookup: an unknown or blank value falls back to AVAILABLE. */
        public static Status fromString(String s) {
            if (s != null) {
                for (Status st : values()) {
                    if (st.name().equalsIgnoreCase(s.trim())
                            || st.label.equalsIgnoreCase(s.trim())) return st;
                }
            }
            return AVAILABLE;
        }

        @Override public String toString() { return label; }
    }

    private final String bedId;
    private String wardId;
    private String label;
    private Status status;
    private String patientId;

    public Bed(String bedId, String wardId, String label, Status status, String patientId) {
        this.bedId = bedId;
        this.wardId = wardId == null ? "" : wardId;
        this.label = label == null ? "" : label;
        this.status = status == null ? Status.AVAILABLE : status;
        this.patientId = patientId == null ? "" : patientId;
    }

    @Override public String getId() { return bedId; }
    public String getBedId() { return bedId; }

    public String getWardId() { return wardId; }
    public void setWardId(String wardId) { this.wardId = wardId == null ? "" : wardId; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label == null ? "" : label; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { if (status != null) this.status = status; }

    public String getPatientId() { return patientId; }
    public void setPatientId(String patientId) {
        this.patientId = patientId == null ? "" : patientId;
    }

    public boolean isOccupied() { return status == Status.OCCUPIED; }
    public boolean isFree() { return status == Status.AVAILABLE; }

    /** Frees the bed and clears whoever was in it, in one call. */
    public void release() {
        this.status = Status.CLEANING;
        this.patientId = "";
    }

    @Override
    public String toFileString() {
        return String.join("|", bedId, wardId, label, status.name(), patientId);
    }

    @Override
    public String toString() { return label + " (" + status.getLabel() + ")"; }
}
