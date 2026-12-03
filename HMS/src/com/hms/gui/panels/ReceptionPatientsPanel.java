package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.base.FormBuilder;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.Patient;
import com.hms.service.AppointmentService;
import com.hms.service.AuditService;
import com.hms.service.InsuranceNetworkService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reception: the patient register.
 * <p>
 * The front desk registers people who walk in and cannot register themselves,
 * and keeps their contact details correct. It does <b>not</b> open medical
 * records: nothing on this screen shows a diagnosis, an assessment, a
 * prescription or a result. What it shows is the information a receptionist
 * legitimately needs to identify the person in front of them and to reach them
 * later - name, patient id, age, telephone, email and insurance network - plus
 * a count of their bookings so the desk can see at a glance whether somebody is
 * expected.
 * <p>
 * <b>Reuse.</b> Registration goes through the same {@link UserService} and the
 * same {@link Validator} rules as a patient registering themselves on the login
 * screen, and ids come from {@code UserService.generateUserId()}. There is no
 * second patient store and no second set of validation rules - a patient created
 * here is indistinguishable from one who signed up online, which is what allows
 * them to log in afterwards with the credentials the desk hands them.
 */
public class ReceptionPatientsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final AdminStaff staff;
    private final UserService userService = new UserService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final InsuranceNetworkService insuranceService = new InsuranceNetworkService();
    private final AuditService auditService = new AuditService();

    private final JTextField searchField = UIComponents.textField(22);
    private final DefaultTableModel model;
    private final JTable table;

    @Override protected String getPageTitle() {
        return Messages.t("page.ReceptionPatientsPanel.title");
    }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.ReceptionPatientsPanel.sub");
    }

    public ReceptionPatientsPanel(AdminStaff staff) {
        this.staff = staff;

        model = new DefaultTableModel(new String[]{
                Messages.t("p.rec.col.patient.id.4b10"),
                Messages.t("p.rec.col.full.name.9d77"),
                Messages.t("p.rec.col.age.1c2f"),
                Messages.t("p.rec.col.phone.7a34"),
                Messages.t("p.rec.col.email.5e81"),
                Messages.t("p.rec.col.insurance.2f66"),
                Messages.t("p.rec.col.bookings.8b19"),
                Messages.t("p.rec.col.account.c3d2")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.colourStatusColumn(table, 7);
        UIComponents.setColumnWidths(table, 90, 210, 60, 140, 230, 180, 90, 100);

        JButton searchBtn = UIComponents.primaryButton(Messages.t("p.rec.search.0f21"));
        JButton clearBtn = UIComponents.secondaryButton(Messages.t("p.rec.show.all.6d43"));
        JButton registerBtn = UIComponents.successButton(Messages.t("p.rec.register.patient.a904"));
        JButton editBtn = UIComponents.secondaryButton(Messages.t("p.rec.update.contact.details.71bc"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.rec.find.patient.3e57")));
        toolbar.add(searchField);
        toolbar.add(searchBtn);
        toolbar.add(clearBtn);
        toolbar.add(UIComponents.gap(14));
        toolbar.add(registerBtn);
        toolbar.add(editBtn);

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        searchBtn.addActionListener(e -> refresh());
        searchField.addActionListener(e -> refresh());
        clearBtn.addActionListener(e -> { searchField.setText(""); refresh(); });
        registerBtn.addActionListener(e -> registerPatient());
        editBtn.addActionListener(e -> updateContactDetails());

        refresh();

        layoutPage(body, Messages.t("p.rec.patients.footer.b5e0"));
    }

    // ------------------------------------------------------------------

    /** Matches on name, patient id, username, phone or email. */
    private List<Patient> matches() {
        String q = searchField.getText().trim().toLowerCase(Locale.ROOT);
        List<Patient> found = new ArrayList<>();
        for (Patient p : userService.getAllPatients()) {
            if (q.isEmpty()
                    || p.getFullName().toLowerCase(Locale.ROOT).contains(q)
                    || p.getUserId().toLowerCase(Locale.ROOT).contains(q)
                    || p.getUsername().toLowerCase(Locale.ROOT).contains(q)
                    || p.getPhone().toLowerCase(Locale.ROOT).contains(q)
                    || p.getEmail().toLowerCase(Locale.ROOT).contains(q)) {
                found.add(p);
            }
        }
        return found;
    }

    private void refresh() {
        model.setRowCount(0);
        List<Patient> found = matches();
        for (Patient p : found) {
            int age = p.getAge();
            model.addRow(new Object[]{
                    p.getUserId(), p.getFullName(),
                    age >= 0 ? String.valueOf(age) : "-",
                    p.getPhone().isEmpty() ? "-" : p.getPhone(),
                    p.getEmail().isEmpty() ? "-" : p.getEmail(),
                    p.getInsuranceNetwork(),
                    String.valueOf(appointmentService.getByPatient(p.getUserId()).size()),
                    p.isActive() ? "Active" : "Inactive"});
        }

        String q = searchField.getText().trim();
        if (found.isEmpty()) {
            showWarning(q.isEmpty()
                    ? Messages.t("p.rec.no.patients.registered.9e1c")
                    : Messages.t("p.rec.no.patient.matches.7c40") + " \"" + q + "\".");
        } else if (q.isEmpty()) {
            showInfo(found.size() + " " + Messages.t("p.rec.patients.on.the.register.2a88"));
        } else {
            showSuccess(found.size() + " " + Messages.t("p.rec.matching.patients.b1f7"));
        }
    }

    private Patient selectedPatient() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            showError(Messages.t("p.rec.select.a.patient.first.d502"));
            return null;
        }
        String id = (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0);
        for (Patient p : userService.getAllPatients()) {
            if (p.getUserId().equals(id)) return p;
        }
        showError(Messages.t("p.rec.that.patient.no.longer.exists.6a3e"));
        return null;
    }

    // ------------------------------------------------------------------
    // registration
    // ------------------------------------------------------------------

    private void registerPatient() {
        JTextField nameF = UIComponents.textField(22);
        JTextField usernameF = UIComponents.textField(22);
        JPasswordField passwordF = UIComponents.passwordField(22);
        JPasswordField confirmF = UIComponents.passwordField(22);
        JTextField emailF = UIComponents.textField(22);
        JTextField phoneF = UIComponents.textField(22);
        JTextField dobF = UIComponents.textField(22);

        Set<String> networks = insuranceService.getAcceptedNames();
        List<String> options = new ArrayList<>();
        options.add("None");
        options.addAll(networks);
        JComboBox<String> insuranceBox =
                UIComponents.comboBox(options.toArray(new String[0]));

        FormBuilder form = new FormBuilder();
        form.row(Messages.t("p.rec.f.full.name.0d92"), nameF);
        form.row(Messages.t("p.rec.f.date.of.birth.5b31"), dobF);
        form.row(Messages.t("p.rec.f.phone.c718"), phoneF);
        form.row(Messages.t("p.rec.f.email.3a05"), emailF);
        form.row(Messages.t("p.rec.f.insurance.network.9e24"), insuranceBox);
        form.row(Messages.t("p.rec.f.username.4f83"), usernameF);
        form.row(Messages.t("p.rec.f.password.2c60"), passwordF);
        form.row(Messages.t("p.rec.f.confirm.password.8d17"), confirmF);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(form.build(), BorderLayout.CENTER);
        wrapper.setPreferredSize(new Dimension(430, 330));

        while (true) {
            int choice = JOptionPane.showConfirmDialog(this, wrapper,
                    Messages.t("p.rec.register.a.new.patient.1b58"),
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) return;

            String fullName = nameF.getText().trim();
            String username = usernameF.getText().trim();
            String password = new String(passwordF.getPassword());
            String confirm = new String(confirmF.getPassword());
            String email = emailF.getText().trim();
            String phone = phoneF.getText().trim();
            String dob = dobF.getText().trim();
            String insurance = (String) insuranceBox.getSelectedItem();

            // Exactly the rules a patient registering themselves must satisfy.
            String problem = null;
            if (!Validator.isValidName(fullName)) {
                problem = "Enter the patient's full name using letters only (2-60 characters).";
            } else if (!Validator.isValidDate(dob)) {
                problem = "Date of birth must be a real date in YYYY-MM-DD format.";
            } else if (!Validator.isPlausibleDateOfBirth(dob)) {
                problem = "Date of birth must be in the past and within the last 120 years.";
            } else if (!Validator.isValidEmail(email)) {
                problem = "Enter a valid email address, for example name@example.com.";
            } else if (!Validator.isValidPhone(phone)) {
                problem = "Enter a valid phone number, for example +60123456789.";
            } else if (!Validator.isValidUsername(username)) {
                problem = "Username must be 3-20 characters: letters, digits, dot or underscore.";
            } else if (userService.usernameExists(username)) {
                problem = "That username is already taken. Please choose another.";
            } else if (!Validator.isStrongEnoughPassword(password)) {
                problem = "Password must be at least 6 characters and contain a letter and a digit.";
            } else if (!password.equals(confirm)) {
                problem = "The two passwords do not match.";
            }

            if (problem != null) {
                UIHelper.warn(this, problem);
                showError(problem);
                continue;
            }

            Patient patient = new Patient(userService.generateUserId(), username, password,
                    fullName, email, phone, dob, insurance);
            userService.addUser(patient);

            auditService.log(staff, "REGISTER PATIENT",
                    "Registered " + fullName + " (" + patient.getUserId()
                            + ") at the front desk");

            UIHelper.info(this, Messages.t("p.rec.registered.ok.4e29") + "\n\n"
                    + fullName + "\n"
                    + "Patient ID: " + patient.getUserId() + "\n"
                    + "Username: " + username + "\n\n"
                    + Messages.t("p.rec.registered.hand.over.8c51"));

            searchField.setText(fullName);
            refresh();
            showSuccess(fullName + " " + Messages.t("p.rec.was.registered.as.9b06")
                    + " " + patient.getUserId() + ".");
            return;
        }
    }

    // ------------------------------------------------------------------
    // demographic maintenance
    // ------------------------------------------------------------------

    private void updateContactDetails() {
        Patient p = selectedPatient();
        if (p == null) return;

        JTextField phoneF = UIComponents.textField(22);
        JTextField emailF = UIComponents.textField(22);
        phoneF.setText(p.getPhone());
        emailF.setText(p.getEmail());

        Set<String> networks = insuranceService.getAcceptedNames();
        List<String> options = new ArrayList<>();
        options.add("None");
        options.addAll(networks);
        if (!options.contains(p.getInsuranceNetwork())) options.add(p.getInsuranceNetwork());
        JComboBox<String> insuranceBox =
                UIComponents.comboBox(options.toArray(new String[0]));
        insuranceBox.setSelectedItem(p.getInsuranceNetwork());

        FormBuilder form = new FormBuilder();
        form.row(Messages.t("p.rec.f.phone.c718"), phoneF);
        form.row(Messages.t("p.rec.f.email.3a05"), emailF);
        form.row(Messages.t("p.rec.f.insurance.network.9e24"), insuranceBox);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(form.build(), BorderLayout.CENTER);
        wrapper.setPreferredSize(new Dimension(420, 170));

        int choice = JOptionPane.showConfirmDialog(this, wrapper,
                Messages.t("p.rec.update.details.for.5c93") + " " + p.getFullName(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;

        String phone = phoneF.getText().trim();
        String email = emailF.getText().trim();

        if (!Validator.isValidPhone(phone)) {
            showError(Messages.t("p.rec.invalid.phone.0a77"));
            return;
        }
        if (!Validator.isValidEmail(email)) {
            showError(Messages.t("p.rec.invalid.email.3f19"));
            return;
        }

        p.setPhone(phone);
        p.setEmail(email);
        p.setInsuranceNetwork((String) insuranceBox.getSelectedItem());
        userService.updateUser(p);

        auditService.log(staff, "UPDATE PATIENT CONTACT",
                "Updated contact details for " + p.getFullName() + " (" + p.getUserId() + ")");

        refresh();
        showSuccess(Messages.t("p.rec.contact.details.updated.for.2d84") + " " + p.getFullName() + ".");
    }
}
