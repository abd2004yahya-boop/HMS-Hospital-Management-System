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
import com.hms.service.ReportService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.service.WardService;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

import static com.hms.test.TestHarness.check;
import static com.hms.test.TestHarness.assertEquals;
import static com.hms.test.TestHarness.assertEqualsDouble;
import static com.hms.test.TestHarness.suite;

/**
 * Walks the complete clinical journey the assignment describes, end to end,
 * through the real service layer, asserting at every hand-off that the data
 * actually reached the next role:
 * <pre>
 *   Admin creates staff and assets, configures rates and insurers
 *     -> Manager creates a department and rosters the doctor
 *       -> Patient registers and books a slot generated from that roster
 *         -> Doctor confirms the booking, which allocates a consultation room
 *           -> Doctor logs vitals + notes; a graded bill is raised
 *             -> Doctor prescribes medication and requests a lab test
 *               -> Admin schedules the test into a lab and enters the result
 *                 -> the result lands on the patient's own assessment record
 *                   -> Patient pays the bill and rates the visit
 *                     -> the Manager's reports reflect all of it
 * </pre>
 */
public class WorkflowTest {

    private static UserService users;
    private static DepartmentService departments;
    private static AssessmentTypeService types;
    private static InsuranceNetworkService insurers;
    private static WardService wards;
    private static RosterService roster;
    private static AppointmentService appointments;
    private static AssessmentService assessments;
    private static BillingService billing;
    private static PrescriptionService prescriptions;
    private static LabRequestService labs;
    private static FeedbackService feedback;

    private static MedicalManager manager;
    private static Doctor doctor;
    private static Patient patient;
    private static Department cardiology;
    private static AssessmentType consultationType;
    private static Appointment booking;
    private static Assessment assessment;
    private static Billing bill;
    private static LabRequest labRequest;

    public static void run() {
        suite("End-to-end clinical workflow");
        TestHarness.clearDataFolder();
        initServices();

        step1AdminSetsUpTheHospital();
        step2ManagerCreatesDepartmentAndRoster();
        step3PatientRegistersAndBooks();
        step4DoctorConfirmsAndAllocatesRoom();
        step5DoctorLogsAssessmentAndBillIsRaised();
        step6DoctorPrescribesAndRequestsDiagnostics();
        step7AdminFulfilsTheDiagnosticRequest();
        step8PatientSeesEverythingAndPays();
        step9PatientLeavesFeedback();
        step10ManagerReportsReflectItAll();

        rescheduleAndCancel();
        referentialIntegrity();
        loginAndAccessControl();
    }

    private static void initServices() {
        users = new UserService();
        departments = new DepartmentService();
        types = new AssessmentTypeService();
        insurers = new InsuranceNetworkService();
        wards = new WardService();
        roster = new RosterService();
        appointments = new AppointmentService();
        assessments = new AssessmentService();
        billing = new BillingService();
        prescriptions = new PrescriptionService();
        labs = new LabRequestService();
        feedback = new FeedbackService();
    }

    // ---------------- 1. Admin ----------------

    private static void step1AdminSetsUpTheHospital() {
        users.seedDefaultAdminIfEmpty();
        insurers.seedDefaultsIfEmpty();

        User admin = users.login("admin", "admin123");
        check("1. Admin can sign in", admin instanceof AdminStaff);

        manager = new MedicalManager(users.generateUserId(), "mgrtan", "manager123",
                "Dr Tan Wei Ming", "tan@apu.edu.my", "+60321101201", "");
        users.addUser(manager);
        doctor = new Doctor(users.generateUserId(), "drlim", "doctor123",
                "Dr Lim Siew Hoon", "lim@apu.edu.my", "+60321101301", "", "Cardiology", "");
        users.addUser(doctor);
        check("1. Admin created a Medical Manager", users.getAllManagers().size() == 1);
        check("1. Admin created a Doctor", users.getAllDoctors().size() == 1);
        check("1. The new doctor has no manager yet", !doctor.hasManager());

        // All four physical asset categories, as the brief requires.
        wards.add(new Ward(wards.nextId(), "Consultation Room 1",
                Ward.AssetType.CONSULTATION_ROOM, 1, true, "Block A"));
        wards.add(new Ward(wards.nextId(), "Cardiac Ward",
                Ward.AssetType.INPATIENT_WARD, 18, true, "Block B"));
        wards.add(new Ward(wards.nextId(), "Pathology Laboratory",
                Ward.AssetType.LAB, 6, true, "Block D"));
        wards.add(new Ward(wards.nextId(), "X-ray Room 1",
                Ward.AssetType.IMAGING_ROOM, 2, true, "Block D"));
        assertEquals("1. All four asset categories are registered", 4, wards.count());

        InsuranceNetwork mediShield = insurers.findByName("MediShield");
        check("1. An insurance network is configured", mediShield != null);
        assertEqualsDouble("1. Its discount rate is stored", 0.20,
                insurers.discountRateFor("MediShield"));
    }

