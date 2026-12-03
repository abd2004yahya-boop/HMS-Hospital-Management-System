package com.hms.gui.panels;

import com.hms.i18n.Messages;

import com.hms.gui.base.BasePanel;
import com.hms.gui.theme.Theme;
import com.hms.gui.theme.UIComponents;
import com.hms.model.AssessmentType;
import com.hms.model.Department;
import com.hms.model.InsuranceNetwork;
import com.hms.model.MedicalGrade;
import com.hms.model.Patient;
import com.hms.service.AssessmentService;
import com.hms.service.AssessmentTypeService;
import com.hms.service.DepartmentService;
import com.hms.service.InsuranceNetworkService;
import com.hms.service.UserService;
import com.hms.util.UIHelper;
import com.hms.util.Validator;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.List;

/**
 * Admin Staff: "Configure base consultation rates and accepted insurance networks."
 * <p>
 * Three tabs make the whole pricing chain visible in one place:
 * <ol>
 *   <li><b>Consultation rates</b> - the base cost of each assessment / check-up type;</li>
 *   <li><b>Insurance networks</b> - the discount each accepted insurer attracts;</li>
 *   <li><b>Grading rules</b> - a read-only reference showing the surcharge each
 *       medical grade adds, so the person setting the rates can see exactly what
 *       a patient will end up being charged.</li>
 * </ol>
 */
