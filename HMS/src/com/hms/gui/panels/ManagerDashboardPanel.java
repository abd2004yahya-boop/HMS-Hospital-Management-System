package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Appointment;
import com.hms.model.Billing;
import com.hms.model.Doctor;
import com.hms.model.MedicalManager;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.BillingService;
import com.hms.service.DepartmentService;
import com.hms.service.FeedbackService;
import com.hms.service.RosterService;
import com.hms.service.UserService;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.util.List;

/** Medical Manager landing screen: departmental oversight at a glance. */
public class ManagerDashboardPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final MedicalManager manager;

    @Override protected String getPageTitle() { return Messages.t("page.ManagerDashboardPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.ManagerDashboardPanel.sub");
    }

    public ManagerDashboardPanel(MedicalManager manager) {
        this.manager = manager;

        DepartmentService departmentService = new DepartmentService();
        UserService userService = new UserService();
        RosterService rosterService = new RosterService();
        BillingService billingService = new BillingService();
        AssessmentService assessmentService = new AssessmentService();
        AppointmentService appointmentService = new AppointmentService();
        FeedbackService feedbackService = new FeedbackService();

        List<Doctor> myDoctors = userService.getDoctorsByManager(manager.getUserId());
        List<Billing> bills = billingService.getAll();
        double total = billingService.totalOf(bills, false);
        double collected = billingService.totalOf(bills, true);

        long completedAppts = appointmentService.getAll().stream()
                .filter(a -> a.getStatus() == Appointment.Status.COMPLETED).count();
        long unrostered = userService.getActiveDoctors().stream()
                .filter(d -> !rosterService.hasAnyShift(d.getUserId())).count();

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel rowOne = UIComponents.statRow(UIComponents.cards(
                UIComponents.statCard("▦", String.valueOf(departmentService.count()),
                        "Departments", Theme.MEDICAL_BLUE),
                UIComponents.statCard("✚", String.valueOf(myDoctors.size()),
                        "Doctors I supervise", Theme.MEDICAL_BLUE),
                UIComponents.statCard("▥", String.valueOf(rosterService.count()),
                        "Shifts rostered", Theme.NAVY),
                UIComponents.statCard("▲", String.valueOf(unrostered), "Doctors with no shift",
                        unrostered > 0 ? Theme.WARNING : Theme.SUCCESS)));

        JPanel rowTwo = UIComponents.statRow(UIComponents.cards(
                UIComponents.statCard("✎", String.valueOf(assessmentService.count()),
                        "Assessments logged", Theme.MEDICAL_BLUE),
                UIComponents.statCard("▣", String.valueOf(completedAppts),
                        "Consultations completed", Theme.NAVY),
                UIComponents.statCard("▤", String.format("RM %,.0f", total),
                        "Total billed", Theme.NAVY),
                UIComponents.statCard("★", feedbackService.averageFacilityRating() > 0
                                ? String.format("%.1f", feedbackService.averageFacilityRating()) : "-",
                        "Avg clinic rating", Theme.SUCCESS)));

        rowOne.setAlignmentX(Component.LEFT_ALIGNMENT);
        rowTwo.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(rowOne);
        body.add(Box.createVerticalStrut(Theme.GAP));
        body.add(rowTwo);
        body.add(Box.createVerticalStrut(Theme.PAD));

        // ---- the manager's own team ----
        DefaultTableModel teamModel = new DefaultTableModel(new String[]{
                Messages.t("p.doctor.cbb6"), Messages.t("p.specialty.faf0"), Messages.t("p.department.1d17"), Messages.t("p.shifts.week.fed5"), Messages.t("p.assessments.67a6"), Messages.t("p.rating.dda9")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (Doctor d : myDoctors) {
            double rating = feedbackService.averageRatingForDoctor(d.getUserId());
            teamModel.addRow(new Object[]{d.getFullName(),
                    d.getSpecialty().isEmpty() ? "-" : d.getSpecialty(),
                    departmentService.nameOf(d.getDepartmentId()),
                    rosterService.getByDoctor(d.getUserId()).size(),
                    assessmentService.getByDoctor(d.getUserId()).size(),
                    rating > 0 ? String.format("%.1f / 5", rating) : "No ratings yet"});
        }

        JPanel teamCard = UIComponents.titledCard(Messages.t("p.doctors.reporting.to.me.f586"));
        if (myDoctors.isEmpty()) {
            teamCard.add(UIComponents.emptyState("No doctors assigned to you yet",
                    "Admin Staff assigns doctors to a supervising Medical Manager from the "
                            + "Doctor Assignments screen. Once that is done, your team appears here."),
                    BorderLayout.CENTER);
        } else {
            JTable teamTable = new JTable(teamModel);
            JScrollPane sp = UIComponents.scrollableTable(teamTable);
            UIComponents.setColumnWidths(teamTable, 190, 160, 150, 100, 110, 120);
            teamCard.add(sp, BorderLayout.CENTER);
        }
        teamCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(teamCard);

        String note = String.format(
                "Collection rate across the hospital: RM %,.2f collected of RM %,.2f billed (%s).",
                collected, total,
                total > 0 ? String.format("%.1f%%", (collected / total) * 100) : "no bills yet");
        layoutPage(body, note);

        if (unrostered > 0) {
            showWarning(unrostered + " active doctor(s) have no shifts at all, so patients cannot "
                    + "book any appointment with them. Open Doctor Roster to fix this.");
        } else {
            showInfo("Welcome back, " + manager.getFullName() + ".");
        }
    }
}
