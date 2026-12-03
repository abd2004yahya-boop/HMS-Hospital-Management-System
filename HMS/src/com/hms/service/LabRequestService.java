package com.hms.service;

import com.hms.model.LabRequest;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Lab test, X-ray and specialised imaging requests raised by doctors and
 * fulfilled by Admin Staff.
 * <p>
 * {@link #completeWithResult} is the method that closes the clinical loop: it
 * stores the finding on the request <em>and</em> writes it back onto the
 * originating assessment, so the result appears in the patient's own Medical
 * History screen without anyone re-typing it.
 */
public class LabRequestService extends BaseService<LabRequest> {

    private final AssessmentService assessmentService = new AssessmentService();

    @Override protected String fileName() { return "labrequests.txt"; }
    @Override protected String idPrefix() { return "LR"; }
    @Override protected int minimumFields() { return 11; }

    @Override
    protected LabRequest parse(String[] p) {
        return new LabRequest(p[0], p[1], p[2], p[3],
                LabRequest.RequestType.fromString(p[4], LabRequest.RequestType.LAB_TEST),
                p[5], LabRequest.Status.fromName(p[6], LabRequest.Status.PENDING),
                p[7], p[8], p[9], p[10]);
    }

    public void updateStatus(String id, LabRequest.Status status) {
        List<LabRequest> list = getAll();
        for (LabRequest r : list) {
            if (r.getRequestId().equals(id)) r.setStatus(status);
        }
        saveAll(list);
    }

    /** Books a pending request into a physical lab or imaging room. */
    public boolean scheduleIntoRoom(String id, String roomId) {
        List<LabRequest> list = getAll();
        boolean changed = false;
        for (LabRequest r : list) {
            if (r.getRequestId().equals(id)) {
                r.schedule(roomId);
                changed = true;
            }
        }
        if (changed) saveAll(list);
        return changed;
    }

    /**
     * Records the finding and pushes it back onto the patient's assessment.
     *
     * @return {@code true} when the request was found and completed
     */
    public boolean completeWithResult(String id, String result) {
        List<LabRequest> list = getAll();
        LabRequest target = null;
        for (LabRequest r : list) {
            if (r.getRequestId().equals(id)) target = r;
        }
        if (target == null) return false;

        target.complete(result, LocalDate.now().toString());
        saveAll(list);

        // Push the finding onto the originating assessment so the patient sees it.
        if (!target.getAssessmentId().isEmpty()) {
            assessmentService.appendLabResult(target.getAssessmentId(),
                    "[" + target.getType().getLabel() + " " + target.getRequestId() + "] " + result);
        }
        return true;
    }

    public List<LabRequest> getByDoctor(String doctorId) {
        return sorted(collect(doctorId, true));
    }

    public List<LabRequest> getByPatient(String patientId) {
        return sorted(collect(patientId, false));
    }

    private List<LabRequest> collect(String id, boolean byDoctor) {
        List<LabRequest> result = new ArrayList<>();
        for (LabRequest r : getAll()) {
            String candidate = byDoctor ? r.getDoctorId() : r.getPatientId();
            if (candidate.equals(id)) result.add(r);
        }
        return result;
    }

    private List<LabRequest> sorted(List<LabRequest> list) {
        list.sort(Comparator.comparing(LabRequest::getRequestDate).reversed());
        return list;
    }

    public List<LabRequest> getByStatus(LabRequest.Status status) {
        List<LabRequest> result = new ArrayList<>();
        for (LabRequest r : getAll()) {
            if (r.getStatus() == status) result.add(r);
        }
        return result;
    }

    public int countPending() { return getByStatus(LabRequest.Status.PENDING).size(); }

    public int countForUser(String userId) {
        int n = 0;
        for (LabRequest r : getAll()) {
            if (r.getDoctorId().equals(userId) || r.getPatientId().equals(userId)) n++;
        }
        return n;
    }
}
