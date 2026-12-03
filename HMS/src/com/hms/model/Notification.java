package com.hms.model;

/**
 * One message addressed to one user - a new appointment, a lab result, a
 * payment, a critical patient alert. Notifications always point at a real user
 * and, where relevant, at the real record that caused them.
 */
public class Notification implements Identifiable {

    /** What kind of event produced the message, used for the icon and filtering. */
    public enum Type {
        APPOINTMENT("Appointment"),
        RESULT("Result"),
        PRESCRIPTION("Prescription"),
        BILLING("Billing"),
        EMERGENCY("Emergency"),
        SYSTEM("System");

        private final String label;
        Type(String label) { this.label = label; }
        public String getLabel() { return label; }

        public static Type fromString(String s) {
            if (s != null) {
                for (Type t : values()) {
                    if (t.name().equalsIgnoreCase(s.trim())
                            || t.label.equalsIgnoreCase(s.trim())) return t;
                }
            }
            return SYSTEM;
        }

        @Override public String toString() { return label; }
    }

    private final String notificationId;
    private final String userId;
    private final Type type;
    private final String message;
    private final String date;
    private final String time;
    private boolean read;
    private final String relatedId;

    public Notification(String notificationId, String userId, Type type, String message,
                        String date, String time, boolean read, String relatedId) {
        this.notificationId = notificationId;
        this.userId = userId == null ? "" : userId;
        this.type = type == null ? Type.SYSTEM : type;
        this.message = message == null ? "" : message;
        this.date = date == null ? "" : date;
        this.time = time == null ? "" : time;
        this.read = read;
        this.relatedId = relatedId == null ? "" : relatedId;
    }

    @Override public String getId() { return notificationId; }
    public String getNotificationId() { return notificationId; }
    public String getUserId() { return userId; }
    public Type getType() { return type; }
    public String getMessage() { return message; }
    public String getDate() { return date; }
    public String getTime() { return time; }
    public String getRelatedId() { return relatedId; }

    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }

    @Override
    public String toFileString() {
        return String.join("|", notificationId, userId, type.name(), message,
                date, time, String.valueOf(read), relatedId);
    }
}
