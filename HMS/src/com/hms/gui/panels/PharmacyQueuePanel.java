package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.Notification;
import com.hms.model.Patient;
import com.hms.model.Prescription;
import com.hms.service.AuditService;
import com.hms.service.NotificationService;
import com.hms.service.PrescriptionService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;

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
import java.awt.Dimension;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Pharmacy: the dispensing queue.
 * <p>
 * The pharmacy fulfils what a doctor has already decided. That boundary is the
 * whole point of this screen, and it is enforced rather than merely intended:
 * there is no control here that writes a medication, a dose, a frequency or a
 * duration, and nothing that creates a prescription. The only fields the
 * dispensary owns are the ones it is responsible for - where the item has
 * reached ({@code Pending} → {@code Processing} → {@code Dispensed}),
 * who handed it over, when, and any counselling or substitution note.
 * <p>
 * <b>Reuse.</b> The queue is the existing {@link PrescriptionService} read
 * through a new filter; the prescriptions themselves are the same records the
 * doctor wrote on {@link DoctorPrescriptionsPanel} and the patient reads under
 * Medical History. Nothing is copied into a pharmacy-only store.
 */
public class PharmacyQueuePanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AdminStaff staff;
    private final PrescriptionService prescriptionService = new PrescriptionService();
    private final UserService userService = new UserService();
    private final NotificationService notificationService = new NotificationService();
    private final AuditService auditService = new AuditService();

    private final JComboBox<String> statusFilter = UIComponents.comboBox(
            new String[]{"Awaiting action", "Pending", "Processing", "Dispensed", "All"});
    private final JTextField searchField = UIComponents.textField(18);
    private final DefaultTableModel model;
    private final JTable table;

    @Override protected String getPageTitle() {
        return Messages.t("page.PharmacyQueuePanel.title");
    }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.PharmacyQueuePanel.sub");
    }

    public PharmacyQueuePanel(AdminStaff staff) {
        this.staff = staff;

        model = new DefaultTableModel(new String[]{
                Messages.t("p.ph.col.prescription.3d84"),
                Messages.t("p.ph.col.status.7b21"),
                Messages.t("p.ph.col.written.1c95"),
                Messages.t("p.ph.col.patient.6a30"),
                Messages.t("p.ph.col.prescriber.9e47"),
                Messages.t("p.ph.col.medication.2f18"),
                Messages.t("p.ph.col.dosage.5c62"),
                Messages.t("p.ph.col.frequency.8d05"),
                Messages.t("p.ph.col.days.4a73"),
                Messages.t("p.ph.col.dispensed.0b39")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.colourStatusColumn(table, 1);
        UIComponents.setColumnWidths(table, 95, 105, 100, 180, 180, 180, 100, 120, 60, 105);

        JButton processBtn = UIComponents.primaryButton(Messages.t("p.ph.start.preparing.6e14"));
        JButton dispenseBtn = UIComponents.successButton(Messages.t("p.ph.mark.dispensed.0a58"));
        JButton detailBtn = UIComponents.secondaryButton(Messages.t("p.ph.view.dispensing.label.4c27"));
        JButton returnBtn = UIComponents.dangerButton(Messages.t("p.ph.return.to.queue.9b60"));
        JButton refreshBtn = UIComponents.secondaryButton(Messages.t("p.refresh.63a6"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.status.24a2")));
        toolbar.add(statusFilter);
        toolbar.add(UIComponents.gap(10));
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.ph.find.9d31")));
        toolbar.add(searchField);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(processBtn);
        toolbar.add(dispenseBtn);
        toolbar.add(detailBtn);
        toolbar.add(returnBtn);
        toolbar.add(refreshBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        statusFilter.addActionListener(e -> refresh());
        searchField.addActionListener(e -> refresh());
        refreshBtn.addActionListener(e -> refresh());
        processBtn.addActionListener(e -> setStatus(Prescription.DispenseStatus.PROCESSING));
        returnBtn.addActionListener(e -> setStatus(Prescription.DispenseStatus.PENDING));
        dispenseBtn.addActionListener(e -> dispense());
        detailBtn.addActionListener(e -> viewLabel());

        refresh();

        layoutPage(body, Messages.t("p.ph.footer.5e83"));
    }

    // ------------------------------------------------------------------

    private void refresh() {
        model.setRowCount(0);
        String filter = (String) statusFilter.getSelectedItem();
        String q = searchField.getText().trim().toLowerCase(Locale.ROOT);

        int shown = 0;
        for (Prescription p : prescriptionService.getAll()) {
            Prescription.DispenseStatus s = p.getDispenseStatus();
            if (!matchesFilter(filter, s)) continue;

            String patient = userService.nameOf(p.getPatientId());
            String doctor = userService.nameOf(p.getDoctorId());
            if (!q.isEmpty()
                    && !patient.toLowerCase(Locale.ROOT).contains(q)
                    && !p.getMedication().toLowerCase(Locale.ROOT).contains(q)
                    && !p.getPrescriptionId().toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }

            shown++;
            model.addRow(new Object[]{
                    p.getPrescriptionId(), s.getLabel(), p.getDate(),
                    patient, doctor, p.getMedication(),
                    p.getDosage().isEmpty() ? "-" : p.getDosage(),
                    p.getFrequency().isEmpty() ? "-" : p.getFrequency(),
                    String.valueOf(p.getDurationDays()),
                    p.getDispensedDate().isEmpty() ? "-" : p.getDispensedDate()});
        }

        int waiting = prescriptionService.countAwaitingDispensing();
        if (shown == 0) {
            showInfo(Messages.t("p.ph.nothing.matches.7f26"));
        } else if (waiting > 0) {
            showWarning(waiting + " " + Messages.t("p.ph.still.awaiting.dispensing.1d47"));
        } else {
            showSuccess(Messages.t("p.ph.queue.is.clear.4b98"));
        }
    }

    private static boolean matchesFilter(String filter, Prescription.DispenseStatus s) {
        if (filter == null || "All".equals(filter)) return true;
        if ("Awaiting action".equals(filter)) {
            return s != Prescription.DispenseStatus.DISPENSED;
        }
        return s.getLabel().equals(filter);
    }

    private Prescription selected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.ph.select.a.prescription.first.3a09"));
            return null;
        }
        String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
        Prescription p = prescriptionService.findById(id);
        if (p == null) showError(Messages.t("p.ph.that.prescription.no.longer.exists.8c51"));
        return p;
    }

    // ------------------------------------------------------------------

    private void setStatus(Prescription.DispenseStatus target) {
        Prescription p = selected();
        if (p == null) return;
        if (p.isDispensed()) {
            showInfo(Messages.t("p.ph.already.dispensed.2e70"));
            return;
        }
        if (p.getDispenseStatus() == target) {
            showInfo(Messages.t("p.ph.already.at.that.stage.6d13"));
            return;
        }
        prescriptionService.setDispenseStatus(p.getPrescriptionId(), target);
        auditService.log(staff, "PHARMACY " + target.name(),
                p.getPrescriptionId() + " (" + p.getMedication() + ") → " + target.getLabel());
        refresh();
        showSuccess(p.getPrescriptionId() + " → " + target.getLabel() + ".");
    }

    private void dispense() {
        Prescription p = selected();
        if (p == null) return;
        if (p.isDispensed()) {
            showInfo(Messages.t("p.ph.already.dispensed.2e70"));
            return;
        }

        JTextArea notes = UIComponents.textArea(4, 38);
        notes.setText(p.getPharmacyNotes());
        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.setPreferredSize(new Dimension(500, 240));
        form.add(new javax.swing.JLabel("<html><body style='width:440px'>"
                + "<b>" + p.getMedication() + "</b> " + p.getDosage() + "<br>"
                + p.getFrequency() + " for " + p.getDurationDays() + " day(s)<br><br>"
                + "Patient: <b>" + userService.nameOf(p.getPatientId()) + "</b><br>"
                + "Prescriber: " + userService.nameOf(p.getDoctorId())
                + " on " + p.getDate() + "<br>"
                + (p.getInstructions().isEmpty() ? ""
                    : "Prescriber instructions: <i>" + p.getInstructions() + "</i><br>")
                + "<br>Dispensing note (optional) - substitution, counselling given, "
                + "batch or expiry:</body></html>"), BorderLayout.NORTH);
        form.add(UIComponents.scrollableArea(notes), BorderLayout.CENTER);

        if (JOptionPane.showConfirmDialog(this, form,
                Messages.t("p.ph.dispense.title.0c46") + " " + p.getPrescriptionId(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }

        String note = notes.getText().trim();
        if (note.length() > 400) {
            showError(Messages.t("p.ph.note.too.long.9a72"));
            return;
        }

        prescriptionService.dispense(p.getPrescriptionId(), staff.getUserId(),
                LocalDate.now().toString(), note);

        notificationService.push(p.getPatientId(), Notification.Type.PRESCRIPTION,
                "Your prescription for " + p.getMedication()
                        + " has been dispensed by the pharmacy.", p.getPrescriptionId());
        auditService.log(staff, "DISPENSE PRESCRIPTION",
                p.getPrescriptionId() + " (" + p.getMedication() + ") dispensed to "
                        + userService.nameOf(p.getPatientId()));

        refresh();
        showSuccess(p.getMedication() + " " + Messages.t("p.ph.dispensed.to.5f31")
                + " " + userService.nameOf(p.getPatientId()) + ".");
    }

    private void viewLabel() {
        Prescription p = selected();
        if (p == null) return;

        Patient patient = null;
        for (Patient candidate : userService.getAllPatients()) {
            if (candidate.getUserId().equals(p.getPatientId())) {
                patient = candidate;
                break;
            }
        }

        JTextArea area = UIComponents.textArea(14, 46);
        StringBuilder sb = new StringBuilder();
        sb.append("APU MEDICAL CENTRE - DISPENSING LABEL\n");
        sb.append("--------------------------------------------\n");
        sb.append("Prescription : ").append(p.getPrescriptionId()).append('\n');
        sb.append("Patient      : ").append(userService.nameOf(p.getPatientId()))
          .append("  (").append(p.getPatientId()).append(")\n");
        if (patient != null && patient.getAge() >= 0) {
            sb.append("Age          : ").append(patient.getAge()).append('\n');
        }
        sb.append("Prescriber   : ").append(userService.nameOf(p.getDoctorId())).append('\n');
        sb.append("Written      : ").append(p.getDate()).append("\n\n");
        sb.append("MEDICATION\n");
        sb.append("  ").append(p.getMedication()).append(' ').append(p.getDosage()).append('\n');
        sb.append("  ").append(p.getFrequency()).append(" for ")
          .append(p.getDurationDays()).append(" day(s)\n");
        if (!p.getInstructions().isEmpty()) {
            sb.append("\nINSTRUCTIONS\n  ").append(p.getInstructions()).append('\n');
        }
        sb.append("\nDISPENSING\n  Status : ").append(p.getDispenseStatus().getLabel()).append('\n');
        if (p.isDispensed()) {
            sb.append("  By     : ").append(userService.nameOf(p.getDispensedBy())).append('\n');
            sb.append("  Date   : ").append(p.getDispensedDate()).append('\n');
        }
        if (!p.getPharmacyNotes().isEmpty()) {
            sb.append("  Note   : ").append(p.getPharmacyNotes()).append('\n');
        }
        area.setText(sb.toString());
        area.setFont(Theme.FONT_MONO);
        area.setEditable(false);
        area.setCaretPosition(0);

        JScrollPane sp = UIComponents.scrollableArea(area);
        sp.setPreferredSize(new Dimension(520, 330));
        JOptionPane.showMessageDialog(this, sp,
                Messages.t("p.ph.dispensing.label.7c04") + " - " + p.getPrescriptionId(),
                JOptionPane.PLAIN_MESSAGE);
    }
}
