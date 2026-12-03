package com.hms.service;

import com.hms.model.AssessmentType;

import java.util.ArrayList;
import java.util.List;

/** Configurable check-up types and the base consultation rate attached to each. */
public class AssessmentTypeService extends BaseService<AssessmentType> {

    @Override protected String fileName() { return "assessmenttypes.txt"; }
    @Override protected String idPrefix() { return "AT"; }
    @Override protected int minimumFields() { return 5; }

    @Override
    protected AssessmentType parse(String[] p) {
        return new AssessmentType(p[0], p[1], p[2],
                Double.parseDouble(p[3].trim()), Integer.parseInt(p[4].trim()));
    }

    public boolean nameExists(String name, String excludingId) {
        if (name == null) return false;
        for (AssessmentType a : getAll()) {
            if (a.getName().equalsIgnoreCase(name.trim())
                    && !a.getTypeId().equals(excludingId)) return true;
        }
        return false;
    }

    /** @return the check-up types offered by one department. */
    public List<AssessmentType> getByDepartment(String departmentId) {
        List<AssessmentType> result = new ArrayList<>();
        for (AssessmentType a : getAll()) {
            if (a.getDepartmentId().equals(departmentId)) result.add(a);
        }
        return result;
    }

    public String nameOf(String typeId) {
        AssessmentType t = findById(typeId);
        return t != null ? t.getName() : (typeId == null ? "-" : typeId);
    }
}
