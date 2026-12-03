package com.hms.util;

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
import com.hms.model.MedicalManager;
import com.hms.model.Patient;
import com.hms.model.Prescription;
import com.hms.model.RosterEntry;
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

import java.io.File;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Generates a realistic demonstration dataset in {@code data/}.
 * <p>
 * This class is a development and demonstration utility, not part of the running
 * application - {@code Main} never calls it. Run it once from the command line to
 * fill an empty system with plausible departments, staff, patients, rosters,
 * appointments, assessments, bills, prescriptions, lab results and feedback, so
 * that the screens and the analytical reports have something meaningful in them:
 * <pre>
 *   java -cp out com.hms.util.DemoDataSeeder
 * </pre>
 * Every date is generated relative to the day it is run, so the demo data never
 * looks stale.
 * <p>
 * The seeder refuses to run if {@code data/} already contains accounts, so it can
 * never silently destroy real work. Pass {@code --force} to wipe and regenerate.
 */
public final class DemoDataSeeder {

    private final UserService userService = new UserService();
    private final DepartmentService departmentService = new DepartmentService();
    private final AssessmentTypeService typeService = new AssessmentTypeService();
    private final InsuranceNetworkService insuranceService = new InsuranceNetworkService();
    private final WardService wardService = new WardService();
    private final RosterService rosterService = new RosterService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final AssessmentService assessmentService = new AssessmentService();
    private final BillingService billingService = new BillingService();
    private final PrescriptionService prescriptionService = new PrescriptionService();
    private final LabRequestService labRequestService = new LabRequestService();
    private final FeedbackService feedbackService = new FeedbackService();

    private final LocalDate today = LocalDate.now();

    private final List<Department> departments = new ArrayList<>();
    private final List<MedicalManager> managers = new ArrayList<>();
    private final List<Doctor> doctors = new ArrayList<>();
    private final List<Patient> patients = new ArrayList<>();
    private final List<AssessmentType> types = new ArrayList<>();

    public static void main(String[] args) {
        boolean force = args.length > 0 && "--force".equalsIgnoreCase(args[0]);
        DemoDataSeeder seeder = new DemoDataSeeder();

        if (force) {
            seeder.wipe();
        } else if (FileStorage.hasData("users.txt")) {
            System.out.println("data/ already contains accounts - nothing was changed.");
            System.out.println("Run with --force to erase the data folder and regenerate it.");
            return;
        }
        seeder.seed();
    }

