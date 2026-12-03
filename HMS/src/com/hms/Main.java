package com.hms;

import com.hms.gui.LoginFrame;
import com.hms.gui.theme.Theme;
import com.hms.service.InsuranceNetworkService;
import com.hms.service.UserService;
import com.hms.util.FileStorage;
import com.hms.util.UIHelper;

import javax.swing.SwingUtilities;

/**
 * Application entry point for the APU Medical Centre Hospital Management System.
 * <p>
 * Startup order matters and is deliberate:
 * <ol>
 *   <li>install the global exception handler, so that <em>nothing</em> that
 *       happens afterwards can terminate the application with a stack trace
 *       (assignment requirement: "the system must run continuously");</li>
 *   <li>apply the shared visual theme before the first window exists;</li>
 *   <li>make sure {@code data/} exists and contains the minimum a brand-new
 *       installation needs - one administrator account and the default list of
 *       insurance networks - so the system is usable from a completely empty
 *       folder;</li>
 *   <li>open the login window on the Swing event-dispatch thread.</li>
 * </ol>
 */
public class Main {

    public static void main(String[] args) {
        UIHelper.installGlobalHandler();

        // This is a desktop application: without a display there is nothing to show,
        // so say so plainly instead of dying with a stack trace the user cannot act on.
        if (java.awt.GraphicsEnvironment.isHeadless()) {
            System.err.println("APU Medical Centre HMS is a graphical application and needs a "
                    + "desktop display.");
            System.err.println("No display was detected. If you are connected over SSH, reconnect "
                    + "with X forwarding enabled, or run the program directly on the machine.");
            return;
        }

        Theme.apply();

        FileStorage.ensureDataDir();
        System.out.println("[HMS] Data folder: " + FileStorage.dataDirPath());
        new UserService().seedDefaultAdminIfEmpty();
        new InsuranceNetworkService().seedDefaultsIfEmpty();

        // Fills out the demonstration hospital the first time the program runs.
        // The expander is strictly additive and refuses to run a second time, so
        // existing accounts and records are never touched.
        try {
            com.hms.util.DemoDataExpander expander = new com.hms.util.DemoDataExpander();
            expander.expand();
            // Keeps the demonstration usable on any date it is opened.
            expander.refreshDemoDates();
        } catch (RuntimeException ex) {
            System.err.println("[HMS] Demo data could not be prepared: " + ex);
        }

        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}