public class ConfigureRatesPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    @Override protected String getPageTitle() { return Messages.t("page.ConfigureRatesPanel.title"); }

    @Override protected String getPageSubtitle() {
        return Messages.t("page.ConfigureRatesPanel.sub");
    }

    public ConfigureRatesPanel() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Consultation rates", new RatesTab());
        tabs.addTab("Insurance networks", new InsuranceTab());
        tabs.addTab("Grading rules", buildGradingTab());
        layoutPage(tabs, "Final bill = base consultation rate + medical-grade surcharge "
                + "- the patient's insurance discount.");
    }

    // ================= tab 3: read-only grading reference =================

    private JPanel buildGradingTab() {
        DefaultTableModel model = new DefaultTableModel(new String[]{
                Messages.t("p.grade.4b3b"), Messages.t("p.severity.score.2c54"), Messages.t("p.surcharge.70a2"), Messages.t("p.clinical.guidance.b27e")}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (MedicalGrade g : MedicalGrade.values()) {
            model.addRow(new Object[]{g.getLabel(), g.getMin() + " - " + g.getMax(),
                    "+" + g.getSurchargePercent() + "%", g.getGuidance()});
        }
        JTable table = new JTable(model);
        JScrollPane scroll = UIComponents.scrollableTable(table);
        UIComponents.setColumnWidths(table, 130, 120, 100, 340);

        JPanel panel = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        panel.setOpaque(false);
        panel.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12));
        panel.add(UIComponents.sectionTitle(Messages.t("p.automatic.medical.grading.criteria.e67a")), BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(UIComponents.hint(Messages.t("p.these.bands.are.the.hospital.s.3a34")), BorderLayout.SOUTH);
        return panel;
    }

    // ================= tab 1: consultation rates =================

    private class RatesTab extends JPanel {

        private static final long serialVersionUID = 1L;

        private final AssessmentTypeService typeService = new AssessmentTypeService();
        private final DepartmentService departmentService = new DepartmentService();
        private final AssessmentService assessmentService = new AssessmentService();
        private final DefaultTableModel model;
        private final JTable table;

        RatesTab() {
            setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
            setOpaque(false);
            setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12));

            model = new DefaultTableModel(new String[]{
                    Messages.t("p.id.b718"), Messages.t("p.assessment.type.f57b"), Messages.t("p.department.1d17"), Messages.t("p.base.rate.rm.9323"), Messages.t("p.minutes.f670"), Messages.t("p.times.used.fed2")}, 0) {
                private static final long serialVersionUID = 1L;
                @Override public boolean isCellEditable(int r, int c) { return false; }
            };
            table = new JTable(model);
            JScrollPane scroll = UIComponents.scrollableTable(table);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            UIComponents.setColumnWidths(table, 60, 230, 170, 130, 90, 100);

            JTextField nameF = UIComponents.textField(16);
            List<Department> departments = departmentService.getAll();
            JComboBox<Department> deptBox = UIComponents.comboBox(
                    departments.toArray(new Department[0]));
            JTextField costF = UIComponents.textField(8);
            JTextField minutesF = UIComponents.textField(5);
            minutesF.setText("30");

            JButton addBtn = UIComponents.primaryButton(Messages.t("p.add.type.9189"));
            JButton editBtn = UIComponents.secondaryButton(Messages.t("p.edit.7dce"));
            JButton deleteBtn = UIComponents.dangerButton(Messages.t("p.delete.f2a6"));

            JPanel toolbar = UIComponents.toolbar();
            toolbar.add(UIComponents.fieldLabel(Messages.t("p.name.4e14")));
            toolbar.add(nameF);
            toolbar.add(UIComponents.fieldLabel(Messages.t("p.department.1b2f")));
            toolbar.add(deptBox);
            toolbar.add(UIComponents.fieldLabel(Messages.t("p.base.rate.rm.1042")));
            toolbar.add(costF);
            toolbar.add(UIComponents.fieldLabel(Messages.t("p.minutes.3f3e")));
            toolbar.add(minutesF);
            toolbar.add(addBtn);
            toolbar.add(editBtn);
            toolbar.add(deleteBtn);

            add(toolbar, BorderLayout.NORTH);
            add(scroll, BorderLayout.CENTER);

            refresh();

            addBtn.addActionListener(e -> {
                String name = nameF.getText().trim();
                Department d = (Department) deptBox.getSelectedItem();
                if (!Validator.isNonEmpty(name)) {
                    showError(Messages.t("p.the.assessment.type.name.cannot.be.f983"));
                    return;
                }
                if (d == null) {
                    showError(Messages.t("p.create.a.clinical.department.first.a.60da"));
                    return;
                }
                if (typeService.nameExists(name, "")) {
                    showError(Messages.t("p.an.assessment.type.with.that.name.6548"));
                    return;
                }
                if (!Validator.isDouble(costF.getText())) {
                    showError(Messages.t("p.the.base.rate.must.be.a.3f91"));
                    return;
                }
                double cost = Double.parseDouble(costF.getText().trim());
                if (!Validator.inRange(cost, 0.01, 100000)) {
                    showError(Messages.t("p.the.base.rate.must.be.between.d97d"));
                    return;
                }
                if (!Validator.isInt(minutesF.getText())
                        || !Validator.inRange(Integer.parseInt(minutesF.getText().trim()), 5, 480)) {
                    showError(Messages.t("p.duration.must.be.a.whole.number.79bb"));
                    return;
                }
                typeService.add(new AssessmentType(typeService.nextId(), name,
                        d.getDepartmentId(), cost,
                        Integer.parseInt(minutesF.getText().trim())));
                nameF.setText("");
                costF.setText("");
                minutesF.setText("30");
                refresh();
                showSuccess("Assessment type \"" + name + "\" added at RM "
                        + String.format("%.2f", cost) + ".");
            });

            editBtn.addActionListener(e -> edit());
            deleteBtn.addActionListener(e -> delete());
        }

        private void refresh() {
            model.setRowCount(0);
            for (AssessmentType t : typeService.getAll()) {
                model.addRow(new Object[]{t.getTypeId(), t.getName(),
                        departmentService.nameOf(t.getDepartmentId()),
                        String.format("%.2f", t.getBaseCost()), t.getDurationMinutes(),
                        assessmentService.getByType(t.getTypeId()).size()});
            }
            if (typeService.isEmpty()) {
                showInfo(Messages.t("p.no.assessment.types.configured.yet.doctors.89e5"));
            }
        }

        private AssessmentType selected() {
            int viewRow = table.getSelectedRow();
            if (viewRow < 0) {
                showError(Messages.t("p.select.an.assessment.type.in.the.80c3"));
                return null;
            }
            return typeService.findById(
                    (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0));
        }

        private void edit() {
            AssessmentType t = selected();
            if (t == null) return;

            JTextField nameF = UIComponents.textField(16);
            nameF.setText(t.getName());
            JTextField costF = UIComponents.textField(10);
            costF.setText(String.format("%.2f", t.getBaseCost()));
            JTextField minutesF = UIComponents.textField(6);
            minutesF.setText(String.valueOf(t.getDurationMinutes()));

            JPanel form = new JPanel(new GridLayout(3, 2, 8, 8));
            form.add(UIComponents.fieldLabel(Messages.t("p.name.4e14")));
            form.add(nameF);
            form.add(UIComponents.fieldLabel(Messages.t("p.base.rate.rm.3e44")));
            form.add(costF);
            form.add(UIComponents.fieldLabel(Messages.t("p.duration.minutes.516c")));
            form.add(minutesF);

            if (JOptionPane.showConfirmDialog(this, form, "Edit assessment type",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
                return;
            }

            String name = nameF.getText().trim();
            if (!Validator.isNonEmpty(name)) {
                showError(Messages.t("p.the.assessment.type.name.cannot.be.f983"));
                return;
            }
            if (typeService.nameExists(name, t.getTypeId())) {
                showError(Messages.t("p.another.assessment.type.already.uses.that.dd32"));
                return;
            }
            if (!Validator.isDouble(costF.getText())) {
                showError(Messages.t("p.the.base.rate.must.be.a.81cb"));
                return;
            }
            double cost = Double.parseDouble(costF.getText().trim());
            if (!Validator.inRange(cost, 0.01, 100000)) {
                showError(Messages.t("p.the.base.rate.must.be.between.d97d"));
                return;
            }
            if (!Validator.isInt(minutesF.getText())
                    || !Validator.inRange(Integer.parseInt(minutesF.getText().trim()), 5, 480)) {
                showError(Messages.t("p.duration.must.be.a.whole.number.79bb"));
                return;
            }

            t.setName(name);
            t.setBaseCost(cost);
            t.setDurationMinutes(Integer.parseInt(minutesF.getText().trim()));
            typeService.update(t);
            refresh();
            showSuccess("\"" + name + "\" updated. Bills already issued keep their original amount.");
        }

        private void delete() {
            AssessmentType t = selected();
            if (t == null) return;
            int used = assessmentService.getByType(t.getTypeId()).size();
            if (used > 0) {
                UIHelper.warn(this, "\"" + t.getName() + "\" cannot be deleted.\n\n"
                        + "It has been used on " + used + " existing assessment record(s).\n"
                        + "Deleting it would leave those records - and the bills raised from\n"
                        + "them - pointing at a check-up type that no longer exists.\n\n"
                        + "You can still edit its name and rate; existing bills are unaffected.");
                showWarning("Delete refused: this assessment type is used by " + used + " record(s).");
                return;
            }
            if (!UIHelper.confirm(this, "Delete assessment type",
                    "Permanently delete \"" + t.getName() + "\"?\n\nTHIS CANNOT BE UNDONE.")) {
                return;
            }
            typeService.delete(t.getTypeId());
            refresh();
            showSuccess("\"" + t.getName() + "\" was deleted.");
        }
    }

    // ================= tab 2: insurance networks =================

    private class InsuranceTab extends JPanel {

        private static final long serialVersionUID = 1L;

        private final InsuranceNetworkService insuranceService = new InsuranceNetworkService();
        private final UserService userService = new UserService();
        private final DefaultTableModel model;
        private final JTable table;

        InsuranceTab() {
            setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
            setOpaque(false);
            setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12));

            model = new DefaultTableModel(new String[]{
                    Messages.t("p.id.b718"), Messages.t("p.network.eec8"), Messages.t("p.discount.104d"), Messages.t("p.patients.enrolled.b3c1"), Messages.t("p.status.ec53")}, 0) {
                private static final long serialVersionUID = 1L;
                @Override public boolean isCellEditable(int r, int c) { return false; }
            };
            table = new JTable(model);
            JScrollPane scroll = UIComponents.scrollableTable(table);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            UIComponents.colourStatusColumn(table, 4);
            UIComponents.setColumnWidths(table, 60, 250, 120, 150, 120);

            JTextField nameF = UIComponents.textField(16);
            JTextField discountF = UIComponents.textField(6);

            JButton addBtn = UIComponents.primaryButton(Messages.t("p.add.network.a2df"));
            JButton editBtn = UIComponents.secondaryButton(Messages.t("p.edit.7dce"));
            JButton toggleBtn = UIComponents.secondaryButton(Messages.t("p.accept.suspend.4198"));
            JButton deleteBtn = UIComponents.dangerButton(Messages.t("p.delete.f2a6"));

            JPanel toolbar = UIComponents.toolbar();
            toolbar.add(UIComponents.fieldLabel(Messages.t("p.network.name.2fcc")));
            toolbar.add(nameF);
            toolbar.add(UIComponents.fieldLabel(Messages.t("p.discount.0.100.9ccc")));
            toolbar.add(discountF);
            toolbar.add(addBtn);
            toolbar.add(editBtn);
            toolbar.add(toggleBtn);
            toolbar.add(deleteBtn);

            add(toolbar, BorderLayout.NORTH);
            add(scroll, BorderLayout.CENTER);

            refresh();

            addBtn.addActionListener(e -> {
                String name = nameF.getText().trim();
                if (!Validator.isNonEmpty(name)) {
                    showError(Messages.t("p.the.network.name.cannot.be.empty.b200"));
                    return;
                }
                if (insuranceService.nameExists(name, "")) {
                    showError(Messages.t("p.a.network.with.that.name.already.4811"));
                    return;
                }
                if (!Validator.isDouble(discountF.getText())) {
                    showError(Messages.t("p.the.discount.must.be.a.number.3d59"));
                    return;
                }
                double pct = Double.parseDouble(discountF.getText().trim());
                if (!Validator.inRange(pct, 0.0, 100.0)) {
                    showError(Messages.t("p.the.discount.must.be.between.0.0371"));
                    return;
                }
                insuranceService.add(new InsuranceNetwork(insuranceService.nextId(),
                        name, pct / 100.0, true));
                nameF.setText("");
                discountF.setText("");
                refresh();
                showSuccess("Network \"" + name + "\" accepted at a "
                        + String.format("%.0f", pct) + "% discount.");
            });

            editBtn.addActionListener(e -> edit());
            toggleBtn.addActionListener(e -> toggle());
            deleteBtn.addActionListener(e -> delete());
        }

        private void refresh() {
            model.setRowCount(0);
            for (InsuranceNetwork n : insuranceService.getAll()) {
                model.addRow(new Object[]{n.getNetworkId(), n.getName(),
                        n.getDiscountPercent() + "%", enrolledCount(n.getName()),
                        n.isAccepted() ? "Accepted" : "Suspended"});
            }
        }

        private int enrolledCount(String networkName) {
            int n = 0;
            for (Patient p : userService.getAllPatients()) {
                if (p.getInsuranceNetwork().equalsIgnoreCase(networkName)) n++;
            }
            return n;
        }

        private InsuranceNetwork selected() {
            int viewRow = table.getSelectedRow();
            if (viewRow < 0) {
                showError(Messages.t("p.select.an.insurance.network.in.the.c278"));
                return null;
            }
            return insuranceService.findById(
                    (String) model.getValueAt(table.convertRowIndexToModel(viewRow), 0));
        }

        private void edit() {
            InsuranceNetwork n = selected();
            if (n == null) return;

            JTextField nameF = UIComponents.textField(16);
            nameF.setText(n.getName());
            JTextField discF = UIComponents.textField(8);
            discF.setText(String.valueOf(n.getDiscountPercent()));

            JPanel form = new JPanel(new GridLayout(2, 2, 8, 8));
            form.add(UIComponents.fieldLabel(Messages.t("p.network.name.2fcc")));
            form.add(nameF);
            form.add(UIComponents.fieldLabel(Messages.t("p.discount.1a64")));
            form.add(discF);

            if (JOptionPane.showConfirmDialog(this, form, "Edit insurance network",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
                return;
            }

            String name = nameF.getText().trim();
            if (!Validator.isNonEmpty(name)) {
                showError(Messages.t("p.the.network.name.cannot.be.empty.b200"));
                return;
            }
            if (insuranceService.nameExists(name, n.getNetworkId())) {
                showError(Messages.t("p.another.network.already.uses.that.name.67d4"));
                return;
            }
            if (!Validator.isDouble(discF.getText())) {
                showError(Messages.t("p.the.discount.must.be.a.number.22fe"));
                return;
            }
            double pct = Double.parseDouble(discF.getText().trim());
            if (!Validator.inRange(pct, 0.0, 100.0)) {
                showError(Messages.t("p.the.discount.must.be.between.0.0371"));
                return;
            }

            int enrolled = enrolledCount(n.getName());
            if (!n.getName().equalsIgnoreCase(name) && enrolled > 0) {
                if (!UIHelper.confirm(this, "Rename network",
                        enrolled + " patient record(s) currently store the network name \""
                                + n.getName() + "\".\n\n"
                                + "Renaming it here will leave those patients on the old name until\n"
                                + "they update their own profile, and they will receive no discount\n"
                                + "in the meantime.\n\nRename anyway?")) {
                    return;
                }
            }

            n.setName(name);
            n.setDiscountRate(pct / 100.0);
            insuranceService.update(n);
            refresh();
            showSuccess("\"" + name + "\" updated. Bills already issued keep their original discount.");
        }

        private void toggle() {
            InsuranceNetwork n = selected();
            if (n == null) return;
            n.setAccepted(!n.isAccepted());
            insuranceService.update(n);
            refresh();
            showSuccess("\"" + n.getName() + "\" is now "
                    + (n.isAccepted() ? "accepted; its discount applies to new bills."
                                      : "suspended; new bills will receive no discount for it."));
        }

        private void delete() {
            InsuranceNetwork n = selected();
            if (n == null) return;
            if ("None".equalsIgnoreCase(n.getName())) {
                showError(Messages.t("p.the.none.option.represents.self.paying.8f42"));
                return;
            }
            int enrolled = enrolledCount(n.getName());
            if (enrolled > 0) {
                UIHelper.warn(this, "\"" + n.getName() + "\" cannot be deleted.\n\n"
                        + enrolled + " patient record(s) are enrolled in this network.\n"
                        + "Deleting it would leave them referring to an insurer that no longer\n"
                        + "exists, and they would silently lose their discount.\n\n"
                        + "Use \"Accept / suspend\" to stop applying its discount instead.");
                showWarning("Delete refused: " + enrolled + " patient(s) are enrolled in this network.");
                return;
            }
            if (!UIHelper.confirm(this, "Delete insurance network",
                    "Permanently delete \"" + n.getName() + "\"?\n\nTHIS CANNOT BE UNDONE.")) {
                return;
            }
            insuranceService.delete(n.getNetworkId());
            refresh();
            showSuccess("\"" + n.getName() + "\" was deleted.");
        }
    }
}
