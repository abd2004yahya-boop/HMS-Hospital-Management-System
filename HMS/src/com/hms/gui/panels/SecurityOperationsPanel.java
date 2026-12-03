package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.AuditEntry;
import com.hms.model.Bed;
import com.hms.model.EmergencyCase;
import com.hms.model.Ward;
import com.hms.service.AuditService;
import com.hms.service.BedService;
import com.hms.service.EmergencyService;
import com.hms.service.WardService;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.List;

/**
 * Security: operational awareness, and nothing more.
 * <p>
 * This screen exists because of a specific risk. The obvious way to give the
 * security desk sight of emergency activity would be to hand it the existing
 * {@link EmergencyTriagePanel} - but that screen performs clinical triage: it
 * assigns priority, allocates a doctor and closes a case. A security officer
 * changing a patient's triage priority is not a theoretical problem, it is a
 * patient-safety one. So security gets a read-only board of its own instead.
 * <p>
 * What the officer can see is what an officer needs: how many emergency cases
 * are live and at what priority, so the entrance and corridors can be staffed;
 * which areas are on site; and the record of blocked access attempts, which is
 * genuinely security's business. What the officer cannot see is the patient's
 * presenting complaint, their history, or any clinical note - the board shows
 * activity, not records. Every control on this screen reads; none writes.
 */
public class SecurityOperationsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final EmergencyService emergencyService = new EmergencyService();
    private final AuditService auditService = new AuditService();
    private final WardService wardService = new WardService();
    private final BedService bedService = new BedService();

    private final DefaultTableModel activityModel;
    private final DefaultTableModel accessModel;
    private final DefaultTableModel areaModel;

    @Override protected String getPageTitle() {
        return Messages.t("page.SecurityOperationsPanel.title");
    }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.SecurityOperationsPanel.sub");
    }

    public SecurityOperationsPanel(AdminStaff staff) {
        activityModel = readOnlyModel(new String[]{
                Messages.t("p.sec.col.case.3b17"),
                Messages.t("p.sec.col.priority.8d24"),
                Messages.t("p.sec.col.arrived.5f90"),
                Messages.t("p.sec.col.location.1c48"),
                Messages.t("p.sec.col.state.7a63")});

        accessModel = readOnlyModel(new String[]{
                Messages.t("p.sec.col.when.2e56"),
                Messages.t("p.sec.col.account.9b02"),
                Messages.t("p.sec.col.role.4d71"),
                Messages.t("p.sec.col.attempt.6c39")});

        areaModel = readOnlyModel(new String[]{
                Messages.t("p.sec.col.area.0a84"),
                Messages.t("p.sec.col.category.5e27"),
                Messages.t("p.sec.col.site.location.3f60"),
                Messages.t("p.sec.col.in.service.8b15"),
                Messages.t("p.sec.col.people.present.1d93")});

        JTable activityTable = table(activityModel);
        UIComponents.colourStatusColumn(activityTable, 1);
        UIComponents.setColumnWidths(activityTable, 90, 120, 160, 200, 140);

        JTable accessTable = table(accessModel);
        UIComponents.setColumnWidths(accessTable, 160, 190, 170, 520);

        JTable areaTable = table(areaModel);
        UIComponents.colourStatusColumn(areaTable, 3);
        UIComponents.setColumnWidths(areaTable, 240, 200, 200, 130, 140);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_LABEL);
        tabs.addTab(Messages.t("p.sec.tab.emergency.activity.4e08"),
                UIComponents.scrollableTable(activityTable));
        tabs.addTab(Messages.t("p.sec.tab.blocked.access.9c51"),
                UIComponents.scrollableTable(accessTable));
        tabs.addTab(Messages.t("p.sec.tab.site.areas.2b74"),
                UIComponents.scrollableTable(areaTable));

        JButton refreshBtn = UIComponents.secondaryButton(Messages.t("p.refresh.63a6"));
        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(refreshBtn);
        refreshBtn.addActionListener(e -> refresh());

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(tabs, BorderLayout.CENTER);

        refresh();

        layoutPage(body, Messages.t("p.sec.footer.7d26"));
    }

    private static DefaultTableModel readOnlyModel(String[] columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
    }

    private static JTable table(DefaultTableModel model) {
        JTable t = new JTable(model);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.styleTable(t);
        return t;
    }

    // ------------------------------------------------------------------

    private void refresh() {
        int open = refreshActivity();
        int denials = refreshAccess();
        refreshAreas();

        if (open == 0 && denials == 0) {
            showSuccess(Messages.t("p.sec.all.quiet.6f31"));
        } else if (open > 0) {
            showWarning(open + " " + Messages.t("p.sec.live.emergency.cases.0b47"));
        } else {
            showInfo(denials + " " + Messages.t("p.sec.blocked.attempts.on.record.3e80"));
        }
    }

    /**
     * Emergency activity, deliberately without the clinical detail.
     * The presenting complaint and any clinical note are not read at all.
     */
    private int refreshActivity() {
        activityModel.setRowCount(0);
        List<EmergencyCase> open = emergencyService.getOpenByPriority();
        for (EmergencyCase c : open) {
            activityModel.addRow(new Object[]{
                    c.getId(),
                    c.getPriority().name(),
                    c.getArrivalDate() + " " + c.getArrivalTime(),
                    describeLocation(c),
                    c.getStatus().getLabel()});
        }
        return open.size();
    }

    /**
     * Where the case physically is, resolved from the allocated bed to its ward.
     * Only the place is read; nothing clinical about the case is touched.
     */
    private String describeLocation(EmergencyCase c) {
        String bedId = c.getBedId();
        if (bedId == null || bedId.trim().isEmpty()) {
            return Messages.t("p.sec.not.yet.placed.5a19");
        }
        Bed bed = bedService.findById(bedId);
        if (bed == null) return Messages.t("p.sec.not.yet.placed.5a19");
        String ward = wardService.nameOf(bed.getWardId());
        return (ward == null || ward.isEmpty() ? "-" : ward) + " \u00b7 " + bed.getLabel();
    }

    /** The record of refused screen access - squarely security's business. */
    private int refreshAccess() {
        accessModel.setRowCount(0);
        int n = 0;
        for (AuditEntry e : auditService.getRecent(400)) {
            if (e.getAction() == null || !e.getAction().startsWith("ACCESS DENIED")) continue;
            n++;
            accessModel.addRow(new Object[]{
                    e.getDate() + " " + e.getTime(),
                    e.getUserName(), e.getRole(), e.getDetails()});
        }
        return n;
    }

    /** Which areas exist, whether they are open, and how many people are in them. */
    private void refreshAreas() {
        areaModel.setRowCount(0);
        for (Ward w : wardService.getAll()) {
            int occupied = bedService.countByStatusIn(w.getWardId(), Bed.Status.OCCUPIED);
            areaModel.addRow(new Object[]{
                    w.getName(), w.getType().getLabel(),
                    w.getLocation().isEmpty() ? "-" : w.getLocation(),
                    w.isAvailable() ? "Active" : "Closed",
                    occupied == 0 ? "-" : String.valueOf(occupied)});
        }
    }
}
