package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Appointment;
import com.hms.model.Doctor;
import com.hms.model.LabRequest;
import com.hms.model.RosterEntry;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.DepartmentService;
import com.hms.service.FeedbackService;
import com.hms.service.LabRequestService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.service.WardService;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/** Doctor landing screen: today's clinic list and the doctor's own workload. */
public class DoctorDashboardPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    @Override protected String getPageTitle() { return Messages.t("page.DoctorDashboardPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.DoctorDashboardPanel.sub");
    }

    public DoctorDashboardPanel(Doctor doctor) {
        AppointmentService appointmentService = new AppointmentService();
        AssessmentService assessmentService = new AssessmentService();
        LabRequestService labRequestService = new LabRequestService();
        FeedbackService feedbackService = new FeedbackService();
        RosterService rosterService = new RosterService();
        UserService userService = new UserService();
        WardService wardService = new WardService();
        DepartmentService departmentService = new DepartmentService();

        String today = LocalDate.now().toString();
        String todayName = LocalDate.now().getDayOfWeek()
                .getDisplayName(TextStyle.FULL, Locale.ENGLISH);

        List<Appointment> mine = appointmentService.getByDoctor(doctor.getUserId());
        long pending = mine.stream()
                .filter(a -> a.getStatus() == Appointment.Status.PENDING).count();
        long pendingLab = labRequestService.getByDoctor(doctor.getUserId()).stream()
                .filter(r -> r.getStatus() != LabRequest.Status.COMPLETED
                        && r.getStatus() != LabRequest.Status.CANCELLED).count();
        long newResults = labRequestService.getByDoctor(doctor.getUserId()).stream()
                .filter(LabRequest::hasResult).count();
        double rating = feedbackService.averageRatingForDoctor(doctor.getUserId());

        List<Appointment> todays = appointmentService.getByDoctorAndDate(doctor.getUserId(), today);
        RosterEntry todayShift = rosterService.findByDoctorAndDay(doctor.getUserId(), todayName);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel stats = UIComponents.statRow(UIComponents.cards(
                UIComponents.statCard("▣", String.valueOf(todays.size()),
                        "Appointments today", Theme.NAVY),
                UIComponents.statCard("▲", String.valueOf(pending), "Awaiting my confirmation",
                        pending > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("✎", String.valueOf(
                        assessmentService.getByDoctor(doctor.getUserId()).size()),
                        "Assessments logged", Theme.MEDICAL_BLUE),
                UIComponents.statCard("◐", String.valueOf(pendingLab), "Diagnostics outstanding",
                        pendingLab > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("★", rating > 0 ? String.format("%.1f", rating) : "-",
                        "My average rating", Theme.SUCCESS)));
        stats.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(stats);
        body.add(Box.createVerticalStrut(Theme.PAD));

        // ---- today's clinic list ----
        JPanel clinicCard = UIComponents.titledCard("Today's clinic - " + todayName + ", " + today
                + (todayShift != null ? "   (" + todayShift.getShift().getLabel() + ")"
                                      : "   (not rostered today)"));

        if (todays.isEmpty()) {
            clinicCard.add(UIComponents.emptyState(
                    todayShift == null ? "You are not rostered today" : "No appointments booked today",
                    todayShift == null
                            ? "Your Medical Manager has not assigned you a shift for " + todayName
                              + ", so patients cannot book consultations with you on this weekday."
                            : "You are rostered for the " + todayShift.getShift().getLabel()
                              + " shift, but no patient has booked a slot yet."),
                    BorderLayout.CENTER);
        } else {
            DefaultTableModel model = new DefaultTableModel(new String[]{
                    Messages.t("p.time.a76d"), Messages.t("p.patient.0112"), Messages.t("p.reason.fffc"), Messages.t("p.room.cc3a"), Messages.t("p.status.ec53")}, 0) {
                private static final long serialVersionUID = 1L;
                @Override public boolean isCellEditable(int r, int c) { return false; }
            };
            for (Appointment a : todays) {
                model.addRow(new Object[]{a.getTime(),
                        userService.nameOf(a.getPatientId()),
                        a.getReason().isEmpty() ? "-" : a.getReason(),
                        a.getRoomId().isEmpty() ? "Not allocated" : wardService.nameOf(a.getRoomId()),
                        a.getStatus().getLabel()});
            }
            JTable table = new JTable(model);
            JScrollPane sp = UIComponents.scrollableTable(table);
            UIComponents.colourStatusColumn(table, 4);
            UIComponents.setColumnWidths(table, 80, 200, 260, 180, 150);
            clinicCard.add(sp, BorderLayout.CENTER);
        }
        clinicCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(clinicCard);

        String footer = "Department: " + departmentService.nameOf(doctor.getDepartmentId())
                + "   |   Supervising manager: "
                + (doctor.hasManager() ? userService.nameOf(doctor.getManagerId()) : "not yet assigned")
                + "   |   Weekly shifts: " + rosterService.getByDoctor(doctor.getUserId()).size();
        layoutPage(body, footer);

        if (pending > 0) {
            showWarning(pending + " appointment(s) are waiting for you to confirm them under "
                    + "My Appointments.");
        } else if (newResults > 0) {
            showInfo(newResults + " of your diagnostic requests have results available under "
                    + "Lab / Imaging.");
        } else {
            showInfo("Good morning, " + doctor.getFullName() + ".");
        }
    }
}
