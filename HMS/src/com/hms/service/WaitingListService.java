package com.hms.service;

import com.hms.model.WaitingListEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The queue a patient joins when a doctor's clinic is already full.
 * <p>
 * Queue position is calculated from the order entries were joined rather than
 * stored on the record, so removing somebody can never leave stale numbers
 * behind.
 */
public class WaitingListService extends BaseService<WaitingListEntry> {

    @Override protected String fileName() { return "waitinglist.txt"; }
    @Override protected String idPrefix() { return "WL"; }
    @Override protected int minimumFields() { return 6; }

    @Override
    protected WaitingListEntry parse(String[] p) {
        return new WaitingListEntry(p[0], p[1], p[2], p[3], p[4],
                WaitingListEntry.Status.fromString(p[5]),
                p.length > 6 ? p[6] : "");
    }

    /** The live queue for one doctor on one date, in join order. */
    public List<WaitingListEntry> queueFor(String doctorId, String date) {
        List<WaitingListEntry> result = new ArrayList<>();
        if (doctorId == null) return result;
        for (WaitingListEntry e : getAll()) {
            if (doctorId.equals(e.getDoctorId()) && e.isActive()
                    && (date == null || date.equals(e.getRequestedDate()))) {
                result.add(e);
            }
        }
        result.sort(Comparator.comparing(WaitingListEntry::getJoinedOn));
        return result;
    }

    /**
     * A patient's place in the queue, counting from 1.
     *
     * @return the position, or 0 when that patient is not queued
     */
    public int positionOf(String patientId, String doctorId, String date) {
        List<WaitingListEntry> queue = queueFor(doctorId, date);
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).getPatientId().equals(patientId)) return i + 1;
        }
        return 0;
    }

    /** The entry that should be offered a slot that has just freed up. */
    public WaitingListEntry nextInLine(String doctorId, String date) {
        List<WaitingListEntry> queue = queueFor(doctorId, date);
        return queue.isEmpty() ? null : queue.get(0);
    }

    public List<WaitingListEntry> getByPatient(String patientId) {
        List<WaitingListEntry> result = new ArrayList<>();
        if (patientId == null) return result;
        for (WaitingListEntry e : getAll()) {
            if (patientId.equals(e.getPatientId())) result.add(e);
        }
        return result;
    }

    /** True when this patient is already queued for that doctor on that date. */
    public boolean alreadyQueued(String patientId, String doctorId, String date) {
        return positionOf(patientId, doctorId, date) > 0;
    }
}
