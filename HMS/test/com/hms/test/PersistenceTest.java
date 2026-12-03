package com.hms.test;

import com.hms.model.AdminStaff;
import com.hms.model.Appointment;
import com.hms.model.Assessment;
import com.hms.model.AssessmentType;
import com.hms.model.Billing;
import com.hms.model.Department;
import com.hms.model.Doctor;
import com.hms.model.Feedback;
import com.hms.model.InsuranceNetwork;
import com.hms.model.LabRequest;
import com.hms.model.MedicalGrade;
import com.hms.model.MedicalManager;
import com.hms.model.Patient;
import com.hms.model.Prescription;
import com.hms.model.RosterEntry;
import com.hms.model.User;
import com.hms.model.Ward;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.AssessmentTypeService;
import com.hms.service.BillingService;
import com.hms.service.DepartmentService;
import com.hms.service.FeedbackService;
import com.hms.service.InsuranceNetworkService;
import com.hms.service.LabRequestService;
import com.hms.service.PrescriptionService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.service.WardService;

import static com.hms.test.TestHarness.check;
import static com.hms.test.TestHarness.assertEquals;
import static com.hms.test.TestHarness.assertEqualsDouble;
import static com.hms.test.TestHarness.suite;

/**
 * Verifies that every entity survives a write-to-text-file / read-back-from-text-file
 * round trip with all of its fields intact, and that the polymorphic
 * {@code toFileString()} / role-aware parsing pairing works for all four user types.
 */
public class PersistenceTest {

    public static void run() {
        suite("Persistence round trip (write to .txt, read back)");
        TestHarness.clearDataFolder();

        userRoundTrip();
        departmentRoundTrip();
        assessmentTypeRoundTrip();
        wardRoundTrip();
        insuranceRoundTrip();
        rosterRoundTrip();
        appointmentRoundTrip();
        assessmentRoundTrip();
        billingRoundTrip();
        prescriptionRoundTrip();
        labRequestRoundTrip();
        feedbackRoundTrip();
        pipeInjection();
        idGeneration();
    }

    private static void userRoundTrip() {
        UserService s = new UserService();

        s.addUser(new AdminStaff("U001", "admin", "admin123", "Sys Admin",
                "a@x.com", "+60123456789"));
        s.addUser(new MedicalManager("U002", "mgr", "mgr123", "Manager One",
                "m@x.com", "+60123456780", "D001"));
        s.addUser(new Doctor("U003", "doc", "doc123", "Doctor One",
                "d@x.com", "+60123456781", "D001", "Cardiology", "U002"));
        s.addUser(new Patient("U004", "pat", "pat123", "Patient One",
                "p@x.com", "+60123456782", "1990-01-01", "MediShield"));

        assertEquals("4 accounts written and read back", 4, s.count());

        User admin = s.findById("U001");
        check("U001 reloads as an AdminStaff", admin instanceof AdminStaff);
        assertEquals("AdminStaff role name", "AdminStaff", admin.getRole());

        User manager = s.findById("U002");
        check("U002 reloads as a MedicalManager", manager instanceof MedicalManager);
        assertEquals("Manager keeps its department", "D001",
                ((MedicalManager) manager).getDepartmentId());

        User doctorUser = s.findById("U003");
        check("U003 reloads as a Doctor", doctorUser instanceof Doctor);
        Doctor doctor = (Doctor) doctorUser;
        assertEquals("Doctor keeps its department", "D001", doctor.getDepartmentId());
        assertEquals("Doctor keeps its specialty", "Cardiology", doctor.getSpecialty());
        assertEquals("Doctor keeps its manager", "U002", doctor.getManagerId());

        User patientUser = s.findById("U004");
        check("U004 reloads as a Patient", patientUser instanceof Patient);
        Patient patient = (Patient) patientUser;
        assertEquals("Patient keeps its date of birth", "1990-01-01", patient.getDob());
        assertEquals("Patient keeps its insurer", "MediShield", patient.getInsuranceNetwork());

        // Polymorphic column counts: each subclass writes a different row width.
        assertEquals("AdminStaff row has 9 fields (8 base + job profile)", 9,
                admin.toFileString().split("\\|", -1).length);

        // Backward compatibility: an eight-column row written before job
        // profiles existed must still load, and must be classified from its
        // username rather than rejected.
        String legacyRow = "U900|AdminStaff|reception9|pw|Legacy Reception"
                + "|legacy@apumedical.edu.my|+60100000000|true";
        String[] legacyFields = legacyRow.split("\\|", -1);
        check("a legacy 8-column admin row is still long enough to parse",
                legacyFields.length == 8);
        AdminStaff legacy = new AdminStaff(legacyFields[0], legacyFields[2], legacyFields[3],
                legacyFields[4], legacyFields[5], legacyFields[6]);
        assertEquals("a legacy row is classified from its username",
                com.hms.model.StaffProfile.RECEPTION, legacy.getProfile());
        assertEquals("the original admin username still maps to full administration",
                com.hms.model.StaffProfile.SYSTEM_ADMIN,
                com.hms.model.StaffProfile.inferFromUsername("admin"));
        assertEquals("MedicalManager row has 9 fields", 9, manager.toFileString().split("\\|", -1).length);
        assertEquals("Doctor row has 11 fields", 11, doctor.toFileString().split("\\|", -1).length);
        assertEquals("Patient row has 11 fields", 11, patient.toFileString().split("\\|", -1).length);

        // Update and delete
        patient.setInsuranceNetwork("AIA Health");
        s.updateUser(patient);
        assertEquals("Update persists a changed field", "AIA Health",
                ((Patient) s.findById("U004")).getInsuranceNetwork());

        check("Deactivation persists", performDeactivate(s));

        assertEquals("Doctors filtered by manager", 1, s.getDoctorsByManager("U002").size());
        assertEquals("Role filters return the right counts", 1, s.getAllManagers().size());
    }

