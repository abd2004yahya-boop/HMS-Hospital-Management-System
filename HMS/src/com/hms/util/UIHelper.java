package com.hms.util;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Component;

/**
 * One place for every message the user sees, so that error handling looks and
 * behaves identically on all nineteen screens.
 * <p>
 * This class is also what makes the assignment's "the system must run
 * continuously" requirement true in practice: {@link #installGlobalHandler()}
 * traps any exception that escapes a button listener and turns it into a polite
 * dialog instead of a stack trace on the console and a dead window.
 */
public final class UIHelper {

    private UIHelper() { /* static utility - never instantiated */ }

    /**
     * Registers a catch-all handler for both ordinary threads and the Swing
     * event-dispatch thread. Called once from {@code Main}.
     */
    public static void installGlobalHandler() {
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> report(throwable));
        // Swing routes EDT exceptions through the class named by this property.
        System.setProperty("sun.awt.exception.handler", EdtExceptionHandler.class.getName());
    }

    /** Public so the JVM can instantiate it reflectively; not used directly. */
    public static class EdtExceptionHandler {
        public void handle(Throwable t) { report(t); }
    }

    private static void report(Throwable t) {
        System.err.println("[HMS] Unexpected error: " + describe(t));
        try {
            // If the failure was the graphics system itself, trying to open a dialog
            // about it would fail again - so report to the console only.
            if (java.awt.GraphicsEnvironment.isHeadless() || t instanceof java.awt.AWTError) {
                return;
            }
            SwingUtilities.invokeLater(() -> {
                try {
                    JOptionPane.showMessageDialog(null,
                            "Something went wrong while completing that action, but the system is\n"
                                    + "still running. Please try again.\n\nDetails: " + describe(t),
                            "Unexpected Error", JOptionPane.ERROR_MESSAGE);
                } catch (Throwable ignored) {
                    // Never let the error reporter become a second source of errors.
                }
            });
        } catch (Throwable ignored) {
            // As above: reporting must never throw.
        }
    }

    private static String describe(Throwable t) {
        String msg = t.getMessage();
        return t.getClass().getSimpleName() + (msg == null ? "" : " - " + msg);
    }

    // ---------- standard dialogs ----------

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "APU Medical Centre", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void warn(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Please Check", JOptionPane.WARNING_MESSAGE);
    }

    public static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Action Not Completed", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Confirmation prompt required before every destructive action
     * (delete, cancel, deactivate).
     *
     * @return {@code true} only when the user explicitly chose Yes
     */
    public static boolean confirm(Component parent, String title, String message) {
        int choice = JOptionPane.showConfirmDialog(parent, message, title,
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        return choice == JOptionPane.YES_OPTION;
    }
}
