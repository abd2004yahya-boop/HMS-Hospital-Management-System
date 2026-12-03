package com.hms.service;

import com.hms.model.EmergencyCase;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Emergency attendances and their triage priority.
 * <p>
 * Priorities are entered by staff. Nothing in this class infers a priority from
 * clinical data - the system does not diagnose.
 */
public class EmergencyService extends BaseService<EmergencyCase> {

    @Override protected String fileName() { return "emergency.txt"; }
    @Override protected String idPrefix() { return "E"; }
    @Override protected int minimumFields() { return 8; }

    @Override
    protected EmergencyCase parse(String[] p) {
        return new EmergencyCase(p[0], p[1], p[2], p[3], p[4],
                EmergencyCase.Priority.fromString(p[5]),
                EmergencyCase.Status.fromString(p[6]),
                p[7], p.length > 8 ? p[8] : "");
    }

    /**
     * Open cases, most urgent first and then oldest first within a priority -
     * which is the order a triage board is actually worked through.
     */
    public List<EmergencyCase> getOpenByPriority() {
        List<EmergencyCase> result = new ArrayList<>();
        for (EmergencyCase c : getAll()) if (c.isOpen()) result.add(c);
        result.sort(Comparator
                .comparingInt((EmergencyCase c) -> c.getPriority().getRank())
                .thenComparing(c -> c.getArrivalDate() + c.getArrivalTime()));
        return result;
    }

    public List<EmergencyCase> getByPriority(EmergencyCase.Priority priority) {
        List<EmergencyCase> result = new ArrayList<>();
        for (EmergencyCase c : getAll()) if (c.getPriority() == priority) result.add(c);
        return result;
    }

    public List<EmergencyCase> getByDoctor(String doctorId) {
        List<EmergencyCase> result = new ArrayList<>();
        if (doctorId == null) return result;
        for (EmergencyCase c : getOpenByPriority()) {
            if (doctorId.equals(c.getDoctorId())) result.add(c);
        }
        return result;
    }

    public List<EmergencyCase> getByPatient(String patientId) {
        List<EmergencyCase> result = new ArrayList<>();
        if (patientId == null) return result;
        for (EmergencyCase c : getAll()) {
            if (patientId.equals(c.getPatientId())) result.add(c);
        }
        return result;
    }

    public int countOpen(EmergencyCase.Priority priority) {
        int n = 0;
        for (EmergencyCase c : getOpenByPriority()) if (c.getPriority() == priority) n++;
        return n;
    }

    public int countOpen() { return getOpenByPriority().size(); }
}
