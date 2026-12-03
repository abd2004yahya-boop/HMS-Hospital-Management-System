package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.base.FormBuilder;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.AssessmentType;
import com.hms.model.Department;
import com.hms.model.Doctor;
import com.hms.model.MedicalManager;
import com.hms.service.AssessmentTypeService;
import com.hms.service.DepartmentService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;

/**
 * Medical Manager: "Create or update specialised clinical departments (e.g. Cardiology)."
 * <p>
 * A department is the organising unit the rest of the system hangs off: doctors
 * belong to one, assessment types (and therefore consultation rates) belong to
 * one, and the revenue report attributes income by it. Deletion is therefore
 * guarded - a department that still has doctors or assessment types attached
 * cannot be removed.
 */
public class ManageDepartmentsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final DepartmentService departmentService = new DepartmentService();
    private final UserService userService = new UserService();
    private final AssessmentTypeService typeService = new AssessmentTypeService();
    private final MedicalManager manager;

    private final DefaultTableModel model;
    private final JTable table;

    @Override protected String getPageTitle() { return Messages.t("page.ManageDepartmentsPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.ManageDepartmentsPanel.sub");
    }

    public ManageDepartmentsPanel(MedicalManager manager) {
        this.manager = manager;

        model = new DefaultTableModel(new String[]{
                Messages.t("p.id.b718"), Messages.t("p.department.1d17"), Messages.t("p.description.b5a7"), Messages.t("p.managed.by.5cd1"), Messages.t("p.doctors.f77c"), Messages.t("p.check.up.types.6580")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.setColumnWidths(table, 60, 180, 300, 180, 80, 120);

        JButton addBtn = UIComponents.primaryButton(Messages.t("p.add.department.a0c5"));
        JButton editBtn = UIComponents.secondaryButton(Messages.t("p.edit.7dce"));
        JButton claimBtn = UIComponents.accentButton(Messages.t("p.take.ownership.05db"));
        JButton deleteBtn = UIComponents.dangerButton(Messages.t("p.delete.f2a6"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(addBtn);
        toolbar.add(editBtn);
        toolbar.add(claimBtn);
        toolbar.add(deleteBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        refresh();

        addBtn.addActionListener(e -> {
            new DepartmentDialog(null).setVisible(true);
            refresh();
        });
        editBtn.addActionListener(e -> {
            Department d = selected();
            if (d == null) return;
            new DepartmentDialog(d).setVisible(true);
            refresh();
        });
        claimBtn.addActionListener(e -> claim());
        deleteBtn.addActionListener(e -> delete());

        layoutPage(body, "\"Take ownership\" records you as the Medical Manager responsible for the "
                + "selected department. Admin Staff configures each department's consultation rates "
                + "under Rates & Insurance.");
    }

    private void refresh() {
        model.setRowCount(0);
        for (Department d : departmentService.getAll()) {
            model.addRow(new Object[]{d.getDepartmentId(), d.getName(),
                    d.getDescription().isEmpty() ? "-" : d.getDescription(),
                    d.hasManager() ? userService.nameOf(d.getManagerId()) : "Unclaimed",
                    doctorCount(d.getDepartmentId()),
                    typeService.getByDepartment(d.getDepartmentId()).size()});
        }
        if (departmentService.isEmpty()) {
            showInfo(Messages.t("p.no.departments.exist.yet.create.the.71b2"));
        } else {
            showInfo(departmentService.count() + " department(s) configured.");
        }
    }

    private int doctorCount(String departmentId) {
        int n = 0;
        for (Doctor d : userService.getAllDoctors()) {
            if (departmentId.equals(d.getDepartmentId())) n++;
        }
        return n;
    }

    private Department selected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.select.a.department.in.the.table.d346"));
            return null;
        }
        Department d = departmentService.findById(
                (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0));
        if (d == null) showError(Messages.t("p.that.department.no.longer.exists.45b0"));
        return d;
    }

    private void claim() {
        Department d = selected();
        if (d == null) return;
        if (manager.getUserId().equals(d.getManagerId())) {
            showInfo("You already manage " + d.getName() + ".");
            return;
        }
        if (d.hasManager() && !UIHelper.confirm(this, "Take ownership",
                d.getName() + " is currently managed by " + userService.nameOf(d.getManagerId())
                        + ".\n\nTake over responsibility for this department?")) {
            return;
        }
        d.setManagerId(manager.getUserId());
        departmentService.update(d);
        manager.setDepartmentId(d.getDepartmentId());
        userService.updateUser(manager);
        refresh();
        showSuccess("You now manage the " + d.getName() + " department.");
    }

    private void delete() {
        Department d = selected();
        if (d == null) return;

        int doctors = doctorCount(d.getDepartmentId());
        int types = typeService.getByDepartment(d.getDepartmentId()).size();
        if (doctors > 0 || types > 0) {
            StringBuilder sb = new StringBuilder();
            if (doctors > 0) sb.append(doctors).append(" doctor(s)");
            if (doctors > 0 && types > 0) sb.append(" and ");
            if (types > 0) sb.append(types).append(" assessment type(s)");
            UIHelper.warn(this, d.getName() + " cannot be deleted.\n\n"
                    + sb + " still belong to it. Deleting the department would leave\n"
                    + "them - and every bill attributed to it - pointing at a department that\n"
                    + "no longer exists.\n\n"
                    + "Move the doctors to another department from Admin's Doctor Assignments\n"
                    + "screen first, and remove or re-point its assessment types.");
            showWarning("Delete refused: " + sb + " still belong to " + d.getName() + ".");
            return;
        }

        if (!UIHelper.confirm(this, "Delete department",
                "Permanently delete the " + d.getName() + " department?\n\n"
                        + "Nothing currently belongs to it, so it is safe to remove.\n"
                        + "THIS CANNOT BE UNDONE.")) {
            return;
        }
        departmentService.delete(d.getDepartmentId());
        refresh();
        showSuccess("The " + d.getName() + " department was deleted.");
    }

    // ================= add / edit dialog =================

    private class DepartmentDialog extends JDialog {

        private static final long serialVersionUID = 1L;

        DepartmentDialog(final Department existing) {
            super((Frame) null,
                    existing == null ? "Add department" : "Edit " + existing.getName(), true);
            setSize(490, 380);
            setMinimumSize(new Dimension(440, 340));
            setLocationRelativeTo(ManageDepartmentsPanel.this);

            final boolean creating = (existing == null);

            JTextField nameF = UIComponents.textField(18);
            JTextArea descArea = UIComponents.textArea(4, 24);
            if (!creating) {
                nameF.setText(existing.getName());
                descArea.setText(existing.getDescription());
            }

            final JLabel status = new JLabel(" ");
            status.setFont(Theme.FONT_SMALL_B);
            status.setForeground(Theme.DANGER);

            FormBuilder form = new FormBuilder()
                    .section(creating ? "New clinical department" : "Department details")
                    .row("Name:", nameF)
                    .row("Description:", UIComponents.scrollableArea(descArea))
                    .fullWidth(UIComponents.hint(Messages.t("p.examples.cardiology.orthopaedics.paediatrics.gener.5403")))
                    .fullWidth(status);

            JButton saveBtn = UIComponents.primaryButton(creating ? "Create" : "Save changes");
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
                if (!Validator.isNonEmpty(name)) {
                    status.setText("The department name cannot be empty.");
                    return;
                }
                if (name.length() > 60) {
                    status.setText("Please keep the department name under 60 characters.");
                    return;
                }
                if (departmentService.nameExists(name, creating ? "" : existing.getDepartmentId())) {
                    status.setText("A department with that name already exists.");
                    return;
                }

                if (creating) {
                    departmentService.add(new Department(departmentService.nextId(), name,
                            descArea.getText().trim(), manager.getUserId()));
                    showSuccess("Department \"" + name + "\" created, managed by you.");
                } else {
                    existing.setName(name);
                    existing.setDescription(descArea.getText().trim());
                    departmentService.update(existing);
                    showSuccess("Department \"" + name + "\" updated.");
                }
                dispose();
            });
        }
    }
}
