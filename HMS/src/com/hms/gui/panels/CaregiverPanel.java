package com.hms.gui.panels;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.Caregiver;
import com.hms.model.Patient;
import com.hms.service.AuditService;
import com.hms.service.CaregiverService;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;

/**
 * Trusted contacts nominated by the patient.
 * <p>
 * The two check boxes are the entire permission model. A caregiver can be shown
 * appointment times and reminders and nothing else - no diagnosis, no result,
 * no prescription - which is stated on the screen so the limit is explicit.
 */
public class CaregiverPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final Patient patient;
    private final CaregiverService service = new CaregiverService();
    private final AuditService auditService = new AuditService();

    private final JTextField nameField = UIComponents.textField(14);
    private final JTextField relField = UIComponents.textField(10);
    private final JTextField phoneField = UIComponents.textField(11);
    private final JCheckBox seeAppointments = new JCheckBox(Messages.t("caregiver.viewAppointments"), true);
    private final JCheckBox seeReminders = new JCheckBox(Messages.t("caregiver.viewReminders"), true);

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID", Messages.t("common.name"), Messages.t("caregiver.relationship"),
                    "Phone", Messages.t("caregiver.access")}, 0) {
        private static final long serialVersionUID = 1L;
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public CaregiverPanel(Patient patient) {
        this.patient = patient;
        UIComponents.styleTable(table);
        seeAppointments.setOpaque(false);
        seeReminders.setOpaque(false);

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.add(buildToolbar(), BorderLayout.NORTH);
        body.add(UIComponents.scrollableTable(table), BorderLayout.CENTER);

        reload();
        layoutPage(body, Messages.t("caregiver.note"));
    }

    @Override protected String getPageTitle() { return Messages.t("page.caregivers.title"); }

    @Override protected String getPageSubtitle() { return Messages.t("page.caregivers.sub"); }

    private JPanel buildToolbar() {
        JPanel bar = UIComponents.toolbarCard();
        bar.add(UIComponents.fieldLabel(Messages.t("common.name")));
        bar.add(nameField);
        bar.add(UIComponents.fieldLabel(Messages.t("caregiver.relationship")));
        bar.add(relField);
        bar.add(UIComponents.fieldLabel("Phone"));
        bar.add(phoneField);
        bar.add(seeAppointments);
        bar.add(seeReminders);

        JButton add = UIComponents.primaryButton(Messages.t("common.add"));
        add.addActionListener(e -> addCaregiver());
        bar.add(add);

        JButton del = UIComponents.dangerButton(Messages.t("common.delete"));
        del.addActionListener(e -> removeSelected());
        bar.add(del);
        return bar;
    }

    private void addCaregiver() {
        String name = nameField.getText().trim();
        String rel = relField.getText().trim();
        if (name.isEmpty() || rel.isEmpty()) { showWarning(Messages.t("common.required")); return; }
        service.add(new Caregiver(service.nextId(), patient.getUserId(), name, rel,
                phoneField.getText().trim(), seeAppointments.isSelected(),
                seeReminders.isSelected()));
        auditService.log(patient, "Added caregiver", name + " (" + rel + ")");
        nameField.setText(""); relField.setText(""); phoneField.setText("");
        reload();
        showSuccess(Messages.t("common.saved"));
    }

    private void removeSelected() {
        int row = table.getSelectedRow();
        if (row < 0) { showWarning(Messages.t("triage.selectFirst")); return; }
        String id = String.valueOf(model.getValueAt(row, 0));
        if (service.delete(id)) {
            auditService.log(patient, "Removed caregiver", id);
            reload();
            showSuccess(Messages.t("common.saved"));
        } else {
            showError(Messages.t("common.error"));
        }
    }

    private void reload() {
        model.setRowCount(0);
        for (Caregiver c : service.getByPatient(patient.getUserId())) {
            model.addRow(new Object[]{c.getCaregiverId(), c.getFullName(),
                    c.getRelationship(), c.getPhone(), c.describeAccess()});
        }
    }
}
