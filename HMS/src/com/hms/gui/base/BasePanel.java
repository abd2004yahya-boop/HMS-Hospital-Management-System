package com.hms.gui.base;

import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;

/**
 * OOP CONCEPT - ABSTRACTION and INHERITANCE across the whole user interface.
 * <p>
 * Every one of the twenty screens in this application extends {@code BasePanel}.
 * It owns the parts that must never differ between screens - the page padding,
 * the background colour, the title/subtitle header block and the single inline
 * status line at the foot - so an individual screen only ever writes its own
 * content.
 * <p>
 * The class is {@code abstract} because a bare {@code BasePanel} is not a usable
 * screen: {@link #getPageTitle()} and {@link #getPageSubtitle()} have no sensible
 * default, so each subclass is forced to describe itself. The layout is applied
 * by the subclass calling {@link #layoutPage(JComponent)} at the end of its own
 * constructor, which avoids the classic Java pitfall of a superclass constructor
 * invoking an overridden method before the subclass's fields are initialised.
 */
public abstract class BasePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    /** The shared inline message line every screen writes feedback to. */
    private final JLabel statusLine = new JLabel(" ");

    protected BasePanel() {
        setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
        setBackground(Theme.BACKGROUND);
        UIComponents.pad(this);
        statusLine.setFont(Theme.FONT_SMALL_B);
        statusLine.setBorder(BorderFactory.createEmptyBorder(6, 2, 0, 2));
    }

    /** ABSTRACTION: the heading shown at the top of this screen. */
    protected abstract String getPageTitle();

    /** ABSTRACTION: the one-line explanation shown under the heading. */
    protected abstract String getPageSubtitle();

    /**
     * Assembles the finished screen. Subclasses call this once, as the last
     * statement of their constructor.
     *
     * @param body the screen's own content
     */
    protected final void layoutPage(JComponent body) {
        add(UIComponents.pageHeader(getPageTitle(), getPageSubtitle()), BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        add(statusLine, BorderLayout.SOUTH);
    }

    /** Same as {@link #layoutPage(JComponent)} but with an extra footer note. */
    protected final void layoutPage(JComponent body, String footerNote) {
        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(statusLine, BorderLayout.NORTH);
        south.add(UIComponents.hint(footerNote), BorderLayout.CENTER);
        add(UIComponents.pageHeader(getPageTitle(), getPageSubtitle()), BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
    }

    // ---- inline feedback, identical on every screen ----

    /** Green confirmation, e.g. "Department added." */
    protected final void showSuccess(String message) {
        setStatus(message, Theme.SUCCESS);
    }

    /** Red validation failure, e.g. "Capacity must be a whole number." */
    protected final void showError(String message) {
        setStatus(message, Theme.DANGER);
    }

    /** Amber caution, e.g. "This doctor has no shift that day." */
    protected final void showWarning(String message) {
        setStatus(message, Theme.WARNING);
    }

    /** Neutral information. */
    protected final void showInfo(String message) {
        setStatus(message, Theme.TEXT_MUTED);
    }

    protected final void clearStatus() {
        statusLine.setText(" ");
    }

    private void setStatus(String message, Color colour) {
        statusLine.setForeground(colour);
        statusLine.setText(message == null || message.isEmpty() ? " " : message);
    }
}
