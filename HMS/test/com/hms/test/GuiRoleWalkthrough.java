package com.hms.test;

import com.hms.gui.MainFrame;
import com.hms.gui.PanelFactory;
import com.hms.gui.theme.Theme;
import com.hms.model.User;
import com.hms.security.AccessControl;
import com.hms.service.UserService;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Signs in as one representative account for every role and job profile, opens
 * every screen that account is entitled to, and writes a PNG of each one.
 * <p>
 * This is both the end-to-end regression test - a screen that throws on
 * construction is reported as a failure rather than quietly producing a blank
 * figure - and the source of the report's Program Output figures, which is why
 * the two can never disagree: the picture in the document is the screen the code
 * actually renders.
 * <p>
 * It is non-destructive. Every screen is opened read-only; no button inside a
 * panel is pressed and no dialog is confirmed.
 * <p>
 * Usage: {@code java -cp bin com.hms.test.GuiRoleWalkthrough <output-directory>}
 */
public final class GuiRoleWalkthrough {

    private GuiRoleWalkthrough() { /* utility */ }

    /** username, password, short slug used in the figure filenames. */
    private static final String[][] ACCOUNTS = {
            {"admin",      "admin123",      "sysadmin"},
            {"yaya",       "yaya123",       "manager"},
            {"fady",       "fady123",       "doctor"},
            {"reception1", "reception1123", "reception"},
            {"accounts1",  "accounts1123",  "accounting"},
            {"billing1",   "billing1123",   "billing"},
            {"pharmacy1",  "pharmacy1123",  "pharmacy"},
            {"labtech1",   "labtech1123",   "laboratory"},
            {"radtech1",   "radtech1123",   "radiology"},
            {"wardstaff1", "wardstaff1123", "wardsupport"},
            {"security1",  "security1123",  "security"},
            {"maint1",     "maint1123",     "maintenance"},
            {"cleaner1",   "cleaner1123",   "housekeeping"},
            {"support1",   "support1123",   "generalsupport"},
    };

    /** Screens each profile must be refused, captured as evidence. */
    private static final String[][] DENIALS = {
            {"reception1", "reception1123", "reception", "Billing"},
            {"pharmacy1",  "pharmacy1123",  "pharmacy",  "Log Assessment"},
            {"cleaner1",   "cleaner1123",   "housekeeping", "Medical History"},
            {"billing1",   "billing1123",   "billing",   "Prescription Queue"},
            {"security1",  "security1123",  "security",  "Emergency Cases"},
            {"labtech1",   "labtech1123",   "laboratory", "Imaging Requests"},
            {"maint1",     "maint1123",     "maintenance", "Manage Users"},
            {"support1",   "support1123",   "generalsupport", "Financial Overview"},
    };

