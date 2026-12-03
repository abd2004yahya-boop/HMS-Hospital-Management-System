package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.Billing;
import com.hms.service.BillingService;
import com.hms.service.DepartmentService;
import com.hms.service.UserService;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Accounting: the financial ledger, read only.
 * <p>
 * Accounting and the billing counter are two different jobs and this system
 * keeps them apart. The counter takes money and therefore needs
 * {@link AdminBillingPanel}, where a payment can be recorded. Accounting
 * <em>reports</em> on money and therefore must not: separating the person who
 * records a receipt from the person who reconciles the ledger is the oldest
 * control in bookkeeping, and here it is structural - this screen contains no
 * control that writes to a bill, and the Accounting profile has no route to a
 * screen that does.
 * <p>
 * Nothing clinical is reachable either. A bill names its patient, its grade band
 * and its insurance network because those determine the amount; it does not name
 * the diagnosis, and this screen never opens the assessment behind it.
 */
public class AccountingOverviewPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final BillingService billingService = new BillingService();
    private final UserService userService = new UserService();

    private final JComboBox<String> statusFilter = UIComponents.comboBox(
            new String[]{"All", "Unsettled", "Settled"});
    private final DefaultTableModel model;
    private final JTable table;

    @Override protected String getPageTitle() {
        return Messages.t("page.AccountingOverviewPanel.title");
    }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.AccountingOverviewPanel.sub");
    }

    public AccountingOverviewPanel(AdminStaff staff) {
        model = new DefaultTableModel(new String[]{
                Messages.t("p.acc.col.invoice.1f27"),
                Messages.t("p.acc.col.date.4b90"),
                Messages.t("p.acc.col.patient.8c13"),
                Messages.t("p.acc.col.grade.5d46"),
                Messages.t("p.acc.col.insurance.2a78"),
                Messages.t("p.acc.col.base.9e05"),
                Messages.t("p.acc.col.surcharge.6b31"),
                Messages.t("p.acc.col.discount.3c84"),
                Messages.t("p.acc.col.payable.7f52"),
                Messages.t("p.acc.col.status.0d69"),
                Messages.t("p.acc.col.settled.4a17")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.colourStatusColumn(table, 9);
        UIComponents.setColumnWidths(table, 80, 100, 180, 120, 160, 95, 95, 95, 105, 100, 100);

        JButton summaryBtn = UIComponents.primaryButton(Messages.t("p.acc.revenue.summary.6c02"));
        JButton agedBtn = UIComponents.secondaryButton(Messages.t("p.acc.outstanding.by.patient.1e83"));
        JButton refreshBtn = UIComponents.secondaryButton(Messages.t("p.refresh.63a6"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.status.24a2")));
        toolbar.add(statusFilter);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(summaryBtn);
        toolbar.add(agedBtn);
        toolbar.add(refreshBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        statusFilter.addActionListener(e -> refresh());
        refreshBtn.addActionListener(e -> refresh());
        summaryBtn.addActionListener(e -> showRevenueSummary());
        agedBtn.addActionListener(e -> showOutstandingByPatient());

        refresh();

        layoutPage(body, Messages.t("p.acc.footer.8d40"));
    }

    // ------------------------------------------------------------------

    private void refresh() {
        model.setRowCount(0);
        String filter = (String) statusFilter.getSelectedItem();

        double billed = 0;
        double collected = 0;
        int shown = 0;

        for (Billing b : billingService.getAll()) {
            boolean settled = b.isSettled();
            if ("Settled".equals(filter) && !settled) continue;
            if ("Unsettled".equals(filter) && settled) continue;

            shown++;
            billed += b.getFinalAmount();
            if (settled) collected += b.getFinalAmount();

            model.addRow(new Object[]{
                    b.getBillId(), b.getDate(),
                    userService.nameOf(b.getPatientId()),
                    b.getGradeLabel().isEmpty() ? "-" : b.getGradeLabel(),
                    b.getInsuranceNetwork().isEmpty() ? "None" : b.getInsuranceNetwork(),
                    String.format("%,.2f", b.getBaseAmount()),
                    String.format("%,.2f", b.getSurcharge()),
                    String.format("%,.2f", b.getInsuranceDiscount()),
                    String.format("%,.2f", b.getFinalAmount()),
                    b.getStatus().name(),
                    b.getPaidDate().isEmpty() ? "-" : b.getPaidDate()});
        }

        if (shown == 0) {
            showInfo(Messages.t("p.acc.no.invoices.match.2b95"));
        } else {
            showSuccess(shown + " " + Messages.t("p.acc.invoices.7d31")
                    + String.format("  ·  RM %,.2f %s  ·  RM %,.2f %s",
                        billed, Messages.t("p.acc.billed.3a60"),
                        billed - collected, Messages.t("p.acc.outstanding.9c24")));
        }
    }

    // ------------------------------------------------------------------

    private void showRevenueSummary() {
        List<Billing> bills = billingService.getAll();
        if (bills.isEmpty()) {
            showInfo(Messages.t("p.acc.nothing.to.report.5e18"));
            return;
        }

        double billed = billingService.totalOf(bills, false);
        double collected = billingService.totalOf(bills, true);
        double surcharges = 0;
        double discounts = 0;
        int settled = 0;

        Map<String, double[]> byNetwork = new LinkedHashMap<>();
        Map<String, double[]> byGrade = new LinkedHashMap<>();

        for (Billing b : bills) {
            surcharges += b.getSurcharge();
            discounts += b.getInsuranceDiscount();
            if (b.isSettled()) settled++;

            String net = b.getInsuranceNetwork().isEmpty() ? "None" : b.getInsuranceNetwork();
            accumulate(byNetwork, net, b);

            String grade = b.getGradeLabel().isEmpty() ? "Ungraded" : b.getGradeLabel();
            accumulate(byGrade, grade, b);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("APU MEDICAL CENTRE - REVENUE SUMMARY\n");
        sb.append("=============================================\n\n");
        sb.append(String.format("Invoices raised      : %d%n", bills.size()));
        sb.append(String.format("Invoices settled     : %d%n", settled));
        sb.append(String.format("Invoices outstanding : %d%n%n", bills.size() - settled));
        sb.append(String.format("Gross billed         : RM %,.2f%n", billed));
        sb.append(String.format("  of which surcharge : RM %,.2f%n", surcharges));
        sb.append(String.format("  insurance discount : RM %,.2f%n", discounts));
        sb.append(String.format("Collected            : RM %,.2f%n", collected));
        sb.append(String.format("Outstanding          : RM %,.2f%n", billed - collected));
        sb.append(String.format("Collection rate      : %.1f%%%n%n",
                billed == 0 ? 0 : (collected / billed) * 100));

        sb.append("BY INSURANCE NETWORK\n");
        sb.append("---------------------------------------------\n");
        appendBreakdown(sb, byNetwork);

        sb.append("\nBY MEDICAL GRADE BAND\n");
        sb.append("---------------------------------------------\n");
        appendBreakdown(sb, byGrade);

        show(sb.toString(), Messages.t("p.acc.revenue.summary.6c02"));
    }

    private static void accumulate(Map<String, double[]> into, String key, Billing b) {
        double[] row = into.get(key);
        if (row == null) {
            row = new double[]{0, 0, 0};
            into.put(key, row);
        }
        row[0]++;
        row[1] += b.getFinalAmount();
        if (b.isSettled()) row[2] += b.getFinalAmount();
    }

    private static void appendBreakdown(StringBuilder sb, Map<String, double[]> data) {
        for (Map.Entry<String, double[]> e : data.entrySet()) {
            double[] v = e.getValue();
            sb.append(String.format("  %-26s %3.0f inv   RM %,12.2f   collected RM %,12.2f%n",
                    trim(e.getKey(), 26), v[0], v[1], v[2]));
        }
    }

    private static String trim(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    private void showOutstandingByPatient() {
        Map<String, double[]> byPatient = new LinkedHashMap<>();
        for (Billing b : billingService.getAll()) {
            if (b.isSettled()) continue;
            String name = userService.nameOf(b.getPatientId()) + "  (" + b.getPatientId() + ")";
            double[] row = byPatient.get(name);
            if (row == null) {
                row = new double[]{0, 0};
                byPatient.put(name, row);
            }
            row[0]++;
            row[1] += b.getFinalAmount();
        }

        if (byPatient.isEmpty()) {
            showSuccess(Messages.t("p.acc.nothing.outstanding.0f73"));
            return;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("OUTSTANDING BALANCES BY PATIENT\n");
        sb.append("=============================================\n\n");
        double total = 0;
        for (Map.Entry<String, double[]> e : byPatient.entrySet()) {
            sb.append(String.format("  %-38s %2.0f inv   RM %,10.2f%n",
                    trim(e.getKey(), 38), e.getValue()[0], e.getValue()[1]));
            total += e.getValue()[1];
        }
        sb.append("\n");
        sb.append(String.format("  %-38s        RM %,10.2f%n", "TOTAL OUTSTANDING", total));

        show(sb.toString(), Messages.t("p.acc.outstanding.by.patient.1e83"));
    }

    private void show(String text, String title) {
        JTextArea area = UIComponents.textArea(20, 62);
        area.setFont(Theme.FONT_MONO);
        area.setText(text);
        area.setEditable(false);
        area.setCaretPosition(0);
        JScrollPane sp = UIComponents.scrollableArea(area);
        sp.setPreferredSize(new Dimension(660, 430));
        JOptionPane.showMessageDialog(this, sp, title, JOptionPane.PLAIN_MESSAGE);
    }
}
