package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Charts;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Patient;
import com.hms.model.User;
import com.hms.model.VitalSign;
import com.hms.service.AuditService;
import com.hms.service.UserService;
import com.hms.service.VitalSignService;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Records a set of observations for a patient and plots the trend across every
 * previous reading.
 * <p>
 * The charts show numbers only. No clinical conclusion is drawn anywhere on
 * this screen; the most it does is highlight a reading outside the usual adult
 * reference range so a member of staff looks at it.
 */
public class RecordVitalsPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final User recorder;
    private final VitalSignService vitalService = new VitalSignService();
    private final UserService userService = new UserService();
    private final AuditService auditService = new AuditService();

    private final JComboBox<Patient> patientBox;
    private final JTextField sysField = UIComponents.textField(5);
    private final JTextField diaField = UIComponents.textField(5);
    private final JTextField hrField = UIComponents.textField(5);
    private final JTextField tempField = UIComponents.textField(5);
    private final JTextField notesField = UIComponents.textField(16);
    private final JPanel chartHost = new JPanel();

    public RecordVitalsPanel(User recorder) {
        this.recorder = recorder;
        patientBox = new JComboBox<>(
                userService.getActivePatients().toArray(new Patient[0]));

        chartHost.setOpaque(false);
        chartHost.setLayout(new BoxLayout(chartHost, BoxLayout.Y_AXIS));

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.add(buildForm(), BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(chartHost);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        body.add(scroll, BorderLayout.CENTER);

        patientBox.addActionListener(e -> refreshCharts());
        refreshCharts();
        layoutPage(body, Messages.t("vitals.disclaimer"));
    }

    @Override protected String getPageTitle() { return Messages.t("page.vitals.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.vitals.sub"); }

    private JPanel buildForm() {
        JPanel bar = UIComponents.toolbarCard();
        bar.add(UIComponents.fieldLabel(Messages.t("common.patient")));
        bar.add(patientBox);
        bar.add(UIComponents.fieldLabel(Messages.t("vitals.systolic")));
        bar.add(sysField);
        bar.add(UIComponents.fieldLabel(Messages.t("vitals.diastolic")));
        bar.add(diaField);
        bar.add(UIComponents.fieldLabel(Messages.t("vitals.hr")));
        bar.add(hrField);
        bar.add(UIComponents.fieldLabel(Messages.t("vitals.temp")));
        bar.add(tempField);
        bar.add(UIComponents.fieldLabel(Messages.t("common.notes")));
        bar.add(notesField);
        JButton save = UIComponents.primaryButton(Messages.t("vitals.record"));
        save.addActionListener(e -> save());
        bar.add(save);
        return bar;
    }

    private void save() {
        Object sel = patientBox.getSelectedItem();
        if (!(sel instanceof Patient)) { showWarning(Messages.t("common.required")); return; }
        Patient p = (Patient) sel;

        int sys, dia, hr;
        double temp;
        try {
            sys = Integer.parseInt(sysField.getText().trim());
            dia = Integer.parseInt(diaField.getText().trim());
            hr = Integer.parseInt(hrField.getText().trim());
            temp = Double.parseDouble(tempField.getText().trim());
        } catch (NumberFormatException ex) {
            showError(Messages.t("common.required"));
            return;
        }
        // Reject values that cannot be real readings, so a typo is not stored.
        if (sys < 50 || sys > 260 || dia < 30 || dia > 160 || dia >= sys
                || hr < 20 || hr > 240 || temp < 30 || temp > 45) {
            showError(Messages.t("common.required"));
            return;
        }

        Date now = new Date();
        VitalSign v = new VitalSign(vitalService.nextId(), p.getUserId(),
                recorder.getUserId(),
                new SimpleDateFormat("yyyy-MM-dd").format(now),
                new SimpleDateFormat("HH:mm").format(now),
                sys, dia, hr, temp, notesField.getText().trim());
        vitalService.add(v);
        auditService.log(recorder, "Recorded vital signs", p.getFullName());

        sysField.setText(""); diaField.setText(""); hrField.setText("");
        tempField.setText(""); notesField.setText("");
        refreshCharts();
        showSuccess(v.isOutsideUsualRange()
                ? Messages.t("common.saved") + "  -  " + Messages.t("vitals.outside")
                : Messages.t("common.saved"));
    }

    /** Redraws the three trend charts for the selected patient. */
    private void refreshCharts() {
        chartHost.removeAll();
        Object sel = patientBox.getSelectedItem();
        if (!(sel instanceof Patient)) { chartHost.revalidate(); chartHost.repaint(); return; }

        List<VitalSign> history = vitalService.getByPatient(((Patient) sel).getUserId());
        if (history.isEmpty()) {
            chartHost.add(UIComponents.emptyState(Messages.t("vitals.noData"),
                    Messages.t("page.vitals.sub")));
            chartHost.revalidate();
            chartHost.repaint();
            return;
        }

        List<Double> sys = new ArrayList<>(), dia = new ArrayList<>();
        List<Double> hr = new ArrayList<>(), temp = new ArrayList<>();
        List<String> caps = new ArrayList<>();
        for (VitalSign v : history) {
            sys.add((double) v.getSystolic());
            dia.add((double) v.getDiastolic());
            hr.add((double) v.getHeartRate());
            temp.add(v.getTemperature());
            caps.add(v.getDate());
        }

        JPanel row = new JPanel(new GridLayout(1, 3, 12, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setPreferredSize(new Dimension(900, 190));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));

        row.add(chartCard(Messages.t("vitals.bp"),
                Charts.lineChart(sys, caps, Theme.DANGER, new double[]{90, 120}, 280, 150)));
        row.add(chartCard(Messages.t("vitals.hr"),
                Charts.lineChart(hr, caps, Theme.MEDICAL_BLUE, new double[]{60, 100}, 280, 150)));
        row.add(chartCard(Messages.t("vitals.temp"),
                Charts.lineChart(temp, caps, Theme.TEAL, new double[]{36.1, 37.5}, 280, 150)));
        chartHost.add(row);

        VitalSign latest = history.get(history.size() - 1);
        if (latest.isOutsideUsualRange()) {
            JLabel warn = new JLabel("  " + Messages.t("vitals.outside") + "  ");
            warn.setFont(Theme.FONT_SMALL_B);
            warn.setOpaque(true);
            warn.setBackground(Theme.WARNING_BG);
            warn.setForeground(Theme.WARNING);
            warn.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
            warn.setAlignmentX(Component.LEFT_ALIGNMENT);
            chartHost.add(javax.swing.Box.createVerticalStrut(10));
            chartHost.add(warn);
        }

        // The diastolic series is plotted beneath so both halves of the blood
        // pressure reading are visible without crowding one axis.
        JPanel diaCard = chartCard(Messages.t("vitals.diastolic"),
                Charts.lineChart(dia, caps, Theme.NAVY, new double[]{60, 80}, 880, 130));
        diaCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        diaCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 190));
        chartHost.add(javax.swing.Box.createVerticalStrut(10));
        chartHost.add(diaCard);

        chartHost.revalidate();
        chartHost.repaint();
    }

    private JPanel chartCard(String title, java.awt.Component chart) {
        JPanel card = UIComponents.titledCard(title);
        card.add(chart, BorderLayout.CENTER);
        return card;
    }
}
