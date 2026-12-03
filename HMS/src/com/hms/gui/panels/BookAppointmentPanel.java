package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Appointment;
import com.hms.model.Department;
import com.hms.model.Doctor;
import com.hms.model.Patient;
import com.hms.model.RosterEntry;
import com.hms.service.AppointmentService;
import com.hms.service.DepartmentService;
import com.hms.service.FeedbackService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.service.WardService;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/**
 * Patient: "Browse available slots of doctors' consultations and book / reschedule
 * / cancel booking."
 * <p>
 * The slot list is not a fixed timetable. It is generated from the shift the
 * Medical Manager rostered that doctor onto for that particular day of the week,
 * with any hour another patient has already taken removed - so the times offered
 * are genuinely bookable. Choosing a department first narrows the doctor list to
 * that specialty.
 */
public class BookAppointmentPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AppointmentService appointmentService = new AppointmentService();
    private final UserService userService = new UserService();
    private final DepartmentService departmentService = new DepartmentService();
    private final RosterService rosterService = new RosterService();
    private final WardService wardService = new WardService();
    private final FeedbackService feedbackService = new FeedbackService();
    private final Patient patient;

    private final DefaultTableModel model;
    private final JTable table;
    private final JComboBox<Department> departmentBox;
    private final JComboBox<Doctor> doctorBox;
    private final JTextField dateField = UIComponents.textField(10);
    private final JComboBox<String> timeBox = UIComponents.comboBox(new String[0]);
    private final JTextField reasonField = UIComponents.textField(22);
    private final JLabel rosterHint = UIComponents.mutedLabel(" ");

    @Override protected String getPageTitle() { return Messages.t("page.BookAppointmentPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.BookAppointmentPanel.sub");
    }

    public BookAppointmentPanel(Patient patient) {
        this.patient = patient;

        List<Department> departments = departmentService.getAll();
        Department[] deptOptions = new Department[departments.size() + 1];
        deptOptions[0] = null; // "any specialty"
        for (int i = 0; i < departments.size(); i++) deptOptions[i + 1] = departments.get(i);

        departmentBox = UIComponents.comboBox(deptOptions);
        departmentBox.setRenderer(new DepartmentRenderer());
        doctorBox = UIComponents.comboBox(new Doctor[0]);
        doctorBox.setRenderer(new DoctorRenderer());
        dateField.setToolTipText(Messages.t("p.format.yyyy.mm.dd.2b05"));
        dateField.setText(LocalDate.now().plusDays(1).toString());

        JButton showSlotsBtn = UIComponents.accentButton(Messages.t("p.show.available.slots.804c"));
        JButton bookBtn = UIComponents.primaryButton(Messages.t("p.book.this.slot.b86d"));
        JButton rescheduleBtn = UIComponents.secondaryButton(Messages.t("p.reschedule.selected.5994"));
        JButton cancelBtn = UIComponents.dangerButton(Messages.t("p.cancel.selected.a288"));

        JPanel row1 = UIComponents.toolbar();
        row1.add(UIComponents.fieldLabel(Messages.t("p.specialty.226f")));
        row1.add(departmentBox);
        row1.add(UIComponents.fieldLabel(Messages.t("p.doctor.7c8c")));
        row1.add(doctorBox);
        row1.add(UIComponents.fieldLabel(Messages.t("p.date.0d8d")));
        row1.add(dateField);
        row1.add(showSlotsBtn);

        JPanel row2 = UIComponents.toolbar();
        row2.add(UIComponents.fieldLabel(Messages.t("p.time.421b")));
        row2.add(timeBox);
        row2.add(UIComponents.fieldLabel(Messages.t("p.reason.optional.1b3e")));
        row2.add(reasonField);
        row2.add(bookBtn);
        row2.add(UIComponents.gap(16));
        row2.add(rescheduleBtn);
        row2.add(cancelBtn);

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        controls.setLayout(new javax.swing.BoxLayout(controls, javax.swing.BoxLayout.Y_AXIS));
        row1.setAlignmentX(Component.LEFT_ALIGNMENT);
        row2.setAlignmentX(Component.LEFT_ALIGNMENT);
        rosterHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        controls.add(row1);
        controls.add(row2);
        controls.add(rosterHint);

        model = new DefaultTableModel(new String[]{
                Messages.t("p.id.b718"), Messages.t("p.status.ec53"), Messages.t("p.date.4474"), Messages.t("p.time.a76d"), Messages.t("p.doctor.cbb6"), Messages.t("p.specialty.faf0"), Messages.t("p.room.cc3a"), Messages.t("p.reason.fffc")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.colourStatusColumn(table, 1);
        UIComponents.setColumnWidths(table, 64, 160, 96, 70, 180, 150, 165, 230);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(controls, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        reloadDoctors();
        refresh();

        departmentBox.addActionListener(e -> reloadDoctors());
        doctorBox.addActionListener(e -> updateRosterHint());
        showSlotsBtn.addActionListener(e -> loadSlots());
        bookBtn.addActionListener(e -> book());
        rescheduleBtn.addActionListener(e -> reschedule());
        cancelBtn.addActionListener(e -> cancel());

        layoutPage(body, "Slots come from the doctor's rostered shift for that weekday, and times "
                + "already taken are hidden. To reschedule, select a booking below, enter a new "
                + "date, press \"Show available slots\", then press Reschedule.");
    }

    // ---------------- doctor / slot selection ----------------

    private void reloadDoctors() {
        doctorBox.removeAllItems();
        Department dept = (Department) departmentBox.getSelectedItem();
        List<Doctor> doctors = (dept == null)
                ? userService.getActiveDoctors()
                : userService.getDoctorsByDepartment(dept.getDepartmentId());
        for (Doctor d : doctors) doctorBox.addItem(d);

        timeBox.removeAllItems();
        if (doctors.isEmpty()) {
            rosterHint.setText(dept == null
                    ? "There are no active doctors in the system yet."
                    : "No doctors are currently assigned to the " + dept.getName() + " department.");
        } else {
            updateRosterHint();
        }
    }

    private void updateRosterHint() {
        Doctor d = (Doctor) doctorBox.getSelectedItem();
        if (d == null) {
            rosterHint.setText(" ");
            return;
        }
        List<RosterEntry> shifts = rosterService.getByDoctor(d.getUserId());
        if (shifts.isEmpty()) {
            rosterHint.setText("<html><span style='color:#A96A05;'>"
                    + d.getFullName() + " has no shifts rostered, so no slots can be booked.</span></html>");
            return;
        }
        StringBuilder sb = new StringBuilder("Works: ");
        for (int i = 0; i < shifts.size(); i++) {
            if (i > 0) sb.append(",  ");
            sb.append(shifts.get(i).getDayOfWeek().substring(0, 3))
              .append(' ').append(shifts.get(i).getShift().getLabel());
        }
        double rating = feedbackService.averageRatingForDoctor(d.getUserId());
        if (rating > 0) sb.append("   |   Patient rating: ").append(String.format("%.1f / 5", rating));
        rosterHint.setText(sb.toString());
    }

    private void loadSlots() {
        timeBox.removeAllItems();
        Doctor d = (Doctor) doctorBox.getSelectedItem();
        String date = dateField.getText().trim();

        if (d == null) {
            showError(Messages.t("p.select.a.doctor.first.8907"));
            return;
        }
        if (!Validator.isValidDate(date)) {
            showError("Enter the date as YYYY-MM-DD, for example "
                    + LocalDate.now().plusDays(1) + ".");
            return;
        }
        if (!Validator.isTodayOrFuture(date)) {
            showError(Messages.t("p.you.cannot.book.a.date.in.cd11"));
            return;
        }
        if (LocalDate.parse(date).isAfter(LocalDate.now().plusMonths(6))) {
            showError(Messages.t("p.appointments.can.only.be.booked.up.96b3"));
            return;
        }

        String weekday = LocalDate.parse(date).getDayOfWeek()
                .getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        List<String> all = appointmentService.allSlotsFor(d.getUserId(), date);
        if (all.isEmpty()) {
            showWarning(d.getFullName() + " is not rostered on a " + weekday
                    + ", so there are no slots that day. Try another date.");
            return;
        }
        List<String> free = appointmentService.availableSlotsFor(d.getUserId(), date);
        if (free.isEmpty()) {
            showWarning("All " + all.size() + " of " + d.getFullName() + "'s slots on " + date
                    + " are already booked. Please choose another date.");
            return;
        }
        for (String s : free) timeBox.addItem(s);
        showSuccess(free.size() + " of " + all.size() + " slot(s) free on " + weekday + " "
                + date + " - choose a time and press Book.");
    }

    // ---------------- table ----------------

    private void refresh() {
        model.setRowCount(0);
        List<Appointment> mine = appointmentService.getByPatient(patient.getUserId());
        for (Appointment a : mine) {
            Doctor d = doctorOf(a.getDoctorId());
            model.addRow(new Object[]{a.getAppointmentId(), a.getStatus().getLabel(),
                    a.getDate(), a.getTime(),
                    userService.nameOf(a.getDoctorId()),
                    d == null ? "-" : departmentService.nameOf(d.getDepartmentId()),
                    a.getRoomId().isEmpty() ? "To be allocated" : wardService.nameOf(a.getRoomId()),
                    a.getReason().isEmpty() ? "-" : a.getReason()});
        }
        if (mine.isEmpty()) {
            showInfo(Messages.t("p.you.have.no.appointments.yet.pick.f0e4"));
        }
    }

    private Doctor doctorOf(String doctorId) {
        com.hms.model.User u = userService.findById(doctorId);
        return (u instanceof Doctor) ? (Doctor) u : null;
    }

    private Appointment selected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.select.one.of.your.appointments.in.1f0e"));
            return null;
        }
        Appointment a = appointmentService.findById(
                (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0));
        if (a == null) showError(Messages.t("p.that.appointment.no.longer.exists.794c"));
        return a;
    }

    // ---------------- actions ----------------

    private void book() {
        Doctor d = (Doctor) doctorBox.getSelectedItem();
        String date = dateField.getText().trim();
        String time = (String) timeBox.getSelectedItem();
        String reason = reasonField.getText().trim();

        if (d == null) {
            showError(Messages.t("p.select.a.doctor.first.8907"));
            return;
        }
        if (!Validator.isTodayOrFuture(date)) {
            showError(Messages.t("p.enter.a.valid.date.of.today.6bb9"));
            return;
        }
        if (time == null) {
            showError(Messages.t("p.press.show.available.slots.and.choose.59fb"));
            return;
        }
        if (reason.length() > 120) {
            showError(Messages.t("p.please.keep.the.reason.under.120.bbdb"));
            return;
        }
        // Re-check at the moment of booking: another patient may have taken the slot
        // since the list was last refreshed.
        if (appointmentService.hasConflict(d.getUserId(), date, time)) {
            showError(Messages.t("p.that.slot.has.just.been.taken.f149"));
            loadSlots();
            return;
        }
        if (alreadyBookedSameTime(date, time)) {
            showError("You already hold an appointment at " + time + " on " + date + ".");
            return;
        }

        Appointment a = new Appointment(appointmentService.nextId(), patient.getUserId(),
                d.getUserId(), date, time, Appointment.Status.PENDING, "", reason);
        appointmentService.add(a);

        reasonField.setText("");
        loadSlots();
        refresh();
        showSuccess("Appointment " + a.getAppointmentId() + " requested with " + d.getFullName()
                + " on " + date + " at " + time + ". " + d.getFullName().split(" ")[0]
                + " will confirm it and a consultation room will be allocated.");
    }

    private boolean alreadyBookedSameTime(String date, String time) {
        for (Appointment a : appointmentService.getByPatient(patient.getUserId())) {
            if (a.getStatus().isActive() && a.getDate().equals(date) && a.getTime().equals(time)) {
                return true;
            }
        }
        return false;
    }

    private void reschedule() {
        Appointment a = selected();
        if (a == null) return;
        if (!a.isChangeable()) {
            showError("A " + a.getStatus().getLabel().toLowerCase()
                    + " appointment cannot be rescheduled. Book a new one instead.");
            return;
        }

        String newDate = dateField.getText().trim();
        String newTime = (String) timeBox.getSelectedItem();
        if (!Validator.isTodayOrFuture(newDate)) {
            showError(Messages.t("p.enter.the.new.date.as.yyyy.7092"));
            return;
        }
        if (newTime == null) {
            showError(Messages.t("p.press.show.available.slots.for.the.5482"));
            return;
        }
        if (newDate.equals(a.getDate()) && newTime.equals(a.getTime())) {
            showInfo(Messages.t("p.that.is.already.the.appointment.s.a4b5"));
            return;
        }
        // The slot list was generated for whichever doctor is selected above, which
        // may not be the doctor on this booking. Validate against the real doctor.
        List<String> validSlots = appointmentService.availableSlotsFor(
                a.getDoctorId(), newDate, a.getAppointmentId());
        if (!validSlots.contains(newTime)) {
            showError(userService.nameOf(a.getDoctorId()) + " does not have a free "
                    + newTime + " slot on " + newDate + ". Select that doctor above and press "
                    + "\"Show available slots\" to see their real availability.");
            return;
        }

        if (!UIHelper.confirm(this, "Reschedule appointment",
                "Move your appointment with " + userService.nameOf(a.getDoctorId()) + "\n"
                        + "from " + a.getDate() + " at " + a.getTime() + "\n"
                        + "to " + newDate + " at " + newTime + "?\n\n"
                        + "The booking returns to \"Awaiting confirmation\" so the doctor can\n"
                        + "approve the new time, and any room already allocated is released.")) {
            return;
        }

        appointmentService.reschedule(a.getAppointmentId(), newDate, newTime);
        refresh();
        loadSlots();
        showSuccess("Appointment " + a.getAppointmentId() + " moved to " + newDate + " at "
                + newTime + ", awaiting the doctor's confirmation.");
    }

    private void cancel() {
        Appointment a = selected();
        if (a == null) return;
        if (a.getStatus() == Appointment.Status.CANCELLED) {
            showInfo(Messages.t("p.that.appointment.is.already.cancelled.3460"));
            return;
        }
        if (a.getStatus() == Appointment.Status.COMPLETED) {
            showError(Messages.t("p.a.completed.visit.cannot.be.cancelled.75f9"));
            return;
        }
        if (!UIHelper.confirm(this, "Cancel appointment",
                "Cancel your appointment with " + userService.nameOf(a.getDoctorId()) + "\n"
                        + "on " + a.getDate() + " at " + a.getTime() + "?\n\n"
                        + "The slot will be released for another patient.\n"
                        + "THIS CANNOT BE UNDONE - you would need to book a new appointment.")) {
            return;
        }
        appointmentService.updateStatus(a.getAppointmentId(), Appointment.Status.CANCELLED);
        refresh();
        loadSlots();
        showSuccess("Appointment " + a.getAppointmentId() + " cancelled and the slot released.");
    }

    // ---------------- renderers ----------------

    private static class DepartmentRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean selected, boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value == null) setText("Any specialty");
            else if (value instanceof Department) setText(((Department) value).getName());
            return this;
        }
    }

    private class DoctorRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean selected, boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value instanceof Doctor) {
                Doctor d = (Doctor) value;
                setText(d.getFullName()
                        + (d.getSpecialty().isEmpty() ? "" : "  -  " + d.getSpecialty()));
            }
            return this;
        }
    }
}
