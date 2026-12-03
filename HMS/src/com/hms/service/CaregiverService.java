package com.hms.service;

import com.hms.model.Caregiver;

import java.util.ArrayList;
import java.util.List;

/** Trusted contacts nominated by patients, with their narrow permissions. */
public class CaregiverService extends BaseService<Caregiver> {

    @Override protected String fileName() { return "caregivers.txt"; }
    @Override protected String idPrefix() { return "CG"; }
    @Override protected int minimumFields() { return 7; }

    @Override
    protected Caregiver parse(String[] p) {
        return new Caregiver(p[0], p[1], p[2], p[3], p[4],
                Boolean.parseBoolean(p[5].trim()), Boolean.parseBoolean(p[6].trim()));
    }

    public List<Caregiver> getByPatient(String patientId) {
        List<Caregiver> result = new ArrayList<>();
        if (patientId == null || patientId.trim().isEmpty()) return result;
        for (Caregiver c : getAll()) {
            if (patientId.trim().equals(c.getPatientId())) result.add(c);
        }
        return result;
    }
}
