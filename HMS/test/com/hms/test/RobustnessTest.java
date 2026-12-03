package com.hms.test;

import com.hms.model.Appointment;
import com.hms.model.MedicalGrade;
import com.hms.model.User;
import com.hms.model.Ward;
import com.hms.report.Report;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.AssessmentTypeService;
import com.hms.service.BillingService;
import com.hms.service.DepartmentService;
import com.hms.service.FeedbackService;
import com.hms.service.InsuranceNetworkService;
import com.hms.service.LabRequestService;
import com.hms.service.PrescriptionService;
import com.hms.service.ReportService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.service.WardService;
import com.hms.util.Validator;

import static com.hms.test.TestHarness.check;
import static com.hms.test.TestHarness.doesNotThrow;
import static com.hms.test.TestHarness.assertEquals;
import static com.hms.test.TestHarness.suite;

/**
 * Exercises the assignment's "the system must run continuously" requirement.
 * Every service is pointed first at a completely empty data folder, then at a
 * folder full of deliberately corrupt records: truncated rows, non-numeric
 * numbers, unknown enum values, blank lines, stray delimiters and noise.
 * Nothing may throw; the services must skip what they cannot read.
 */
public class RobustnessTest {

    public static void run() {
        emptyDataFolder();
        corruptDataFiles();
        validation();
        gradingBoundaries();
    }

    private static void emptyDataFolder() {
        suite("Cold start on a completely empty data/ folder");
        TestHarness.clearDataFolder();

        doesNotThrow("UserService reads an empty folder", () -> new UserService().getAll());
        doesNotThrow("DepartmentService reads an empty folder", () -> new DepartmentService().getAll());
        doesNotThrow("AssessmentTypeService reads an empty folder", () -> new AssessmentTypeService().getAll());
        doesNotThrow("WardService reads an empty folder", () -> new WardService().getAll());
        doesNotThrow("RosterService reads an empty folder", () -> new RosterService().getAll());
        doesNotThrow("AppointmentService reads an empty folder", () -> new AppointmentService().getAll());
        doesNotThrow("AssessmentService reads an empty folder", () -> new AssessmentService().getAll());
        doesNotThrow("BillingService reads an empty folder", () -> new BillingService().getAll());
        doesNotThrow("PrescriptionService reads an empty folder", () -> new PrescriptionService().getAll());
        doesNotThrow("LabRequestService reads an empty folder", () -> new LabRequestService().getAll());
        doesNotThrow("FeedbackService reads an empty folder", () -> new FeedbackService().getAll());
        doesNotThrow("InsuranceNetworkService reads an empty folder", () -> new InsuranceNetworkService().getAll());

        assertEquals("No users exist yet", 0, new UserService().count());
        check("Login against an empty system returns null rather than throwing",
                new UserService().login("nobody", "nothing") == null);
        check("Looking up a missing id returns null", new UserService().findById("U999") == null);
        check("Deleting a missing id reports false", !new DepartmentService().delete("D999"));
        check("Name lookups degrade gracefully", "-".equals(new UserService().nameOf("")));

        for (Report report : new ReportService().getAvailableReports()) {
            doesNotThrow("Report \"" + report.getTitle() + "\" renders with no data", report::generate);
        }
        check("An empty report still has its header",
                new ReportService().generateHospitalReport().contains("APU MEDICAL CENTRE"));

        assertEquals("No slots without a roster", 0,
                new AppointmentService().availableSlotsFor("U003", "2030-01-07").size());

        UserService users = new UserService();
        users.seedDefaultAdminIfEmpty();
        assertEquals("The default admin is seeded exactly once", 1, users.count());
        users.seedDefaultAdminIfEmpty();
        assertEquals("Seeding again does not duplicate the admin", 1, users.count());
        check("The seeded admin can sign in", users.login("admin", "admin123") != null);
    }

