package com.hms.service;

import com.hms.model.AuditEntry;
import com.hms.model.User;
import com.hms.util.FileStorage;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * System activity log. Every entry names the acting user, what they did and
 * when, so an administrator can review who changed what.
 */
public class AuditService extends BaseService<AuditEntry> {

    @Override protected String fileName() { return "audit.txt"; }
    @Override protected String idPrefix() { return "AU"; }
    @Override protected int minimumFields() { return 8; }

    @Override
    protected AuditEntry parse(String[] p) {
        return new AuditEntry(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7]);
    }

    /**
     * Records an action. Failure to write the log must never take the
     * application down with it, so any problem here is swallowed deliberately.
     */
    public void log(User actor, String action, String details) {
        try {
            Date now = new Date();
            add(new AuditEntry(nextId(),
                    actor == null ? "" : actor.getUserId(),
                    actor == null ? "System" : actor.getFullName(),
                    actor == null ? "System" : actor.getRole(),
                    FileStorage.sanitise(action),
                    FileStorage.sanitise(details),
                    new SimpleDateFormat("yyyy-MM-dd").format(now),
                    new SimpleDateFormat("HH:mm:ss").format(now)));
        } catch (RuntimeException ex) {
            System.err.println("[HMS] Audit entry could not be written: " + ex.getMessage());
        }
    }

    /** Most recent activity first. */
    public List<AuditEntry> getRecent(int limit) {
        List<AuditEntry> all = new ArrayList<>(getAll());
        all.sort((a, b) -> (b.getDate() + b.getTime()).compareTo(a.getDate() + a.getTime()));
        return all.size() <= limit ? all : new ArrayList<>(all.subList(0, limit));
    }

    public List<AuditEntry> getByUser(String userId) {
        List<AuditEntry> result = new ArrayList<>();
        if (userId == null) return result;
        for (AuditEntry e : getAll()) {
            if (userId.equals(e.getUserId())) result.add(e);
        }
        return result;
    }
}
