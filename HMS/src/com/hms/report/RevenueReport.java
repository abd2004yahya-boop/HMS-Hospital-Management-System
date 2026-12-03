package com.hms.report;

import com.hms.model.Billing;
import com.hms.model.Department;
import com.hms.model.AssessmentType;
import com.hms.model.Assessment;
import com.hms.service.AssessmentService;
import com.hms.service.AssessmentTypeService;
import com.hms.service.BillingService;
import com.hms.service.DepartmentService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * INHERITANCE + METHOD OVERRIDING: extends {@link Report} and supplies only
 * {@link #buildBody(StringBuilder)}. Covers the brief's "revenue summaries"
 * requirement for Medical Managers.
 */
public class RevenueReport extends Report {

    private final BillingService billingService = new BillingService();
    private final AssessmentService assessmentService = new AssessmentService();
    private final AssessmentTypeService typeService = new AssessmentTypeService();
    private final DepartmentService departmentService = new DepartmentService();

    @Override
    public String getTitle() { return "Revenue & Billing Summary"; }

    @Override
    public String getDescription() {
        return "Total billed, collected and outstanding revenue, broken down by department and insurer.";
    }

    @Override
    protected void buildBody(StringBuilder sb) {
        List<Billing> bills = billingService.getAll();

        if (bills.isEmpty()) {
            sb.append("  No bills have been raised yet.\n");
            sb.append("  Revenue figures will appear here once doctors begin logging assessments.\n");
            return;
        }

        // POLYMORPHISM: totals are computed through the Billable interface.
        double total = billingService.totalOf(bills, false);
        double paid = billingService.totalOf(bills, true);
        double outstanding = total - paid;
        long paidCount = bills.stream().filter(Billing::isSettled).count();

        section(sb, "OVERALL REVENUE");
        row(sb, "Bills raised", bills.size());
        row(sb, "Bills settled", paidCount + " of " + bills.size());
        money(sb, "Total billed", total);
        money(sb, "Collected (PAID)", paid);
        money(sb, "Outstanding (UNPAID)", outstanding);
        row(sb, "Collection rate", total > 0
                ? String.format("%.1f%%", (paid / total) * 100) : "n/a");
        money(sb, "Average bill value", bills.isEmpty() ? 0 : total / bills.size());

        section(sb, "REVENUE BY DEPARTMENT");
        Map<String, Double> byDept = new LinkedHashMap<>();
        for (Billing b : bills) {
            Assessment a = assessmentService.findById(b.getAssessmentId());
            String deptName = "Unattributed";
            if (a != null) {
                AssessmentType t = typeService.findById(a.getAssessmentTypeId());
                if (t != null) {
                    Department d = departmentService.findById(t.getDepartmentId());
                    if (d != null) deptName = d.getName();
                }
            }
            byDept.merge(deptName, b.getFinalAmount(), Double::sum);
        }
        if (byDept.isEmpty()) {
            sb.append("  No departmental revenue recorded.\n");
        } else {
            for (Map.Entry<String, Double> e : byDept.entrySet()) {
                money(sb, e.getKey(), e.getValue());
            }
        }

        section(sb, "DISCOUNT GIVEN BY INSURANCE NETWORK");
        Map<String, Double> byInsurer = new LinkedHashMap<>();
        for (Billing b : bills) {
            byInsurer.merge(b.getInsuranceNetwork(), b.getInsuranceDiscount(), Double::sum);
        }
        for (Map.Entry<String, Double> e : byInsurer.entrySet()) {
            money(sb, e.getKey(), e.getValue());
        }

        section(sb, "SURCHARGE EARNED BY MEDICAL GRADE");
        Map<String, Double> byGrade = new LinkedHashMap<>();
        for (Billing b : bills) {
            String key = b.getGradeLabel().isEmpty() ? "Ungraded" : b.getGradeLabel();
            byGrade.merge(key, b.getSurcharge(), Double::sum);
        }
        for (Map.Entry<String, Double> e : byGrade.entrySet()) {
            money(sb, e.getKey(), e.getValue());
        }
    }
}
