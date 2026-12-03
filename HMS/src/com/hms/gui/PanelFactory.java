package com.hms.gui;
 
import com.hms.gui.panels.AssignedPatientsPanel;
import com.hms.gui.panels.AuditTrailPanel;
import com.hms.gui.panels.CaregiverPanel;
import com.hms.gui.panels.ChatbotPanel;
import com.hms.gui.panels.CheckInPanel;
import com.hms.gui.panels.DischargeSummaryPanel;
import com.hms.gui.panels.DoctorWorkloadPanel;
import com.hms.gui.panels.EmergencyTriagePanel;
import com.hms.gui.panels.HospitalOverviewPanel;
import com.hms.gui.panels.NotificationCentrePanel;
import com.hms.gui.panels.NurseDashboardPanel;
import com.hms.gui.panels.PatientJourneyPanel;
import com.hms.gui.panels.RecordVitalsPanel;
import com.hms.gui.panels.WaitingListPanel;
import com.hms.gui.panels.WardBedPanel;
import com.hms.gui.panels.AdminBillingPanel;
import com.hms.gui.panels.AdminDashboardPanel;
import com.hms.gui.panels.AdminLabRequestsPanel;
import com.hms.gui.panels.BookAppointmentPanel;
import com.hms.gui.panels.ConfigureRatesPanel;
import com.hms.gui.panels.DoctorAppointmentsPanel;
import com.hms.gui.panels.DoctorAssignmentsPanel;
import com.hms.gui.panels.DoctorDashboardPanel;
import com.hms.gui.panels.DoctorLabRequestPanel;
import com.hms.gui.panels.DoctorPrescriptionsPanel;
import com.hms.gui.panels.DoctorRosterPanel;
import com.hms.gui.panels.DoctorRosterViewPanel;
import com.hms.gui.panels.GiveFeedbackPanel;
import com.hms.gui.panels.LogAssessmentPanel;
import com.hms.gui.panels.ManageDepartmentsPanel;
import com.hms.gui.panels.ManageUsersPanel;
import com.hms.gui.panels.ManageWardsPanel;
import com.hms.gui.panels.ManagerDashboardPanel;
import com.hms.gui.panels.MedicalHistoryPanel;
import com.hms.gui.panels.PatientBillingPanel;
import com.hms.gui.panels.PatientDashboardPanel;
import com.hms.gui.panels.ProfilePanel;
import com.hms.gui.panels.ReportsPanel;
import com.hms.gui.panels.AccountingOverviewPanel;
import com.hms.gui.panels.AssetMaintenancePanel;
import com.hms.gui.panels.DiagnosticWorkbenchPanel;
import com.hms.gui.panels.HousekeepingPanel;
import com.hms.gui.panels.PharmacyQueuePanel;
import com.hms.gui.panels.ReceptionAppointmentsPanel;
import com.hms.gui.panels.ReceptionCheckInPanel;
import com.hms.gui.panels.ReceptionPatientsPanel;
import com.hms.gui.panels.SecurityOperationsPanel;
import com.hms.gui.panels.StaffDashboardPanel;
import com.hms.gui.panels.SupportDeskPanel;
import com.hms.gui.theme.UIComponents;
import com.hms.i18n.Messages;
import com.hms.model.AdminStaff;
import com.hms.model.Doctor;
import com.hms.model.MedicalManager;
import com.hms.model.Nurse;
import com.hms.model.Patient;
import com.hms.model.StaffProfile;
import com.hms.model.User;
import com.hms.security.AccessControl;
 
import javax.swing.JComponent;
 
