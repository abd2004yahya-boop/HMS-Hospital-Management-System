package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.Bed;
import com.hms.model.Notification;
import com.hms.model.Ward;
import com.hms.service.AuditService;
import com.hms.service.BedService;
import com.hms.service.NotificationService;
import com.hms.service.UserService;
import com.hms.service.WardService;
import com.hms.util.UIHelper;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.List;

/**
 * Maintenance: the operational status of physical assets.
 * <p>
 * The estates team takes a room out of service when something is broken and puts
 * it back when it is fixed. That is one field on an existing {@link Ward} -
 * {@code available} - and this screen is the controlled way to change it. What
 * this screen deliberately does <em>not</em> offer is what
 * {@link ManageWardsPanel} offers a System Administrator: creating an asset,
 * deleting one, renaming it or changing its capacity or category. Deciding that
 * the hospital has a fourth operating theatre is a management decision;
 * recording that Consultation Room 3 has a failed air-conditioning unit is a
 * maintenance one, and only the second belongs here.
 * <p>
 * The screen also shows the consequence of each decision before it is taken. An
 * asset with patients currently in its beds cannot be quietly closed: the count
 * is displayed, the confirmation states it, and the ward is warned through the
 * existing notification service when a closure goes ahead.
 */
public class AssetMaintenancePanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AdminStaff staff;
    private final WardService wardService = new WardService();
    private final BedService bedService = new BedService();
    private final UserService userService = new UserService();
    private final NotificationService notificationService = new NotificationService();
    private final AuditService auditService = new AuditService();

    private final JComboBox<String> viewFilter = UIComponents.comboBox(
            new String[]{"All assets", "In service", "Out of service"});
    private final DefaultTableModel model;
    private final JTable table;

    @Override protected String getPageTitle() {
        return Messages.t("page.AssetMaintenancePanel.title");
    }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.AssetMaintenancePanel.sub");
    }

    public AssetMaintenancePanel(AdminStaff staff) {
        this.staff = staff;

        model = new DefaultTableModel(new String[]{
                Messages.t("p.mt.col.asset.id.5c18"),
                Messages.t("p.mt.col.asset.2f73"),
                Messages.t("p.mt.col.category.8a41"),
                Messages.t("p.mt.col.location.0d96"),
                Messages.t("p.mt.col.capacity.7b20"),
                Messages.t("p.mt.col.beds.4e65"),
                Messages.t("p.mt.col.occupied.1c37"),
                Messages.t("p.mt.col.status.9f84")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.colourStatusColumn(table, 7);
        UIComponents.setColumnWidths(table, 85, 250, 190, 200, 90, 80, 95, 130);

        JButton outBtn = UIComponents.dangerButton(Messages.t("p.mt.take.out.of.service.3b09"));
        JButton inBtn = UIComponents.successButton(Messages.t("p.mt.return.to.service.6d52"));
        JButton bedBtn = UIComponents.primaryButton(Messages.t("p.mt.flag.bed.for.attention.1a87"));
        JButton refreshBtn = UIComponents.secondaryButton(Messages.t("p.refresh.63a6"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.mt.show.4c60")));
        toolbar.add(viewFilter);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(outBtn);
        toolbar.add(inBtn);
        toolbar.add(bedBtn);
        toolbar.add(refreshBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        viewFilter.addActionListener(e -> refresh());
        refreshBtn.addActionListener(e -> refresh());
        outBtn.addActionListener(e -> setAvailability(false));
        inBtn.addActionListener(e -> setAvailability(true));
        bedBtn.addActionListener(e -> flagBed());

        refresh();

        layoutPage(body, Messages.t("p.mt.footer.2e19"));
    }

    // ------------------------------------------------------------------

    private void refresh() {
        model.setRowCount(0);
        String filter = (String) viewFilter.getSelectedItem();
        int closed = 0;

        for (Ward w : wardService.getAll()) {
            if ("In service".equals(filter) && !w.isAvailable()) continue;
            if ("Out of service".equals(filter) && w.isAvailable()) continue;
            if (!w.isAvailable()) closed++;

            List<Bed> beds = bedService.getByWard(w.getWardId());
            int occupied = bedService.countByStatusIn(w.getWardId(), Bed.Status.OCCUPIED);

            model.addRow(new Object[]{
                    w.getWardId(), w.getName(), w.getType().getLabel(),
                    w.getLocation().isEmpty() ? "-" : w.getLocation(),
                    String.valueOf(w.getCapacity()),
                    beds.isEmpty() ? "-" : String.valueOf(beds.size()),
                    occupied == 0 ? "-" : String.valueOf(occupied),
                    w.isAvailable() ? "Active" : "Closed"});
        }

        int totalClosed = 0;
        for (Ward w : wardService.getAll()) {
            if (!w.isAvailable()) totalClosed++;
        }
        if (totalClosed == 0) {
            showSuccess(Messages.t("p.mt.every.asset.in.service.8c47"));
        } else {
            showWarning(totalClosed + " " + Messages.t("p.mt.assets.out.of.service.5b93"));
        }
    }

    private Ward selected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.mt.select.an.asset.first.7d05"));
            return null;
        }
        String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
        Ward w = wardService.findById(id);
        if (w == null) showError(Messages.t("p.mt.that.asset.no.longer.exists.0e62"));
        return w;
    }

    // ------------------------------------------------------------------

    private void setAvailability(boolean available) {
        Ward w = selected();
        if (w == null) return;
        if (w.isAvailable() == available) {
            showInfo(available ? Messages.t("p.mt.already.in.service.3f18")
                    : Messages.t("p.mt.already.out.of.service.9a54"));
            return;
        }

        int occupied = bedService.countByStatusIn(w.getWardId(), Bed.Status.OCCUPIED);

        if (!available) {
            String warning = occupied > 0
                    ? "\n\n" + Messages.t("p.mt.warning.occupied.beds.6c80")
                        + " " + occupied + "."
                    : "";
            if (!UIHelper.confirm(this, Messages.t("p.mt.take.out.of.service.3b09"),
                    Messages.t("p.mt.close.confirm.4b27") + "\n\n" + w.getName()
                            + "  (" + w.getType().getLabel() + ")" + warning)) {
                return;
            }
        }

        w.setAvailable(available);
        wardService.update(w);

        auditService.log(staff, available ? "ASSET RETURNED TO SERVICE" : "ASSET OUT OF SERVICE",
                w.getName() + " (" + w.getWardId() + ") marked "
                        + (available ? "available" : "unavailable") + " by maintenance");

        // Tell the people who allocate this kind of asset that the inventory changed.
        if (!available) {
            notifyAdministrators(w);
        }

        refresh();
        showSuccess(w.getName() + " → "
                + (available ? Messages.t("p.mt.in.service.0b71")
                             : Messages.t("p.mt.out.of.service.5e36")));
    }

    /** Lets administrative staff know an asset has left the allocatable pool. */
    private void notifyAdministrators(Ward w) {
        try {
            for (AdminStaff admin : userService.getAllAdmins()) {
                if (admin.getProfile() != com.hms.model.StaffProfile.SYSTEM_ADMIN) continue;
                notificationService.push(admin.getUserId(), Notification.Type.SYSTEM,
                        w.getName() + " has been taken out of service by maintenance.",
                        w.getWardId());
            }
        } catch (RuntimeException ex) {
            System.err.println("[HMS] Could not notify administrators: " + ex.getMessage());
        }
    }

    /**
     * Flags one bed as needing attention by moving it to
     * {@link Bed.Status#CLEANING}, which is the state the ward board and the
     * housekeeping worklist both already understand. Maintenance does not get a
     * bed status of its own, because a second vocabulary for the same physical
     * fact is exactly how ward boards stop being trusted.
     */
    private void flagBed() {
        Ward w = selected();
        if (w == null) return;

        List<Bed> beds = bedService.getByWard(w.getWardId());
        if (beds.isEmpty()) {
            showInfo(Messages.t("p.mt.no.beds.in.this.asset.8d40"));
            return;
        }

        JComboBox<Bed> bedBox = UIComponents.comboBox(beds.toArray(new Bed[0]));
        JTextField noteF = UIComponents.textField(24);
        JPanel form = new JPanel(new BorderLayout(8, 8));
        JPanel fields = new JPanel(new java.awt.GridLayout(2, 1, 6, 6));
        fields.setOpaque(false);
        fields.add(bedBox);
        fields.add(noteF);
        form.add(UIComponents.fieldLabel(Messages.t("p.mt.flag.prompt.1f93")), BorderLayout.NORTH);
        form.add(fields, BorderLayout.CENTER);

        if (JOptionPane.showConfirmDialog(this, form,
                Messages.t("p.mt.flag.bed.for.attention.1a87"),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        Bed bed = (Bed) bedBox.getSelectedItem();
        if (bed == null) return;

        if (bed.getStatus() == Bed.Status.OCCUPIED) {
            showError(Messages.t("p.mt.cannot.flag.occupied.bed.2c75"));
            return;
        }

        bed.setStatus(Bed.Status.CLEANING);
        bedService.update(bed);

        auditService.log(staff, "BED FLAGGED",
                bed.getLabel() + " in " + w.getName() + " flagged for attention"
                        + (noteF.getText().trim().isEmpty() ? ""
                            : ": " + noteF.getText().trim()));

        refresh();
        showSuccess(bed.getLabel() + " " + Messages.t("p.mt.flagged.for.housekeeping.7a58"));
    }
}
