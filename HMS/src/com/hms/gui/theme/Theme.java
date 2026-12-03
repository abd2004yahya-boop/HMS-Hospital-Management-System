package com.hms.gui.theme;

import javax.swing.BorderFactory;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;
import java.awt.Color;
import java.awt.Font;

/**
 * The single source of truth for the application's visual identity - colours,
 * fonts and spacing constants - so that all twenty screens stay consistent.
 * <p>
 * Everything here uses only {@code java.awt} and {@code javax.swing}. The Nimbus
 * Look &amp; Feel referenced below ships inside the JDK itself; no external UI
 * library, theme JAR or build dependency is used anywhere in this project, as
 * required by the brief.
 */
public final class Theme {

    private Theme() { /* constants only - never instantiated */ }

    // ---------------- palette: calm, clinical, high contrast ----------------

    public static final Color NAVY         = new Color(0x14395C);
    public static final Color NAVY_DARK    = new Color(0x0E2A44);
    public static final Color NAVY_LIGHT   = new Color(0x1E4F7A);
    public static final Color MEDICAL_BLUE = new Color(0x2E7DB8);
    public static final Color TEAL         = new Color(0x14867E);
    public static final Color LIGHT_BLUE   = new Color(0xE7F1F9);
    public static final Color BACKGROUND   = new Color(0xF2F5F8);
    public static final Color CARD_WHITE   = Color.WHITE;
    public static final Color ROW_ALT      = new Color(0xF7FAFC);
    public static final Color BORDER       = new Color(0xD9E1E8);
    public static final Color TEXT_DARK    = new Color(0x1C2A38);
    public static final Color TEXT_MUTED   = new Color(0x6A7885);
    public static final Color SIDEBAR_TEXT = new Color(0xC3D3E2);

    public static final Color SUCCESS      = new Color(0x1E7A44);
    public static final Color SUCCESS_BG   = new Color(0xE6F4EA);
    public static final Color WARNING      = new Color(0xA96A05);
    public static final Color WARNING_BG   = new Color(0xFCF2E0);
    public static final Color DANGER       = new Color(0xA82820);
    public static final Color DANGER_BG    = new Color(0xFAE9E8);
    public static final Color INFO         = new Color(0x2E7DB8);
    public static final Color INFO_BG      = new Color(0xE7F1F9);

    // ---------------- typography ----------------

    private static final String FAMILY = "SansSerif";

    public static final Font FONT_BASE    = new Font(FAMILY, Font.PLAIN, 13);
    public static final Font FONT_LABEL   = new Font(FAMILY, Font.BOLD, 13);
    public static final Font FONT_SMALL   = new Font(FAMILY, Font.PLAIN, 11);
    public static final Font FONT_SMALL_B = new Font(FAMILY, Font.BOLD, 11);
    public static final Font FONT_HEADER  = new Font(FAMILY, Font.BOLD, 15);
    public static final Font FONT_TITLE   = new Font(FAMILY, Font.BOLD, 20);
    public static final Font FONT_STAT    = new Font(FAMILY, Font.BOLD, 25);
    public static final Font FONT_MONO    = new Font(Font.MONOSPACED, Font.PLAIN, 12);

    // ---------------- spacing ----------------

    public static final int PAD = 16;
    public static final int GAP = 10;

    private static boolean applied = false;

    /**
     * Applies the look and feel plus every global default.
     * Must be called once before the first window is created.
     */
    public static void apply() {
        if (applied) return;
        applied = true;

        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Throwable ignored) {
            // Deliberately Throwable, not Exception: a machine with no graphical
            // display raises java.awt.AWTError (an Error, not an Exception) from
            // deep inside the toolkit. Catching only Exception would let that
            // escape and kill the application before the first window is drawn.
            // Falling through leaves the platform default Look & Feel in place.
        }

        // Nimbus semantic keys - these recolour every built-in component at once.
        UIManager.put("nimbusBase", NAVY);
        UIManager.put("nimbusBlueGrey", new Color(0xCAD6E0));
        UIManager.put("control", BACKGROUND);
        UIManager.put("nimbusLightBackground", CARD_WHITE);
        UIManager.put("text", TEXT_DARK);
        UIManager.put("nimbusSelectionBackground", MEDICAL_BLUE);
        UIManager.put("nimbusSelectedText", Color.WHITE);
        UIManager.put("nimbusFocus", MEDICAL_BLUE);
        UIManager.put("nimbusOrange", MEDICAL_BLUE);
        UIManager.put("nimbusInfoBlue", MEDICAL_BLUE);
        UIManager.put("info", CARD_WHITE);

        UIManager.put("defaultFont", new FontUIResource(FONT_BASE));

        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("Button.font", FONT_LABEL);
        UIManager.put("Label.font", FONT_BASE);
        UIManager.put("TextField.font", FONT_BASE);
        UIManager.put("PasswordField.font", FONT_BASE);
        UIManager.put("TextArea.font", FONT_BASE);
        UIManager.put("ComboBox.font", FONT_BASE);
        UIManager.put("List.font", FONT_BASE);
        UIManager.put("Table.font", FONT_BASE);
        UIManager.put("Table.rowHeight", 28);
        UIManager.put("Table.gridColor", BORDER);
        UIManager.put("Table.selectionBackground", LIGHT_BLUE);
        UIManager.put("Table.selectionForeground", TEXT_DARK);
        UIManager.put("TableHeader.font", FONT_LABEL);
        UIManager.put("TableHeader.background", NAVY);
        UIManager.put("TableHeader.foreground", Color.WHITE);
        UIManager.put("TableHeader.cellBorder", BorderFactory.createEmptyBorder(6, 8, 6, 8));
        UIManager.put("TabbedPane.font", FONT_LABEL);
        UIManager.put("TabbedPane.contentOpaque", Boolean.FALSE);
        UIManager.put("OptionPane.messageFont", FONT_BASE);
        UIManager.put("OptionPane.buttonFont", FONT_LABEL);
        UIManager.put("ToolTip.font", FONT_SMALL);
    }
}