    /** Deletes every generated .txt file so the dataset can be rebuilt from scratch. */
    public void wipe() {
        File dir = new File(FileStorage.DATA_DIR);
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isFile() && f.getName().endsWith(".txt") && !f.delete()) {
                System.err.println("Could not delete " + f.getName());
            }
        }
        System.out.println("Cleared " + FileStorage.DATA_DIR + "/");
    }

    /** Builds the whole demonstration dataset, in dependency order. */
    public void seed() {
        FileStorage.ensureDataDir();
        seedInsurance();
        seedStaff();
        seedDepartments();
        linkManagersToDepartments();
        seedAssessmentTypes();
        seedAssets();
        seedPatients();
        seedRoster();
        seedClinicalHistory();
        seedUpcomingAppointments();
        summarise();
    }

    // ---------------- reference data ----------------

    private void seedInsurance() {
        insuranceService.seedDefaultsIfEmpty();
        if (insuranceService.findByName("Takaful Ikhlas") == null) {
            insuranceService.add(new InsuranceNetwork(insuranceService.nextId(),
                    "Takaful Ikhlas", 0.18, true));
        }
    }

    private void seedStaff() {
        userService.seedDefaultAdminIfEmpty();
        addAdmin("nurulafiqah", "Nurul Afiqah binti Rahman", "nurul.afiqah@apumedical.edu.my", "+60321101155");

        managers.add(addManager("drtanwm", "Dr Tan Wei Ming", "tan.weiming@apumedical.edu.my", "+60321101201"));
        managers.add(addManager("drpriyar", "Dr Priya Ramasamy", "priya.rama@apumedical.edu.my", "+60321101202"));
        managers.add(addManager("drhaikal", "Dr Haikal Iskandar", "haikal.iskandar@apumedical.edu.my", "+60321101203"));
    }

    private void seedDepartments() {
        departments.add(addDepartment("Cardiology",
                "Diagnosis and treatment of heart and vascular conditions.", managers.get(0)));
        departments.add(addDepartment("General Medicine",
                "First-line assessment, chronic disease review and general practice.", managers.get(1)));
        departments.add(addDepartment("Orthopaedics",
                "Musculoskeletal injury, joint and spine care.", managers.get(2)));
        departments.add(addDepartment("Paediatrics",
                "Medical care for infants, children and adolescents.", managers.get(1)));
        departments.add(addDepartment("Dermatology",
                "Skin, hair and nail conditions, including minor procedures.", managers.get(0)));

        // Doctors: name, username, specialty, department index, manager index
        doctors.add(addDoctor("drlimsh", "Dr Lim Siew Hoon", "Interventional Cardiology", 0, 0));
        doctors.add(addDoctor("drarjunm", "Dr Arjun Menon", "Cardiac Electrophysiology", 0, 0));
        doctors.add(addDoctor("drchewly", "Dr Chew Li Ying", "Internal Medicine", 1, 1));
        doctors.add(addDoctor("drfaizal", "Dr Faizal Hamzah", "Family Medicine", 1, 1));
        doctors.add(addDoctor("drsanjay", "Dr Sanjay Kumar", "Orthopaedic Surgery", 2, 2));
        doctors.add(addDoctor("drnadias", "Dr Nadia Sulaiman", "Sports Injury", 2, 2));
        doctors.add(addDoctor("drwongkm", "Dr Wong Kar Mun", "General Paediatrics", 3, 1));
        doctors.add(addDoctor("drameliat", "Dr Amelia Tan", "Medical Dermatology", 4, 0));
    }

    private void linkManagersToDepartments() {
        // Record on each manager the department they primarily oversee.
        managers.get(0).setDepartmentId(departments.get(0).getDepartmentId());
        managers.get(1).setDepartmentId(departments.get(1).getDepartmentId());
        managers.get(2).setDepartmentId(departments.get(2).getDepartmentId());
        for (MedicalManager m : managers) userService.updateUser(m);
    }

    private void seedAssessmentTypes() {
        types.add(addType("Cardiology Consultation", 0, 220.00, 30));
        types.add(addType("Echocardiogram Review", 0, 380.00, 45));
        types.add(addType("General Consultation", 1, 90.00, 20));
        types.add(addType("Chronic Disease Review", 1, 150.00, 30));
        types.add(addType("Executive Health Screening", 1, 450.00, 60));
        types.add(addType("Orthopaedic Consultation", 2, 180.00, 30));
        types.add(addType("Fracture Follow-up", 2, 120.00, 20));
        types.add(addType("Paediatric Consultation", 3, 110.00, 25));
        types.add(addType("Childhood Immunisation Review", 3, 85.00, 20));
        types.add(addType("Dermatology Consultation", 4, 160.00, 25));
    }

    private void seedAssets() {
        addAsset("Consultation Room 1", Ward.AssetType.CONSULTATION_ROOM, 1, "Block A, Level 1");
        addAsset("Consultation Room 2", Ward.AssetType.CONSULTATION_ROOM, 1, "Block A, Level 1");
        addAsset("Consultation Room 3", Ward.AssetType.CONSULTATION_ROOM, 1, "Block A, Level 2");
        addAsset("Consultation Room 4", Ward.AssetType.CONSULTATION_ROOM, 1, "Block A, Level 2");
        addAsset("Paediatric Clinic Room", Ward.AssetType.CONSULTATION_ROOM, 1, "Block C, Level 1");

        addAsset("Cardiac Ward", Ward.AssetType.INPATIENT_WARD, 18, "Block B, Level 3");
        addAsset("General Ward A", Ward.AssetType.INPATIENT_WARD, 30, "Block B, Level 2");
        addAsset("Paediatric Ward", Ward.AssetType.INPATIENT_WARD, 16, "Block C, Level 2");

        addAsset("Pathology Laboratory", Ward.AssetType.LAB, 6, "Block D, Level 1");
        addAsset("Haematology Laboratory", Ward.AssetType.LAB, 4, "Block D, Level 1");

        addAsset("X-ray Room 1", Ward.AssetType.IMAGING_ROOM, 2, "Block D, Level 2");
        addAsset("CT & MRI Suite", Ward.AssetType.IMAGING_ROOM, 2, "Block D, Level 2");
    }

    private void seedPatients() {
        patients.add(addPatient("ahmadzul", "Ahmad Zulkifli bin Osman", "1985-03-14", "MediShield"));
        patients.add(addPatient("meilingt", "Tan Mei Ling", "1992-11-02", "Great Eastern"));
        patients.add(addPatient("rajeshk", "Rajesh Kumaran", "1978-07-25", "None"));
        patients.add(addPatient("sitinurh", "Siti Nurhaliza binti Yusof", "1999-01-30", "AIA Health"));
        patients.add(addPatient("danielng", "Daniel Ng Wei Jie", "2001-09-08", "Prudential Care"));
        patients.add(addPatient("kavithad", "Kavitha Devi", "1968-05-19", "Takaful Ikhlas"));
        patients.add(addPatient("hafizahm", "Hafizah binti Musa", "1990-12-11", "MediShield"));
        patients.add(addPatient("lowchunk", "Low Chun Keat", "1974-02-27", "None"));
        patients.add(addPatient("aishahbr", "Aishah binti Rosli", "2016-06-05", "Allianz Medical"));
        patients.add(addPatient("vincentl", "Vincent Lee Kok Wai", "1983-08-16", "Great Eastern"));

        // A deactivated account, so the Manage Users screen shows both states.
        Patient former = addPatient("gohyewfa", "Goh Yew Fatt", "1955-04-09", "None");
        userService.deactivateUser(former.getUserId());
    }

    private void seedRoster() {
        // A realistic mixed rota: most doctors weekdays, some covering the weekend.
        assignWeek(doctors.get(0), RosterEntry.Shift.MORNING, "Monday", "Tuesday", "Wednesday", "Thursday", "Friday");
        assignWeek(doctors.get(1), RosterEntry.Shift.EVENING, "Monday", "Wednesday", "Friday");
        assignWeek(doctors.get(1), RosterEntry.Shift.MORNING, "Saturday");
        assignWeek(doctors.get(2), RosterEntry.Shift.MORNING, "Monday", "Tuesday", "Wednesday", "Thursday", "Friday");
        assignWeek(doctors.get(3), RosterEntry.Shift.EVENING, "Tuesday", "Thursday");
        assignWeek(doctors.get(3), RosterEntry.Shift.MORNING, "Saturday", "Sunday");
        assignWeek(doctors.get(4), RosterEntry.Shift.MORNING, "Monday", "Wednesday", "Friday");
        assignWeek(doctors.get(5), RosterEntry.Shift.MORNING, "Tuesday", "Thursday");
        assignWeek(doctors.get(5), RosterEntry.Shift.EVENING, "Saturday");
        assignWeek(doctors.get(6), RosterEntry.Shift.MORNING, "Monday", "Tuesday", "Wednesday", "Thursday", "Friday");
        assignWeek(doctors.get(7), RosterEntry.Shift.EVENING, "Monday", "Tuesday", "Wednesday");
    }

    // ---------------- clinical history ----------------

    /**
     * Builds a run of completed past visits, each with its assessment, bill,
     * prescription and (for some) a lab request that has already been fulfilled.
     */
    private void seedClinicalHistory() {
        record(0, 0, 0, 34, "128/82", 76, "36.8",
                "Patient reports occasional exertional chest tightness over the past six weeks, "
                        + "relieved by rest. No syncope. Non-smoker.",
                "Stable angina, likely single-vessel disease. For exercise stress testing.",
                "Bisoprolol", "2.5 mg", "Once daily", 30,
                "Take in the morning. Report any marked fatigue or dizziness.",
                LabRequest.RequestType.LAB_TEST,
                "Full lipid profile and troponin to risk-stratify.",
                "Total cholesterol 6.4 mmol/L (raised), LDL 4.1 mmol/L, HDL 1.0 mmol/L, "
                        + "troponin T <14 ng/L (normal).",
                26, 5, 5, "Dr Lim explained everything very clearly and did not rush me at all.");

        // Deliberately left unrated so the patient's "Rate Your Care" screen has a
        // completed visit waiting for feedback when the system is first demonstrated.
        record(0, 2, 2, 22, "126/80", 74, "36.6",
                "Follow-up after starting bisoprolol. Reports the chest tightness has settled "
                        + "and is tolerating the medication well.",
                "Stable angina, responding to treatment. Continue current dose.",
                "Bisoprolol", "2.5 mg", "Once daily", 60,
                "Continue as before. Bring the repeat prescription to your next review.",
                null, null, null,
                4, 0, 0, "");

        record(1, 2, 2, 18, "118/76", 72, "36.5",
                "Routine annual review. Well controlled type 2 diabetes, no new symptoms. "
                        + "Adherent to metformin.",
                "Type 2 diabetes mellitus, stable. Continue current management.",
                "Metformin", "1000 mg", "Twice daily", 90,
                "Take with food to reduce gastric upset.",
                LabRequest.RequestType.LAB_TEST,
                "HbA1c and renal function for annual diabetic review.",
                "HbA1c 6.7% (target met). eGFR 88 mL/min/1.73m2, creatinine 74 umol/L - normal.",
                21, 5, 4, "Efficient visit and the blood test result came back quickly.");

        record(2, 4, 5, 58, "142/90", 88, "37.4",
                "Fell from a ladder two days ago, landing on an outstretched right arm. "
                        + "Marked swelling and reduced range of movement at the wrist.",
                "Suspected distal radius fracture, right wrist. Immobilised pending imaging.",
                "Paracetamol", "1 g", "Four times daily", 7,
                "Do not exceed 4 g in 24 hours. Keep the arm elevated.",
                LabRequest.RequestType.XRAY,
                "Right wrist X-ray, two views, to confirm distal radius fracture.",
                "Undisplaced fracture of the distal radius confirmed. No intra-articular extension. "
                        + "Cast immobilisation recommended for six weeks.",
                14, 4, 4, "Long wait at reception but the doctor himself was excellent.");

        record(3, 6, 7, 12, "104/68", 96, "36.9",
                "Mother reports three days of dry cough and mild coryza. Child eating and "
                        + "drinking normally, no respiratory distress.",
                "Viral upper respiratory tract infection. Supportive care advised.",
                "Paracetamol suspension", "250 mg/5 ml", "Every 6 hours", 5,
                "Give only if febrile or distressed. Encourage fluids.",
                null, null, null,
                9, 5, 5, "Dr Wong was wonderful with my daughter and very patient with my questions.");

        record(4, 7, 9, 41, "126/80", 74, "36.6",
                "Persistent itchy plaques on both elbows and the scalp for four months. "
                        + "Family history of psoriasis.",
                "Chronic plaque psoriasis, moderate. Topical therapy commenced.",
                "Betamethasone valerate 0.1%", "Thin layer", "Twice daily", 28,
                "Apply to affected areas only. Do not use on the face.",
                null, null, null,
                7, 4, 3, "Treatment is working well. The clinic waiting area was rather crowded.");

        record(5, 2, 4, 63, "158/96", 92, "37.1",
                "Attended for executive health screening. Reports poor sleep and a stressful "
                        + "workload. Blood pressure elevated on three readings today.",
                "Newly diagnosed stage 2 hypertension. Lifestyle advice given, treatment started.",
                "Amlodipine", "5 mg", "Once daily", 60,
                "Report any ankle swelling. Review blood pressure in four weeks.",
                LabRequest.RequestType.LAB_TEST,
                "Renal profile, fasting glucose and lipids for new hypertension work-up.",
                "Sodium 139, potassium 4.2, creatinine 81 umol/L. Fasting glucose 5.8 mmol/L. "
                        + "Total cholesterol 5.9 mmol/L - all within or near normal limits.",
                5, 5, 4, "Thorough screening and the results were explained properly.");

        record(6, 1, 1, 72, "150/94", 104, "37.8",
                "Presented with palpitations and breathlessness on minimal exertion. "
                        + "Irregular pulse noted on examination.",
                "New atrial fibrillation with rapid ventricular response. For urgent rate control "
                        + "and anticoagulation assessment.",
                "Apixaban", "5 mg", "Twice daily", 30,
                "Do not miss doses. Report any unusual bleeding immediately.",
                LabRequest.RequestType.IMAGING,
                "Transthoracic echocardiogram to assess left atrial size and ventricular function.",
                "Left atrium mildly dilated at 42 mm. Left ventricular ejection fraction 55% "
                        + "(preserved). No significant valvular disease.",
                3, 5, 5, "Seen very quickly given how worried I was. Excellent care.");

        record(7, 5, 6, 29, "122/78", 80, "36.7",
                "Six-week review following ankle inversion injury sustained while playing futsal. "
                        + "Swelling resolved, weight-bearing comfortably.",
                "Resolving grade II lateral ligament sprain. For structured rehabilitation.",
                "Ibuprofen", "400 mg", "Three times daily", 10,
                "Take after food. Stop if any stomach discomfort develops.",
                null, null, null,
                2, 4, 5, "Good practical advice on getting back to sport safely.");

        // A request raised today that Admin has not yet actioned - so the
        // Lab / Imaging screen has live pending work to demonstrate.
        LabRequest pending = new LabRequest(labRequestService.nextId(),
                doctors.get(0).getUserId(), patients.get(9).getUserId(), "",
                LabRequest.RequestType.LAB_TEST,
                "Baseline lipids and thyroid function before starting therapy.",
                LabRequest.Status.PENDING, today.toString(), "", "", "");
        labRequestService.add(pending);

        // A second request already scheduled into a room but not yet reported.
        LabRequest scheduled = new LabRequest(labRequestService.nextId(),
                doctors.get(4).getUserId(), patients.get(7).getUserId(), "",
                LabRequest.RequestType.XRAY,
                "Left knee X-ray, weight-bearing, for suspected osteoarthritis.",
                LabRequest.Status.PENDING, today.minusDays(1).toString(), "", "", "");
        labRequestService.add(scheduled);
        List<Ward> imaging = wardService.getAvailableByType(Ward.AssetType.IMAGING_ROOM);
        if (!imaging.isEmpty()) {
            labRequestService.scheduleIntoRoom(scheduled.getRequestId(),
                    imaging.get(0).getWardId());
        }
    }

    /**
     * Creates one complete historical episode of care: a completed appointment, the
     * assessment logged against it, the bill it raised, a prescription, optionally a
     * fulfilled diagnostic request, and the patient's feedback.
     */
    private void record(int patientIndex, int doctorIndex, int typeIndex, int severity,
                        String bp, int hr, String temp, String notes, String diagnosis,
                        String medication, String dosage, String frequency, int days,
                        String instructions, LabRequest.RequestType labType,
                        String labQuestion, String labResult,
                        int daysAgo, int doctorRating, int facilityRating, String comment) {

        Patient patient = patients.get(patientIndex);
        Doctor doctor = doctors.get(doctorIndex);
        AssessmentType type = types.get(typeIndex);
        LocalDate visitDate = pastVisitDate(doctor, daysAgo);
        String slot = firstSlotFor(doctor, visitDate);

        // 1. the appointment, already completed
        Appointment appointment = new Appointment(appointmentService.nextId(),
                patient.getUserId(), doctor.getUserId(), visitDate.toString(), slot,
                Appointment.Status.COMPLETED, allocateConsultationRoom(), shortReason(diagnosis));
        appointmentService.add(appointment);

        // 2. the clinical assessment
        String vitals = "BP: " + bp + ", HR: " + hr + " bpm, Temp: " + temp + " C";
        Assessment assessment = new Assessment(assessmentService.nextId(),
                patient.getUserId(), doctor.getUserId(), type.getTypeId(),
                appointment.getAppointmentId(), visitDate.toString(), severity,
                vitals, "", notes, diagnosis);
        assessmentService.add(assessment);

        // 3. the bill it raises, priced on the day of the visit
        Billing bill = billingService.createBillForAssessment(
                assessment, type, patient, visitDate.toString());
        // Older bills have been settled; the two most recent remain outstanding.
        if (daysAgo > 6) billingService.markPaid(bill.getBillId());

        // 4. the prescription
        prescriptionService.add(new Prescription(prescriptionService.nextId(),
                assessment.getAssessmentId(), patient.getUserId(), doctor.getUserId(),
                medication, dosage, frequency, days, instructions, visitDate.toString()));

        // 5. the diagnostic request, raised and fulfilled
        if (labType != null) {
            LabRequest request = new LabRequest(labRequestService.nextId(),
                    doctor.getUserId(), patient.getUserId(), assessment.getAssessmentId(),
                    labType, labQuestion, LabRequest.Status.PENDING,
                    visitDate.toString(), "", "", "");
            labRequestService.add(request);

            List<Ward> rooms = wardService.getAvailableByType(labType.getRequiredAsset());
            if (!rooms.isEmpty()) {
                labRequestService.scheduleIntoRoom(request.getRequestId(),
                        rooms.get(0).getWardId());
            }
            // completeWithResult also writes the finding onto the assessment.
            labRequestService.completeWithResult(request.getRequestId(), labResult);
        }

        // 6. the patient's feedback on the visit.
        //    A rating of 0 means "this visit is deliberately left unrated", so the
        //    patient's Give Feedback screen always has something to demonstrate.
        if (doctorRating > 0) {
            feedbackService.add(new Feedback(feedbackService.nextId(), patient.getUserId(),
                    doctor.getUserId(), appointment.getAppointmentId(),
                    doctorRating, facilityRating, comment,
                    visitDate.plusDays(1).toString()));
        }
    }

    /** Books a handful of future appointments so the diaries are not empty. */
    private void seedUpcomingAppointments() {
        book(0, 0, 3, Appointment.Status.CONFIRMED, "Stress test results review");
        book(2, 2, 5, Appointment.Status.CONFIRMED, "Six-month diabetic review");
        book(4, 6, 2, Appointment.Status.PENDING, "Persistent cough in a 9-year-old");
        book(5, 0, 7, Appointment.Status.PENDING, "Blood pressure follow-up");
        book(7, 5, 4, Appointment.Status.CONFIRMED, "Ankle rehabilitation progress check");
        book(9, 3, 6, Appointment.Status.PENDING, "General health concerns");
        book(1, 7, 9, Appointment.Status.CONFIRMED, "Review of eczema treatment");
    }

    private void book(int patientIndex, int doctorIndex, int daysAhead,
                      Appointment.Status status, String reason) {
        Patient patient = patients.get(patientIndex);
        Doctor doctor = doctors.get(doctorIndex);
        LocalDate date = nextWorkingDate(doctor, today.plusDays(daysAhead));
        if (date == null) return; // this doctor has no rostered day in the search window

        List<String> free = appointmentService.availableSlotsFor(doctor.getUserId(), date.toString());
        if (free.isEmpty()) return;

        String room = (status == Appointment.Status.CONFIRMED) ? allocateConsultationRoom() : "";
        appointmentService.add(new Appointment(appointmentService.nextId(),
                patient.getUserId(), doctor.getUserId(), date.toString(),
                free.get(free.size() / 2), status, room, reason));
    }

    // ---------------- helpers ----------------

    /** Walks back from {@code daysAgo} to the nearest date the doctor was rostered. */
    private LocalDate pastVisitDate(Doctor doctor, int daysAgo) {
        LocalDate candidate = today.minusDays(daysAgo);
        for (int i = 0; i < 7; i++) {
            if (isRostered(doctor, candidate)) return candidate;
            candidate = candidate.minusDays(1);
        }
        return today.minusDays(daysAgo);
    }

    /** Walks forward from a date to the next day the doctor actually works. */
    private LocalDate nextWorkingDate(Doctor doctor, LocalDate from) {
        LocalDate candidate = from;
        for (int i = 0; i < 14; i++) {
            if (isRostered(doctor, candidate)) return candidate;
            candidate = candidate.plusDays(1);
        }
        return null;
    }

    private boolean isRostered(Doctor doctor, LocalDate date) {
        return rosterService.findByDoctorAndDay(doctor.getUserId(), dayName(date)) != null;
    }

    private static String dayName(LocalDate date) {
        DayOfWeek dow = date.getDayOfWeek();
        return dow.getDisplayName(TextStyle.FULL, Locale.ENGLISH);
    }

    /** A free slot for the doctor on that date, falling back to a sensible default. */
    private String firstSlotFor(Doctor doctor, LocalDate date) {
        List<String> free = appointmentService.availableSlotsFor(doctor.getUserId(), date.toString());
        if (!free.isEmpty()) return free.get(Math.min(2, free.size() - 1));
        List<String> all = appointmentService.allSlotsFor(doctor.getUserId(), date.toString());
        return all.isEmpty() ? "10:00" : all.get(0);
    }

    private int roomCursor = 0;

    /** Round-robins across the consultation rooms so allocations look spread out. */
    private String allocateConsultationRoom() {
        List<Ward> rooms = wardService.getAvailableByType(Ward.AssetType.CONSULTATION_ROOM);
        if (rooms.isEmpty()) return "";
        Ward chosen = rooms.get(roomCursor % rooms.size());
        roomCursor++;
        return chosen.getWardId();
    }

    private static String shortReason(String diagnosis) {
        String s = diagnosis.split("\\.")[0];
        return s.length() <= 60 ? s : s.substring(0, 59);
    }

    // ---------------- small factory methods ----------------

    private void addAdmin(String username, String name, String email, String phone) {
        AdminStaff admin = new AdminStaff(userService.generateUserId(), username,
                "admin123", name, email, phone);
        userService.addUser(admin);
    }

    private MedicalManager addManager(String username, String name, String email, String phone) {
        MedicalManager m = new MedicalManager(userService.generateUserId(), username,
                "manager123", name, email, phone, "");
        userService.addUser(m);
        return m;
    }

    private Doctor addDoctor(String username, String name, String specialty,
                             int departmentIndex, int managerIndex) {
        Doctor d = new Doctor(userService.generateUserId(), username, "doctor123", name,
                username + "@apumedical.edu.my", "+6031211" + (3000 + doctors.size()),
                departments.get(departmentIndex).getDepartmentId(), specialty,
                managers.get(managerIndex).getUserId());
        userService.addUser(d);
        return d;
    }

    private Patient addPatient(String username, String name, String dob, String insurance) {
        Patient p = new Patient(userService.generateUserId(), username, "patient123", name,
                username + "@example.com", "+60123" + (400000 + patients.size() * 137),
                dob, insurance);
        userService.addUser(p);
        return p;
    }

    private Department addDepartment(String name, String description, MedicalManager manager) {
        Department d = new Department(departmentService.nextId(), name, description,
                manager.getUserId());
        departmentService.add(d);
        return d;
    }

    private AssessmentType addType(String name, int departmentIndex, double cost, int minutes) {
        AssessmentType t = new AssessmentType(typeService.nextId(), name,
                departments.get(departmentIndex).getDepartmentId(), cost, minutes);
        typeService.add(t);
        return t;
    }

    private void addAsset(String name, Ward.AssetType type, int capacity, String location) {
        wardService.add(new Ward(wardService.nextId(), name, type, capacity, true, location));
    }

    private void assignWeek(Doctor doctor, RosterEntry.Shift shift, String... days) {
        for (String day : days) {
            rosterService.assignShift(doctor.getUserId(), day, shift);
        }
    }

    // ---------------- report ----------------

    private void summarise() {
        System.out.println("Demonstration dataset written to " + FileStorage.DATA_DIR + "/");
        System.out.println("  Users              : " + userService.count()
                + "  (" + userService.getAllAdmins().size() + " admin, "
                + userService.getAllManagers().size() + " manager, "
                + userService.getAllDoctors().size() + " doctor, "
                + userService.getAllPatients().size() + " patient)");
        System.out.println("  Departments        : " + departmentService.count());
        System.out.println("  Assessment types   : " + typeService.count());
        System.out.println("  Insurance networks : " + insuranceService.count());
        System.out.println("  Physical assets    : " + wardService.count());
        System.out.println("  Roster shifts      : " + rosterService.count());
        System.out.println("  Appointments       : " + appointmentService.count());
        System.out.println("  Assessments        : " + assessmentService.count());
        System.out.println("  Bills              : " + billingService.count());
        System.out.println("  Prescriptions      : " + prescriptionService.count());
        System.out.println("  Lab/imaging        : " + labRequestService.count());
        System.out.println("  Feedback           : " + feedbackService.count());
        System.out.println();
        System.out.println("Sign in with:  admin/admin123, drtanwm/manager123, "
                + "drlimsh/doctor123, ahmadzul/patient123");
    }
}