    // ---------------- 2. Manager ----------------

    private static void step2ManagerCreatesDepartmentAndRoster() {
        User signedIn = users.login("mgrtan", "manager123");
        check("2. The Medical Manager can sign in", signedIn instanceof MedicalManager);

        cardiology = new Department(departments.nextId(), "Cardiology",
                "Heart and vascular care.", manager.getUserId());
        departments.add(cardiology);
        check("2. The manager created a department", departments.findByName("Cardiology") != null);

        // Admin now assigns the doctor to that department and manager.
        check("2. Admin assigned the doctor to the manager",
                users.assignDoctorToManager(doctor.getUserId(), manager.getUserId()));
        check("2. Admin assigned the doctor to the department",
                users.assignDoctorToDepartment(doctor.getUserId(), cardiology.getDepartmentId()));

        doctor = (Doctor) users.findById(doctor.getUserId());
        assertEquals("2. The assignment persisted to the manager", manager.getUserId(), doctor.getManagerId());
        assertEquals("2. The department assignment persisted",
                cardiology.getDepartmentId(), doctor.getDepartmentId());
        assertEquals("2. The manager now supervises one doctor", 1,
                users.getDoctorsByManager(manager.getUserId()).size());
        assertEquals("2. No doctor is left unassigned", 0, users.getUnassignedDoctors().size());

        // Admin configures the base consultation rate for that department.
        consultationType = new AssessmentType(types.nextId(), "Cardiology Consultation",
                cardiology.getDepartmentId(), 200.00, 30);
        types.add(consultationType);
        assertEqualsDouble("2. The base consultation rate is configured", 200.00,
                types.findById(consultationType.getTypeId()).getBaseCost());

        // The manager rosters the doctor onto every weekday morning.
        for (String day : RosterService.DAYS) {
            roster.assignShift(doctor.getUserId(), day, RosterEntry.Shift.MORNING);
        }
        assertEquals("2. The doctor is rostered on all seven days", 7,
                roster.getByDoctor(doctor.getUserId()).size());
    }

    // ---------------- 3. Patient ----------------

    private static void step3PatientRegistersAndBooks() {
        patient = new Patient(users.generateUserId(), "ahmadz", "patient123",
                "Ahmad Zulkifli", "ahmad@example.com", "+60123456789",
                "1985-03-14", "MediShield");
        users.addUser(patient);
        check("3. The patient self-registered", users.login("ahmadz", "patient123") != null);

        String date = LocalDate.now().plusDays(3).toString();
        List<String> slots = appointments.availableSlotsFor(doctor.getUserId(), date);
        check("3. Bookable slots are generated from the manager's roster", !slots.isEmpty());
        assertEquals("3. A morning shift yields eight hourly slots", 8, slots.size());
        assertEquals("3. The first slot is the start of the shift", "08:00", slots.get(0));

        booking = new Appointment(appointments.nextId(), patient.getUserId(), doctor.getUserId(),
                date, slots.get(0), Appointment.Status.PENDING, "", "Chest tightness on exertion");
        appointments.add(booking);
        assertEquals("3. The booking starts as awaiting confirmation",
                Appointment.Status.PENDING, appointments.findById(booking.getId()).getStatus());

        // The slot just taken must disappear from the available list.
        List<String> after = appointments.availableSlotsFor(doctor.getUserId(), date);
        assertEquals("3. The booked slot is removed from availability", 7, after.size());
        check("3. The taken time is no longer offered", !after.contains("08:00"));
        check("3. Double-booking the same slot is detected",
                appointments.hasConflict(doctor.getUserId(), date, "08:00"));
        check("3. A free slot is not reported as a conflict",
                !appointments.hasConflict(doctor.getUserId(), date, "09:00"));

        // A day the doctor is not rostered yields nothing bookable.
        roster.deleteShift(doctor.getUserId(), "Sunday");
        LocalDate nextSunday = nextDayOfWeek(DayOfWeek.SUNDAY);
        assertEquals("3. An unrostered day offers no slots at all", 0,
                appointments.availableSlotsFor(doctor.getUserId(), nextSunday.toString()).size());
        roster.assignShift(doctor.getUserId(), "Sunday", RosterEntry.Shift.MORNING);
    }

