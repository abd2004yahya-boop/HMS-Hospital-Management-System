package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Assessment;
import com.hms.model.LabRequest;
import com.hms.model.Patient;
import com.hms.model.Prescription;
import com.hms.service.AssessmentService;
import com.hms.service.AssessmentTypeService;
import com.hms.service.DepartmentService;
import com.hms.service.LabRequestService;
import com.hms.service.PrescriptionService;
import com.hms.service.UserService;
import com.hms.service.WardService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.List;

/**
 * Patient: "View personal medical history and prescriptions."
 * <p>
 * Three tabs cover the whole clinical record a patient accumulates: the
 * consultations themselves, the medication issued from them, and the lab and
 * imaging findings. The findings appear here without anybody re-typing them,
 * because {@code LabRequestService.completeWithResult()} writes Admin's entry
 * back onto the originating assessment.
 */
public class MedicalHistoryPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AssessmentService assessmentService = new AssessmentService();
    private final PrescriptionService prescriptionService = new PrescriptionService();
    private final AssessmentTypeService typeService = new AssessmentTypeService();
    private final DepartmentService departmentService = new DepartmentService();
    private final LabRequestService labRequestService = new LabRequestService();
    private final WardService wardService = new WardService();
    private final UserService userService = new UserService();
    private final Patient patient;

    @Override protected String getPageTitle() { return Messages.t("page.MedicalHistoryPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.MedicalHistoryPanel.sub");
    }

    public MedicalHistoryPanel(Patient patient) {
        this.patient = patient;

        List<Assessment> assessments = assessmentService.getByPatient(patient.getUserId());
        List<Prescription> prescriptions = prescriptionService.getByPatient(patient.getUserId());
        List<LabRequest> labs = labRequestService.getByPatient(patient.getUserId());

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Consultations (" + assessments.size() + ")", buildAssessmentsTab(assessments));
        tabs.addTab("Prescriptions (" + prescriptions.size() + ")", buildPrescriptionsTab(prescriptions));
        tabs.addTab("Lab & Imaging (" + labs.size() + ")", buildLabsTab(labs));

        layoutPage(tabs, "Select a consultation and press \"View full record\" to read the complete "
                + "notes, vital signs and results for that visit.");

        if (assessments.isEmpty()) {
            showInfo(Messages.t("p.your.medical.history.will.appear.here.3952"));
        } else {
            showInfo(assessments.size() + " consultation(s) on record. Most recent first.");
        }
    }

    // ================= tab 1: consultations =================

    private JPanel buildAssessmentsTab(List<Assessment> assessments) {
        JPanel wrapper = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        wrapper.setOpaque(false);
        wrapper.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        if (assessments.isEmpty()) {
            wrapper.add(UIComponents.emptyState("No consultations recorded yet",
                    "After a doctor sees you and records the visit, the vital signs they took, "
                            + "their notes and your diagnosis will appear here."), BorderLayout.CENTER);
            return wrapper;
        }

        DefaultTableModel model = new DefaultTableModel(new String[]{
                Messages.t("p.id.b718"), Messages.t("p.date.4474"), Messages.t("p.grade.4b3b"), Messages.t("p.doctor.cbb6"), Messages.t("p.department.1d17"),
                Messages.t("p.check.up.type.002d"), Messages.t("p.vital.signs.09b7"), Messages.t("p.diagnosis.5232")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (Assessment a : assessments) {
            com.hms.model.AssessmentType t = typeService.findById(a.getAssessmentTypeId());
            model.addRow(new Object[]{a.getAssessmentId(), a.getDate(), a.getGrade().getLabel(),
                    userService.nameOf(a.getDoctorId()),
                    t == null ? "-" : departmentService.nameOf(t.getDepartmentId()),
                    t == null ? a.getAssessmentTypeId() : t.getName(),
                    a.getVitalSigns(), a.getDiagnosis()});
        }

        JTable table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.colourStatusColumn(table, 2);
        UIComponents.setColumnWidths(table, 62, 96, 118, 165, 140, 175, 250, 290);

        JButton viewBtn = UIComponents.primaryButton(Messages.t("p.view.full.record.5d95"));
        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(viewBtn);

        viewBtn.addActionListener(e -> {
            int viewRow = table.getSelectedRow();
            if (viewRow < 0) {
                showError(Messages.t("p.select.a.consultation.in.the.table.dce6"));
                return;
            }
            String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
            showFullRecord(assessmentService.findById(id));
        });

        wrapper.add(toolbar, BorderLayout.NORTH);
        wrapper.add(scroll, BorderLayout.CENTER);
        return wrapper;
    }

    private void showFullRecord(Assessment a) {
        if (a == null) {
            showError(Messages.t("p.that.consultation.record.could.not.be.c9bf"));
            return;
        }
        com.hms.model.AssessmentType t = typeService.findById(a.getAssessmentTypeId());

        StringBuilder sb = new StringBuilder();
        sb.append("APU MEDICAL CENTRE - CONSULTATION RECORD\n");
        sb.append("=======================================\n\n");
        sb.append("Record       : ").append(a.getAssessmentId()).append('\n');
        sb.append("Patient      : ").append(patient.getFullName())
          .append("  (").append(patient.getUserId()).append(")\n");
        sb.append("Date         : ").append(a.getDate()).append('\n');
        sb.append("Seen by      : ").append(userService.nameOf(a.getDoctorId())).append('\n');
        sb.append("Department   : ")
          .append(t == null ? "-" : departmentService.nameOf(t.getDepartmentId())).append('\n');
        sb.append("Check-up type: ").append(t == null ? a.getAssessmentTypeId() : t.getName()).append('\n');
        if (!a.getAppointmentId().isEmpty()) {
            sb.append("Appointment  : ").append(a.getAppointmentId()).append('\n');
        }

        sb.append("\nVITAL SIGNS\n-----------\n").append(a.getVitalSigns()).append('\n');

        sb.append("\nASSESSMENT\n----------\n");
        sb.append("Severity score : ").append(a.getSeverityScore()).append(" / 100\n");
        sb.append("Medical grade  : ").append(a.getGrade().getLabel()).append('\n');
        sb.append("Guidance       : ").append(a.getGrade().getGuidance()).append('\n');

        sb.append("\nCONSULTATION NOTES\n------------------\n")
          .append(a.getConsultationNotes()).append('\n');
        sb.append("\nDIAGNOSIS\n---------\n").append(a.getDiagnosis()).append('\n');

        sb.append("\nLAB / IMAGING RESULTS\n---------------------\n");
        sb.append(a.getLabResults().isEmpty()
                ? "No results have been returned for this consultation.\n"
                : a.getLabResults() + "\n");

        List<Prescription> scripts = prescriptionService.getByAssessment(a.getAssessmentId());
        sb.append("\nMEDICATION PRESCRIBED\n---------------------\n");
        if (scripts.isEmpty()) {
            sb.append("No medication was prescribed at this consultation.\n");
        } else {
            for (Prescription p : scripts) {
                sb.append("  - ").append(p.getSummary()).append('\n');
                if (!p.getInstructions().isEmpty()) {
                    sb.append("      ").append(p.getInstructions()).append('\n');
                }
            }
        }

        JTextArea area = UIComponents.textArea(24, 62);
        area.setText(sb.toString());
        area.setEditable(false);
        area.setFont(Theme.FONT_MONO);
        area.setCaretPosition(0);
        JScrollPane sp = UIComponents.scrollableArea(area);
        sp.setPreferredSize(new Dimension(640, 520));
        JOptionPane.showMessageDialog(this, sp,
                "Consultation record - " + a.getAssessmentId(), JOptionPane.PLAIN_MESSAGE);
    }

    // ================= tab 2: prescriptions =================

    private JPanel buildPrescriptionsTab(List<Prescription> prescriptions) {
        JPanel wrapper = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        wrapper.setOpaque(false);
        wrapper.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        if (prescriptions.isEmpty()) {
            wrapper.add(UIComponents.emptyState("No prescriptions issued yet",
                    "Medication a doctor prescribes for you during a consultation will be listed "
                            + "here, with the dosage and instructions."), BorderLayout.CENTER);
            return wrapper;
        }

        DefaultTableModel model = new DefaultTableModel(new String[]{
                Messages.t("p.date.4474"), Messages.t("p.prescribed.by.3164"), Messages.t("p.medication.353b"), Messages.t("p.dosage.59b4"),
                Messages.t("p.frequency.7cf3"), Messages.t("p.duration.e02d"), Messages.t("p.instructions.49cc")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (Prescription p : prescriptions) {
            model.addRow(new Object[]{p.getDate(), userService.nameOf(p.getDoctorId()),
                    p.getMedication(), p.getDosage(), p.getFrequency(),
                    p.getDurationDays() + " day(s)",
                    p.getInstructions().isEmpty() ? "-" : p.getInstructions()});
        }
        JTable table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.setColumnWidths(table, 92, 160, 180, 110, 140, 95, 300);

        wrapper.add(scroll, BorderLayout.CENTER);
        wrapper.add(UIComponents.hint(Messages.t("p.always.follow.the.instructions.given.and.47ea")),
                BorderLayout.SOUTH);
        return wrapper;
    }

    // ================= tab 3: lab and imaging =================

    private JPanel buildLabsTab(List<LabRequest> labs) {
        JPanel wrapper = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        wrapper.setOpaque(false);
        wrapper.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        if (labs.isEmpty()) {
            wrapper.add(UIComponents.emptyState("No tests or scans requested",
                    "If a doctor orders a blood test, an X-ray or a scan for you, the request and "
                            + "its result will appear here once the hospital has carried it out."),
                    BorderLayout.CENTER);
            return wrapper;
        }

        DefaultTableModel model = new DefaultTableModel(new String[]{
                Messages.t("p.status.ec53"), Messages.t("p.requested.fcdf"), Messages.t("p.type.a1fa"), Messages.t("p.requested.by.aeaf"), Messages.t("p.location.ce5b"), Messages.t("p.completed.07ca"), Messages.t("p.result.8eea")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (LabRequest r : labs) {
            model.addRow(new Object[]{r.getStatus().getLabel(), r.getRequestDate(),
                    r.getType().getLabel(),
                    userService.nameOf(r.getDoctorId()),
                    r.getRoomId().isEmpty() ? "Not yet scheduled" : wardService.nameOf(r.getRoomId()),
                    r.getCompletedDate().isEmpty() ? "-" : r.getCompletedDate(),
                    r.hasResult() ? r.getResultNotes() : "Awaiting result"});
        }
        JTable table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.colourStatusColumn(table, 0);
        UIComponents.setColumnWidths(table, 110, 100, 145, 165, 175, 100, 380);

        wrapper.add(scroll, BorderLayout.CENTER);
        wrapper.add(UIComponents.hint(Messages.t("p.results.are.also.written.onto.the.24c2")),
                BorderLayout.SOUTH);
        return wrapper;
    }
}
