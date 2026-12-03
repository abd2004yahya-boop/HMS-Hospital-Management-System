package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.base.FormBuilder;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.Appointment;
import com.hms.model.Doctor;
import com.hms.model.Patient;
import com.hms.service.AppointmentService;
import com.hms.service.AuditService;
import com.hms.service.DepartmentService;
import com.hms.service.NotificationService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.service.WardService;
import com.hms.model.Notification;
import com.hms.model.Ward;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reception: appointment management carried out <b>on behalf of</b> a patient.
 * <p>
 * This is deliberately not the patient's own {@link BookAppointmentPanel}.
 * A patient books for themselves, so that screen knows who the patient is and
 * never has to ask. A receptionist books for whoever is standing at the desk or
 * on the telephone, so the first thing this screen does is establish
 * <em>which</em> patient, and every action afterwards is recorded in the audit
 * trail as having been taken by the member of staff, not by the patient. Giving
 * reception the patient screen would have produced the wrong record of who did
 * what, quite apart from being the wrong shape of workflow.
 * <p>
 * <b>Reuse.</b> Every booking rule comes from the existing
 * {@link AppointmentService}: rostered slots through
 * {@code availableSlotsFor()}, double-booking protection through
 * {@code hasConflict()}, moves through {@code reschedule()} and state changes
 * through {@code updateStatus()}. There is no second appointment store and no
 * duplicated scheduling logic, so a booking made at the desk behaves in exactly
 * the same way as one the patient made themselves.
 */