    private static void corruptDataFiles() {
        suite("Corrupt, truncated and hand-edited data files");
        TestHarness.clearDataFolder();

        TestHarness.corrupt("users.txt",
                "U001|AdminStaff|admin|admin123|Good Admin|a@x.com|+60123456789|true\n"
                        + "\n"
                        + "# a comment line a marker might add\n"
                        + "U002|Doctor|short|row\n"
                        + "U003|Doctor|doc|doc123|Good Doctor|d@x.com|+60123456780|true|D001|Cardiology|U099\n"
                        + "U004|UnknownRole|weird|pw|Odd User|o@x.com|+60123456781|true\n"
                        + "||||||||\n"
                        + "  binary noise \n");

        TestHarness.corrupt("wards.txt",
                "W001|Room 1|CONSULTATION_ROOM|1|true|Block A\n"
                        + "W002|Bad Capacity|LAB|not-a-number|true|Block D\n"
                        + "W003|Unknown Type|TELEPORTER|2|true|Block Z\n"
                        + "W004|Missing fields|LAB\n");

        TestHarness.corrupt("appointments.txt",
                "AP001|U005|U003|2030-01-07|09:00|CONFIRMED|W001|Fine row\n"
                        + "AP002|U005|U003|2030-01-08|10:00|NOT_A_STATUS|W001|Bad enum\n"
                        + "AP003|too|few|fields\n");

        TestHarness.corrupt("billing.txt",
                "B001|U005|A001|200.0|50.0|50.0|200.0|MediShield|C - Moderate|PAID|2026-01-15|2026-01-20\n"
                        + "B002|U005|A002|abc|50.0|50.0|200.0|None|A - Normal|UNPAID|2026-01-15|\n"
                        + "B003|U005|A003|100.0|0.0|0.0|100.0|None|A - Normal|WEIRD_STATUS|2026-01-15|\n");

        TestHarness.corrupt("assessments.txt",
                "A001|U005|U003|AT001|AP001|2026-01-15|58|C_MODERATE|BP: 140/90||Notes here|Diagnosis here\n"
                        + "A002|U005|U003|AT001|AP001|2026-01-15|NOT_A_NUMBER|C_MODERATE|BP||Notes|Diagnosis\n"
                        + "A003|truncated\n");

        TestHarness.corrupt("roster.txt",
                "U003|Monday|MORNING\nU003|Tuesday|SUPER_SHIFT\nU003|Wednesday\n");

        TestHarness.corrupt("feedback.txt",
                "F001|U005|U003|AP001|5|4|Great|2026-01-16\n"
                        + "F002|U005|U003|AP002|five|4|Bad number|2026-01-16\n");

        TestHarness.corrupt("insurance.txt", "IN001|None|0.0|true\nIN002|Broken|not-a-rate|true\n");

        TestHarness.corrupt("labrequests.txt",
                "LR001|U003|U005|A001|XRAY|Question|COMPLETED|2026-01-15|W003|Result here|2026-01-16\n"
                        + "LR002|U003|U005|A001|SOMETHING_ELSE|Q|PENDING|2026-01-15|||\n");

        TestHarness.corrupt("prescriptions.txt",
                "PR001|A001|U005|U003|Med|1 mg|Once daily|30|Notes|2026-01-15\n"
                        + "PR002|A001|U005|U003|Med|1 mg|Once daily|many|Notes|2026-01-15\n");

        TestHarness.corrupt("departments.txt", "D001|Cardiology|Heart care|U002\nD002|Broken\n");
        TestHarness.corrupt("assessmenttypes.txt",
                "AT001|Consult|D001|220.0|30\nAT002|Broken|D001|not-a-cost|30\n");

        doesNotThrow("UserService survives a corrupt users.txt", () -> new UserService().getAll());
        doesNotThrow("WardService survives a corrupt wards.txt", () -> new WardService().getAll());
        doesNotThrow("AppointmentService survives corrupt appointments", () -> new AppointmentService().getAll());
        doesNotThrow("BillingService survives corrupt billing", () -> new BillingService().getAll());
        doesNotThrow("AssessmentService survives corrupt assessments", () -> new AssessmentService().getAll());
        doesNotThrow("RosterService survives a corrupt roster", () -> new RosterService().getAll());
        doesNotThrow("FeedbackService survives corrupt feedback", () -> new FeedbackService().getAll());
        doesNotThrow("InsuranceNetworkService survives corrupt insurance", () -> new InsuranceNetworkService().getAll());
        doesNotThrow("LabRequestService survives corrupt lab requests", () -> new LabRequestService().getAll());
        doesNotThrow("PrescriptionService survives corrupt prescriptions", () -> new PrescriptionService().getAll());
        doesNotThrow("DepartmentService survives corrupt departments", () -> new DepartmentService().getAll());
        doesNotThrow("AssessmentTypeService survives corrupt types", () -> new AssessmentTypeService().getAll());

        UserService users = new UserService();
        check("The valid admin row is still loaded", users.findById("U001") != null);
        check("The valid doctor row is still loaded", users.findById("U003") != null);
        check("The short/truncated user row is skipped", users.findById("U002") == null);
        check("An unknown role is loaded rather than lost", users.findById("U004") != null);
        assertEquals("Blank lines, comments and noise are ignored", 4, users.count());

        // Documented leniency: a row whose *category* is unrecognised is kept and
        // defaulted, so an asset is never silently lost from the inventory and Admin
        // can correct its category. A row that is truncated, or whose capacity is not
        // a number, cannot be trusted at all and is skipped.
        WardService wardService = new WardService();
        assertEquals("Truncated and non-numeric ward rows are skipped", 2, wardService.count());
        check("The valid ward row loaded", wardService.findById("W001") != null);
        check("The unknown-category row is kept rather than lost",
                wardService.findById("W003") != null);
        assertEquals("...and its category is defaulted to a safe value",
                Ward.AssetType.CONSULTATION_ROOM, wardService.findById("W003").getType());
        check("The non-numeric capacity row is skipped", wardService.findById("W002") == null);
        check("The truncated row is skipped", wardService.findById("W004") == null);
        // Same principle: an unreadable status must never make a patient's booking
        // vanish, so it falls back to PENDING for a human to resolve.
        AppointmentService appointmentService = new AppointmentService();
        assertEquals("The truncated appointment row is skipped", 2, appointmentService.count());
        assertEquals("A valid status is preserved", Appointment.Status.CONFIRMED,
                appointmentService.findById("AP001").getStatus());
        check("A booking with an unreadable status is kept, not lost",
                appointmentService.findById("AP002") != null);
        assertEquals("...and falls back to awaiting confirmation", Appointment.Status.PENDING,
                appointmentService.findById("AP002").getStatus());
        check("The truncated row is skipped", appointmentService.findById("AP003") == null);
        assertEquals("The unparseable amount is skipped, the bad enum defaults", 2, new BillingService().count());
        assertEquals("Only the well-formed assessment loads", 1, new AssessmentService().count());
        assertEquals("The unknown shift is skipped", 1, new RosterService().count());
        assertEquals("The non-numeric rating is skipped", 1, new FeedbackService().count());
        assertEquals("The non-numeric discount is skipped", 1, new InsuranceNetworkService().count());
        assertEquals("The unknown request type falls back safely", 2, new LabRequestService().count());
        assertEquals("The non-numeric duration is skipped", 1, new PrescriptionService().count());
        assertEquals("Only the well-formed department loads", 1, new DepartmentService().count());
        assertEquals("The non-numeric base cost is skipped", 1, new AssessmentTypeService().count());

        for (Report report : new ReportService().getAvailableReports()) {
            doesNotThrow("Report \"" + report.getTitle() + "\" renders over corrupt data", report::generate);
        }

        User admin = users.login("admin", "admin123");
        check("Sign-in still works with corrupt neighbouring rows", admin != null);
    }

