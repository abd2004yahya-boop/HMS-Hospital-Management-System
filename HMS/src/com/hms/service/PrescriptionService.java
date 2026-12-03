package com.hms.service;

import com.hms.model.Prescription;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Digital medication prescriptions issued onto a patient's record. */
public class PrescriptionService extends BaseService<Prescription> {

    @Override protected String fileName() { return "prescriptions.txt"; }
    @Override protected String idPrefix() { return "PR"; }
    @Override protected int minimumFields() { return 10; }

    @Override
    protected Prescription parse(String[] p) {
        Prescription pr = new Prescription(p[0], p[1], p[2], p[3], p[4], p[5], p[6],
                Integer.parseInt(p[7].trim()), p[8], p[9]);
        // Columns 10-13 are the dispensary's, and are optional so that records
        // written before the pharmacy workflow existed still load unchanged.
        pr.setDispenseStatus(Prescription.DispenseStatus.fromName(at(p, 10)));
        pr.setDispensedBy(at(p, 11));
        pr.setDispensedDate(at(p, 12));
        pr.setPharmacyNotes(at(p, 13));
        return pr;
    }

    /** @return field {@code i}, or an empty string when the row is shorter. */
    private static String at(String[] p, int i) {
        return i < p.length && p[i] != null ? p[i].trim() : "";
    }

    /** Every prescription at a given point in the dispensing workflow. */
    public List<Prescription> getByDispenseStatus(Prescription.DispenseStatus status) {
        List<Prescription> result = new ArrayList<>();
        for (Prescription p : getAll()) {
            if (p.getDispenseStatus() == status) result.add(p);
        }
        result.sort(Comparator.comparing(Prescription::getDate));
        return result;
    }

    /** @return how many prescriptions are still waiting for the dispensary. */
    public int countAwaitingDispensing() {
        int n = 0;
        for (Prescription p : getAll()) {
            if (p.getDispenseStatus() != Prescription.DispenseStatus.DISPENSED) n++;
        }
        return n;
    }

    /**
     * Moves one prescription to a new dispensing state.
     *
     * @return {@code true} when the prescription existed and was updated
     */
    public boolean setDispenseStatus(String prescriptionId,
                                     Prescription.DispenseStatus status) {
        Prescription p = findById(prescriptionId);
        if (p == null || status == null) return false;
        p.setDispenseStatus(status);
        if (status != Prescription.DispenseStatus.DISPENSED) {
            p.setDispensedBy("");
            p.setDispensedDate("");
        }
        update(p);
        return true;
    }

    /**
     * Records that the medication was handed over.
     *
     * @return {@code true} when the prescription existed and was updated
     */
    public boolean dispense(String prescriptionId, String pharmacistUserId,
                            String today, String notes) {
        Prescription p = findById(prescriptionId);
        if (p == null) return false;
        p.markDispensed(pharmacistUserId, today, notes);
        update(p);
        return true;
    }

    public List<Prescription> getByPatient(String patientId) {
        List<Prescription> result = new ArrayList<>();
        for (Prescription p : getAll()) {
            if (p.getPatientId().equals(patientId)) result.add(p);
        }
        result.sort(Comparator.comparing(Prescription::getDate).reversed());
        return result;
    }

    public List<Prescription> getByDoctor(String doctorId) {
        List<Prescription> result = new ArrayList<>();
        for (Prescription p : getAll()) {
            if (p.getDoctorId().equals(doctorId)) result.add(p);
        }
        result.sort(Comparator.comparing(Prescription::getDate).reversed());
        return result;
    }

    public List<Prescription> getByAssessment(String assessmentId) {
        List<Prescription> result = new ArrayList<>();
        for (Prescription p : getAll()) {
            if (p.getAssessmentId().equals(assessmentId)) result.add(p);
        }
        return result;
    }

    public int countForUser(String userId) {
        int n = 0;
        for (Prescription p : getAll()) {
            if (p.getPatientId().equals(userId) || p.getDoctorId().equals(userId)) n++;
        }
        return n;
    }
}
