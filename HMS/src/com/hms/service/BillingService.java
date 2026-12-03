package com.hms.service;

import com.hms.model.Assessment;
import com.hms.model.AssessmentType;
import com.hms.model.Billable;
import com.hms.model.Billing;
import com.hms.model.Patient;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * The billing half of the "medical grading &amp; billing system" required by the
 * brief. A bill is produced automatically the moment a doctor saves an
 * assessment, and its value is composed from three separately-configured inputs:
 * <ol>
 *   <li>the <b>base consultation rate</b> Admin set on the assessment type,</li>
 *   <li>a <b>surcharge</b> determined by the {@code MedicalGrade} the severity
 *       score classified into, and</li>
 *   <li>a <b>discount</b> from the patient's accepted insurance network.</li>
 * </ol>
 */
public class BillingService extends BaseService<Billing> {

    private final InsuranceNetworkService insuranceService = new InsuranceNetworkService();

    @Override protected String fileName() { return "billing.txt"; }
    @Override protected String idPrefix() { return "B"; }
    @Override protected int minimumFields() { return 12; }

    /** Uses the restoring constructor so a stored total is never recalculated. */
    @Override
    protected Billing parse(String[] p) {
        return new Billing(p[0], p[1], p[2],
                Double.parseDouble(p[3].trim()), Double.parseDouble(p[4].trim()),
                Double.parseDouble(p[5].trim()), Double.parseDouble(p[6].trim()),
                p[7], p[8], Billing.Status.fromName(p[9], Billing.Status.UNPAID), p[10], p[11]);
    }

    /** Names offered wherever a patient picks their insurer. */
    public Set<String> getInsuranceNetworkNames() {
        return insuranceService.getAcceptedNames();
    }

    /**
     * OVERLOAD 1 of 2 - raise a bill dated today.
     */
    public Billing createBillForAssessment(Assessment assessment, AssessmentType type, Patient patient) {
        return createBillForAssessment(assessment, type, patient, LocalDate.now().toString());
    }

    /**
     * OVERLOAD 2 of 2 - raise a bill on an explicit date (used by the demo data
     * generator to create a realistic history of past bills).
     */
    public Billing createBillForAssessment(Assessment assessment, AssessmentType type,
                                           Patient patient, String date) {
        double base = type != null ? type.getBaseCost() : 0.0;
        double surcharge = base * assessment.getGrade().getSurchargeRate();
        String network = patient.getInsuranceNetwork();
        double discount = (base + surcharge) * insuranceService.discountRateFor(network);

        Billing bill = new Billing(nextId(), patient.getUserId(), assessment.getAssessmentId(),
                base, surcharge, discount, network, assessment.getGrade().getLabel(),
                Billing.Status.UNPAID, date);
        add(bill);
        return bill;
    }

    /**
     * Settles a bill.
     *
     * @return {@code true} when a matching unpaid bill was found and marked paid
     */
    public boolean markPaid(String billId) {
        List<Billing> list = getAll();
        boolean changed = false;
        for (Billing b : list) {
            if (b.getBillId().equals(billId) && !b.isSettled()) {
                b.markPaid(LocalDate.now().toString());
                changed = true;
            }
        }
        if (changed) saveAll(list);
        return changed;
    }

    public List<Billing> getByPatient(String patientId) {
        List<Billing> result = new ArrayList<>();
        for (Billing b : getAll()) {
            if (b.getPatientId().equals(patientId)) result.add(b);
        }
        result.sort(Comparator.comparing(Billing::getDate).reversed());
        return result;
    }

    public Billing findByAssessment(String assessmentId) {
        for (Billing b : getAll()) {
            if (b.getAssessmentId().equals(assessmentId)) return b;
        }
        return null;
    }

    /**
     * OOP CONCEPT - POLYMORPHISM in use: this method accepts any
     * {@code List<? extends Billable>} and totals it through the interface, so it
     * works unchanged for {@code Billing} today and for any future charge type.
     *
     * @param charges  the charges to total
     * @param paidOnly when true, only settled charges are counted
     */
    public double totalOf(List<? extends Billable> charges, boolean paidOnly) {
        double sum = 0;
        for (Billable c : charges) {
            if (!paidOnly || c.isSettled()) sum += c.getFinalAmount();
        }
        return sum;
    }

    public double outstandingFor(String patientId) {
        double sum = 0;
        for (Billing b : getByPatient(patientId)) {
            if (!b.isSettled()) sum += b.getFinalAmount();
        }
        return sum;
    }

    public int countForPatient(String patientId) { return getByPatient(patientId).size(); }
}
