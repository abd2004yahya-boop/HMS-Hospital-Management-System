package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Appointment;
import com.hms.model.Billing;
import com.hms.model.LabRequest;
import com.hms.model.Ward;
import com.hms.service.AppointmentService;
import com.hms.service.BillingService;
import com.hms.service.DepartmentService;
import com.hms.service.LabRequestService;
import com.hms.service.UserService;
import com.hms.service.WardService;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.List;

/**
 * Admin Staff landing screen. Every figure is computed live from the text files
 * through the service layer - nothing on this screen is hard-coded.
 */
public class AdminDashboardPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    @Override protected String getPageTitle() { return Messages.t("page.AdminDashboardPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.AdminDashboardPanel.sub");
    }

    public AdminDashboardPanel() {
        UserService userService = new UserService();
        AppointmentService appointmentService = new AppointmentService();
        LabRequestService labRequestService = new LabRequestService();
        WardService wardService = new WardService();
        BillingService billingService = new BillingService();
        DepartmentService departmentService = new DepartmentService();

        int patients = userService.getAllPatients().size();
        int doctors = userService.getActiveDoctors().size();
        int managers = userService.getAllManagers().size();
        int unassigned = userService.getUnassignedDoctors().size();
        int pendingLab = labRequestService.countPending();

        List<Appointment> appts = appointmentService.getAll();
        long todaysAppts = appts.stream()
                .filter(a -> a.getDate().equals(LocalDate.now().toString()) && a.getStatus().isActive())
                .count();

        List<Billing> bills = billingService.getAll();
        double outstanding = billingService.totalOf(bills, false) - billingService.totalOf(bills, true);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel rowOne = UIComponents.statRow(UIComponents.cards(
                UIComponents.statCard("●", String.valueOf(patients), "Registered patients", Theme.MEDICAL_BLUE),
                UIComponents.statCard("✚", String.valueOf(doctors), "Active doctors", Theme.MEDICAL_BLUE),
                UIComponents.statCard("◆", String.valueOf(managers), "Medical managers", Theme.MEDICAL_BLUE),
                UIComponents.statCard("▦", String.valueOf(departmentService.count()), "Departments", Theme.NAVY)));

        JPanel rowTwo = UIComponents.statRow(UIComponents.cards(
                UIComponents.statCard("▣", String.valueOf(todaysAppts), "Appointments today", Theme.NAVY),
                UIComponents.statCard("◐", String.valueOf(pendingLab), "Lab/imaging pending",
                        pendingLab > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("▶", String.valueOf(unassigned), "Doctors without a manager",
                        unassigned > 0 ? Theme.WARNING : Theme.SUCCESS),
                UIComponents.statCard("▤", String.format("RM %,.0f", outstanding), "Outstanding revenue",
                        outstanding > 0 ? Theme.WARNING : Theme.SUCCESS)));

        rowOne.setAlignmentX(Component.LEFT_ALIGNMENT);
        rowTwo.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(rowOne);
        body.add(Box.createVerticalStrut(Theme.GAP));
        body.add(rowTwo);
        body.add(Box.createVerticalStrut(Theme.PAD));

        JPanel assets = UIComponents.titledCard(Messages.t("p.physical.asset.inventory.b7af"));
        JPanel assetGrid = new JPanel(new GridLayout(1, 4, Theme.GAP, Theme.GAP));
        assetGrid.setOpaque(false);
        for (Ward.AssetType type : Ward.AssetType.values()) {
            List<Ward> ofType = wardService.getByType(type);
            long available = ofType.stream().filter(Ward::isAvailable).count();
            JPanel tile = new JPanel(new BorderLayout());
            tile.setOpaque(false);
            JLabel head = UIComponents.fieldLabel(type.getLabel());
            JLabel value = new JLabel(ofType.isEmpty()
                    ? "Not configured"
                    : available + " of " + ofType.size() + " available");
            value.setFont(Theme.FONT_BASE);
            value.setForeground(ofType.isEmpty() ? Theme.TEXT_MUTED
                    : (available > 0 ? Theme.SUCCESS : Theme.WARNING));
            tile.add(head, BorderLayout.NORTH);
            tile.add(value, BorderLayout.CENTER);
            assetGrid.add(tile);
        }
        assets.add(assetGrid, BorderLayout.CENTER);
        assets.setAlignmentX(Component.LEFT_ALIGNMENT);
        assets.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
        body.add(assets);

        body.add(Box.createVerticalGlue());

        String note = unassigned > 0
                ? "Action needed: " + unassigned + " doctor(s) are not yet assigned to a Medical Manager. "
                  + "Open Doctor Assignments to resolve this."
                : "All doctors are assigned to a Medical Manager.";
        layoutPage(body, note);
        if (unassigned > 0) showWarning(Messages.t("p.some.doctors.still.need.a.supervising.9c0f"));
    }
}