    private static boolean performDeactivate(UserService s) {
        s.deactivateUser("U004");
        return !s.findById("U004").isActive();
    }

    private static void departmentRoundTrip() {
        DepartmentService s = new DepartmentService();
        s.add(new Department("D001", "Cardiology", "Heart and vascular care.", "U002"));
        Department d = s.findById("D001");
        check("Department reloads", d != null);
        assertEquals("Department name", "Cardiology", d.getName());
        assertEquals("Department description", "Heart and vascular care.", d.getDescription());
        assertEquals("Department manager", "U002", d.getManagerId());
        check("Duplicate name detected", s.nameExists("cardiology", ""));
        check("Duplicate check excludes self", !s.nameExists("Cardiology", "D001"));
    }

    private static void assessmentTypeRoundTrip() {
        AssessmentTypeService s = new AssessmentTypeService();
        s.add(new AssessmentType("AT001", "Cardiology Consultation", "D001", 220.50, 30));
        AssessmentType t = s.findById("AT001");
        check("AssessmentType reloads", t != null);
        assertEqualsDouble("Base cost survives the round trip", 220.50, t.getBaseCost());
        assertEquals("Duration survives the round trip", 30, t.getDurationMinutes());
        assertEquals("Filtered by department", 1, s.getByDepartment("D001").size());
    }

    private static void wardRoundTrip() {
        WardService s = new WardService();
        s.add(new Ward("W001", "Consultation Room 1", Ward.AssetType.CONSULTATION_ROOM,
                1, true, "Block A"));
        s.add(new Ward("W002", "Pathology Lab", Ward.AssetType.LAB, 6, true, "Block D"));
        s.add(new Ward("W003", "X-ray Room 1", Ward.AssetType.IMAGING_ROOM, 2, false, "Block D"));
        s.add(new Ward("W004", "General Ward", Ward.AssetType.INPATIENT_WARD, 30, true, "Block B"));

        assertEquals("All four asset categories stored", 4, s.count());
        assertEquals("Asset type survives as an enum", Ward.AssetType.LAB, s.findById("W002").getType());
        assertEquals("Capacity survives", 30, s.findById("W004").getCapacity());
        assertEquals("Location survives", "Block D", s.findById("W003").getLocation());
        check("Unavailable asset is excluded from allocation",
                s.getAvailableByType(Ward.AssetType.IMAGING_ROOM).isEmpty());
        check("Available asset is allocatable",
                s.allocateFirstAvailable(Ward.AssetType.LAB) != null);
        check("No allocation when none is free",
                s.allocateFirstAvailable(Ward.AssetType.IMAGING_ROOM) == null);
    }

