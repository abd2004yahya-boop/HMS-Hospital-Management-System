package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Notification;
import com.hms.model.User;
import com.hms.service.NotificationService;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;

/** The user's inbox: messages the system raised for them. */
public class NotificationCentrePanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final NotificationService service = new NotificationService();
    private final User user;
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID", Messages.t("common.date"), Messages.t("common.time"),
                    Messages.t("common.status"), Messages.t("common.notes")}, 0) {
        private static final long serialVersionUID = 1L;
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public NotificationCentrePanel(User user) {
        this.user = user;
        UIComponents.styleTable(table);
        UIComponents.setColumnWidths(table, 60, 90, 60, 90, 460);

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.add(UIComponents.scrollableTable(table), BorderLayout.CENTER);
        body.add(buildToolbar(), BorderLayout.SOUTH);

        reload();
        layoutPage(body);
    }

    @Override protected String getPageTitle() { return Messages.t("page.notifications.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.notifications.sub"); }

    private JPanel buildToolbar() {
        JPanel bar = UIComponents.toolbar();
        JButton read = UIComponents.secondaryButton(Messages.t("notif.markRead"));
        read.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) { showWarning(Messages.t("triage.selectFirst")); return; }
            service.markRead(String.valueOf(model.getValueAt(row, 0)));
            reload();
        });
        JButton all = UIComponents.primaryButton(Messages.t("notif.markAllRead"));
        all.addActionListener(e -> { service.markAllRead(user.getUserId()); reload(); });
        JButton refresh = UIComponents.secondaryButton(Messages.t("common.refresh"));
        refresh.addActionListener(e -> reload());
        bar.add(read);
        bar.add(all);
        bar.add(refresh);
        return bar;
    }

    private void reload() {
        model.setRowCount(0);
        for (Notification n : service.getForUser(user.getUserId())) {
            model.addRow(new Object[]{n.getNotificationId(), n.getDate(), n.getTime(),
                    n.isRead() ? Messages.t("common.yes") : Messages.t("stat.unread"),
                    n.getMessage()});
        }
        if (model.getRowCount() == 0) showInfo(Messages.t("notif.empty"));
    }
}
