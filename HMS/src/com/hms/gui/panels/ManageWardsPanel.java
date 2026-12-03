package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.base.FormBuilder;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Appointment;
import com.hms.model.LabRequest;
import com.hms.model.Ward;
import com.hms.service.AppointmentService;
import com.hms.service.LabRequestService;
import com.hms.service.WardService;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;

/**
 * Admin Staff: "Manage and allocate physical hospital assets such as consultation
 * rooms, inpatient wards, labs and X-ray or imaging rooms."
 * <p>
 * All four asset categories from the brief are supported through the
 * {@link Ward.AssetType} enum. Assets are not a passive inventory: consultation
 * rooms are allocated automatically when a doctor confirms an appointment, and
 * labs and imaging rooms are allocated when Admin schedules a diagnostic request.
 * The "In use" column on this screen shows those live allocations, and an asset
 * that is currently allocated cannot be deleted.
 */
public class ManageWardsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final WardService wardService = new WardService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final LabRequestService labRequestService = new LabRequestService();

    private final DefaultTableModel model;
    private final JTable table;
    private final JComboBox<String> typeFilter;

    @Override protected String getPageTitle() { return Messages.t("page.ManageWardsPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.ManageWardsPanel.sub");
    }

    public ManageWardsPanel() {
        model = new DefaultTableModel(new String[]{
                Messages.t("p.id.b718"), Messages.t("p.name.49ee"), Messages.t("p.category.3adb"), Messages.t("p.location.ce5b"), Messages.t("p.capacity.3b8f"), Messages.t("p.in.use.6255"), Messages.t("p.status.ec53")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.colourStatusColumn(table, 6);
        UIComponents.setColumnWidths(table, 60, 200, 175, 160, 80, 70, 110);

        String[] filterOptions = new String[Ward.AssetType.values().length + 1];
        filterOptions[0] = "All categories";
        for (int i = 0; i < Ward.AssetType.values().length; i++) {
            filterOptions[i + 1] = Ward.AssetType.values()[i].getLabel();
        }
        typeFilter = UIComponents.comboBox(filterOptions);

        JButton addBtn = UIComponents.primaryButton(Messages.t("p.add.asset.9dc1"));
        JButton editBtn = UIComponents.secondaryButton(Messages.t("p.edit.7dce"));
        JButton toggleBtn = UIComponents.secondaryButton(Messages.t("p.toggle.availability.6018"));
        JButton deleteBtn = UIComponents.dangerButton(Messages.t("p.delete.f2a6"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.show.917d")));
        toolbar.add(typeFilter);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(addBtn);
        toolbar.add(editBtn);
        toolbar.add(toggleBtn);
        toolbar.add(deleteBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        refresh();

        typeFilter.addActionListener(e -> refresh());
        addBtn.addActionListener(e -> {
            new AssetDialog(null).setVisible(true);
            refresh();
        });
        editBtn.addActionListener(e -> {
            Ward w = selectedAsset();
            if (w == null) return;
            new AssetDialog(w).setVisible(true);
            refresh();
        });
        toggleBtn.addActionListener(e -> toggleAvailability());
        deleteBtn.addActionListener(e -> deleteAsset());

        layoutPage(body, "An asset marked Unavailable is skipped when the system allocates a room. "
                + "Assets currently allocated to a booking or a diagnostic request cannot be deleted.");
    }

    // ---------------- table ----------------

    private void refresh() {
        model.setRowCount(0);
        String filter = (String) typeFilter.getSelectedItem();
        int shown = 0;
        for (Ward w : wardService.getAll()) {
            if (filter != null && !"All categories".equals(filter)
                    && !w.getType().getLabel().equals(filter)) continue;
            model.addRow(new Object[]{w.getWardId(), w.getName(), w.getType().getLabel(),
                    w.getLocation().isEmpty() ? "-" : w.getLocation(), w.getCapacity(),
                    allocationCount(w.getWardId()), w.isAvailable() ? "Available" : "Unavailable"});
            shown++;
        }
        if (wardService.isEmpty()) {
            showInfo(Messages.t("p.no.physical.assets.registered.yet.click.4d68"));
        } else {
            showInfo(shown + " asset(s) shown out of " + wardService.count() + " registered.");
        }
    }

    /** How many active bookings or diagnostic requests currently hold this asset. */
    private int allocationCount(String wardId) {
        int n = 0;
        for (Appointment a : appointmentService.getAll()) {
            if (wardId.equals(a.getRoomId()) && a.getStatus().isActive()) n++;
        }
        for (LabRequest r : labRequestService.getAll()) {
            if (wardId.equals(r.getRoomId()) && r.getStatus() == LabRequest.Status.SCHEDULED) n++;
        }
        return n;
    }

    private Ward selectedAsset() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.select.an.asset.in.the.table.2d97"));
            return null;
        }
        String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
        Ward w = wardService.findById(id);
        if (w == null) showError(Messages.t("p.that.asset.no.longer.exists.3db5"));
        return w;
    }

    // ---------------- actions ----------------

    private void toggleAvailability() {
        Ward w = selectedAsset();
        if (w == null) return;
        if (w.isAvailable() && allocationCount(w.getWardId()) > 0
                && !UIHelper.confirm(this, "Mark unavailable",
                        w.getName() + " is currently allocated to "
                                + allocationCount(w.getWardId()) + " active booking(s).\n\n"
                                + "Marking it unavailable stops it being allocated to anything new,\n"
                                + "but existing allocations are kept. Continue?")) {
            return;
        }
        w.setAvailable(!w.isAvailable());
        wardService.update(w);
        refresh();
        showSuccess(w.getName() + " is now " + (w.isAvailable() ? "available." : "unavailable."));
    }

    private void deleteAsset() {
        Ward w = selectedAsset();
        if (w == null) return;
        int inUse = allocationCount(w.getWardId());
        if (inUse > 0) {
            UIHelper.warn(this, w.getName() + " cannot be deleted.\n\n"
                    + "It is currently allocated to " + inUse + " active booking(s) or diagnostic\n"
                    + "request(s). Deleting it would leave those records pointing at a room that\n"
                    + "no longer exists.\n\n"
                    + "Mark it Unavailable instead, or wait until those bookings are completed.");
            showWarning(Messages.t("p.delete.refused.this.asset.is.currently.1262"));
            return;
        }
        if (!UIHelper.confirm(this, "Delete asset",
                "Permanently delete " + w.getName() + " (" + w.getType().getLabel() + ")?\n\n"
                        + "THIS CANNOT BE UNDONE.")) {
            return;
        }
        wardService.delete(w.getWardId());
        refresh();
        showSuccess(w.getName() + " was deleted.");
    }

    // ================= add / edit dialog =================

    private class AssetDialog extends JDialog {

        private static final long serialVersionUID = 1L;

        AssetDialog(final Ward existing) {
            super((Frame) null, existing == null ? "Add asset" : "Edit " + existing.getName(), true);
            setSize(470, 400);
            setMinimumSize(new Dimension(430, 360));
            setLocationRelativeTo(ManageWardsPanel.this);

            final boolean creating = (existing == null);

            JTextField nameF = UIComponents.textField(18);
            JComboBox<Ward.AssetType> typeBox = UIComponents.comboBox(Ward.AssetType.values());
            JTextField locationF = UIComponents.textField(18);
            JTextField capacityF = UIComponents.textField(18);

            if (!creating) {
                nameF.setText(existing.getName());
                typeBox.setSelectedItem(existing.getType());
                locationF.setText(existing.getLocation());
                capacityF.setText(String.valueOf(existing.getCapacity()));
            } else {
                capacityF.setText("1");
            }

            final JLabel status = new JLabel(" ");
            status.setFont(Theme.FONT_SMALL_B);
            status.setForeground(Theme.DANGER);

            FormBuilder form = new FormBuilder()
                    .section(creating ? "New physical asset" : "Asset details")
                    .row("Name:", nameF)
                    .row("Category:", typeBox)
                    .row("Location / block:", locationF)
                    .row("Capacity:", capacityF)
                    .fullWidth(UIComponents.hint(Messages.t("p.capacity.means.beds.for.an.inpatient.780b")))
                    .fullWidth(status);

            JButton saveBtn = UIComponents.primaryButton(creating ? "Create asset" : "Save changes");
            JButton cancelBtn = UIComponents.secondaryButton(Messages.t("p.cancel.ea47"));
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
            actions.setOpaque(false);
            actions.add(cancelBtn);
            actions.add(saveBtn);

            JPanel root = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
            root.setBackground(Theme.BACKGROUND);
            root.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
            root.add(form.build(), BorderLayout.CENTER);
            root.add(actions, BorderLayout.SOUTH);
            setContentPane(root);
            getRootPane().setDefaultButton(saveBtn);

            cancelBtn.addActionListener(e -> dispose());

            saveBtn.addActionListener(e -> {
                String name = nameF.getText().trim();
                String excludeId = creating ? "" : existing.getWardId();

                if (!Validator.isNonEmpty(name)) {
                    status.setText("The asset name cannot be empty.");
                    return;
                }
                if (wardService.nameExists(name, excludeId)) {
                    status.setText("Another asset already uses that name.");
                    return;
                }
                if (!Validator.isInt(capacityF.getText())) {
                    status.setText("Capacity must be a whole number.");
                    return;
                }
                int capacity = Integer.parseInt(capacityF.getText().trim());
                if (!Validator.inRange(capacity, 1, 500)) {
                    status.setText("Capacity must be between 1 and 500.");
                    return;
                }

                Ward.AssetType type = (Ward.AssetType) typeBox.getSelectedItem();
                if (creating) {
                    wardService.add(new Ward(wardService.nextId(), name, type, capacity,
                            true, locationF.getText().trim()));
                    showSuccess("Asset \"" + name + "\" was added and is available for allocation.");
                } else {
                    existing.setName(name);
                    existing.setType(type);
                    existing.setCapacity(capacity);
                    existing.setLocation(locationF.getText().trim());
                    wardService.update(existing);
                    showSuccess("Asset \"" + name + "\" was updated.");
                }
                dispose();
            });
        }
    }
}
