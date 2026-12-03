package com.hms.model;

/**
 * One line of the system activity log: who did what, and when.
 * <p>
 * The record stores the acting user's name alongside the id, so the log stays
 * readable even if that account is later renamed or deactivated.
 */
public class AuditEntry implements Identifiable {

    private final String entryId;
    private final String userId;
    private final String userName;
    private final String role;
    private final String action;
    private final String details;
    private final String date;
    private final String time;

    public AuditEntry(String entryId, String userId, String userName, String role,
                      String action, String details, String date, String time) {
        this.entryId = entryId;
        this.userId = userId == null ? "" : userId;
        this.userName = userName == null ? "" : userName;
        this.role = role == null ? "" : role;
        this.action = action == null ? "" : action;
        this.details = details == null ? "" : details;
        this.date = date == null ? "" : date;
        this.time = time == null ? "" : time;
    }

    @Override public String getId() { return entryId; }
    public String getEntryId() { return entryId; }
    public String getUserId() { return userId; }
    public String getUserName() { return userName; }
    public String getRole() { return role; }
    public String getAction() { return action; }
    public String getDetails() { return details; }
    public String getDate() { return date; }
    public String getTime() { return time; }

    @Override
    public String toFileString() {
        return String.join("|", entryId, userId, userName, role, action, details, date, time);
    }
}