public class ReceptionAppointmentsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AdminStaff staff;
    private final UserService userService = new UserService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final RosterService rosterService = new RosterService();
    private final DepartmentService departmentService = new DepartmentService();
    private final WardService wardService = new WardService();
    private final NotificationService notificationService = new NotificationService();
    private final AuditService auditService = new AuditService();

    private final JTextField patientSearch = UIComponents.textField(20);
    private final JComboBox<Patient> patientBox = new JComboBox<>();
    private final DefaultTableModel model;
    private final JTable table;

    @Override protected String getPageTitle() {
        return Messages.t("page.ReceptionAppointmentsPanel.title");
    }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.ReceptionAppointmentsPanel.sub");
    }

    public ReceptionAppointmentsPanel(AdminStaff staff) {
        this.staff = staff;

        model = new DefaultTableModel(new String[]{
                Messages.t("p.rec.col.booking.7f02"),
                Messages.t("p.rec.col.date.3b95"),
                Messages.t("p.rec.col.time.6d18"),
                Messages.t("p.rec.col.doctor.a4c7"),
                Messages.t("p.rec.col.department.b209"),
                Messages.t("p.rec.col.room.5c73"),
                Messages.t("p.rec.col.status.9e41"),
                Messages.t("p.rec.col.reason.2a86")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.colourStatusColumn(table, 6);
        UIComponents.setColumnWidths(table, 90, 110, 80, 190, 170, 150, 140, 240);

        JButton findBtn = UIComponents.secondaryButton(Messages.t("p.rec.search.0f21"));
        JButton bookBtn = UIComponents.successButton(Messages.t("p.rec.book.for.patient.3d71"));
        JButton rescheduleBtn = UIComponents.primaryButton(Messages.t("p.rec.reschedule.8b24"));
        JButton confirmBtn = UIComponents.primaryButton(Messages.t("p.rec.confirm.and.allocate.room.c150"));
        JButton cancelBtn = UIComponents.dangerButton(Messages.t("p.rec.cancel.booking.4f96"));
        JButton refreshBtn = UIComponents.secondaryButton(Messages.t("p.refresh.63a6"));

        JPanel selector = UIComponents.toolbar();
        selector.add(UIComponents.fieldLabel(Messages.t("p.rec.find.patient.3e57")));
        selector.add(patientSearch);
        selector.add(findBtn);
        selector.add(UIComponents.gap(10));
        selector.add(UIComponents.fieldLabel(Messages.t("p.rec.patient.c04b")));
        patientBox.setPreferredSize(new Dimension(280, 30));
        UIComponents.styleInput(patientBox);
        selector.add(patientBox);

        JPanel actions = UIComponents.toolbar();
        actions.add(bookBtn);
        actions.add(rescheduleBtn);
        actions.add(confirmBtn);
        actions.add(cancelBtn);
        actions.add(refreshBtn);

        JPanel north = new JPanel(new BorderLayout(0, 6));
        north.setOpaque(false);
        north.add(selector, BorderLayout.NORTH);
        north.add(actions, BorderLayout.SOUTH);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(north, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        reloadPatients();

        findBtn.addActionListener(e -> reloadPatients());
        patientSearch.addActionListener(e -> reloadPatients());
        patientBox.addActionListener(e -> refresh());
        refreshBtn.addActionListener(e -> refresh());
        bookBtn.addActionListener(e -> book());
        rescheduleBtn.addActionListener(e -> reschedule());
        confirmBtn.addActionListener(e -> confirm());
        cancelBtn.addActionListener(e -> cancel());

        layoutPage(body, Messages.t("p.rec.appointments.footer.9c37"));
    }

    // ------------------------------------------------------------------

    private void reloadPatients() {
        String q = patientSearch.getText().trim().toLowerCase(Locale.ROOT);
        patientBox.removeAllItems();
        int added = 0;
        for (Patient p : userService.getActivePatients()) {
            if (q.isEmpty()
                    || p.getFullName().toLowerCase(Locale.ROOT).contains(q)
                    || p.getUserId().toLowerCase(Locale.ROOT).contains(q)
                    || p.getPhone().toLowerCase(Locale.ROOT).contains(q)) {
                patientBox.addItem(p);
                added++;
            }
        }
        if (added == 0) {
            model.setRowCount(0);
            showWarning(Messages.t("p.rec.no.patient.matches.7c40") + " \""
                    + patientSearch.getText().trim() + "\".");
        } else {
            refresh();
        }
    }

    private Patient currentPatient() {
        Object sel = patientBox.getSelectedItem();
        return sel instanceof Patient ? (Patient) sel : null;
    }

    private void refresh() {
        model.setRowCount(0);
        Patient p = currentPatient();
        if (p == null) {
            showInfo(Messages.t("p.rec.choose.a.patient.to.see.bookings.7a52"));
            return;
        }
        List<Appointment> appts = appointmentService.getByPatient(p.getUserId());
        int active = 0;
        for (Appointment a : appts) {
            if (a.getStatus().isActive()) active++;
            Doctor d = doctorOf(a.getDoctorId());
            model.addRow(new Object[]{
                    a.getAppointmentId(), a.getDate(), a.getTime(),
                    userService.nameOf(a.getDoctorId()),
                    d == null || d.getDepartmentId().isEmpty()
                            ? "-" : departmentService.nameOf(d.getDepartmentId()),
                    a.getRoomId().isEmpty() ? "-" : wardService.nameOf(a.getRoomId()),
                    a.getStatus().getLabel(),
                    a.getReason().isEmpty() ? "-" : a.getReason()});
        }
        if (appts.isEmpty()) {
            showInfo(p.getFullName() + " " + Messages.t("p.rec.has.no.bookings.yet.1e08"));
        } else {
            showSuccess(p.getFullName() + ": " + appts.size() + " "
                    + Messages.t("p.rec.bookings.of.which.4b7d") + " " + active + " "
                    + Messages.t("p.rec.are.active.2c19"));
        }
    }

    private Doctor doctorOf(String doctorId) {
        for (Doctor d : userService.getAllDoctors()) {
            if (d.getUserId().equals(doctorId)) return d;
        }
        return null;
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
    // booking on the patient's behalf
    // ------------------------------------------------------------------

    private void book() {
        Patient p = currentPatient();
        if (p == null) {
            showError(Messages.t("p.rec.choose.a.patient.first.b940"));
            return;
        }

        List<Doctor> doctors = userService.getActiveDoctors();
        if (doctors.isEmpty()) {
            showWarning(Messages.t("p.rec.no.active.doctors.6a31"));
            return;
        }

        JComboBox<Doctor> doctorBox = UIComponents.comboBox(doctors.toArray(new Doctor[0]));
        JTextField dateF = UIComponents.textField(14);
        dateF.setText(LocalDate.now().plusDays(1).toString());
        JComboBox<String> slotBox = UIComponents.comboBox(new String[0]);
        JTextField reasonF = UIComponents.textField(24);
        JButton loadSlots = UIComponents.secondaryButton(Messages.t("p.rec.show.free.slots.7e14"));

        Runnable reload = () -> {
            slotBox.removeAllItems();
            Doctor d = (Doctor) doctorBox.getSelectedItem();
            String date = dateF.getText().trim();
            if (d == null || !Validator.isValidDate(date)) return;
            for (String slot : appointmentService.availableSlotsFor(d.getUserId(), date)) {
                slotBox.addItem(slot);
            }
        };
        loadSlots.addActionListener(e -> reload.run());
        doctorBox.addActionListener(e -> reload.run());
        reload.run();

        JPanel slotRow = new JPanel(new BorderLayout(8, 0));
        slotRow.setOpaque(false);
        slotRow.add(slotBox, BorderLayout.CENTER);
        slotRow.add(loadSlots, BorderLayout.EAST);

        FormBuilder form = new FormBuilder();
        form.readOnlyRow(Messages.t("p.rec.f.patient.6e22"),
                p.getFullName() + "  (" + p.getUserId() + ")");
        form.row(Messages.t("p.rec.f.doctor.1a49"), doctorBox);
        form.row(Messages.t("p.rec.f.date.0c84"), dateF);
        form.row(Messages.t("p.rec.f.available.slot.5d31"), slotRow);
        form.row(Messages.t("p.rec.f.reason.9b57"), reasonF);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(form.build(), BorderLayout.CENTER);
        wrapper.setPreferredSize(new Dimension(470, 220));

        int choice = JOptionPane.showConfirmDialog(this, wrapper,
                Messages.t("p.rec.book.on.behalf.of.2f81") + " " + p.getFullName(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;

        Doctor doctor = (Doctor) doctorBox.getSelectedItem();
        String date = dateF.getText().trim();
        Object slot = slotBox.getSelectedItem();
        String reason = reasonF.getText().trim();

        if (doctor == null) {
            showError(Messages.t("p.rec.choose.a.doctor.3c05"));
            return;
        }
        if (!Validator.isValidDate(date)) {
            showError(Messages.t("p.rec.date.must.be.yyyy.mm.dd.0b48"));
            return;
        }
        if (!Validator.isTodayOrFuture(date)) {
            showError(Messages.t("p.rec.date.cannot.be.in.the.past.7a63"));
            return;
        }
        if (!rosterService.hasAnyShift(doctor.getUserId())) {
            showWarning(userService.nameOf(doctor.getUserId()) + " "
                    + Messages.t("p.rec.has.no.roster.9d40"));
            return;
        }
        if (slot == null) {
            showError(Messages.t("p.rec.no.free.slot.selected.1c72"));
            return;
        }
        String time = String.valueOf(slot);
        if (appointmentService.hasConflict(doctor.getUserId(), date, time)) {
            showError(Messages.t("p.rec.slot.was.just.taken.4e85"));
            return;
        }

        Appointment appointment = new Appointment(appointmentService.nextId(),
                p.getUserId(), doctor.getUserId(), date, time,
                Appointment.Status.PENDING, "", reason);
        appointmentService.add(appointment);

        notificationService.push(p.getUserId(), Notification.Type.APPOINTMENT,
                "Reception booked an appointment with " + userService.nameOf(doctor.getUserId())
                        + " on " + date + " at " + time + ".", appointment.getAppointmentId());
        notificationService.push(doctor.getUserId(), Notification.Type.APPOINTMENT,
                "Reception booked " + p.getFullName() + " into your clinic on "
                        + date + " at " + time + ".", appointment.getAppointmentId());
        auditService.log(staff, "BOOK APPOINTMENT",
                "Booked " + appointment.getAppointmentId() + " for " + p.getFullName()
                        + " with " + userService.nameOf(doctor.getUserId())
                        + " on " + date + " " + time);

        refresh();
        showSuccess(Messages.t("p.rec.booked.ok.6b02") + " " + appointment.getAppointmentId()
                + " · " + date + " " + time + ".");
    }

    // ------------------------------------------------------------------

    private void reschedule() {
        Appointment a = selected();
        if (a == null) return;
        if (!a.isChangeable()) {
            showError(Messages.t("p.rec.only.active.bookings.can.move.0e93"));
            return;
        }

        JTextField dateF = UIComponents.textField(14);
        dateF.setText(a.getDate());
        JComboBox<String> slotBox = UIComponents.comboBox(new String[0]);
        JButton loadSlots = UIComponents.secondaryButton(Messages.t("p.rec.show.free.slots.7e14"));

        Runnable reload = () -> {
            slotBox.removeAllItems();
            String date = dateF.getText().trim();
            if (!Validator.isValidDate(date)) return;
            for (String slot : appointmentService.availableSlotsFor(
                    a.getDoctorId(), date, a.getAppointmentId())) {
                slotBox.addItem(slot);
            }
        };
        loadSlots.addActionListener(e -> reload.run());
        reload.run();

        JPanel slotRow = new JPanel(new BorderLayout(8, 0));
        slotRow.setOpaque(false);
        slotRow.add(slotBox, BorderLayout.CENTER);
        slotRow.add(loadSlots, BorderLayout.EAST);

        FormBuilder form = new FormBuilder();
        form.readOnlyRow(Messages.t("p.rec.f.booking.8c40"), a.getAppointmentId());
        form.readOnlyRow(Messages.t("p.rec.f.doctor.1a49"), userService.nameOf(a.getDoctorId()));
        form.readOnlyRow(Messages.t("p.rec.f.currently.2b17"), a.getDate() + "  " + a.getTime());
        form.row(Messages.t("p.rec.f.new.date.4d68"), dateF);
        form.row(Messages.t("p.rec.f.new.slot.7f25"), slotRow);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(form.build(), BorderLayout.CENTER);
        wrapper.setPreferredSize(new Dimension(460, 190));

        if (JOptionPane.showConfirmDialog(this, wrapper,
                Messages.t("p.rec.reschedule.8b24") + " " + a.getAppointmentId(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }

        String date = dateF.getText().trim();
        Object slot = slotBox.getSelectedItem();
        if (!Validator.isValidDate(date) || !Validator.isTodayOrFuture(date)) {
            showError(Messages.t("p.rec.date.must.be.today.or.later.3a90"));
            return;
        }
        if (slot == null) {
            showError(Messages.t("p.rec.no.free.slot.selected.1c72"));
            return;
        }

        if (!appointmentService.reschedule(a.getAppointmentId(), date, String.valueOf(slot))) {
            showError(Messages.t("p.rec.could.not.reschedule.9e55"));
            return;
        }

        notificationService.push(a.getPatientId(), Notification.Type.APPOINTMENT,
                "Reception moved your appointment to " + date + " at " + slot + ".",
                a.getAppointmentId());
        auditService.log(staff, "RESCHEDULE APPOINTMENT",
                "Moved " + a.getAppointmentId() + " from " + a.getDate() + " " + a.getTime()
                        + " to " + date + " " + slot);

        refresh();
        showSuccess(a.getAppointmentId() + " " + Messages.t("p.rec.moved.to.5b81")
                + " " + date + " " + slot + ".");
    }

    // ------------------------------------------------------------------

    private void confirm() {
        Appointment a = selected();
        if (a == null) return;
        if (a.getStatus() != Appointment.Status.PENDING) {
            showInfo(Messages.t("p.rec.only.pending.bookings.confirm.7c36"));
            return;
        }

        List<Ward> rooms = wardService.getAvailableByType(Ward.AssetType.CONSULTATION_ROOM);
        if (rooms.isEmpty()) {
            showWarning(Messages.t("p.rec.no.consultation.room.free.2d48"));
            return;
        }
        JComboBox<Ward> roomBox = UIComponents.comboBox(rooms.toArray(new Ward[0]));
        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.add(UIComponents.fieldLabel(Messages.t("p.rec.allocate.room.for.1f74")
                + " " + a.getAppointmentId()), BorderLayout.NORTH);
        form.add(roomBox, BorderLayout.CENTER);

        if (JOptionPane.showConfirmDialog(this, form,
                Messages.t("p.rec.confirm.and.allocate.room.c150"),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        Ward chosen = (Ward) roomBox.getSelectedItem();
        if (chosen == null) return;

        appointmentService.confirmWithRoom(a.getAppointmentId(), chosen.getWardId());
        notificationService.push(a.getPatientId(), Notification.Type.APPOINTMENT,
                "Your appointment on " + a.getDate() + " at " + a.getTime()
                        + " is confirmed in " + chosen.getName() + ".", a.getAppointmentId());
        auditService.log(staff, "CONFIRM APPOINTMENT",
                "Confirmed " + a.getAppointmentId() + " into " + chosen.getName());

        refresh();
        showSuccess(a.getAppointmentId() + " " + Messages.t("p.rec.confirmed.in.0d36")
                + " " + chosen.getName() + ".");
    }

    // ------------------------------------------------------------------

    private void cancel() {
        Appointment a = selected();
        if (a == null) return;
        if (!a.isChangeable()) {
            showError(Messages.t("p.rec.booking.already.closed.6b18"));
            return;
        }
        if (!UIHelper.confirm(this, Messages.t("p.rec.cancel.booking.4f96"),
                Messages.t("p.rec.cancel.confirm.text.8e70") + "\n\n"
                        + a.getAppointmentId() + "  ·  " + a.getDate() + " " + a.getTime()
                        + "\n" + userService.nameOf(a.getPatientId())
                        + " → " + userService.nameOf(a.getDoctorId()))) {
            return;
        }

        appointmentService.updateStatus(a.getAppointmentId(), Appointment.Status.CANCELLED);
        notificationService.push(a.getPatientId(), Notification.Type.APPOINTMENT,
                "Reception cancelled your appointment on " + a.getDate()
                        + " at " + a.getTime() + ".", a.getAppointmentId());
        notificationService.push(a.getDoctorId(), Notification.Type.APPOINTMENT,
                "Reception cancelled " + userService.nameOf(a.getPatientId())
                        + "'s appointment on " + a.getDate() + ".", a.getAppointmentId());
        auditService.log(staff, "CANCEL APPOINTMENT",
                "Cancelled " + a.getAppointmentId() + " for "
                        + userService.nameOf(a.getPatientId()));

        refresh();
        showSuccess(a.getAppointmentId() + " " + Messages.t("p.rec.was.cancelled.3f92"));
    }
}
