package com.hms.gui;

import com.hms.i18n.Messages;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.User;
import com.hms.service.UserService;
import com.hms.util.Validator;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;

/**
 * The branded sign-in screen: a navy identity panel beside the credentials
 * card. Patients self-register from here; all other roles are created
 * internally by Admin Staff, as the brief specifies.
 */
public class LoginFrame extends JFrame {

	private static final long serialVersionUID = 1L;

	private final UserService userService = new UserService();
	private JTextField usernameField;
	private JPasswordField passwordField;
	private JLabel statusLabel;

	public LoginFrame() {
		setTitle(Messages.t("app.name") + " - " + Messages.t("app.system"));
		setSize(940, 580);
		setMinimumSize(new Dimension(820, 520));
		setLocationRelativeTo(null);
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

		JPanel root = new JPanel(new GridBagLayout());
		root.setBackground(Theme.BACKGROUND);
		setContentPane(root);

		JPanel split = new JPanel(new GridLayout(1, 2));
		split.setPreferredSize(new Dimension(880, 520));
		split.setBorder(BorderFactory.createLineBorder(Theme.BORDER, 1));
		split.add(buildBrandingPanel());
		split.add(buildLoginCardPanel());

		root.add(split, new GridBagConstraints());
		getRootPane().setDefaultButton(null);
	}

