package com.hms.model;

/**
 * A bill raised automatically when a doctor saves an assessment.
 * <p>
 * OOP CONCEPT - INTERFACE IMPLEMENTATION + POLYMORPHISM: {@code Billing}
 * implements both {@link Identifiable} (so {@code BaseService} can persist it)
 * and {@link Billable} (so revenue reports can total a list of charges without
 * knowing their concrete type).
 * <p>
 * OOP CONCEPT - CONSTRUCTOR OVERLOADING: the three-argument-shorter constructor
 * <em>computes</em> the final amount for a brand-new bill, while the longer one
 * <em>restores</em> the exact stored amount when reading {@code billing.txt}
 * back. Without the second form, editing the grading rules later would silently
 * rewrite the value of bills that were already issued and paid.
 */
public class Billing implements Identifiable, Billable {

    public enum Status {
        UNPAID, PAID;

        public static Status fromName(String name, Status fallback) {
            if (name != null) {
                for (Status s : values()) {
                    if (s.name().equalsIgnoreCase(name.trim())) return s;
                }
            }
            return fallback;
        }
    }

    private final String billId;
    private final String patientId;
    private final String assessmentId;
    private final double baseAmount;
    private final double surcharge;
    private final double insuranceDiscount;
    private final double finalAmount;
    private final String insuranceNetwork;
    private final String gradeLabel;
    private Status status;
    private final String date;
    private String paidDate;

    /** OVERLOAD 1 of 2 - a new bill; the final amount is calculated here. */
    public Billing(String billId, String patientId, String assessmentId, double baseAmount,
                   double surcharge, double insuranceDiscount, String insuranceNetwork,
                   String gradeLabel, Status status, String date) {
        this(billId, patientId, assessmentId, baseAmount, surcharge, insuranceDiscount,
                round(Math.max(0, baseAmount + surcharge - insuranceDiscount)),
                insuranceNetwork, gradeLabel, status, date, "");
    }

    /** OVERLOAD 2 of 2 - an existing bill read back from storage, amount preserved verbatim. */
    public Billing(String billId, String patientId, String assessmentId, double baseAmount,
                   double surcharge, double insuranceDiscount, double finalAmount,
                   String insuranceNetwork, String gradeLabel, Status status,
                   String date, String paidDate) {
        this.billId = billId;
        this.patientId = patientId;
        this.assessmentId = assessmentId;
        this.baseAmount = round(baseAmount);
        this.surcharge = round(surcharge);
        this.insuranceDiscount = round(insuranceDiscount);
        this.finalAmount = round(Math.max(0, finalAmount));
        this.insuranceNetwork = insuranceNetwork == null ? "None" : insuranceNetwork;
        this.gradeLabel = gradeLabel == null ? "" : gradeLabel;
        this.status = status == null ? Status.UNPAID : status;
        this.date = date;
        this.paidDate = paidDate == null ? "" : paidDate;
    }

    private static double round(double v) { return Math.round(v * 100.0) / 100.0; }

    @Override
    public String getId() { return billId; }

    public String getBillId() { return billId; }
    public String getPatientId() { return patientId; }
    public String getAssessmentId() { return assessmentId; }
    public double getBaseAmount() { return baseAmount; }
    public double getSurcharge() { return surcharge; }
    public double getInsuranceDiscount() { return insuranceDiscount; }
    public String getInsuranceNetwork() { return insuranceNetwork; }
    public String getGradeLabel() { return gradeLabel; }
    public String getDate() { return date; }
    public String getPaidDate() { return paidDate; }

    public Status getStatus() { return status; }

    /** Settling a bill also stamps the date it was paid. */
    public void markPaid(String today) {
        this.status = Status.PAID;
        this.paidDate = today == null ? "" : today;
    }

    public void setStatus(Status status) {
        if (status != null) this.status = status;
        if (status == Status.UNPAID) this.paidDate = "";
    }

    // ---- Billable contract (POLYMORPHISM) ----

    @Override
    public double getFinalAmount() { return finalAmount; }

    @Override
    public boolean isSettled() { return status == Status.PAID; }

    @Override
    public String describeCharges() {
        return String.format("Base RM %.2f + %s surcharge RM %.2f - %s discount RM %.2f = RM %.2f",
                baseAmount, gradeLabel.isEmpty() ? "grade" : gradeLabel, surcharge,
                insuranceNetwork, insuranceDiscount, finalAmount);
    }

    @Override
    public String toFileString() {
        return String.join("|", billId, patientId, assessmentId,
                String.valueOf(baseAmount), String.valueOf(surcharge),
                String.valueOf(insuranceDiscount), String.valueOf(finalAmount),
                insuranceNetwork.replace("|", ";"), gradeLabel.replace("|", ";"),
                status.name(), date, paidDate);
    }

    @Override
    public String toString() { return billId + " - RM " + String.format("%.2f", finalAmount); }
}
