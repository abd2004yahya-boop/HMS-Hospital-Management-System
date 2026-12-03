package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Charts;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Appointment;
import com.hms.model.Bed;
import com.hms.model.Billing;
import com.hms.model.Department;
import com.hms.model.Doctor;
import com.hms.model.EmergencyCase;
import com.hms.model.LabRequest;
import com.hms.model.User;
import com.hms.service.AppointmentService;
import com.hms.service.BedService;
import com.hms.service.BillingService;
import com.hms.service.DepartmentService;
import com.hms.service.EmergencyService;
import com.hms.service.LabRequestService;
import com.hms.service.UserService;

import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The operational dashboard: live counts for the whole hospital, plus two
 * charts. Every figure is calculated from the stored records at the moment the
 * screen opens - nothing here is hard-coded.
 */
public class HospitalOverviewPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final UserService userService = new UserService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final BillingService billingService = new BillingService();
    private final LabRequestService labRequestService = new LabRequestService();
    private final BedService bedService = new BedService();
    private final EmergencyService emergencyService = new EmergencyService();
    private final DepartmentService departmentService = new DepartmentService();

    public HospitalOverviewPanel(User viewer) {
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        body.add(buildStats());
        body.add(javax.swing.Box.createVerticalStrut(14));
        body.add(buildCharts());

        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        layoutPage(scroll, viewer == null ? "" : Messages.t("role." + viewer.getRole()));
    }

    @Override protected String getPageTitle() { return Messages.t("page.overview.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.overview.sub"); }

    private JPanel buildStats() {
        String today = LocalDate.now().toString();

        int patients = userService.getAllPatients().size();
        int doctors = userService.getAllDoctors().size();
        int nurses = userService.getAllNurses().size();

        int todayCount = 0, waiting = 0, completed = 0;
        for (Appointment a : appointmentService.getAll()) {
            if (today.equals(a.getDate())) todayCount++;
            if (a.getStatus() == Appointment.Status.WAITING
                    || a.getStatus() == Appointment.Status.CHECKED_IN) waiting++;
            if (a.getStatus() == Appointment.Status.COMPLETED) completed++;
        }

        int pendingLab = 0, pendingImaging = 0;
        for (LabRequest r : labRequestService.getAll()) {
            if (r.getStatus() == LabRequest.Status.COMPLETED
                    || r.getStatus() == LabRequest.Status.CANCELLED) continue;
            if (r.getType() == LabRequest.RequestType.LAB_TEST) pendingLab++;
            else pendingImaging++;
        }

        int free = bedService.getByStatus(Bed.Status.AVAILABLE).size();
        int occupied = bedService.getByStatus(Bed.Status.OCCUPIED).size();

        double outstanding = 0;
        for (Billing b : billingService.getAll()) {
            if (b.getStatus() != Billing.Status.PAID) outstanding += b.getFinalAmount();
        }

        List<JPanel> row1 = UIComponents.cards(
                UIComponents.statCard("●", String.valueOf(patients),
                        Messages.t("stat.totalPatients"), Theme.MEDICAL_BLUE),
                UIComponents.statCard("✚", String.valueOf(doctors),
                        Messages.t("stat.totalDoctors"), Theme.TEAL),
                UIComponents.statCard("♥", String.valueOf(nurses),
                        Messages.t("stat.totalNurses"), Theme.NAVY),
                UIComponents.statCard("▣", String.valueOf(todayCount),
                        Messages.t("stat.todayAppointments"), Theme.MEDICAL_BLUE));

        List<JPanel> row2 = UIComponents.cards(
                UIComponents.statCard("◐", String.valueOf(waiting),
                        Messages.t("stat.waitingPatients"), Theme.WARNING),
                UIComponents.statCard("⚠", String.valueOf(emergencyService.countOpen()),
                        Messages.t("stat.emergencyCases"), Theme.DANGER),
                UIComponents.statCard("○", String.valueOf(pendingLab),
                        Messages.t("stat.pendingLab"), Theme.WARNING),
                UIComponents.statCard("◑", String.valueOf(pendingImaging),
                        Messages.t("stat.pendingImaging"), Theme.WARNING));

        List<JPanel> row3 = UIComponents.cards(
                UIComponents.statCard("□", String.valueOf(free),
                        Messages.t("stat.availableBeds"), Theme.SUCCESS),
                UIComponents.statCard("■", String.valueOf(occupied),
                        Messages.t("stat.occupiedBeds"), Theme.NAVY),
                UIComponents.statCard("▤", "RM " + String.format("%.2f", outstanding),
                        Messages.t("stat.outstandingBilling"), Theme.DANGER),
                UIComponents.statCard("✔", String.valueOf(completed),
                        Messages.t("stat.completedAppointments"), Theme.SUCCESS));

        JPanel wrap = new JPanel();
        wrap.setOpaque(false);
        wrap.setLayout(new BoxLayout(wrap, BoxLayout.Y_AXIS));
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrap.add(UIComponents.statRow(row1));
        wrap.add(javax.swing.Box.createVerticalStrut(10));
        wrap.add(UIComponents.statRow(row2));
        wrap.add(javax.swing.Box.createVerticalStrut(10));
        wrap.add(UIComponents.statRow(row3));
        return wrap;
    }

    /** Appointments per department, and bed occupancy per ward. */
    private JPanel buildCharts() {
        JPanel row = new JPanel(new java.awt.GridLayout(1, 2, 14, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);

        // appointments per department, resolved through the treating doctor
        List<Charts.Bar> deptBars = new ArrayList<>();
        for (Department d : departmentService.getAll()) {
            int n = 0;
            for (Appointment a : appointmentService.getAll()) {
                User u = userService.findById(a.getDoctorId());
                if (u instanceof Doctor
                        && d.getDepartmentId().equals(((Doctor) u).getDepartmentId())) n++;
            }
            if (n > 0) deptBars.add(new Charts.Bar(d.getName(), n, Theme.MEDICAL_BLUE));
        }
        JPanel left = UIComponents.titledCard(Messages.t("stat.departments"));
        left.add(deptBars.isEmpty()
                ? UIComponents.emptyState(Messages.t("common.none.found"), "")
                : new JScrollPane(Charts.barChart(deptBars, 420)), BorderLayout.CENTER);

        // open emergency cases by triage priority
        List<Charts.Bar> triBars = new ArrayList<>();
        triBars.add(new Charts.Bar(Messages.t("triage.CRITICAL"),
                emergencyService.countOpen(EmergencyCase.Priority.CRITICAL), Theme.DANGER));
        triBars.add(new Charts.Bar(Messages.t("triage.URGENT"),
                emergencyService.countOpen(EmergencyCase.Priority.URGENT), Theme.WARNING));
        triBars.add(new Charts.Bar(Messages.t("triage.NORMAL"),
                emergencyService.countOpen(EmergencyCase.Priority.NORMAL), Theme.SUCCESS));
        JPanel right = UIComponents.titledCard(Messages.t("stat.emergencyCases"));
        right.add(Charts.barChart(triBars, 420), BorderLayout.CENTER);

        row.add(left);
        row.add(right);
        row.setPreferredSize(new Dimension(900, 220));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 240));
        return row;
    }
}
