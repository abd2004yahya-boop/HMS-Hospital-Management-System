package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Appointment;
import com.hms.model.Assessment;
import com.hms.model.Billing;
import com.hms.model.LabRequest;
import com.hms.model.Patient;
import com.hms.model.Prescription;
import com.hms.model.User;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.BillingService;
import com.hms.service.LabRequestService;
import com.hms.service.PrescriptionService;
import com.hms.service.UserService;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;

/**
 * The patient journey tracker: for each of the patient's visits, which stages
 * have been reached. Every stage is decided by real stored records, not by a
 * mock-up - the Lab stage lights up only if a LabRequest exists, Billing only
 * if a Billing row exists, and so on.
 */
public class PatientJourneyPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final Patient patient;
    private final AppointmentService appointmentService = new AppointmentService();
    private final AssessmentService assessmentService = new AssessmentService();
    private final PrescriptionService prescriptionService = new PrescriptionService();
    private final LabRequestService labRequestService = new LabRequestService();
    private final BillingService billingService = new BillingService();
    private final UserService userService = new UserService();

    public PatientJourneyPanel(Patient patient) {
        this.patient = patient;

        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));

        List<Appointment> visits = appointmentService.getByPatient(patient.getUserId());
        if (visits.isEmpty()) {
            list.add(UIComponents.emptyState(Messages.t("common.none.found"),
                    Messages.t("chat.a.book")));
        } else {
            for (Appointment a : visits) {
                list.add(buildVisitCard(a));
                list.add(javax.swing.Box.createVerticalStrut(10));
            }
        }

        JScrollPane scroll = new JScrollPane(list);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        layoutPage(scroll);
    }

    @Override protected String getPageTitle() { return Messages.t("page.journey.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.journey.sub"); }

    /** One visit, with its eight-stage progress strip. */
    private JPanel buildVisitCard(Appointment a) {
        User doc = userService.findById(a.getDoctorId());
        String heading = a.getDate() + "  " + a.getTime() + "   "
                + (doc == null ? a.getDoctorId() : doc.getFullName());

        JPanel card = UIComponents.titledCard(heading);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));

        // Which stages this visit has actually reached, from stored records.
        Assessment assessment = null;
        for (Assessment s : assessmentService.getByPatient(patient.getUserId())) {
            if (a.getAppointmentId().equals(s.getAppointmentId())) { assessment = s; break; }
        }
        boolean hasLab = false, hasRx = false, hasBill = false;
        if (assessment != null) {
            for (LabRequest r : labRequestService.getByPatient(patient.getUserId())) {
                if (assessment.getAssessmentId().equals(r.getAssessmentId())) { hasLab = true; break; }
            }
            for (Prescription p : prescriptionService.getByPatient(patient.getUserId())) {
                if (assessment.getAssessmentId().equals(p.getAssessmentId())) { hasRx = true; break; }
            }
            for (Billing b : billingService.getByPatient(patient.getUserId())) {
                if (assessment.getAssessmentId().equals(b.getAssessmentId())) { hasBill = true; break; }
            }
        }

        int step = a.getStatus().getStep();
        boolean cancelled = a.getStatus() == Appointment.Status.CANCELLED;

        JPanel strip = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 6));
        strip.setOpaque(false);
        addStage(strip, Messages.t("journey.booked"), !cancelled && step >= 0);
        addStage(strip, Messages.t("journey.checkedIn"), !cancelled && step >= 2);
        addStage(strip, Messages.t("journey.waiting"), !cancelled && step >= 3);
        addStage(strip, Messages.t("journey.consultation"), !cancelled && assessment != null);
        addStage(strip, Messages.t("journey.labImaging"), hasLab);
        addStage(strip, Messages.t("journey.prescription"), hasRx);
        addStage(strip, Messages.t("journey.billing"), hasBill);
        addStage(strip, Messages.t("journey.completed"),
                a.getStatus() == Appointment.Status.COMPLETED);

        JPanel inner = new JPanel(new BorderLayout());
        inner.setOpaque(false);
        inner.add(strip, BorderLayout.CENTER);
        JLabel status = new JLabel(Messages.t("common.status") + ": " + a.getStatus().getLabel());
        status.setFont(Theme.FONT_SMALL);
        status.setForeground(cancelled ? Theme.DANGER : Theme.TEXT_MUTED);
        status.setBorder(BorderFactory.createEmptyBorder(2, 6, 4, 6));
        inner.add(status, BorderLayout.SOUTH);

        card.add(inner, BorderLayout.CENTER);
        return card;
    }

    /** One pill in the strip: filled when reached, outlined when not. */
    private void addStage(JPanel host, String text, boolean reached) {
        JLabel pill = new JLabel(" " + (reached ? "✔ " : "") + text + " ");
        pill.setFont(Theme.FONT_SMALL_B);
        pill.setOpaque(true);
        pill.setBackground(reached ? Theme.SUCCESS_BG : Theme.BACKGROUND);
        pill.setForeground(reached ? Theme.SUCCESS : Theme.TEXT_MUTED);
        pill.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(reached ? Theme.SUCCESS : Theme.BORDER),
                BorderFactory.createEmptyBorder(5, 7, 5, 7)));
        host.add(pill);
        JLabel arrow = new JLabel("›");
        arrow.setForeground(new Color(0xB0BAC4));
        host.add(arrow);
    }
}
