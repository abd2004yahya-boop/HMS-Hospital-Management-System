package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.report.Report;
import com.hms.service.ReportService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.LineBorder;
import java.awt.BorderLayout;
import java.util.List;

/**
 * Medical Manager: "View reports on hospital metrics and revenue summaries."
 * <p>
 * OOP CONCEPT - POLYMORPHISM, visible in the shortest possible form. This screen
 * holds a {@code JComboBox<Report>} of the abstract supertype. When the manager
 * presses Generate it simply calls {@code report.generate()}; the JVM dispatches
 * to whichever subclass is actually selected. There is no {@code switch} on the
 * report kind anywhere in this class - adding a sixth report type would need no
 * change here at all.
 */
public class ReportsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final ReportService reportService = new ReportService();
    private final JTextArea output = new JTextArea();
    private final JComboBox<Report> reportBox;
    private final JLabel descriptionLabel = UIComponents.mutedLabel(" ");

    @Override protected String getPageTitle() { return Messages.t("page.ReportsPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.ReportsPanel.sub");
    }

    public ReportsPanel() {
        List<Report> reports = reportService.getAvailableReports();
        reportBox = UIComponents.comboBox(reports.toArray(new Report[0]));

        JButton generateBtn = UIComponents.primaryButton(Messages.t("p.generate.report.b40b"));
        JButton exportBtn = UIComponents.secondaryButton(Messages.t("p.export.to.txt.b77e"));

        JPanel toolbar = UIComponents.toolbar();
        toolbar.add(UIComponents.fieldLabel(Messages.t("p.report.7375")));
        toolbar.add(reportBox);
        toolbar.add(generateBtn);
        toolbar.add(exportBtn);

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(toolbar, BorderLayout.NORTH);
        header.add(descriptionLabel, BorderLayout.CENTER);

        output.setEditable(false);
        output.setFont(Theme.FONT_MONO);
        output.setBackground(Theme.CARD_WHITE);
        output.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        JScrollPane scroll = new JScrollPane(output);
        scroll.setBorder(new LineBorder(Theme.BORDER, 1, true));

        JPanel body = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        body.setOpaque(false);
        body.add(header, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);

        reportBox.addActionListener(e -> {
            updateDescription();
            generate();
        });
        generateBtn.addActionListener(e -> generate());
        exportBtn.addActionListener(e -> export());

        updateDescription();
        generate();

        layoutPage(body, "Every figure is recalculated from the data/ text files each time you press "
                + "Generate, so a report always reflects the system's current state.");
    }

    private void updateDescription() {
        Report selected = (Report) reportBox.getSelectedItem();
        descriptionLabel.setText(selected == null ? " " : selected.getDescription());
    }

    private void generate() {
        Report selected = (Report) reportBox.getSelectedItem();
        if (selected == null) {
            showError(Messages.t("p.no.report.is.selected.8185"));
            return;
        }
        // POLYMORPHIC CALL: the runtime subclass decides what is produced.
        output.setText(selected.generate());
        output.setCaretPosition(0);
        showSuccess("\"" + selected.getTitle() + "\" generated.");
    }

    private void export() {
        Report selected = (Report) reportBox.getSelectedItem();
        if (selected == null || output.getText().trim().isEmpty()) {
            showError(Messages.t("p.generate.a.report.before.exporting.it.bd17"));
            return;
        }
        String fileName = selected.getTitle()
                .toLowerCase()
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_|_$", "") + ".txt";
        String path = reportService.export(output.getText(), fileName);
        if (path == null) {
            showError(Messages.t("p.the.report.could.not.be.written.970b"));
        } else {
            showSuccess("Report exported to " + path);
        }
    }
}
