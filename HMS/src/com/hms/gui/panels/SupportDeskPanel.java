package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.Appointment;
import com.hms.model.Department;
import com.hms.model.Doctor;
import com.hms.model.Notification;
import com.hms.model.Patient;
import com.hms.model.WaitingListEntry;
import com.hms.service.AppointmentService;
import com.hms.service.AuditService;
import com.hms.service.DepartmentService;
import com.hms.service.NotificationService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.service.WaitingListService;
import com.hms.service.WardService;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * General Support: the enquiries desk.
 * <p>
 * This is the role a patient reaches when they telephone to ask where to go,
 * when their appointment is, or which department treats what. It answers
 * questions; it does not change records. The distinction from Reception is
 * deliberate and is the reason both exist: reception <em>transacts</em> -
 * registering, booking, moving and cancelling - while support <em>informs</em>.
 * Nothing on this screen writes to a patient, an appointment or a bill; the one
 * action available is to send the patient a reminder of a booking that already
 * exists, which is a message rather than a change.
 * <p>
 * The information shown is the minimum an enquiry needs: who the patient is, when
 * they are expected and with whom, which departments exist and which doctors work
 * in them, and who is waiting for a slot. No diagnosis, assessment, prescription,
 * result or invoice is reachable from here.
 */
public class SupportDeskPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AdminStaff staff;
    private final UserService userService = new UserService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final DepartmentService departmentService = new DepartmentService();
    private final WaitingListService waitingListService = new WaitingListService();
    private final RosterService rosterService = new RosterService();
    private final WardService wardService = new WardService();
    private final NotificationService notificationService = new NotificationService();
    private final AuditService auditService = new AuditService();

    private final JTextField searchField = UIComponents.textField(20);
    private final DefaultTableModel appointmentModel;
    private final DefaultTableModel serviceModel;
    private final DefaultTableModel queueModel;
    private final JTable appointmentTable;

    @Override protected String getPageTitle() {
        return Messages.t("page.SupportDeskPanel.title");
    }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.SupportDeskPanel.sub");
    }

    public SupportDeskPanel(AdminStaff staff) {
        this.staff = staff;

        appointmentModel = readOnlyModel(new String[]{
                Messages.t("p.sd.col.booking.4c17"),
                Messages.t("p.sd.col.patient.8b93"),
                Messages.t("p.sd.col.date.2e40"),
                Messages.t("p.sd.col.time.9f75"),
                Messages.t("p.sd.col.doctor.1a28"),
                Messages.t("p.sd.col.department.6d51"),
                Messages.t("p.sd.col.where.to.go.3b86"),
                Messages.t("p.sd.col.status.0c34")});

        serviceModel = readOnlyModel(new String[]{
                Messages.t("p.sd.col.department.6d51"),
                Messages.t("p.sd.col.what.it.treats.7e62"),
                Messages.t("p.sd.col.doctors.5a09"),
                Messages.t("p.sd.col.rostered.2f47")});

        queueModel = readOnlyModel(new String[]{
                Messages.t("p.sd.col.patient.8b93"),
                Messages.t("p.sd.col.doctor.1a28"),
                Messages.t("p.sd.col.wanted.for.8c70"),
                Messages.t("p.sd.col.joined.4d19"),
                Messages.t("p.sd.col.status.0c34")});

        appointmentTable = table(appointmentModel);
        UIComponents.colourStatusColumn(appointmentTable, 7);
        UIComponents.setColumnWidths(appointmentTable, 85, 190, 100, 75, 190, 165, 180, 140);

        JTable serviceTable = table(serviceModel);
        UIComponents.setColumnWidths(serviceTable, 220, 420, 90, 110);

        JTable queueTable = table(queueModel);
        UIComponents.colourStatusColumn(queueTable, 4);
        UIComponents.setColumnWidths(queueTable, 220, 220, 130, 130, 130);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_LABEL);
        tabs.addTab(Messages.t("p.sd.tab.appointment.enquiries.1e05"),
                UIComponents.scrollableTable(appointmentTable));
        tabs.addTab(Messages.t("p.sd.tab.services.and.doctors.7b41"),
                UIComponents.scrollableTable(serviceTable));
        tabs.addTab(Messages.t("p.sd.tab.waiting.list.9c28"),
                UIComponents.scrollableTable(queueTable));

        JButton searchBtn = UIComponents.primaryButton(Messages.t("p.rec.search.0f21"));
        JButton clearBtn = UIComponents.secondaryButton(Messages.t("p.rec.show.all.6d43"));
        JButton remindBtn = UIComponents.successButton(Messages.t("p.sd.send.reminder.5f83"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.sd.patient.or.booking.0a64")));
        toolbar.add(searchField);
        toolbar.add(searchBtn);
        toolbar.add(clearBtn);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(remindBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(tabs, BorderLayout.CENTER);

        searchBtn.addActionListener(e -> refresh());
        searchField.addActionListener(e -> refresh());
        clearBtn.addActionListener(e -> { searchField.setText(""); refresh(); });
        remindBtn.addActionListener(e -> sendReminder());

        refresh();

        layoutPage(body, Messages.t("p.sd.footer.6b09"));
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
        int upcoming = refreshAppointments();
        refreshServices();
        refreshQueue();

        String q = searchField.getText().trim();
        if (upcoming == 0) {
            showInfo(q.isEmpty() ? Messages.t("p.sd.no.upcoming.appointments.3d72")
                    : Messages.t("p.sd.nothing.matches.8a15") + " \"" + q + "\".");
        } else {
            showSuccess(upcoming + " " + Messages.t("p.sd.upcoming.appointments.listed.2c60"));
        }
    }

    /** Upcoming bookings only - the desk answers "when am I expected", not history. */
    private int refreshAppointments() {
        appointmentModel.setRowCount(0);
        String q = searchField.getText().trim().toLowerCase(Locale.ROOT);
        String today = LocalDate.now().toString();
        int n = 0;

        for (Appointment a : appointmentService.getAll()) {
            if (a.getDate().compareTo(today) < 0) continue;
            if (a.getStatus() == Appointment.Status.CANCELLED) continue;

            String patient = userService.nameOf(a.getPatientId());
            if (!q.isEmpty()
                    && !patient.toLowerCase(Locale.ROOT).contains(q)
                    && !a.getPatientId().toLowerCase(Locale.ROOT).contains(q)
                    && !a.getAppointmentId().toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }

            Doctor d = doctorOf(a.getDoctorId());
            n++;
            appointmentModel.addRow(new Object[]{
                    a.getAppointmentId(), patient, a.getDate(), a.getTime(),
                    userService.nameOf(a.getDoctorId()),
                    d == null || d.getDepartmentId().isEmpty()
                            ? "-" : departmentService.nameOf(d.getDepartmentId()),
                    a.getRoomId().isEmpty()
                            ? Messages.t("p.sd.report.to.reception.9e36")
                            : wardService.nameOf(a.getRoomId()),
                    a.getStatus().getLabel()});
        }
        UIComponents.sortBy(appointmentTable, 2, true);
        return n;
    }

    /** What the hospital offers, so an enquiry can be pointed at the right clinic. */
    private void refreshServices() {
        serviceModel.setRowCount(0);
        List<Doctor> doctors = userService.getActiveDoctors();
        for (Department dept : departmentService.getAll()) {
            int count = 0;
            int rostered = 0;
            for (Doctor d : doctors) {
                if (!dept.getDepartmentId().equals(d.getDepartmentId())) continue;
                count++;
                if (rosterService.hasAnyShift(d.getUserId())) rostered++;
            }
            serviceModel.addRow(new Object[]{
                    dept.getName(),
                    dept.getDescription() == null || dept.getDescription().isEmpty()
                            ? "-" : dept.getDescription(),
                    String.valueOf(count), String.valueOf(rostered)});
        }
    }

    /** Who is queued for a full clinic, so the desk can answer "where am I?". */
    private void refreshQueue() {
        queueModel.setRowCount(0);
        for (WaitingListEntry e : waitingListService.getAll()) {
            if (!e.isActive()) continue;
            queueModel.addRow(new Object[]{
                    userService.nameOf(e.getPatientId()),
                    userService.nameOf(e.getDoctorId()),
                    e.getRequestedDate(), e.getJoinedOn(),
                    e.getStatus().getLabel()});
        }
    }

    private Doctor doctorOf(String doctorId) {
        for (Doctor d : userService.getAllDoctors()) {
            if (d.getUserId().equals(doctorId)) return d;
        }
        return null;
    }

    // ------------------------------------------------------------------

    /**
     * The one action this desk can take: remind a patient of a booking that
     * already exists. It sends a message; it does not alter the booking.
     */
    private void sendReminder() {
        int viewRow = appointmentTable.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.sd.select.an.appointment.first.4b21"));
            return;
        }
        String id = (String) appointmentModel.getValueAt(
                appointmentTable.convertRowIndexToModel(viewRow), 0);
        Appointment a = appointmentService.findById(id);
        if (a == null) {
            showError(Messages.t("p.rec.that.booking.no.longer.exists.5f27"));
            return;
        }

        Patient patient = null;
        for (Patient p : userService.getAllPatients()) {
            if (p.getUserId().equals(a.getPatientId())) {
                patient = p;
                break;
            }
        }
        if (patient == null) {
            showError(Messages.t("p.sd.patient.record.unavailable.7d58"));
            return;
        }

        notificationService.push(patient.getUserId(), Notification.Type.APPOINTMENT,
                "Reminder: your appointment with " + userService.nameOf(a.getDoctorId())
                        + " is on " + a.getDate() + " at " + a.getTime()
                        + (a.getRoomId().isEmpty() ? ". Please report to reception on arrival."
                            : " in " + wardService.nameOf(a.getRoomId()) + "."),
                a.getAppointmentId());
        auditService.log(staff, "SUPPORT REMINDER",
                "Sent an appointment reminder for " + a.getAppointmentId()
                        + " to " + patient.getFullName());

        showSuccess(Messages.t("p.sd.reminder.sent.to.1c47") + " " + patient.getFullName() + ".");
    }
}
