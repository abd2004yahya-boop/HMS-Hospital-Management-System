package com.hms.service;

import com.hms.model.Department;

import java.util.ArrayList;
import java.util.List;

/**
 * OOP CONCEPT - INHERITANCE: this class contains no CRUD code at all. Every
 * {@code getAll/add/update/delete/findById} call it serves is inherited from
 * {@link BaseService}; all it supplies are the three abstract answers below.
 */
public class DepartmentService extends BaseService<Department> {

    @Override protected String fileName() { return "departments.txt"; }
    @Override protected String idPrefix() { return "D"; }
    @Override protected int minimumFields() { return 4; }

    /** POLYMORPHISM: the inherited {@code getAll()} loop calls this override. */
    @Override
    protected Department parse(String[] p) {
        return new Department(p[0], p[1], p[2], p[3]);
    }

    /** Department names must be unique, ignoring case. */
    public boolean nameExists(String name, String excludingId) {
        if (name == null) return false;
        for (Department d : getAll()) {
            if (d.getName().equalsIgnoreCase(name.trim())
                    && !d.getDepartmentId().equals(excludingId)) return true;
        }
        return false;
    }

    public Department findByName(String name) {
        if (name == null) return null;
        for (Department d : getAll()) {
            if (d.getName().equalsIgnoreCase(name.trim())) return d;
        }
        return null;
    }

    public List<Department> getByManager(String managerId) {
        List<Department> result = new ArrayList<>();
        for (Department d : getAll()) {
            if (d.getManagerId().equals(managerId)) result.add(d);
        }
        return result;
    }

    /** Convenience for screens that show "Cardiology" instead of "D002". */
    public String nameOf(String departmentId) {
        Department d = findById(departmentId);
        return d != null ? d.getName() : (departmentId == null || departmentId.isEmpty()
                ? "Unassigned" : departmentId);
    }
}
