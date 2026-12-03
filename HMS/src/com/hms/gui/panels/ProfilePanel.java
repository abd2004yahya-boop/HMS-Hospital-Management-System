package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.base.FormBuilder;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Doctor;
import com.hms.model.MedicalManager;
import com.hms.model.Patient;
import com.hms.model.User;
import com.hms.service.DepartmentService;
import com.hms.service.InsuranceNetworkService;
import com.hms.service.UserService;
import com.hms.util.Validator;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.FlowLayout;

/**
 * The shared "edit personal profile" screen used by all four roles.
 * <p>
 * OOP CONCEPT - POLYMORPHISM through runtime type inspection. The screen is
 * written once against the abstract {@link User} type, and the extra section it
 * shows is decided by the object's actual class: a {@link Patient} additionally
 * edits date of birth and insurance network (both of which feed straight into
 * billing), a {@link Doctor} edits their clinical specialty, and a
 * {@link MedicalManager} sees which department they oversee. The read-only
 * header rows are produced by the polymorphic {@code getRole()} and
 * {@code getRoleDescription()} calls.
 */
public class ProfilePanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final UserService userService = new UserService();
    private final User user;

    @Override protected String getPageTitle() { return Messages.t("page.ProfilePanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.ProfilePanel.sub");
    }

    public ProfilePanel(User user) {
        this.user = user;

        JTextField fullNameF = UIComponents.textField(20);
        fullNameF.setText(user.getFullName());
        JTextField emailF = UIComponents.textField(20);
        emailF.setText(user.getEmail());
        JTextField phoneF = UIComponents.textField(20);
        phoneF.setText(user.getPhone());
        JPasswordField passwordF = UIComponents.passwordField(20);
        JPasswordField confirmF = UIComponents.passwordField(20);

        FormBuilder form = new FormBuilder()
                .section("Account")
                .readOnlyRow("User ID:", user.getUserId())
                .readOnlyRow("Username:", user.getUsername())
                .readOnlyRow("Role:", user.getRoleDescription())
                .section("Personal details")
                .row("Full name:", fullNameF)
                .row("Email:", emailF)
                .row("Phone:", phoneF);

        // ---- POLYMORPHIC SECTION: extra fields depend on the runtime subclass ----
        final JTextField dobF = UIComponents.textField(20);
        final JComboBox<String> insuranceBox = UIComponents.comboBox(
                new InsuranceNetworkService().getAcceptedNames().toArray(new String[0]));
        final JTextField specialtyF = UIComponents.textField(20);

        if (user instanceof Patient) {
            Patient p = (Patient) user;
            dobF.setText(p.getDob());
            insuranceBox.setSelectedItem(p.getInsuranceNetwork());
            form.section("Patient details")
                .row("Date of birth:", dobF)
                .row("Insurance network:", insuranceBox)
                .fullWidth(UIComponents.hint(Messages.t("p.your.insurance.network.is.applied.as.c271")));
        } else if (user instanceof Doctor) {
            Doctor d = (Doctor) user;
            specialtyF.setText(d.getSpecialty());
            form.section("Clinical details")
                .row("Specialty:", specialtyF)
                .readOnlyRow("Department:", new DepartmentService().nameOf(d.getDepartmentId()))
                .readOnlyRow("Reports to:", d.hasManager()
                        ? userService.nameOf(d.getManagerId())
                        : "Not yet assigned by Admin Staff")
                .fullWidth(UIComponents.hint(Messages.t("p.your.department.and.supervising.medical.manager.06e4")));
        } else if (user instanceof MedicalManager) {
            MedicalManager m = (MedicalManager) user;
            form.section("Management details")
                .readOnlyRow("Department overseen:",
                        m.getDepartmentId().isEmpty()
                                ? "None claimed yet"
                                : new DepartmentService().nameOf(m.getDepartmentId()))
                .readOnlyRow("Doctors supervised:",
                        String.valueOf(userService.getDoctorsByManager(m.getUserId()).size()))
                .fullWidth(UIComponents.hint(Messages.t("p.claim.a.department.from.the.departments.b20a")));
        }

        form.section("Change password")
            .row("New password:", passwordF)
            .row("Confirm password:", confirmF)
            .fullWidth(UIComponents.hint(Messages.t("p.leave.both.password.boxes.empty.to.2219")));

        JButton saveBtn = UIComponents.primaryButton(Messages.t("p.save.changes.daa6"));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
        actions.setOpaque(false);
        actions.add(saveBtn);
        form.fullWidth(actions);

        saveBtn.addActionListener(e -> save(fullNameF, emailF, phoneF, passwordF, confirmF,
                dobF, insuranceBox, specialtyF));

        layoutPage(form.buildCompact(560));
    }

    private void save(JTextField fullNameF, JTextField emailF, JTextField phoneF,
                      JPasswordField passwordF, JPasswordField confirmF,
                      JTextField dobF, JComboBox<String> insuranceBox, JTextField specialtyF) {

        String fullName = fullNameF.getText().trim();
        String email = emailF.getText().trim();
        String phone = phoneF.getText().trim();
        String password = new String(passwordF.getPassword());
        String confirm = new String(confirmF.getPassword());

        if (!Validator.isValidName(fullName)) {
            showError(Messages.t("p.full.name.must.use.letters.only.15b5"));
            return;
        }
        if (!Validator.isValidEmail(email)) {
            showError(Messages.t("p.enter.a.valid.email.address.for.a9f3"));
            return;
        }
        if (!Validator.isValidPhone(phone)) {
            showError(Messages.t("p.enter.a.valid.phone.number.for.ded7"));
            return;
        }
        if (!password.isEmpty()) {
            if (!Validator.isStrongEnoughPassword(password)) {
                showError(Messages.t("p.new.password.must.be.at.least.9479"));
                return;
            }
            if (!password.equals(confirm)) {
                showError(Messages.t("p.the.two.passwords.do.not.match.dbe6"));
                return;
            }
        }

        // POLYMORPHIC VALIDATION: patient-only rules apply only to a Patient object.
        if (user instanceof Patient) {
            String dob = dobF.getText().trim();
            if (!Validator.isPlausibleDateOfBirth(dob)) {
                showError(Messages.t("p.date.of.birth.must.be.a.f3f7"));
                return;
            }
            Patient p = (Patient) user;
            p.setDob(dob);
            p.setInsuranceNetwork((String) insuranceBox.getSelectedItem());
        } else if (user instanceof Doctor) {
            ((Doctor) user).setSpecialty(specialtyF.getText().trim());
        }

        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhone(phone);
        if (!password.isEmpty()) user.setPassword(password);

        userService.updateUser(user);
        passwordF.setText("");
        confirmF.setText("");
        showSuccess("Profile saved successfully"
                + (password.isEmpty() ? "." : " - your new password takes effect at your next sign-in."));
    }
}