    private static void validation() {
        suite("Input validation rules");

        check("A valid email is accepted", Validator.isValidEmail("nurul.afiqah@apu.edu.my"));
        check("An email with no @ is rejected", !Validator.isValidEmail("nurul.apu.edu.my"));
        check("An email with no domain is rejected", !Validator.isValidEmail("nurul@"));
        check("An empty email is rejected", !Validator.isValidEmail(""));
        check("A null email is rejected", !Validator.isValidEmail(null));

        check("A Malaysian mobile is accepted", Validator.isValidPhone("+60123456789"));
        check("A hyphenated landline is accepted", Validator.isValidPhone("03-2117 5000"));
        check("Letters in a phone number are rejected", !Validator.isValidPhone("0123-ABCDEF"));
        check("A too-short phone number is rejected", !Validator.isValidPhone("123"));

        check("A real date is accepted", Validator.isValidDate("2026-02-28"));
        check("A 13th month is rejected", !Validator.isValidDate("2026-13-01"));
        check("The 40th of a month is rejected", !Validator.isValidDate("2026-01-40"));
        check("29 February in a non-leap year is rejected", !Validator.isValidDate("2026-02-29"));
        check("29 February in a leap year is accepted", Validator.isValidDate("2024-02-29"));
        check("A wrongly formatted date is rejected", !Validator.isValidDate("15/01/2026"));

        check("A past booking date is rejected", !Validator.isTodayOrFuture("2020-01-01"));
        check("A future booking date is accepted", Validator.isTodayOrFuture("2040-01-01"));
        check("A future date of birth is rejected", !Validator.isPlausibleDateOfBirth("2040-01-01"));
        check("A 150-year-old date of birth is rejected", !Validator.isPlausibleDateOfBirth("1870-01-01"));
        check("A realistic date of birth is accepted", Validator.isPlausibleDateOfBirth("1990-06-15"));

        check("A normal blood pressure is accepted", Validator.isValidBloodPressure("120/80"));
        check("Spaces around the slash are tolerated", Validator.isValidBloodPressure("118 / 76"));
        check("Diastolic above systolic is rejected", !Validator.isValidBloodPressure("80/120"));
        check("A single number is rejected", !Validator.isValidBloodPressure("120"));
        check("Free text is rejected", !Validator.isValidBloodPressure("normal"));
        check("An impossible systolic is rejected", !Validator.isValidBloodPressure("400/200"));

        check("A normal heart rate is accepted", Validator.isValidHeartRate("72"));
        check("A zero heart rate is rejected", !Validator.isValidHeartRate("0"));
        check("An impossible heart rate is rejected", !Validator.isValidHeartRate("500"));
        check("A non-numeric heart rate is rejected", !Validator.isValidHeartRate("fast"));

        check("A normal temperature is accepted", Validator.isValidTemperature("36.8"));
        check("A boiling temperature is rejected", !Validator.isValidTemperature("100"));
        check("A negative temperature is rejected", !Validator.isValidTemperature("-5"));

        check("A good username is accepted", Validator.isValidUsername("nurul.afiqah"));
        check("A two-character username is rejected", !Validator.isValidUsername("ab"));
        check("A username with spaces is rejected", !Validator.isValidUsername("nurul afiqah"));

        check("A strong enough password is accepted", Validator.isStrongEnoughPassword("admin123"));
        check("A letters-only password is rejected", !Validator.isStrongEnoughPassword("password"));
        check("A digits-only password is rejected", !Validator.isStrongEnoughPassword("123456"));
        check("A short password is rejected", !Validator.isStrongEnoughPassword("ab1"));

        check("A normal name is accepted", Validator.isValidName("Siti Nurhaliza binti Yusof"));
        check("A hyphenated name is accepted", Validator.isValidName("Anne-Marie O'Brien"));
        check("A name of digits is rejected", !Validator.isValidName("12345"));
        check("A single-letter name is rejected", !Validator.isValidName("A"));

        check("isPositive(int) works", Validator.isPositive(5));
        check("isPositive(int) rejects zero", !Validator.isPositive(0));
        check("isPositive(double) works", Validator.isPositive(0.01));
        check("inRange(int) works", Validator.inRange(50, 1, 100));
        check("inRange(double) works", Validator.inRange(49.5, 1.0, 100.0));
        check("inRange(double) rejects out-of-range", !Validator.inRange(100.5, 1.0, 100.0));
    }

