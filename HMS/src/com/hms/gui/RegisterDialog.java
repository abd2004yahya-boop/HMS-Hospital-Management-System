package com.hms.gui;

import com.hms.gui.base.FormBuilder;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Patient;
import com.hms.service.InsuranceNetworkService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.LocalDate;

/**
 * Patient self-registration. Only patients may register themselves; Admin Staff
 * creates every Doctor, Medical Manager and Admin account internally.
 * <p>
 * Every field is validated before the account is created, so no invalid record
 * can ever reach {@code users.txt}.
 */
public class RegisterDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final UserService userService = new UserService();

    public RegisterDialog(JFrame parent) {
        super(parent, "New Patient Registration", true);
        setSize(560, 620);
        setMinimumSize(new Dimension(500, 560));
        setLocationRelativeTo(parent);

        JPanel root = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        root.setBackground(Theme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        root.add(UIComponents.pageHeader("Register as a patient",
                "Create your own account to book appointments and view your records."),
                BorderLayout.NORTH);

        JTextField fullNameF = UIComponents.textField(18);
        JTextField usernameF = UIComponents.textField(18);
        JPasswordField passwordF = UIComponents.passwordField(18);
        JPasswordField confirmF = UIComponents.passwordField(18);
        JTextField emailF = UIComponents.textField(18);
        JTextField phoneF = UIComponents.textField(18);
        JTextField dobF = UIComponents.textField(18);
        dobF.setToolTipText("Format: YYYY-MM-DD, for example 1998-04-21");

        JComboBox<String> insuranceBox = UIComponents.comboBox(
                new InsuranceNetworkService().getAcceptedNames().toArray(new String[0]));

        JLabel status = new JLabel(" ");
        status.setFont(Theme.FONT_SMALL_B);
        status.setForeground(Theme.DANGER);

        FormBuilder form = new FormBuilder()
                .section("Your details")
                .row("Full name:", fullNameF)
                .row("Date of birth:", dobF)
                .row("Email:", emailF)
                .row("Phone:", phoneF)
                .section("Sign-in")
                .row("Username:", usernameF)
                .row("Password:", passwordF)
                .row("Confirm password:", confirmF)
                .section("Insurance")
                .row("Insurance network:", insuranceBox)
                .fullWidth(UIComponents.hint(
                        "Your insurance network determines the discount applied to your bills. "
                                + "Choose \"None\" if you are self-paying; you can change this later "
                                + "from My Profile."))
                .fullWidth(status);

        root.add(form.build(), BorderLayout.CENTER);

        JButton submit = UIComponents.primaryButton("Create my account");
        JButton cancel = UIComponents.secondaryButton("Cancel");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(submit);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().setDefaultButton(submit);

        cancel.addActionListener(e -> dispose());

        submit.addActionListener(e -> {
            String fullName = fullNameF.getText().trim();
            String username = usernameF.getText().trim();
            String password = new String(passwordF.getPassword());
            String confirm = new String(confirmF.getPassword());
            String email = emailF.getText().trim();
            String phone = phoneF.getText().trim();
            String dob = dobF.getText().trim();
            String insurance = (String) insuranceBox.getSelectedItem();

            if (!Validator.isValidName(fullName)) {
                status.setText("Enter your full name using letters only (2-60 characters).");
                return;
            }
            if (!Validator.isValidDate(dob)) {
                status.setText("Date of birth must be a real date in YYYY-MM-DD format.");
                return;
            }
            if (!Validator.isPlausibleDateOfBirth(dob)) {
                status.setText("Date of birth must be in the past and within the last 120 years.");
                return;
            }
            if (!Validator.isValidEmail(email)) {
                status.setText("Enter a valid email address, for example name@example.com.");
                return;
            }
            if (!Validator.isValidPhone(phone)) {
                status.setText("Enter a valid phone number, for example +60123456789.");
                return;
            }
            if (!Validator.isValidUsername(username)) {
                status.setText("Username must be 3-20 characters: letters, digits, dot or underscore.");
                return;
            }
            if (userService.usernameExists(username)) {
                status.setText("That username is already taken. Please choose another.");
                return;
            }
            if (!Validator.isStrongEnoughPassword(password)) {
                status.setText("Password must be at least 6 characters and contain a letter and a digit.");
                return;
            }
            if (!password.equals(confirm)) {
                status.setText("The two passwords do not match.");
                return;
            }

            Patient patient = new Patient(userService.generateUserId(), username, password,
                    fullName, email, phone, dob, insurance);
            userService.addUser(patient);

            UIHelper.info(this, "Welcome to APU Medical Centre, " + fullName + ".\n\n"
                    + "Your patient ID is " + patient.getUserId() + ".\n"
                    + "You can now sign in with the username \"" + username + "\".");
            dispose();
        });

        // A small courtesy: pre-fill a plausible DOB format hint.
        dobF.setText("");
        dobF.putClientProperty("today", LocalDate.now().toString());
    }
}