    // ---------------- 4. Doctor confirms ----------------

    private static void step4DoctorConfirmsAndAllocatesRoom() {
        check("4. The doctor can sign in", users.login("drlim", "doctor123") != null);
        assertEquals("4. The booking appears in the doctor's list", 1,
                appointments.getByDoctor(doctor.getUserId()).size());

        Ward room = wards.allocateFirstAvailable(Ward.AssetType.CONSULTATION_ROOM);
        check("4. A consultation room is available to allocate", room != null);

        appointments.confirmWithRoom(booking.getId(), room.getWardId());
        Appointment confirmed = appointments.findById(booking.getId());
        assertEquals("4. The booking is now confirmed",
                Appointment.Status.CONFIRMED, confirmed.getStatus());
        assertEquals("4. A physical consultation room was allocated to it",
                room.getWardId(), confirmed.getRoomId());
        assertEquals("4. The patient sees the allocated room name", "Consultation Room 1",
                wards.nameOf(confirmed.getRoomId()));
    }

    // ---------------- 5. Assessment and billing ----------------

    private static void step5DoctorLogsAssessmentAndBillIsRaised() {
        String today = LocalDate.now().toString();
        assessment = new Assessment(assessments.nextId(), patient.getUserId(), doctor.getUserId(),
                consultationType.getTypeId(), booking.getId(), today, 58,
                "BP: 142/90, HR: 88 bpm, Temp: 37.4 C", "",
                "Six weeks of exertional chest tightness, relieved by rest.",
                "Stable angina, likely single-vessel disease.");
        assessments.add(assessment);

        Assessment stored = assessments.findById(assessment.getId());
        check("5. The assessment was stored", stored != null);
        assertEquals("5. Structured vital signs were recorded",
                "BP: 142/90, HR: 88 bpm, Temp: 37.4 C", stored.getVitalSigns());
        check("5. Consultation notes were recorded", !stored.getConsultationNotes().isEmpty());
        assertEquals("5. Severity 58 was auto-classified as Moderate",
                MedicalGrade.C_MODERATE, stored.getGrade());
        assertEquals("5. The assessment is linked to the appointment",
                booking.getId(), stored.getAppointmentId());

        bill = billing.createBillForAssessment(assessment, consultationType, patient, today);
        Billing storedBill = billing.findById(bill.getId());
        check("5. A bill was raised automatically", storedBill != null);

        // 200 base, +25% Moderate surcharge = 50, MediShield 20% off 250 = 50, total 200.
        assertEqualsDouble("5. The base rate came from the configured consultation rate",
                200.00, storedBill.getBaseAmount());
        assertEqualsDouble("5. The surcharge came from the medical grade",
                50.00, storedBill.getSurcharge());
        assertEqualsDouble("5. The discount came from the patient's insurer",
                50.00, storedBill.getInsuranceDiscount());
        assertEqualsDouble("5. The final amount combines all three", 200.00, storedBill.getFinalAmount());
        assertEquals("5. The insurer is recorded on the bill", "MediShield", storedBill.getInsuranceNetwork());
        assertEquals("5. The grade is recorded on the bill", "C - Moderate", storedBill.getGradeLabel());
        check("5. The new bill is unpaid", !storedBill.isSettled());

        // Completing the visit is what unlocks patient feedback.
        appointments.updateStatus(booking.getId(), Appointment.Status.COMPLETED);
        assertEquals("5. The visit is now completed", Appointment.Status.COMPLETED,
                appointments.findById(booking.getId()).getStatus());
    }