	private JPanel buildBrandingPanel() {
		JPanel p = new JPanel(new GridBagLayout());
		p.setBackground(Theme.NAVY);

		JPanel inner = new JPanel();
		inner.setOpaque(false);
		inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));

		JLabel mark = new JLabel("✚");
		mark.setFont(new Font("SansSerif", Font.PLAIN, 52));
		mark.setForeground(Color.WHITE);
		mark.setAlignmentX(Component.CENTER_ALIGNMENT);

		JLabel name = new JLabel(Messages.t("app.name"));
		name.setFont(new Font("SansSerif", Font.BOLD, 25));
		name.setForeground(Color.WHITE);
		name.setAlignmentX(Component.CENTER_ALIGNMENT);

		JLabel subtitle = new JLabel(Messages.t("app.system"));
		subtitle.setFont(new Font("SansSerif", Font.PLAIN, 14));
		subtitle.setForeground(Theme.SIDEBAR_TEXT);
		subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);

		JLabel tagline = new JLabel("<html><div style='text-align:center; width:240px;'>"
				+ "One record for every patient. One place for every clinician." + "</div></html>");
		tagline.setFont(new Font("SansSerif", Font.PLAIN, 12));
		tagline.setForeground(new Color(0x92A9C0));
		tagline.setAlignmentX(Component.CENTER_ALIGNMENT);
		tagline.setBorder(BorderFactory.createEmptyBorder(22, 0, 0, 0));

		JLabel roles = new JLabel("<html><div style='text-align:center; width:250px; line-height:170%;'>"
				+ "Admin Staff&nbsp; &middot; &nbsp;Medical Managers<br>"
				+ "Doctors&nbsp; &middot; &nbsp;Patients</div></html>");
		roles.setFont(new Font("SansSerif", Font.PLAIN, 11));
		roles.setForeground(new Color(0x7B93AC));
		roles.setAlignmentX(Component.CENTER_ALIGNMENT);
		roles.setBorder(BorderFactory.createEmptyBorder(26, 0, 0, 0));

		inner.add(mark);
		inner.add(Box.createVerticalStrut(16));
		inner.add(name);
		inner.add(Box.createVerticalStrut(5));
		inner.add(subtitle);
		inner.add(tagline);
		inner.add(roles);

		p.add(inner);
		return p;
	}

	private JPanel buildLoginCardPanel() {
		JPanel outer = new JPanel(new GridBagLayout());
		outer.setBackground(Theme.CARD_WHITE);

		JPanel card = new JPanel(new GridBagLayout());
		card.setOpaque(false);
		card.setBorder(BorderFactory.createEmptyBorder(0, 46, 0, 46));

		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.weightx = 1;
		int row = 0;

		JLabel welcome = new JLabel(Messages.t("login.title"));
		welcome.setFont(Theme.FONT_TITLE);
		welcome.setForeground(Theme.NAVY);
		c.insets = new Insets(0, 0, 2, 0);
		c.gridy = row++;
		card.add(welcome, c);

		JLabel sub = new JLabel(Messages.t("login.title"));
		sub.setFont(Theme.FONT_SMALL);
		sub.setForeground(Theme.TEXT_MUTED);
		c.insets = new Insets(0, 0, 22, 0);
		c.gridy = row++;
		card.add(sub, c);

		c.insets = new Insets(0, 0, 4, 0);
		c.gridy = row++;
		card.add(UIComponents.fieldLabel(Messages.t("login.username")), c);

		usernameField = UIComponents.textField(18);
		usernameField.setPreferredSize(new Dimension(260, 34));
		c.insets = new Insets(0, 0, 14, 0);
		c.gridy = row++;
		card.add(usernameField, c);

		c.insets = new Insets(0, 0, 4, 0);
		c.gridy = row++;
		card.add(UIComponents.fieldLabel(Messages.t("login.password")), c);

		passwordField = UIComponents.passwordField(18);
		passwordField.setPreferredSize(new Dimension(260, 34));
		c.insets = new Insets(0, 0, 20, 0);
		c.gridy = row++;
		card.add(passwordField, c);

		JButton loginBtn = UIComponents.primaryButton(Messages.t("login.button"));
		loginBtn.setPreferredSize(new Dimension(260, 38));
		c.insets = new Insets(0, 0, 8, 0);
		c.gridy = row++;
		card.add(loginBtn, c);

		JButton registerBtn = UIComponents.secondaryButton(Messages.t("login.register"));
		registerBtn.setPreferredSize(new Dimension(260, 36));
		c.gridy = row++;
		card.add(registerBtn, c);

		statusLabel = new JLabel(" ");
		statusLabel.setFont(Theme.FONT_SMALL_B);
		statusLabel.setForeground(Theme.DANGER);
		c.insets = new Insets(10, 0, 0, 0);
		c.gridy = row++;
		card.add(statusLabel, c);

		JLabel hint = new JLabel("<html><div style='color:#6A7885;'>"
				+ "Demo administrator: <b>admin</b> / <b>admin123</b></div></html>");
		hint.setFont(Theme.FONT_SMALL);
		c.insets = new Insets(16, 0, 0, 0);
		c.gridy = row++;
		card.add(hint, c);

		// Language can be chosen before signing in, so a user who does not read
		// English is not forced through an English login screen first.
		JComboBox<Messages.Language> lang = new JComboBox<>(Messages.Language.values());
		lang.setSelectedItem(Messages.getLanguage());
		lang.setFont(Theme.FONT_SMALL);
		lang.setToolTipText(Messages.t("login.language"));
		lang.addActionListener(e -> {
			Object sel = lang.getSelectedItem();
			if (sel instanceof Messages.Language && sel != Messages.getLanguage()) {
				Messages.setLanguage((Messages.Language) sel);
				// The login window is small and stateless, so the cleanest way to
				// relabel it is to open a fresh one and dispose of this.
				LoginFrame replacement = new LoginFrame();
				replacement.setVisible(true);
				dispose();
			}
		});
		c.insets = new Insets(14, 0, 0, 0);
		c.gridy = row++;
		card.add(lang, c);

		outer.add(card);

		loginBtn.addActionListener(e -> doLogin());
		usernameField.addActionListener(e -> passwordField.requestFocusInWindow());
		passwordField.addActionListener(e -> doLogin());
		registerBtn.addActionListener(e -> new RegisterDialog(this).setVisible(true));

		return outer;
	}

	private void doLogin() {
		String username = usernameField.getText().trim();
		String password = new String(passwordField.getPassword());

		if (!Validator.isNonEmpty(username) || !Validator.isNonEmpty(password)) {
			fail("Please enter both a username and a password.");
			return;
		}
		if (userService.isLockedOut(username)) {
			fail("This username is locked after 3 failed attempts. Please contact Admin Staff.");
			return;
		}

		User user = userService.login(username, password);
		if (user == null) {
			int left = userService.attemptsLeft(username);
			if (left <= 0) {
				fail("Locked after 3 failed attempts. Please contact Admin Staff.");
			} else {
				fail("Incorrect username or password, or the account is deactivated. " + "Attempts remaining: " + left);
			}
			passwordField.setText("");
			return;
		}

		statusLabel.setText(" ");
		dispose();
		new MainFrame(user).setVisible(true);
	}

	private void fail(String message) {
		statusLabel.setForeground(Theme.DANGER);
		statusLabel.setText("<html><div style='width:260px;'>" + message + "</div></html>");
	}
}
