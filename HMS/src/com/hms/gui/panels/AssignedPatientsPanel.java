package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Bed;
import com.hms.model.Nurse;
import com.hms.model.User;
import com.hms.model.VitalSign;
import com.hms.model.Ward;
import com.hms.service.BedService;
import com.hms.service.UserService;
import com.hms.service.VitalSignService;
import com.hms.service.WardService;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;

/**
 * The patients currently occupying beds on the nurse's ward, with their most
 * recent observations. A nurse posted to no ward sees every occupied bed in the
 * hospital instead of an empty screen.
 */
public class AssignedPatientsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final Nurse nurse;
    private final BedService bedService = new BedService();
    private final WardService wardService = new WardService();
    private final UserService userService = new UserService();
    private final VitalSignService vitalService = new VitalSignService();

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{Messages.t("bed.ward"), "Bed", Messages.t("common.patient"),
                    Messages.t("vitals.bp"), Messages.t("vitals.hr"),
                    Messages.t("vitals.temp"), Messages.t("common.date")}, 0) {
        private static final long serialVersionUID = 1L;
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public AssignedPatientsPanel(Nurse nurse) {
        this.nurse = nurse;
        UIComponents.styleTable(table);

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        JPanel bar = UIComponents.toolbar();
        JButton refresh = UIComponents.secondaryButton(Messages.t("common.refresh"));
        refresh.addActionListener(e -> reload());
        bar.add(refresh);
        body.add(bar, BorderLayout.NORTH);
        body.add(UIComponents.scrollableTable(table), BorderLayout.CENTER);

        reload();
        layoutPage(body, Messages.t("vitals.disclaimer"));
    }

    @Override protected String getPageTitle() { return Messages.t("page.assigned.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.assigned.sub"); }

    private void reload() {
        model.setRowCount(0);
        for (Ward w : wardService.getAll()) {
            // A nurse with a ward sees only that ward.
            if (nurse.hasWard() && !nurse.getWardId().equals(w.getWardId())) continue;
            for (Bed b : bedService.getByWard(w.getWardId())) {
                if (!b.isOccupied() || b.getPatientId().isEmpty()) continue;
                User p = userService.findById(b.getPatientId());
                VitalSign v = vitalService.latestFor(b.getPatientId());
                model.addRow(new Object[]{w.getName(), b.getLabel(),
                        p == null ? b.getPatientId() : p.getFullName(),
                        v == null ? "-" : v.getBloodPressure(),
                        v == null ? "-" : String.valueOf(v.getHeartRate()),
                        v == null ? "-" : String.valueOf(v.getTemperature()),
                        v == null ? "-" : v.getDate()});
            }
        }
        if (model.getRowCount() == 0) showInfo(Messages.t("common.none.found"));
    }
}