    private static void insuranceRoundTrip() {
        InsuranceNetworkService s = new InsuranceNetworkService();
        s.seedDefaultsIfEmpty();
        check("Defaults seeded on first run", s.count() >= 5);
        int before = s.count();
        s.seedDefaultsIfEmpty();
        assertEquals("Seeding twice does not duplicate", before, s.count());

        assertEqualsDouble("Discount rate looked up by name", 0.20, s.discountRateFor("MediShield"));
        assertEqualsDouble("Unknown insurer yields no discount", 0.0, s.discountRateFor("Nonexistent"));
        assertEqualsDouble("Self-payers get no discount", 0.0, s.discountRateFor("None"));

        InsuranceNetwork n = s.findByName("MediShield");
        n.setAccepted(false);
        s.update(n);
        assertEqualsDouble("Suspended insurer gives no discount", 0.0, s.discountRateFor("MediShield"));
        check("Suspended insurer is hidden from the accepted list",
                !s.getAcceptedNames().contains("MediShield"));
        n.setAccepted(true);
        s.update(n);
    }

    private static void rosterRoundTrip() {
        RosterService s = new RosterService();
        s.assignShift("U003", "Monday", RosterEntry.Shift.MORNING);
        s.assignShift("U003", "Tuesday", RosterEntry.Shift.EVENING);
        assertEquals("Two shifts stored", 2, s.getByDoctor("U003").size());

        // The "one shift per doctor per day" rule is an upsert, not a duplicate.
        s.assignShift("U003", "Monday", RosterEntry.Shift.EVENING);
        assertEquals("Re-assigning a day replaces rather than duplicates", 2, s.getByDoctor("U003").size());
        assertEquals("The replacement shift is the one stored", RosterEntry.Shift.EVENING,
                s.findByDoctorAndDay("U003", "Monday").getShift());

        assertEquals("Shift length in hours", 8, RosterEntry.Shift.MORNING.getLengthHours());
        assertEquals("Night shift wraps past midnight correctly", 10,
                RosterEntry.Shift.NIGHT.getLengthHours());

        check("Day lookup is case-insensitive", s.findByDoctorAndDay("U003", "monday") != null);
        check("Deleting a shift reports success", s.deleteShift("U003", "Tuesday"));
        check("Deleting a missing shift reports failure", !s.deleteShift("U003", "Sunday"));
        s.assignShift("U003", "Monday", RosterEntry.Shift.MORNING);
    }

    private static void appointmentRoundTrip() {
        AppointmentService s = new AppointmentService();
        s.add(new Appointment("AP001", "U004", "U003", "2030-01-07", "09:00",
                Appointment.Status.PENDING, "W001", "Chest pain review"));
        Appointment a = s.findById("AP001");
        check("Appointment reloads", a != null);
        assertEquals("Status survives as an enum", Appointment.Status.PENDING, a.getStatus());
        assertEquals("Room allocation survives", "W001", a.getRoomId());
        assertEquals("Reason survives", "Chest pain review", a.getReason());
        check("PENDING counts as an active booking", a.getStatus().isActive());
        check("CANCELLED does not count as active", !Appointment.Status.CANCELLED.isActive());

        s.updateStatus("AP001", Appointment.Status.CONFIRMED);
        assertEquals("Status update persists", Appointment.Status.CONFIRMED,
                s.findById("AP001").getStatus());
    }

