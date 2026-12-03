package com.hms.service;

import com.hms.model.VitalSign;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Numeric observations recorded for patients over time, which is what makes a
 * trend chart possible. Readings only - no clinical interpretation.
 */
public class VitalSignService extends BaseService<VitalSign> {

    @Override protected String fileName() { return "vitals.txt"; }
    @Override protected String idPrefix() { return "V"; }
    @Override protected int minimumFields() { return 9; }

    @Override
    protected VitalSign parse(String[] p) {
        return new VitalSign(p[0], p[1], p[2], p[3], p[4],
                parseInt(p[5]), parseInt(p[6]), parseInt(p[7]),
                parseDouble(p[8]), p.length > 9 ? p[9] : "");
    }

    /** A malformed number must not discard the whole row. */
    private static int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (RuntimeException ex) { return 0; }
    }

    private static double parseDouble(String s) {
        try { return Double.parseDouble(s.trim()); } catch (RuntimeException ex) { return 0.0; }
    }

    /** One patient's readings, oldest first, which is the order a chart plots. */
    public List<VitalSign> getByPatient(String patientId) {
        List<VitalSign> result = new ArrayList<>();
        if (patientId == null || patientId.trim().isEmpty()) return result;
        for (VitalSign v : getAll()) {
            if (patientId.trim().equals(v.getPatientId())) result.add(v);
        }
        result.sort(Comparator.comparing(v -> v.getDate() + v.getTime()));
        return result;
    }

    /** The most recent reading for a patient, or {@code null} if none exists. */
    public VitalSign latestFor(String patientId) {
        List<VitalSign> all = getByPatient(patientId);
        return all.isEmpty() ? null : all.get(all.size() - 1);
    }

    public List<VitalSign> getRecordedBy(String userId) {
        List<VitalSign> result = new ArrayList<>();
        if (userId == null) return result;
        for (VitalSign v : getAll()) {
            if (userId.equals(v.getRecordedBy())) result.add(v);
        }
        return result;
    }
}
