package com.hms.service;

import com.hms.model.Bed;

import java.util.ArrayList;
import java.util.List;

/**
 * Bed-level occupancy on top of the existing ward inventory.
 * <p>
 * INHERITANCE: CRUD comes from {@link BaseService}; only the allocation and
 * occupancy arithmetic below is new.
 */
public class BedService extends BaseService<Bed> {

    @Override protected String fileName() { return "beds.txt"; }
    @Override protected String idPrefix() { return "B"; }
    @Override protected int minimumFields() { return 5; }

    @Override
    protected Bed parse(String[] p) {
        return new Bed(p[0], p[1], p[2], Bed.Status.fromString(p[3]),
                p.length > 4 ? p[4] : "");
    }

    /** Every bed belonging to one ward. */
    public List<Bed> getByWard(String wardId) {
        List<Bed> result = new ArrayList<>();
        if (wardId == null || wardId.trim().isEmpty()) return result;
        for (Bed b : getAll()) {
            if (wardId.trim().equals(b.getWardId())) result.add(b);
        }
        return result;
    }

    public List<Bed> getByStatus(Bed.Status status) {
        List<Bed> result = new ArrayList<>();
        for (Bed b : getAll()) if (b.getStatus() == status) result.add(b);
        return result;
    }

    /** The first free bed on a ward, or {@code null} when the ward is full. */
    public Bed firstAvailableIn(String wardId) {
        for (Bed b : getByWard(wardId)) if (b.isFree()) return b;
        return null;
    }

    public int countByStatusIn(String wardId, Bed.Status status) {
        int n = 0;
        for (Bed b : getByWard(wardId)) if (b.getStatus() == status) n++;
        return n;
    }

    /** Occupancy of one ward as a whole percentage, 0 when the ward has no beds. */
    public int occupancyPercent(String wardId) {
        List<Bed> beds = getByWard(wardId);
        if (beds.isEmpty()) return 0;
        int occupied = 0;
        for (Bed b : beds) if (b.isOccupied()) occupied++;
        return (int) Math.round(occupied * 100.0 / beds.size());
    }

    /** Occupancy across every ward in the hospital. */
    public int overallOccupancyPercent() {
        List<Bed> beds = getAll();
        if (beds.isEmpty()) return 0;
        int occupied = 0;
        for (Bed b : beds) if (b.isOccupied()) occupied++;
        return (int) Math.round(occupied * 100.0 / beds.size());
    }

    /** Puts a patient into a specific bed. @return false if it was not free. */
    public boolean assign(String bedId, String patientId) {
        Bed b = findById(bedId);
        if (b == null || !b.isFree()) return false;
        b.setStatus(Bed.Status.OCCUPIED);
        b.setPatientId(patientId);
        update(b);
        return true;
    }

    /** Empties a bed and sends it for cleaning. */
    public boolean release(String bedId) {
        Bed b = findById(bedId);
        if (b == null) return false;
        b.release();
        update(b);
        return true;
    }

    /**
     * Returns a bed that has been cleaned to {@link Bed.Status#AVAILABLE}.
     * <p>
     * This is the second half of the turnaround and is deliberately separate
     * from {@link #release(String)}. Releasing a bed is what happens when the
     * patient leaves: it empties the bed and sends it to {@code CLEANING}, which
     * is correct - a bed somebody has just vacated is not ready for the next
     * person. Marking it cleaned is what happens when housekeeping has actually
     * done the work. Collapsing the two would let a discharge put an unmade bed
     * straight back into the available pool.
     *
     * @return {@code true} when the bed existed and was awaiting cleaning
     */
    public boolean markCleaned(String bedId) {
        Bed b = findById(bedId);
        if (b == null || b.getStatus() != Bed.Status.CLEANING) return false;
        b.setStatus(Bed.Status.AVAILABLE);
        b.setPatientId("");
        update(b);
        return true;
    }

    /** The bed a patient currently occupies, or {@code null}. */
    public Bed bedOf(String patientId) {
        if (patientId == null || patientId.trim().isEmpty()) return null;
        for (Bed b : getAll()) {
            if (b.isOccupied() && patientId.trim().equals(b.getPatientId())) return b;
        }
        return null;
    }
}