    private static void gradingBoundaries() {
        suite("Medical grading engine boundaries");

        assertEquals("Score 0 is Normal", MedicalGrade.A_NORMAL, MedicalGrade.classify(0));
        assertEquals("Score 20 is still Normal", MedicalGrade.A_NORMAL, MedicalGrade.classify(20));
        assertEquals("Score 21 becomes Mild", MedicalGrade.B_MILD, MedicalGrade.classify(21));
        assertEquals("Score 40 is still Mild", MedicalGrade.B_MILD, MedicalGrade.classify(40));
        assertEquals("Score 41 becomes Moderate", MedicalGrade.C_MODERATE, MedicalGrade.classify(41));
        assertEquals("Score 60 is still Moderate", MedicalGrade.C_MODERATE, MedicalGrade.classify(60));
        assertEquals("Score 61 becomes Severe", MedicalGrade.D_SEVERE, MedicalGrade.classify(61));
        assertEquals("Score 80 is still Severe", MedicalGrade.D_SEVERE, MedicalGrade.classify(80));
        assertEquals("Score 81 becomes Critical", MedicalGrade.E_CRITICAL, MedicalGrade.classify(81));
        assertEquals("Score 100 is Critical", MedicalGrade.E_CRITICAL, MedicalGrade.classify(100));

        assertEquals("A negative score is clamped to Normal", MedicalGrade.A_NORMAL, MedicalGrade.classify(-50));
        assertEquals("A score above 100 is clamped to Critical", MedicalGrade.E_CRITICAL, MedicalGrade.classify(9999));

        assertEquals("Normal adds no surcharge", 0, MedicalGrade.A_NORMAL.getSurchargePercent());
        assertEquals("Moderate adds 25 percent", 25, MedicalGrade.C_MODERATE.getSurchargePercent());
        assertEquals("Critical doubles the fee", 100, MedicalGrade.E_CRITICAL.getSurchargePercent());

        check("Every grade carries clinical guidance", allGradesHaveGuidance());
        assertEquals("An unknown stored grade name falls back", MedicalGrade.A_NORMAL,
                MedicalGrade.fromName("NOT_A_GRADE", MedicalGrade.A_NORMAL));
        assertEquals("A known stored grade name is restored", MedicalGrade.D_SEVERE,
                MedicalGrade.fromName("D_SEVERE", MedicalGrade.A_NORMAL));
    }

    private static boolean allGradesHaveGuidance() {
        for (MedicalGrade g : MedicalGrade.values()) {
            if (g.getGuidance() == null || g.getGuidance().isEmpty()) return false;
        }
        return true;
    }

    private RobustnessTest() { }
}
