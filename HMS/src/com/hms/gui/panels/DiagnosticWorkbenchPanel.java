package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.LabRequest;
import com.hms.model.Notification;
import com.hms.model.Ward;
import com.hms.service.AssessmentService;
import com.hms.service.AuditService;
import com.hms.service.LabRequestService;
import com.hms.service.NotificationService;
import com.hms.service.UserService;
import com.hms.service.WardService;
import com.hms.util.Validator;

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
 * The bench a diagnostic technician works at.
 * <p>
 * One class serves both the laboratory and the imaging suite, because the work
 * has the same shape in each: take the request a doctor raised, book it into a
 * room of the right kind, carry it out, and key in the finding. What differs is
 * only <em>which</em> requests are visible and which rooms can fulfil them, and
 * that is a constructor argument rather than a second copy of the screen.
 * <p>
 * The separation is real, not cosmetic. A laboratory technician's instance never
 * loads an X-ray request and cannot open one by any route on this screen; a
 * radiology technician's instance never loads a blood test. Neither can see a
 * patient's medical history, write a prescription, or alter the clinical
 * question the doctor asked - the request's notes are shown read-only, and the
 * only field either technician can write is the result of the test they
 * personally performed.
 * <p>
 * <b>Reuse.</b> Scheduling and completion go through the existing
 * {@link LabRequestService#scheduleIntoRoom(String, String)} and
 * {@link LabRequestService#completeWithResult(String, String)}, which is what
 * writes the finding back onto the patient's assessment record. That write-back
 * is why entering a result here makes it appear in the doctor's Lab / Imaging
 * screen and in the patient's Medical History without anything being re-typed.
 */
public class DiagnosticWorkbenchPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    /** Which half of the diagnostic service this instance serves. */
    public enum Discipline {
        LABORATORY(Ward.AssetType.LAB),
        RADIOLOGY(Ward.AssetType.IMAGING_ROOM);

        private final Ward.AssetType room;
        Discipline(Ward.AssetType room) { this.room = room; }
        public Ward.AssetType getRoomType() { return room; }

        /** @return {@code true} when this discipline is responsible for the request. */
        public boolean owns(LabRequest.RequestType type) {
            return type.getRequiredAsset() == room;
        }
    }

    private final AdminStaff staff;
    private final Discipline discipline;

    private final LabRequestService requestService = new LabRequestService();
    private final UserService userService = new UserService();
    private final WardService wardService = new WardService();
    private final AssessmentService assessmentService = new AssessmentService();
    private final NotificationService notificationService = new NotificationService();
    private final AuditService auditService = new AuditService();

    private final JComboBox<String> statusFilter = UIComponents.comboBox(
            new String[]{"Outstanding", "Pending", "Scheduled", "Completed", "Cancelled", "All"});
    private final DefaultTableModel model;
    private final JTable table;

    @Override protected String getPageTitle() {
        return discipline == Discipline.LABORATORY
                ? Messages.t("page.LaboratoryPanel.title")
                : Messages.t("page.RadiologyPanel.title");
    }

    @Override protected String getPageSubtitle() {
        return discipline == Discipline.LABORATORY
                ? Messages.t("page.LaboratoryPanel.sub")
                : Messages.t("page.RadiologyPanel.sub");
    }

    public DiagnosticWorkbenchPanel(AdminStaff staff, Discipline discipline) {
        this.staff = staff;
        this.discipline = discipline;

        model = new DefaultTableModel(new String[]{
                Messages.t("p.dx.col.request.2c71"),
                Messages.t("p.dx.col.status.9f04"),
                Messages.t("p.dx.col.raised.7b48"),
                Messages.t("p.dx.col.patient.1e36"),
                Messages.t("p.dx.col.requested.by.5a92"),
                Messages.t("p.dx.col.examination.8d15"),
                Messages.t("p.dx.col.room.3c60"),
                Messages.t("p.dx.col.clinical.question.6b27"),
                Messages.t("p.dx.col.result.0a83")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.colourStatusColumn(table, 1);
        UIComponents.setColumnWidths(table, 80, 100, 100, 175, 175, 150, 150, 230, 250);

        JButton bookBtn = UIComponents.primaryButton(Messages.t("p.dx.book.into.room.4e18"));
        JButton resultBtn = UIComponents.successButton(Messages.t("p.dx.enter.result.9c35"));
        JButton viewBtn = UIComponents.secondaryButton(Messages.t("p.dx.view.report.1d70"));
        JButton refreshBtn = UIComponents.secondaryButton(Messages.t("p.refresh.63a6"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.status.24a2")));
        toolbar.add(statusFilter);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(bookBtn);
        toolbar.add(resultBtn);
        toolbar.add(viewBtn);
        toolbar.add(refreshBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        statusFilter.addActionListener(e -> refresh());
        refreshBtn.addActionListener(e -> refresh());
        bookBtn.addActionListener(e -> bookIntoRoom());
        resultBtn.addActionListener(e -> enterResult());
        viewBtn.addActionListener(e -> viewReport());

        refresh();

        layoutPage(body, discipline == Discipline.LABORATORY
                ? Messages.t("p.dx.lab.footer.5b19")
                : Messages.t("p.dx.rad.footer.2f84"));
    }

    // ------------------------------------------------------------------

    private void refresh() {
        model.setRowCount(0);
        String filter = (String) statusFilter.getSelectedItem();
        int outstanding = 0;
        int shown = 0;

        for (LabRequest r : requestService.getAll()) {
            // The discipline boundary. A request this bench is not responsible
            // for is never loaded, so it cannot be selected or acted upon.
            if (!discipline.owns(r.getType())) continue;

            boolean open = r.getStatus() == LabRequest.Status.PENDING
                    || r.getStatus() == LabRequest.Status.SCHEDULED;
            if (open) outstanding++;

            if (!matchesFilter(filter, r.getStatus(), open)) continue;

            shown++;
            model.addRow(new Object[]{
                    r.getRequestId(), r.getStatus().getLabel(), r.getRequestDate(),
                    userService.nameOf(r.getPatientId()),
                    userService.nameOf(r.getDoctorId()),
                    r.getType().getLabel(),
                    r.getRoomId().isEmpty() ? "-" : wardService.nameOf(r.getRoomId()),
                    r.getClinicalNotes().isEmpty() ? "-" : shorten(r.getClinicalNotes()),
                    r.hasResult() ? shorten(r.getResultNotes()) : "-"});
        }

        if (shown == 0) {
            showInfo(Messages.t("p.dx.nothing.matches.3e59"));
        } else if (outstanding > 0) {
            showWarning(outstanding + " " + Messages.t("p.dx.outstanding.in.this.area.7a26"));
        } else {
            showSuccess(Messages.t("p.dx.all.work.complete.4d81"));
        }
    }

    private static boolean matchesFilter(String filter, LabRequest.Status status, boolean open) {
        if (filter == null || "All".equals(filter)) return true;
        if ("Outstanding".equals(filter)) return open;
        return status.getLabel().equals(filter);
    }

    private static String shorten(String s) {
        if (s == null) return "-";
        String t = s.trim();
        return t.length() <= 46 ? t : t.substring(0, 45) + "...";
    }

    private LabRequest selected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.dx.select.a.request.first.8f02"));
            return null;
        }
        String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
        LabRequest r = requestService.findById(id);
        if (r == null) {
            showError(Messages.t("p.dx.that.request.no.longer.exists.6c41"));
            return null;
        }
        // Defence in depth: even a stale table row cannot reach the other bench.
        if (!discipline.owns(r.getType())) {
            showError(Messages.t("p.dx.not.your.discipline.0b57"));
            return null;
        }
        return r;
    }

    // ------------------------------------------------------------------

    private void bookIntoRoom() {
        LabRequest r = selected();
        if (r == null) return;
        if (r.getStatus() == LabRequest.Status.COMPLETED) {
            showInfo(Messages.t("p.dx.already.completed.5a30"));
            return;
        }
        if (r.getStatus() == LabRequest.Status.CANCELLED) {
            showError(Messages.t("p.dx.request.was.cancelled.2e68"));
            return;
        }

        List<Ward> rooms = wardService.getAvailableByType(discipline.getRoomType());
        if (rooms.isEmpty()) {
            showWarning(Messages.t("p.dx.no.room.available.9d13") + " "
                    + discipline.getRoomType().getLabel() + ".");
            return;
        }

        JComboBox<Ward> roomBox = UIComponents.comboBox(rooms.toArray(new Ward[0]));
        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.add(new JLabel("<html>" + Messages.t("p.dx.book.prompt.6e07") + " <b>"
                + r.getType().getLabel() + "</b> · <b>"
                + userService.nameOf(r.getPatientId()) + "</b></html>"), BorderLayout.NORTH);
        form.add(roomBox, BorderLayout.CENTER);

        if (JOptionPane.showConfirmDialog(this, form,
                Messages.t("p.dx.book.into.room.4e18") + " - " + r.getRequestId(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        Ward chosen = (Ward) roomBox.getSelectedItem();
        if (chosen == null) return;

        requestService.scheduleIntoRoom(r.getRequestId(), chosen.getWardId());
        auditService.log(staff, "DIAGNOSTIC SCHEDULED",
                r.getRequestId() + " (" + r.getType().getLabel() + ") booked into "
                        + chosen.getName());

        refresh();
        showSuccess(r.getRequestId() + " → " + chosen.getName() + ".");
    }

    private void enterResult() {
        LabRequest r = selected();
        if (r == null) return;
        if (r.getStatus() == LabRequest.Status.COMPLETED) {
            showInfo(Messages.t("p.dx.already.completed.5a30"));
            return;
        }
        if (r.getStatus() == LabRequest.Status.CANCELLED) {
            showError(Messages.t("p.dx.request.was.cancelled.2e68"));
            return;
        }

        JTextArea resultArea = UIComponents.textArea(7, 42);
        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.setPreferredSize(new Dimension(520, 280));

        StringBuilder head = new StringBuilder("<html><body style='width:460px'>");
        head.append("<b>").append(r.getType().getLabel()).append("</b> · ")
            .append(userService.nameOf(r.getPatientId())).append("<br>")
            .append("Requested by ").append(userService.nameOf(r.getDoctorId()))
            .append(" on ").append(r.getRequestDate()).append("<br>");
        if (!r.getClinicalNotes().isEmpty()) {
            head.append("Clinical question: <i>").append(r.getClinicalNotes()).append("</i><br>");
        }
        head.append("<br>").append(Messages.t("p.dx.result.prompt.1b94")).append("</body></html>");

        form.add(new JLabel(head.toString()), BorderLayout.NORTH);
        form.add(UIComponents.scrollableArea(resultArea), BorderLayout.CENTER);

        if (JOptionPane.showConfirmDialog(this, form,
                Messages.t("p.dx.enter.result.9c35") + " - " + r.getRequestId(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }

        String result = resultArea.getText().trim();
        if (!Validator.isNonEmpty(result)) {
            showError(Messages.t("p.dx.result.required.7c38"));
            return;
        }
        if (result.length() > 600) {
            showError(Messages.t("p.dx.result.too.long.4a16"));
            return;
        }

        requestService.completeWithResult(r.getRequestId(), result);

        notificationService.push(r.getDoctorId(), Notification.Type.RESULT,
                "The " + r.getType().getLabel().toLowerCase(java.util.Locale.ROOT)
                        + " result for " + userService.nameOf(r.getPatientId())
                        + " is ready.", r.getRequestId());
        notificationService.push(r.getPatientId(), Notification.Type.RESULT,
                "A diagnostic result has been added to your record.", r.getRequestId());
        auditService.log(staff, "DIAGNOSTIC RESULT",
                "Issued result for " + r.getRequestId() + " (" + r.getType().getLabel() + ")");

        boolean linked = !r.getAssessmentId().isEmpty()
                && assessmentService.findById(r.getAssessmentId()) != null;

        refresh();
        showSuccess(Messages.t("p.dx.result.issued.for.3b05") + " " + r.getRequestId()
                + (linked ? " " + Messages.t("p.dx.and.attached.to.assessment.9e20")
                        + " " + r.getAssessmentId() + "." : "."));
    }

    private void viewReport() {
        LabRequest r = selected();
        if (r == null) return;
        if (!r.hasResult()) {
            showInfo(Messages.t("p.dx.no.result.yet.5d72"));
            return;
        }

        JTextArea area = UIComponents.textArea(12, 46);
        area.setText("APU MEDICAL CENTRE - "
                + (discipline == Discipline.LABORATORY ? "LABORATORY" : "IMAGING") + " REPORT\n"
                + "--------------------------------------------\n"
                + "Request     : " + r.getRequestId() + "\n"
                + "Examination : " + r.getType().getLabel() + "\n"
                + "Patient     : " + userService.nameOf(r.getPatientId()) + "\n"
                + "Requested by: " + userService.nameOf(r.getDoctorId()) + "\n"
                + "Room        : " + (r.getRoomId().isEmpty()
                        ? "-" : wardService.nameOf(r.getRoomId())) + "\n"
                + "Requested   : " + r.getRequestDate() + "\n"
                + "Reported    : " + r.getCompletedDate() + "\n\n"
                + "CLINICAL QUESTION\n" + (r.getClinicalNotes().isEmpty()
                        ? "  -" : "  " + r.getClinicalNotes()) + "\n\n"
                + "FINDING\n" + r.getResultNotes());
        area.setFont(Theme.FONT_MONO);
        area.setEditable(false);
        area.setCaretPosition(0);

        JScrollPane sp = UIComponents.scrollableArea(area);
        sp.setPreferredSize(new Dimension(540, 330));
        JOptionPane.showMessageDialog(this, sp,
                Messages.t("p.dx.view.report.1d70") + " - " + r.getRequestId(),
                JOptionPane.PLAIN_MESSAGE);
    }
}
