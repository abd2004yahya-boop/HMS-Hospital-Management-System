package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Appointment;
import com.hms.model.Doctor;
import com.hms.model.Ward;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.UserService;
import com.hms.service.WardService;
import com.hms.util.UIHelper;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.List;

/**
 * Doctor: confirm, complete or decline the appointments patients have booked.
 * <p>
 * Confirming a booking also <b>allocates a physical consultation room</b> from
 * Admin's asset inventory, which is what connects the patient's booking to the
 * hospital's physical resources. The patient sees the allocated room on their own
 * booking screen, and Admin sees the room as "in use" under Hospital Assets.
 * <p>
 * Completing an appointment is also the event that makes the patient eligible to
 * leave feedback for that visit.
 */
public class DoctorAppointmentsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AppointmentService appointmentService = new AppointmentService();
    private final UserService userService = new UserService();
    private final WardService wardService = new WardService();
    private final AssessmentService assessmentService = new AssessmentService();
    private final Doctor doctor;

    private final DefaultTableModel model;
    private final JTable table;
    private final JComboBox<String> statusFilter = UIComponents.comboBox(
            new String[]{"All", "Awaiting confirmation", "Confirmed", "Completed", "Cancelled"});

    @Override protected String getPageTitle() { return Messages.t("page.DoctorAppointmentsPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.DoctorAppointmentsPanel.sub");
    }

    public DoctorAppointmentsPanel(Doctor doctor) {
        this.doctor = doctor;

        model = new DefaultTableModel(new String[]{
                Messages.t("p.id.b718"), Messages.t("p.status.ec53"), Messages.t("p.date.4474"), Messages.t("p.time.a76d"), Messages.t("p.patient.0112"), Messages.t("p.room.cc3a"), Messages.t("p.assessment.29a9"), Messages.t("p.reason.fffc")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.colourStatusColumn(table, 1);
        UIComponents.setColumnWidths(table, 64, 160, 96, 70, 180, 165, 100, 240);

        JButton confirmBtn = UIComponents.primaryButton(Messages.t("p.confirm.allocate.room.cb40"));
        JButton completeBtn = UIComponents.successButton(Messages.t("p.mark.completed.d37b"));
        JButton declineBtn = UIComponents.dangerButton(Messages.t("p.decline.booking.2cfb"));
        JButton refreshBtn = UIComponents.secondaryButton(Messages.t("p.refresh.63a6"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.status.24a2")));
        toolbar.add(statusFilter);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(confirmBtn);
        toolbar.add(completeBtn);
        toolbar.add(declineBtn);
        toolbar.add(refreshBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        refresh();

        statusFilter.addActionListener(e -> refresh());
        refreshBtn.addActionListener(e -> refresh());
        confirmBtn.addActionListener(e -> confirm());
        completeBtn.addActionListener(e -> complete());
        declineBtn.addActionListener(e -> decline());

        layoutPage(body, "Marking a visit Completed is what allows the patient to rate it, and what "
                + "counts it towards the hospital's completion-rate statistics. "
                + "Log the clinical assessment for the visit under \"Log Assessment\".");
    }

    private void refresh() {
        model.setRowCount(0);
        String filter = (String) statusFilter.getSelectedItem();
        int pending = 0;
        for (Appointment a : appointmentService.getByDoctor(doctor.getUserId())) {
            if (a.getStatus() == Appointment.Status.PENDING) pending++;
            if (filter != null && !"All".equals(filter)
                    && !a.getStatus().getLabel().equals(filter)) continue;
            model.addRow(new Object[]{a.getAppointmentId(), a.getStatus().getLabel(),
                    a.getDate(), a.getTime(),
                    userService.nameOf(a.getPatientId()),
                    a.getRoomId().isEmpty() ? "Not allocated" : wardService.nameOf(a.getRoomId()),
                    hasAssessment(a.getAppointmentId()) ? "Logged" : "-",
                    a.getReason().isEmpty() ? "-" : a.getReason()});
        }
        if (appointmentService.getByDoctor(doctor.getUserId()).isEmpty()) {
            showInfo(Messages.t("p.no.patient.has.booked.an.appointment.02e1"));
        } else if (pending > 0) {
            showWarning(pending + " booking(s) are waiting for your confirmation.");
        } else {
            showSuccess(Messages.t("p.no.bookings.are.waiting.for.confirmation.1670"));
        }
    }

    private boolean hasAssessment(String appointmentId) {
        for (com.hms.model.Assessment a : assessmentService.getByDoctor(doctor.getUserId())) {
            if (appointmentId.equals(a.getAppointmentId())) return true;
        }
        return false;
    }

    private Appointment selected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.select.an.appointment.in.the.table.e95c"));
            return null;
        }
        Appointment a = appointmentService.findById(
                (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0));
        if (a == null) showError(Messages.t("p.that.appointment.no.longer.exists.794c"));
        return a;
    }

    // ---------------- actions ----------------

    private void confirm() {
        Appointment a = selected();
        if (a == null) return;
        if (a.getStatus() == Appointment.Status.CANCELLED) {
            showError(Messages.t("p.that.booking.was.cancelled.and.cannot.46a3"));
            return;
        }
        if (a.getStatus() == Appointment.Status.COMPLETED) {
            showInfo(Messages.t("p.that.visit.is.already.completed.ec92"));
            return;
        }

        List<Ward> rooms = wardService.getAvailableByType(Ward.AssetType.CONSULTATION_ROOM);
        String roomId = "";
        String roomName = "no room allocated";

        if (rooms.isEmpty()) {
            if (!UIHelper.confirm(this, "No consultation room available",
                    "Admin Staff has no available Consultation Room registered.\n\n"
                            + "You can still confirm the appointment, but no room will be\n"
                            + "allocated to it. Continue?")) {
                return;
            }
        } else {
            JComboBox<Ward> roomBox = UIComponents.comboBox(rooms.toArray(new Ward[0]));
            // Pre-select the room this booking already holds, if any.
            for (int i = 0; i < roomBox.getItemCount(); i++) {
                if (roomBox.getItemAt(i).getWardId().equals(a.getRoomId())) {
                    roomBox.setSelectedIndex(i);
                    break;
                }
            }
            JPanel form = new JPanel(new BorderLayout(8, 8));
            form.add(new JLabel("<html>Confirm <b>" + userService.nameOf(a.getPatientId())
                    + "</b> at <b>" + a.getTime() + "</b> on <b>" + a.getDate()
                    + "</b>.<br><br>Allocate consultation room:</html>"), BorderLayout.NORTH);
            form.add(roomBox, BorderLayout.CENTER);

            if (JOptionPane.showConfirmDialog(this, form, "Confirm appointment " + a.getAppointmentId(),
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
                return;
            }
            Ward chosen = (Ward) roomBox.getSelectedItem();
            if (chosen != null) {
                roomId = chosen.getWardId();
                roomName = chosen.getName();
            }
        }

        appointmentService.confirmWithRoom(a.getAppointmentId(), roomId);
        refresh();
        showSuccess("Appointment " + a.getAppointmentId() + " confirmed for "
                + userService.nameOf(a.getPatientId()) + " in " + roomName + ".");
    }

    private void complete() {
        Appointment a = selected();
        if (a == null) return;
        if (a.getStatus() == Appointment.Status.COMPLETED) {
            showInfo(Messages.t("p.that.visit.is.already.marked.completed.e2e6"));
            return;
        }
        if (a.getStatus() == Appointment.Status.CANCELLED) {
            showError(Messages.t("p.a.cancelled.booking.cannot.be.completed.5f22"));
            return;
        }
        if (!UIHelper.confirm(this, "Mark visit completed",
                "Mark the " + a.getTime() + " consultation with "
                        + userService.nameOf(a.getPatientId()) + " on " + a.getDate()
                        + " as completed?\n\n"
                        + "The patient will then be able to submit feedback for this visit.")) {
            return;
        }
        appointmentService.updateStatus(a.getAppointmentId(), Appointment.Status.COMPLETED);
        refresh();
        if (!hasAssessment(a.getAppointmentId())) {
            showWarning(Messages.t("p.visit.completed.remember.to.record.the.4f7f"));
        } else {
            showSuccess("Visit " + a.getAppointmentId() + " completed.");
        }
    }

    private void decline() {
        Appointment a = selected();
        if (a == null) return;
        if (a.getStatus() == Appointment.Status.COMPLETED) {
            showError(Messages.t("p.a.completed.visit.cannot.be.cancelled.9637"));
            return;
        }
        if (a.getStatus() == Appointment.Status.CANCELLED) {
            showInfo(Messages.t("p.that.booking.is.already.cancelled.5978"));
            return;
        }
        if (!UIHelper.confirm(this, "Decline booking",
                "Cancel the " + a.getTime() + " appointment with "
                        + userService.nameOf(a.getPatientId()) + " on " + a.getDate() + "?\n\n"
                        + "The patient will see the booking as cancelled and the slot becomes\n"
                        + "available for someone else to book.")) {
            return;
        }
        appointmentService.updateStatus(a.getAppointmentId(), Appointment.Status.CANCELLED);
        refresh();
        showSuccess("Appointment " + a.getAppointmentId() + " was cancelled and the slot released.");
    }
}