/**
* Turns a menu label into the screen that serves it - and is the point at which
* access is actually enforced.
* <p>
* <b>Why the check lives here.</b> It used to be true that a role could not
* reach a screen it had not named, because {@code MainFrame} built its buttons
* from {@code user.getMenuOptions()} and there was therefore no button to press.
* That is a property of the sidebar, not of the system: it holds only while the
* sidebar is the one and only thing that ever asks for a panel. This factory is
* the single place every screen in the application is constructed, which makes
* it the only place where an authorisation check cannot be bypassed. So
* {@link #create(String, User)} now asks {@link AccessControl} before it builds
* anything, whatever route the request arrived by.
* <p>
* A refused request behaves the way a refusal should: the panel is never
* constructed, no exception is thrown, the member of staff is shown a
* professional explanation in the application's own style, and the attempt is
* written to the audit trail where the System Administrator and the security
* desk can both see it.
* <p>
* OOP CONCEPT - POLYMORPHISM: the {@code user} parameter is declared as the
* abstract supertype {@code User}, and the correct family of screens is chosen
* from its runtime class; for administrative staff the choice is refined further
* by the account's {@link StaffProfile}.
*/
public final class PanelFactory {
 
    private PanelFactory() { /* static factory - never instantiated */ }
 
    /**
     * A small glyph shown beside each navigation label. Only characters from the
     * widely-supported Geometric Shapes and Dingbats blocks are used, so the
     * sidebar renders correctly with the default Windows and Linux sans-serif
     * fonts rather than showing missing-glyph boxes.
     */
    public static String iconFor(String label) {
        switch (label) {
            case "Dashboard":                return "\u25A0"; // filled square
            case "My Profile":               return "\u25CF"; // filled circle
            case "Manage Users":             return "\u25C6"; // filled diamond
            case "Doctor Assignments":       return "\u25B6"; // right triangle
            case "Hospital Assets":          return "\u271A"; // heavy cross
            case "Rates & Insurance":        return "\u25B2"; // up triangle
            case "Lab / Imaging Requests":   return "\u25D0"; // half circle
            case "Lab / Imaging":            return "\u25D0";
            case "Billing":                  return "\u25A4"; // squared fill
            case "Departments":              return "\u25A6";
            case "Doctor Roster":            return "\u25A5";
            case "My Roster":                return "\u25A5";
            case "Analytical Reports":       return "\u25A7";
            case "My Appointments":          return "\u25A3";
            case "Log Assessment":           return "\u270E"; // pencil
            case "Prescriptions & Feedback": return "\u2714"; // check mark
            case "Book Appointment":         return "\u25A3";
            case "Medical History":          return "\u25A8";
            case "Give Feedback":            return "\u2605"; // star
            case "Hospital Overview":        return "\u25A0";
            case "Emergency Cases":          return "\u26A0"; // warning sign
            case "Ward & Beds":              return "\u25A6";
            case "Notifications":            return "\u2709"; // envelope
            case "Hospital Assistant":       return "\u263A"; // smiling face
            case "Audit Trail":              return "\u25A7";
            case "Doctor Workload":          return "\u25A5";
            case "Record Vital Signs":       return "\u2665"; // heart
            case "Assigned Patients":        return "\u25CF";
            case "Check In":                 return "\u25A3";
            case "My Journey":               return "\u25B6";
            case "Waiting List":             return "\u25D0";
            case "My Caregivers":            return "\u25CB";
            case "Discharge Summary":        return "\u25A8";
            case "Patient Records":          return "\u25CF";
            case "Appointment Desk":         return "\u25A3";
            case "Front Desk Check-In":      return "\u25B6";
            case "Financial Overview":       return "\u25A4";
            case "Prescription Queue":       return "\u2714";
            case "Laboratory Requests":      return "\u25D0";
            case "Imaging Requests":         return "\u25D1";
            case "Security Operations":      return "\u26A0";
            case "Asset Maintenance":        return "\u271A";
            case "Cleaning Tasks":           return "\u25A6";
            case "Support Desk":             return "\u263A";
            default:                         return "\u25AA";
        }
    }
 
