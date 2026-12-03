package com.hms.service;

import com.hms.model.RosterEntry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Doctor shift rosters, designed and modified by Medical Managers.
 * <p>
 * The business rule "a doctor holds at most one shift per day" is enforced by
 * {@link #assignShift} as an upsert: re-assigning a day the doctor already works
 * replaces that row instead of creating a duplicate, so a manager can correct a
 * roster without first deleting the old entry.
 */
public class RosterService extends BaseService<RosterEntry> {

    /** The week, in display order, used by every roster drop-down and grid. */
    public static final List<String> DAYS = Arrays.asList(
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday");

    @Override protected String fileName() { return "roster.txt"; }
    @Override protected String idPrefix() { return "R"; }
    @Override protected int minimumFields() { return 3; }

    @Override
    protected RosterEntry parse(String[] p) {
        RosterEntry.Shift shift = RosterEntry.Shift.fromName(p[2], null);
        if (shift == null) return null; // unknown shift name: skip this row rather than guess
        return new RosterEntry(p[0], p[1], shift);
    }

    public List<RosterEntry> getByDoctor(String doctorId) {
        List<RosterEntry> result = new ArrayList<>();
        for (RosterEntry r : getAll()) {
            if (r.getDoctorId().equals(doctorId)) result.add(r);
        }
        result.sort((a, b) -> Integer.compare(
                DAYS.indexOf(a.getDayOfWeek()), DAYS.indexOf(b.getDayOfWeek())));
        return result;
    }

    public RosterEntry findByDoctorAndDay(String doctorId, String dayOfWeek) {
        if (doctorId == null || dayOfWeek == null) return null;
        for (RosterEntry r : getAll()) {
            if (r.getDoctorId().equals(doctorId)
                    && r.getDayOfWeek().equalsIgnoreCase(dayOfWeek.trim())) return r;
        }
        return null;
    }

    /** @return true when this doctor works at all during the week. */
    public boolean hasAnyShift(String doctorId) {
        return !getByDoctor(doctorId).isEmpty();
    }

    /** Add-or-replace, enforcing one shift per doctor per day. */
    public void assignShift(String doctorId, String dayOfWeek, RosterEntry.Shift shift) {
        List<RosterEntry> list = getAll();
        boolean found = false;
        for (RosterEntry r : list) {
            if (r.getDoctorId().equals(doctorId) && r.getDayOfWeek().equalsIgnoreCase(dayOfWeek)) {
                r.setShift(shift);
                found = true;
                break;
            }
        }
        if (!found) list.add(new RosterEntry(doctorId, dayOfWeek, shift));
        saveAll(list);
    }

    /** @return true when a shift was actually removed. */
    public boolean deleteShift(String doctorId, String dayOfWeek) {
        List<RosterEntry> list = getAll();
        boolean removed = list.removeIf(r -> r.getDoctorId().equals(doctorId)
                && r.getDayOfWeek().equalsIgnoreCase(dayOfWeek));
        if (removed) saveAll(list);
        return removed;
    }

    /** Removes every shift belonging to a doctor - used when their account is deleted. */
    public int deleteAllForDoctor(String doctorId) {
        List<RosterEntry> list = getAll();
        int before = list.size();
        list.removeIf(r -> r.getDoctorId().equals(doctorId));
        saveAll(list);
        return before - list.size();
    }
}
