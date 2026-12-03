package com.hms.gui.theme;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;
import java.awt.Font;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Accessibility mode: one switch that enlarges every font in the application
 * and darkens text for stronger contrast.
 * <p>
 * ENCAPSULATION: the scaling is applied through the Swing {@code UIManager}
 * defaults rather than by editing individual screens, so a screen written years
 * from now inherits the behaviour without knowing this class exists. The
 * original defaults are captured on first use so the mode can be switched off
 * again exactly.
 */
public final class Accessibility {

    /** How much larger fonts become when the mode is on. */
    private static final float SCALE = 1.35f;

    private static final Map<Object, Font> ORIGINAL_FONTS = new HashMap<>();
    private static boolean captured = false;
    private static boolean enabled = false;

    private Accessibility() { /* static utility - never instantiated */ }

    public static boolean isEnabled() { return enabled; }

    /** Remembers the look and feel's own fonts so they can be restored later. */
    private static void captureDefaults() {
        if (captured) return;
        Enumeration<Object> keys = UIManager.getDefaults().keys();
        while (keys.hasMoreElements()) {
            Object key = keys.nextElement();
            Object value = UIManager.get(key);
            if (value instanceof Font) ORIGINAL_FONTS.put(key, (Font) value);
        }
        captured = true;
    }

    /** Turns the mode on or off and repaints every open window. */
    public static void setEnabled(boolean on) {
        if (on == enabled) return;
        captureDefaults();
        enabled = on;

        for (Map.Entry<Object, Font> e : ORIGINAL_FONTS.entrySet()) {
            Font base = e.getValue();
            Font applied = on
                    ? base.deriveFont(Font.BOLD, Math.round(base.getSize2D() * SCALE))
                    : base;
            UIManager.put(e.getKey(), new FontUIResource(applied));
        }

        // Stronger foreground contrast while the mode is on.
        UIManager.put("Label.foreground", on ? java.awt.Color.BLACK : Theme.TEXT_DARK);
        UIManager.put("TextField.foreground", on ? java.awt.Color.BLACK : Theme.TEXT_DARK);
        UIManager.put("Table.foreground", on ? java.awt.Color.BLACK : Theme.TEXT_DARK);

        refreshOpenWindows();
    }

    public static void toggle() { setEnabled(!enabled); }

    /**
     * Re-applies the current defaults to every window that is already on screen.
     * A window that refuses to update must not stop the others, hence the guard.
     */
    private static void refreshOpenWindows() {
        List<Window> windows = new ArrayList<>();
        for (Window w : Window.getWindows()) if (w.isDisplayable()) windows.add(w);
        for (Window w : windows) {
            try {
                SwingUtilities.updateComponentTreeUI(w);
                w.validate();
                w.repaint();
            } catch (RuntimeException ex) {
                System.err.println("[HMS] Accessibility refresh skipped a window: "
                        + ex.getMessage());
            }
        }
    }

    /** Font scaled for the current mode, for components that size themselves. */
    public static Font scaled(Font base) {
        if (base == null) return null;
        return enabled
                ? base.deriveFont(Font.BOLD, Math.round(base.getSize2D() * SCALE))
                : base;
    }
}
