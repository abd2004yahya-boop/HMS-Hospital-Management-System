package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.base.FormBuilder;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Assessment;
import com.hms.model.Doctor;
import com.hms.model.LabRequest;
import com.hms.model.Patient;
import com.hms.service.AssessmentService;
import com.hms.service.LabRequestService;
import com.hms.service.UserService;
import com.hms.service.WardService;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Doctor: "Issue requests to admin for lab test, X-rays or specialised imaging",
 * and read the results once Admin Staff has entered them.
 * <p>
 * Linking a request to one of the doctor's own assessments is what allows the
 * completed result to be written straight back onto the patient's clinical
 * record, so nobody has to copy it across by hand.
 */
public class DoctorLabRequestPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final LabRequestService labRequestService = new LabRequestService();
    private final AssessmentService assessmentService = new AssessmentService();
    private final UserService userService = new UserService();
    private final WardService wardService = new WardService();
    private final Doctor doctor;

    private final DefaultTableModel model;
    private final JTable table;

    @Override protected String getPageTitle() { return Messages.t("page.DoctorLabRequestPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.DoctorLabRequestPanel.sub");
    }

    public DoctorLabRequestPanel(Doctor doctor) {
        this.doctor = doctor;

        List<Patient> patients = userService.getActivePatients();
        JComboBox<Patient> patientBox = UIComponents.comboBox(patients.toArray(new Patient[0]));
        JComboBox<LabRequest.RequestType> typeBox =
                UIComponents.comboBox(LabRequest.RequestType.values());
        JComboBox<Assessment> assessmentBox = UIComponents.comboBox(new Assessment[0]);
        assessmentBox.setRenderer(new AssessmentRenderer());
        JTextArea reasonArea = UIComponents.textArea(3, 28);

        JButton submitBtn = UIComponents.primaryButton(Messages.t("p.submit.request.298e"));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        actions.setOpaque(false);
        actions.add(submitBtn);

        JPanel form = new FormBuilder()
                .section("Raise a new diagnostic request")
                .row("Patient:", patientBox)
                .row("Type:", typeBox)
                .row("Attach to assessment:", assessmentBox)
                .row("Clinical question:", UIComponents.scrollableArea(reasonArea))
                .fullWidth(UIComponents.hint(Messages.t("p.attaching.the.request.to.one.of.82ec")))
                .fullWidth(actions)
                .build();

        model = new DefaultTableModel(new String[]{
                Messages.t("p.id.b718"), Messages.t("p.status.ec53"), Messages.t("p.raised.b1f3"), Messages.t("p.patient.0112"), Messages.t("p.type.a1fa"), Messages.t("p.room.cc3a"), Messages.t("p.completed.07ca"), Messages.t("p.result.8eea")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.colourStatusColumn(table, 1);
        UIComponents.setColumnWidths(table, 64, 106, 96, 170, 145, 165, 100, 280);

        JButton viewBtn = UIComponents.secondaryButton(Messages.t("p.view.full.result.21b3"));
        JPanel tableTools = UIComponents.toolbar();
        tableTools.add(UIComponents.sectionTitle(Messages.t("p.my.requests.5f77")));
        tableTools.add(UIComponents.gap(14));
        tableTools.add(viewBtn);

        JPanel tableArea = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        tableArea.setOpaque(false);
        tableArea.add(tableTools, BorderLayout.NORTH);
        tableArea.add(scroll, BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(form, BorderLayout.NORTH);
        body.add(tableArea, BorderLayout.CENTER);

        Runnable reloadAssessments = () -> {
            assessmentBox.removeAllItems();
            assessmentBox.addItem(null);
            Patient p = (Patient) patientBox.getSelectedItem();
            if (p == null) return;
            for (Assessment a : assessmentService.getByDoctor(doctor.getUserId())) {
                if (a.getPatientId().equals(p.getUserId())) assessmentBox.addItem(a);
            }
            if (assessmentBox.getItemCount() > 1) assessmentBox.setSelectedIndex(1);
        };
        patientBox.addActionListener(e -> reloadAssessments.run());
        reloadAssessments.run();

        submitBtn.addActionListener(e -> {
            Patient p = (Patient) patientBox.getSelectedItem();
            if (p == null) {
                showError(Messages.t("p.there.are.no.registered.patients.to.de0b"));
                return;
            }
            String reason = reasonArea.getText().trim();
            if (!Validator.isNonEmpty(reason)) {
                showError(Messages.t("p.describe.the.clinical.question.so.admin.2d96"));
                return;
            }
            if (reason.length() > 300) {
                showError(Messages.t("p.please.keep.the.clinical.question.under.e218"));
                return;
            }

            LabRequest.RequestType type = (LabRequest.RequestType) typeBox.getSelectedItem();
            Assessment linked = (Assessment) assessmentBox.getSelectedItem();

            if (wardService.getAvailableByType(type.getRequiredAsset()).isEmpty()
                    && !UIHelper.confirm(this, "No suitable room registered",
                        "There is currently no available " + type.getRequiredAsset().getLabel()
                                + "\nin the hospital's asset inventory.\n\n"
                                + "You can still raise the request - Admin Staff will see it as\n"
                                + "pending and can add a room - but it cannot be scheduled until\n"
                                + "one exists. Submit anyway?")) {
                return;
            }

            LabRequest request = new LabRequest(labRequestService.nextId(), doctor.getUserId(),
                    p.getUserId(), linked == null ? "" : linked.getAssessmentId(),
                    type, reason, LabRequest.Status.PENDING, LocalDate.now().toString(),
                    "", "", "");
            labRequestService.add(request);

            reasonArea.setText("");
            refresh();
            showSuccess(type.getLabel() + " request " + request.getRequestId() + " submitted for "
                    + p.getFullName() + (linked == null
                            ? ". It is not attached to an assessment, so the result will appear "
                              + "in the patient's Lab & Imaging tab only."
                            : " and attached to assessment " + linked.getAssessmentId() + "."));
        });

        viewBtn.addActionListener(e -> viewResult());

        refresh();

        layoutPage(body, "Admin Staff schedules each request into a physical room and enters the "
                + "finding. You will see the result appear in the Result column below, and it is "
                + "added to the patient's assessment record automatically.");

        if (patients.isEmpty()) {
            showWarning(Messages.t("p.there.are.no.registered.patients.yet.04a0"));
        }
    }

    private void refresh() {
        model.setRowCount(0);
        List<LabRequest> mine = labRequestService.getByDoctor(doctor.getUserId());
        List<LabRequest> withNewResults = new ArrayList<>();
        for (LabRequest r : mine) {
            if (r.hasResult()) withNewResults.add(r);
            model.addRow(new Object[]{r.getRequestId(), r.getStatus().getLabel(),
                    r.getRequestDate(),
                    userService.nameOf(r.getPatientId()), r.getType().getLabel(),
                    r.getRoomId().isEmpty() ? "-" : wardService.nameOf(r.getRoomId()),
                    r.getCompletedDate().isEmpty() ? "-" : r.getCompletedDate(),
                    r.hasResult() ? shorten(r.getResultNotes()) : "Awaiting result"});
        }
        if (mine.isEmpty()) {
            showInfo(Messages.t("p.you.have.not.raised.any.diagnostic.a6ee"));
        } else if (!withNewResults.isEmpty()) {
            showSuccess(withNewResults.size() + " of your " + mine.size()
                    + " request(s) have results available.");
        } else {
            showInfo(mine.size() + " request(s) raised, none completed yet.");
        }
    }

    private static String shorten(String s) {
        if (s == null) return "-";
        String t = s.trim();
        return t.length() <= 60 ? t : t.substring(0, 59) + "...";
    }

    private void viewResult() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.select.one.of.your.requests.in.b620"));
            return;
        }
        LabRequest r = labRequestService.findById(
                (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0));
        if (r == null) {
            showError(Messages.t("p.that.request.no.longer.exists.57cb"));
            return;
        }
        if (!r.hasResult()) {
            showInfo("Request " + r.getRequestId() + " is " + r.getStatus().getLabel().toLowerCase()
                    + " - Admin Staff has not entered a result yet.");
            return;
        }
        JTextArea area = UIComponents.textArea(10, 44);
        area.setText("Request     : " + r.getRequestId() + "  (" + r.getType().getLabel() + ")\n"
                + "Patient     : " + userService.nameOf(r.getPatientId()) + "\n"
                + "Assessment  : " + (r.getAssessmentId().isEmpty() ? "not linked" : r.getAssessmentId()) + "\n"
                + "Room        : " + (r.getRoomId().isEmpty() ? "-" : wardService.nameOf(r.getRoomId())) + "\n"
                + "Raised      : " + r.getRequestDate() + "\n"
                + "Completed   : " + r.getCompletedDate() + "\n\n"
                + "MY CLINICAL QUESTION\n--------------------\n"
                + (r.getClinicalNotes().isEmpty() ? "(none recorded)" : r.getClinicalNotes())
                + "\n\nFINDING\n-------\n" + r.getResultNotes());
        area.setEditable(false);
        area.setFont(Theme.FONT_MONO);
        area.setCaretPosition(0);
        JScrollPane sp = UIComponents.scrollableArea(area);
        sp.setPreferredSize(new Dimension(540, 320));
        JOptionPane.showMessageDialog(this, sp, "Result - " + r.getRequestId(),
                JOptionPane.PLAIN_MESSAGE);
    }

    /** Shows each assessment as "id - date - diagnosis", with a "not attached" option. */
    private static class AssessmentRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean selected, boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value == null) {
                setText("Not attached to an assessment");
            } else if (value instanceof Assessment) {
                Assessment a = (Assessment) value;
                String diagnosis = a.getDiagnosis();
                if (diagnosis.length() > 40) diagnosis = diagnosis.substring(0, 39) + "...";
                setText(a.getAssessmentId() + "  -  " + a.getDate() + "  -  " + diagnosis);
            }
            return this;
        }
    }
}