    /**
     * Builds the screen for one navigation label.
     *
     * @param label the menu entry, guaranteed to have come from {@code user.getMenuOptions()}
     * @param user  the signed-in account
     * @return the screen, or a friendly placeholder if the pairing is not valid
     */
    public static JComponent create(String label, User user) {
        // THE AUTHORISATION CHECK. Nothing below this line runs for a request
        // this account is not entitled to make, regardless of how the request
        // reached the factory.
        if (!AccessControl.canOpen(user, label)) {
            AccessControl.recordDenial(user, label);
            return accessDenied(user, label);
        }
 
        if (user instanceof AdminStaff) {
            return createForStaff(label, (AdminStaff) user);
        }
        if (user instanceof MedicalManager) {
            MedicalManager manager = (MedicalManager) user;
            switch (label) {
                case "Dashboard":          return new ManagerDashboardPanel(manager);
                case "My Profile":         return new ProfilePanel(manager);
                case "Departments":        return new ManageDepartmentsPanel(manager);
                case "Doctor Roster":      return new DoctorRosterPanel(manager);
                case "Analytical Reports": return new ReportsPanel();
                case "Doctor Workload":    return new DoctorWorkloadPanel(user);
                case "Audit Trail":        return new AuditTrailPanel(user);
                case "Hospital Overview":      return new HospitalOverviewPanel(user);
                case "Emergency Cases":        return new EmergencyTriagePanel(user);
                case "Ward & Beds":            return new WardBedPanel(user);
                case "Notifications":          return new NotificationCentrePanel(user);
                case "Hospital Assistant":     return new ChatbotPanel(user);
                default:                   return notAvailable(label);
            }
        }
        if (user instanceof Doctor) {
            Doctor doctor = (Doctor) user;
            switch (label) {
                case "Dashboard":                return new DoctorDashboardPanel(doctor);
                case "My Profile":               return new ProfilePanel(doctor);
                case "My Appointments":          return new DoctorAppointmentsPanel(doctor);
                case "Log Assessment":           return new LogAssessmentPanel(doctor);
                case "Prescriptions & Feedback": return new DoctorPrescriptionsPanel(doctor);
                case "Lab / Imaging":            return new DoctorLabRequestPanel(doctor);
                case "My Roster":                return new DoctorRosterViewPanel(doctor);
                case "Record Vital Signs":       return new RecordVitalsPanel(user);
                case "Doctor Workload":          return new DoctorWorkloadPanel(user);
                case "Hospital Overview":      return new HospitalOverviewPanel(user);
                case "Emergency Cases":        return new EmergencyTriagePanel(user);
                case "Ward & Beds":            return new WardBedPanel(user);
                case "Notifications":          return new NotificationCentrePanel(user);
                case "Hospital Assistant":     return new ChatbotPanel(user);
                default:                         return notAvailable(label);
            }
        }
        if (user instanceof Nurse) {
            Nurse nurse = (Nurse) user;
            switch (label) {
                case "Dashboard":              return new NurseDashboardPanel(nurse);
                case "My Profile":             return new ProfilePanel(nurse);
                case "Assigned Patients":      return new AssignedPatientsPanel(nurse);
                case "Record Vital Signs":     return new RecordVitalsPanel(user);
                case "Hospital Overview":      return new HospitalOverviewPanel(user);
                case "Emergency Cases":        return new EmergencyTriagePanel(user);
                case "Ward & Beds":            return new WardBedPanel(user);
                case "Notifications":          return new NotificationCentrePanel(user);
                case "Hospital Assistant":     return new ChatbotPanel(user);
                default:                       return notAvailable(label);
            }
        }
        if (user instanceof Patient) {
            Patient patient = (Patient) user;
            switch (label) {
                case "Dashboard":        return new PatientDashboardPanel(patient);
                case "My Profile":       return new ProfilePanel(patient);
                case "Book Appointment": return new BookAppointmentPanel(patient);
                case "Medical History":  return new MedicalHistoryPanel(patient);
                case "Billing":          return new PatientBillingPanel(patient);
                case "Give Feedback":    return new GiveFeedbackPanel(patient);
                case "Check In":         return new CheckInPanel(patient);
                case "My Journey":       return new PatientJourneyPanel(patient);
                case "Waiting List":     return new WaitingListPanel(user);
                case "My Caregivers":    return new CaregiverPanel(patient);
                case "Discharge Summary": return new DischargeSummaryPanel(patient);
                case "Notifications":    return new NotificationCentrePanel(user);
                case "Hospital Assistant": return new ChatbotPanel(user);
                default:                 return notAvailable(label);
            }
        }
        return notAvailable(label);
    }
 
