package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.LabRequest;
import com.hms.model.Ward;
import com.hms.service.AssessmentService;
import com.hms.service.LabRequestService;
import com.hms.service.UserService;
import com.hms.service.WardService;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.List;

/**
 * Admin Staff: receive and fulfil the lab, X-ray and imaging requests doctors raise.
 * <p>
 * This screen is the middle link of the system's diagnostic loop:
 * <pre>
 *   Doctor raises request (PENDING)
 *      -&gt;  Admin schedules it into a Lab or Imaging Room  (SCHEDULED)
 *      -&gt;  Admin keys in the finding                      (COMPLETED)
 *      -&gt;  the finding is written back onto the patient's assessment record,
 *          where the patient reads it under Medical History.
 * </pre>
 * The write-back is performed by {@code LabRequestService.completeWithResult()},
 * so nobody has to re-type the result anywhere.
 */
public class AdminLabRequestsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final LabRequestService labRequestService = new LabRequestService();
    private final UserService userService = new UserService();
    private final WardService wardService = new WardService();
    private final AssessmentService assessmentService = new AssessmentService();

    private final DefaultTableModel model;
    private final JTable table;
    private final JComboBox<String> statusFilter = UIComponents.comboBox(
            new String[]{"All", "Pending", "Scheduled", "Completed", "Cancelled"});

    @Override protected String getPageTitle() { return Messages.t("page.AdminLabRequestsPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.AdminLabRequestsPanel.sub");
    }

    public AdminLabRequestsPanel() {
        model = new DefaultTableModel(new String[]{
                Messages.t("p.id.b718"), Messages.t("p.status.ec53"), Messages.t("p.raised.b1f3"), Messages.t("p.patient.0112"), Messages.t("p.doctor.cbb6"), Messages.t("p.type.a1fa"),
                Messages.t("p.room.cc3a"), Messages.t("p.clinical.note.dfed"), Messages.t("p.result.8eea")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.colourStatusColumn(table, 1);
        UIComponents.setColumnWidths(table, 64, 96, 96, 165, 165, 140, 155, 230, 260);

        JButton scheduleBtn = UIComponents.primaryButton(Messages.t("p.schedule.into.room.6895"));
        JButton completeBtn = UIComponents.successButton(Messages.t("p.enter.result.complete.27a9"));
        JButton viewBtn = UIComponents.secondaryButton(Messages.t("p.view.full.result.21b3"));
        JButton cancelBtn = UIComponents.dangerButton(Messages.t("p.cancel.request.e00a"));
        JButton refreshBtn = UIComponents.secondaryButton(Messages.t("p.refresh.63a6"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.status.24a2")));
        toolbar.add(statusFilter);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(scheduleBtn);
        toolbar.add(completeBtn);
        toolbar.add(viewBtn);
        toolbar.add(cancelBtn);
        toolbar.add(refreshBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        refresh();

        statusFilter.addActionListener(e -> refresh());
        refreshBtn.addActionListener(e -> refresh());
        scheduleBtn.addActionListener(e -> schedule());
        completeBtn.addActionListener(e -> complete());
        viewBtn.addActionListener(e -> viewResult());
        cancelBtn.addActionListener(e -> cancelRequest());

        layoutPage(body, "A lab test needs a Laboratory; an X-ray or specialised imaging needs an "
                + "X-ray / Imaging Room. Register those assets under Hospital Assets if the room "
                + "list comes up empty.");
    }

    private void refresh() {
        model.setRowCount(0);
        String filter = (String) statusFilter.getSelectedItem();
        int pending = 0;
        for (LabRequest r : labRequestService.getAll()) {
            if (filter != null && !"All".equals(filter)
                    && !r.getStatus().getLabel().equals(filter)) continue;
            if (r.getStatus() == LabRequest.Status.PENDING) pending++;
            model.addRow(new Object[]{
                    r.getRequestId(), r.getStatus().getLabel(), r.getRequestDate(),
                    userService.nameOf(r.getPatientId()),
                    userService.nameOf(r.getDoctorId()),
                    r.getType().getLabel(),
                    r.getRoomId().isEmpty() ? "-" : wardService.nameOf(r.getRoomId()),
                    r.getClinicalNotes().isEmpty() ? "-" : shorten(r.getClinicalNotes()),
                    r.hasResult() ? shorten(r.getResultNotes()) : "-"});
        }
        int totalPending = labRequestService.countPending();
        if (labRequestService.isEmpty()) {
            showInfo(Messages.t("p.no.diagnostic.requests.have.been.raised.0082"));
        } else if (totalPending > 0) {
            showWarning(totalPending + " request(s) are still waiting to be scheduled.");
        } else {
            showSuccess(Messages.t("p.every.diagnostic.request.has.been.scheduled.bc9f"));
        }
    }

    private static String shorten(String s) {
        if (s == null) return "-";
        String t = s.trim();
        return t.length() <= 46 ? t : t.substring(0, 45) + "...";
    }

    private LabRequest selectedRequest() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.select.a.request.in.the.table.0460"));
            return null;
        }
        String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
        LabRequest r = labRequestService.findById(id);
        if (r == null) showError(Messages.t("p.that.request.no.longer.exists.57cb"));
        return r;
    }

    // ---------------- actions ----------------

    private void schedule() {
        LabRequest r = selectedRequest();
        if (r == null) return;
        if (r.getStatus() == LabRequest.Status.COMPLETED) {
            showInfo("Request " + r.getRequestId() + " is already completed.");
            return;
        }
        if (r.getStatus() == LabRequest.Status.CANCELLED) {
            showError("Request " + r.getRequestId() + " was cancelled and cannot be scheduled.");
            return;
        }

        Ward.AssetType required = r.getType().getRequiredAsset();
        List<Ward> rooms = wardService.getAvailableByType(required);
        if (rooms.isEmpty()) {
            UIHelper.warn(this, "There is no available " + required.getLabel() + ".\n\n"
                    + "A " + r.getType().getLabel() + " request must be carried out in a "
                    + required.getLabel() + ".\nAdd one, or mark an existing one Available, "
                    + "under Hospital Assets.");
            showWarning("No available " + required.getLabel() + " to schedule this request into.");
            return;
        }

        JComboBox<Ward> roomBox = UIComponents.comboBox(rooms.toArray(new Ward[0]));
        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.add(new JLabel("<html>Schedule <b>" + r.getType().getLabel() + "</b> for <b>"
                + userService.nameOf(r.getPatientId()) + "</b> into:</html>"), BorderLayout.NORTH);
        form.add(roomBox, BorderLayout.CENTER);

        if (JOptionPane.showConfirmDialog(this, form, "Schedule request " + r.getRequestId(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        Ward chosen = (Ward) roomBox.getSelectedItem();
        if (chosen == null) return;

        labRequestService.scheduleIntoRoom(r.getRequestId(), chosen.getWardId());
        refresh();
        showSuccess("Request " + r.getRequestId() + " scheduled into " + chosen.getName() + ".");
    }

    private void complete() {
        LabRequest r = selectedRequest();
        if (r == null) return;
        if (r.getStatus() == LabRequest.Status.COMPLETED) {
            showInfo("Request " + r.getRequestId() + " is already completed. "
                    + "Use \"View full result\" to read the finding.");
            return;
        }
        if (r.getStatus() == LabRequest.Status.CANCELLED) {
            showError("Request " + r.getRequestId() + " was cancelled.");
            return;
        }

        JTextArea resultArea = UIComponents.textArea(6, 40);
        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.setPreferredSize(new Dimension(500, 250));

        StringBuilder header = new StringBuilder("<html><body style='width:440px'>");
        header.append("<b>").append(r.getType().getLabel()).append("</b> for <b>")
              .append(userService.nameOf(r.getPatientId())).append("</b><br>")
              .append("Requested by ").append(userService.nameOf(r.getDoctorId()))
              .append(" on ").append(r.getRequestDate()).append("<br>");
        if (!r.getClinicalNotes().isEmpty()) {
            header.append("Clinical question: <i>").append(r.getClinicalNotes()).append("</i><br>");
        }
        header.append("<br>Enter the finding below. It will be recorded against the request "
                + "<b>and</b> written onto the patient's assessment record automatically.</body></html>");

        form.add(new JLabel(header.toString()), BorderLayout.NORTH);
        form.add(UIComponents.scrollableArea(resultArea), BorderLayout.CENTER);

        if (JOptionPane.showConfirmDialog(this, form, "Enter result for " + r.getRequestId(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }

        String result = resultArea.getText().trim();
        if (!Validator.isNonEmpty(result)) {
            showError(Messages.t("p.a.result.must.be.entered.before.4b07"));
            return;
        }
        if (result.length() > 600) {
            showError(Messages.t("p.please.keep.the.result.under.600.8fb6"));
            return;
        }

        labRequestService.completeWithResult(r.getRequestId(), result);
        refresh();

        boolean linked = !r.getAssessmentId().isEmpty()
                && assessmentService.findById(r.getAssessmentId()) != null;
        showSuccess("Result recorded for " + r.getRequestId() + (linked
                ? " and added to the patient's assessment " + r.getAssessmentId() + "."
                : ". (This request was not linked to an assessment, so it appears in the "
                  + "patient's Lab & Imaging tab only.)"));
    }

    private void viewResult() {
        LabRequest r = selectedRequest();
        if (r == null) return;
        if (!r.hasResult()) {
            showInfo("Request " + r.getRequestId() + " has no result recorded yet.");
            return;
        }
        JTextArea area = UIComponents.textArea(10, 44);
        area.setText("Request   : " + r.getRequestId() + "  (" + r.getType().getLabel() + ")\n"
                + "Patient   : " + userService.nameOf(r.getPatientId()) + "\n"
                + "Doctor    : " + userService.nameOf(r.getDoctorId()) + "\n"
                + "Room      : " + (r.getRoomId().isEmpty() ? "-" : wardService.nameOf(r.getRoomId())) + "\n"
                + "Requested : " + r.getRequestDate() + "\n"
                + "Completed : " + r.getCompletedDate() + "\n\n"
                + "FINDING\n-------\n" + r.getResultNotes());
        area.setEditable(false);
        area.setCaretPosition(0);
        JScrollPane sp = UIComponents.scrollableArea(area);
        sp.setPreferredSize(new Dimension(520, 300));
        JOptionPane.showMessageDialog(this, sp, "Result - " + r.getRequestId(),
                JOptionPane.PLAIN_MESSAGE);
    }

    private void cancelRequest() {
        LabRequest r = selectedRequest();
        if (r == null) return;
        if (r.getStatus() == LabRequest.Status.COMPLETED) {
            showError(Messages.t("p.a.completed.request.cannot.be.cancelled.bf86"));
            return;
        }
        if (r.getStatus() == LabRequest.Status.CANCELLED) {
            showInfo("Request " + r.getRequestId() + " is already cancelled.");
            return;
        }
        if (!UIHelper.confirm(this, "Cancel request",
                "Cancel " + r.getType().getLabel() + " request " + r.getRequestId() + " for "
                        + userService.nameOf(r.getPatientId()) + "?\n\n"
                        + "The requesting doctor will see it as cancelled.")) {
            return;
        }
        labRequestService.updateStatus(r.getRequestId(), LabRequest.Status.CANCELLED);
        refresh();
        showSuccess("Request " + r.getRequestId() + " was cancelled.");
    }
}