    private static final List<String> MANIFEST = new ArrayList<>();
    private static int captured = 0;

    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "docs/figures-rbac");
        if (!out.exists() && !out.mkdirs()) {
            System.err.println("Could not create " + out);
            System.exit(1);
        }

        SwingUtilities.invokeAndWait(Theme::apply);

        // An optional second argument captures the same walkthrough in another
        // language, which is how the report's multilingual figures are produced
        // from the running application rather than mocked up.
        if (args.length > 1) {
            com.hms.i18n.Messages.setLanguage(
                    com.hms.i18n.Messages.Language.fromCode(args[1]));
            System.out.println("Language: "
                    + com.hms.i18n.Messages.getLanguage().getLabel());
        }

        UserService users = new UserService();

        for (String[] account : ACCOUNTS) {
            walkRole(users, account, out);
        }
        for (String[] denial : DENIALS) {
            captureDenial(users, denial, out);
        }

        try (PrintWriter w = new PrintWriter(new File(out, "manifest-rbac.tsv"),
                StandardCharsets.UTF_8.name())) {
            for (String line : MANIFEST) w.println(line);
        }

        int failed = TestHarness.summarise();
        System.out.println("Captured " + captured + " figures into " + out.getAbsolutePath());
        System.exit(failed > 0 ? 1 : 0);
    }

    // ------------------------------------------------------------------

    private static void walkRole(UserService users, String[] account, File out)
            throws Exception {
        String username = account[0];
        String slug = account[2];

        User user = users.login(username, account[1]);
        TestHarness.suite("Walkthrough: " + username);
        TestHarness.check("\"" + username + "\" signs in", user != null);
        if (user == null) return;

        TestHarness.check("\"" + username + "\" is a "
                + AccessControl.roleTitleOf(user), true);

        final AtomicReference<MainFrame> ref = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            MainFrame f = new MainFrame(user);
            f.setSize(1280, 740);
            f.setVisible(true);
            ref.set(f);
        });
        MainFrame frame = ref.get();
        settle();

        List<JButton> nav = navButtons(frame);
        String[] menu = user.getMenuOptions();
        TestHarness.assertEquals("the sidebar shows every permitted screen and no more",
                menu.length, nav.size());

        for (int i = 0; i < nav.size(); i++) {
            final int index = i;
            final String label = menu[i];
            try {
                SwingUtilities.invokeAndWait(() -> nav.get(index).doClick());
                settle();
                String file = String.format("rbac-%s-%s%02d-%s.png", slug, langTag(),
                        i + 1, fileSafe(label));
                write(frame, new File(out, file));
                MANIFEST.add(file + "\t" + slug + "\t" + label + "\t"
                        + AccessControl.domainOf(label).getLabel());
                TestHarness.check("opens \"" + label + "\"", true);
            } catch (Exception | Error ex) {
                TestHarness.check("opens \"" + label + "\"  (threw "
                        + ex.getClass().getSimpleName() + ": " + ex.getMessage() + ")", false);
            }
        }

        SwingUtilities.invokeAndWait(frame::dispose);
    }

    /**
     * Builds the refusal screen an account actually sees when it asks for a
     * screen outside its job, and captures it.
     */
    private static void captureDenial(UserService users, String[] denial, File out)
            throws Exception {
        String username = denial[0];
        String slug = denial[2];
        String label = denial[3];

        User user = users.login(username, denial[1]);
        TestHarness.suite("Refusal: " + username + " -> " + label);
        if (user == null) {
            TestHarness.check("\"" + username + "\" signs in", false);
            return;
        }

        TestHarness.check("\"" + label + "\" is outside this account's permissions",
                !AccessControl.canOpen(user, label));

        final AtomicReference<JFrame> ref = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            // The same call the sidebar makes. The factory refuses it.
            JComponent panel = PanelFactory.create(label, user);
            JFrame f = new JFrame("Access refused - " + username);
            JPanel wrap = new JPanel(new BorderLayout());
            wrap.setBackground(Theme.BACKGROUND);
            wrap.setBorder(javax.swing.BorderFactory.createEmptyBorder(24, 24, 24, 24));
            wrap.add(panel, BorderLayout.CENTER);
            f.setContentPane(wrap);
            f.setSize(940, 420);
            f.setVisible(true);
            ref.set(f);
        });
        settle();

        JFrame f = ref.get();
        String file = "rbac-denied-" + slug + "-" + langTag() + fileSafe(label) + ".png";
        write(f, new File(out, file));
        MANIFEST.add(file + "\t" + slug + "\tACCESS DENIED: " + label + "\t"
                + AccessControl.domainOf(label).getLabel());
        TestHarness.check("the refusal screen renders without throwing", true);

        SwingUtilities.invokeAndWait(f::dispose);
    }

    // ------------------------------------------------------------------

    /** The sidebar navigation buttons, in the order they appear. */
    private static List<JButton> navButtons(MainFrame frame) {
        List<JButton> found = new ArrayList<>();
        JScrollPane navScroll = firstScrollPane(frame.getContentPane());
        if (navScroll == null) return found;
        Component view = navScroll.getViewport().getView();
        if (view instanceof Container) {
            for (Component c : ((Container) view).getComponents()) {
                if (c instanceof JButton) found.add((JButton) c);
            }
        }
        return found;
    }

    private static JScrollPane firstScrollPane(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof JScrollPane) return (JScrollPane) c;
            if (c instanceof Container) {
                JScrollPane nested = firstScrollPane((Container) c);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private static void write(JFrame frame, File file) throws Exception {
        final AtomicReference<BufferedImage> img = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage image = new BufferedImage(Math.max(1, frame.getWidth()),
                    Math.max(1, frame.getHeight()), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            frame.paint(g);
            g.dispose();
            img.set(image);
        });
        ImageIO.write(img.get(), "png", file);
        captured++;
    }

    /** Lets the event queue drain and any lazy layout finish before painting. */
    private static void settle() throws Exception {
        SwingUtilities.invokeAndWait(() -> { /* flush */ });
        Thread.sleep(120);
        SwingUtilities.invokeAndWait(() -> { /* flush again after layout */ });
    }

    /** Empty for English, so the English figure names are unchanged. */
    private static String langTag() {
        com.hms.i18n.Messages.Language l = com.hms.i18n.Messages.getLanguage();
        return l == com.hms.i18n.Messages.Language.ENGLISH ? "" : l.getCode() + "-";
    }

    private static String fileSafe(String label) {
        return label.toLowerCase(java.util.Locale.ROOT)
                .replace("&", "and")
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }
}
