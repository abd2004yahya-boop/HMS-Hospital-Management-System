package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.FormBuilder;
import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.AdminStaff;
import com.hms.model.StaffProfile;
import com.hms.model.Department;
import com.hms.model.Doctor;
import com.hms.model.MedicalManager;
import com.hms.model.Nurse;
import com.hms.model.Ward;
import com.hms.service.WardService;
import com.hms.model.Patient;
import com.hms.model.User;
import com.hms.service.DepartmentService;
import com.hms.service.InsuranceNetworkService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.util.List;

/**
 * Admin Staff: full Create / Read / Update / Delete over every end-user account.
 * <p>
 * Two kinds of removal are offered, deliberately:
 * <ul>
 *   <li><b>Deactivate</b> (the safe default) blocks sign-in but keeps the record,
 *       so historical assessments, prescriptions, bills and feedback still
 *       resolve to a real person's name.</li>
 *   <li><b>Delete permanently</b> is a true hard delete. Before it runs, the
 *       panel asks {@code UserService.describeDependencies()} what still points
 *       at the account and refuses if anything does - which is what stops the
 *       system ever containing an orphaned patient or doctor id.</li>
 * </ul>
 */
public class ManageUsersPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final UserService userService = new UserService();
    private final DepartmentService departmentService = new DepartmentService();
    private final DefaultTableModel model;
    private final JTable table;
    private final JTextField searchField = UIComponents.textField(14);
    private final JComboBox<String> roleFilter = UIComponents.comboBox(
            new String[]{"All roles", "AdminStaff", "MedicalManager", "Doctor", "Nurse", "Patient"});
    private final JComboBox<String> statusFilter = UIComponents.comboBox(
            new String[]{"All", "Active only", "Deactivated only"});

    @Override protected String getPageTitle() { return Messages.t("page.ManageUsersPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.ManageUsersPanel.sub");
    }

    public ManageUsersPanel() {
        model = new DefaultTableModel(new String[]{
                Messages.t("p.id.b718"), Messages.t("p.status.ec53"), Messages.t("p.role.bbba"), Messages.t("p.username.f603"), Messages.t("p.full.name.6300"), Messages.t("p.email.ce8a"), Messages.t("p.phone.bcc2"), Messages.t("p.department.1d17")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.colourStatusColumn(table, 1);
        UIComponents.setColumnWidths(table, 60, 96, 118, 118, 190, 200, 128, 130);

        JButton addBtn = UIComponents.primaryButton(Messages.t("p.add.user.98a8"));
        JButton editBtn = UIComponents.secondaryButton(Messages.t("p.edit.7dce"));
        JButton activateBtn = UIComponents.secondaryButton(Messages.t("p.activate.a133"));
        JButton deactivateBtn = UIComponents.dangerButton(Messages.t("p.deactivate.109f"));
        JButton deleteBtn = UIComponents.dangerButton(Messages.t("p.delete.permanently.8fb4"));
        JButton clearBtn = UIComponents.secondaryButton(Messages.t("p.clear.filters.0b27"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.search.name.c2fe")));
        toolbar.add(searchField);
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.role.6340")));
        toolbar.add(roleFilter);
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.status.24a2")));
        toolbar.add(statusFilter);
        toolbar.add(clearBtn);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(addBtn);
        toolbar.add(editBtn);
        toolbar.add(activateBtn);
        toolbar.add(deactivateBtn);
        toolbar.add(deleteBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        refresh();

        searchField.addCaretListener(e -> refresh());
        roleFilter.addActionListener(e -> refresh());
        statusFilter.addActionListener(e -> refresh());
        clearBtn.addActionListener(e -> {
            searchField.setText("");
            roleFilter.setSelectedIndex(0);
            statusFilter.setSelectedIndex(0);
            refresh();
        });

        addBtn.addActionListener(e -> {
            new AddEditUserDialog(null).setVisible(true);
            refresh();
        });
        editBtn.addActionListener(e -> {
            User u = selectedUser();
            if (u == null) return;
            new AddEditUserDialog(u).setVisible(true);
            refresh();
        });
        activateBtn.addActionListener(e -> activateSelected());
        deactivateBtn.addActionListener(e -> deactivateSelected());
        deleteBtn.addActionListener(e -> deleteSelected());

        layoutPage(body, "Deactivating an account blocks sign-in but preserves its clinical history. "
                + "Permanent deletion is only allowed once nothing in the system refers to the account. "
                + "Click any column heading to sort.");
    }

    // ---------------- table ----------------

    private void refresh() {
        model.setRowCount(0);
        String query = searchField.getText().trim().toLowerCase();
        String role = (String) roleFilter.getSelectedItem();
        String status = (String) statusFilter.getSelectedItem();

        int shown = 0;
        for (User u : userService.loadAllUsers()) {
            if (!query.isEmpty()
                    && !u.getFullName().toLowerCase().contains(query)
                    && !u.getUsername().toLowerCase().contains(query)
                    && !u.getUserId().toLowerCase().contains(query)) continue;
            if (role != null && !"All roles".equals(role) && !u.getRole().equals(role)) continue;
            if ("Active only".equals(status) && !u.isActive()) continue;
            if ("Deactivated only".equals(status) && u.isActive()) continue;

            String department = "-";
            if (u instanceof Doctor) {
                department = departmentService.nameOf(((Doctor) u).getDepartmentId());
            } else if (u instanceof MedicalManager) {
                String id = ((MedicalManager) u).getDepartmentId();
                department = id.isEmpty() ? "-" : departmentService.nameOf(id);
            } else if (u instanceof Patient) {
                department = ((Patient) u).getInsuranceNetwork();
            } else if (u instanceof AdminStaff) {
                // The job profile is what actually decides this account's access,
                // so it is shown rather than left implicit in the username.
                department = ((AdminStaff) u).getProfile().getLabel();
            }

            model.addRow(new Object[]{u.getUserId(), u.isActive() ? "Active" : "Deactivated",
                    u.getRole(), u.getUsername(), u.getFullName(),
                    u.getEmail(), u.getPhone(), department});
            shown++;
        }
        showInfo(shown + " account(s) shown.");
    }

    /** @return the selected account, or {@code null} after showing a prompt. */
    private User selectedUser() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.select.a.user.in.the.table.e478"));
            return null;
        }
        String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
        User u = userService.findById(id);
        if (u == null) showError(Messages.t("p.that.account.no.longer.exists.refreshing.d7c6"));
        return u;
    }

    // ---------------- actions ----------------

    private void activateSelected() {
        User u = selectedUser();
        if (u == null) return;
        if (u.isActive()) {
            showInfo(u.getFullName() + " is already active.");
            return;
        }
        userService.activateUser(u.getUserId());
        refresh();
        showSuccess(u.getFullName() + " has been reactivated and any login lockout was cleared.");
    }

    private void deactivateSelected() {
        User u = selectedUser();
        if (u == null) return;
        if (!u.isActive()) {
            showInfo(u.getFullName() + " is already deactivated.");
            return;
        }
        if (u instanceof AdminStaff && countActiveAdmins() <= 1) {
            showError(Messages.t("p.this.is.the.only.active.administrator.8f3f"));
            return;
        }
        if (!UIHelper.confirm(this, "Deactivate account",
                "Deactivate " + u.getFullName() + " (" + u.getRole() + ")?\n\n"
                        + "They will no longer be able to sign in.\n"
                        + "All of their historical records will be kept.")) {
            return;
        }
        userService.deactivateUser(u.getUserId());
        refresh();
        showSuccess(u.getFullName() + " has been deactivated. Their records are preserved.");
    }

    private void deleteSelected() {
        User u = selectedUser();
        if (u == null) return;

        if (u instanceof AdminStaff && countActiveAdmins() <= 1 && u.isActive()) {
            showError(Messages.t("p.this.is.the.only.active.administrator.8573"));
            return;
        }

        String dependencies = userService.describeDependencies(u.getUserId());
        if (!dependencies.isEmpty()) {
            UIHelper.warn(this, "This account cannot be permanently deleted.\n\n"
                    + u.getFullName() + " is still referenced by:\n    " + dependencies + "\n\n"
                    + "Deleting the account would leave those records pointing at a person who\n"
                    + "no longer exists. Use \"Deactivate\" instead - it blocks sign-in while\n"
                    + "keeping the clinical history intact and readable.");
            showWarning(Messages.t("p.delete.refused.the.account.still.has.c974"));
            return;
        }

        if (!UIHelper.confirm(this, "Delete permanently",
                "Permanently delete " + u.getFullName() + " (" + u.getUserId() + ")?\n\n"
                        + "Nothing in the system refers to this account, so it is safe to remove.\n"
                        + "THIS CANNOT BE UNDONE.")) {
            return;
        }

        // Clean up the one thing that is keyed by doctor id but is not clinical history.
        if (u instanceof Doctor) new RosterService().deleteAllForDoctor(u.getUserId());

        boolean removed = userService.deleteUser(u.getUserId());
        refresh();
        if (removed) {
            showSuccess(u.getFullName() + " was permanently deleted.");
        } else {
            showError(Messages.t("p.that.account.could.not.be.found.e179"));
        }
    }

    private int countActiveAdmins() {
        int n = 0;
        for (AdminStaff a : userService.getAllAdmins()) if (a.isActive()) n++;
        return n;
    }

    // ================= add / edit dialog =================

    /** Modal used for both creating a new account and editing an existing one. */
    private class AddEditUserDialog extends JDialog {

        private static final long serialVersionUID = 1L;

        AddEditUserDialog(final User existing) {
            super((Frame) null, existing == null ? "Add user" : "Edit user - " + existing.getFullName(), true);
            // Tall enough for every row including the job profile selector added
            // for administrative staff; the form overflowed at the previous height.
            setSize(560, 800);
            setMinimumSize(new Dimension(500, 660));
            setLocationRelativeTo(ManageUsersPanel.this);

            final boolean creating = (existing == null);

            JComboBox<String> roleBox = UIComponents.comboBox(
                    new String[]{"AdminStaff", "MedicalManager", "Doctor", "Nurse", "Patient"});

            // The job profile decides which screens an administrative account can
            // open, so it is editable here rather than being inferred forever from
            // the username. It is only meaningful for AdminStaff, and is disabled
            // for every other role so it cannot be set by accident.
            JComboBox<StaffProfile> profileBox =
                    UIComponents.comboBox(StaffProfile.values());
            JTextField fullNameF = UIComponents.textField(18);
            JTextField usernameF = UIComponents.textField(18);
            JPasswordField passwordF = UIComponents.passwordField(18);
            JTextField emailF = UIComponents.textField(18);
            JTextField phoneF = UIComponents.textField(18);

            List<Department> departments = departmentService.getAll();
            JComboBox<Department> deptBox = UIComponents.comboBox(
                    departments.toArray(new Department[0]));
            JTextField specialtyF = UIComponents.textField(18);
            List<MedicalManager> managers = userService.getAllManagers();
            JComboBox<MedicalManager> managerBox = UIComponents.comboBox(
                    managers.toArray(new MedicalManager[0]));
            // Nurse-specific inputs. The ward list is read live so a newly
            // created ward is immediately assignable.
            List<Ward> wardList = new WardService().getByType(Ward.AssetType.INPATIENT_WARD);
            JComboBox<Ward> wardBox = UIComponents.comboBox(
                    wardList.toArray(new Ward[0]));
            JComboBox<String> shiftBox = UIComponents.comboBox(
                    new String[]{"Morning", "Evening", "Night"});
            JTextField dobF = UIComponents.textField(18);
            JComboBox<String> insuranceBox = UIComponents.comboBox(
                    new InsuranceNetworkService().getAcceptedNames().toArray(new String[0]));

            final JLabel status = new JLabel(" ");
            status.setFont(Theme.FONT_SMALL_B);
            status.setForeground(Theme.DANGER);

            if (!creating) {
                roleBox.setSelectedItem(existing.getRole());
                roleBox.setEnabled(false);
                fullNameF.setText(existing.getFullName());
                usernameF.setText(existing.getUsername());
                usernameF.setEnabled(false);
                emailF.setText(existing.getEmail());
                phoneF.setText(existing.getPhone());
                if (existing instanceof Doctor) {
                    Doctor d = (Doctor) existing;
                    specialtyF.setText(d.getSpecialty());
                    selectDepartment(deptBox, d.getDepartmentId());
                    selectManager(managerBox, d.getManagerId());
                } else if (existing instanceof MedicalManager) {
                    selectDepartment(deptBox, ((MedicalManager) existing).getDepartmentId());
                } else if (existing instanceof Nurse) {
                    Nurse n = (Nurse) existing;
                    selectDepartment(deptBox, n.getDepartmentId());
                    selectWard(wardBox, n.getWardId());
                    if (!n.getShift().isEmpty()) shiftBox.setSelectedItem(n.getShift());
                } else if (existing instanceof Patient) {
                    Patient p = (Patient) existing;
                    dobF.setText(p.getDob());
                    insuranceBox.setSelectedItem(p.getInsuranceNetwork());
                }
                if (existing instanceof AdminStaff) {
                    profileBox.setSelectedItem(((AdminStaff) existing).getProfile());
                }
            }

            // Only administrative staff have a job profile.
            profileBox.setEnabled("AdminStaff".equals(roleBox.getSelectedItem()));
            roleBox.addActionListener(e ->
                    profileBox.setEnabled("AdminStaff".equals(roleBox.getSelectedItem())));

            FormBuilder form = new FormBuilder()
                    .section("Account")
                    .row("Role:", roleBox)
                    .row("Job profile (Admin Staff):", profileBox)
                    .row("Full name:", fullNameF)
                    .row("Username:", usernameF)
                    .row(creating ? "Password:" : "New password (optional):", passwordF)
                    .section("Contact")
                    .row("Email:", emailF)
                    .row("Phone:", phoneF)
                    .section("Role-specific details")
                    .row("Department (Doctor / Manager):", deptBox)
                    .row("Specialty (Doctor):", specialtyF)
                    .row("Reports to (Doctor):", managerBox)
                    .row("Ward (Nurse):", wardBox)
                    .row("Shift (Nurse):", shiftBox)
                    .row("Date of birth (Patient):", dobF)
                    .row("Insurance network (Patient):", insuranceBox)
                    .fullWidth(UIComponents.hint(Messages.t("p.only.the.rows.relevant.to.the.8709")))
                    .fullWidth(status);

            JButton saveBtn = UIComponents.primaryButton(creating ? "Create account" : "Save changes");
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
                String role = (String) roleBox.getSelectedItem();
                String fullName = fullNameF.getText().trim();
                String username = usernameF.getText().trim();
                String password = new String(passwordF.getPassword());
                String email = emailF.getText().trim();
                String phone = phoneF.getText().trim();

                if (!Validator.isValidName(fullName)) {
                    status.setText("Full name must use letters only (2-60 characters).");
                    return;
                }
                if (creating && !Validator.isValidUsername(username)) {
                    status.setText("Username must be 3-20 characters: letters, digits, dot or underscore.");
                    return;
                }
                if (creating && userService.usernameExists(username)) {
                    status.setText("That username is already taken.");
                    return;
                }
                if (!Validator.isValidEmail(email)) {
                    status.setText("Enter a valid email address.");
                    return;
                }
                if (!Validator.isValidPhone(phone)) {
                    status.setText("Enter a valid phone number, for example +60123456789.");
                    return;
                }
                if (creating && !Validator.isStrongEnoughPassword(password)) {
                    status.setText("Password must be 6+ characters and contain a letter and a digit.");
                    return;
                }
                if (!creating && !password.isEmpty() && !Validator.isStrongEnoughPassword(password)) {
                    status.setText("New password must be 6+ characters and contain a letter and a digit.");
                    return;
                }
                if ("Patient".equals(role)) {
                    String dob = dobF.getText().trim();
                    if (!Validator.isPlausibleDateOfBirth(dob)) {
                        status.setText("A patient needs a real past date of birth in YYYY-MM-DD format.");
                        return;
                    }
                }

                Department dept = (Department) deptBox.getSelectedItem();
                MedicalManager manager = (MedicalManager) managerBox.getSelectedItem();

                if (creating) {
                    String id = userService.generateUserId();
                    User created;
                    if ("Doctor".equals(role)) {
                        created = new Doctor(id, username, password, fullName, email, phone,
                                dept == null ? "" : dept.getDepartmentId(),
                                specialtyF.getText().trim(),
                                manager == null ? "" : manager.getUserId());
                    } else if ("MedicalManager".equals(role)) {
                        created = new MedicalManager(id, username, password, fullName, email, phone,
                                dept == null ? "" : dept.getDepartmentId());
                    } else if ("Nurse".equals(role)) {
                        Ward w = (Ward) wardBox.getSelectedItem();
                        created = new Nurse(id, username, password, fullName, email, phone,
                                dept == null ? "" : dept.getDepartmentId(),
                                w == null ? "" : w.getWardId(),
                                (String) shiftBox.getSelectedItem());
                    } else if ("Patient".equals(role)) {
                        created = new Patient(id, username, password, fullName, email, phone,
                                dobF.getText().trim(), (String) insuranceBox.getSelectedItem());
                    } else {
                        Object chosen = profileBox.getSelectedItem();
                        created = new AdminStaff(id, username, password, fullName, email, phone,
                                chosen instanceof StaffProfile
                                        ? (StaffProfile) chosen : StaffProfile.SYSTEM_ADMIN);
                    }
                    userService.addUser(created);
                    showSuccess(role + " account created for " + fullName + " (" + id + ").");
                } else {
                    existing.setFullName(fullName);
                    existing.setEmail(email);
                    existing.setPhone(phone);
                    if (!password.isEmpty()) existing.setPassword(password);

                    // POLYMORPHISM: the extra fields written depend on the real subclass.
                    if (existing instanceof Doctor) {
                        Doctor d = (Doctor) existing;
                        d.setSpecialty(specialtyF.getText().trim());
                        d.setDepartmentId(dept == null ? "" : dept.getDepartmentId());
                        d.setManagerId(manager == null ? "" : manager.getUserId());
                    } else if (existing instanceof MedicalManager) {
                        ((MedicalManager) existing).setDepartmentId(
                                dept == null ? "" : dept.getDepartmentId());
                    } else if (existing instanceof Nurse) {
                        Nurse n = (Nurse) existing;
                        Ward w = (Ward) wardBox.getSelectedItem();
                        n.setDepartmentId(dept == null ? "" : dept.getDepartmentId());
                        n.setWardId(w == null ? "" : w.getWardId());
                        n.setShift((String) shiftBox.getSelectedItem());
                    } else if (existing instanceof AdminStaff) {
                        Object chosen = profileBox.getSelectedItem();
                        if (chosen instanceof StaffProfile) {
                            ((AdminStaff) existing).setProfile((StaffProfile) chosen);
                        }
                    } else if (existing instanceof Patient) {
                        Patient p = (Patient) existing;
                        p.setDob(dobF.getText().trim());
                        p.setInsuranceNetwork((String) insuranceBox.getSelectedItem());
                    }
                    userService.updateUser(existing);
                    showSuccess("Changes to " + fullName + " were saved.");
                }
                dispose();
            });
        }

        private void selectWard(JComboBox<Ward> box, String wardId) {
            for (int i = 0; i < box.getItemCount(); i++) {
                if (box.getItemAt(i).getWardId().equals(wardId)) {
                    box.setSelectedIndex(i);
                    return;
                }
            }
        }

        private void selectDepartment(JComboBox<Department> box, String departmentId) {
            for (int i = 0; i < box.getItemCount(); i++) {
                if (box.getItemAt(i).getDepartmentId().equals(departmentId)) {
                    box.setSelectedIndex(i);
                    return;
                }
            }
        }

        private void selectManager(JComboBox<MedicalManager> box, String managerId) {
            for (int i = 0; i < box.getItemCount(); i++) {
                if (box.getItemAt(i).getUserId().equals(managerId)) {
                    box.setSelectedIndex(i);
                    return;
                }
            }
        }
    }
}
