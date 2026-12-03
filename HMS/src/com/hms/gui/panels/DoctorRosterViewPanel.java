package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Appointment;
import com.hms.model.Doctor;
import com.hms.model.RosterEntry;
import com.hms.service.AppointmentService;
import com.hms.service.RosterService;
import com.hms.service.UserService;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/**
 * Doctor: a read-only view of the shifts their Medical Manager has rostered them
 * onto, and which of the resulting consultation slots are already booked.
 * <p>
 * The roster is owned by the Medical Manager, so this screen deliberately has no
 * edit controls - it exists so a doctor can see their own working week and the
 * demand against it.
 */
public class DoctorRosterViewPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    @Override protected String getPageTitle() { return Messages.t("page.DoctorRosterViewPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.DoctorRosterViewPanel.sub");
    }

    public DoctorRosterViewPanel(Doctor doctor) {
        RosterService rosterService = new RosterService();
        AppointmentService appointmentService = new AppointmentService();
        UserService userService = new UserService();

        List<RosterEntry> shifts = rosterService.getByDoctor(doctor.getUserId());

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);

        if (shifts.isEmpty()) {
            body.add(UIComponents.emptyState("You have no shifts rostered",
                    "Your Medical Manager"
                            + (doctor.hasManager() ? ", " + userService.nameOf(doctor.getManagerId()) + "," : "")
                            + " has not yet assigned you to any shift. Until at least one shift "
                            + "exists, patients have no bookable consultation slots with you at all."),
                    BorderLayout.CENTER);
            layoutPage(body);
            showWarning(Messages.t("p.no.shifts.assigned.patients.cannot.currently.692b"));
            return;
        }

        DefaultTableModel model = new DefaultTableModel(new String[]{
                Messages.t("p.day.0372"), Messages.t("p.shift.825a"), Messages.t("p.hours.6a7e"), Messages.t("p.slots.per.day.d47e"), Messages.t("p.upcoming.bookings.f51a")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        int totalSlots = 0;
        for (RosterEntry entry : shifts) {
            int slots = entry.getShift().getLengthHours();
            totalSlots += slots;
            model.addRow(new Object[]{entry.getDayOfWeek(), entry.getShift().getLabel(),
                    String.format("%02d:00 - %02d:00",
                            entry.getShift().getStartHour(), entry.getShift().getEndHour()),
                    slots, upcomingOn(doctor, entry.getDayOfWeek(), appointmentService)});
        }

        JTable table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.setColumnWidths(table, 130, 210, 150, 130, 160);
        body.add(scroll, BorderLayout.CENTER);

        layoutPage(body, "Each rostered hour becomes one bookable consultation slot. "
                + "Across the week you offer " + totalSlots + " slot(s). "
                + "Only your Medical Manager can change this rota.");
        showInfo("You are rostered on " + shifts.size() + " day(s) this week.");
    }

    /** Active future bookings this doctor holds that fall on the given weekday. */
    private int upcomingOn(Doctor doctor, String dayName, AppointmentService appointmentService) {
        int n = 0;
        LocalDate today = LocalDate.now();
        for (Appointment a : appointmentService.getByDoctor(doctor.getUserId())) {
            if (!a.getStatus().isActive()) continue;
            try {
                LocalDate date = LocalDate.parse(a.getDate());
                if (date.isBefore(today)) continue;
                String weekday = date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
                if (weekday.equalsIgnoreCase(dayName)) n++;
            } catch (RuntimeException ignored) {
                // A malformed stored date is simply not counted.
            }
        }
        return n;
    }
}
