package com.hms.service;

import com.hms.model.Assessment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Clinical assessments: vital signs, consultation notes, diagnosis and lab results. */
public class AssessmentService extends BaseService<Assessment> {

    @Override protected String fileName() { return "assessments.txt"; }
    @Override protected String idPrefix() { return "A"; }
    @Override protected int minimumFields() { return 12; }

    /**
     * Note that the stored grade at index 7 is intentionally not passed to the
     * constructor: {@link Assessment} always re-derives its grade from the
     * severity score, so a hand-edited grade in the text file can never put a
     * record into a self-contradictory state.
     */
    @Override
    protected Assessment parse(String[] p) {
        return new Assessment(p[0], p[1], p[2], p[3], p[4], p[5],
                Integer.parseInt(p[6].trim()), p[8], p[9], p[10], p[11]);
    }

    public List<Assessment> getByPatient(String patientId) {
        List<Assessment> result = new ArrayList<>();
        for (Assessment a : getAll()) {
            if (a.getPatientId().equals(patientId)) result.add(a);
        }
        result.sort(Comparator.comparing(Assessment::getDate).reversed());
        return result;
    }

    public List<Assessment> getByDoctor(String doctorId) {
        List<Assessment> result = new ArrayList<>();
        for (Assessment a : getAll()) {
            if (a.getDoctorId().equals(doctorId)) result.add(a);
        }
        result.sort(Comparator.comparing(Assessment::getDate).reversed());
        return result;
    }

    public List<Assessment> getByType(String assessmentTypeId) {
        List<Assessment> result = new ArrayList<>();
        for (Assessment a : getAll()) {
            if (a.getAssessmentTypeId().equals(assessmentTypeId)) result.add(a);
        }
        return result;
    }

    /**
     * Writes a completed lab or imaging finding back onto the assessment the
     * request was raised from. This is the final step of the
     * Doctor -&gt; Admin -&gt; patient-record loop.
     *
     * @return {@code true} when the assessment existed and was updated
     */
    public boolean appendLabResult(String assessmentId, String resultLine) {
        if (assessmentId == null || assessmentId.trim().isEmpty()) return false;
        List<Assessment> list = getAll();
        boolean changed = false;
        for (Assessment a : list) {
            if (a.getAssessmentId().equals(assessmentId)) {
                a.appendLabResult(resultLine);
                changed = true;
            }
        }
        if (changed) saveAll(list);
        return changed;
    }

    /** Referential-integrity helper used before deleting a user or a check-up type. */
    public int countForUser(String userId) {
        int n = 0;
        for (Assessment a : getAll()) {
            if (a.getPatientId().equals(userId) || a.getDoctorId().equals(userId)) n++;
        }
        return n;
    }
}