    private static void assessmentRoundTrip() {
        AssessmentService s = new AssessmentService();
        s.add(new Assessment("A001", "U004", "U003", "AT001", "AP001", "2026-01-15", 58,
                "BP: 142/90, HR: 88 bpm, Temp: 37.4 C", "",
                "Six weeks of exertional chest tightness.", "Stable angina."));
        Assessment a = s.findById("A001");
        check("Assessment reloads", a != null);
        assertEquals("Severity score survives", 58, a.getSeverityScore());
        assertEquals("Grade is derived from the score", MedicalGrade.C_MODERATE, a.getGrade());
        assertEquals("Vital signs survive", "BP: 142/90, HR: 88 bpm, Temp: 37.4 C", a.getVitalSigns());
        assertEquals("Consultation notes survive",
                "Six weeks of exertional chest tightness.", a.getConsultationNotes());
        assertEquals("Diagnosis survives", "Stable angina.", a.getDiagnosis());
        assertEquals("Link to the appointment survives", "AP001", a.getAppointmentId());

        check("Lab result appended", s.appendLabResult("A001", "Troponin normal."));
        check("Appended result is persisted",
                s.findById("A001").getLabResults().contains("Troponin normal."));
        check("Appending to a missing assessment fails safely",
                !s.appendLabResult("A999", "orphan"));
    }

    private static void billingRoundTrip() {
        BillingService s = new BillingService();
        // Base 200, C_MODERATE = +25% = 50, MediShield 20% off (200+50) = 50 -> 200
        Billing b = new Billing("B001", "U004", "A001", 200.0, 50.0, 50.0,
                "MediShield", "C - Moderate", Billing.Status.UNPAID, "2026-01-15");
        s.add(b);

        Billing loaded = s.findById("B001");
        check("Bill reloads", loaded != null);
        assertEqualsDouble("Base amount survives", 200.0, loaded.getBaseAmount());
        assertEqualsDouble("Surcharge survives", 50.0, loaded.getSurcharge());
        assertEqualsDouble("Discount survives", 50.0, loaded.getInsuranceDiscount());
        assertEqualsDouble("Final amount is base + surcharge - discount", 200.0, loaded.getFinalAmount());
        assertEquals("Insurer name survives", "MediShield", loaded.getInsuranceNetwork());
        assertEquals("Grade label survives", "C - Moderate", loaded.getGradeLabel());
        check("New bill starts unsettled", !loaded.isSettled());
        check("describeCharges() is populated", loaded.describeCharges().contains("200.00"));

        check("Marking paid succeeds", s.markPaid("B001"));
        check("Paid status persists", s.findById("B001").isSettled());
        check("A paid date is stamped", !s.findById("B001").getPaidDate().isEmpty());
        check("Paying an already-paid bill is a no-op", !s.markPaid("B001"));

        assertEqualsDouble("Total across a list of Billable", 200.0,
                s.totalOf(s.getAll(), false));
        assertEqualsDouble("Paid-only total", 200.0, s.totalOf(s.getAll(), true));
        assertEqualsDouble("Nothing outstanding once paid", 0.0, s.outstandingFor("U004"));
    }

    private static void prescriptionRoundTrip() {
        PrescriptionService s = new PrescriptionService();
        s.add(new Prescription("PR001", "A001", "U004", "U003", "Bisoprolol", "2.5 mg",
                "Once daily", 30, "Take in the morning.", "2026-01-15"));
        Prescription p = s.findById("PR001");
        check("Prescription reloads", p != null);
        assertEquals("Medication survives", "Bisoprolol", p.getMedication());
        assertEquals("Frequency survives", "Once daily", p.getFrequency());
        assertEquals("Duration survives", 30, p.getDurationDays());
        check("Summary is readable", p.getSummary().contains("Bisoprolol"));
        assertEquals("Filtered by patient", 1, s.getByPatient("U004").size());
        assertEquals("Filtered by assessment", 1, s.getByAssessment("A001").size());
    }

