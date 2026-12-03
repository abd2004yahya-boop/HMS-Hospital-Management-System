package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.Bed;
import com.hms.model.CleaningTask;
import com.hms.model.Ward;
import com.hms.service.AuditService;
import com.hms.service.BedService;
import com.hms.service.CleaningTaskService;
import com.hms.service.UserService;
import com.hms.service.WardService;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.List;

/**
 * Housekeeping: the turnaround worklist.
 * <p>
 * Housekeeping was the one operational team with no record of its own. Its work
 * showed up only as a bed left sitting at {@link Bed.Status#CLEANING}, with
 * nothing saying who was dealing with it or when it was raised, and nothing that
 * could be reported on. This screen is the smallest thing that fixes that: a
 * list of jobs, three states, and a way to close one.
 * <p>
 * The closing step is the part that matters. When a bed job is completed here,
 * {@link CleaningTaskService#complete(String, String, String)} releases the bed
 * back to {@link Bed.Status#AVAILABLE} in the same operation, so the ward board
 * becomes correct because housekeeping finished - not because somebody
 * remembered to go and change it on another screen afterwards. That closes the
 * loop between the team that does the work and the board everyone else reads.
 * <p>
 * Nothing clinical is reachable. The worklist names an area and a bed label; it
 * never names the patient who occupied it, and there is no route from here to a
 * medical record, a prescription or a bill.
 */
