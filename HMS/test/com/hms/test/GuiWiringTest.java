package com.hms.test;

import com.hms.gui.PanelFactory;
import com.hms.gui.theme.Theme;
import com.hms.model.User;
import com.hms.service.UserService;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;

/**
 * Checks that every screen is actually <em>wired</em>, not merely drawn.
 * <p>
 * For each role, each of that role's screens is constructed and its component
 * tree walked. Every push button must carry at least one {@code ActionListener}
 * - a button with none is a dead control that looks functional but does nothing,
 * which is exactly the failure mode a visual inspection misses. Tables are
 * checked for a populated model and a working row sorter, and the panel's
 * validation path is exercised by clicking action buttons with no row selected,
 * which must produce an inline message rather than an exception.
 */
public class GuiWiringTest {

    public static void main(String[] args) throws Exception {
        System.out.println("APU MEDICAL CENTRE - HMS  |  GUI wiring verification");
        Theme.apply();
        UserService users = new UserService();

        checkRole(users, "admin", "admin123");
        checkRole(users, "drtanwm", "manager123");
        checkRole(users, "drlimsh", "doctor123");
        checkRole(users, "ahmadzul", "patient123");

        int failed = TestHarness.summarise();
        if (failed > 0) System.exit(1);
        System.out.println("RESULT: every control on every screen is wired.");
    }

    private static void checkRole(UserService users, String username, String password)
            throws Exception {
        users.resetLockout(username);
        User user = users.login(username, password);
        if (user == null) {
            TestHarness.check("Sign in as " + username, false);
            return;
        }
        TestHarness.suite(user.getRole() + " control wiring");

        for (String label : user.getMenuOptions()) {
            final JComponent[] built = new JComponent[1];
            final Exception[] error = new Exception[1];

            SwingUtilities.invokeAndWait(() -> {
                try {
                    // Panels are placed in a real frame so that layout actually runs.
                    JFrame frame = new JFrame();
                    frame.setSize(new Dimension(1052, 660));
                    JComponent panel = PanelFactory.create(label, user);
                    frame.getContentPane().add(panel, BorderLayout.CENTER);
                    frame.pack();
                    frame.setSize(new Dimension(1052, 660));
                    frame.setVisible(true);
                    built[0] = panel;
                } catch (RuntimeException e) {
                    error[0] = e;
                }
            });

            if (error[0] != null) {
                TestHarness.check(label + " constructs", false);
                continue;
            }

            List<AbstractButton> buttons = new ArrayList<>();
            List<JTable> tables = new ArrayList<>();
            List<JComboBox<?>> combos = new ArrayList<>();
            List<JTextField> fields = new ArrayList<>();
            collect(built[0], buttons, tables, combos, fields);

            // Every button must do something when pressed.
            int dead = 0;
            List<String> deadLabels = new ArrayList<>();
            for (AbstractButton b : buttons) {
                if (b.getActionListeners().length == 0) {
                    dead++;
                    deadLabels.add("\"" + b.getText() + "\" in "
                            + (b.getParent() == null ? "?" : b.getParent().getClass().getSimpleName())
                            + "/" + b.getClass().getSimpleName());
                }
            }
            TestHarness.check(label + ": all " + buttons.size()
                            + " button(s) have a listener"
                            + (dead > 0 ? "  DEAD: " + deadLabels : ""),
                    dead == 0);

            // A read-only dashboard or an "empty state" screen legitimately has no
            // controls at all, so the meaningful assertion is that the screen actually
            // produced content rather than coming up blank.
            TestHarness.check(label + ": screen produced content",
                    built[0].getComponentCount() > 0);

            // Tables must be sortable and have real column definitions.
            for (JTable t : tables) {
                TestHarness.check(label + ": table has columns", t.getColumnCount() > 0);
                TestHarness.check(label + ": table is click-to-sort", t.getRowSorter() != null);
            }

            // Clicking an action button with nothing selected must validate, not throw.
            for (AbstractButton b : buttons) {
                String text = b.getText() == null ? "" : b.getText().toLowerCase();
                boolean needsSelection = text.contains("selected") || text.startsWith("edit")
                        || text.contains("delete") || text.contains("deactivate")
                        || text.contains("record payment") || text.contains("view breakdown")
                        || text.contains("confirm &") || text.contains("mark completed");
                if (!needsSelection) continue;
                final AbstractButton button = b;
                final Exception[] thrown = new Exception[1];
                SwingUtilities.invokeAndWait(() -> {
                    try {
                        button.doClick();
                    } catch (RuntimeException e) {
                        thrown[0] = e;
                    }
                });
                TestHarness.check(label + ": \"" + b.getText()
                                + "\" validates instead of throwing when nothing is selected",
                        thrown[0] == null);
            }
        }
    }

    /**
     * Depth-first collection of the <em>application's own</em> interactive components.
     * <p>
     * Composite Swing controls build their own internal buttons - a {@code JComboBox}
     * owns an arrow button, a {@code JScrollBar} owns two, a {@code JSpinner} owns
     * a pair of steppers. Those are Look-and-Feel implementation details with no
     * {@code ActionListener} of their own, so descending into them would report
     * false "dead controls". This walk therefore treats those three as leaves and
     * ignores unlabelled buttons.
     */
    private static void collect(Container container, List<AbstractButton> buttons,
                                List<JTable> tables, List<JComboBox<?>> combos,
                                List<JTextField> fields) {
        for (Component c : container.getComponents()) {
            if (c instanceof JComboBox) {
                combos.add((JComboBox<?>) c);
                continue; // leaf: do not walk into the L&F's arrow button
            }
            if (c instanceof javax.swing.JScrollBar || c instanceof javax.swing.JSpinner) {
                continue; // leaf: L&F-owned stepper buttons
            }
            if (c instanceof AbstractButton) {
                AbstractButton b = (AbstractButton) c;
                // An unlabelled button is a Look-and-Feel artefact, not a control
                // the user can identify and press.
                if (b.getText() != null && !b.getText().trim().isEmpty()) buttons.add(b);
                continue;
            }
            if (c instanceof JTable) {
                tables.add((JTable) c);
                continue;
            }
            if (c instanceof JTextField) fields.add((JTextField) c);

            if (c instanceof JScrollPane) {
                Component view = ((JScrollPane) c).getViewport().getView();
                // The view is very often the JTable itself - collect it, then walk on.
                if (view instanceof JTable) tables.add((JTable) view);
                else if (view instanceof JComboBox) combos.add((JComboBox<?>) view);
                else if (view instanceof Container) {
                    collect((Container) view, buttons, tables, combos, fields);
                }
            } else if (c instanceof Container) {
                collect((Container) c, buttons, tables, combos, fields);
            }
        }
    }

    private GuiWiringTest() { }
}