    private static void labRequestRoundTrip() {
        LabRequestService s = new LabRequestService();
        s.add(new LabRequest("LR001", "U003", "U004", "A001", LabRequest.RequestType.XRAY,
                "Right wrist, two views.", LabRequest.Status.PENDING, "2026-01-15",
                "", "", ""));
        LabRequest r = s.findById("LR001");
        check("Lab request reloads", r != null);
        assertEquals("Request type survives", LabRequest.RequestType.XRAY, r.getType());
        assertEquals("An X-ray requires an imaging room", Ward.AssetType.IMAGING_ROOM,
                r.getType().getRequiredAsset());
        assertEquals("A lab test requires a laboratory", Ward.AssetType.LAB,
                LabRequest.RequestType.LAB_TEST.getRequiredAsset());
        check("A new request has no result", !r.hasResult());

        check("Scheduling into a room succeeds", s.scheduleIntoRoom("LR001", "W003"));
        assertEquals("Scheduled status persists", LabRequest.Status.SCHEDULED,
                s.findById("LR001").getStatus());
        assertEquals("Allocated room persists", "W003", s.findById("LR001").getRoomId());

        check("Completing with a result succeeds",
                s.completeWithResult("LR001", "Undisplaced distal radius fracture."));
        LabRequest done = s.findById("LR001");
        assertEquals("Completed status persists", LabRequest.Status.COMPLETED, done.getStatus());
        check("Result text persists", done.hasResult());
        check("A completion date is stamped", !done.getCompletedDate().isEmpty());
        check("Completing a missing request fails safely",
                !s.completeWithResult("LR999", "nothing"));
    }

    private static void feedbackRoundTrip() {
        FeedbackService s = new FeedbackService();
        s.add(new Feedback("F001", "U004", "U003", "AP001", 5, 4,
                "Very thorough and patient.", "2026-01-16"));
        Feedback f = s.findById("F001");
        check("Feedback reloads", f != null);
        assertEquals("Doctor rating survives", 5, f.getDoctorRating());
        assertEquals("Facility rating survives", 4, f.getFacilityRating());
        assertEquals("Comment survives", "Very thorough and patient.", f.getComments());
        assertEqualsDouble("Average rating computed", 5.0, s.averageRatingForDoctor("U003"));
        assertEqualsDouble("Average facility rating computed", 4.0, s.averageFacilityRating());
        check("Duplicate feedback is detected", s.feedbackExistsFor("AP001"));
        check("An unrated appointment is not flagged", !s.feedbackExistsFor("AP999"));

        // Ratings outside 1-5 are clamped rather than stored wrongly.
        s.add(new Feedback("F002", "U004", "U003", "AP002", 9, -3, "out of range", "2026-01-16"));
        assertEquals("A too-high rating is clamped to 5", 5, s.findById("F002").getDoctorRating());
        assertEquals("A too-low rating is clamped to 1", 1, s.findById("F002").getFacilityRating());
    }

    /** Free text containing the delimiter must never be able to break the file format. */
    private static void pipeInjection() {
        AssessmentService s = new AssessmentService();
        s.add(new Assessment("A900", "U004", "U003", "AT001", "", "2026-02-01", 30,
                "BP: 120/80", "", "Notes with | a pipe and\na newline",
                "Diagnosis | with | pipes"));
        Assessment a = s.findById("A900");
        check("A record containing pipes still reloads", a != null);
        check("Pipes in free text are neutralised",
                a.getConsultationNotes().contains(";") && !a.getConsultationNotes().contains("|"));
        check("Newlines in free text are neutralised", !a.getConsultationNotes().contains("\n"));
        assertEquals("The record is still exactly 12 fields wide", 12,
                a.toFileString().split("\\|", -1).length);
    }

    /** Ids must increment, and a prefix must not swallow a longer one. */
    private static void idGeneration() {
        AssessmentService assessments = new AssessmentService();
        AssessmentTypeService typeService = new AssessmentTypeService();
        String nextAssessment = assessments.nextId();
        check("Assessment ids use the A prefix and increment",
                nextAssessment.startsWith("A") && !nextAssessment.equals("A001"));
        check("The AT prefix is generated independently of A",
                typeService.nextId().startsWith("AT"));
        // "AT" prefix + three zero-padded digits = 5 characters; "A" prefix = 4.
        assertEquals("An AT id is the prefix plus three padded digits", 5, typeService.nextId().length());
        assertEquals("An A id is the prefix plus three padded digits", 4, assessments.nextId().length());
    }

    private PersistenceTest() { }
}