    // ---------------- 6. Prescriptions and diagnostics ----------------

    private static void step6DoctorPrescribesAndRequestsDiagnostics() {
        prescriptions.add(new Prescription(prescriptions.nextId(), assessment.getId(),
                patient.getUserId(), doctor.getUserId(), "Bisoprolol", "2.5 mg",
                "Once daily", 30, "Take in the morning.", LocalDate.now().toString()));

        assertEquals("6. The prescription reached the patient's record", 1,
                prescriptions.getByPatient(patient.getUserId()).size());
        assertEquals("6. It is linked to the right consultation", 1,
                prescriptions.getByAssessment(assessment.getId()).size());

        labRequest = new LabRequest(labs.nextId(), doctor.getUserId(), patient.getUserId(),
                assessment.getId(), LabRequest.RequestType.LAB_TEST,
                "Full lipid profile and troponin.", LabRequest.Status.PENDING,
                LocalDate.now().toString(), "", "", "");
        labs.add(labRequest);

        assertEquals("6. The request is pending with Admin", 1, labs.countPending());
        assertEquals("6. The doctor sees their own request", 1, labs.getByDoctor(doctor.getUserId()).size());
        assertEquals("6. A lab test needs a laboratory", Ward.AssetType.LAB,
                labRequest.getType().getRequiredAsset());
    }

    // ---------------- 7. Admin fulfils it ----------------

    private static void step7AdminFulfilsTheDiagnosticRequest() {
        check("7. Admin can sign in again", users.login("admin", "admin123") != null);

        Ward lab = wards.allocateFirstAvailable(Ward.AssetType.LAB);
        check("7. A laboratory is available", lab != null);
        check("7. Admin scheduled the request into the laboratory",
                labs.scheduleIntoRoom(labRequest.getId(), lab.getWardId()));
        assertEquals("7. The request is now scheduled", LabRequest.Status.SCHEDULED,
                labs.findById(labRequest.getId()).getStatus());
        assertEquals("7. The physical laboratory is recorded on it",
                lab.getWardId(), labs.findById(labRequest.getId()).getRoomId());

        String result = "Total cholesterol 6.4 mmol/L (raised). Troponin T normal.";
        check("7. Admin entered the finding", labs.completeWithResult(labRequest.getId(), result));

        LabRequest done = labs.findById(labRequest.getId());
        assertEquals("7. The request is completed", LabRequest.Status.COMPLETED, done.getStatus());
        check("7. The finding is stored on the request", done.getResultNotes().contains("cholesterol"));
        check("7. A completion date was stamped", !done.getCompletedDate().isEmpty());

        // The critical hand-off: the result must be written back onto the assessment.
        Assessment updated = assessments.findById(assessment.getId());
        check("7. THE LOOP CLOSES - the result reached the patient's assessment record",
                updated.getLabResults().contains("cholesterol"));
        check("7. The result is tagged with the request it came from",
                updated.getLabResults().contains(labRequest.getId()));
    }

    // ---------------- 8. Patient sees and pays ----------------

