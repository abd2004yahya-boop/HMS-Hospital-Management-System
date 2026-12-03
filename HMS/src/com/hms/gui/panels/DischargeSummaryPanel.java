package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Appointment;
import com.hms.model.Assessment;
import com.hms.model.AssessmentType;
import com.hms.model.Billing;
import com.hms.model.Department;
import com.hms.model.Doctor;
import com.hms.model.LabRequest;
import com.hms.model.Patient;
import com.hms.model.Prescription;
import com.hms.model.User;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.AssessmentTypeService;
import com.hms.service.BillingService;
import com.hms.service.DepartmentService;
import com.hms.service.LabRequestService;
import com.hms.service.PrescriptionService;
import com.hms.service.UserService;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * Compiles one completed visit into a printable discharge summary.
 * <p>
 * Every line is copied from a stored record. Nothing is inferred and no new
 * clinical statement is produced - this screen is a report, not a decision.
 */
public class DischargeSummaryPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final Patient patient;
    private final AppointmentService appointmentService = new AppointmentService();
    private final AssessmentService assessmentService = new AssessmentService();
    private final AssessmentTypeService typeService = new AssessmentTypeService();
    private final PrescriptionService prescriptionService = new PrescriptionService();
    private final LabRequestService labRequestService = new LabRequestService();
    private final BillingService billingService = new BillingService();
    private final DepartmentService departmentService = new DepartmentService();
    private final UserService userService = new UserService();

    private final JComboBox<Appointment> picker;
    private final JTextArea out = UIComponents.textArea(22, 76);

    public DischargeSummaryPanel(Patient patient) {
        this.patient = patient;

        List<Appointment> done = new ArrayList<>();
        for (Appointment a : appointmentService.getByPatient(patient.getUserId())) {
            if (a.getStatus() == Appointment.Status.COMPLETED) done.add(a);
        }
        picker = new JComboBox<>(done.toArray(new Appointment[0]));
        out.setEditable(false);
        out.setFont(Theme.FONT_MONO);

        JPanel bar = UIComponents.toolbarCard();
        bar.add(UIComponents.fieldLabel(Messages.t("discharge.select")));
        bar.add(picker);
        picker.addActionListener(e -> build());

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.add(bar, BorderLayout.NORTH);
        body.add(UIComponents.scrollableArea(out), BorderLayout.CENTER);

        if (done.isEmpty()) {
            showInfo(Messages.t("discharge.none"));
        } else {
            build();
        }
        layoutPage(body, Messages.t("discharge.compiled"));
    }

    @Override protected String getPageTitle() { return Messages.t("page.discharge.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.discharge.sub"); }

    private void build() {
        Object sel = picker.getSelectedItem();
        if (!(sel instanceof Appointment)) { out.setText(""); return; }
        Appointment a = (Appointment) sel;
        StringBuilder sb = new StringBuilder();

        sb.append(Messages.t("app.name")).append("  -  ")
          .append(Messages.t("page.discharge.title")).append('\n');
        sb.append("==================================================================\n\n");

        sb.append(Messages.t("discharge.patientInfo")).append('\n');
        sb.append("  ").append(Messages.t("common.name")).append(": ")
          .append(patient.getFullName()).append('\n');
        sb.append("  ").append(Messages.t("common.id")).append(": ")
          .append(patient.getUserId()).append('\n');
        sb.append("  DOB: ").append(patient.getDob()).append('\n');
        sb.append("  ").append(Messages.t("common.status")).append(": ")
          .append(patient.getInsuranceNetwork()).append("\n\n");

        User doc = userService.findById(a.getDoctorId());
        sb.append(Messages.t("discharge.visitDate")).append(": ")
          .append(a.getDate()).append("  ").append(a.getTime()).append('\n');
        sb.append(Messages.t("common.doctor")).append(": ")
          .append(doc == null ? a.getDoctorId() : doc.getFullName()).append('\n');
        if (doc instanceof Doctor) {
            Department d = departmentService.findById(((Doctor) doc).getDepartmentId());
            sb.append(Messages.t("common.department")).append(": ")
              .append(d == null ? "-" : d.getName()).append('\n');
        }
        sb.append('\n');

        Assessment as = null;
        for (Assessment s : assessmentService.getByPatient(patient.getUserId())) {
            if (a.getAppointmentId().equals(s.getAppointmentId())) { as = s; break; }
        }
        sb.append(Messages.t("discharge.assessment")).append('\n');
        if (as == null) {
            sb.append("  ").append(Messages.t("common.none.found")).append('\n');
        } else {
            AssessmentType t = typeService.findById(as.getAssessmentTypeId());
            sb.append("  ").append(Messages.t("common.status")).append(": ")
              .append(t == null ? "-" : t.getName()).append('\n');
            sb.append("  ").append(Messages.t("vitals.bp")).append(" / ")
              .append(Messages.t("vitals.hr")).append(": ")
              .append(as.getVitalSigns()).append('\n');
            sb.append("  Severity: ").append(as.getSeverityScore())
              .append("   Grade: ").append(as.getGrade().name()).append('\n');
            sb.append("  Diagnosis: ").append(as.getDiagnosis()).append('\n');
            sb.append("  ").append(Messages.t("common.notes")).append(": ")
              .append(as.getConsultationNotes()).append('\n');
        }
        sb.append('\n');

        sb.append(Messages.t("journey.prescription")).append('\n');
        boolean any = false;
        for (Prescription p : prescriptionService.getByPatient(patient.getUserId())) {
            if (as != null && as.getAssessmentId().equals(p.getAssessmentId())) {
                any = true;
                sb.append("  - ").append(p.getMedication()).append("  ")
                  .append(p.getDosage()).append("  ").append(p.getFrequency())
                  .append("  x").append(p.getDurationDays()).append(" days\n");
            }
        }
        if (!any) sb.append("  ").append(Messages.t("common.none")).append('\n');
        sb.append('\n');

        sb.append(Messages.t("journey.labImaging")).append('\n');
        any = false;
        for (LabRequest r : labRequestService.getByPatient(patient.getUserId())) {
            if (as != null && as.getAssessmentId().equals(r.getAssessmentId())) {
                any = true;
                sb.append("  - ").append(r.getType().getLabel()).append("  [")
                  .append(r.getStatus().getLabel()).append("]  ")
                  .append(r.getResultNotes()).append('\n');
            }
        }
        if (!any) sb.append("  ").append(Messages.t("common.none")).append('\n');
        sb.append('\n');

        sb.append(Messages.t("journey.billing")).append('\n');
        any = false;
        for (Billing b : billingService.getByPatient(patient.getUserId())) {
            if (as != null && as.getAssessmentId().equals(b.getAssessmentId())) {
                any = true;
                sb.append("  ").append(b.describeCharges()).append('\n');
                sb.append("  ").append(Messages.t("common.total")).append(": RM ")
                  .append(String.format("%.2f", b.getFinalAmount()))
                  .append("   [").append(b.getStatus().name()).append("]\n");
            }
        }
        if (!any) sb.append("  ").append(Messages.t("common.none")).append('\n');
        sb.append('\n');

        sb.append(Messages.t("discharge.followUp")).append('\n');
        any = false;
        for (Appointment f : appointmentService.getByPatient(patient.getUserId())) {
            if (f.getStatus().isActive() && f.getDate().compareTo(a.getDate()) > 0) {
                any = true;
                sb.append("  ").append(f.getDate()).append("  ").append(f.getTime()).append('\n');
                break;
            }
        }
        if (!any) sb.append("  ").append(Messages.t("common.none")).append('\n');

        out.setText(sb.toString());
        out.setCaretPosition(0);
    }
}
