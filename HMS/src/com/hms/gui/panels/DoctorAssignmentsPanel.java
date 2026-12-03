package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Department;
import com.hms.model.Doctor;
import com.hms.model.MedicalManager;
import com.hms.service.DepartmentService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.List;

/**
 * Admin Staff: "Assign doctors to their respective Medical Managers" - the
 * brief's explicit administrative duty, given its own dedicated screen rather
 * than being buried inside the general user-editing dialog.
 * <p>
 * The same screen also sets a doctor's clinical department, because the two
 * assignments are made together in practice, and it highlights any doctor who is
 * still unassigned so the gap is impossible to miss.
 */
public class DoctorAssignmentsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final UserService userService = new UserService();
    private final DepartmentService departmentService = new DepartmentService();
    private final RosterService rosterService = new RosterService();

    private final DefaultTableModel model;
    private final JTable table;
    private final JComboBox<MedicalManager> managerBox;
    private final JComboBox<Department> departmentBox;

    @Override protected String getPageTitle() { return Messages.t("page.DoctorAssignmentsPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.DoctorAssignmentsPanel.sub");
    }

    public DoctorAssignmentsPanel() {
        model = new DefaultTableModel(new String[]{
                Messages.t("p.doctor.id.65c6"), Messages.t("p.doctor.cbb6"), Messages.t("p.specialty.faf0"), Messages.t("p.department.1d17"), Messages.t("p.reports.to.20f5"), Messages.t("p.shifts.b4de"), Messages.t("p.assignment.f3b9")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.colourStatusColumn(table, 6);
        UIComponents.setColumnWidths(table, 80, 180, 150, 140, 170, 60, 120);

        List<MedicalManager> managers = userService.getAllManagers();
        List<Department> departments = departmentService.getAll();
        managerBox = UIComponents.comboBox(managers.toArray(new MedicalManager[0]));
        departmentBox = UIComponents.comboBox(departments.toArray(new Department[0]));

        JButton assignManagerBtn = UIComponents.primaryButton(Messages.t("p.assign.to.manager.e838"));
        JButton assignDeptBtn = UIComponents.accentButton(Messages.t("p.assign.to.department.0f3c"));
        JButton unassignBtn = UIComponents.dangerButton(Messages.t("p.remove.manager.655a"));
        JButton refreshBtn = UIComponents.secondaryButton(Messages.t("p.refresh.63a6"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.medical.manager.095e")));
        toolbar.add(managerBox);
        toolbar.add(assignManagerBtn);
        toolbar.add(UIComponents.gap(16));
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.department.1b2f")));
        toolbar.add(departmentBox);
        toolbar.add(assignDeptBtn);
        toolbar.add(UIComponents.gap(16));
        toolbar.add(unassignBtn);
        toolbar.add(refreshBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        refresh();

        refreshBtn.addActionListener(e -> refresh());
        assignManagerBtn.addActionListener(e -> assignManager());
        assignDeptBtn.addActionListener(e -> assignDepartment());
        unassignBtn.addActionListener(e -> removeManager());

        layoutPage(body, "Select a doctor in the table, choose a Medical Manager or department above, "
                + "then click the matching button. Rows marked \"Unassigned\" have no supervising manager yet.");

        if (managers.isEmpty()) {
            showWarning(Messages.t("p.no.medical.manager.accounts.exist.yet.2806"));
        }
        if (departments.isEmpty()) {
            showWarning(Messages.t("p.no.departments.exist.yet.a.medical.f3de"));
        }
    }

    private void refresh() {
        model.setRowCount(0);
        List<Doctor> doctors = userService.getAllDoctors();
        int unassigned = 0;
        for (Doctor d : doctors) {
            boolean assigned = d.hasManager();
            if (!assigned) unassigned++;
            model.addRow(new Object[]{
                    d.getUserId(),
                    d.getFullName() + (d.isActive() ? "" : "  (deactivated)"),
                    d.getSpecialty().isEmpty() ? "-" : d.getSpecialty(),
                    d.getDepartmentId().isEmpty() ? "-" : departmentService.nameOf(d.getDepartmentId()),
                    assigned ? userService.nameOf(d.getManagerId()) : "-",
                    rosterService.getByDoctor(d.getUserId()).size(),
                    assigned ? "Assigned" : "Unassigned"});
        }
        if (doctors.isEmpty()) {
            showInfo(Messages.t("p.no.doctor.accounts.exist.yet.create.ee16"));
        } else if (unassigned > 0) {
            showWarning(unassigned + " of " + doctors.size()
                    + " doctor(s) still have no supervising Medical Manager.");
        } else {
            showSuccess("All " + doctors.size() + " doctor(s) are assigned to a Medical Manager.");
        }
    }

    private Doctor selectedDoctor() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.select.a.doctor.in.the.table.bd24"));
            return null;
        }
        String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
        com.hms.model.User u = userService.findById(id);
        if (!(u instanceof Doctor)) {
            showError(Messages.t("p.that.doctor.account.could.not.be.d1e4"));
            return null;
        }
        return (Doctor) u;
    }

    private void assignManager() {
        Doctor d = selectedDoctor();
        if (d == null) return;
        MedicalManager m = (MedicalManager) managerBox.getSelectedItem();
        if (m == null) {
            showError(Messages.t("p.there.are.no.medical.manager.accounts.d5be"));
            return;
        }
        if (m.getUserId().equals(d.getManagerId())) {
            showInfo(d.getFullName() + " already reports to " + m.getFullName() + ".");
            return;
        }
        userService.assignDoctorToManager(d.getUserId(), m.getUserId());
        refresh();
        showSuccess(d.getFullName() + " now reports to " + m.getFullName() + ".");
    }

    private void assignDepartment() {
        Doctor d = selectedDoctor();
        if (d == null) return;
        Department dept = (Department) departmentBox.getSelectedItem();
        if (dept == null) {
            showError(Messages.t("p.there.are.no.departments.to.assign.89af"));
            return;
        }
        userService.assignDoctorToDepartment(d.getUserId(), dept.getDepartmentId());
        refresh();
        showSuccess(d.getFullName() + " was moved to the " + dept.getName() + " department.");
    }

    private void removeManager() {
        Doctor d = selectedDoctor();
        if (d == null) return;
        if (!d.hasManager()) {
            showInfo(d.getFullName() + " has no manager assigned.");
            return;
        }
        if (!UIHelper.confirm(this, "Remove supervising manager",
                "Remove " + userService.nameOf(d.getManagerId())
                        + " as the supervising manager for " + d.getFullName() + "?\n\n"
                        + "The doctor will appear as Unassigned until a new manager is chosen.")) {
            return;
        }
        userService.assignDoctorToManager(d.getUserId(), "");
        refresh();
        showSuccess(d.getFullName() + " is now unassigned.");
    }
}
