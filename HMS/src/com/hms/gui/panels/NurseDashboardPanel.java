package com.hms.gui.panels;
 
import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Bed;
import com.hms.model.Nurse;
import com.hms.model.User;
import com.hms.model.VitalSign;
import com.hms.model.Ward;
import com.hms.service.BedService;
import com.hms.service.EmergencyService;
import com.hms.service.NotificationService;
import com.hms.service.UserService;
import com.hms.service.VitalSignService;
import com.hms.service.WardService;
 
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
 
/**
* The nurse's landing screen.
* <p>
* This screen deliberately shows only what nursing work needs: the nurse's own
* ward, the patients in its beds and the observations due on them. It does not
* show hospital-wide totals, departmental activity or any financial figure,
* because none of those belong to the nursing role - a nurse who needs the
* whole-hospital picture does not have it on their menu at all.
*/
public class NurseDashboardPanel extends BasePanel {
 
    private static final long serialVersionUID = 1L;
 
    /** A ward at or above this percentage is flagged as busy. */
    private static final int HIGH_OCCUPANCY = 85;
 
    @Override protected String getPageTitle() { return "My Ward"; }
 
    @Override protected String getPageSubtitle() {
        return "Today's picture of the ward you are posted to.";
    }
 
    public NurseDashboardPanel(Nurse nurse) {
        BedService bedService = new BedService();
        WardService wardService = new WardService();
        UserService userService = new UserService();
        VitalSignService vitalService = new VitalSignService();
        EmergencyService emergencyService = new EmergencyService();
        NotificationService notificationService = new NotificationService();
 
        String today = LocalDate.now().toString();
 
        // ---- the wards this nurse is responsible for -------------------------
        // A nurse posted to a ward sees only that ward. A nurse not yet posted
        // sees every ward, which mirrors how AssignedPatientsPanel already behaves.
        List<Ward> myWards = new ArrayList<>();
        for (Ward w : wardService.getAll()) {
            if (nurse.hasWard() && !nurse.getWardId().equals(w.getWardId())) continue;
            myWards.add(w);
        }
 
        int occupied = 0, free = 0, cleaning = 0, dueObservation = 0;
        List<Object[]> rows = new ArrayList<>();
 
        for (Ward w : myWards) {
            for (Bed b : bedService.getByWard(w.getWardId())) {
                switch (b.getStatus()) {
                    case OCCUPIED:  occupied++;  break;
                    case AVAILABLE: free++;      break;
                    case CLEANING:  cleaning++;  break;
                    default: break;
                }
                if (!b.isOccupied() || b.getPatientId().isEmpty()) continue;
 
                User p = userService.findById(b.getPatientId());
                VitalSign v = vitalService.latestFor(b.getPatientId());
                boolean due = v == null || !today.equals(v.getDate());
                if (due) dueObservation++;
 
                rows.add(new Object[]{
                        w.getName(),
                        b.getLabel(),
                        p == null ? b.getPatientId() : p.getFullName(),
                        v == null ? "-" : v.getBloodPressure(),
                        v == null ? "-" : String.valueOf(v.getHeartRate()),
                        v == null ? "-" : String.valueOf(v.getTemperature()),
                        v == null ? "No reading yet" : v.getDate(),
                        due ? "Pending" : "Recorded"});
            }
        }
 
        int occupancy = nurse.hasWard()
                ? bedService.occupancyPercent(nurse.getWardId())
                : bedService.overallOccupancyPercent();
        int openEmergencies = emergencyService.countOpen();
        int unread = notificationService.unreadCount(nurse.getUserId());
 
        // ---- stat cards ------------------------------------------------------
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
 
        JPanel stats = UIComponents.statRow(UIComponents.cards(
                UIComponents.statCard("\u25CF", String.valueOf(occupied),
                        "Patients on my ward", Theme.NAVY),
                UIComponents.statCard("\u2665", String.valueOf(dueObservation),
                        "Observations due today",
                        dueObservation > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("\u25A6", String.valueOf(free),
                        "Beds free", Theme.MEDICAL_BLUE),
                UIComponents.statCard("\u25D0", String.valueOf(cleaning),
                        "Beds awaiting cleaning",
                        cleaning > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("\u26A0", String.valueOf(openEmergencies),
                        "Open emergency cases",
                        openEmergencies > 0 ? Theme.DANGER : Theme.SUCCESS),
                UIComponents.statCard("\u2709", String.valueOf(unread),
                        "Unread notifications",
                        unread > 0 ? Theme.WARNING : Theme.SUCCESS)));
        stats.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(stats);
        body.add(Box.createVerticalStrut(Theme.PAD));
 
        // ---- the ward round table -------------------------------------------
        String wardName = nurse.hasWard()
                ? wardService.nameOf(nurse.getWardId()) : "All wards";
        JPanel card = UIComponents.titledCard(
                "Ward round - " + wardName + "   (" + occupancy + "% occupied)");
 
        if (rows.isEmpty()) {
            card.add(UIComponents.emptyState(
                    nurse.hasWard() ? "No patients on your ward" : "No occupied beds",
                    nurse.hasWard()
                            ? "Every bed on " + wardName + " is currently free, reserved or "
                              + "awaiting cleaning. Occupancy and bed state are maintained on "
                              + "the Ward & Beds screen."
                            : "You have not been posted to a ward yet, and no bed in the "
                              + "hospital is currently occupied. Ask a System Administrator "
                              + "to assign you to a ward."),
                    BorderLayout.CENTER);
        } else {
            DefaultTableModel model = new DefaultTableModel(new Object[]{
                    Messages.t("bed.ward"), "Bed", Messages.t("common.patient"),
                    Messages.t("vitals.bp"), Messages.t("vitals.hr"),
                    Messages.t("vitals.temp"), Messages.t("common.date"), "Observation"}, 0) {
                private static final long serialVersionUID = 1L;
                @Override public boolean isCellEditable(int r, int c) { return false; }
            };
            for (Object[] r : rows) model.addRow(r);
 
            JTable table = new JTable(model);
            UIComponents.styleTable(table);
            UIComponents.colourStatusColumn(table, 7);
            UIComponents.setColumnWidths(table, 150, 70, 200, 90, 70, 90, 120, 110);
            card.add(UIComponents.scrollableTable(table), BorderLayout.CENTER);
        }
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(card);
 
        String footer = "Ward: " + wardName
                + "   |   Shift: " + (nurse.getShift().isEmpty() ? "not set" : nurse.getShift())
                + "   |   " + Messages.t("vitals.disclaimer");
        layoutPage(body, footer);
 
        if (dueObservation > 0) {
            showWarning(dueObservation + " patient(s) on your ward have no observation recorded "
                    + "today. Record them under Record Vital Signs.");
        } else if (occupancy >= HIGH_OCCUPANCY) {
            showWarning(wardName + " is " + occupancy + "% occupied.");
        } else {
            showInfo("Good morning, " + nurse.getFullName() + ".");
        }
    }
}