package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Doctor;
import com.hms.model.Patient;
import com.hms.model.User;
import com.hms.model.WaitingListEntry;
import com.hms.service.AppointmentService;
import com.hms.service.AuditService;
import com.hms.service.UserService;
import com.hms.service.WaitingListService;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.time.LocalDate;

/**
 * The waiting list. A patient joins the queue for a doctor on a date; staff see
 * the whole queue and who is next in line.
 */
public class WaitingListPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final User viewer;
    private final WaitingListService waitingService = new WaitingListService();
    private final UserService userService = new UserService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final AuditService auditService = new AuditService();

    private final JComboBox<Doctor> doctorBox;
    private final JTextField dateField = UIComponents.textField(10);
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{Messages.t("waiting.position"), Messages.t("common.patient"),
                    Messages.t("common.doctor"), Messages.t("common.date"),
                    Messages.t("common.status")}, 0) {
        private static final long serialVersionUID = 1L;
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public WaitingListPanel(User viewer) {
        this.viewer = viewer;
        doctorBox = new JComboBox<>(userService.getActiveDoctors().toArray(new Doctor[0]));
        dateField.setText(LocalDate.now().toString());

        UIComponents.styleTable(table);
        UIComponents.setColumnWidths(table, 70, 190, 190, 110, 110);

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.add(buildToolbar(), BorderLayout.NORTH);
        body.add(UIComponents.scrollableTable(table), BorderLayout.CENTER);

        reload();
        layoutPage(body);
    }

    @Override protected String getPageTitle() { return Messages.t("page.waiting.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.waiting.sub"); }

    private JPanel buildToolbar() {
        JPanel bar = UIComponents.toolbarCard();
        bar.add(UIComponents.fieldLabel(Messages.t("common.doctor")));
        bar.add(doctorBox);
        bar.add(UIComponents.fieldLabel(Messages.t("common.date")));
        bar.add(dateField);

        JButton view = UIComponents.secondaryButton(Messages.t("common.refresh"));
        view.addActionListener(e -> reload());
        bar.add(view);

        // Only a patient can put themselves on a list.
        if (viewer instanceof Patient) {
            JButton join = UIComponents.primaryButton(Messages.t("waiting.join"));
            join.addActionListener(e -> join());
            bar.add(join);
        }
        return bar;
    }

    private void join() {
        Object sel = doctorBox.getSelectedItem();
        if (!(sel instanceof Doctor)) { showWarning(Messages.t("common.required")); return; }
        Doctor d = (Doctor) sel;
        String date = dateField.getText().trim();
        if (date.isEmpty()) { showWarning(Messages.t("common.required")); return; }

        if (waitingService.alreadyQueued(viewer.getUserId(), d.getUserId(), date)) {
            showWarning(Messages.t("waiting.already"));
            return;
        }
        waitingService.add(new WaitingListEntry(waitingService.nextId(),
                viewer.getUserId(), d.getUserId(), date,
                java.time.LocalDateTime.now().toString(),
                WaitingListEntry.Status.WAITING, ""));
        auditService.log(viewer, "Joined waiting list", d.getFullName() + " " + date);
        reload();
        int pos = waitingService.positionOf(viewer.getUserId(), d.getUserId(), date);
        showSuccess(Messages.t("waiting.joined") + "  " + Messages.t("waiting.position")
                + ": #" + pos);
    }

    private void reload() {
        model.setRowCount(0);
        Object sel = doctorBox.getSelectedItem();
        if (!(sel instanceof Doctor)) return;
        Doctor d = (Doctor) sel;
        String date = dateField.getText().trim();

        int i = 1;
        for (WaitingListEntry e : waitingService.queueFor(d.getUserId(), date)) {
            User p = userService.findById(e.getPatientId());
            model.addRow(new Object[]{"#" + i++,
                    p == null ? e.getPatientId() : p.getFullName(),
                    d.getFullName(), e.getRequestedDate(), e.getStatus().getLabel()});
        }
        if (model.getRowCount() == 0) {
            int booked = appointmentService.getByDoctorAndDate(d.getUserId(), date).size();
            showInfo(Messages.t("common.none.found") + "   ("
                    + Messages.t("workload.appointments") + ": " + booked + ")");
        }
    }
}
