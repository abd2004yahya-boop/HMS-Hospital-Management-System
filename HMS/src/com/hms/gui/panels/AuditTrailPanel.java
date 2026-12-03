package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AuditEntry;
import com.hms.model.User;
import com.hms.security.AccessControl;
import com.hms.service.AuditService;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.Locale;

/** System activity log, newest first, with a free-text filter. */
public class AuditTrailPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private static final int PAGE = 400;

    private final AuditService service = new AuditService();
    private final JTextField filter = UIComponents.textField(18);
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{Messages.t("common.date"), Messages.t("common.time"),
                    Messages.t("common.name"), "Role", "Action", Messages.t("common.notes")}, 0) {
        private static final long serialVersionUID = 1L;
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public AuditTrailPanel(User viewer) {
        // DEFENCE IN DEPTH. The factory has already refused an unauthorised
        // request before reaching this constructor, so this second check only
        // matters if the panel is ever constructed directly - by a future screen,
        // by a restored session, or by a test. A screen this sensitive should not
        // depend on one caller remembering to ask first.
        if (!AccessControl.canOpen(viewer, "Audit Trail")) {
            AccessControl.recordDenial(viewer, "Audit Trail");
            layoutPage(com.hms.gui.PanelFactory.accessDenied(viewer, "Audit Trail"));
            return;
        }

        UIComponents.styleTable(table);
        UIComponents.setColumnWidths(table, 90, 75, 150, 110, 170, 320);

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.add(buildToolbar(), BorderLayout.NORTH);
        body.add(UIComponents.scrollableTable(table), BorderLayout.CENTER);

        reload();
        layoutPage(body);
    }

    @Override protected String getPageTitle() { return Messages.t("page.audit.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.audit.sub"); }

    private JPanel buildToolbar() {
        JPanel bar = UIComponents.toolbarCard();
        bar.add(UIComponents.fieldLabel(Messages.t("common.search")));
        bar.add(filter);
        JButton go = UIComponents.primaryButton(Messages.t("common.search"));
        go.addActionListener(e -> reload());
        filter.addActionListener(e -> reload());
        JButton clear = UIComponents.secondaryButton(Messages.t("common.refresh"));
        clear.addActionListener(e -> { filter.setText(""); reload(); });
        bar.add(go);
        bar.add(clear);
        return bar;
    }

    private void reload() {
        model.setRowCount(0);
        String q = filter.getText().trim().toLowerCase(Locale.ROOT);
        for (AuditEntry e : service.getRecent(PAGE)) {
            String hay = (e.getUserName() + " " + e.getRole() + " " + e.getAction() + " "
                    + e.getDetails()).toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !hay.contains(q)) continue;
            model.addRow(new Object[]{e.getDate(), e.getTime(), e.getUserName(),
                    e.getRole(), e.getAction(), e.getDetails()});
        }
        if (model.getRowCount() == 0) showInfo(Messages.t("common.none.found"));
    }
}
