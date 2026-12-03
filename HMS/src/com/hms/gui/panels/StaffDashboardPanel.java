package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.Appointment;
import com.hms.model.Bed;
import com.hms.model.Billing;
import com.hms.model.CleaningTask;
import com.hms.model.LabRequest;
import com.hms.model.Prescription;
import com.hms.model.StaffProfile;
import com.hms.model.Ward;
import com.hms.security.AccessControl;
import com.hms.service.AppointmentService;
import com.hms.service.BedService;
import com.hms.service.BillingService;
import com.hms.service.CleaningTaskService;
import com.hms.service.EmergencyService;
import com.hms.service.LabRequestService;
import com.hms.service.PrescriptionService;
import com.hms.service.UserService;
import com.hms.service.WaitingListService;
import com.hms.service.WardService;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The landing screen for every member of administrative staff except the System
 * Administrator, who keeps the existing {@link AdminDashboardPanel}.
 * <p>
 * One screen serves eleven different jobs, because a dashboard is the same idea
 * in each of them - "what is waiting for me this morning" - even though the
 * answer is completely different. The figures shown are chosen from the
 * signed-in account's {@link StaffProfile}, so the pharmacy sees a dispensing
 * queue and housekeeping sees outstanding turnarounds, and neither is shown a
 * number belonging to the other. Every figure is computed live through the
 * service layer; nothing here is hard-coded.
 * <p>
 * The screen also prints the account's own permissions, which is the clearest
 * possible statement of least privilege: a member of staff can see exactly what
 * their account may open, and by implication what it may not.
 */
