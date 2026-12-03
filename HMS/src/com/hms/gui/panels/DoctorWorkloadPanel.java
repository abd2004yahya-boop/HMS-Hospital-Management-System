package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Charts;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Appointment;
import com.hms.model.Doctor;
import com.hms.model.User;
import com.hms.security.AccessControl;
import com.hms.service.AppointmentService;
import com.hms.service.DepartmentService;
import com.hms.service.UserService;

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
 * Operational workload per doctor: how many appointments they hold, how many
 * are finished, waiting or cancelled, and a derived HIGH / MEDIUM / LOW band.
 * <p>
 * This is scheduling analytics only. It says nothing about clinical quality.
 */
public class DoctorWorkloadPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    /** Total-appointment thresholds for the workload band. */
    private static final int HIGH = 8;
    private static final int MEDIUM = 6;

    private final UserService userService = new UserService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final DepartmentService departmentService = new DepartmentService();

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{Messages.t("common.doctor"), Messages.t("common.department"),
                    Messages.t("workload.appointments"), Messages.t("workload.completed"),
                    Messages.t("workload.waiting"), Messages.t("workload.cancelled"),
                    Messages.t("workload.level")}, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };

    private final JTable table = new JTable(model);

    public DoctorWorkloadPanel(User viewer) {
        // DEFENCE IN DEPTH. The factory has already refused an unauthorised
        // request before reaching this constructor, so this second check only
        // matters if the panel is ever constructed directly - by a future screen,
        // by a restored session, or by a test. A screen this sensitive should not
        // depend on one caller remembering to ask first.
        if (!AccessControl.canOpen(viewer, "Doctor Workload")) {
            AccessControl.recordDenial(viewer, "Doctor Workload");
            layoutPage(com.hms.gui.PanelFactory.accessDenied(viewer, "Doctor Workload"));
            return;
        }

        UIComponents.styleTable(table);
        UIComponents.colourStatusColumn(table, 6);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel chartCard = UIComponents.titledCard(Messages.t("workload.appointments"));
        chartCard.add(buildChart(), BorderLayout.CENTER);
        chartCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(chartCard);
        body.add(javax.swing.Box.createVerticalStrut(12));

        JScrollPane sp = UIComponents.scrollableTable(table);
        sp.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(sp);

        reload();
        layoutPage(body);
    }

    @Override
    protected String getPageTitle() {
        return Messages.t("page.workload.title");
    }

    @Override
    protected String getPageSubtitle() {
        return Messages.t("page.workload.sub");
    }

    private JPanel buildChart() {
        List<Charts.Bar> bars = new ArrayList<>();

        for (Doctor d : userService.getAllDoctors()) {
            int total = appointmentService.getByDoctor(d.getUserId()).size();

            if (total == 0) {
                continue;
            }

            bars.add(new Charts.Bar(
                    d.getFullName(),
                    total,
                    total >= HIGH
                            ? Theme.DANGER
                            : total >= MEDIUM
                                ? Theme.WARNING
                                : Theme.SUCCESS
            ));
        }

        JPanel host = new JPanel(new BorderLayout());
        host.setOpaque(false);

        host.add(
                bars.isEmpty()
                        ? UIComponents.emptyState(Messages.t("common.none.found"), "")
                        : new JScrollPane(Charts.barChart(bars, 620)),
                BorderLayout.CENTER
        );

        return host;
    }

    private void reload() {
        model.setRowCount(0);

        for (Doctor d : userService.getAllDoctors()) {
            int total = 0;
            int done = 0;
            int waiting = 0;
            int cancelled = 0;

            for (Appointment a : appointmentService.getByDoctor(d.getUserId())) {
                total++;

                switch (a.getStatus()) {
                    case COMPLETED:
                        done++;
                        break;

                    case CANCELLED:
                        cancelled++;
                        break;

                    default:
                        if (a.getStatus().isActive()) {
                            waiting++;
                        }
                        break;
                }
            }

            /*
             * Workload is based on the total number of appointments:
             * 0-5  = LOW
             * 6-7  = MEDIUM
             * 8+   = HIGH
             */
            String band = total >= HIGH
                    ? "HIGH"
                    : total >= MEDIUM
                        ? "MEDIUM"
                        : "LOW";

            String dept = "-";

            com.hms.model.Department dep =
                    departmentService.findById(d.getDepartmentId());

            if (dep != null) {
                dept = dep.getName();
            }

            model.addRow(new Object[]{
                    d.getFullName(),
                    dept,
                    total,
                    done,
                    waiting,
                    cancelled,
                    Messages.t("workload." + band)
            });
        }
    }
}