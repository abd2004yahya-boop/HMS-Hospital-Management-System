package com.hms.security;

import com.hms.model.AdminStaff;
import com.hms.model.Doctor;
import com.hms.model.MedicalManager;
import com.hms.model.Nurse;
import com.hms.model.Patient;
import com.hms.model.StaffProfile;
import com.hms.model.User;
import com.hms.service.AuditService;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The system's single authorisation decision point.
 * <p>
 * <b>The problem this class solves.</b> Until now access control was a
 * side-effect of the sidebar: {@code MainFrame} built buttons from
 * {@code user.getMenuOptions()}, so a screen a role had not named simply had no
 * button. That is <em>navigation</em>, not security. It holds only while the
 * sidebar is the sole way a panel is ever constructed, and it says nothing at
 * all if a label reaches {@link com.hms.gui.PanelFactory} by any other route - a
 * mistyped constant, a future screen that opens another screen, a restored
 * session, or a developer calling the factory directly.
 * <p>
 * <b>What changed.</b> Authorisation is now asked as a question, in one place,
 * and asked again at the point where the screen is actually built. The sidebar
 * and the factory both consult {@link #canOpen(User, String)}, so a menu and the
 * permission behind it are physically incapable of disagreeing. A denied request
 * does not construct the panel, does not throw, and is written to the audit
 * trail.
 * <p>
 * <b>Least privilege.</b> The permitted set for an account is exactly the list
 * its own role - or, for administrative staff, its {@link StaffProfile} -
 * declares. Nothing is granted implicitly, there is no "administrator sees
 * everything" branch, and membership of {@code AdminStaff} confers no privilege
 * of its own: {@code cleaner1} and {@code admin} are both {@code AdminStaff}, and
 * they share exactly three screens.
 */
public final class AccessControl {

    /**
     * The area of hospital work a screen belongs to.
     * <p>
     * This classification is not used to make the access decision - that comes
     * from the role's declared screens - but it is what lets a refusal explain
     * itself in the language of the hospital ("this is a clinical screen")
     * rather than in the language of the program, and it is the backbone of the
     * separation-of-duty matrix documented in the report.
     */
    public enum Domain {
        PERSONAL("Personal"),
        SHARED("Shared services"),
        ADMINISTRATION("System administration"),
        CLINICAL("Clinical"),
        NURSING("Nursing"),
        FINANCIAL("Financial"),
        PHARMACY("Pharmacy"),
        LABORATORY("Laboratory"),
        RADIOLOGY("Radiology"),
        WARD("Ward operations"),
        FRONT_DESK("Front desk"),
        SECURITY("Security"),
        MAINTENANCE("Maintenance"),
        HOUSEKEEPING("Housekeeping"),
        PATIENT_SELF("Patient self-service");

        private final String label;
        Domain(String label) { this.label = label; }
        public String getLabel() { return label; }
        @Override public String toString() { return label; }
    }

    /**
     * Every screen the application can open, and the area of work it belongs to.
     * A {@link LinkedHashMap} keeps the declaration order, which is the order the
     * permission matrix is printed in.
     */
    private static final Map<String, Domain> CATALOGUE = buildCatalogue();

    private static Map<String, Domain> buildCatalogue() {
        Map<String, Domain> m = new LinkedHashMap<>();

        m.put("Dashboard", Domain.PERSONAL);
        m.put("My Profile", Domain.PERSONAL);
        m.put("Notifications", Domain.SHARED);
        m.put("Hospital Assistant", Domain.SHARED);
        m.put("Hospital Overview", Domain.SHARED);

        m.put("Manage Users", Domain.ADMINISTRATION);
        m.put("Doctor Assignments", Domain.ADMINISTRATION);
        m.put("Hospital Assets", Domain.ADMINISTRATION);
        m.put("Rates & Insurance", Domain.ADMINISTRATION);
        m.put("Audit Trail", Domain.ADMINISTRATION);
        m.put("Departments", Domain.ADMINISTRATION);
        m.put("Doctor Roster", Domain.ADMINISTRATION);
        m.put("Doctor Workload", Domain.ADMINISTRATION);
        m.put("Analytical Reports", Domain.ADMINISTRATION);

        m.put("My Appointments", Domain.CLINICAL);
        m.put("Log Assessment", Domain.CLINICAL);
        m.put("Prescriptions & Feedback", Domain.CLINICAL);
        m.put("Lab / Imaging", Domain.CLINICAL);
        m.put("My Roster", Domain.CLINICAL);
        m.put("Emergency Cases", Domain.CLINICAL);

        m.put("Assigned Patients", Domain.NURSING);
        m.put("Record Vital Signs", Domain.NURSING);

        m.put("Billing", Domain.FINANCIAL);
        m.put("Financial Overview", Domain.FINANCIAL);

        m.put("Prescription Queue", Domain.PHARMACY);
        m.put("Laboratory Requests", Domain.LABORATORY);
        m.put("Lab / Imaging Requests", Domain.LABORATORY);
        m.put("Imaging Requests", Domain.RADIOLOGY);

        m.put("Ward & Beds", Domain.WARD);

        m.put("Patient Records", Domain.FRONT_DESK);
        m.put("Appointment Desk", Domain.FRONT_DESK);
        m.put("Front Desk Check-In", Domain.FRONT_DESK);
        m.put("Waiting List", Domain.FRONT_DESK);
        m.put("Support Desk", Domain.FRONT_DESK);

        m.put("Security Operations", Domain.SECURITY);
        m.put("Asset Maintenance", Domain.MAINTENANCE);
        m.put("Cleaning Tasks", Domain.HOUSEKEEPING);

        m.put("Book Appointment", Domain.PATIENT_SELF);
        m.put("Check In", Domain.PATIENT_SELF);
        m.put("My Journey", Domain.PATIENT_SELF);
        m.put("Medical History", Domain.PATIENT_SELF);
        m.put("Discharge Summary", Domain.PATIENT_SELF);
        m.put("My Caregivers", Domain.PATIENT_SELF);
        m.put("Give Feedback", Domain.PATIENT_SELF);

        return Collections.unmodifiableMap(m);
    }

    private AccessControl() { /* static utility - never instantiated */ }

    // ------------------------------------------------------------------
    // the decision
    // ------------------------------------------------------------------

    /**
     * The complete set of screens an account may open.
     *
     * @param user the signed-in account; {@code null} is permitted and yields an
     *             empty set, so a caller that has not authenticated gets nothing
     * @return an unmodifiable set - a caller cannot add to its own permissions
     */
    public static Set<String> permittedScreens(User user) {
        if (user == null) return Collections.emptySet();
        Set<String> allowed = new LinkedHashSet<>();
        String[] declared = user.getMenuOptions();
        if (declared != null) {
            for (String label : declared) {
                if (label != null && !label.trim().isEmpty()) allowed.add(label);
            }
        }
        return Collections.unmodifiableSet(allowed);
    }

    /**
     * The authorisation decision.
     *
     * @param user  the signed-in account
     * @param label the screen being requested
     * @return {@code true} only when this account's own role declares this screen
     */
    public static boolean canOpen(User user, String label) {
        if (user == null || label == null) return false;
        if (!user.isActive()) return false;
        return permittedScreens(user).contains(label);
    }

    /** @return the area of work a screen belongs to, never {@code null}. */
    public static Domain domainOf(String label) {
        Domain d = CATALOGUE.get(label);
        return d == null ? Domain.SHARED : d;
    }

    /** @return every screen the application knows about, in matrix order. */
    public static Set<String> allScreens() {
        return CATALOGUE.keySet();
    }

    // ------------------------------------------------------------------
    // describing a decision
    // ------------------------------------------------------------------

    /** The job title to show for any account, e.g. {@code "Laboratory Technician"}. */
    public static String roleTitleOf(User user) {
        if (user == null) return "Unknown";
        if (user instanceof AdminStaff) return ((AdminStaff) user).getProfile().getLabel();
        if (user instanceof MedicalManager) return "Medical Manager";
        if (user instanceof Doctor) return "Doctor";
        if (user instanceof Nurse) return "Nurse";
        if (user instanceof Patient) return "Patient";
        return user.getRole();
    }

    /**
     * A short, professional explanation of a refusal, written for the member of
     * staff reading it rather than for a developer.
     */
    public static String denialDetail(User user, String label) {
        String who = roleTitleOf(user);
        Domain domain = domainOf(label);
        return "\"" + label + "\" belongs to " + domain.getLabel().toLowerCase(java.util.Locale.ROOT)
                + ", which is outside the responsibilities of the " + who + " role.\n\n"
                + "Access is granted by job function, so each account can open only the "
                + "screens its own work requires. If you need this screen for your duties, "
                + "ask a System Administrator to review your account.\n\n"
                + "This attempt has been written to the audit trail.";
    }

    /**
     * Writes a refused request to the audit trail.
     * <p>
     * Auditing is deliberately best-effort: a failure to record the attempt must
     * never prevent the refusal itself, so any problem writing the log is
     * reported to the console and swallowed.
     */
    public static void recordDenial(User user, String label) {
        if (user == null) return;
        try {
            new AuditService().log(user, "ACCESS DENIED",
                    "Blocked attempt to open \"" + label + "\" ("
                            + domainOf(label).getLabel() + ") as " + roleTitleOf(user));
        } catch (RuntimeException ex) {
            System.err.println("[HMS] Could not record denied access to \""
                    + label + "\": " + ex.getMessage());
        }
    }
}
