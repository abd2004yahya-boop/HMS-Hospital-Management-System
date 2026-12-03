package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Appointment;
import com.hms.model.Assessment;
import com.hms.model.LabRequest;
import com.hms.model.Patient;
import com.hms.model.Prescription;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.BillingService;
import com.hms.service.FeedbackService;
import com.hms.service.LabRequestService;
import com.hms.service.PrescriptionService;
import com.hms.service.UserService;
import com.hms.service.WardService;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Patient landing screen: their next visit, their records and what they owe. */
public class PatientDashboardPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    @Override protected String getPageTitle() { return Messages.t("page.PatientDashboardPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.PatientDashboardPanel.sub");
    }

    public PatientDashboardPanel(Patient patient) {
        AppointmentService appointmentService = new AppointmentService();
        PrescriptionService prescriptionService = new PrescriptionService();
        AssessmentService assessmentService = new AssessmentService();
        BillingService billingService = new BillingService();
        LabRequestService labRequestService = new LabRequestService();
        FeedbackService feedbackService = new FeedbackService();
        UserService userService = new UserService();
        WardService wardService = new WardService();

        List<Appointment> mine = appointmentService.getByPatient(patient.getUserId());
        List<Assessment> assessments = assessmentService.getByPatient(patient.getUserId());
        List<Prescription> prescriptions = prescriptionService.getByPatient(patient.getUserId());
        double outstanding = billingService.outstandingFor(patient.getUserId());

        long awaitingFeedback = mine.stream()
                .filter(a -> a.getStatus() == Appointment.Status.COMPLETED)
                .filter(a -> !feedbackService.feedbackExistsFor(a.getAppointmentId()))
                .count();
        long resultsReady = labRequestService.getByPatient(patient.getUserId()).stream()
                .filter(LabRequest::hasResult).count();

        // Upcoming = active bookings dated today or later, earliest first.
        List<Appointment> upcoming = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (Appointment a : mine) {
            if (!a.getStatus().isActive()) continue;
            try {
                if (!LocalDate.parse(a.getDate()).isBefore(today)) upcoming.add(a);
            } catch (RuntimeException ignored) {
                // A malformed stored date is simply not treated as upcoming.
            }
        }
        upcoming.sort(Comparator.comparing(Appointment::getDate)
                .thenComparing(Appointment::getTime));

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        // ---- next appointment banner ----
        JPanel nextCard = UIComponents.titledCard(Messages.t("p.your.next.appointment.6330"));
        if (upcoming.isEmpty()) {
            JLabel none = new JLabel(Messages.t("p.you.have.no.upcoming.appointments.use.f5dd"));
            none.setFont(Theme.FONT_BASE);
            none.setForeground(Theme.TEXT_MUTED);
            nextCard.add(none, BorderLayout.CENTER);
        } else {
            Appointment next = upcoming.get(0);
            String room = next.getRoomId().isEmpty()
                    ? "room to be allocated when the doctor confirms"
                    : wardService.nameOf(next.getRoomId());
            JLabel line = new JLabel("<html><span style='font-size:15px;'><b>"
                    + next.getDate() + " at " + next.getTime() + "</b></span> &nbsp; with "
                    + userService.nameOf(next.getDoctorId())
                    + "<br><span style='color:#6A7885;'>" + next.getStatus().getLabel()
                    + " &nbsp;|&nbsp; " + room + "</span></html>");
            line.setFont(Theme.FONT_BASE);
            nextCard.add(line, BorderLayout.CENTER);
        }
        nextCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        nextCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
        body.add(nextCard);
        body.add(Box.createVerticalStrut(Theme.GAP));

        // ---- KPI tiles ----
        JPanel stats = UIComponents.statRow(UIComponents.cards(
                UIComponents.statCard("▣", String.valueOf(upcoming.size()),
                        "Upcoming appointments", Theme.NAVY),
                UIComponents.statCard("☰", String.valueOf(assessments.size()),
                        "Consultation records", Theme.MEDICAL_BLUE),
                UIComponents.statCard("✔", String.valueOf(prescriptions.size()),
                        "Prescriptions", Theme.MEDICAL_BLUE),
                UIComponents.statCard("◐", String.valueOf(resultsReady),
                        "Test results ready", resultsReady > 0 ? Theme.INFO : Theme.TEXT_MUTED),
                UIComponents.statCard("▤", String.format("RM %,.2f", outstanding),
                        "Outstanding balance",
                        outstanding > 0 ? Theme.WARNING : Theme.SUCCESS)));
        stats.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(stats);
        body.add(Box.createVerticalStrut(Theme.PAD));

        // ---- upcoming table ----
        JPanel apptCard = UIComponents.titledCard(Messages.t("p.all.upcoming.appointments.aec7"));
        if (upcoming.isEmpty()) {
            apptCard.add(UIComponents.emptyState("Nothing booked",
                    "When you book an appointment it will appear here, together with the "
                            + "consultation room allocated to you once the doctor confirms it."),
                    BorderLayout.CENTER);
        } else {
            DefaultTableModel model = new DefaultTableModel(new String[]{
                    Messages.t("p.date.4474"), Messages.t("p.time.a76d"), Messages.t("p.doctor.cbb6"), Messages.t("p.reason.fffc"), Messages.t("p.room.cc3a"), Messages.t("p.status.ec53")}, 0) {
                private static final long serialVersionUID = 1L;
                @Override public boolean isCellEditable(int r, int c) { return false; }
            };
            for (Appointment a : upcoming) {
                model.addRow(new Object[]{a.getDate(), a.getTime(),
                        userService.nameOf(a.getDoctorId()),
                        a.getReason().isEmpty() ? "-" : a.getReason(),
                        a.getRoomId().isEmpty() ? "To be allocated" : wardService.nameOf(a.getRoomId()),
                        a.getStatus().getLabel()});
            }
            JTable table = new JTable(model);
            JScrollPane sp = UIComponents.scrollableTable(table);
            UIComponents.colourStatusColumn(table, 5);
            UIComponents.setColumnWidths(table, 95, 70, 180, 240, 170, 160);
            apptCard.add(sp, BorderLayout.CENTER);
        }
        apptCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(apptCard);

        layoutPage(body, "Insurance network on file: " + patient.getInsuranceNetwork()
                + ".  Change it under My Profile - it is applied as a discount on every new bill.");

        if (outstanding > 0) {
            showWarning(String.format(
                    "You have an outstanding balance of RM %,.2f. See the Billing screen to review it.",
                    outstanding));
        } else if (awaitingFeedback > 0) {
            showInfo(awaitingFeedback + " completed visit(s) are waiting for your feedback.");
        } else if (resultsReady > 0) {
            showInfo(resultsReady + " test result(s) are available under Medical History.");
        } else {
            showInfo("Welcome back, " + patient.getFullName() + ".");
        }
    }
}
