package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Doctor;
import com.hms.model.MedicalManager;
import com.hms.model.RosterEntry;
import com.hms.service.AppointmentService;
import com.hms.service.DepartmentService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.List;

/**
 * Medical Manager: "Design and modify operational shift rosters for doctors."
 * <p>
 * The roster is displayed as a weekly grid - one row per doctor, one column per
 * day - because that is how a rota is actually read. It is not a decorative
 * screen: {@code AppointmentService.availableSlotsFor()} generates a patient's
 * bookable consultation slots directly from these shifts, so a doctor with no
 * Tuesday shift simply has no Tuesday slots for a patient to book.
 * <p>
 * "One shift per doctor per day" is enforced as an upsert in
 * {@code RosterService.assignShift()}, so re-assigning a day replaces the
 * existing entry rather than creating a duplicate.
 */
public class DoctorRosterPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final RosterService rosterService = new RosterService();
    private final UserService userService = new UserService();
    private final DepartmentService departmentService = new DepartmentService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final MedicalManager manager;

    private final DefaultTableModel model;
    private final JTable table;
    private final JComboBox<Doctor> doctorBox;
    private final JComboBox<String> dayBox;
    private final JComboBox<RosterEntry.Shift> shiftBox;
    private final JCheckBox myTeamOnly = new JCheckBox("Only doctors I supervise");

    @Override protected String getPageTitle() { return Messages.t("page.DoctorRosterPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.DoctorRosterPanel.sub");
    }

    public DoctorRosterPanel(MedicalManager manager) {
        this.manager = manager;

        String[] columns = new String[RosterService.DAYS.size() + 3];
        columns[0] = "Doctor ID";
        columns[1] = "Doctor";
        columns[2] = "Department";
        for (int i = 0; i < RosterService.DAYS.size(); i++) {
            columns[i + 3] = RosterService.DAYS.get(i).substring(0, 3);
        }

        model = new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.hideColumn(table, 0);
        UIComponents.setColumnWidths(table, 0, 175, 140, 78, 78, 78, 78, 78, 78, 78);

        doctorBox = UIComponents.comboBox(
                userService.getActiveDoctors().toArray(new Doctor[0]));
        dayBox = UIComponents.comboBox(RosterService.DAYS.toArray(new String[0]));
        shiftBox = UIComponents.comboBox(RosterEntry.Shift.values());
        myTeamOnly.setOpaque(false);
        myTeamOnly.setFont(Theme.FONT_BASE);

        JButton assignBtn = UIComponents.primaryButton(Messages.t("p.assign.update.shift.d3fd"));
        JButton clearDayBtn = UIComponents.dangerButton(Messages.t("p.clear.that.day.817e"));
        JButton weekBtn = UIComponents.accentButton(Messages.t("p.assign.mon.fri.472a"));
        JButton clearAllBtn = UIComponents.dangerButton(Messages.t("p.clear.whole.week.334d"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.doctor.7c8c")));
        toolbar.add(doctorBox);
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.day.4cdf")));
        toolbar.add(dayBox);
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.shift.3404")));
        toolbar.add(shiftBox);
        toolbar.add(assignBtn);
        toolbar.add(clearDayBtn);
        toolbar.add(UIComponents.gap(12));
        toolbar.add(weekBtn);
        toolbar.add(clearAllBtn);
        toolbar.add(UIComponents.gap(12));
        toolbar.add(myTeamOnly);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        refresh();

        myTeamOnly.addActionListener(e -> refresh());
        assignBtn.addActionListener(e -> assignOne());
        clearDayBtn.addActionListener(e -> clearOne());
        weekBtn.addActionListener(e -> assignWeekdays());
        clearAllBtn.addActionListener(e -> clearWeek());

        layoutPage(body, "Morning covers 08:00-16:00, Evening 16:00-22:00 and Night 22:00-08:00. "
                + "Each rostered hour becomes one bookable consultation slot for patients. "
                + "Removing a shift that already has bookings is blocked.");

        if (userService.getActiveDoctors().isEmpty()) {
            showWarning(Messages.t("p.there.are.no.active.doctor.accounts.50ea"));
        }
    }

    // ---------------- table ----------------

    private void refresh() {
        model.setRowCount(0);
        List<Doctor> doctors = myTeamOnly.isSelected()
                ? userService.getDoctorsByManager(manager.getUserId())
                : userService.getActiveDoctors();

        int totalShifts = 0;
        int withoutAny = 0;
        for (Doctor d : doctors) {
            Object[] row = new Object[RosterService.DAYS.size() + 3];
            row[0] = d.getUserId();
            row[1] = d.getFullName();
            row[2] = departmentService.nameOf(d.getDepartmentId());
            int shifts = 0;
            for (int i = 0; i < RosterService.DAYS.size(); i++) {
                RosterEntry entry = rosterService.findByDoctorAndDay(
                        d.getUserId(), RosterService.DAYS.get(i));
                if (entry == null) {
                    row[i + 3] = "-";
                } else {
                    row[i + 3] = shortLabel(entry.getShift());
                    shifts++;
                }
            }
            if (shifts == 0) withoutAny++;
            totalShifts += shifts;
            model.addRow(row);
        }

        if (doctors.isEmpty()) {
            showInfo(myTeamOnly.isSelected()
                    ? "No doctors are assigned to you yet."
                    : "No active doctors to roster.");
        } else if (withoutAny > 0) {
            showWarning(withoutAny + " doctor(s) below have no shifts at all, so patients cannot "
                    + "book with them. " + totalShifts + " shift(s) rostered in total.");
        } else {
            showSuccess("Every doctor shown has at least one shift. "
                    + totalShifts + " shift(s) rostered in total.");
        }
    }

    private static String shortLabel(RosterEntry.Shift shift) {
        switch (shift) {
            case MORNING: return "AM 08-16";
            case EVENING: return "PM 16-22";
            case NIGHT:   return "Night 22-08";
            default:      return shift.name();
        }
    }

    /** @return the doctor selected in the table, falling back to the drop-down. */
    private Doctor targetDoctor() {
        int viewRow = table.getSelectedRow();
        if (viewRow >= 0) {
            String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
            com.hms.model.User u = userService.findById(id);
            if (u instanceof Doctor) return (Doctor) u;
        }
        Doctor fromBox = (Doctor) doctorBox.getSelectedItem();
        if (fromBox == null) {
            showError(Messages.t("p.there.are.no.doctors.to.roster.9b60"));
        }
        return fromBox;
    }

    // ---------------- actions ----------------

    private void assignOne() {
        Doctor d = targetDoctor();
        if (d == null) return;
        String day = (String) dayBox.getSelectedItem();
        RosterEntry.Shift shift = (RosterEntry.Shift) shiftBox.getSelectedItem();

        RosterEntry existing = rosterService.findByDoctorAndDay(d.getUserId(), day);
        boolean replacing = existing != null && existing.getShift() != shift;
        if (replacing && !confirmShiftChange(d, day, existing.getShift(), shift)) return;

        rosterService.assignShift(d.getUserId(), day, shift);
        refresh();
        showSuccess(d.getFullName() + " is rostered on " + day + ", " + shift.getLabel()
                + " (" + shift.getLengthHours() + " bookable slots).");
    }

    private boolean confirmShiftChange(Doctor d, String day,
                                       RosterEntry.Shift from, RosterEntry.Shift to) {
        int affected = bookingsOn(d, day);
        if (affected == 0) return true;
        return UIHelper.confirm(this, "Change an existing shift",
                d.getFullName() + " already works " + from.getLabel() + " on " + day + ",\n"
                        + "and has " + affected + " active booking(s) on that weekday.\n\n"
                        + "Changing the shift to " + to.getLabel() + " does not move those\n"
                        + "bookings; they keep their agreed times. Continue?");
    }

    private void clearOne() {
        Doctor d = targetDoctor();
        if (d == null) return;
        String day = (String) dayBox.getSelectedItem();

        if (rosterService.findByDoctorAndDay(d.getUserId(), day) == null) {
            showInfo(d.getFullName() + " has no shift on " + day + " to remove.");
            return;
        }
        int affected = bookingsOn(d, day);
        if (affected > 0) {
            UIHelper.warn(this, "That shift cannot be removed yet.\n\n"
                    + d.getFullName() + " has " + affected + " active booking(s) on a "
                    + day + ".\nRemoving the shift would leave those patients holding an\n"
                    + "appointment at a time the doctor no longer works.\n\n"
                    + "Ask the patients to reschedule, or cancel those bookings first.");
            showWarning("Cannot clear " + day + ": " + affected + " active booking(s) depend on it.");
            return;
        }
        if (!UIHelper.confirm(this, "Clear shift",
                "Remove " + d.getFullName() + "'s " + day + " shift?\n\n"
                        + "Patients will no longer be able to book any slot with them on a "
                        + day + ".")) {
            return;
        }
        rosterService.deleteShift(d.getUserId(), day);
        refresh();
        showSuccess(d.getFullName() + "'s " + day + " shift was removed.");
    }

    private void assignWeekdays() {
        Doctor d = targetDoctor();
        if (d == null) return;
        RosterEntry.Shift shift = (RosterEntry.Shift) shiftBox.getSelectedItem();
        if (!UIHelper.confirm(this, "Assign a full working week",
                "Roster " + d.getFullName() + " onto the " + shift.getLabel() + " shift\n"
                        + "for Monday through Friday?\n\n"
                        + "Any existing shift on those days will be replaced.")) {
            return;
        }
        for (int i = 0; i < 5; i++) {
            rosterService.assignShift(d.getUserId(), RosterService.DAYS.get(i), shift);
        }
        refresh();
        showSuccess(d.getFullName() + " is now rostered Monday to Friday on the "
                + shift.getLabel() + " shift.");
    }

    private void clearWeek() {
        Doctor d = targetDoctor();
        if (d == null) return;
        List<RosterEntry> existing = rosterService.getByDoctor(d.getUserId());
        if (existing.isEmpty()) {
            showInfo(d.getFullName() + " has no shifts to clear.");
            return;
        }
        int active = appointmentService.countActiveForUser(d.getUserId());
        if (active > 0) {
            UIHelper.warn(this, "The whole week cannot be cleared.\n\n"
                    + d.getFullName() + " has " + active + " active booking(s).\n"
                    + "Clearing every shift would leave those patients with appointments at\n"
                    + "times the doctor no longer works.\n\n"
                    + "Handle those bookings first, or clear individual days that are free.");
            showWarning("Cannot clear the week: " + active + " active booking(s) exist.");
            return;
        }
        if (!UIHelper.confirm(this, "Clear whole week",
                "Remove all " + existing.size() + " of " + d.getFullName() + "'s shifts?\n\n"
                        + "Patients will not be able to book with them at all until new shifts "
                        + "are assigned.")) {
            return;
        }
        int removed = rosterService.deleteAllForDoctor(d.getUserId());
        refresh();
        showSuccess(removed + " shift(s) removed for " + d.getFullName() + ".");
    }

    /** Active bookings this doctor holds that fall on the given weekday. */
    private int bookingsOn(Doctor d, String dayName) {
        int n = 0;
        for (com.hms.model.Appointment a : appointmentService.getByDoctor(d.getUserId())) {
            if (!a.getStatus().isActive()) continue;
            try {
                String weekday = java.time.LocalDate.parse(a.getDate()).getDayOfWeek()
                        .getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH);
                if (weekday.equalsIgnoreCase(dayName)) n++;
            } catch (RuntimeException ignored) {
                // A malformed stored date simply does not count towards the total.
            }
        }
        return n;
    }
}
