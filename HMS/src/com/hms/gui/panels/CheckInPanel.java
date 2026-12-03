package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Appointment;
import com.hms.model.Patient;
import com.hms.model.User;
import com.hms.service.AppointmentService;
import com.hms.service.AuditService;
import com.hms.service.NotificationService;
import com.hms.service.UserService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * QR check-in.
 * <p>
 * The code is a deterministic string derived from the appointment id, and it is
 * rendered as a scannable-looking matrix drawn with Java2D. It is a faithful
 * simulation rather than a real QR encoding: implementing the QR specification
 * would need a third-party library, which the project rules forbid. Pressing
 * "scan" performs the real state change - the appointment genuinely moves to
 * CHECKED_IN and the patient enters the waiting queue.
 */
public class CheckInPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final Patient patient;
    private final AppointmentService appointmentService = new AppointmentService();
    private final NotificationService notificationService = new NotificationService();
    private final AuditService auditService = new AuditService();
    private final UserService userService = new UserService();

    private final JComboBox<Appointment> picker;
    private final JPanel codeHost = new JPanel(new BorderLayout());
    private final JLabel codeText = new JLabel("", JLabel.CENTER);

    public CheckInPanel(Patient patient) {
        this.patient = patient;

        List<Appointment> eligible = new ArrayList<>();
        for (Appointment a : appointmentService.getByPatient(patient.getUserId())) {
            if (a.getStatus().isActive()) eligible.add(a);
        }
        picker = new JComboBox<>(eligible.toArray(new Appointment[0]));

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);

        JPanel top = UIComponents.toolbarCard();
        top.add(UIComponents.fieldLabel(Messages.t("menu.My Appointments")));
        top.add(picker);
        JButton scan = UIComponents.primaryButton(Messages.t("checkin.scan"));
        scan.addActionListener(e -> doCheckIn());
        top.add(scan);
        body.add(top, BorderLayout.NORTH);

        codeHost.setOpaque(false);
        codeText.setFont(Theme.FONT_MONO);
        codeText.setForeground(Theme.TEXT_MUTED);
        JPanel centre = new JPanel(new BorderLayout(0, 8));
        centre.setOpaque(false);
        centre.add(codeHost, BorderLayout.CENTER);
        centre.add(codeText, BorderLayout.SOUTH);
        body.add(centre, BorderLayout.CENTER);

        picker.addActionListener(e -> refreshCode());
        refreshCode();

        if (eligible.isEmpty()) showInfo(Messages.t("common.none.found"));
        layoutPage(body, Messages.t("page.checkin.sub"));
    }

    @Override protected String getPageTitle() { return Messages.t("page.checkin.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.checkin.sub"); }

    /** Stable, human-readable code for one appointment. */
    private static String codeFor(Appointment a) {
        int h = Math.abs((a.getAppointmentId() + a.getDate() + a.getTime()).hashCode());
        return "HMS-" + a.getAppointmentId() + "-" + Integer.toHexString(h).toUpperCase();
    }

    private void refreshCode() {
        codeHost.removeAll();
        Object sel = picker.getSelectedItem();
        if (sel instanceof Appointment) {
            String code = codeFor((Appointment) sel);
            codeHost.add(new MatrixCode(code), BorderLayout.CENTER);
            codeText.setText(Messages.t("checkin.code") + ":  " + code);
        } else {
            codeText.setText("");
        }
        codeHost.revalidate();
        codeHost.repaint();
    }

    private void doCheckIn() {
        Object sel = picker.getSelectedItem();
        if (!(sel instanceof Appointment)) { showWarning(Messages.t("common.none.found")); return; }
        Appointment a = (Appointment) sel;

        if (a.getStatus().hasArrived()) { showWarning(Messages.t("checkin.already")); return; }
        if (!LocalDate.now().toString().equals(a.getDate())) {
            showWarning(Messages.t("checkin.notToday"));
            return;
        }
        a.setStatus(Appointment.Status.CHECKED_IN);
        appointmentService.update(a);

        User doctor = userService.findById(a.getDoctorId());
        if (doctor != null) {
            notificationService.push(doctor.getUserId(),
                    com.hms.model.Notification.Type.APPOINTMENT,
                    patient.getFullName() + " - " + Messages.t("journey.checkedIn"),
                    a.getAppointmentId());
        }
        auditService.log(patient, "Appointment check-in", a.getAppointmentId());
        showSuccess(Messages.t("checkin.done"));
    }

    /**
     * A deterministic block pattern derived from the code text. It looks like a
     * QR symbol and always renders identically for the same appointment, which
     * is what makes the demonstration convincing.
     */
    private static final class MatrixCode extends JComponent {
        private static final long serialVersionUID = 1L;
        private static final int N = 21;
        private final boolean[][] cells = new boolean[N][N];

        MatrixCode(String code) {
            long seed = 1125899906842597L;
            for (int i = 0; i < code.length(); i++) seed = 31 * seed + code.charAt(i);
            java.util.Random rnd = new java.util.Random(seed);
            for (int r = 0; r < N; r++) {
                for (int c = 0; c < N; c++) cells[r][c] = rnd.nextBoolean();
            }
            // three finder squares, as a real QR symbol has
            stamp(0, 0); stamp(0, N - 7); stamp(N - 7, 0);
            setPreferredSize(new Dimension(240, 240));
        }

        private void stamp(int r0, int c0) {
            for (int r = 0; r < 7; r++) {
                for (int c = 0; c < 7; c++) {
                    boolean ring = r == 0 || r == 6 || c == 0 || c == 6;
                    boolean core = r >= 2 && r <= 4 && c >= 2 && c <= 4;
                    cells[r0 + r][c0 + c] = ring || core;
                }
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            int size = Math.min(getWidth(), getHeight());
            int cell = Math.max(2, size / (N + 2));
            int ox = (getWidth() - cell * N) / 2;
            int oy = (getHeight() - cell * N) / 2;
            g2.setColor(Color.WHITE);
            g2.fillRect(ox - cell, oy - cell, cell * (N + 2), cell * (N + 2));
            g2.setColor(Color.BLACK);
            for (int r = 0; r < N; r++) {
                for (int c = 0; c < N; c++) {
                    if (cells[r][c]) g2.fillRect(ox + c * cell, oy + r * cell, cell, cell);
                }
            }
            g2.setColor(Theme.BORDER);
            g2.drawRect(ox - cell, oy - cell, cell * (N + 2), cell * (N + 2));
            g2.dispose();
        }
    }
}