    private static void step8PatientSeesEverythingAndPays() {
        check("8. The patient can sign in", users.login("ahmadz", "patient123") != null);

        assertEquals("8. The consultation is on their history", 1,
                assessments.getByPatient(patient.getUserId()).size());
        assertEquals("8. The prescription is on their history", 1,
                prescriptions.getByPatient(patient.getUserId()).size());
        assertEquals("8. The lab result is on their history", 1,
                labs.getByPatient(patient.getUserId()).size());
        assertEquals("8. The bill is on their history", 1,
                billing.getByPatient(patient.getUserId()).size());

        Assessment mine = assessments.getByPatient(patient.getUserId()).get(0);
        check("8. They can read the vital signs taken", !mine.getVitalSigns().isEmpty());
        check("8. They can read the doctor's notes", !mine.getConsultationNotes().isEmpty());
        check("8. They can read their lab result", mine.getLabResults().contains("cholesterol"));

        assertEqualsDouble("8. They owe the full bill", 200.00,
                billing.outstandingFor(patient.getUserId()));
        check("8. Paying the bill succeeds", billing.markPaid(bill.getId()));
        assertEqualsDouble("8. Nothing is outstanding afterwards", 0.00,
                billing.outstandingFor(patient.getUserId()));
        check("8. The bill is marked settled", billing.findById(bill.getId()).isSettled());
        check("8. A payment date was stamped",
                !billing.findById(bill.getId()).getPaidDate().isEmpty());
    }

    // ---------------- 9. Feedback ----------------

    private static void step9PatientLeavesFeedback() {
        check("9. Feedback has not been given for this visit yet",
                !feedback.feedbackExistsFor(booking.getId()));

        feedback.add(new Feedback(feedback.nextId(), patient.getUserId(), doctor.getUserId(),
                booking.getId(), 5, 4, "Dr Lim explained everything clearly.",
                LocalDate.now().toString()));

        assertEquals("9. The doctor sees the rating", 1, feedback.getByDoctor(doctor.getUserId()).size());
        assertEqualsDouble("9. The doctor's average rating is computed", 5.0,
                feedback.averageRatingForDoctor(doctor.getUserId()));
        assertEqualsDouble("9. The clinic's average rating is computed", 4.0,
                feedback.averageFacilityRating());
        check("9. A second rating for the same visit is blocked",
                feedback.feedbackExistsFor(booking.getId()));
    }

    // ---------------- 10. Reports ----------------

    private static void step10ManagerReportsReflectItAll() {
        check("10. The manager can sign in again", users.login("mgrtan", "manager123") != null);

        ReportService reportService = new ReportService();
        assertEquals("10. Five analytical reports are offered", 5,
                reportService.getAvailableReports().size());

        String revenue = reportService.getAvailableReports().get(1).generate();
        check("10. The revenue report names the department the money came from",
                revenue.contains("Cardiology"));
        check("10. It shows the amount collected", revenue.contains("200.00"));
        check("10. It shows a 100% collection rate", revenue.contains("100.0%"));
        check("10. It attributes the discount to the insurer", revenue.contains("MediShield"));

        String clinical = reportService.getAvailableReports().get(0).generate();
        check("10. The clinical report counts the patient", clinical.contains("Registered patients"));
        check("10. It reports the grade distribution", clinical.contains("C - Moderate"));
        check("10. It reports the diagnostics workload", clinical.contains("Lab Test"));
        check("10. It confirms the result reached the patient record",
                clinical.contains("Results returned to patient record"));

        String performance = reportService.getAvailableReports().get(2).generate();
        check("10. The performance report names the doctor", performance.contains("Dr Lim Siew Hoon"));
        check("10. It shows their patient rating", performance.contains("5.0/5"));
        check("10. It shows the supervision structure", performance.contains("Dr Tan Wei Ming"));

        String assets = reportService.getAvailableReports().get(3).generate();
        check("10. The asset report lists consultation rooms", assets.contains("Consultation Room"));
        check("10. It shows the room allocation in use", assets.contains("allocation"));
        check("10. It shows the weekly shift coverage", assets.contains("WEEKLY SHIFT COVERAGE"));

        String full = reportService.getAvailableReports().get(4).generate();
        check("10. The consolidated report combines every section",
                full.contains("Revenue") && full.contains("Clinical Activity")
                        && full.contains("Doctor Performance") && full.contains("Asset"));
    }

    // ---------------- reschedule / cancel ----------------

