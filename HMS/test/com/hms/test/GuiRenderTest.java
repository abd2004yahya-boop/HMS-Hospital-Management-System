package com.hms.test;

import com.hms.gui.LoginFrame;
import com.hms.gui.MainFrame;
import com.hms.gui.RegisterDialog;
import com.hms.gui.theme.Theme;
import com.hms.model.User;
import com.hms.service.UserService;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Renders every screen in the application on a real (virtual) display and writes
 * each one to a PNG.
 * <p>
 * This is the strongest verification available without a human watching: it
 * proves that every panel actually constructs, lays out and paints under a real
 * AWT toolkit with the real data files - which a purely headless service-layer
 * test cannot show. Any exception thrown while building or painting a screen is
 * reported as a failure rather than being swallowed.
 * <pre>
 *   xvfb-run -a java -cp out:test-out com.hms.test.GuiRenderTest screenshots/
 * </pre>
 */
public class GuiRenderTest {

    private static File outputDir;
    private static int shotCount = 0;

    public static void main(String[] args) throws Exception {
        outputDir = new File(args.length > 0 ? args[0] : "screenshots");
        if (!outputDir.exists() && !outputDir.mkdirs()) {
            System.err.println("Could not create " + outputDir);
        }

        System.out.println("APU MEDICAL CENTRE - HMS  |  GUI render verification");
        System.out.println("Display: " + System.getenv("DISPLAY")
                + "   Headless: " + java.awt.GraphicsEnvironment.isHeadless());

        Theme.apply();
        TestHarness.suite("Login and registration screens");
        renderLoginScreens();

        UserService users = new UserService();
        renderRoleScreens(users, "admin", "admin123", "admin");
        renderRoleScreens(users, "drtanwm", "manager123", "manager");
        renderRoleScreens(users, "drlimsh", "doctor123", "doctor");
        renderRoleScreens(users, "ahmadzul", "patient123", "patient");

        int failed = TestHarness.summarise();
        System.out.println("Wrote " + shotCount + " screenshot(s) to " + outputDir.getAbsolutePath());
        if (failed > 0) System.exit(1);
    }

    // ---------------- login / register ----------------

    private static void renderLoginScreens() throws Exception {
        final LoginFrame[] holder = new LoginFrame[1];
        onEdt(() -> {
            holder[0] = new LoginFrame();
            holder[0].setVisible(true);
        });
        settle();
        TestHarness.check("LoginFrame builds and paints", capture(holder[0], "01-login"));

        final RegisterDialog[] dialog = new RegisterDialog[1];
        onEdt(() -> {
            dialog[0] = new RegisterDialog(holder[0]);
            dialog[0].setModal(false);
            dialog[0].setVisible(true);
        });
        settle();
        TestHarness.check("RegisterDialog builds and paints", capture(dialog[0], "02-register-patient"));

        onEdt(() -> {
            dialog[0].dispose();
            holder[0].dispose();
        });
    }

    // ---------------- one role, every screen ----------------

    private static void renderRoleScreens(UserService users, String username,
                                          String password, String slug) throws Exception {
        users.resetLockout(username);
        User user = users.login(username, password);
        if (user == null) {
            TestHarness.check("Sign in as " + username + " for GUI rendering", false);
            return;
        }
        TestHarness.suite(user.getRole() + " screens (" + user.getFullName() + ")");
        TestHarness.check("Signed in as " + username, true);

        final MainFrame[] frame = new MainFrame[1];
        onEdt(() -> {
            frame[0] = new MainFrame(user);
            frame[0].setSize(new Dimension(1280, 740));
            frame[0].setVisible(true);
        });
        settle();

        List<JButton> nav = new ArrayList<>();
        onEdt(() -> collectNavButtons(frame[0].getContentPane(), nav));

        String[] menu = user.getMenuOptions();
        TestHarness.assertEquals("Sidebar shows every menu item this role declares",
                menu.length, nav.size());

        for (int i = 0; i < nav.size(); i++) {
            final int index = i;
            final String label = menu.length > i ? menu[i] : ("item" + i);
            boolean ok = true;
            try {
                onEdt(() -> nav.get(index).doClick());
                settle();
                ok = capture(frame[0], String.format("%s-%02d-%s", slug, i + 3, slugify(label)));
            } catch (Exception e) {
                ok = false;
                System.err.println("  !! " + label + " -> " + e);
            }
            TestHarness.check("\"" + label + "\" opens, lays out and paints", ok);
        }

        onEdt(() -> frame[0].dispose());
        settle();
    }

    /** Depth-first walk of the sidebar collecting its navigation buttons. */
    private static void collectNavButtons(Container container, List<JButton> found) {
        for (Component c : container.getComponents()) {
            if (c instanceof JButton) {
                JButton b = (JButton) c;
                // The sidebar's nav buttons are the navy ones; skip the sign-out button.
                if (Theme.NAVY.equals(b.getBackground())
                        || Theme.MEDICAL_BLUE.equals(b.getBackground())) {
                    found.add(b);
                }
            }
            if (c instanceof Container) collectNavButtons((Container) c, found);
        }
    }

    // ---------------- capture ----------------

    /** Paints a window into an image and writes it out. @return false if it threw. */
    private static boolean capture(java.awt.Window window, String name) {
        try {
            final BufferedImage[] image = new BufferedImage[1];
            onEdt(() -> {
                int w = Math.max(1, window.getWidth());
                int h = Math.max(1, window.getHeight());
                BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                java.awt.Graphics2D g = img.createGraphics();
                if (window instanceof JFrame) {
                    ((JComponent) ((JFrame) window).getContentPane()).paint(g);
                } else if (window instanceof javax.swing.JDialog) {
                    ((JComponent) ((javax.swing.JDialog) window).getContentPane()).paint(g);
                } else {
                    window.paint(g);
                }
                g.dispose();
                image[0] = img;
            });
            if (image[0] == null) return false;
            File out = new File(outputDir, name + ".png");
            ImageIO.write(image[0], "png", out);
            shotCount++;
            return true;
        } catch (Exception e) {
            System.err.println("  !! capture " + name + " -> " + e);
            return false;
        }
    }

    // ---------------- helpers ----------------

    /** Runs work on the event-dispatch thread and rethrows anything it throws. */
    private static void onEdt(Runnable work) throws Exception {
        final Exception[] thrown = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                work.run();
            } catch (RuntimeException e) {
                thrown[0] = e;
            }
        });
        if (thrown[0] != null) throw thrown[0];
    }

    /** Lets pending layout and paint work finish before a capture. */
    private static void settle() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
        Thread.sleep(120);
        SwingUtilities.invokeAndWait(() -> { });
    }

    private static String slugify(String label) {
        return label.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    private GuiRenderTest() { }
}
