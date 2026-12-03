package com.hms.gui;

import com.hms.gui.theme.Accessibility;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.User;
import com.hms.service.NotificationService;
import com.hms.util.UIHelper;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.JSeparator;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * The application shell: a fixed navigation sidebar on the left and one content
 * area on the right.
 * <p>
 * OOP CONCEPT - POLYMORPHISM, and the system's access control in one line.
 * The constructor holds a single reference of the abstract type {@code User} and
 * calls {@code user.getMenuOptions()}. Because each of the four subclasses
 * overrides that method differently, the sidebar an administrator sees and the
 * sidebar a patient sees are built by the <em>same</em> code, with no
 * {@code if (role.equals("Admin"))} test anywhere. A role literally cannot reach
 * a screen it did not name, because the label never appears to be clicked.
 * <p>
 * Each navigation item rebuilds its panel from disk every time it is selected,
 * so an action taken on one screen (a new assessment, say) is immediately
 * visible on another (the patient's medical history) without signing out.
 */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    private final User user;
    private final JPanel contentArea = new JPanel(new BorderLayout());
    private final List<JButton> navButtons = new ArrayList<>();
    private final List<String> navLabels = new ArrayList<>();
    private final JLabel breadcrumb = new JLabel();
    private final JLabel todayLabel = new JLabel();
    private final JLabel notifBadge = new JLabel();
    /** Held in a field so the job title can be relabelled when the language changes. */
    private final JLabel roleLabel = new JLabel();
    private final NotificationService notificationService = new NotificationService();
    private int currentIndex = 0;

    /** Held in a field so it can be detached when the window closes. */
    private final Runnable languageListener = this::applyLanguage;

    public MainFrame(User user) {
        this.user = user;

        setTitle(Messages.t("app.name") + " - HMS  |  " + user.getFullName()
                + "  (" + roleTitle() + ")");
        setSize(1280, 740);
        setMinimumSize(new Dimension(1024, 640));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        getContentPane().setBackground(Theme.BACKGROUND);
        setLayout(new BorderLayout());

        // POLYMORPHIC CALL: the menu comes from the runtime subclass of `user`.
        for (String label : user.getMenuOptions()) {
            navLabels.add(label);
        }

        add(buildSidebar(), BorderLayout.WEST);

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Theme.BACKGROUND);
        main.add(buildTopBar(), BorderLayout.NORTH);
        contentArea.setBackground(Theme.BACKGROUND);
        main.add(contentArea, BorderLayout.CENTER);
        add(main, BorderLayout.CENTER);

        if (!navLabels.isEmpty()) selectNav(0);

        // Relabel in place whenever the language changes, rather than rebuilding
        // the window - the user stays exactly where they were.
        Messages.addChangeListener(languageListener);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                Messages.removeChangeListener(languageListener);
            }
        });
    }


    /**
     * The job title shown to the user.
     * <p>
     * For administrative staff this is the {@code StaffProfile} rather than the
     * bare role name, because "Admin Staff" is not a useful thing to tell a
     * receptionist or a pharmacist about themselves - and because the profile is
     * what actually determines what the account can do.
     */
    /** The one-line description under the user's name in the sidebar. */
    private String roleDescription() {
        if (user instanceof AdminStaff) {
            return Messages.t("profile." + ((AdminStaff) user).getProfile().name());
        }
        return user.getRoleDescription();
    }

    private String roleTitle() {
        if (user instanceof AdminStaff) {
            return Messages.t("profile." + ((AdminStaff) user).getProfile().name());
        }
        return Messages.t("role." + user.getRole());
    }

    /**
     * Re-reads every visible string from the current bundle. Called on start-up
     * and again each time the language selector changes.
     */
    private void applyLanguage() {
        setTitle(Messages.t("app.name") + " - HMS  |  " + user.getFullName()
                + "  (" + roleTitle() + ")");
        roleLabel.setText(roleDescription());
        for (int i = 0; i < navButtons.size() && i < navLabels.size(); i++) {
            String key = navLabels.get(i);
            navButtons.get(i).setText("  " + PanelFactory.iconFor(key) + "   "
                    + Messages.t("menu." + key));
        }
        todayLabel.setText(java.time.LocalDate.now().format(
                java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy",
                        new java.util.Locale(Messages.getLanguage().getCode()))));
        refreshNotificationBadge();
        if (!navLabels.isEmpty()) selectNav(currentIndex);
        revalidate();
        repaint();
    }

    /** Shows the unread count beside the top bar, or nothing when there is none. */
    private void refreshNotificationBadge() {
        int unread = 0;
        try {
            unread = notificationService.unreadCount(user.getUserId());
        } catch (RuntimeException ex) {
            System.err.println("[HMS] Could not count notifications: " + ex.getMessage());
        }
        if (unread > 0) {
            notifBadge.setText("  " + Messages.t("shell.notifications") + ": " + unread + "  ");
            notifBadge.setOpaque(true);
            notifBadge.setBackground(Theme.WARNING_BG);
            notifBadge.setForeground(Theme.WARNING);
        } else {
            notifBadge.setText("");
            notifBadge.setOpaque(false);
        }
    }

    // ---------------- top bar ----------------

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.CARD_WHITE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(11, 22, 11, 22)));

        breadcrumb.setFont(Theme.FONT_LABEL);
        breadcrumb.setForeground(Theme.TEXT_MUTED);
        bar.add(breadcrumb, BorderLayout.WEST);

        todayLabel.setText(java.time.LocalDate.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")));
        todayLabel.setFont(Theme.FONT_SMALL);
        todayLabel.setForeground(Theme.TEXT_MUTED);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);

        notifBadge.setFont(Theme.FONT_SMALL_B);
        notifBadge.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
        right.add(notifBadge);

        JToggleButton access = new JToggleButton(Messages.t("shell.accessibility"));
        access.setFont(Theme.FONT_SMALL);
        access.setFocusPainted(false);
        access.setSelected(Accessibility.isEnabled());
        access.setToolTipText(Messages.t("access.larger"));
        access.addActionListener(e -> {
            Accessibility.setEnabled(access.isSelected());
            UIHelper.info(this, Accessibility.isEnabled()
                    ? Messages.t("access.on") : Messages.t("access.off"));
        });
        right.add(access);

        JComboBox<Messages.Language> lang =
                new JComboBox<>(Messages.Language.values());
        lang.setSelectedItem(Messages.getLanguage());
        lang.setFont(Theme.FONT_SMALL);
        lang.setToolTipText(Messages.t("shell.language"));
        lang.addActionListener(e -> {
            Object sel = lang.getSelectedItem();
            if (sel instanceof Messages.Language) {
                Messages.setLanguage((Messages.Language) sel);
            }
        });
        right.add(lang);
        right.add(todayLabel);

        bar.add(right, BorderLayout.EAST);

        bar.setPreferredSize(new Dimension(10, 44));
        return bar;
    }

    // ---------------- sidebar ----------------

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(Theme.NAVY);
        sidebar.setPreferredSize(new Dimension(228, 0));

        sidebar.add(buildBrand(), BorderLayout.NORTH);

        JPanel navList = new JPanel();
        navList.setOpaque(false);
        navList.setLayout(new BoxLayout(navList, BoxLayout.Y_AXIS));
        navList.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));

        for (int i = 0; i < navLabels.size(); i++) {
            final int index = i;
            JButton btn = buildNavButton(navLabels.get(i));
            btn.addActionListener(e -> selectNav(index));
            navButtons.add(btn);
            navList.add(btn);
        }

        JScrollPane navScroll = new JScrollPane(navList);
        navScroll.setBorder(null);
        navScroll.setOpaque(false);
        navScroll.getViewport().setOpaque(false);
        navScroll.setHorizontalScrollBarPolicy(
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        navScroll.getVerticalScrollBar().setUnitIncrement(16);

        sidebar.add(navScroll, BorderLayout.CENTER);
        sidebar.add(buildFooter(), BorderLayout.SOUTH);

        return sidebar;
    }

    private JPanel buildBrand() {
        JPanel brand = new JPanel();
        brand.setOpaque(false);
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        brand.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 18));

        JLabel title = new JLabel("✚  APU Medical Centre");
        title.setFont(new Font("SansSerif", Font.BOLD, 15));
        title.setForeground(Color.WHITE);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sub = new JLabel("Hospital Management System");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(new Color(0x8FA6BE));
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);

        brand.add(title);
        brand.add(Box.createVerticalStrut(4));
        brand.add(sub);

        return brand;
    }

    private JButton buildNavButton(String label) {
        // `label` stays the untranslated key that PanelFactory dispatches on;
        // only the text shown to the user is translated.
        JButton btn = new JButton("  " + PanelFactory.iconFor(label) + "   "
                + Messages.t("menu." + label));

        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setFont(Theme.FONT_LABEL);
        btn.setForeground(Theme.SIDEBAR_TEXT);
        btn.setBackground(Theme.NAVY);
        btn.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 12));
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(false);
        btn.setOpaque(true);
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!isSelected(btn)) btn.setBackground(Theme.NAVY_LIGHT);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!isSelected(btn)) btn.setBackground(Theme.NAVY);
            }
        });

        return btn;
    }

    private boolean isSelected(JButton btn) {
        return Theme.MEDICAL_BLUE.equals(btn.getBackground());
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel();
        footer.setOpaque(false);
        footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));
        footer.setBorder(BorderFactory.createEmptyBorder(12, 18, 16, 18));

        JSeparator sep = new JSeparator();
        sep.setForeground(new Color(0x28496B));
        sep.setBackground(new Color(0x28496B));
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        sep.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel nameLbl = new JLabel(user.getFullName());
        nameLbl.setFont(Theme.FONT_LABEL);
        nameLbl.setForeground(Color.WHITE);
        nameLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        // POLYMORPHIC CALL: each role describes itself differently. For
        // administrative staff the description comes from the job profile, so a
        // receptionist reads "Reception" and a pharmacist reads "Pharmacy".
        roleLabel.setText(roleDescription());
        roleLabel.setFont(Theme.FONT_SMALL);
        roleLabel.setForeground(new Color(0x8FA6BE));
        roleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel idLbl = new JLabel("ID " + user.getUserId());
        idLbl.setFont(Theme.FONT_SMALL);
        idLbl.setForeground(new Color(0x6B849E));
        idLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton logoutBtn = new JButton("Sign out");
        logoutBtn.setFont(Theme.FONT_LABEL);
        logoutBtn.setForeground(Color.WHITE);
        logoutBtn.setBackground(new Color(0x7E2A24));
        logoutBtn.setFocusPainted(false);
        logoutBtn.setBorderPainted(false);
        logoutBtn.setOpaque(true);
        logoutBtn.setBorder(BorderFactory.createEmptyBorder(9, 14, 9, 14));
        logoutBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        logoutBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        logoutBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logoutBtn.addActionListener(e -> confirmLogout());

        footer.add(sep);
        footer.add(Box.createVerticalStrut(10));
        footer.add(nameLbl);
        footer.add(roleLabel);
        footer.add(idLbl);
        footer.add(Box.createVerticalStrut(10));
        footer.add(logoutBtn);

        return footer;
    }

    private void confirmLogout() {
        if (!UIHelper.confirm(this, "Sign out",
                "Sign out of APU Medical Centre?\n\nAny unsaved text on the current screen will be lost.")) {
            return;
        }

        dispose();
        new LoginFrame().setVisible(true);
    }

    // ---------------- navigation ----------------

    /**
     * Opens one navigation destination, rebuilding it from the data files so the
     * screen always shows current information.
     */
    private void selectNav(int index) {
        for (int i = 0; i < navButtons.size(); i++) {
            JButton b = navButtons.get(i);
            boolean selected = (i == index);
            b.setBackground(selected ? Theme.MEDICAL_BLUE : Theme.NAVY);
            b.setForeground(selected ? Color.WHITE : Theme.SIDEBAR_TEXT);
        }

        currentIndex = index;
        String label = navLabels.get(index);

        breadcrumb.setText(roleTitle()
                + "   ›   " + Messages.t("menu." + label));

        contentArea.removeAll();

        JComponent panel;

        try {
            panel = PanelFactory.create(label, user);

        } catch (RuntimeException ex) {
            // A failure building one screen must never bring down the application.
            System.err.println("[HMS] Failed to open \"" + label + "\": " + ex);

            panel = UIComponents.emptyState(
                    "This screen could not be opened",
                    "An unexpected problem occurred while loading \""
                            + label + "\". "
                            + "The rest of the system is unaffected - please choose another menu item.");
        }

        contentArea.add(panel, BorderLayout.CENTER);
        contentArea.revalidate();
        contentArea.repaint();
    }
}