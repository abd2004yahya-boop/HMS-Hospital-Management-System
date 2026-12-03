package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.base.FormBuilder;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.Appointment;
import com.hms.model.Feedback;
import com.hms.model.Patient;
import com.hms.service.AppointmentService;
import com.hms.service.FeedbackService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Patient: "Submit ratings and comments to doctors and clinic visits."
 * <p>
 * Two separate ratings are captured - one for the doctor and one for the clinic
 * visit itself - because the brief asks for both, and because a patient can
 * reasonably rate the care highly while rating the facilities poorly.
 * <p>
 * Feedback is only offered for visits the doctor has marked Completed, and only
 * once per visit. That is enforced structurally: the drop-down is built from
 * completed appointments that have no feedback yet, and
 * {@code FeedbackService.feedbackExistsFor()} is re-checked at the moment of
 * submission.
 */
public class GiveFeedbackPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final FeedbackService feedbackService = new FeedbackService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final UserService userService = new UserService();
    private final Patient patient;

    @Override protected String getPageTitle() { return Messages.t("page.GiveFeedbackPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.GiveFeedbackPanel.sub");
    }

    public GiveFeedbackPanel(Patient patient) {
        this.patient = patient;

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Leave feedback", buildSubmitTab());
        tabs.addTab("Feedback I have given", buildHistoryTab());

        layoutPage(tabs, "Your ratings are shown to the doctor concerned and are included, "
                + "anonymously and in aggregate, in the hospital's performance reports.");
    }

    // ================= tab 1: submit =================

    private JPanel buildSubmitTab() {
        JPanel wrapper = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        wrapper.setOpaque(false);
        wrapper.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12));

        List<Appointment> eligible = new ArrayList<>();
        for (Appointment a : appointmentService.getByPatient(patient.getUserId())) {
            if (a.getStatus() == Appointment.Status.COMPLETED
                    && !feedbackService.feedbackExistsFor(a.getAppointmentId())) {
                eligible.add(a);
            }
        }

        if (eligible.isEmpty()) {
            wrapper.add(UIComponents.emptyState("No visits are waiting for your feedback",
                    "You can rate a visit once the doctor has marked it as completed, and each "
                            + "visit can be rated once. If you have just been seen, the doctor may "
                            + "not have closed the appointment yet."), BorderLayout.CENTER);
            return wrapper;
        }

        JComboBox<Appointment> apptBox = UIComponents.comboBox(
                eligible.toArray(new Appointment[0]));
        apptBox.setRenderer(new AppointmentRenderer());

        JSlider doctorSlider = ratingSlider();
        JSlider facilitySlider = ratingSlider();
        JLabel doctorStars = starLabel(doctorSlider.getValue());
        JLabel facilityStars = starLabel(facilitySlider.getValue());
        JTextArea commentsArea = UIComponents.textArea(5, 30);

        doctorSlider.addChangeListener(e ->
                doctorStars.setText(stars(doctorSlider.getValue())));
        facilitySlider.addChangeListener(e ->
                facilityStars.setText(stars(facilitySlider.getValue())));

        JButton submitBtn = UIComponents.primaryButton(Messages.t("p.submit.feedback.e054"));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        actions.setOpaque(false);
        actions.add(submitBtn);

        JPanel form = new FormBuilder()
                .section("Which visit?")
                .row("Appointment:", apptBox)
                .section("How was your doctor?")
                .row("Rating:", doctorSlider)
                .row("", doctorStars)
                .section("How was the clinic visit?")
                .row("Rating:", facilitySlider)
                .row("", facilityStars)
                .section("Anything else?")
                .row("Comments:", UIComponents.scrollableArea(commentsArea))
                .fullWidth(UIComponents.hint(Messages.t("p.comments.are.optional.feedback.cannot.be.1a69")))
                .fullWidth(actions)
                .build();

        wrapper.add(form, BorderLayout.NORTH);

        submitBtn.addActionListener(e -> {
            Appointment a = (Appointment) apptBox.getSelectedItem();
            if (a == null) {
                showError(Messages.t("p.select.the.visit.you.want.to.45f5"));
                return;
            }
            if (feedbackService.feedbackExistsFor(a.getAppointmentId())) {
                showError(Messages.t("p.you.have.already.submitted.feedback.for.b305"));
                return;
            }
            String comments = commentsArea.getText().trim();
            if (comments.length() > 500) {
                showError(Messages.t("p.please.keep.your.comments.under.500.d3f9"));
                return;
            }
            if (!UIHelper.confirm(this, "Submit feedback",
                    "Submit your feedback for the visit with "
                            + userService.nameOf(a.getDoctorId()) + " on " + a.getDate() + "?\n\n"
                            + "Doctor: " + doctorSlider.getValue() + " / 5\n"
                            + "Clinic: " + facilitySlider.getValue() + " / 5\n\n"
                            + "Feedback cannot be changed once submitted.")) {
                return;
            }

            Feedback f = new Feedback(feedbackService.nextId(), patient.getUserId(),
                    a.getDoctorId(), a.getAppointmentId(), doctorSlider.getValue(),
                    facilitySlider.getValue(), comments, LocalDate.now().toString());
            feedbackService.add(f);

            apptBox.removeItem(a);
            commentsArea.setText("");
            doctorSlider.setValue(5);
            facilitySlider.setValue(5);

            if (apptBox.getItemCount() == 0) {
                submitBtn.setEnabled(false);
                apptBox.setEnabled(false);
                showSuccess(Messages.t("p.thank.you.that.was.your.last.c821"));
            } else {
                showSuccess("Thank you - your feedback was recorded and is now visible to "
                        + userService.nameOf(a.getDoctorId()) + ".");
            }
        });

        return wrapper;
    }

    private JSlider ratingSlider() {
        JSlider slider = new JSlider(1, 5, 5);
        slider.setMajorTickSpacing(1);
        slider.setPaintTicks(true);
        slider.setPaintLabels(true);
        slider.setSnapToTicks(true);
        slider.setBackground(Theme.CARD_WHITE);
        return slider;
    }

    private JLabel starLabel(int value) {
        JLabel l = new JLabel(stars(value));
        l.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 18));
        l.setForeground(Theme.WARNING);
        return l;
    }

    private static String stars(int rating) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 5; i++) sb.append(i <= rating ? '★' : '☆');
        sb.append("   ").append(describe(rating));
        return sb.toString();
    }

    private static String describe(int rating) {
        switch (rating) {
            case 1:  return "Poor";
            case 2:  return "Below expectations";
            case 3:  return "Acceptable";
            case 4:  return "Good";
            default: return "Excellent";
        }
    }

    // ================= tab 2: history =================

    private JPanel buildHistoryTab() {
        JPanel wrapper = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        wrapper.setOpaque(false);
        wrapper.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12));

        List<Feedback> mine = feedbackService.getByPatient(patient.getUserId());
        if (mine.isEmpty()) {
            wrapper.add(UIComponents.emptyState("You have not left any feedback yet",
                    "Once you rate a completed visit it will be listed here for your reference."),
                    BorderLayout.CENTER);
            return wrapper;
        }

        DefaultTableModel model = new DefaultTableModel(new String[]{
                Messages.t("p.date.4474"), Messages.t("p.doctor.cbb6"), Messages.t("p.doctor.rating.af06"), Messages.t("p.clinic.rating.6aa3"), Messages.t("p.my.comments.435e")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (Feedback f : mine) {
            model.addRow(new Object[]{f.getDate(), userService.nameOf(f.getDoctorId()),
                    f.getStars() + "  " + f.getDoctorRating() + "/5",
                    f.getFacilityRating() + " / 5",
                    f.getComments().isEmpty() ? "(no comment)" : f.getComments()});
        }
        JTable table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.setColumnWidths(table, 95, 180, 150, 110, 420);

        wrapper.add(scroll, BorderLayout.CENTER);
        return wrapper;
    }

    /** Shows a visit as "date with Dr Name". */
    private class AppointmentRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean selected, boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value instanceof Appointment) {
                Appointment a = (Appointment) value;
                setText(a.getDate() + " at " + a.getTime() + "  with  "
                        + userService.nameOf(a.getDoctorId()));
            }
            return this;
        }
    }
}