    /**
     * The screens available to administrative staff, refined by job profile.
     * <p>
     * Several labels are shared - every profile has a dashboard and a profile
     * page - and a few map to a different screen depending on the job, which is
     * the point: "Dashboard" means the system overview for an administrator and
     * the day's dispensing queue for the pharmacy. Reaching this method at all
     * means the account is already entitled to the label, so what remains is
     * choosing which implementation serves it.
     */
    private static JComponent createForStaff(String label, AdminStaff admin) {
        StaffProfile profile = admin.getProfile();
 
        switch (label) {
            // ---- shared by every administrative profile ----
            case "Dashboard":
                return profile == StaffProfile.SYSTEM_ADMIN
                        ? new AdminDashboardPanel()
                        : new StaffDashboardPanel(admin);
            case "My Profile":             return new ProfilePanel(admin);
            case "Notifications":          return new NotificationCentrePanel(admin);
            case "Hospital Assistant":     return new ChatbotPanel(admin);
 
            // ---- system administration ----
            case "Manage Users":           return new ManageUsersPanel();
            case "Doctor Assignments":     return new DoctorAssignmentsPanel();
            case "Hospital Assets":        return new ManageWardsPanel();
            case "Rates & Insurance":      return new ConfigureRatesPanel();
            case "Lab / Imaging Requests": return new AdminLabRequestsPanel();
            case "Audit Trail":            return new AuditTrailPanel(admin);
            case "Doctor Workload":        return new DoctorWorkloadPanel(admin);
            case "Hospital Overview":      return new HospitalOverviewPanel(admin);
            case "Emergency Cases":        return new EmergencyTriagePanel(admin);
 
            // ---- front desk ----
            case "Patient Records":        return new ReceptionPatientsPanel(admin);
            case "Appointment Desk":       return new ReceptionAppointmentsPanel(admin);
            case "Front Desk Check-In":    return new ReceptionCheckInPanel(admin);
            case "Waiting List":           return new WaitingListPanel(admin);
 
            // ---- finance ----
            case "Billing":                return new AdminBillingPanel();
            case "Financial Overview":     return new AccountingOverviewPanel(admin);
            case "Analytical Reports":     return new ReportsPanel();
 
            // ---- dispensary and diagnostics ----
            case "Prescription Queue":     return new PharmacyQueuePanel(admin);
            case "Laboratory Requests":
                return new DiagnosticWorkbenchPanel(admin,
                        DiagnosticWorkbenchPanel.Discipline.LABORATORY);
            case "Imaging Requests":
                return new DiagnosticWorkbenchPanel(admin,
                        DiagnosticWorkbenchPanel.Discipline.RADIOLOGY);
 
            // ---- operations ----
            case "Ward & Beds":            return new WardBedPanel(admin);
            case "Security Operations":    return new SecurityOperationsPanel(admin);
            case "Asset Maintenance":      return new AssetMaintenancePanel(admin);
            case "Cleaning Tasks":         return new HousekeepingPanel(admin);
            case "Support Desk":           return new SupportDeskPanel(admin);
 
            default:                       return notAvailable(label);
        }
    }
 
    /**
     * The screen shown when an account asks for something it is not entitled to.
     * It names the screen, says which area of the hospital it belongs to and why
     * that is outside this role, and tells the user the attempt was logged -
     * a professional refusal rather than a blank page or a stack trace.
     * <p>
     * Public so that the handful of panels which repeat the check in their own
     * constructor can present the identical refusal rather than inventing a
     * second one; see {@link com.hms.gui.panels.DoctorWorkloadPanel}.
     */
    public static JComponent accessDenied(User user, String label) {
        return UIComponents.emptyState(
                Messages.t("access.denied.headline"),
                AccessControl.denialDetail(user, label).replace("\n\n", "<br><br>"));
    }
 
    private static JComponent notAvailable(String label) {
        return UIComponents.emptyState("\"" + label + "\" is not available for your role",
                "Your account does not have permission to open this screen. "
                        + "Please choose another item from the menu on the left.");
    }
}