package com.hms.gui.base;

import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * A tiny builder that produces the same two-column "label : field" form layout
 * on every screen, so that the eight data-entry forms in the system line up
 * identically instead of each juggling its own {@link GridBagConstraints}.
 * <p>
 * OOP CONCEPT - ENCAPSULATION: all of the fiddly GridBagLayout state (the
 * running row counter, the insets, the fill and weight flags) is private here.
 * Calling code only ever says {@code form.row("Email:", emailField)}.
 */
public class FormBuilder {

    private final JPanel panel;
    private final GridBagConstraints c = new GridBagConstraints();
    private int row = 0;

    public FormBuilder() {
        panel = new JPanel(new GridBagLayout());
        panel.setBackground(Theme.CARD_WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(18, 20, 18, 20)));
        c.insets = new Insets(6, 6, 6, 6);
        c.anchor = GridBagConstraints.WEST;
    }

    /** Adds a full-width bold section heading. */
    public FormBuilder section(String title) {
        c.gridx = 0;
        c.gridy = row++;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        JLabel l = UIComponents.sectionTitle(title);
        l.setBorder(BorderFactory.createEmptyBorder(row == 1 ? 0 : 12, 0, 2, 0));
        panel.add(l, c);
        c.gridwidth = 1;
        return this;
    }

    /** Adds one "label : component" row. */
    public FormBuilder row(String label, JComponent field) {
        c.gridx = 0;
        c.gridy = row;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        panel.add(UIComponents.fieldLabel(label), c);

        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        panel.add(field, c);
        row++;
        return this;
    }

    /** Adds a read-only "label : value" row. */
    public FormBuilder readOnlyRow(String label, String value) {
        JLabel v = new JLabel(value == null || value.isEmpty() ? "-" : value);
        v.setFont(Theme.FONT_BASE);
        v.setForeground(Theme.TEXT_MUTED);
        return row(label, v);
    }

    /** Adds a component that spans both columns. */
    public FormBuilder fullWidth(JComponent field) {
        c.gridx = 0;
        c.gridy = row++;
        c.gridwidth = 2;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        panel.add(field, c);
        c.gridwidth = 1;
        return this;
    }

    /** Adds vertical breathing room. */
    public FormBuilder spacer(int height) {
        c.gridx = 0;
        c.gridy = row++;
        c.gridwidth = 2;
        panel.add(javax.swing.Box.createVerticalStrut(height), c);
        c.gridwidth = 1;
        return this;
    }

    /** Pushes everything above it to the top of the available space. */
    public FormBuilder glue() {
        c.gridx = 0;
        c.gridy = row++;
        c.gridwidth = 2;
        c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        panel.add(javax.swing.Box.createGlue(), c);
        c.weighty = 0;
        c.gridwidth = 1;
        return this;
    }

    /** @return the assembled form panel. */
    public JPanel build() {
        return panel;
    }

    /**
     * Wraps the form so it keeps its natural size instead of stretching to fill
     * the whole window, which looks wrong for a short form on a wide screen.
     */
    public JPanel buildCompact(int preferredWidth) {
        panel.setPreferredSize(new Dimension(preferredWidth, panel.getPreferredSize().height));
        JPanel holder = new JPanel(new java.awt.BorderLayout());
        holder.setOpaque(false);
        JPanel west = new JPanel(new java.awt.BorderLayout());
        west.setOpaque(false);
        west.add(panel, java.awt.BorderLayout.NORTH);
        holder.add(west, java.awt.BorderLayout.WEST);
        return holder;
    }
}
