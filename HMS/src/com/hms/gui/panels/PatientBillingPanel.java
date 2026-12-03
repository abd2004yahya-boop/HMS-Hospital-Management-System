package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Assessment;
import com.hms.model.Billing;
import com.hms.model.Patient;
import com.hms.service.AssessmentService;
import com.hms.service.BillingService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.List;

/**
 * Patient: their own bills, with a full breakdown of how each amount was reached.
 * <p>
 * Billing transparency is one of the problems the brief opens with - patients
 * "leave a hospital with little more than a prescription". This screen shows each
 * charge decomposed into its base consultation rate, the surcharge their medical
 * grade attracted, and the discount their insurance network gave, so the number
 * is explainable rather than simply asserted.
 */
public class PatientBillingPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final BillingService billingService = new BillingService();
    private final AssessmentService assessmentService = new AssessmentService();
    private final UserService userService = new UserService();
    private final Patient patient;

    private final DefaultTableModel model;
    private final JTable table;
    private final JPanel summaryRow = new JPanel();

    @Override protected String getPageTitle() { return Messages.t("page.PatientBillingPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.PatientBillingPanel.sub");
    }

    public PatientBillingPanel(Patient patient) {
        this.patient = patient;

        model = new DefaultTableModel(new String[]{
                Messages.t("p.bill.id.ff5a"), Messages.t("p.date.4474"), Messages.t("p.status.ec53"), Messages.t("p.for.consultation.b960"),
                Messages.t("p.grade.4b3b"), Messages.t("p.total.rm.fa3f"), Messages.t("p.paid.on.948c")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.colourStatusColumn(table, 2);
        UIComponents.setColumnWidths(table, 70, 96, 86, 300, 118, 100, 96);

        JButton breakdownBtn = UIComponents.primaryButton(Messages.t("p.view.breakdown.59b8"));
        JButton payBtn = UIComponents.successButton(Messages.t("p.pay.this.bill.4e62"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(breakdownBtn);
        toolbar.add(payBtn);

        summaryRow.setOpaque(false);
        summaryRow.setLayout(new BoxLayout(summaryRow, BoxLayout.X_AXIS));

        JPanel north = new JPanel();
        north.setOpaque(false);
        north.setLayout(new BoxLayout(north, BoxLayout.Y_AXIS));
        summaryRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        toolbar.setAlignmentX(Component.LEFT_ALIGNMENT);
        north.add(summaryRow);
        north.add(Box.createVerticalStrut(Theme.GAP));
        north.add(toolbar);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(north, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        refresh();

        breakdownBtn.addActionListener(e -> viewBreakdown());
        payBtn.addActionListener(e -> pay());

        layoutPage(body, "Select a bill and press \"View breakdown\" for a full statement showing "
                + "the base rate, the grade surcharge and your insurance discount. "
                + "A bill is raised automatically when a doctor records your consultation. "
                + "Your insurance discount is the one that was on your profile at that moment, so "
                + "changing your insurer later does not alter a bill already issued.");
    }

    private void refresh() {
        model.setRowCount(0);
        List<Billing> bills = billingService.getByPatient(patient.getUserId());

        for (Billing b : bills) {
            Assessment a = assessmentService.findById(b.getAssessmentId());
            String consultation = a == null
                    ? b.getAssessmentId()
                    : a.getDate() + " with " + userService.nameOf(a.getDoctorId());
            model.addRow(new Object[]{b.getBillId(), b.getDate(),
                    b.isSettled() ? "Paid" : "Unpaid", consultation,
                    b.getGradeLabel().isEmpty() ? "-" : b.getGradeLabel(),
                    String.format("%.2f", b.getFinalAmount()),
                    b.getPaidDate().isEmpty() ? "-" : b.getPaidDate()});
        }

        double total = billingService.totalOf(bills, false);
        double paid = billingService.totalOf(bills, true);
        double saved = 0;
        for (Billing b : bills) saved += b.getInsuranceDiscount();

        summaryRow.removeAll();
        summaryRow.add(UIComponents.statCard("▤", String.format("RM %,.2f", total - paid),
                "Outstanding", (total - paid) > 0 ? Theme.WARNING : Theme.SUCCESS));
        summaryRow.add(Box.createHorizontalStrut(Theme.GAP));
        summaryRow.add(UIComponents.statCard("▣", String.format("RM %,.2f", paid),
                "Already paid", Theme.SUCCESS));
        summaryRow.add(Box.createHorizontalStrut(Theme.GAP));
        summaryRow.add(UIComponents.statCard("●", String.valueOf(bills.size()),
                "Bills on record", Theme.MEDICAL_BLUE));
        summaryRow.add(Box.createHorizontalStrut(Theme.GAP));
        summaryRow.add(UIComponents.statCard("★", String.format("RM %,.2f", saved),
                "Saved via " + patient.getInsuranceNetwork(), Theme.TEAL));
        summaryRow.add(Box.createHorizontalGlue());
        summaryRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 116));
        summaryRow.revalidate();
        summaryRow.repaint();

        if (bills.isEmpty()) {
            showInfo(Messages.t("p.you.have.no.bills.a.bill.efae"));
        } else if (total - paid > 0) {
            showWarning(String.format("You currently owe RM %,.2f across %d unpaid bill(s).",
                    total - paid, bills.stream().filter(b -> !b.isSettled()).count()));
        } else {
            showSuccess(Messages.t("p.all.of.your.bills.are.settled.32d1"));
        }
    }

    private Billing selected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.select.one.of.your.bills.in.e6c7"));
            return null;
        }
        Billing b = billingService.findById(
                (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0));
        if (b == null) showError(Messages.t("p.that.bill.no.longer.exists.2a5a"));
        return b;
    }

    private void viewBreakdown() {
        Billing b = selected();
        if (b == null) return;
        Assessment a = assessmentService.findById(b.getAssessmentId());

        StringBuilder sb = new StringBuilder();
        sb.append("APU MEDICAL CENTRE - STATEMENT OF CHARGES\n");
        sb.append("=========================================\n\n");
        sb.append("Bill        : ").append(b.getBillId()).append('\n');
        sb.append("Issued      : ").append(b.getDate()).append('\n');
        sb.append("Patient     : ").append(patient.getFullName())
          .append("  (").append(patient.getUserId()).append(")\n");
        if (a != null) {
            sb.append("Consultation: ").append(a.getDate())
              .append(" with ").append(userService.nameOf(a.getDoctorId())).append('\n');
            sb.append("Diagnosis   : ").append(a.getDiagnosis()).append('\n');
        }
        sb.append("Status      : ")
          .append(b.isSettled() ? "PAID on " + b.getPaidDate() : "UNPAID").append("\n\n");

        sb.append("HOW THIS AMOUNT WAS CALCULATED\n");
        sb.append("------------------------------\n");
        sb.append(String.format("  Base consultation rate                RM %10.2f%n", b.getBaseAmount()));
        sb.append(String.format("  Surcharge for %-24s RM %10.2f%n",
                b.getGradeLabel().isEmpty() ? "medical grade" : b.getGradeLabel(), b.getSurcharge()));
        sb.append(String.format("  Discount, %-28s -RM %10.2f%n",
                b.getInsuranceNetwork(), b.getInsuranceDiscount()));
        sb.append("  ------------------------------------------------------\n");
        sb.append(String.format("  TOTAL PAYABLE                         RM %10.2f%n%n",
                b.getFinalAmount()));

        sb.append("The surcharge reflects the medical grade your severity score was\n");
        sb.append("classified into at the consultation. The discount is the rate your\n");
        sb.append("insurance network attracted on the day the bill was issued.\n");

        JTextArea area = UIComponents.textArea(20, 60);
        area.setText(sb.toString());
        area.setEditable(false);
        area.setFont(Theme.FONT_MONO);
        area.setCaretPosition(0);
        JScrollPane sp = UIComponents.scrollableArea(area);
        sp.setPreferredSize(new Dimension(600, 440));
        JOptionPane.showMessageDialog(this, sp, "Statement - " + b.getBillId(),
                JOptionPane.PLAIN_MESSAGE);
    }

    private void pay() {
        Billing b = selected();
        if (b == null) return;
        if (b.isSettled()) {
            showInfo("Bill " + b.getBillId() + " was already paid on " + b.getPaidDate() + ".");
            return;
        }
        if (!UIHelper.confirm(this, "Pay bill",
                String.format("Pay bill %s in full?%n%n%s%n%nAmount due: RM %.2f",
                        b.getBillId(), b.describeCharges(), b.getFinalAmount()))) {
            return;
        }
        billingService.markPaid(b.getBillId());
        refresh();
        showSuccess(String.format("Thank you. Payment of RM %.2f recorded against bill %s.",
                b.getFinalAmount(), b.getBillId()));
    }
}
