package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Billing;
import com.hms.service.BillingService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.List;

/**
 * Admin Staff: the hospital-wide billing ledger, where payments are recorded.
 * <p>
 * Without this screen the billing half of the "medical grading &amp; billing
 * system" would only ever produce unpaid invoices, and every revenue figure in
 * the Medical Manager's reports would read 100% outstanding. Marking a bill paid
 * here is what makes the collection-rate statistics meaningful.
 */
public class AdminBillingPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final BillingService billingService = new BillingService();
    private final UserService userService = new UserService();

    private final DefaultTableModel model;
    private final JTable table;
    private final JComboBox<String> statusFilter =
            UIComponents.comboBox(new String[]{"All", "Unpaid only", "Paid only"});
    private final JTextField searchField = UIComponents.textField(14);

    private final JPanel summaryRow = new JPanel();

    @Override protected String getPageTitle() { return Messages.t("page.AdminBillingPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.AdminBillingPanel.sub");
    }

    public AdminBillingPanel() {
        model = new DefaultTableModel(new String[]{
                Messages.t("p.bill.id.ff5a"), Messages.t("p.date.4474"), Messages.t("p.status.ec53"), Messages.t("p.patient.0112"), Messages.t("p.grade.4b3b"),
                Messages.t("p.total.rm.fa3f"), Messages.t("p.insurer.5d4c"), Messages.t("p.paid.on.948c")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.colourStatusColumn(table, 2);
        UIComponents.setColumnWidths(table, 70, 96, 86, 178, 118, 96, 140, 96);

        JButton payBtn = UIComponents.successButton(Messages.t("p.record.payment.c571"));
        JButton detailBtn = UIComponents.secondaryButton(Messages.t("p.view.breakdown.59b8"));
        JButton refreshBtn = UIComponents.secondaryButton(Messages.t("p.refresh.63a6"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.search.patient.ee0a")));
        toolbar.add(searchField);
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.status.24a2")));
        toolbar.add(statusFilter);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(payBtn);
        toolbar.add(detailBtn);
        toolbar.add(refreshBtn);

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

        searchField.addCaretListener(e -> refresh());
        statusFilter.addActionListener(e -> refresh());
        refreshBtn.addActionListener(e -> refresh());
        payBtn.addActionListener(e -> recordPayment());
        detailBtn.addActionListener(e -> viewBreakdown());

        layoutPage(body, "Select a bill and press \"View breakdown\" to see the base rate, grade "
                + "surcharge and insurance discount behind the total. "
                + "Bills are raised automatically when a doctor saves an assessment. "
                + "The amount is fixed at that moment, so later changes to rates or insurance "
                + "discounts never alter a bill that has already been issued.");
    }

    private void refresh() {
        model.setRowCount(0);
        List<Billing> bills = billingService.getAll();
        String query = searchField.getText().trim().toLowerCase();
        String filter = (String) statusFilter.getSelectedItem();

        for (Billing b : bills) {
            String patient = userService.nameOf(b.getPatientId());
            if (!query.isEmpty() && !patient.toLowerCase().contains(query)
                    && !b.getBillId().toLowerCase().contains(query)) continue;
            if ("Unpaid only".equals(filter) && b.isSettled()) continue;
            if ("Paid only".equals(filter) && !b.isSettled()) continue;

            model.addRow(new Object[]{b.getBillId(), b.getDate(),
                    b.isSettled() ? "Paid" : "Unpaid", patient,
                    b.getGradeLabel().isEmpty() ? "-" : b.getGradeLabel(),
                    String.format("%.2f", b.getFinalAmount()),
                    b.getInsuranceNetwork(),
                    b.getPaidDate().isEmpty() ? "-" : b.getPaidDate()});
        }

        double total = billingService.totalOf(bills, false);
        double paid = billingService.totalOf(bills, true);
        long unpaidCount = bills.stream().filter(b -> !b.isSettled()).count();

        summaryRow.removeAll();
        summaryRow.add(UIComponents.statCard("▤", String.format("RM %,.0f", total),
                "Total billed", Theme.NAVY));
        summaryRow.add(Box.createHorizontalStrut(Theme.GAP));
        summaryRow.add(UIComponents.statCard("▣", String.format("RM %,.0f", paid),
                "Collected", Theme.SUCCESS));
        summaryRow.add(Box.createHorizontalStrut(Theme.GAP));
        summaryRow.add(UIComponents.statCard("▲", String.format("RM %,.0f", total - paid),
                "Outstanding", (total - paid) > 0 ? Theme.WARNING : Theme.SUCCESS));
        summaryRow.add(Box.createHorizontalStrut(Theme.GAP));
        summaryRow.add(UIComponents.statCard("●", String.valueOf(unpaidCount),
                "Unpaid bills", unpaidCount > 0 ? Theme.WARNING : Theme.SUCCESS));
        summaryRow.add(Box.createHorizontalGlue());
        summaryRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 116));
        summaryRow.revalidate();
        summaryRow.repaint();

        if (bills.isEmpty()) {
            showInfo(Messages.t("p.no.bills.have.been.raised.yet.e6dd"));
        } else {
            showInfo(model.getRowCount() + " of " + bills.size() + " bill(s) shown.");
        }
    }

    private Billing selectedBill() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.select.a.bill.in.the.table.9c02"));
            return null;
        }
        String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
        Billing b = billingService.findById(id);
        if (b == null) showError(Messages.t("p.that.bill.no.longer.exists.2a5a"));
        return b;
    }

    private void recordPayment() {
        Billing b = selectedBill();
        if (b == null) return;
        if (b.isSettled()) {
            showInfo("Bill " + b.getBillId() + " was already paid on " + b.getPaidDate() + ".");
            return;
        }
        if (!UIHelper.confirm(this, "Record payment",
                String.format("Record payment of RM %.2f for bill %s?%n%nPatient: %s%n%s",
                        b.getFinalAmount(), b.getBillId(),
                        userService.nameOf(b.getPatientId()), b.describeCharges()))) {
            return;
        }
        billingService.markPaid(b.getBillId());
        refresh();
        showSuccess(String.format("Payment of RM %.2f recorded against bill %s.",
                b.getFinalAmount(), b.getBillId()));
    }

    private void viewBreakdown() {
        Billing b = selectedBill();
        if (b == null) return;
        JTextArea area = UIComponents.textArea(10, 46);
        area.setText("Bill        : " + b.getBillId() + "\n"
                + "Patient     : " + userService.nameOf(b.getPatientId()) + "\n"
                + "Assessment  : " + b.getAssessmentId() + "\n"
                + "Issued      : " + b.getDate() + "\n"
                + "Status      : " + (b.isSettled() ? "PAID on " + b.getPaidDate() : "UNPAID") + "\n\n"
                + "HOW THIS AMOUNT WAS CALCULATED\n"
                + "------------------------------\n"
                + String.format("Base consultation rate        RM %10.2f%n", b.getBaseAmount())
                + String.format("Medical grade surcharge (%-12s) RM %6.2f%n",
                        b.getGradeLabel(), b.getSurcharge())
                + String.format("Insurance discount (%-12s)  - RM %6.2f%n",
                        b.getInsuranceNetwork(), b.getInsuranceDiscount())
                + "------------------------------\n"
                + String.format("TOTAL PAYABLE                 RM %10.2f%n", b.getFinalAmount()));
        area.setEditable(false);
        area.setFont(Theme.FONT_MONO);
        area.setCaretPosition(0);
        JScrollPane sp = UIComponents.scrollableArea(area);
        sp.setPreferredSize(new Dimension(520, 300));
        JOptionPane.showMessageDialog(this, sp, "Bill breakdown - " + b.getBillId(),
                JOptionPane.PLAIN_MESSAGE);
    }
}
