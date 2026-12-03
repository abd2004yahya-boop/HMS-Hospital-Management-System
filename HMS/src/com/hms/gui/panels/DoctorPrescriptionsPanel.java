package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.base.FormBuilder;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Assessment;
import com.hms.model.Doctor;
import com.hms.model.Feedback;
import com.hms.model.Prescription;
import com.hms.service.AssessmentService;
import com.hms.service.FeedbackService;
import com.hms.service.PrescriptionService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.List;

/**
 * Doctor: "Issue digital medication prescriptions to a patient's record" and read
 * the ratings patients have left.
 * <p>
 * A prescription is always written against an existing assessment, never floating
 * on its own - that is what guarantees every prescription in the system belongs
 * to a real consultation with a real diagnosis behind it, and is what lets the
 * patient see the two side by side in their Medical History.
 */
public class DoctorPrescriptionsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AssessmentService assessmentService = new AssessmentService();
    private final PrescriptionService prescriptionService = new PrescriptionService();
    private final FeedbackService feedbackService = new FeedbackService();
    private final UserService userService = new UserService();
    private final Doctor doctor;

    private DefaultTableModel issuedModel;

    @Override protected String getPageTitle() { return Messages.t("page.DoctorPrescriptionsPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.DoctorPrescriptionsPanel.sub");
    }

    public DoctorPrescriptionsPanel(Doctor doctor) {
        this.doctor = doctor;

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Issue a prescription", buildIssueTab());
        tabs.addTab("Prescriptions I have issued", buildIssuedTab());
        tabs.addTab("Feedback received", buildFeedbackTab());

        layoutPage(tabs);
    }

    // ================= tab 1: issue =================

    private JPanel buildIssueTab() {
        JPanel wrapper = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        wrapper.setOpaque(false);
        wrapper.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12));

        List<Assessment> mine = assessmentService.getByDoctor(doctor.getUserId());
        if (mine.isEmpty()) {
            wrapper.add(UIComponents.emptyState("You have not logged any assessments yet",
                    "A prescription is always issued against one of your own consultations, so "
                            + "there is nothing to prescribe against. Record an assessment first "
                            + "under \"Log Assessment\"."), BorderLayout.CENTER);
            return wrapper;
        }

        JComboBox<Assessment> assessmentBox = UIComponents.comboBox(mine.toArray(new Assessment[0]));
        assessmentBox.setRenderer(new AssessmentRenderer());

        JTextField medicationF = UIComponents.textField(22);
        JTextField dosageF = UIComponents.textField(16);
        JComboBox<String> frequencyBox = UIComponents.comboBox(new String[]{
                "Once daily", "Twice daily", "Three times daily", "Four times daily",
                "Every 4 hours", "Every 6 hours", "At night", "As required"});
        JTextField durationF = UIComponents.textField(6);
        durationF.setText("7");
        JTextArea instructionsArea = UIComponents.textArea(3, 28);

        JLabel context = UIComponents.mutedLabel(" ");

        JButton issueBtn = UIComponents.primaryButton(Messages.t("p.issue.prescription.0dd7"));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        actions.setOpaque(false);
        actions.add(issueBtn);

        JPanel form = new FormBuilder()
                .section("Consultation")
                .row("Against assessment:", assessmentBox)
                .fullWidth(context)
                .section("Medication")
                .row("Medication:", medicationF)
                .row("Dosage:", dosageF)
                .row("Frequency:", frequencyBox)
                .row("Duration (days):", durationF)
                .row("Instructions:", UIComponents.scrollableArea(instructionsArea))
                .fullWidth(UIComponents.hint(Messages.t("p.example.medication.amoxicillin.dosage.500.mg.3fb7")))
                .fullWidth(actions)
                .build();

        wrapper.add(form, BorderLayout.NORTH);

        Runnable updateContext = () -> {
            Assessment a = (Assessment) assessmentBox.getSelectedItem();
            if (a == null) {
                context.setText(" ");
                return;
            }
            context.setText("<html>Patient <b>" + userService.nameOf(a.getPatientId())
                    + "</b> &nbsp;|&nbsp; " + a.getDate()
                    + " &nbsp;|&nbsp; " + a.getGrade().getLabel()
                    + " &nbsp;|&nbsp; Diagnosis: <i>" + shorten(a.getDiagnosis())
                    + "</i> &nbsp;|&nbsp; " + prescriptionService
                            .getByAssessment(a.getAssessmentId()).size()
                    + " prescription(s) already issued</html>");
        };
        assessmentBox.addActionListener(e -> updateContext.run());
        updateContext.run();

        issueBtn.addActionListener(e -> {
            Assessment a = (Assessment) assessmentBox.getSelectedItem();
            if (a == null) {
                showError(Messages.t("p.select.the.consultation.this.prescription.relates.c09f"));
                return;
            }
            String medication = medicationF.getText().trim();
            if (!Validator.isNonEmpty(medication)) {
                showError(Messages.t("p.a.medication.name.is.required.2384"));
                return;
            }
            if (medication.length() > 80) {
                showError(Messages.t("p.please.keep.the.medication.name.under.4a86"));
                return;
            }
            if (!Validator.isNonEmpty(dosageF.getText())) {
                showError(Messages.t("p.a.dosage.is.required.for.example.955f"));
                return;
            }
            if (!Validator.isInt(durationF.getText())
                    || !Validator.inRange(Integer.parseInt(durationF.getText().trim()), 1, 365)) {
                showError(Messages.t("p.duration.must.be.a.whole.number.cbb0"));
                return;
            }

            Prescription p = new Prescription(prescriptionService.nextId(),
                    a.getAssessmentId(), a.getPatientId(), doctor.getUserId(),
                    medication, dosageF.getText().trim(),
                    (String) frequencyBox.getSelectedItem(),
                    Integer.parseInt(durationF.getText().trim()),
                    instructionsArea.getText().trim(), LocalDate.now().toString());
            prescriptionService.add(p);

            UIHelper.info(this, "Prescription " + p.getPrescriptionId() + " issued to "
                    + userService.nameOf(a.getPatientId()) + ".\n\n" + p.getSummary()
                    + (p.getInstructions().isEmpty() ? "" : "\n\n" + p.getInstructions()));

            medicationF.setText("");
            dosageF.setText("");
            durationF.setText("7");
            instructionsArea.setText("");
            updateContext.run();
            refreshIssued();
            showSuccess("Prescription " + p.getPrescriptionId() + " added to "
                    + userService.nameOf(a.getPatientId()) + "'s record.");
        });

        return wrapper;
    }

    // ================= tab 2: what I have issued =================

    private JPanel buildIssuedTab() {
        JPanel wrapper = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        wrapper.setOpaque(false);
        wrapper.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12));

        issuedModel = new DefaultTableModel(new String[]{
                Messages.t("p.id.b718"), Messages.t("p.date.4474"), Messages.t("p.patient.0112"), Messages.t("p.medication.353b"), Messages.t("p.dosage.59b4"), Messages.t("p.frequency.7cf3"), Messages.t("p.days.e807"), Messages.t("p.instructions.49cc")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable table = new JTable(issuedModel);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.setColumnWidths(table, 66, 90, 160, 175, 100, 140, 60, 230);

        wrapper.add(scroll, BorderLayout.CENTER);
        refreshIssued();
        return wrapper;
    }

    private void refreshIssued() {
        if (issuedModel == null) return;
        issuedModel.setRowCount(0);
        for (Prescription p : prescriptionService.getByDoctor(doctor.getUserId())) {
            issuedModel.addRow(new Object[]{p.getPrescriptionId(), p.getDate(),
                    userService.nameOf(p.getPatientId()), p.getMedication(), p.getDosage(),
                    p.getFrequency(), p.getDurationDays(),
                    p.getInstructions().isEmpty() ? "-" : p.getInstructions()});
        }
    }

    // ================= tab 3: feedback =================

    private JPanel buildFeedbackTab() {
        JPanel wrapper = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        wrapper.setOpaque(false);
        wrapper.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12));

        List<Feedback> feedback = feedbackService.getByDoctor(doctor.getUserId());
        double average = feedbackService.averageRatingForDoctor(doctor.getUserId());

        if (feedback.isEmpty()) {
            wrapper.add(UIComponents.emptyState("No patient feedback yet",
                    "Patients can rate a visit once you have marked the appointment as "
                            + "Completed under My Appointments. Their ratings and comments will "
                            + "appear here."), BorderLayout.CENTER);
            return wrapper;
        }

        JPanel summary = UIComponents.statRow(UIComponents.cards(
                UIComponents.statCard("★", String.format("%.1f", average),
                        "My average rating", Theme.SUCCESS),
                UIComponents.statCard("●", String.valueOf(feedback.size()),
                        "Ratings received", Theme.MEDICAL_BLUE),
                UIComponents.statCard("▲", String.valueOf(countAtLeast(feedback, 4)),
                        "Rated 4 or 5", Theme.SUCCESS),
                UIComponents.statCard("▼", String.valueOf(countAtMost(feedback, 2)),
                        "Rated 1 or 2",
                        countAtMost(feedback, 2) > 0 ? Theme.WARNING : Theme.SUCCESS)));

        DefaultTableModel model = new DefaultTableModel(new String[]{
                Messages.t("p.date.4474"), Messages.t("p.patient.0112"), Messages.t("p.rating.dda9"), Messages.t("p.stars.d37c"), Messages.t("p.clinic.rating.6aa3"), Messages.t("p.comments.8413")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (Feedback f : feedback) {
            model.addRow(new Object[]{f.getDate(), userService.nameOf(f.getPatientId()),
                    f.getDoctorRating() + " / 5", f.getStars(), f.getFacilityRating() + " / 5",
                    f.getComments().isEmpty() ? "(no comment left)" : f.getComments()});
        }
        JTable table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.setColumnWidths(table, 92, 165, 80, 100, 110, 380);

        wrapper.add(summary, BorderLayout.NORTH);
        wrapper.add(scroll, BorderLayout.CENTER);
        return wrapper;
    }

    private static int countAtLeast(List<Feedback> list, int rating) {
        int n = 0;
        for (Feedback f : list) if (f.getDoctorRating() >= rating) n++;
        return n;
    }

    private static int countAtMost(List<Feedback> list, int rating) {
        int n = 0;
        for (Feedback f : list) if (f.getDoctorRating() <= rating) n++;
        return n;
    }

    private static String shorten(String s) {
        if (s == null) return "-";
        String t = s.trim();
        return t.length() <= 60 ? t : t.substring(0, 59) + "...";
    }

    /** Shows each assessment as "patient - date - grade" instead of a bare id. */
    private class AssessmentRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean selected, boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value instanceof Assessment) {
                Assessment a = (Assessment) value;
                setText(a.getAssessmentId() + "  -  " + userService.nameOf(a.getPatientId())
                        + "  (" + a.getDate() + ", " + a.getGrade().getLabel() + ")");
            }
            return this;
        }
    }
}
