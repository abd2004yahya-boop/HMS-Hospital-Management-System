package com.hms.service;

import com.hms.model.Bed;
import com.hms.model.CleaningTask;
import com.hms.model.Ward;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Persistence and workflow for housekeeping turnaround jobs.
 * <p>
 * INHERITANCE: the whole of the CRUD implementation comes from
 * {@link BaseService}; this class supplies only the three pieces of knowledge
 * that are specific to a cleaning task - its file, its id prefix and how to read
 * one line - plus the handful of queries the housekeeping screen needs.
 */
public class CleaningTaskService extends BaseService<CleaningTask> {

    @Override protected String fileName() { return "cleaningtasks.txt"; }
    @Override protected String idPrefix() { return "CT"; }
    @Override protected int minimumFields() { return 7; }

    @Override
    protected CleaningTask parse(String[] p) {
        return new CleaningTask(p[0], p[1], p[2], p[3],
                CleaningTask.Status.fromName(p[4]), p[5], p[6],
                at(p, 7), at(p, 8));
    }

    private static String at(String[] p, int i) {
        return i < p.length && p[i] != null ? p[i].trim() : "";
    }

    /** Jobs at one point in the workflow, oldest first. */
    public List<CleaningTask> getByStatus(CleaningTask.Status status) {
        List<CleaningTask> result = new ArrayList<>();
        for (CleaningTask t : getAll()) {
            if (t.getStatus() == status) result.add(t);
        }
        result.sort(Comparator.comparing(CleaningTask::getRaisedDate));
        return result;
    }

    /** Everything not yet closed, oldest first - the housekeeping worklist. */
    public List<CleaningTask> getOpen() {
        List<CleaningTask> result = new ArrayList<>();
        for (CleaningTask t : getAll()) {
            if (!t.isClosed()) result.add(t);
        }
        result.sort(Comparator.comparing(CleaningTask::getRaisedDate));
        return result;
    }

    public int countOpen() { return getOpen().size(); }

    public int countByStatus(CleaningTask.Status status) {
        int n = 0;
        for (CleaningTask t : getAll()) {
            if (t.getStatus() == status) n++;
        }
        return n;
    }

    /** Any open job already raised against this bed, or {@code null}. */
    public CleaningTask openTaskForBed(String bedId) {
        if (bedId == null || bedId.trim().isEmpty()) return null;
        for (CleaningTask t : getAll()) {
            if (!t.isClosed() && bedId.equals(t.getBedId())) return t;
        }
        return null;
    }

    /** Takes a job, moving it to {@link CleaningTask.Status#IN_PROGRESS}. */
    public boolean start(String taskId, String userId) {
        CleaningTask t = findById(taskId);
        if (t == null || t.isClosed()) return false;
        t.setStatus(CleaningTask.Status.IN_PROGRESS);
        t.setAssignedTo(userId == null ? "" : userId);
        update(t);
        return true;
    }

    /**
     * Closes a job.
     * <p>
     * When the job was raised against a specific bed, and that bed is still
     * sitting at {@link Bed.Status#CLEANING}, {@link BedService#markCleaned}
     * returns it to {@link Bed.Status#AVAILABLE} in the same step. That is the
     * point of recording the work at all: the ward board becomes correct as a
     * consequence of housekeeping finishing, rather than because somebody
     * remembered to go and change it on another screen.
     *
     * @return {@code true} when the job existed and was closed
     */
    public boolean complete(String taskId, String userId, String closingNote) {
        CleaningTask t = findById(taskId);
        if (t == null || t.isClosed()) return false;
        t.complete(userId, LocalDate.now().toString(), closingNote);
        update(t);

        if (t.isBedTask()) {
            try {
                BedService beds = new BedService();
                beds.markCleaned(t.getBedId());
            } catch (RuntimeException ex) {
                // Closing the job must succeed even if the ward board cannot be
                // updated; the bed can always be corrected on the ward screen.
                System.err.println("[HMS] Cleaning task " + taskId
                        + " closed but the bed could not be returned to service: "
                        + ex.getMessage());
            }
        }
        return true;
    }

    /**
     * Creates the opening worklist the first time the system runs.
     * <p>
     * Strictly additive and idempotent: it does nothing at all unless the file is
     * empty, so it can never overwrite jobs that already exist. The list is
     * derived from the hospital that is actually stored - every bed currently
     * awaiting cleaning, plus a routine job for each consultation room and
     * inpatient ward - rather than from invented data.
     */
    public void seedFromCurrentStateIfEmpty() {
        if (!isEmpty()) return;

        String today = LocalDate.now().toString();
        List<CleaningTask> seeded = new ArrayList<>();
        int n = 0;

        try {
            for (Bed bed : new BedService().getByStatus(Bed.Status.CLEANING)) {
                seeded.add(new CleaningTask(String.format("CT%03d", ++n),
                        bed.getWardId(), bed.getBedId(),
                        "Terminal clean and re-make bed " + bed.getLabel(),
                        CleaningTask.Status.PENDING, "", today, "", ""));
            }

            for (Ward w : new WardService().getAll()) {
                if (w.getType() == Ward.AssetType.CONSULTATION_ROOM) {
                    seeded.add(new CleaningTask(String.format("CT%03d", ++n),
                            w.getWardId(), "",
                            "Daily clean and restock - " + w.getName(),
                            CleaningTask.Status.PENDING, "", today, "", ""));
                } else if (w.getType() == Ward.AssetType.INPATIENT_WARD) {
                    seeded.add(new CleaningTask(String.format("CT%03d", ++n),
                            w.getWardId(), "",
                            "Floor clean and waste round - " + w.getName(),
                            CleaningTask.Status.PENDING, "", today, "", ""));
                }
            }
        } catch (RuntimeException ex) {
            System.err.println("[HMS] Housekeeping worklist could not be prepared: " + ex);
            return;
        }

        if (seeded.isEmpty()) return;
        for (CleaningTask t : seeded) add(t);
    }
}
