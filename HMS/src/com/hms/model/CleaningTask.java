package com.hms.model;

/**
 * One turnaround job for the housekeeping team: a bed to strip and clean, a
 * consultation room to reset between clinics, or a ward area to service.
 * <p>
 * Housekeeping is the one operational team in the hospital that had no record of
 * its own. Its work was previously only visible as a side-effect - a bed sitting
 * at {@link Bed.Status#CLEANING} with nothing saying who was dealing with it or
 * when it was raised. This class is deliberately the smallest thing that fixes
 * that: an area, a state, and who closed it. It introduces no new concept of a
 * ward, a bed or a user, and reuses the ids of all three.
 */
public class CleaningTask implements Identifiable {

    /** The three states a turnaround job moves through. */
    public enum Status {
        PENDING("Pending"),
        IN_PROGRESS("In Progress"),
        COMPLETED("Completed");

        private final String label;

        Status(String label) { this.label = label; }

        public String getLabel() { return label; }

        /** Lenient lookup: an unknown or blank value falls back to PENDING. */
        public static Status fromName(String s) {
            if (s != null) {
                String t = s.trim();
                for (Status st : values()) {
                    if (st.name().equalsIgnoreCase(t) || st.label.equalsIgnoreCase(t)) return st;
                }
            }
            return PENDING;
        }

        @Override public String toString() { return label; }
    }

    private final String taskId;
    private final String wardId;
    /** Empty when the job is for the whole area rather than one bed. */
    private final String bedId;
    private String description;
    private Status status;
    /** User id of the housekeeping account that took the job, or empty. */
    private String assignedTo;
    private final String raisedDate;
    private String completedDate;
    private String notes;

    public CleaningTask(String taskId, String wardId, String bedId, String description,
                        Status status, String assignedTo, String raisedDate,
                        String completedDate, String notes) {
        this.taskId = taskId;
        this.wardId = wardId == null ? "" : wardId;
        this.bedId = bedId == null ? "" : bedId;
        this.description = description == null ? "" : description;
        this.status = status == null ? Status.PENDING : status;
        this.assignedTo = assignedTo == null ? "" : assignedTo;
        this.raisedDate = raisedDate == null ? "" : raisedDate;
        this.completedDate = completedDate == null ? "" : completedDate;
        this.notes = notes == null ? "" : notes;
    }

    @Override public String getId() { return taskId; }

    public String getTaskId() { return taskId; }
    public String getWardId() { return wardId; }
    public String getBedId() { return bedId; }
    public String getRaisedDate() { return raisedDate; }

    public String getDescription() { return description; }
    public void setDescription(String s) { this.description = s == null ? "" : s; }

    public Status getStatus() { return status; }
    public void setStatus(Status s) { if (s != null) this.status = s; }

    public String getAssignedTo() { return assignedTo; }
    public void setAssignedTo(String s) { this.assignedTo = s == null ? "" : s; }

    public String getCompletedDate() { return completedDate; }
    public void setCompletedDate(String s) { this.completedDate = s == null ? "" : s; }

    public String getNotes() { return notes; }
    public void setNotes(String s) { this.notes = s == null ? "" : s; }

    /** @return {@code true} when this job concerns one specific bed. */
    public boolean isBedTask() { return !bedId.trim().isEmpty(); }

    public boolean isClosed() { return status == Status.COMPLETED; }

    /** Marks the job finished by one member of the housekeeping team. */
    public void complete(String userId, String today, String closingNote) {
        this.status = Status.COMPLETED;
        this.assignedTo = userId == null ? this.assignedTo : userId;
        this.completedDate = today == null ? "" : today;
        if (closingNote != null && !closingNote.trim().isEmpty()) this.notes = closingNote.trim();
    }

    @Override
    public String toFileString() {
        return String.join("|", taskId, wardId, bedId, c(description), status.name(),
                assignedTo, raisedDate, completedDate, c(notes));
    }

    private static String c(String s) {
        return s == null ? "" : s.replace("|", ";").replace("\n", " ").replace("\r", " ");
    }

    @Override
    public String toString() { return taskId + " - " + description; }
}
