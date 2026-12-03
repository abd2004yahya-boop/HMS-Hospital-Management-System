package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.Appointment;
import com.hms.model.Notification;
import com.hms.service.AppointmentService;
import com.hms.service.AuditService;
import com.hms.service.NotificationService;
import com.hms.service.UserService;
import com.hms.service.WardService;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.List;

/**
 * Reception: the arrivals desk.
 * <p>
 * One working day at a time. The receptionist sees every booking for the chosen
 * date, marks people in as they arrive, moves them into the waiting area and
 * releases them at the end. Those four states already existed on
 * {@link Appointment.Status} - {@code CONFIRMED}, {@code CHECKED_IN},
 * {@code WAITING}, {@code IN_CONSULTATION}, {@code COMPLETED} - and are what the
 * patient's own journey tracker reads, so a patient watching their progress on
 * {@link PatientJourneyPanel} sees the desk's actions in real time without any
 * second mechanism being introduced.
 * <p>
 * The desk moves patients through the day. It cannot alter what happens in the
 * consultation room: no assessment, no prescription, no vital sign and no result
 * is reachable from here.
 */
public class ReceptionCheckInPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AdminStaff staff;
    private final AppointmentService appointmentService = new AppointmentService();
    private final UserService userService = new UserService();
    private final WardService wardService = new WardService();
    private final NotificationService notificationService = new NotificationService();
    private final AuditService auditService = new AuditService();

    private final JTextField dateField = UIComponents.textField(12);
    private final DefaultTableModel model;
    private final JTable table;

    @Override protected String getPageTitle() {
        return Messages.t("page.ReceptionCheckInPanel.title");
    }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.ReceptionCheckInPanel.sub");
    }

    public ReceptionCheckInPanel(AdminStaff staff) {
        this.staff = staff;
        dateField.setText(LocalDate.now().toString());

        model = new DefaultTableModel(new String[]{
                Messages.t("p.rec.col.booking.7f02"),
                Messages.t("p.rec.col.time.6d18"),
                Messages.t("p.rec.col.patient.0d47"),
                Messages.t("p.rec.col.doctor.a4c7"),
                Messages.t("p.rec.col.room.5c73"),
                Messages.t("p.rec.col.status.9e41")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.colourStatusColumn(table, 5);
        UIComponents.setColumnWidths(table, 100, 90, 230, 230, 190, 170);

        JButton todayBtn = UIComponents.secondaryButton(Messages.t("p.rec.today.5a90"));
        JButton loadBtn = UIComponents.secondaryButton(Messages.t("p.rec.load.day.2e63"));
        JButton checkInBtn = UIComponents.successButton(Messages.t("p.rec.check.in.patient.7b35"));
        JButton waitBtn = UIComponents.primaryButton(Messages.t("p.rec.move.to.waiting.area.4c81"));
        JButton completeBtn = UIComponents.secondaryButton(Messages.t("p.rec.check.out.9d26"));
        JButton noShowBtn = UIComponents.dangerButton(Messages.t("p.rec.record.no.show.1f58"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.rec.clinic.date.8a02")));
        toolbar.add(dateField);
        toolbar.add(loadBtn);
        toolbar.add(todayBtn);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(checkInBtn);
        toolbar.add(waitBtn);
        toolbar.add(completeBtn);
        toolbar.add(noShowBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        loadBtn.addActionListener(e -> refresh());
        dateField.addActionListener(e -> refresh());
        todayBtn.addActionListener(e -> {
            dateField.setText(LocalDate.now().toString());
            refresh();
        });
        checkInBtn.addActionListener(e -> move(Appointment.Status.CHECKED_IN));
        waitBtn.addActionListener(e -> move(Appointment.Status.WAITING));
        completeBtn.addActionListener(e -> move(Appointment.Status.COMPLETED));
        noShowBtn.addActionListener(e -> noShow());

        refresh();

        layoutPage(body, Messages.t("p.rec.checkin.footer.3b46"));
    }

    // ------------------------------------------------------------------

    private void refresh() {
        model.setRowCount(0);
        String date = dateField.getText().trim();
        if (!Validator.isValidDate(date)) {
            showError(Messages.t("p.rec.date.must.be.yyyy.mm.dd.0b48"));
            return;
        }

        int expected = 0;
        int arrived = 0;
        List<Appointment> all = appointmentService.getAll();
        for (Appointment a : all) {
            if (!date.equals(a.getDate())) continue;
            if (a.getStatus() == Appointment.Status.CANCELLED) continue;
            expected++;
            if (a.getStatus().hasArrived()) arrived++;
            model.addRow(new Object[]{
                    a.getAppointmentId(), a.getTime(),
                    userService.nameOf(a.getPatientId()),
                    userService.nameOf(a.getDoctorId()),
                    a.getRoomId().isEmpty() ? "-" : wardService.nameOf(a.getRoomId()),
                    a.getStatus().getLabel()});
        }
        UIComponents.sortBy(table, 1, true);

        if (expected == 0) {
            showInfo(Messages.t("p.rec.no.clinic.on.4b23") + " " + date + ".");
        } else {
            showSuccess(expected + " " + Messages.t("p.rec.expected.today.5c17")
                    + "  ·  " + arrived + " " + Messages.t("p.rec.already.arrived.7d92"));
        }
    }

    private Appointment selected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.rec.select.a.booking.first.8d63"));
            return null;
        }
        String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
        Appointment a = appointmentService.findById(id);
        if (a == null) showError(Messages.t("p.rec.that.booking.no.longer.exists.5f27"));
        return a;
    }

    // ------------------------------------------------------------------

    /**
     * Moves one booking along the arrivals workflow, refusing moves that make no
     * sense at the desk rather than silently accepting them.
     */
    private void move(Appointment.Status target) {
        Appointment a = selected();
        if (a == null) return;

        if (a.getStatus() == Appointment.Status.CANCELLED) {
            showError(Messages.t("p.rec.booking.was.cancelled.0c85"));
            return;
        }
        if (a.getStatus() == Appointment.Status.COMPLETED) {
            showInfo(Messages.t("p.rec.visit.already.closed.9f31"));
            return;
        }
        if (target == Appointment.Status.CHECKED_IN
                && a.getStatus() != Appointment.Status.CONFIRMED
                && a.getStatus() != Appointment.Status.PENDING) {
            showInfo(Messages.t("p.rec.patient.already.checked.in.2b74"));
            return;
        }
        if (target == Appointment.Status.WAITING && !a.getStatus().hasArrived()) {
            showWarning(Messages.t("p.rec.check.in.before.waiting.6e09"));
            return;
        }

        appointmentService.updateStatus(a.getAppointmentId(), target);

        if (target == Appointment.Status.CHECKED_IN) {
            notificationService.push(a.getDoctorId(), Notification.Type.APPOINTMENT,
                    userService.nameOf(a.getPatientId()) + " has arrived for the "
                            + a.getTime() + " appointment.", a.getAppointmentId());
        }
        auditService.log(staff, "FRONT DESK " + target.name(),
                a.getAppointmentId() + " → " + target.getLabel() + " for "
                        + userService.nameOf(a.getPatientId()));

        refresh();
        showSuccess(userService.nameOf(a.getPatientId()) + " → " + target.getLabel() + ".");
    }

    private void noShow() {
        Appointment a = selected();
        if (a == null) return;
        if (a.getStatus().hasArrived()) {
            showError(Messages.t("p.rec.patient.already.arrived.no.show.1a63"));
            return;
        }
        if (!a.isChangeable()) {
            showError(Messages.t("p.rec.booking.already.closed.6b18"));
            return;
        }
        if (!UIHelper.confirm(this, Messages.t("p.rec.record.no.show.1f58"),
                Messages.t("p.rec.no.show.confirm.4d77") + "\n\n"
                        + userService.nameOf(a.getPatientId()) + "  ·  "
                        + a.getDate() + " " + a.getTime())) {
            return;
        }

        appointmentService.updateStatus(a.getAppointmentId(), Appointment.Status.CANCELLED);
        notificationService.push(a.getDoctorId(), Notification.Type.APPOINTMENT,
                userService.nameOf(a.getPatientId()) + " did not attend the "
                        + a.getTime() + " appointment.", a.getAppointmentId());
        auditService.log(staff, "FRONT DESK NO SHOW",
                a.getAppointmentId() + " recorded as a non-attendance");

        refresh();
        showWarning(Messages.t("p.rec.no.show.recorded.8c24"));
    }
}
