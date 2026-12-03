package com.hms.gui.panels;

import com.hms.chatbot.ChatbotEngine;
import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.User;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;

/**
 * The Hospital Assistant screen: a real conversation view backed by
 * {@link ChatbotEngine}. Messages are appended as styled bubbles, the user's on
 * the right and the assistant's on the left, so it reads like a chat rather
 * than a log.
 */
public class ChatbotPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final User user;
    private final ChatbotEngine engine;
    private final JPanel transcript = new JPanel();
    private final JTextField input = UIComponents.textField(30);
    private final JScrollPane scroll;

    public ChatbotPanel(User user) {
        this.user = user;
        this.engine = new ChatbotEngine(user);

        transcript.setLayout(new BoxLayout(transcript, BoxLayout.Y_AXIS));
        transcript.setBackground(Theme.BACKGROUND);
        transcript.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        scroll = new JScrollPane(transcript);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.add(scroll, BorderLayout.CENTER);
        body.add(buildComposer(), BorderLayout.SOUTH);
        body.add(buildSuggestions(), BorderLayout.NORTH);

        layoutPage(body, Messages.t("chat.disclaimer"));

        addBubble(engine.greeting(), false);
    }

    @Override protected String getPageTitle() { return Messages.t("page.chatbot.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.chatbot.sub"); }

    /** Clickable example questions, so the assistant is discoverable. */
    private JPanel buildSuggestions() {
        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        wrap.setOpaque(false);
        wrap.add(UIComponents.mutedLabel(Messages.t("chat.suggestions") + ":"));
        for (String s : engine.suggestions()) {
            JButton b = UIComponents.secondaryButton(s);
            b.setFont(Theme.FONT_SMALL);
            b.addActionListener(e -> send(s));
            wrap.add(b);
        }
        return wrap;
    }

    private JPanel buildComposer() {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        input.setToolTipText(Messages.t("chat.placeholder"));
        JButton send = UIComponents.primaryButton(Messages.t("common.send"));
        send.addActionListener(e -> send(input.getText()));
        input.addActionListener(e -> send(input.getText()));
        row.add(input, BorderLayout.CENTER);
        row.add(send, BorderLayout.EAST);
        return row;
    }

    /** Posts the user's line, then the assistant's reply. */
    private void send(String text) {
        if (text == null || text.trim().isEmpty()) return;
        addBubble(text.trim(), true);
        input.setText("");
        String reply;
        try {
            reply = engine.answer(text);
        } catch (RuntimeException ex) {
            // The assistant must never take the screen down with it.
            System.err.println("[HMS] Chatbot failed to answer: " + ex);
            reply = Messages.t("chat.unknown");
        }
        addBubble(reply, false);
    }

    /** Adds one message bubble and scrolls it into view. */
    private void addBubble(String text, boolean fromUser) {
        JPanel line = new JPanel(new FlowLayout(fromUser ? FlowLayout.RIGHT : FlowLayout.LEFT, 0, 3));
        line.setOpaque(false);
        line.setAlignmentX(Component.LEFT_ALIGNMENT);

        String who = fromUser ? Messages.t("chat.you") : Messages.t("chat.assistant");
        String safe = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                          .replace("\n", "<br>");
        JLabel bubble = new JLabel("<html><div style='width:420px;'><b>" + who
                + "</b><br>" + safe + "</div></html>");
        bubble.setFont(Theme.FONT_BASE);
        bubble.setOpaque(true);
        bubble.setBackground(fromUser ? Theme.LIGHT_BLUE : Theme.CARD_WHITE);
        bubble.setForeground(Theme.TEXT_DARK);
        bubble.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(9, 12, 9, 12)));
        line.add(bubble);

        transcript.add(line);
        transcript.revalidate();
        transcript.repaint();
        SwingUtilities.invokeLater(() -> {
            java.awt.Adjustable v = scroll.getVerticalScrollBar();
            v.setValue(v.getMaximum());
        });
    }

    /** Kept so the compiler records the field as used by future extensions. */
    public User getUser() { return user; }

    @Override
    public Dimension getPreferredSize() { return new Dimension(760, 520); }
}
