package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.EmergencyCase;
import com.hms.model.User;
import com.hms.service.EmergencyService;
import com.hms.service.UserService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;

/**
 * The triage board: open emergency attendances, most urgent first.
 * <p>
 * Priorities are set by staff, never inferred. A red banner appears whenever at
 * least one critical case is open, so it cannot be missed.
 */
public class EmergencyTriagePanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final EmergencyService emergencyService = new EmergencyService();
    private final UserService userService = new UserService();
    private final User viewer;
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID", Messages.t("triage.priority"), Messages.t("common.patient"),
                    Messages.t("triage.complaint"), Messages.t("triage.arrived"),
                    Messages.t("common.status"), Messages.t("common.doctor")}, 0) {
        private static final long serialVersionUID = 1L;
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JPanel banner = new JPanel(new BorderLayout());

    public EmergencyTriagePanel(User viewer) {
        this.viewer = viewer;

        UIComponents.styleTable(table);
        UIComponents.colourStatusColumn(table, 1);

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.add(banner, BorderLayout.NORTH);
        body.add(UIComponents.scrollableTable(table), BorderLayout.CENTER);
        body.add(buildToolbar(), BorderLayout.SOUTH);

        reload();
        layoutPage(body);
    }

    @Override protected String getPageTitle() { return Messages.t("page.triage.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.triage.sub"); }

    private JPanel buildToolbar() {
        JPanel bar = UIComponents.toolbar();
        JButton refresh = UIComponents.secondaryButton(Messages.t("common.refresh"));
        refresh.addActionListener(e -> reload());
        bar.add(refresh);

        // Doctors may pick up the case at the top of the board.
        if (viewer instanceof com.hms.model.Doctor) {
            JButton take = UIComponents.primaryButton(Messages.t("triage.take"));
            take.addActionListener(e -> takeSelected());
            bar.add(take);
        }
        return bar;
    }

    private void takeSelected() {
        int row = table.getSelectedRow();
        if (row < 0) { showWarning(Messages.t("triage.selectFirst")); return; }
        String id = String.valueOf(model.getValueAt(row, 0));
        EmergencyCase c = emergencyService.findById(id);
        if (c == null) { showError(Messages.t("common.error")); return; }
        c.setDoctorId(viewer.getUserId());
        c.setStatus(EmergencyCase.Status.IN_TREATMENT);
        emergencyService.update(c);
        reload();
        showSuccess(Messages.t("triage.taken"));
    }

    /** Rebuilds the table and the critical banner from stored records. */
    private void reload() {
        model.setRowCount(0);
        int critical = 0;
        for (EmergencyCase c : emergencyService.getOpenByPriority()) {
            if (c.getPriority() == EmergencyCase.Priority.CRITICAL) critical++;
            User p = userService.findById(c.getPatientId());
            User d = c.getDoctorId().isEmpty() ? null : userService.findById(c.getDoctorId());
            model.addRow(new Object[]{
                    c.getCaseId(),
                    Messages.t("triage." + c.getPriority().name()),
                    p == null ? c.getPatientId() : p.getFullName(),
                    c.getComplaint(),
                    c.getArrivalDate() + "  " + c.getArrivalTime(),
                    c.getStatus().getLabel(),
                    d == null ? "-" : d.getFullName()});
        }

        banner.removeAll();
        if (critical > 0) {
            JLabel l = new JLabel("  " + Messages.t("triage.critical.banner") + "  ("
                    + critical + ")  ");
            l.setFont(Theme.FONT_LABEL);
            l.setOpaque(true);
            l.setBackground(Theme.DANGER_BG);
            l.setForeground(Theme.DANGER);
            l.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(0xA82820)),
                    BorderFactory.createEmptyBorder(8, 10, 8, 10)));
            banner.add(l, BorderLayout.CENTER);
        }
        banner.revalidate();
        banner.repaint();
    }
}
