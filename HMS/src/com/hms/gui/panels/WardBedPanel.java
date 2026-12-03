package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Charts;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Bed;
import com.hms.model.User;
import com.hms.model.Ward;
import com.hms.service.BedService;
import com.hms.service.UserService;
import com.hms.service.WardService;

import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

/**
 * Ward and bed occupancy: a bar chart of occupancy per ward, plus the
 * bed-by-bed detail underneath. Wards above 85% are flagged.
 */
public class WardBedPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private static final int HIGH_OCCUPANCY = 85;

    private final WardService wardService = new WardService();
    private final BedService bedService = new BedService();
    private final UserService userService = new UserService();

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{Messages.t("bed.ward"), "Bed", Messages.t("common.status"),
                    Messages.t("common.patient")}, 0) {
        private static final long serialVersionUID = 1L;
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public WardBedPanel(User viewer) {
        UIComponents.styleTable(table);
        UIComponents.colourStatusColumn(table, 2);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel chart = UIComponents.titledCard(Messages.t("page.beds.title"));
        chart.add(buildOccupancyChart(), BorderLayout.CENTER);
        chart.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(chart);
        body.add(javax.swing.Box.createVerticalStrut(12));

        JScrollPane sp = UIComponents.scrollableTable(table);
        sp.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(sp);

        reload();
        layoutPage(body, warningNote());
    }

    @Override protected String getPageTitle() { return Messages.t("page.beds.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.beds.sub"); }

    private JPanel buildOccupancyChart() {
        List<Charts.Bar> bars = new ArrayList<>();
        for (Ward w : wardService.getAll()) {
            List<Bed> beds = bedService.getByWard(w.getWardId());
            if (beds.isEmpty()) continue;
            int pct = bedService.occupancyPercent(w.getWardId());
            bars.add(new Charts.Bar(w.getName() + "  " + pct + "%", pct,
                    pct >= HIGH_OCCUPANCY ? Theme.DANGER : Theme.MEDICAL_BLUE));
        }
        JPanel host = new JPanel(new BorderLayout());
        host.setOpaque(false);
        host.add(bars.isEmpty()
                ? UIComponents.emptyState(Messages.t("common.none.found"), "")
                : Charts.barChart(bars, 620), BorderLayout.CENTER);
        return host;
    }

    /** Names any ward that has crossed the high-occupancy threshold. */
    private String warningNote() {
        List<String> hot = new ArrayList<>();
        for (Ward w : wardService.getAll()) {
            if (bedService.getByWard(w.getWardId()).isEmpty()) continue;
            if (bedService.occupancyPercent(w.getWardId()) >= HIGH_OCCUPANCY) {
                hot.add(w.getName());
            }
        }
        if (hot.isEmpty()) return "";
        return Messages.t("bed.high") + ": " + String.join(", ", hot);
    }

    private void reload() {
        model.setRowCount(0);
        for (Ward w : wardService.getAll()) {
            for (Bed b : bedService.getByWard(w.getWardId())) {
                User p = b.getPatientId().isEmpty() ? null
                        : userService.findById(b.getPatientId());
                model.addRow(new Object[]{w.getName(), b.getLabel(),
                        Messages.t("bed." + b.getStatus().name()),
                        p == null ? "-" : p.getFullName()});
            }
        }
    }
}
