package com.hms.model;

/**
 * The hospital's pre-defined medical grading criteria. A severity score of 0-100
 * entered by the doctor is classified into a grade, and that grade's
 * {@code surchargeRate} is what {@code BillingService} adds on top of the base
 * consultation rate. This is the "medical grading &amp; billing system" required
 * by section 2.0 of the brief.
 * <p>
 * OOP CONCEPT - ENCAPSULATION inside an enum: the bands and their surcharges are
 * private constants owned by the enum itself, so the grading rule lives in
 * exactly one place and no screen can accidentally apply a different one.
 */
public enum MedicalGrade {

    A_NORMAL   ("A - Normal",   0,  20, 0.00, "Routine follow-up only"),
    B_MILD     ("B - Mild",     21, 40, 0.10, "Monitor; review in 4 weeks"),
    C_MODERATE ("C - Moderate", 41, 60, 0.25, "Treatment plan required"),
    D_SEVERE   ("D - Severe",   61, 80, 0.50, "Specialist referral advised"),
    E_CRITICAL ("E - Critical", 81, 100, 1.00, "Immediate admission advised");

    private final String label;
    private final int min;
    private final int max;
    private final double surchargeRate;
    private final String guidance;

    MedicalGrade(String label, int min, int max, double surchargeRate, String guidance) {
        this.label = label;
        this.min = min;
        this.max = max;
        this.surchargeRate = surchargeRate;
        this.guidance = guidance;
    }

    public String getLabel() { return label; }
    public int getMin() { return min; }
    public int getMax() { return max; }
    public double getSurchargeRate() { return surchargeRate; }
    public String getGuidance() { return guidance; }

    /** @return the surcharge as a whole percentage, for display on a bill. */
    public int getSurchargePercent() { return (int) Math.round(surchargeRate * 100); }

    /**
     * Classifies a severity score into a grade.
     * Scores outside 0-100 are clamped rather than rejected, so a bad value can
     * never leave an assessment without a grade.
     */
    public static MedicalGrade classify(int severityScore) {
        int score = Math.max(0, Math.min(100, severityScore));
        for (MedicalGrade g : values()) {
            if (score >= g.min && score <= g.max) return g;
        }
        return A_NORMAL; // unreachable: the bands above cover 0-100 with no gaps
    }

    /** Lenient lookup used when re-reading a stored grade name from a text file. */
    public static MedicalGrade fromName(String name, MedicalGrade fallback) {
        if (name != null) {
            for (MedicalGrade g : values()) {
                if (g.name().equalsIgnoreCase(name.trim())) return g;
            }
        }
        return fallback;
    }

    @Override
    public String toString() { return label; }
}