    private static void rescheduleAndCancel() {
        suite("Rescheduling and cancelling a booking");

        String firstDate = LocalDate.now().plusDays(5).toString();
        List<String> slots = appointments.availableSlotsFor(doctor.getUserId(), firstDate);
        Appointment appt = new Appointment(appointments.nextId(), patient.getUserId(),
                doctor.getUserId(), firstDate, slots.get(0), Appointment.Status.PENDING,
                "", "Follow-up");
        appointments.add(appt);

        Ward room = wards.allocateFirstAvailable(Ward.AssetType.CONSULTATION_ROOM);
        appointments.confirmWithRoom(appt.getId(), room.getWardId());
        check("Booking confirmed with a room before rescheduling",
                !appointments.findById(appt.getId()).getRoomId().isEmpty());

        String newDate = LocalDate.now().plusDays(6).toString();
        List<String> newSlots = appointments.availableSlotsFor(doctor.getUserId(), newDate);
        check("Rescheduling reports success",
                appointments.reschedule(appt.getId(), newDate, newSlots.get(1)));

        Appointment moved = appointments.findById(appt.getId());
        assertEquals("The date moved", newDate, moved.getDate());
        assertEquals("The time moved", newSlots.get(1), moved.getTime());
        assertEquals("It returned to awaiting confirmation",
                Appointment.Status.PENDING, moved.getStatus());
        assertEquals("The old room allocation was released", "", moved.getRoomId());
        assertEquals("The appointment kept its identity", appt.getId(), moved.getId());

        check("The vacated slot is bookable again",
                appointments.availableSlotsFor(doctor.getUserId(), firstDate).contains(slots.get(0)));
        check("The booking does not clash with itself when rescheduling",
                !appointments.hasConflict(doctor.getUserId(), newDate, newSlots.get(1), appt.getId()));
        check("But it does clash for anyone else",
                appointments.hasConflict(doctor.getUserId(), newDate, newSlots.get(1)));

        appointments.updateStatus(appt.getId(), Appointment.Status.CANCELLED);
        assertEquals("Cancelling persists", Appointment.Status.CANCELLED,
                appointments.findById(appt.getId()).getStatus());
        check("A cancelled slot is released back to availability",
                appointments.availableSlotsFor(doctor.getUserId(), newDate).contains(newSlots.get(1)));
        check("Rescheduling a missing booking fails safely",
                !appointments.reschedule("AP999", newDate, "09:00"));
    }

    // ---------------- referential integrity ----------------

    private static void referentialIntegrity() {
        suite("Referential integrity guards");

        String dependencies = users.describeDependencies(doctor.getUserId());
        check("A doctor with clinical history reports dependencies", !dependencies.isEmpty());
        check("The dependency report names appointments", dependencies.contains("appointment"));
        check("The dependency report names assessments", dependencies.contains("assessment"));
        check("The dependency report names prescriptions", dependencies.contains("prescription"));

        String patientDeps = users.describeDependencies(patient.getUserId());
        check("A patient with history also reports dependencies", !patientDeps.isEmpty());

        String managerDeps = users.describeDependencies(manager.getUserId());
        check("A manager supervising a doctor reports it",
                managerDeps.contains("supervised doctor"));

        // A brand-new account with no history is safe to remove permanently.
        AdminStaff spare = new AdminStaff(users.generateUserId(), "spare", "spare123",
                "Spare Admin", "spare@apu.edu.my", "+60123456700");
        users.addUser(spare);
        assertEquals("A brand-new account has no dependencies", "",
                users.describeDependencies(spare.getUserId()));
        check("It can therefore be hard-deleted", users.deleteUser(spare.getUserId()));
        check("And it is really gone", users.findById(spare.getUserId()) == null);

        // Soft delete keeps the history resolvable.
        users.deactivateUser(patient.getUserId());
        check("A deactivated user cannot sign in", users.login("ahmadz", "patient123") == null);
        check("But their name still resolves for historical records",
                users.nameOf(patient.getUserId()).equals("Ahmad Zulkifli"));
        assertEquals("And their assessments are untouched", 1,
                assessments.getByPatient(patient.getUserId()).size());
        users.activateUser(patient.getUserId());
        check("Reactivation restores sign-in", users.login("ahmadz", "patient123") != null);

        // Removing a doctor's roster must not orphan their appointments.
        int removed = roster.deleteAllForDoctor(doctor.getUserId());
        check("Every shift can be removed", removed > 0);
        check("Existing appointments survive the roster being cleared",
                !appointments.getByDoctor(doctor.getUserId()).isEmpty());
        assertEquals("But no new slots are offered", 0,
                appointments.availableSlotsFor(doctor.getUserId(),
                        LocalDate.now().plusDays(9).toString()).size());
        for (String day : RosterService.DAYS) {
            roster.assignShift(doctor.getUserId(), day, RosterEntry.Shift.MORNING);
        }
    }

