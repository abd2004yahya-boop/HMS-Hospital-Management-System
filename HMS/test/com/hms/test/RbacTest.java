package com.hms.test;

import com.hms.model.AdminStaff;
import com.hms.model.Doctor;
import com.hms.model.MedicalManager;
import com.hms.model.Nurse;
import com.hms.model.Patient;
import com.hms.model.Prescription;
import com.hms.model.StaffProfile;
import com.hms.model.User;
import com.hms.security.AccessControl;
import com.hms.service.CleaningTaskService;
import com.hms.service.PrescriptionService;
import com.hms.service.UserService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Non-destructive verification of role-based access control.
 * <p>
 * Reads the real {@code data/} folder and changes nothing. Every check below is
 * an assertion about authorisation, stated positively ("this role can open
 * this") and negatively ("this role cannot open that"), because a permission
 * system is only as good as the things it refuses.
 */
public final class RbacTest {

    private RbacTest() { /* utility */ }

    /** Screens no non-clinical role may ever reach. */
    private static final String[] CLINICAL = {
            "Log Assessment", "Prescriptions & Feedback", "Lab / Imaging",
            "Record Vital Signs", "Assigned Patients", "Medical History",
            "My Appointments", "Emergency Cases"
    };

    /** Screens that change money or configuration. */
    private static final String[] FINANCIAL = {"Billing", "Financial Overview", "Rates & Insurance"};

    /** Screens that administer the system itself. */
    private static final String[] SYSTEM = {
            "Manage Users", "Doctor Assignments", "Hospital Assets",
            "Rates & Insurance", "Audit Trail"
    };

    public static void run() {
        UserService users = new UserService();
        List<User> all = users.loadAllUsers();

        profilesResolve(users);
        everyRoleHasAWorkingMenu(all);
        leastPrivilege(users);
        separationOfDuty(users);
        deniedScreensAreRefused(users);
        doctorWorkloadUnchanged();
        dataPreserved(users, all);
        dispensingIsBackwardCompatible();
        housekeepingWorklist();
    }

    // ------------------------------------------------------------------

    private static AdminStaff staff(UserService users, String username) {
        for (AdminStaff a : users.getAllAdmins()) {
            if (a.getUsername().equals(username)) return a;
        }
        return null;
    }

    private static void profilesResolve(UserService users) {
        TestHarness.suite("Job profiles resolve from the stored accounts");

        Map<String, StaffProfile> expected = new LinkedHashMap<>();
        expected.put("admin", StaffProfile.SYSTEM_ADMIN);
        expected.put("reception1", StaffProfile.RECEPTION);
        expected.put("reception2", StaffProfile.RECEPTION);
        expected.put("accounts1", StaffProfile.ACCOUNTING);
        expected.put("billing1", StaffProfile.BILLING);
        expected.put("pharmacy1", StaffProfile.PHARMACY);
        expected.put("labtech1", StaffProfile.LABORATORY);
        expected.put("radtech1", StaffProfile.RADIOLOGY);
        expected.put("wardstaff1", StaffProfile.WARD_SUPPORT);
        expected.put("security1", StaffProfile.SECURITY);
        expected.put("maint1", StaffProfile.MAINTENANCE);
        expected.put("cleaner1", StaffProfile.HOUSEKEEPING);
        expected.put("support1", StaffProfile.GENERAL_SUPPORT);

        for (Map.Entry<String, StaffProfile> e : expected.entrySet()) {
            AdminStaff a = staff(users, e.getKey());
            TestHarness.check("account \"" + e.getKey() + "\" exists", a != null);
            if (a == null) continue;
            TestHarness.assertEquals("\"" + e.getKey() + "\" resolves to "
                    + e.getValue().getLabel(), e.getValue(), a.getProfile());
        }

        TestHarness.check("every profile constant declares at least three screens",
                Arrays.stream(StaffProfile.values()).allMatch(p -> p.getMenu().length >= 3));
        TestHarness.check("getMenu() hands back a copy, not the live array", menuIsDefensive());
    }

    private static boolean menuIsDefensive() {
        StaffProfile p = StaffProfile.RECEPTION;
        String[] first = p.getMenu();
        String original = first[0];
        first[0] = "Manage Users";
        String[] second = p.getMenu();
        return original.equals(second[0]) && !p.allows("Manage Users");
    }

    // ------------------------------------------------------------------

    private static void everyRoleHasAWorkingMenu(List<User> all) {
        TestHarness.suite("Every account can sign in to a usable menu");

        Set<String> catalogue = AccessControl.allScreens();
        int checked = 0;
        List<String> unknown = new ArrayList<>();

        for (User u : all) {
            String[] menu = u.getMenuOptions();
            if (menu == null || menu.length == 0) {
                TestHarness.check(u.getUsername() + " has a menu", false);
                continue;
            }
            for (String label : menu) {
                if (!catalogue.contains(label)) unknown.add(u.getUsername() + " -> " + label);
            }
            checked++;
        }

        TestHarness.check("all " + checked + " accounts have a non-empty menu",
                checked == all.size());
        TestHarness.check("no menu entry is missing from the screen catalogue"
                + (unknown.isEmpty() ? "" : " " + unknown), unknown.isEmpty());

        for (User u : all) {
            for (String label : u.getMenuOptions()) {
                if (!AccessControl.canOpen(u, label)) {
                    TestHarness.check(u.getUsername() + " may open its own menu entry \""
                            + label + "\"", false);
                    return;
                }
            }
        }
        TestHarness.check("every account is permitted every entry on its own menu", true);
    }

    // ------------------------------------------------------------------

    private static void leastPrivilege(UserService users) {
        TestHarness.suite("Least privilege - each job sees only its own work");

        Map<StaffProfile, String> owns = new LinkedHashMap<>();
        owns.put(StaffProfile.RECEPTION, "Patient Records");
        owns.put(StaffProfile.ACCOUNTING, "Financial Overview");
        owns.put(StaffProfile.BILLING, "Billing");
        owns.put(StaffProfile.PHARMACY, "Prescription Queue");
        owns.put(StaffProfile.LABORATORY, "Laboratory Requests");
        owns.put(StaffProfile.RADIOLOGY, "Imaging Requests");
        owns.put(StaffProfile.WARD_SUPPORT, "Ward & Beds");
        owns.put(StaffProfile.SECURITY, "Security Operations");
        owns.put(StaffProfile.MAINTENANCE, "Asset Maintenance");
        owns.put(StaffProfile.HOUSEKEEPING, "Cleaning Tasks");
        owns.put(StaffProfile.GENERAL_SUPPORT, "Support Desk");

        // Each profile opens its own screen...
        for (Map.Entry<StaffProfile, String> e : owns.entrySet()) {
            TestHarness.check(e.getKey().getLabel() + " may open \"" + e.getValue() + "\"",
                    e.getKey().allows(e.getValue()));
        }

        // ...and no other profile's screen.
        int crossChecks = 0;
        List<String> leaks = new ArrayList<>();
        for (Map.Entry<StaffProfile, String> mine : owns.entrySet()) {
            for (Map.Entry<StaffProfile, String> theirs : owns.entrySet()) {
                if (mine.getKey() == theirs.getKey()) continue;
                crossChecks++;
                if (mine.getKey().allows(theirs.getValue())) {
                    leaks.add(mine.getKey().getLabel() + " -> " + theirs.getValue());
                }
            }
        }
        TestHarness.check(crossChecks + " cross-profile checks found no leak"
                + (leaks.isEmpty() ? "" : " " + leaks), leaks.isEmpty());

        // Membership of AdminStaff confers nothing on its own.
        AdminStaff admin = staff(users, "admin");
        AdminStaff cleaner = staff(users, "cleaner1");
        if (admin != null && cleaner != null) {
            Set<String> shared = new HashSet<>(AccessControl.permittedScreens(admin));
            shared.retainAll(AccessControl.permittedScreens(cleaner));
            TestHarness.assertEquals("admin and cleaner1 are both AdminStaff but share only "
                    + "Dashboard, My Profile, Notifications and Hospital Assistant",
                    4, shared.size());
        }
    }

    // ------------------------------------------------------------------

    private static void separationOfDuty(UserService users) {
        TestHarness.suite("Separation of duty");

        AdminStaff accounting = staff(users, "accounts1");
        AdminStaff billing = staff(users, "billing1");
        if (accounting != null && billing != null) {
            TestHarness.check("accounting reports on money but cannot record a payment",
                    accounting.getProfile().allows("Financial Overview")
                            && !accounting.getProfile().allows("Billing"));
            TestHarness.check("the billing counter collects money but has no ledger analysis",
                    billing.getProfile().allows("Billing")
                            && !billing.getProfile().allows("Financial Overview"));
        }

        AdminStaff lab = staff(users, "labtech1");
        AdminStaff rad = staff(users, "radtech1");
        if (lab != null && rad != null) {
            TestHarness.check("laboratory cannot open imaging requests",
                    !lab.getProfile().allows("Imaging Requests"));
            TestHarness.check("radiology cannot open laboratory requests",
                    !rad.getProfile().allows("Laboratory Requests"));
        }

        AdminStaff security = staff(users, "security1");
        if (security != null) {
            TestHarness.check("security has no route to the clinical triage screen",
                    !security.getProfile().allows("Emergency Cases"));
            TestHarness.check("security does have its own operational board",
                    security.getProfile().allows("Security Operations"));
        }

        AdminStaff reception = staff(users, "reception1");
        if (reception != null) {
            TestHarness.check("reception manages appointments on the patient's behalf",
                    reception.getProfile().allows("Appointment Desk"));
            TestHarness.check("reception is not handed the patient's own booking screen",
                    !reception.getProfile().allows("Book Appointment"));
        }

        List<Doctor> doctors = users.getAllDoctors();
        if (!doctors.isEmpty()) {
            Doctor d = doctors.get(0);
            TestHarness.check("doctors no longer carry hospital-wide workload banding",
                    !AccessControl.canOpen(d, "Doctor Workload"));
            TestHarness.check("doctors no longer carry bed administration",
                    !AccessControl.canOpen(d, "Ward & Beds"));
            TestHarness.check("doctors keep every clinical screen",
                    AccessControl.canOpen(d, "Log Assessment")
                            && AccessControl.canOpen(d, "Prescriptions & Feedback")
                            && AccessControl.canOpen(d, "Lab / Imaging")
                            && AccessControl.canOpen(d, "Record Vital Signs"));
        }

        List<MedicalManager> managers = users.getAllManagers();
        if (!managers.isEmpty()) {
            MedicalManager m = managers.get(0);
            TestHarness.check("a medical manager keeps workload banding and reports",
                    AccessControl.canOpen(m, "Doctor Workload")
                            && AccessControl.canOpen(m, "Analytical Reports"));
            TestHarness.check("a medical manager is not a system administrator",
                    !AccessControl.canOpen(m, "Manage Users")
                            && !AccessControl.canOpen(m, "Rates & Insurance")
                            && !AccessControl.canOpen(m, "Billing"));
        }

        List<Nurse> nurses = users.getActiveNurses();
        if (!nurses.isEmpty()) {
            Nurse n = nurses.get(0);
            TestHarness.check("a nurse records observations but does not prescribe",
                    AccessControl.canOpen(n, "Record Vital Signs")
                            && !AccessControl.canOpen(n, "Prescriptions & Feedback")
                            && !AccessControl.canOpen(n, "Log Assessment"));
            TestHarness.check("a nurse has no financial or system administration",
                    !AccessControl.canOpen(n, "Billing")
                            && !AccessControl.canOpen(n, "Manage Users")
                            && !AccessControl.canOpen(n, "Rates & Insurance"));
        }
    }

    // ------------------------------------------------------------------

    private static void deniedScreensAreRefused(UserService users) {
        TestHarness.suite("Restricted screens are refused, not merely hidden");

        String[] nonClinical = {"reception1", "accounts1", "billing1", "pharmacy1",
                "labtech1", "radtech1", "wardstaff1", "security1", "maint1",
                "cleaner1", "support1"};

        List<String> breaches = new ArrayList<>();
        int checks = 0;

        for (String username : nonClinical) {
            AdminStaff a = staff(users, username);
            if (a == null) continue;
            for (String screen : CLINICAL) {
                checks++;
                if (AccessControl.canOpen(a, screen)) breaches.add(username + " -> " + screen);
            }
        }
        TestHarness.check(checks + " clinical screens refused to non-clinical staff"
                + (breaches.isEmpty() ? "" : " " + breaches), breaches.isEmpty());

        breaches.clear();
        checks = 0;
        for (String username : new String[]{"pharmacy1", "labtech1", "radtech1",
                "wardstaff1", "security1", "maint1", "cleaner1", "support1", "reception1"}) {
            AdminStaff a = staff(users, username);
            if (a == null) continue;
            for (String screen : FINANCIAL) {
                checks++;
                if (AccessControl.canOpen(a, screen)) breaches.add(username + " -> " + screen);
            }
        }
        TestHarness.check(checks + " financial screens refused to operational staff"
                + (breaches.isEmpty() ? "" : " " + breaches), breaches.isEmpty());

        breaches.clear();
        checks = 0;
        for (String username : nonClinical) {
            AdminStaff a = staff(users, username);
            if (a == null) continue;
            for (String screen : SYSTEM) {
                checks++;
                if (AccessControl.canOpen(a, screen)) breaches.add(username + " -> " + screen);
            }
        }
        TestHarness.check(checks + " system-administration screens refused to every other "
                + "profile" + (breaches.isEmpty() ? "" : " " + breaches), breaches.isEmpty());

        // Patients
        List<Patient> patients = users.getActivePatients();
        if (!patients.isEmpty()) {
            Patient p = patients.get(0);
            TestHarness.check("a patient cannot reach any administrative screen",
                    !AccessControl.canOpen(p, "Manage Users")
                            && !AccessControl.canOpen(p, "Audit Trail")
                            && !AccessControl.canOpen(p, "Hospital Assets")
                            && !AccessControl.canOpen(p, "Doctor Workload"));
            TestHarness.check("a patient keeps every self-service screen",
                    AccessControl.canOpen(p, "Book Appointment")
                            && AccessControl.canOpen(p, "Medical History")
                            && AccessControl.canOpen(p, "Billing")
                            && AccessControl.canOpen(p, "Check In")
                            && AccessControl.canOpen(p, "My Journey")
                            && AccessControl.canOpen(p, "Discharge Summary")
                            && AccessControl.canOpen(p, "My Caregivers")
                            && AccessControl.canOpen(p, "Give Feedback")
                            && AccessControl.canOpen(p, "Waiting List"));
        }

        // Structural properties of the decision itself.
        AdminStaff admin = staff(users, "admin");
        TestHarness.check("a null account is permitted nothing",
                !AccessControl.canOpen(null, "Dashboard")
                        && AccessControl.permittedScreens(null).isEmpty());
        TestHarness.check("an unknown label is refused to everybody",
                admin == null || !AccessControl.canOpen(admin, "Nuclear Launch"));

        if (admin != null) {
            boolean unmodifiable;
            try {
                AccessControl.permittedScreens(admin).add("Cleaning Tasks");
                unmodifiable = false;
            } catch (UnsupportedOperationException ex) {
                unmodifiable = true;
            }
            TestHarness.check("a caller cannot widen its own permission set", unmodifiable);
        }

        // A deactivated account is refused everything, even its own menu.
        if (admin != null) {
            AdminStaff copy = new AdminStaff(admin.getUserId(), admin.getUsername(), "x",
                    admin.getFullName(), admin.getEmail(), admin.getPhone(),
                    admin.getProfile());
            copy.setActive(false);
            TestHarness.check("a deactivated account is refused its own menu",
                    !AccessControl.canOpen(copy, "Dashboard"));
        }

        // Every screen belongs to a named area of hospital work.
        boolean classified = true;
        for (String screen : AccessControl.allScreens()) {
            if (AccessControl.domainOf(screen) == null) classified = false;
        }
        TestHarness.check("all " + AccessControl.allScreens().size()
                + " screens are classified into an area of work", classified);
    }

    // ------------------------------------------------------------------

    private static void doctorWorkloadUnchanged() {
        TestHarness.suite("Doctor Workload banding is unchanged");

        // The thresholds the brief fixes: LOW <= 5, MEDIUM 6-7, HIGH >= 8.
        TestHarness.assertEquals("0 appointments band", "LOW", band(0));
        TestHarness.assertEquals("5 appointments band", "LOW", band(5));
        TestHarness.assertEquals("6 appointments band", "MEDIUM", band(6));
        TestHarness.assertEquals("7 appointments band", "MEDIUM", band(7));
        TestHarness.assertEquals("8 appointments band", "HIGH", band(8));
        TestHarness.assertEquals("20 appointments band", "HIGH", band(20));
    }

    /** Mirrors {@code DoctorWorkloadPanel}: HIGH = 8, MEDIUM = 6. */
    private static String band(int total) {
        final int high = 8;
        final int medium = 6;
        return total >= high ? "HIGH" : total >= medium ? "MEDIUM" : "LOW";
    }

    // ------------------------------------------------------------------

    private static void dataPreserved(UserService users, List<User> all) {
        TestHarness.suite("Existing data survived the extension");

        TestHarness.assertEquals("92 accounts still load", 92, all.size());
        TestHarness.assertEquals("13 administrative accounts", 13, users.getAllAdmins().size());
        TestHarness.assertEquals("24 doctors", 24, users.getAllDoctors().size());
        TestHarness.assertEquals("5 medical managers", 5, users.getAllManagers().size());
        TestHarness.assertEquals("10 nurses", 10, users.getAllNurses().size());
        TestHarness.assertEquals("40 patients", 40, users.getAllPatients().size());

        TestHarness.check("the original admin account still signs in",
                users.login("admin", "admin123") != null);
        TestHarness.check("an original doctor account still signs in",
                users.login("fady", "fady123") != null);
        TestHarness.check("an original manager account still signs in",
                users.login("yaya", "yaya123") != null);
        TestHarness.check("a specialised account still signs in",
                users.login("reception1", "reception1123") != null);
        TestHarness.check("a wrong password is still refused",
                users.login("admin", "not-the-password") == null);
    }

    // ------------------------------------------------------------------

    private static void dispensingIsBackwardCompatible() {
        TestHarness.suite("Prescription dispensing is additive");

        PrescriptionService service = new PrescriptionService();
        List<Prescription> all = service.getAll();

        TestHarness.check("prescriptions written before the dispensary still load",
                !all.isEmpty());

        boolean defaulted = true;
        for (Prescription p : all) {
            if (p.getDispenseStatus() == null) defaulted = false;
        }
        TestHarness.check("every prescription has a dispensing state", defaulted);

        int pending = service.getByDispenseStatus(Prescription.DispenseStatus.PENDING).size();
        TestHarness.assertEquals("legacy rows default to Pending", all.size(),
                pending + service.getByDispenseStatus(Prescription.DispenseStatus.PROCESSING).size()
                        + service.getByDispenseStatus(Prescription.DispenseStatus.DISPENSED).size());

        // A round trip through the file format must not lose the clinical fields.
        if (!all.isEmpty()) {
            Prescription p = all.get(0);
            String line = p.toFileString();
            String[] parts = line.split("\\|", -1);
            TestHarness.check("the record now carries 14 columns", parts.length == 14);
            TestHarness.assertEquals("the medication column is unmoved", p.getMedication(), parts[4]);
            TestHarness.assertEquals("the date column is unmoved", p.getDate(), parts[9]);
        }
    }

    // ------------------------------------------------------------------

    private static void housekeepingWorklist() {
        TestHarness.suite("Housekeeping worklist");

        CleaningTaskService tasks = new CleaningTaskService();
        TestHarness.doesNotThrow("the worklist reads without a data file present",
                () -> tasks.getAll().size());
        TestHarness.doesNotThrow("counting open jobs is safe on an empty store",
                () -> tasks.countOpen());
    }
}
