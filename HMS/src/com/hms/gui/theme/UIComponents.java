package com.hms.gui.theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * A small, dependency-free Swing widget factory shared by every screen, so that
 * cards, buttons, tables, form rows and status messages look and behave the same
 * everywhere instead of each panel inventing its own styling.
 * <p>
 * Uses {@code javax.swing} and {@code java.awt} only.
 */
public final class UIComponents {

    private UIComponents() { /* static factory - never instantiated */ }

    // ================= containers =================

    /** A white card with a hairline border - the base building block of a screen. */
    public static JPanel card() {
        JPanel p = new JPanel();
        p.setBackground(Theme.CARD_WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(Theme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));
        return p;
    }

    /** A card with a bold heading strip along the top. */
    public static JPanel titledCard(String title) {
        JPanel p = card();
        p.setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
        p.add(sectionTitle(title), BorderLayout.NORTH);
        return p;
    }

    /**
     * The standard page header: a large title on the left and an optional
     * subtitle underneath, used at the top of every screen.
     */
    public static JPanel pageHeader(String title, String subtitle) {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BorderLayout());
        text.add(pageTitle(title), BorderLayout.NORTH);
        if (subtitle != null && !subtitle.isEmpty()) {
            JLabel sub = new JLabel(subtitle);
            sub.setFont(Theme.FONT_SMALL);
            sub.setForeground(Theme.TEXT_MUTED);
            sub.setBorder(BorderFactory.createEmptyBorder(3, 1, 0, 0));
            text.add(sub, BorderLayout.CENTER);
        }
        header.add(text, BorderLayout.WEST);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, Theme.PAD - 4, 0));
        return header;
    }

    /**
     * A toolbar row that wraps onto a second line instead of clipping when the
     * window is narrow (see {@link WrapLayout}).
     */
    public static JPanel toolbar() {
        JPanel bar = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 6));
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        return bar;
    }

    /** A toolbar wrapped inside a white card, for busy screens. */
    public static JPanel toolbarCard() {
        JPanel outer = card();
        outer.setLayout(new BorderLayout());
        outer.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(Theme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        return outer;
    }

    // ================= text =================

    public static JLabel pageTitle(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.FONT_TITLE);
        l.setForeground(Theme.NAVY);
        return l;
    }

    public static JLabel sectionTitle(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.FONT_HEADER);
        l.setForeground(Theme.NAVY);
        return l;
    }

    public static JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.FONT_LABEL);
        l.setForeground(Theme.TEXT_DARK);
        return l;
    }

    public static JLabel mutedLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.FONT_SMALL);
        l.setForeground(Theme.TEXT_MUTED);
        return l;
    }

    /** A short explanatory note shown under a form or table. */
    public static JLabel hint(String text) {
        JLabel l = new JLabel("<html><body style='width:640px'>" + text + "</body></html>");
        l.setFont(Theme.FONT_SMALL);
        l.setForeground(Theme.TEXT_MUTED);
        l.setBorder(BorderFactory.createEmptyBorder(6, 2, 0, 2));
        return l;
    }

    // ================= inputs =================

    public static JTextField textField(int columns) {
        JTextField f = new JTextField(columns);
        styleInput(f);
        return f;
    }

    public static JPasswordField passwordField(int columns) {
        JPasswordField f = new JPasswordField(columns);
        styleInput(f);
        return f;
    }

    public static JTextArea textArea(int rows, int columns) {
        JTextArea a = new JTextArea(rows, columns);
        a.setFont(Theme.FONT_BASE);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        return a;
    }

    /** A text area already wrapped in a bordered scroll pane. */
    public static JScrollPane scrollableArea(JTextArea area) {
        JScrollPane sp = new JScrollPane(area);
        sp.setBorder(new LineBorder(Theme.BORDER, 1, true));
        return sp;
    }

    public static void styleInput(JComponent field) {
        field.setFont(Theme.FONT_BASE);
        field.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(Theme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)));
    }

    public static <T> JComboBox<T> comboBox(T[] items) {
        JComboBox<T> box = new JComboBox<>(items);
        box.setFont(Theme.FONT_BASE);
        box.setMaximumRowCount(12);
        return box;
    }

    // ================= buttons =================

    public static JButton primaryButton(String text) {
        return button(text, Theme.NAVY, Color.WHITE, null);
    }

    public static JButton accentButton(String text) {
        return button(text, Theme.MEDICAL_BLUE, Color.WHITE, null);
    }

    public static JButton successButton(String text) {
        return button(text, Theme.SUCCESS, Color.WHITE, null);
    }

    public static JButton secondaryButton(String text) {
        JButton b = button(text, Theme.CARD_WHITE, Theme.NAVY, Theme.NAVY);
        return b;
    }

    public static JButton dangerButton(String text) {
        return button(text, Theme.DANGER_BG, Theme.DANGER, Theme.DANGER);
    }

    private static JButton button(String text, Color bg, Color fg, Color borderColor) {
        JButton b = new JButton(text);
        b.setBackground(bg);
        b.setForeground(fg);
        b.setFont(Theme.FONT_LABEL);
        b.setFocusPainted(false);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setBorderPainted(borderColor != null);
        if (borderColor != null) {
            b.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(borderColor, 1, true),
                    BorderFactory.createEmptyBorder(6, 13, 6, 13)));
        } else {
            b.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        }
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    // ================= dashboard tiles =================

    /** A KPI tile: an icon, a big number and a caption. */
    public static JPanel statCard(String icon, String value, String label, Color accent) {
        JPanel p = card();
        p.setLayout(new BorderLayout(4, 2));

        JLabel iconLbl = new JLabel(icon);
        iconLbl.setFont(new Font("SansSerif", Font.PLAIN, 20));
        iconLbl.setForeground(Theme.TEXT_MUTED);

        JLabel valueLbl = new JLabel(value);
        valueLbl.setFont(Theme.FONT_STAT);
        valueLbl.setForeground(accent != null ? accent : Theme.NAVY);

        JLabel captionLbl = new JLabel(label);
        captionLbl.setFont(Theme.FONT_SMALL);
        captionLbl.setForeground(Theme.TEXT_MUTED);

        p.add(iconLbl, BorderLayout.NORTH);
        p.add(valueLbl, BorderLayout.CENTER);
        p.add(captionLbl, BorderLayout.SOUTH);
        p.setPreferredSize(new Dimension(170, 104));
        return p;
    }

    /** An evenly spaced row of KPI tiles. */
    public static JPanel statRow(List<JPanel> cards) {
        JPanel grid = new JPanel(new GridLayout(1, Math.max(1, cards.size()), Theme.GAP, Theme.GAP));
        grid.setOpaque(false);
        for (JPanel c : cards) grid.add(c);
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 118));
        return grid;
    }

    public static List<JPanel> cards(JPanel... items) {
        List<JPanel> list = new ArrayList<>();
        for (JPanel p : items) list.add(p);
        return list;
    }

    // ================= status =================

    /** A coloured pill used to render a status value inside a table or a form. */
    public static JLabel statusPill(String text, Color fg, Color bg) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setOpaque(true);
        l.setForeground(fg);
        l.setBackground(bg);
        l.setFont(Theme.FONT_SMALL_B);
        l.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
        return l;
    }

    /** Picks the right pill colours for a known status word. */
    public static Color[] colorsForStatus(String status) {
        String s = status == null ? "" : status.toLowerCase();
        if (s.contains("cancel") || s.contains("unpaid") || s.contains("inactive")
                || s.contains("critical") || s.contains("severe")) {
            return new Color[]{Theme.DANGER, Theme.DANGER_BG};
        }
        if (s.contains("pending") || s.contains("await") || s.contains("moderate")
                || s.contains("schedul")) {
            return new Color[]{Theme.WARNING, Theme.WARNING_BG};
        }
        if (s.contains("complete") || s.contains("paid") || s.contains("confirm")
                || s.contains("active") || s.contains("normal") || s.contains("true")) {
            return new Color[]{Theme.SUCCESS, Theme.SUCCESS_BG};
        }
        return new Color[]{Theme.INFO, Theme.INFO_BG};
    }

    // ================= tables =================

    /**
     * Applies the shared table styling: navy header, alternating rows,
     * click-to-sort columns and a status-aware cell renderer.
     */
    public static void styleTable(JTable table) {
        table.setRowHeight(28);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setSelectionBackground(Theme.LIGHT_BLUE);
        table.setSelectionForeground(Theme.TEXT_DARK);
        table.setGridColor(Theme.BORDER);
        table.setFont(Theme.FONT_BASE);
        table.setFillsViewportHeight(true);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);

        // Click any column heading to sort - useful on the long user/billing tables.
        TableModel model = table.getModel();
        if (model != null && model.getColumnCount() > 0) {
            table.setRowSorter(new TableRowSorter<>(model));
        }

        JTableHeader header = table.getTableHeader();
        header.setPreferredSize(new Dimension(header.getWidth(), 32));
        header.setReorderingAllowed(false);
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(
                        t, value, isSelected, hasFocus, row, column);
                l.setOpaque(true);
                l.setBackground(Theme.NAVY);
                l.setForeground(Color.WHITE);
                l.setFont(Theme.FONT_LABEL);
                l.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
                l.setHorizontalAlignment(SwingConstants.LEFT);
                return l;
            }
        });

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(
                        t, value, isSelected, hasFocus, row, column);
                if (!isSelected) {
                    c.setBackground(row % 2 == 0 ? Theme.CARD_WHITE : Theme.ROW_ALT);
                    c.setForeground(Theme.TEXT_DARK);
                }
                setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                return c;
            }
        });
    }

    /** Colours one column's text according to the status word it contains. */
    public static void colourStatusColumn(JTable table, int columnIndex) {
        if (columnIndex < 0 || columnIndex >= table.getColumnCount()) return;
        table.getColumnModel().getColumn(columnIndex).setCellRenderer(new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(
                        t, value, isSelected, hasFocus, row, column);
                l.setOpaque(true);
                l.setFont(Theme.FONT_SMALL_B);
                l.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                Color[] cols = colorsForStatus(String.valueOf(value));
                if (isSelected) {
                    l.setBackground(Theme.LIGHT_BLUE);
                    l.setForeground(cols[0]);
                } else {
                    l.setBackground(cols[1]);
                    l.setForeground(cols[0]);
                }
                return l;
            }
        });
    }

    /** Sorts a table by one column on first display. */
    public static void sortBy(JTable table, int columnIndex, boolean ascending) {
        RowSorter<? extends TableModel> sorter = table.getRowSorter();
        if (sorter == null || columnIndex >= table.getColumnCount()) return;
        List<RowSorter.SortKey> keys = new ArrayList<>();
        keys.add(new RowSorter.SortKey(columnIndex,
                ascending ? SortOrder.ASCENDING : SortOrder.DESCENDING));
        sorter.setSortKeys(keys);
    }

    /** Hides a helper column (such as a raw id) while keeping its data addressable. */
    public static void hideColumn(JTable table, int columnIndex) {
        if (columnIndex < 0 || columnIndex >= table.getColumnModel().getColumnCount()) return;
        table.getColumnModel().getColumn(columnIndex).setMinWidth(0);
        table.getColumnModel().getColumn(columnIndex).setMaxWidth(0);
        table.getColumnModel().getColumn(columnIndex).setWidth(0);
    }

    /**
     * Sets pixel widths for the leading columns.
     * <p>
     * If the requested widths add up to more than a typical content area, the
     * table stops redistributing space and scrolls horizontally instead. That is
     * what stops a wide ledger from squeezing a date column down to "2026-0..."
     * on a 1366x768 screen - a truncated value is worse than a scrollbar.
     */
    public static void setColumnWidths(JTable table, int... widths) {
        int total = 0;
        for (int w : widths) total += w;

        if (total > CONTENT_WIDTH || table.getColumnCount() > 8) {
            table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        }

        for (int i = 0; i < widths.length && i < table.getColumnModel().getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            // Never let a column be squeezed below the point where its content
            // becomes unreadable.
            table.getColumnModel().getColumn(i).setMinWidth(Math.min(widths[i], 58));
        }
    }

    /** Usable content width beside the 228px sidebar on a 1366x768 screen. */
    private static final int CONTENT_WIDTH = 1010;

    /** Wraps a table in a bordered scroll pane, ready to drop into a card. */
    public static JScrollPane scrollableTable(JTable table) {
        styleTable(table);
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(new LineBorder(Theme.BORDER, 1, true));
        sp.getViewport().setBackground(Theme.CARD_WHITE);
        return sp;
    }

    /** The friendly placeholder shown when a table or list has nothing in it. */
    public static JPanel emptyState(String headline, String detail) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Theme.CARD_WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(Theme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(36, 24, 36, 24)));

        JLabel title = new JLabel(headline, SwingConstants.CENTER);
        title.setFont(Theme.FONT_HEADER);
        title.setForeground(Theme.TEXT_DARK);

        JLabel body = new JLabel("<html><div style='text-align:center;width:420px;'>"
                + detail + "</div></html>", SwingConstants.CENTER);
        body.setFont(Theme.FONT_BASE);
        body.setForeground(Theme.TEXT_MUTED);
        body.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));

        JPanel inner = new JPanel();
        inner.setOpaque(false);
        inner.setLayout(new BorderLayout());
        inner.add(title, BorderLayout.NORTH);
        inner.add(body, BorderLayout.CENTER);
        p.add(inner, BorderLayout.CENTER);
        return p;
    }

    /** Standard outer padding used by every screen. */
    public static void pad(JComponent c) {
        c.setBorder(BorderFactory.createEmptyBorder(Theme.PAD, Theme.PAD + 4, Theme.PAD, Theme.PAD + 4));
    }

    /** Fixed-width spacer for toolbars. */
    public static Component gap(int width) {
        return Box.createHorizontalStrut(width);
    }
}
