package com.hms.model;

/** A specialised clinical department / medical specialty, e.g. Cardiology. */
public class Department implements Identifiable {

    private final String departmentId;
    private String name;
    private String description;
    private String managerId; // empty when no Medical Manager has claimed it

    public Department(String departmentId, String name, String description, String managerId) {
        this.departmentId = departmentId;
        this.name = name;
        this.description = description == null ? "" : description;
        this.managerId = managerId == null ? "" : managerId;
    }

    @Override
    public String getId() { return departmentId; }

    public String getDepartmentId() { return departmentId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) {
        this.description = description == null ? "" : description;
    }

    public String getManagerId() { return managerId; }
    public void setManagerId(String managerId) {
        this.managerId = managerId == null ? "" : managerId;
    }

    public boolean hasManager() { return !managerId.isEmpty(); }

    @Override
    public String toFileString() {
        return String.join("|", departmentId, name,
                description.replace("|", ";"), managerId);
    }

    @Override
    public String toString() { return name; }
}