public class StaffDashboardPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AdminStaff staff;

    @Override protected String getPageTitle() {
        return Messages.t("page.StaffDashboardPanel.title");
    }

    @Override protected String getPageSubtitle() {
        return staff.getProfile().getDescription();
    }

    public StaffDashboardPanel(AdminStaff staff) {
        this.staff = staff;

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel stats = UIComponents.statRow(buildCards());
        stats.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(stats);
        body.add(Box.createVerticalStrut(Theme.PAD));

        JPanel scope = UIComponents.titledCard(Messages.t("p.your.access.d41c"));
        scope.add(buildScope(), BorderLayout.CENTER);
        scope.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(scope);
        body.add(Box.createVerticalGlue());

        showInfo(Messages.t("p.signed.in.as.7b21") + " " + staff.getProfile().getLabel()
                + "  ·  " + LocalDate.now());

        layoutPage(body, Messages.t("p.staff.dashboard.footer.1c70"));
    }

    // ------------------------------------------------------------------
    // the figures, chosen by job
    // ------------------------------------------------------------------

    private List<JPanel> buildCards() {
        switch (staff.getProfile()) {
            case RECEPTION:       return receptionCards();
            case ACCOUNTING:      return financeCards(false);
            case BILLING:         return financeCards(true);
            case PHARMACY:        return pharmacyCards();
            case LABORATORY:      return diagnosticCards(true);
            case RADIOLOGY:       return diagnosticCards(false);
            case WARD_SUPPORT:    return wardCards();
            case SECURITY:        return securityCards();
            case MAINTENANCE:     return maintenanceCards();
            case HOUSEKEEPING:    return housekeepingCards();
            case GENERAL_SUPPORT: return supportCards();
            default:              return supportCards();
        }
    }

    private List<JPanel> receptionCards() {
        AppointmentService appointments = new AppointmentService();
        UserService users = new UserService();
        String today = LocalDate.now().toString();

        int todays = 0;
        int awaiting = 0;
        int arrived = 0;
        for (Appointment a : appointments.getAll()) {
            if (!today.equals(a.getDate())) continue;
            if (a.getStatus() == Appointment.Status.CANCELLED) continue;
            todays++;
            if (a.getStatus() == Appointment.Status.PENDING) awaiting++;
            if (a.getStatus().hasArrived()) arrived++;
        }
        int queued = new WaitingListService().getAll().size();

        return UIComponents.cards(
                UIComponents.statCard("▣", String.valueOf(todays),
                        Messages.t("p.card.appointments.today.5a1c"), Theme.MEDICAL_BLUE),
                UIComponents.statCard("○", String.valueOf(awaiting),
                        Messages.t("p.card.awaiting.confirmation.c33a"),
                        awaiting > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("▶", String.valueOf(arrived),
                        Messages.t("p.card.checked.in.today.6b41"), Theme.SUCCESS),
                UIComponents.statCard("●", String.valueOf(users.getActivePatients().size()),
                        Messages.t("p.card.registered.patients.9d22"), Theme.NAVY),
                UIComponents.statCard("◐", String.valueOf(queued),
                        Messages.t("p.card.on.the.waiting.list.4f70"), Theme.NAVY));
    }

    private List<JPanel> financeCards(boolean counter) {
        BillingService billing = new BillingService();
        List<Billing> bills = billing.getAll();
        double billed = billing.totalOf(bills, false);
        double collected = billing.totalOf(bills, true);
        double outstanding = billed - collected;
        int unpaid = 0;
        for (Billing b : bills) {
            if (!b.isSettled()) unpaid++;
        }

        return UIComponents.cards(
                UIComponents.statCard("▤", String.format("RM %,.0f", billed),
                        Messages.t("p.card.total.billed.a1d9"), Theme.NAVY),
                UIComponents.statCard("✔", String.format("RM %,.0f", collected),
                        Messages.t("p.card.total.collected.7c2e"), Theme.SUCCESS),
                UIComponents.statCard("▲", String.format("RM %,.0f", outstanding),
                        Messages.t("p.card.outstanding.0d5b"),
                        outstanding > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("▨", String.valueOf(unpaid),
                        counter ? Messages.t("p.card.invoices.to.collect.b30f")
                                : Messages.t("p.card.unsettled.invoices.e6c1"),
                        unpaid > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("●", String.valueOf(bills.size()),
                        Messages.t("p.card.invoices.on.file.22a4"), Theme.MEDICAL_BLUE));
    }

    private List<JPanel> pharmacyCards() {
        PrescriptionService prescriptions = new PrescriptionService();
        int pending = prescriptions.getByDispenseStatus(
                Prescription.DispenseStatus.PENDING).size();
        int processing = prescriptions.getByDispenseStatus(
                Prescription.DispenseStatus.PROCESSING).size();
        int dispensed = prescriptions.getByDispenseStatus(
                Prescription.DispenseStatus.DISPENSED).size();

        int dispensedToday = 0;
        String today = LocalDate.now().toString();
        for (Prescription p : prescriptions.getAll()) {
            if (p.isDispensed() && today.equals(p.getDispensedDate())) dispensedToday++;
        }

        return UIComponents.cards(
                UIComponents.statCard("○", String.valueOf(pending),
                        Messages.t("p.card.awaiting.dispensing.4a11"),
                        pending > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("◐", String.valueOf(processing),
                        Messages.t("p.card.being.prepared.8f39"), Theme.MEDICAL_BLUE),
                UIComponents.statCard("✔", String.valueOf(dispensedToday),
                        Messages.t("p.card.dispensed.today.2b6d"), Theme.SUCCESS),
                UIComponents.statCard("▨", String.valueOf(dispensed),
                        Messages.t("p.card.dispensed.in.total.51ae"), Theme.NAVY),
                UIComponents.statCard("●", String.valueOf(prescriptions.count()),
                        Messages.t("p.card.prescriptions.on.file.7e32"), Theme.NAVY));
    }

    private List<JPanel> diagnosticCards(boolean laboratory) {
        LabRequestService requests = new LabRequestService();
        int pending = 0;
        int scheduled = 0;
        int completed = 0;
        int mine = 0;
        for (LabRequest r : requests.getAll()) {
            boolean isLab = r.getType() == LabRequest.RequestType.LAB_TEST;
            if (isLab != laboratory) continue;
            mine++;
            switch (r.getStatus()) {
                case PENDING:   pending++; break;
                case SCHEDULED: scheduled++; break;
                case COMPLETED: completed++; break;
                default: break;
            }
        }
        Ward.AssetType required = laboratory
                ? Ward.AssetType.LAB : Ward.AssetType.IMAGING_ROOM;
        int rooms = new WardService().getAvailableByType(required).size();

        return UIComponents.cards(
                UIComponents.statCard("○", String.valueOf(pending),
                        Messages.t("p.card.awaiting.processing.5c81"),
                        pending > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("◐", String.valueOf(scheduled),
                        Messages.t("p.card.scheduled.in.a.room.a71c"), Theme.MEDICAL_BLUE),
                UIComponents.statCard("✔", String.valueOf(completed),
                        Messages.t("p.card.results.issued.3d94"), Theme.SUCCESS),
                UIComponents.statCard("▦", String.valueOf(rooms),
                        required.getLabel(), rooms > 0 ? Theme.SUCCESS : Theme.WARNING),
                UIComponents.statCard("●", String.valueOf(mine),
                        Messages.t("p.card.requests.in.my.area.9a05"), Theme.NAVY));
    }

    private List<JPanel> wardCards() {
        BedService beds = new BedService();
        WardService wards = new WardService();
        int total = beds.count();
        int occupied = beds.getByStatus(Bed.Status.OCCUPIED).size();
        int available = beds.getByStatus(Bed.Status.AVAILABLE).size();
        int cleaning = beds.getByStatus(Bed.Status.CLEANING).size();

        return UIComponents.cards(
                UIComponents.statCard("▦",
                        String.valueOf(wards.countByType(Ward.AssetType.INPATIENT_WARD)),
                        Messages.t("p.card.inpatient.wards.b28c"), Theme.NAVY),
                UIComponents.statCard("●", String.valueOf(total),
                        Messages.t("p.card.beds.in.service.f1a3"), Theme.MEDICAL_BLUE),
                UIComponents.statCard("▣", String.valueOf(occupied),
                        Messages.t("p.card.beds.occupied.55d7"), Theme.NAVY),
                UIComponents.statCard("✔", String.valueOf(available),
                        Messages.t("p.card.beds.available.6e19"),
                        available > 0 ? Theme.SUCCESS : Theme.WARNING),
                UIComponents.statCard("◐", String.valueOf(cleaning),
                        Messages.t("p.card.beds.awaiting.cleaning.7b52"),
                        cleaning > 0 ? Theme.WARNING : Theme.SUCCESS));
    }

    private List<JPanel> securityCards() {
        EmergencyService emergencies = new EmergencyService();
        int open = emergencies.countOpen();
        int denials = 0;
        try {
            for (com.hms.model.AuditEntry e : new com.hms.service.AuditService().getRecent(400)) {
                if (e.getAction() != null && e.getAction().startsWith("ACCESS DENIED")) denials++;
            }
        } catch (RuntimeException ex) {
            System.err.println("[HMS] Access-denial count unavailable: " + ex.getMessage());
        }
        int wardsOpen = new WardService().count();
        int bedsOccupied = new BedService().getByStatus(Bed.Status.OCCUPIED).size();

        return UIComponents.cards(
                UIComponents.statCard("⚠", String.valueOf(open),
                        Messages.t("p.card.open.emergency.cases.d7f1"),
                        open > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("▧", String.valueOf(denials),
                        Messages.t("p.card.blocked.access.attempts.3e88"),
                        denials > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("▦", String.valueOf(wardsOpen),
                        Messages.t("p.card.areas.on.site.9c14"), Theme.NAVY),
                UIComponents.statCard("●", String.valueOf(bedsOccupied),
                        Messages.t("p.card.patients.on.the.wards.2f6b"), Theme.MEDICAL_BLUE));
    }

    private List<JPanel> maintenanceCards() {
        WardService wards = new WardService();
        int total = wards.count();
        int outOfService = 0;
        for (Ward w : wards.getAll()) {
            if (!w.isAvailable()) outOfService++;
        }
        int labs = wards.countByType(Ward.AssetType.LAB);
        int imaging = wards.countByType(Ward.AssetType.IMAGING_ROOM);

        return UIComponents.cards(
                UIComponents.statCard("✚", String.valueOf(total),
                        Messages.t("p.card.assets.on.the.register.4d27"), Theme.NAVY),
                UIComponents.statCard("⚠", String.valueOf(outOfService),
                        Messages.t("p.card.out.of.service.8a63"),
                        outOfService > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("✔", String.valueOf(total - outOfService),
                        Messages.t("p.card.in.service.1f09"), Theme.SUCCESS),
                UIComponents.statCard("◐", String.valueOf(labs + imaging),
                        Messages.t("p.card.diagnostic.rooms.6c35"), Theme.MEDICAL_BLUE));
    }

    private List<JPanel> housekeepingCards() {
        CleaningTaskService tasks = new CleaningTaskService();
        int pending = tasks.countByStatus(CleaningTask.Status.PENDING);
        int inProgress = tasks.countByStatus(CleaningTask.Status.IN_PROGRESS);
        int done = tasks.countByStatus(CleaningTask.Status.COMPLETED);
        int bedsWaiting = new BedService().getByStatus(Bed.Status.CLEANING).size();

        return UIComponents.cards(
                UIComponents.statCard("○", String.valueOf(pending),
                        Messages.t("p.card.jobs.pending.ae42"),
                        pending > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("◐", String.valueOf(inProgress),
                        Messages.t("p.card.jobs.in.progress.b917"), Theme.MEDICAL_BLUE),
                UIComponents.statCard("✔", String.valueOf(done),
                        Messages.t("p.card.jobs.completed.3c58"), Theme.SUCCESS),
                UIComponents.statCard("▣", String.valueOf(bedsWaiting),
                        Messages.t("p.card.beds.awaiting.turnaround.7d13"),
                        bedsWaiting > 0 ? Theme.WARNING : Theme.SUCCESS));
    }

    private List<JPanel> supportCards() {
        AppointmentService appointments = new AppointmentService();
        UserService users = new UserService();
        String today = LocalDate.now().toString();
        int todays = 0;
        int unconfirmed = 0;
        for (Appointment a : appointments.getAll()) {
            if (a.getStatus() == Appointment.Status.CANCELLED) continue;
            if (today.equals(a.getDate())) todays++;
            if (a.getStatus() == Appointment.Status.PENDING) unconfirmed++;
        }

        return UIComponents.cards(
                UIComponents.statCard("●", String.valueOf(users.getActivePatients().size()),
                        Messages.t("p.card.registered.patients.9d22"), Theme.MEDICAL_BLUE),
                UIComponents.statCard("▣", String.valueOf(todays),
                        Messages.t("p.card.appointments.today.5a1c"), Theme.NAVY),
                UIComponents.statCard("○", String.valueOf(unconfirmed),
                        Messages.t("p.card.awaiting.confirmation.c33a"),
                        unconfirmed > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("◐",
                        String.valueOf(new WaitingListService().getAll().size()),
                        Messages.t("p.card.on.the.waiting.list.4f70"), Theme.NAVY));
    }

    // ------------------------------------------------------------------
    // the account's own permissions, stated plainly
    // ------------------------------------------------------------------

    private JPanel buildScope() {
        List<String> allowed = new ArrayList<>(AccessControl.permittedScreens(staff));

        JPanel grid = new JPanel(new GridLayout(0, 3, Theme.GAP, 6));
        grid.setOpaque(false);
        for (String screen : allowed) {
            JLabel l = new JLabel("✓  " + Messages.t("menu." + screen)
                    + "   ·   " + AccessControl.domainOf(screen).getLabel());
            l.setFont(Theme.FONT_SMALL);
            l.setForeground(Theme.TEXT_MUTED);
            grid.add(l);
        }

        JPanel wrap = new JPanel(new BorderLayout(0, 6));
        wrap.setOpaque(false);
        JLabel note = new JLabel(Messages.t("p.access.scope.note.5e70"));
        note.setFont(Theme.FONT_SMALL);
        note.setForeground(Theme.TEXT_MUTED);
        wrap.add(grid, BorderLayout.CENTER);
        wrap.add(note, BorderLayout.SOUTH);
        return wrap;
    }
}
