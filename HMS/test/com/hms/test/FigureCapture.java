package com.hms.test;

import com.hms.gui.MainFrame;
import com.hms.gui.theme.Theme;
import com.hms.model.User;
import com.hms.service.UserService;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Captures the handful of report figures that need the interface put into a
 * particular state first - a filter applied, a row selected, a dialog open.
 * <p>
 * {@link GuiRoleWalkthrough} captures each screen as it first opens, which is
 * right for most figures but cannot show the Add User dialog or a queue filtered
 * to one role. This tool drives those states through the real controls: it finds
 * the actual combo box and presses the actual button, so the figure is still the
 * running application rather than a mock-up.
 * <p>
 * Non-destructive: every dialog it opens is cancelled, never confirmed.
 */
public final class FigureCapture {

    private FigureCapture() { /* utility */ }

    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "docs/figures-rbac");
        if (!out.exists() && !out.mkdirs()) {
            System.err.println("Could not create " + out);
            System.exit(1);
        }
        SwingUtilities.invokeAndWait(Theme::apply);
        UserService users = new UserService();

        manageUsersFilteredToAdminStaff(users, out);
        addUserDialogShowingJobProfile(users, out);
        pharmacyDispensingConfirmation(users, out);

        int failed = TestHarness.summarise();
        System.exit(failed > 0 ? 1 : 0);
    }

    // ------------------------------------------------------------------

    /** Manage Users with the role filter set to Admin Staff, so profiles show. */
    @SuppressWarnings("rawtypes")
    private static void manageUsersFilteredToAdminStaff(UserService users, File out)
            throws Exception {
        TestHarness.suite("Figure: Manage Users filtered to Admin Staff");
        User admin = users.login("admin", "admin123");
        TestHarness.check("the administrator signs in", admin != null);
        if (admin == null) return;

        MainFrame frame = open(admin);
        clickNav(frame, "Manage Users");

        List<JComboBox> combos = find(frame, JComboBox.class);
        boolean set = false;
        for (JComboBox c : combos) {
            for (int i = 0; i < c.getItemCount(); i++) {
                if ("AdminStaff".equals(String.valueOf(c.getItemAt(i)))) {
                    final JComboBox box = c;
                    final int index = i;
                    SwingUtilities.invokeAndWait(() -> box.setSelectedIndex(index));
                    set = true;
                    break;
                }
            }
            if (set) break;
        }
        TestHarness.check("the role filter was set to Admin Staff", set);
        settle();
        write(frame, new File(out, "fig-manage-users-adminstaff.png"));
        close(frame);
    }

    /** The Add User dialog, showing the Job profile field. */
    private static void addUserDialogShowingJobProfile(UserService users, File out)
            throws Exception {
        TestHarness.suite("Figure: Add User dialog with the Job profile field");
        User admin = users.login("admin", "admin123");
        if (admin == null) return;

        MainFrame frame = open(admin);
        clickNav(frame, "Manage Users");

        AbstractButton add = button(frame, "Add user");
        TestHarness.check("the Add user button was found", add != null);
        if (add == null) { close(frame); return; }

        // Modal: the dialog runs its own event pump, so later invokeAndWait
        // calls are still serviced while it is open.
        SwingUtilities.invokeLater(add::doClick);
        Thread.sleep(700);

        JDialog dialog = visibleDialog();
        TestHarness.check("the dialog opened", dialog != null);
        if (dialog == null) { close(frame); return; }

        scrollToTop(dialog);
        boolean hasProfile = !find(dialog, JComboBox.class).isEmpty();
        TestHarness.check("the dialog carries the job profile selector", hasProfile);

        write(dialog, new File(out, "fig-add-user-job-profile.png"));
        SwingUtilities.invokeAndWait(dialog::dispose);
        Thread.sleep(200);
        close(frame);
    }

    /** The pharmacy's dispensing confirmation, restating the prescription. */
    private static void pharmacyDispensingConfirmation(UserService users, File out)
            throws Exception {
        TestHarness.suite("Figure: Pharmacy dispensing confirmation");
        User pharmacy = users.login("pharmacy1", "pharmacy1123");
        TestHarness.check("the pharmacy account signs in", pharmacy != null);
        if (pharmacy == null) return;

        MainFrame frame = open(pharmacy);
        clickNav(frame, "Prescription Queue");

        List<JTable> tables = find(frame, JTable.class);
        TestHarness.check("the queue table was found", !tables.isEmpty());
        if (tables.isEmpty()) { close(frame); return; }

        final JTable table = tables.get(0);
        TestHarness.check("the queue has at least one prescription", table.getRowCount() > 0);
        if (table.getRowCount() == 0) { close(frame); return; }
        SwingUtilities.invokeAndWait(() -> table.setRowSelectionInterval(0, 0));

        AbstractButton dispense = button(frame, "Mark dispensed");
        TestHarness.check("the Mark dispensed button was found", dispense != null);
        if (dispense == null) { close(frame); return; }

        SwingUtilities.invokeLater(dispense::doClick);
        Thread.sleep(700);

        JDialog dialog = visibleDialog();
        TestHarness.check("the confirmation opened", dialog != null);
        if (dialog != null) {
            write(dialog, new File(out, "fig-pharmacy-dispense-confirm.png"));
            // Cancelled, never confirmed - this tool changes no records.
            SwingUtilities.invokeAndWait(dialog::dispose);
            Thread.sleep(200);
        }
        close(frame);
    }

    // ------------------------------------------------------------------
    // plumbing
    // ------------------------------------------------------------------

    private static MainFrame open(User user) throws Exception {
        AtomicReference<MainFrame> ref = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            MainFrame f = new MainFrame(user);
            f.setSize(1280, 740);
            f.setVisible(true);
            ref.set(f);
        });
        settle();
        return ref.get();
    }

    private static void close(MainFrame frame) throws Exception {
        SwingUtilities.invokeAndWait(frame::dispose);
    }

    private static void clickNav(MainFrame frame, String label) throws Exception {
        for (AbstractButton b : find(frame, AbstractButton.class)) {
            String text = b.getText();
            if (text != null && text.contains(label)) {
                SwingUtilities.invokeAndWait(b::doClick);
                settle();
                return;
            }
        }
        TestHarness.check("navigation entry \"" + label + "\" was found", false);
    }

    private static AbstractButton button(Container root, String text) {
        for (AbstractButton b : find(root, AbstractButton.class)) {
            if (text.equalsIgnoreCase(String.valueOf(b.getText()).trim())) return b;
        }
        return null;
    }

    private static <T> List<T> find(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        collect(root, type, found);
        return found;
    }

    private static <T> void collect(Container root, Class<T> type, List<T> into) {
        for (Component c : root.getComponents()) {
            if (type.isInstance(c)) into.add(type.cast(c));
            if (c instanceof Container) collect((Container) c, type, into);
        }
    }

    /**
     * Puts every scroll pane in a window back to its top-left corner.
     * A dialog that opens with the focus on a field further down is captured
     * already scrolled, which hides the rows the figure is meant to show.
     */
    private static void scrollToTop(Container root) throws Exception {
        List<javax.swing.JScrollPane> panes = find(root, javax.swing.JScrollPane.class);
        SwingUtilities.invokeAndWait(() -> {
            for (javax.swing.JScrollPane sp : panes) {
                sp.getViewport().setViewPosition(new java.awt.Point(0, 0));
            }
        });
        Thread.sleep(150);
    }

    private static JDialog visibleDialog() {
        for (Window w : Window.getWindows()) {
            if (w instanceof JDialog && w.isVisible()) return (JDialog) w;
        }
        return null;
    }

    private static void write(Window window, File file) throws Exception {
        AtomicReference<BufferedImage> ref = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage image = new BufferedImage(Math.max(1, window.getWidth()),
                    Math.max(1, window.getHeight()), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            window.paint(g);
            g.dispose();
            ref.set(image);
        });
        ImageIO.write(ref.get(), "png", file);
        System.out.println("  wrote " + file.getName() + "  "
                + ref.get().getWidth() + "x" + ref.get().getHeight());
    }

    private static void settle() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
        Thread.sleep(150);
        SwingUtilities.invokeAndWait(() -> { });
    }
}
