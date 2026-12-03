package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.base.FormBuilder;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Appointment;
import com.hms.model.Assessment;
import com.hms.model.AssessmentType;
import com.hms.model.Billing;
import com.hms.model.Doctor;
import com.hms.model.MedicalGrade;
import com.hms.model.Patient;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.AssessmentTypeService;
import com.hms.service.BillingService;
import com.hms.service.DepartmentService;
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
import javax.swing.JSlider;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Doctor: "Log patient vital signs and write consultation notes."
 * <p>
 * This is the busiest screen in the system and the hinge of the whole clinical
 * workflow. Saving a single assessment does four things at once:
 * <ol>
 *   <li>records the structured vital signs, consultation notes and diagnosis;</li>
 *   <li>classifies the severity score into a {@link MedicalGrade} automatically;</li>
 *   <li>raises a bill whose value is the configured base rate, plus the grade's
 *       surcharge, minus the patient's insurance discount; and</li>
 *   <li>links itself to the appointment it fulfilled, so prescriptions, lab
 *       results and the patient's own history all hang off the same record.</li>
 * </ol>
 * Vital signs are validated as clinical values, not merely as non-empty text.
 */
public class LogAssessmentPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AssessmentService assessmentService = new AssessmentService();
    private final AssessmentTypeService typeService = new AssessmentTypeService();
    private final BillingService billingService = new BillingService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final DepartmentService departmentService = new DepartmentService();
    private final UserService userService = new UserService();
    private final Doctor doctor;

    private JComboBox<Patient> patientBox;
    private JComboBox<AssessmentType> typeBox;
    private JComboBox<Appointment> appointmentBox;
    private JTextField bpF;
    private JTextField hrF;
    private JTextField tempF;
    private JTextField weightF;
    private JSlider severitySlider;
    private JLabel gradePreview;
    private JLabel costPreview;
    private JTextArea notesArea;
    private JTextArea diagnosisArea;
    private JTextArea labArea;

    @Override protected String getPageTitle() { return Messages.t("page.LogAssessmentPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.LogAssessmentPanel.sub");
    }

    public LogAssessmentPanel(Doctor doctor) {
        this.doctor = doctor;

        List<Patient> patients = userService.getActivePatients();
        List<AssessmentType> allTypes = typeService.getAll();

        if (patients.isEmpty() || allTypes.isEmpty()) {
            JPanel body = new JPanel(new BorderLayout());
            body.setOpaque(false);
            body.add(UIComponents.emptyState("An assessment cannot be logged yet",
                    (patients.isEmpty()
                            ? "There are no registered patients. Patients register themselves from the "
                              + "login screen, or Admin Staff can create them under Manage Users.<br><br>"
                            : "")
                    + (allTypes.isEmpty()
                            ? "No assessment types have been configured, so there is no base "
                              + "consultation rate to bill against. Admin Staff sets these up under "
                              + "Rates &amp; Insurance."
                            : "")),
                    BorderLayout.CENTER);
            layoutPage(body);
            showWarning(Messages.t("p.missing.prerequisites.see.the.message.above.61e1"));
            return;
        }

        patientBox = UIComponents.comboBox(patients.toArray(new Patient[0]));
        // Offer this doctor's own department's check-up types first, then the rest.
        typeBox = UIComponents.comboBox(orderedTypes(allTypes).toArray(new AssessmentType[0]));
        appointmentBox = UIComponents.comboBox(new Appointment[0]);
        appointmentBox.setRenderer(new AppointmentRenderer());

        bpF = UIComponents.textField(10);
        hrF = UIComponents.textField(6);
        tempF = UIComponents.textField(6);
        weightF = UIComponents.textField(6);

        severitySlider = new JSlider(0, 100, 10);
        severitySlider.setMajorTickSpacing(20);
        severitySlider.setMinorTickSpacing(5);
        severitySlider.setPaintTicks(true);
        severitySlider.setPaintLabels(true);
        severitySlider.setBackground(Theme.CARD_WHITE);

        gradePreview = new JLabel();
        gradePreview.setFont(Theme.FONT_LABEL);
        costPreview = new JLabel();
        costPreview.setFont(Theme.FONT_SMALL);
        costPreview.setForeground(Theme.TEXT_MUTED);

        notesArea = UIComponents.textArea(4, 30);
        diagnosisArea = UIComponents.textArea(3, 30);
        labArea = UIComponents.textArea(3, 30);

        JPanel vitals = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        vitals.setOpaque(false);
        vitals.add(UIComponents.fieldLabel(Messages.t("p.bp.96d4")));
        vitals.add(bpF);
        vitals.add(UIComponents.fieldLabel(Messages.t("p.hr.e4d4")));
        vitals.add(hrF);
        vitals.add(UIComponents.mutedLabel(Messages.t("p.bpm.2dc4")));
        vitals.add(UIComponents.fieldLabel(Messages.t("p.temp.b898")));
        vitals.add(tempF);
        vitals.add(UIComponents.mutedLabel("°C"));
        vitals.add(UIComponents.fieldLabel(Messages.t("p.weight.7b5d")));
        vitals.add(weightF);
        vitals.add(UIComponents.mutedLabel(Messages.t("p.kg.optional.a496")));

        JPanel gradeRow = new JPanel(new BorderLayout());
        gradeRow.setOpaque(false);
        gradeRow.add(gradePreview, BorderLayout.NORTH);
        gradeRow.add(costPreview, BorderLayout.CENTER);

        JButton saveBtn = UIComponents.primaryButton(Messages.t("p.save.assessment.raise.bill.e0e2"));
        JButton clearBtn = UIComponents.secondaryButton(Messages.t("p.clear.form.2758"));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        actions.setOpaque(false);
        actions.add(saveBtn);
        actions.add(clearBtn);

        JPanel form = new FormBuilder()
                .section("Patient and consultation")
                .row("Patient:", patientBox)
                .row("For appointment:", appointmentBox)
                .row("Assessment type:", typeBox)
                .section("Vital signs (required)")
                .row("Readings:", vitals)
                .fullWidth(UIComponents.hint(Messages.t("p.blood.pressure.as.systolic.diastolic.e.9d50")))
                .section("Clinical findings")
                .row("Severity score:", severitySlider)
                .row("", gradeRow)
                .row("Consultation notes:", UIComponents.scrollableArea(notesArea))
                .row("Diagnosis:", UIComponents.scrollableArea(diagnosisArea))
                .row("Lab results so far:", UIComponents.scrollableArea(labArea))
                .fullWidth(UIComponents.hint(Messages.t("p.leave.lab.results.empty.if.diagnostics.5b0a")))
                .fullWidth(actions)
                .build();

        JScrollPane scroll = new JScrollPane(form);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getViewport().setBackground(Theme.BACKGROUND);

        severitySlider.addChangeListener(e -> updatePreview());
        typeBox.addActionListener(e -> updatePreview());
        patientBox.addActionListener(e -> {
            reloadAppointments();
            updatePreview();
        });
        saveBtn.addActionListener(e -> save());
        clearBtn.addActionListener(e -> clearForm());

        reloadAppointments();
        updatePreview();

        layoutPage(scroll);
        showInfo(Messages.t("p.select.the.patient.record.their.vitals.73ff"));
    }

    /** This doctor's own department's check-up types first - the ones they will actually use. */
    private List<AssessmentType> orderedTypes(List<AssessmentType> all) {
        List<AssessmentType> mine = new ArrayList<>();
        List<AssessmentType> others = new ArrayList<>();
        for (AssessmentType t : all) {
            if (!doctor.getDepartmentId().isEmpty()
                    && doctor.getDepartmentId().equals(t.getDepartmentId())) {
                mine.add(t);
            } else {
                others.add(t);
            }
        }
        mine.addAll(others);
        return mine;
    }

    /** Offers the confirmed/completed bookings this patient holds with this doctor. */
    private void reloadAppointments() {
        appointmentBox.removeAllItems();
        appointmentBox.addItem(null); // "walk-in / not linked"
        Patient p = (Patient) patientBox.getSelectedItem();
        if (p == null) return;
        for (Appointment a : appointmentService.getByDoctor(doctor.getUserId())) {
            if (!a.getPatientId().equals(p.getUserId())) continue;
            if (a.getStatus() == Appointment.Status.CANCELLED) continue;
            appointmentBox.addItem(a);
        }
        if (appointmentBox.getItemCount() > 1) appointmentBox.setSelectedIndex(1);
    }

    /** Live preview of the grade and the bill the current inputs would produce. */
    private void updatePreview() {
        MedicalGrade grade = MedicalGrade.classify(severitySlider.getValue());
        gradePreview.setText("Grade: " + grade.getLabel() + "   -   " + grade.getGuidance());
        gradePreview.setForeground(colourFor(grade));

        AssessmentType type = (AssessmentType) typeBox.getSelectedItem();
        Patient patient = (Patient) patientBox.getSelectedItem();
        if (type == null || patient == null) {
            costPreview.setText(" ");
            return;
        }
        double base = type.getBaseCost();
        double surcharge = base * grade.getSurchargeRate();
        double discountRate = new com.hms.service.InsuranceNetworkService()
                .discountRateFor(patient.getInsuranceNetwork());
        double discount = (base + surcharge) * discountRate;
        double total = Math.max(0, base + surcharge - discount);

        costPreview.setText(String.format(
                "Estimated bill:  base RM %.2f  +  %d%% grade surcharge RM %.2f  -  %s discount RM %.2f"
                        + "   =   RM %.2f",
                base, grade.getSurchargePercent(), surcharge,
                patient.getInsuranceNetwork(), discount, total));
    }

    private java.awt.Color colourFor(MedicalGrade grade) {
        switch (grade) {
            case A_NORMAL:   return Theme.SUCCESS;
            case B_MILD:     return Theme.SUCCESS;
            case C_MODERATE: return Theme.WARNING;
            default:         return Theme.DANGER;
        }
    }

    // ---------------- save ----------------

    private void save() {
        Patient patient = (Patient) patientBox.getSelectedItem();
        AssessmentType type = (AssessmentType) typeBox.getSelectedItem();
        if (patient == null || type == null) {
            showError(Messages.t("p.select.both.a.patient.and.an.78c5"));
            return;
        }

        if (!Validator.isValidBloodPressure(bpF.getText())) {
            showError(Messages.t("p.blood.pressure.must.be.written.as.a06d"));
            bpF.requestFocusInWindow();
            return;
        }
        if (!Validator.isValidHeartRate(hrF.getText())) {
            showError(Messages.t("p.heart.rate.must.be.a.whole.0246"));
            hrF.requestFocusInWindow();
            return;
        }
        if (!Validator.isValidTemperature(tempF.getText())) {
            showError(Messages.t("p.temperature.must.be.a.number.between.41d5"));
            tempF.requestFocusInWindow();
            return;
        }
        String weight = weightF.getText().trim();
        if (!weight.isEmpty()
                && (!Validator.isDouble(weight)
                    || !Validator.inRange(Double.parseDouble(weight), 0.5, 400.0))) {
            showError(Messages.t("p.weight.if.given.must.be.a.6ea1"));
            weightF.requestFocusInWindow();
            return;
        }
        if (!Validator.isNonEmpty(notesArea.getText())) {
            showError(Messages.t("p.consultation.notes.are.required.they.form.87b2"));
            notesArea.requestFocusInWindow();
            return;
        }
        if (!Validator.isNonEmpty(diagnosisArea.getText())) {
            showError(Messages.t("p.a.diagnosis.is.required.601f"));
            diagnosisArea.requestFocusInWindow();
            return;
        }

        Appointment linked = (Appointment) appointmentBox.getSelectedItem();
        MedicalGrade grade = MedicalGrade.classify(severitySlider.getValue());

        if (grade == MedicalGrade.E_CRITICAL && !UIHelper.confirm(this, "Confirm critical grade",
                "A severity score of " + severitySlider.getValue() + " classifies this patient as\n"
                        + grade.getLabel() + " - " + grade.getGuidance() + ".\n\n"
                        + "This applies a " + grade.getSurchargePercent()
                        + "% surcharge to the bill. Is that correct?")) {
            return;
        }

        String vitals = "BP: " + bpF.getText().trim()
                + ", HR: " + hrF.getText().trim() + " bpm"
                + ", Temp: " + tempF.getText().trim() + " C"
                + (weight.isEmpty() ? "" : ", Weight: " + weight + " kg");

        String today = LocalDate.now().toString();
        Assessment assessment = new Assessment(assessmentService.nextId(),
                patient.getUserId(), doctor.getUserId(), type.getTypeId(),
                linked == null ? "" : linked.getAppointmentId(),
                today, severitySlider.getValue(), vitals,
                labArea.getText().trim(), notesArea.getText().trim(), diagnosisArea.getText().trim());
        assessmentService.add(assessment);

        Billing bill = billingService.createBillForAssessment(assessment, type, patient, today);

        // Completing the linked booking here keeps the two records consistent and
        // is what makes the patient eligible to leave feedback for the visit.
        if (linked != null && linked.getStatus() != Appointment.Status.COMPLETED) {
            appointmentService.updateStatus(linked.getAppointmentId(),
                    Appointment.Status.COMPLETED);
        }

        UIHelper.info(this, "Assessment " + assessment.getAssessmentId() + " saved.\n\n"
                + "Patient   : " + patient.getFullName() + "\n"
                + "Department: " + departmentService.nameOf(type.getDepartmentId()) + "\n"
                + "Grade     : " + grade.getLabel() + "\n"
                + "Guidance  : " + grade.getGuidance() + "\n\n"
                + "Bill " + bill.getBillId() + " raised:\n" + bill.describeCharges()
                + (linked != null
                        ? "\n\nAppointment " + linked.getAppointmentId()
                          + " has been marked completed."
                        : ""));

        showSuccess("Saved assessment " + assessment.getAssessmentId() + " and raised bill "
                + bill.getBillId() + String.format(" for RM %.2f.", bill.getFinalAmount()));
        clearForm();
        reloadAppointments();
    }

    private void clearForm() {
        bpF.setText("");
        hrF.setText("");
        tempF.setText("");
        weightF.setText("");
        notesArea.setText("");
        diagnosisArea.setText("");
        labArea.setText("");
        severitySlider.setValue(10);
        updatePreview();
    }

    /** Renders an appointment in the drop-down, with a "not linked" option. */
    private static class AppointmentRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean selected, boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value == null) {
                setText("Walk-in - not linked to a booking");
            } else if (value instanceof Appointment) {
                Appointment a = (Appointment) value;
                setText(a.getDate() + " " + a.getTime() + "  (" + a.getStatus().getLabel() + ")");
            }
            return this;
        }
    }
}
