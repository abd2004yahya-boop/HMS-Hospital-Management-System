package com.hms.service;

import com.hms.model.Notification;
import com.hms.util.FileStorage;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * The notification inbox. Every message is addressed to exactly one user id.
 * <p>
 * INHERITANCE: storage and CRUD come from {@link BaseService}.
 */
public class NotificationService extends BaseService<Notification> {

    @Override protected String fileName() { return "notifications.txt"; }
    @Override protected String idPrefix() { return "N"; }
    @Override protected int minimumFields() { return 7; }

    @Override
    protected Notification parse(String[] p) {
        return new Notification(p[0], p[1], Notification.Type.fromString(p[2]),
                p[3], p[4], p[5], Boolean.parseBoolean(p[6].trim()),
                p.length > 7 ? p[7] : "");
    }

    /** Newest first, so the inbox reads the way a user expects. */
    public List<Notification> getForUser(String userId) {
        List<Notification> result = new ArrayList<>();
        if (userId == null || userId.trim().isEmpty()) return result;
        for (Notification n : getAll()) {
            if (userId.trim().equals(n.getUserId())) result.add(n);
        }
        result.sort((a, b) -> (b.getDate() + b.getTime()).compareTo(a.getDate() + a.getTime()));
        return result;
    }

    public List<Notification> getUnreadForUser(String userId) {
        List<Notification> result = new ArrayList<>();
        for (Notification n : getForUser(userId)) if (!n.isRead()) result.add(n);
        return result;
    }

    public int unreadCount(String userId) { return getUnreadForUser(userId).size(); }

    /** Raises a message for a user, stamped with the current date and time. */
    public Notification push(String userId, Notification.Type type, String message,
                             String relatedId) {
        Date now = new Date();
        Notification n = new Notification(nextId(), userId, type,
                FileStorage.sanitise(message),
                new SimpleDateFormat("yyyy-MM-dd").format(now),
                new SimpleDateFormat("HH:mm").format(now),
                false, relatedId);
        add(n);
        return n;
    }

    public void markRead(String notificationId) {
        Notification n = findById(notificationId);
        if (n != null && !n.isRead()) { n.setRead(true); update(n); }
    }

    public void markAllRead(String userId) {
        List<Notification> all = getAll();
        boolean changed = false;
        for (Notification n : all) {
            if (userId != null && userId.trim().equals(n.getUserId()) && !n.isRead()) {
                n.setRead(true);
                changed = true;
            }
        }
        if (changed) saveAll(all);
    }
}