    // ---------------- access control ----------------

    private static void loginAndAccessControl() {
        suite("Authentication, lockout and role-based menus");

        check("A wrong password is rejected", users.login("ahmadz", "wrongpassword") == null);
        check("An unknown username is rejected", users.login("ghost", "whatever") == null);

        // Three failures lock the account.
        users.resetLockout("drlim");
        users.login("drlim", "bad1");
        assertEquals("Two attempts remain after one failure", 2, users.attemptsLeft("drlim"));
        users.login("drlim", "bad2");
        users.login("drlim", "bad3");
        check("The account locks after three failures", users.isLockedOut("drlim"));
        check("Even the correct password is refused while locked",
                users.login("drlim", "doctor123") == null);
        users.resetLockout("drlim");
        check("An admin can clear the lockout", users.login("drlim", "doctor123") != null);

        // POLYMORPHISM: each role returns its own menu, so a role cannot navigate
        // to a screen it never listed.
        User admin = users.login("admin", "admin123");
        User mgr = users.login("mgrtan", "manager123");
        User doc = users.login("drlim", "doctor123");
        User pat = users.login("ahmadz", "patient123");

        check("Admin's menu includes Manage Users", menuContains(admin, "Manage Users"));
        check("Admin's menu includes Doctor Assignments", menuContains(admin, "Doctor Assignments"));
        check("Admin's menu includes Hospital Assets", menuContains(admin, "Hospital Assets"));
        check("Admin's menu includes Rates & Insurance", menuContains(admin, "Rates & Insurance"));

        check("Manager's menu includes Departments", menuContains(mgr, "Departments"));
        check("Manager's menu includes Doctor Roster", menuContains(mgr, "Doctor Roster"));
        check("Manager's menu includes Analytical Reports", menuContains(mgr, "Analytical Reports"));
        check("Manager cannot reach Manage Users", !menuContains(mgr, "Manage Users"));

        check("Doctor's menu includes Log Assessment", menuContains(doc, "Log Assessment"));
        check("Doctor's menu includes Prescriptions & Feedback",
                menuContains(doc, "Prescriptions & Feedback"));
        check("Doctor cannot reach Manage Users", !menuContains(doc, "Manage Users"));
        check("Doctor cannot reach Analytical Reports", !menuContains(doc, "Analytical Reports"));

        check("Patient's menu includes Book Appointment", menuContains(pat, "Book Appointment"));
        check("Patient's menu includes Medical History", menuContains(pat, "Medical History"));
        check("Patient's menu includes Give Feedback", menuContains(pat, "Give Feedback"));
        check("Patient cannot reach Manage Users", !menuContains(pat, "Manage Users"));
        check("Patient cannot reach Doctor Roster", !menuContains(pat, "Doctor Roster"));
        check("Patient cannot reach Analytical Reports", !menuContains(pat, "Analytical Reports"));

        // Every role must describe itself differently - a polymorphic call.
        check("Each role reports its own description",
                !admin.getRoleDescription().equals(doc.getRoleDescription())
                        && !doc.getRoleDescription().equals(pat.getRoleDescription()));
        check("The doctor's description includes their specialty",
                doc.getRoleDescription().contains("Cardiology"));
        check("The patient's description includes their age",
                pat.getRoleDescription().contains("age"));
    }

    private static boolean menuContains(User user, String label) {
        if (user == null) return false;
        for (String item : user.getMenuOptions()) {
            if (item.equals(label)) return true;
        }
        return false;
    }

    private static LocalDate nextDayOfWeek(DayOfWeek target) {
        LocalDate date = LocalDate.now().plusDays(1);
        while (date.getDayOfWeek() != target) date = date.plusDays(1);
        return date;
    }

    private WorkflowTest() { }
}
