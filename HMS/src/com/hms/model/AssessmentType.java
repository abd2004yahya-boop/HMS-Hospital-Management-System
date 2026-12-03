package com.hms.model;

/**
 * A configurable medical assessment / check-up type. Its {@code baseCost} is the
 * "base consultation rate" that Admin Staff configures and that
 * {@code BillingService} starts every bill from.
 */
public class AssessmentType implements Identifiable {

    private final String typeId;
    private String name;
    private String departmentId;
    private double baseCost;
    private int durationMinutes;

    public AssessmentType(String typeId, String name, String departmentId,
                          double baseCost, int durationMinutes) {
        this.typeId = typeId;
        this.name = name;
        this.departmentId = departmentId == null ? "" : departmentId;
        this.baseCost = baseCost;
        this.durationMinutes = durationMinutes <= 0 ? 30 : durationMinutes;
    }

    @Override
    public String getId() { return typeId; }

    public String getTypeId() { return typeId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) {
        this.departmentId = departmentId == null ? "" : departmentId;
    }

    public double getBaseCost() { return baseCost; }
    public void setBaseCost(double baseCost) { this.baseCost = baseCost; }

    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) {
        if (durationMinutes > 0) this.durationMinutes = durationMinutes;
    }

    @Override
    public String toFileString() {
        return String.join("|", typeId, name, departmentId,
                String.valueOf(baseCost), String.valueOf(durationMinutes));
    }

    @Override
    public String toString() { return String.format("%s (RM %.2f)", name, baseCost); }
}