public class HousekeepingPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AdminStaff staff;
    private final CleaningTaskService taskService = new CleaningTaskService();
    private final WardService wardService = new WardService();
    private final BedService bedService = new BedService();
    private final UserService userService = new UserService();
    private final AuditService auditService = new AuditService();

    private final JComboBox<String> statusFilter = UIComponents.comboBox(
            new String[]{"Open", "Pending", "In Progress", "Completed", "All"});
    private final DefaultTableModel model;
    private final JTable table;

    @Override protected String getPageTitle() {
        return Messages.t("page.HousekeepingPanel.title");
    }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.HousekeepingPanel.sub");
    }

    public HousekeepingPanel(AdminStaff staff) {
        this.staff = staff;

        // Builds the opening worklist from the hospital as it actually stands,
        // once, and only when no jobs have ever been recorded.
        try {
            taskService.seedFromCurrentStateIfEmpty();
        } catch (RuntimeException ex) {
            System.err.println("[HMS] Housekeeping worklist unavailable: " + ex.getMessage());
        }

        model = new DefaultTableModel(new String[]{
                Messages.t("p.hk.col.job.6b02"),
                Messages.t("p.hk.col.status.3e57"),
                Messages.t("p.hk.col.raised.9c14"),
                Messages.t("p.hk.col.area.1d80"),
                Messages.t("p.hk.col.bed.5a36"),
                Messages.t("p.hk.col.task.8f71"),
                Messages.t("p.hk.col.taken.by.2c49"),
                Messages.t("p.hk.col.closed.7b93")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.colourStatusColumn(table, 1);
        UIComponents.setColumnWidths(table, 75, 110, 100, 210, 90, 290, 170, 100);

        JButton startBtn = UIComponents.primaryButton(Messages.t("p.hk.start.job.4d18"));
        JButton doneBtn = UIComponents.successButton(Messages.t("p.hk.mark.cleaned.0a63"));
        JButton raiseBtn = UIComponents.secondaryButton(Messages.t("p.hk.raise.job.7e25"));
        JButton refreshBtn = UIComponents.secondaryButton(Messages.t("p.refresh.63a6"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.status.24a2")));
        toolbar.add(statusFilter);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(startBtn);
        toolbar.add(doneBtn);
        toolbar.add(raiseBtn);
        toolbar.add(refreshBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        statusFilter.addActionListener(e -> refresh());
        refreshBtn.addActionListener(e -> refresh());
        startBtn.addActionListener(e -> start());
        doneBtn.addActionListener(e -> complete());
        raiseBtn.addActionListener(e -> raise());

        refresh();

        layoutPage(body, Messages.t("p.hk.footer.5c81"));
    }

    // ------------------------------------------------------------------

    private void refresh() {
        model.setRowCount(0);
        String filter = (String) statusFilter.getSelectedItem();
        int shown = 0;

        for (CleaningTask t : taskService.getAll()) {
            if (!matchesFilter(filter, t)) continue;
            shown++;
            model.addRow(new Object[]{
                    t.getTaskId(), t.getStatus().getLabel(), t.getRaisedDate(),
                    t.getWardId().isEmpty() ? "-" : wardService.nameOf(t.getWardId()),
                    t.isBedTask() ? bedLabel(t.getBedId()) : "-",
                    t.getDescription(),
                    t.getAssignedTo().isEmpty() ? "-" : userService.nameOf(t.getAssignedTo()),
                    t.getCompletedDate().isEmpty() ? "-" : t.getCompletedDate()});
        }

        int open = taskService.countOpen();
        int bedsWaiting = bedService.getByStatus(Bed.Status.CLEANING).size();

        if (shown == 0) {
            showInfo(Messages.t("p.hk.nothing.matches.2b70"));
        } else if (open == 0) {
            showSuccess(Messages.t("p.hk.worklist.clear.9d42"));
        } else {
            showWarning(open + " " + Messages.t("p.hk.jobs.outstanding.6f18")
                    + (bedsWaiting > 0 ? "  ·  " + bedsWaiting + " "
                        + Messages.t("p.hk.beds.awaiting.turnaround.3a95") : ""));
        }
    }

    private static boolean matchesFilter(String filter, CleaningTask t) {
        if (filter == null || "All".equals(filter)) return true;
        if ("Open".equals(filter)) return !t.isClosed();
        return t.getStatus().getLabel().equals(filter);
    }

    private String bedLabel(String bedId) {
        Bed b = bedService.findById(bedId);
        return b == null ? bedId : b.getLabel();
    }

    private CleaningTask selected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.hk.select.a.job.first.8e04"));
            return null;
        }
        String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
        CleaningTask t = taskService.findById(id);
        if (t == null) showError(Messages.t("p.hk.that.job.no.longer.exists.1c67"));
        return t;
    }

    // ------------------------------------------------------------------

    private void start() {
        CleaningTask t = selected();
        if (t == null) return;
        if (t.isClosed()) {
            showInfo(Messages.t("p.hk.job.already.closed.4a29"));
            return;
        }
        if (t.getStatus() == CleaningTask.Status.IN_PROGRESS) {
            showInfo(Messages.t("p.hk.job.already.in.progress.0b53"));
            return;
        }
        taskService.start(t.getTaskId(), staff.getUserId());
        auditService.log(staff, "CLEANING STARTED",
                t.getTaskId() + " - " + t.getDescription());
        refresh();
        showSuccess(t.getTaskId() + " → " + Messages.t("p.hk.in.progress.7d36"));
    }

    private void complete() {
        CleaningTask t = selected();
        if (t == null) return;
        if (t.isClosed()) {
            showInfo(Messages.t("p.hk.job.already.closed.4a29"));
            return;
        }

        JTextField noteF = UIComponents.textField(26);
        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.add(UIComponents.fieldLabel(Messages.t("p.hk.close.prompt.3f90")
                + "  " + t.getDescription()), BorderLayout.NORTH);
        form.add(noteF, BorderLayout.CENTER);

        if (JOptionPane.showConfirmDialog(this, form,
                Messages.t("p.hk.mark.cleaned.0a63") + " - " + t.getTaskId(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }

        String note = noteF.getText().trim();
        if (note.length() > 200) {
            showError(Messages.t("p.hk.note.too.long.5e72"));
            return;
        }

        boolean bedTask = t.isBedTask();
        taskService.complete(t.getTaskId(), staff.getUserId(), note);
        auditService.log(staff, "CLEANING COMPLETED",
                t.getTaskId() + " - " + t.getDescription()
                        + (bedTask ? " (bed released)" : ""));

        refresh();
        showSuccess(t.getTaskId() + " " + Messages.t("p.hk.closed.ok.1b48")
                + (bedTask ? " " + Messages.t("p.hk.bed.returned.to.service.8c20") : ""));
    }

    /** Lets the team raise a job it has spotted itself, against a real area. */
    private void raise() {
        List<Ward> wards = wardService.getAll();
        if (wards.isEmpty()) {
            showInfo(Messages.t("p.hk.no.areas.registered.6d15"));
            return;
        }

        JComboBox<Ward> wardBox = UIComponents.comboBox(wards.toArray(new Ward[0]));
        JTextField descF = UIComponents.textField(26);

        JPanel fields = new JPanel(new GridLayout(2, 1, 6, 6));
        fields.setOpaque(false);
        fields.add(wardBox);
        fields.add(descF);

        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.add(UIComponents.fieldLabel(Messages.t("p.hk.raise.prompt.9a07")), BorderLayout.NORTH);
        form.add(fields, BorderLayout.CENTER);

        if (JOptionPane.showConfirmDialog(this, form, Messages.t("p.hk.raise.job.7e25"),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }

        Ward ward = (Ward) wardBox.getSelectedItem();
        String description = descF.getText().trim();
        if (ward == null) return;
        if (description.isEmpty()) {
            showError(Messages.t("p.hk.describe.the.job.2e81"));
            return;
        }
        if (description.length() > 120) {
            showError(Messages.t("p.hk.description.too.long.7c53"));
            return;
        }

        CleaningTask t = new CleaningTask(taskService.nextId(), ward.getWardId(), "",
                description, CleaningTask.Status.PENDING, "",
                LocalDate.now().toString(), "", "");
        taskService.add(t);
        auditService.log(staff, "CLEANING RAISED",
                t.getTaskId() + " - " + description + " in " + ward.getName());

        refresh();
        showSuccess(t.getTaskId() + " " + Messages.t("p.hk.added.to.the.worklist.4b96"));
    }
}
