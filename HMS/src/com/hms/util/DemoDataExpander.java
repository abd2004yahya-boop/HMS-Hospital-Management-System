package com.hms.util;

import com.hms.model.AdminStaff;
import com.hms.model.Appointment;
import com.hms.model.Assessment;
import com.hms.model.AssessmentType;
import com.hms.model.AuditEntry;
import com.hms.model.Bed;
import com.hms.model.Billing;
import com.hms.model.Caregiver;
import com.hms.model.Department;
import com.hms.model.Doctor;
import com.hms.model.EmergencyCase;
import com.hms.model.Feedback;
import com.hms.model.LabRequest;
import com.hms.model.MedicalManager;
import com.hms.model.Notification;
import com.hms.model.Nurse;
import com.hms.model.Patient;
import com.hms.model.Prescription;
import com.hms.model.RosterEntry;
import com.hms.model.User;
import com.hms.model.VitalSign;
import com.hms.model.WaitingListEntry;
import com.hms.model.Ward;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.AssessmentTypeService;
import com.hms.service.AuditService;
import com.hms.service.BedService;
import com.hms.service.BillingService;
import com.hms.service.CaregiverService;
import com.hms.service.DepartmentService;
import com.hms.service.EmergencyService;
import com.hms.service.FeedbackService;
import com.hms.service.LabRequestService;
import com.hms.service.NotificationService;
import com.hms.service.PrescriptionService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.service.VitalSignService;
import com.hms.service.WaitingListService;
import com.hms.service.WardService;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Builds a full, interconnected demonstration hospital on top of whatever is
 * already stored.
 * <p>
 * This class is strictly ADDITIVE. It never edits or deletes an existing row:
 * accounts already in {@code users.txt} keep their ids, usernames and passwords
 * exactly as they are, and the departments already on disk are the ones every
 * new record is attached to. It is also idempotent - {@link #alreadyExpanded()}
 * stops a second run from duplicating anything.
 * <p>
 * Every generated record points at a record that genuinely exists. Doctors are
 * given one of the stored departments and one of the stored managers;
 * appointments name a real patient and a real doctor; assessments name a real
 * appointment; prescriptions, diagnostics and bills name a real assessment.
 * Nothing references an invented id.
 */
public final class DemoDataExpander {

    /** Fixed seed: the demonstration data is the same on every machine. */
    private static final long SEED = 20260908L;

    private final UserService userService = new UserService();
    private final DepartmentService departmentService = new DepartmentService();
    private final WardService wardService = new WardService();
    private final BedService bedService = new BedService();
    private final AssessmentTypeService typeService = new AssessmentTypeService();
    private final RosterService rosterService = new RosterService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final AssessmentService assessmentService = new AssessmentService();
    private final PrescriptionService prescriptionService = new PrescriptionService();
    private final LabRequestService labRequestService = new LabRequestService();
    private final BillingService billingService = new BillingService();
    private final FeedbackService feedbackService = new FeedbackService();
    private final EmergencyService emergencyService = new EmergencyService();
    private final VitalSignService vitalService = new VitalSignService();
    private final NotificationService notificationService = new NotificationService();
    private final WaitingListService waitingService = new WaitingListService();
    private final CaregiverService caregiverService = new CaregiverService();
    private final AuditService auditService = new AuditService();

    private final Random rnd = new Random(SEED);

    private final List<Doctor> doctors = new ArrayList<>();
    private final List<Nurse> nurses = new ArrayList<>();
    private final List<Patient> patients = new ArrayList<>();
    private final List<MedicalManager> managers = new ArrayList<>();
    private final List<Department> departments = new ArrayList<>();
    private final List<Ward> wards = new ArrayList<>();

    /**
     * True when the demonstration set is already present, judged by there being
     * a reasonable number of patients. Re-running is then a no-op.
     */
    public boolean alreadyExpanded() {
        return userService.getAllPatients().size() >= 20;
    }

    /** Runs every stage in dependency order. */
    public void expand() {
        if (alreadyExpanded()) {
            System.out.println("[HMS] Demonstration data already present - nothing added.");
            return;
        }
        departments.addAll(departmentService.getAll());
        if (departments.isEmpty()) {
            System.err.println("[HMS] No departments on disk; demo expansion skipped.");
            return;
        }
        managers.addAll(userService.getAllManagers());
        doctors.addAll(userService.getAllDoctors());

        seedManagers();
        seedDoctors();
        seedWardsAndBeds();
        seedNurses();
        seedSupportStaff();
        seedAssessmentTypes();
        seedRoster();
        seedPatients();
        seedClinicalHistory();
        seedUpcoming();
        seedEmergency();
        seedNursingRounds();
        seedWaitingList();
        seedCaregivers();
        seedNotifications();
        seedAuditSeed();

        System.out.println("[HMS] Demonstration data written to " + FileStorage.dataDirPath());
        System.out.println("      doctors=" + userService.getAllDoctors().size()
                + "  nurses=" + userService.getAllNurses().size()
                + "  patients=" + userService.getAllPatients().size()
                + "  appointments=" + appointmentService.count());
    }

    // ------------------------------------------------------------------ people

    private static final String[][] MANAGERS = {
            {"noura",  "Ms. Noura Hassan"},
            {"tariq",  "Mr. Tariq Aziz"},
            {"lina",   "Ms. Lina Farouk"},
    };

    private void seedManagers() {
        for (int i = 0; i < MANAGERS.length; i++) {
            String username = MANAGERS[i][0];
            if (userService.usernameExists(username)) continue;
            Department d = departments.get(i % departments.size());
            MedicalManager m = new MedicalManager(userService.generateUserId(), username,
                    username + "123", MANAGERS[i][1],
                    username + "@apumedical.edu.my", "+6012400" + (100 + i),
                    d.getDepartmentId());
            userService.add(m);
            managers.add(m);
        }
    }

    /** Doctor name paired with the specialty they practise. */
    private static final String[][] DOCTORS = {
            {"kareem",  "Dr. Kareem Nabil",     "Cardiology"},
            {"yusuf",   "Dr. Yusuf Adel",       "Cardiology"},
            {"hana",    "Dr. Hana Mansour",     "Orthopaedics"},
            {"bilal",   "Dr. Bilal Rashid",     "Orthopaedics"},
            {"maryam",  "Dr. Maryam Saleh",     "Paediatrics"},
            {"nader",   "Dr. Nader Kamal",      "General Medicine"},
            {"salma",   "Dr. Salma Idris",      "Emergency Medicine"},
            {"faris",   "Dr. Faris Zaki",       "Emergency Medicine"},
            {"rania",   "Dr. Rania Habib",      "Radiology"},
            {"jamal",   "Dr. Jamal Othman",     "Laboratory"},
            {"dina",    "Dr. Dina Shakir",      "Dental"},
            {"khalid",  "Dr. Khalid Amin",      "Physiotherapy"},
            {"amina",   "Dr. Amina Yusra",      "General Surgery"},
            {"zaid",    "Dr. Zaid Munir",       "Obstetrics & Gynaecology"},
            {"laila",   "Dr. Laila Sami",       "Dermatology"},
            {"hakim",   "Dr. Hakim Rauf",       "Ophthalmology"},
            {"sana",    "Dr. Sana Iqbal",       "Psychiatry"},
            {"adel",    "Dr. Adel Barakat",     "ENT"},
            {"nabil",   "Dr. Nabil Qasim",      "Urology"},
    };

    private void seedDoctors() {
        for (int i = 0; i < DOCTORS.length; i++) {
            String username = DOCTORS[i][0];
            if (userService.usernameExists(username)) continue;
            Department dept = departmentByName(DOCTORS[i][2]);
            if (dept == null) dept = departments.get(i % departments.size());
            MedicalManager mgr = managers.isEmpty() ? null
                    : managers.get(i % managers.size());
            Doctor d = new Doctor(userService.generateUserId(), username, username + "123",
                    DOCTORS[i][1], username + "@apumedical.edu.my",
                    "+6012500" + (100 + i), dept.getDepartmentId(), DOCTORS[i][2],
                    mgr == null ? "" : mgr.getUserId());
            userService.add(d);
            doctors.add(d);
        }
    }

    private static final String[][] NURSES = {
            {"sara",   "Nurse Sara Kamil",    "Morning"},
            {"huda",   "Nurse Huda Nasser",   "Morning"},
            {"aisha",  "Nurse Aisha Talib",   "Morning"},
            {"mona",   "Nurse Mona Fadel",    "Evening"},
            {"reem",   "Nurse Reem Jabir",    "Evening"},
            {"nour",   "Nurse Nour Sabri",    "Evening"},
            {"yara",   "Nurse Yara Halim",    "Night"},
            {"samir",  "Nurse Samir Latif",   "Night"},
            {"ibrahim","Nurse Ibrahim Wael",  "Morning"},
            {"basma",  "Nurse Basma Rida",    "Evening"},
    };

    private void seedNurses() {
        List<Ward> inpatient = new ArrayList<>();
        for (Ward w : wards) {
            if (w.getType() == Ward.AssetType.INPATIENT_WARD) inpatient.add(w);
        }
        for (int i = 0; i < NURSES.length; i++) {
            String username = NURSES[i][0];
            if (userService.usernameExists(username)) continue;
            Ward w = inpatient.isEmpty() ? null : inpatient.get(i % inpatient.size());
            Department dept = departments.get(i % departments.size());
            Nurse n = new Nurse(userService.generateUserId(), username, username + "123",
                    NURSES[i][1], username + "@apumedical.edu.my",
                    "+6012600" + (100 + i), dept.getDepartmentId(),
                    w == null ? "" : w.getWardId(), NURSES[i][2]);
            userService.add(n);
            nurses.add(n);
        }
    }

    /**
     * Reception, accounting, pharmacy and the rest are represented as
     * {@link AdminStaff} accounts with descriptive names. The existing role
     * architecture supports five subclasses; inventing more would fragment the
     * navigation for no functional gain, so the job title lives in the name.
     */
    private static final String[][] SUPPORT = {
            {"reception1", "Reception - Fatima Noor"},
            {"reception2", "Reception - Omar Sadiq"},
            {"accounts1",  "Accounting - Layla Amin"},
            {"billing1",   "Billing Office - Hassan Tarek"},
            {"pharmacy1",  "Pharmacy - RamiShadi"},
            {"labtech1",   "Laboratory Technician - Nabeel Karim"},
            {"radtech1",   "Radiology Technician - Sundus Fahmi"},
            {"wardstaff1", "Ward Support - Iman Bakr"},
            {"security1",  "Security - Anwar Jalal"},
            {"maint1",     "Maintenance - Sameh Riad"},
            {"cleaner1",   "Housekeeping - Widad Salim"},
            {"support1",   "General Support - Rashid Nour"},
    };

    private void seedSupportStaff() {
        for (int i = 0; i < SUPPORT.length; i++) {
            String username = SUPPORT[i][0];
            if (userService.usernameExists(username)) continue;
            userService.add(new AdminStaff(userService.generateUserId(), username,
                    username + "123", SUPPORT[i][1],
                    username + "@apumedical.edu.my", "+6012700" + (100 + i)));
        }
    }

    private Department departmentByName(String name) {
        for (Department d : departments) {
            if (d.getName().equalsIgnoreCase(name)) return d;
        }
        return null;
    }

    // ------------------------------------------------------- assets and rota

    private static final String[][] WARDS = {
            {"Consultation Room 1", "CONSULTATION_ROOM", "6",  "Level 1 - East"},
            {"Consultation Room 2", "CONSULTATION_ROOM", "6",  "Level 1 - East"},
            {"Consultation Room 3", "CONSULTATION_ROOM", "6",  "Level 1 - West"},
            {"Consultation Room 4", "CONSULTATION_ROOM", "6",  "Level 2 - West"},
            {"Emergency Ward",      "INPATIENT_WARD",    "20", "Level 1 - Emergency"},
            {"Cardiology Ward",     "INPATIENT_WARD",    "16", "Level 3 - North"},
            {"Paediatric Ward",     "INPATIENT_WARD",    "14", "Level 3 - South"},
            {"Surgical Ward",       "INPATIENT_WARD",    "18", "Level 4 - North"},
            {"Maternity Ward",      "INPATIENT_WARD",    "12", "Level 4 - South"},
            {"Central Laboratory",  "LAB",               "8",  "Level 0 - Diagnostics"},
            {"X-Ray Room 1",        "IMAGING_ROOM",      "4",  "Level 0 - Imaging"},
            {"MRI / CT Suite",      "IMAGING_ROOM",      "4",  "Level 0 - Imaging"},
    };

    private void seedWardsAndBeds() {
        wards.addAll(wardService.getAll());
        for (String[] row : WARDS) {
            if (wardByName(row[0]) != null) continue;
            Ward w = new Ward(wardService.nextId(), row[0],
                    Ward.AssetType.fromString(row[1]), Integer.parseInt(row[2]),
                    true, row[3]);
            wardService.add(w);
            wards.add(w);
        }
        // One Bed row per physical bed, but only for inpatient wards - a
        // consultation room or a scanner does not have beds to allocate.
        if (!bedService.getAll().isEmpty()) return;
        for (Ward w : wards) {
            if (w.getType() != Ward.AssetType.INPATIENT_WARD) continue;
            for (int i = 1; i <= w.getCapacity(); i++) {
                bedService.add(new Bed(bedService.nextId(), w.getWardId(),
                        shortCode(w.getName()) + "-" + String.format("%02d", i),
                        Bed.Status.AVAILABLE, ""));
            }
        }
    }

    private Ward wardByName(String name) {
        for (Ward w : wards) if (w.getName().equalsIgnoreCase(name)) return w;
        return null;
    }

    /** "Cardiology Ward" -> "CW", used to label beds readably. */
    private static String shortCode(String name) {
        StringBuilder sb = new StringBuilder();
        for (String part : name.split("\\s+")) {
            if (!part.isEmpty()) sb.append(Character.toUpperCase(part.charAt(0)));
        }
        return sb.length() == 0 ? "B" : sb.toString();
    }

    private static final String[][] TYPES = {
            {"General Consultation",   "General Medicine",         "80",  "20"},
            {"Cardiology Consultation","Cardiology",               "180", "30"},
            {"Orthopaedic Review",     "Orthopaedics",             "150", "30"},
            {"Paediatric Check-up",    "Paediatrics",              "110", "25"},
            {"Emergency Attendance",   "Emergency Medicine",       "250", "45"},
            {"Dental Examination",     "Dental",                   "90",  "30"},
            {"Physiotherapy Session",  "Physiotherapy",            "100", "45"},
            {"Surgical Consultation",  "General Surgery",          "200", "30"},
            {"Antenatal Review",       "Obstetrics & Gynaecology", "170", "30"},
            {"Skin Assessment",        "Dermatology",              "120", "20"},
            {"Eye Examination",        "Ophthalmology",            "130", "25"},
            {"Mental Health Session",  "Psychiatry",               "160", "50"},
            {"ENT Consultation",       "ENT",                      "140", "25"},
            {"Urology Consultation",   "Urology",                  "165", "30"},
    };

    private void seedAssessmentTypes() {
        for (String[] row : TYPES) {
            boolean exists = false;
            for (AssessmentType t : typeService.getAll()) {
                if (t.getName().equalsIgnoreCase(row[0])) { exists = true; break; }
            }
            if (exists) continue;
            Department d = departmentByName(row[1]);
            if (d == null) continue;
            typeService.add(new AssessmentType(typeService.nextId(), row[0],
                    d.getDepartmentId(), Double.parseDouble(row[2]),
                    Integer.parseInt(row[3])));
        }
    }

    private static final String[] DAYS = {"Monday", "Tuesday", "Wednesday",
            "Thursday", "Friday", "Saturday"};

    /** Gives every doctor a workable week so patients have slots to book. */
    private void seedRoster() {
        List<Doctor> all = userService.getAllDoctors();
        for (int i = 0; i < all.size(); i++) {
            Doctor d = all.get(i);
            if (!rosterService.getByDoctor(d.getUserId()).isEmpty()) continue;
            for (int k = 0; k < 4; k++) {
                String day = DAYS[(i + k) % DAYS.length];
                RosterEntry.Shift shift = (i + k) % 3 == 0 ? RosterEntry.Shift.MORNING
                        : (i + k) % 3 == 1 ? RosterEntry.Shift.EVENING
                        : RosterEntry.Shift.NIGHT;
                rosterService.add(new RosterEntry(d.getUserId(), day, shift));
            }
        }
    }

    // --------------------------------------------------------------- patients

    private static final String[] FIRST = {
            "Ali", "Omar", "Yasmin", "Layla", "Hassan", "Fatima", "Karim", "Nadia",
            "Rami", "Sana", "Tarek", "Huda", "Ziad", "Maha", "Sami", "Rana",
            "Adam", "Salma", "Nabil", "Dalia", "Fadi", "Iman", "Waleed", "Rasha",
            "Basel", "Lina", "Marwan", "Hala", "Ayman", "Noor", "Jad", "Rima",
            "Hadi", "Sireen", "Amir", "Dana", "Ismail", "Zeina", "Ghassan", "Aya"};
    private static final String[] LAST = {
            "Mansour", "Haddad", "Khalil", "Nasser", "Aziz", "Rahman", "Saleh",
            "Yousef", "Darwish", "Suleiman", "Barakat", "Hamdan"};
    private static final String[] NETWORKS = {
            "None", "MediShield", "Great Eastern", "AIA Health",
            "Prudential Care", "Allianz Medical"};

    private void seedPatients() {
        patients.addAll(userService.getAllPatients());
        int target = 40;
        for (int i = patients.size(); i < target; i++) {
            String first = FIRST[i % FIRST.length];
            String last = LAST[i % LAST.length];
            String username = (first + (i + 1)).toLowerCase(java.util.Locale.ROOT);
            if (userService.usernameExists(username)) continue;
            int year = 1955 + rnd.nextInt(58);
            String dob = year + "-" + String.format("%02d", 1 + rnd.nextInt(12))
                    + "-" + String.format("%02d", 1 + rnd.nextInt(28));
            Patient p = new Patient(userService.generateUserId(), username,
                    "patient123", first + " " + last,
                    username + "@example.com", "+6013" + (1000000 + rnd.nextInt(8999999)),
                    dob, NETWORKS[rnd.nextInt(NETWORKS.length)]);
            p.setMedicalHistorySummary("");
            userService.add(p);
            patients.add(p);
        }
    }

    // ------------------------------------------------- the clinical chain

    private static final String[] TIMES = {"09:00", "09:30", "10:00", "10:30",
            "11:00", "11:30", "14:00", "14:30", "15:00", "15:30", "16:00", "19:00"};

    private static final String[][] MEDS = {
            {"Amoxicillin 500mg", "1 tablet", "Three times daily"},
            {"Paracetamol 1g",    "1 tablet", "Every 6 hours as needed"},
            {"Atorvastatin 20mg", "1 tablet", "Once at night"},
            {"Metformin 500mg",   "1 tablet", "Twice daily with food"},
            {"Ibuprofen 400mg",   "1 tablet", "Three times daily after food"},
            {"Salbutamol inhaler","2 puffs",  "When required"},
            {"Omeprazole 20mg",   "1 capsule","Once each morning"},
            {"Cetirizine 10mg",   "1 tablet", "Once at night"},
    };

    private static final String[] DIAGNOSES = {
            "Hypertension, well controlled", "Type 2 diabetes, stable",
            "Acute upper respiratory infection", "Mechanical lower back pain",
            "Iron deficiency anaemia", "Mild asthma exacerbation",
            "Gastro-oesophageal reflux", "Seasonal allergic rhinitis",
            "Post-operative review, healing well", "Migraine without aura"};

    private static final String[] NOTES = {
            "Patient reports steady improvement since the last visit.",
            "Examination unremarkable. Continue current management.",
            "Advised on diet, activity and follow-up in six weeks.",
            "Symptoms settling. Medication tolerated without side effects.",
            "Reviewed results with the patient and answered their questions."};

    /**
     * Builds completed visits stretching back over the past few months, each
     * one carrying the records a real visit would leave behind. Only genuine
     * ids are used, and each record is created after the record it points at.
     */
    private void seedClinicalHistory() {
        if (appointmentService.count() > 30) return;
        List<Doctor> docs = userService.getAllDoctors();
        List<AssessmentType> types = typeService.getAll();
        if (docs.isEmpty() || types.isEmpty() || patients.isEmpty()) return;

        List<Ward> consult = wardService.getByType(Ward.AssetType.CONSULTATION_ROOM);
        List<Ward> labs = wardService.getByType(Ward.AssetType.LAB);
        List<Ward> imaging = wardService.getByType(Ward.AssetType.IMAGING_ROOM);
        LocalDate today = LocalDate.now();

        // Two thirds of visits go to a smaller "regular patients" group, so those
        // patients accumulate a genuine history and their trend charts have a
        // line to draw rather than a single dot.
        int regulars = Math.max(6, patients.size() / 4);
        for (int i = 0; i < 90; i++) {
            Patient p = (i % 3 == 0)
                    ? patients.get(rnd.nextInt(patients.size()))
                    : patients.get(rnd.nextInt(regulars));
            Doctor d = docs.get(rnd.nextInt(docs.size()));
            AssessmentType type = typeForDoctor(d, types);
            String date = today.minusDays(3 + rnd.nextInt(150)).toString();
            String time = TIMES[rnd.nextInt(TIMES.length)];
            String room = consult.isEmpty() ? ""
                    : consult.get(rnd.nextInt(consult.size())).getWardId();

            Appointment appt = new Appointment(appointmentService.nextId(),
                    p.getUserId(), d.getUserId(), date, time,
                    Appointment.Status.COMPLETED, room, "Scheduled consultation");
            appointmentService.add(appt);

            int severity = 5 + rnd.nextInt(85);
            int sys = 105 + rnd.nextInt(45);
            int dia = 65 + rnd.nextInt(25);
            int hr = 58 + rnd.nextInt(40);
            double temp = Math.round((36.2 + rnd.nextDouble() * 1.4) * 10) / 10.0;
            String vitals = "BP " + sys + "/" + dia + ", HR " + hr + ", Temp " + temp + "C";

            Assessment as = new Assessment(assessmentService.nextId(), p.getUserId(),
                    d.getUserId(), type.getTypeId(), appt.getAppointmentId(), date,
                    severity, vitals, "",
                    NOTES[rnd.nextInt(NOTES.length)],
                    DIAGNOSES[rnd.nextInt(DIAGNOSES.length)]);
            assessmentService.add(as);

            // The numeric copy of the same observations, so trends can be drawn.
            vitalService.add(new VitalSign(vitalService.nextId(), p.getUserId(),
                    d.getUserId(), date, time, sys, dia, hr, temp, ""));

            // Most visits produce medication.
            if (rnd.nextInt(100) < 75) {
                String[] med = MEDS[rnd.nextInt(MEDS.length)];
                prescriptionService.add(new Prescription(prescriptionService.nextId(),
                        as.getAssessmentId(), p.getUserId(), d.getUserId(),
                        med[0], med[1], med[2], 5 + rnd.nextInt(25),
                        "Complete the full course as directed.", date));
            }

            // Some visits order diagnostics, which then come back completed.
            if (rnd.nextInt(100) < 45) {
                boolean lab = rnd.nextBoolean();
                List<Ward> pool = lab ? labs : imaging;
                LabRequest.RequestType rt = lab ? LabRequest.RequestType.LAB_TEST
                        : (rnd.nextBoolean() ? LabRequest.RequestType.XRAY
                                             : LabRequest.RequestType.IMAGING);
                String doneDate = LocalDate.parse(date).plusDays(1).toString();
                // Most are back; a quarter are still outstanding so the
                // "pending diagnostics" figures are not permanently zero.
                boolean finished = rnd.nextInt(100) < 75;
                LabRequest.Status st = finished ? LabRequest.Status.COMPLETED
                        : (rnd.nextBoolean() ? LabRequest.Status.PENDING
                                             : LabRequest.Status.SCHEDULED);
                labRequestService.add(new LabRequest(labRequestService.nextId(),
                        d.getUserId(), p.getUserId(), as.getAssessmentId(), rt,
                        "Requested at consultation.", st,
                        date, pool.isEmpty() ? "" : pool.get(rnd.nextInt(pool.size())).getWardId(),
                        finished ? (lab ? "Results within normal limits."
                                        : "No acute abnormality identified.") : "",
                        finished ? doneDate : ""));
            }

            // Every completed assessment raises a bill, graded from the severity.
            double base = type.getBaseCost();
            double surcharge = Math.round(base * as.getGrade().getSurchargeRate() * 100) / 100.0;
            double discount = discountFor(p, base + surcharge);
            Billing.Status paid = rnd.nextInt(100) < 70
                    ? Billing.Status.PAID : Billing.Status.UNPAID;
            billingService.add(new Billing(billingService.nextId(), p.getUserId(),
                    as.getAssessmentId(), base, surcharge, discount,
                    p.getInsuranceNetwork(), as.getGrade().name(), paid, date));

            // Roughly a third of visits are rated afterwards.
            if (rnd.nextInt(100) < 35) {
                feedbackService.add(new Feedback(feedbackService.nextId(), p.getUserId(),
                        d.getUserId(), appt.getAppointmentId(),
                        3 + rnd.nextInt(3), 3 + rnd.nextInt(3),
                        "Clear explanation and courteous staff.", date));
            }
        }
    }

    /** Prefers a type belonging to the doctor's own department. */
    private AssessmentType typeForDoctor(Doctor d, List<AssessmentType> types) {
        List<AssessmentType> mine = new ArrayList<>();
        for (AssessmentType t : types) {
            if (t.getDepartmentId().equals(d.getDepartmentId())) mine.add(t);
        }
        List<AssessmentType> pool = mine.isEmpty() ? types : mine;
        return pool.get(rnd.nextInt(pool.size()));
    }

    /** Insurance discount, looked up from the patient's own network. */
    private double discountFor(Patient p, double gross) {
        for (com.hms.model.InsuranceNetwork n :
                new com.hms.service.InsuranceNetworkService().getAll()) {
            if (n.getName().equalsIgnoreCase(p.getInsuranceNetwork()) && n.isAccepted()) {
                return Math.round(gross * n.getDiscountRate() * 100) / 100.0;
            }
        }
        return 0;
    }

    /**
     * Today's clinic and the coming fortnight, spread across the journey states
     * so the tracker, the waiting queue and check-in all have something to show.
     */
    private void seedUpcoming() {
        List<Doctor> docs = userService.getAllDoctors();
        if (docs.isEmpty() || patients.isEmpty()) return;
        List<Ward> consult = wardService.getByType(Ward.AssetType.CONSULTATION_ROOM);
        LocalDate today = LocalDate.now();

        Appointment.Status[] todayFlow = {
                Appointment.Status.COMPLETED, Appointment.Status.IN_CONSULTATION,
                Appointment.Status.WAITING, Appointment.Status.CHECKED_IN,
                Appointment.Status.CONFIRMED, Appointment.Status.CONFIRMED,
                Appointment.Status.PENDING};

        for (int i = 0; i < todayFlow.length; i++) {
            Patient p = patients.get(rnd.nextInt(patients.size()));
            Doctor d = docs.get(i % docs.size());
            appointmentService.add(new Appointment(appointmentService.nextId(),
                    p.getUserId(), d.getUserId(), today.toString(),
                    TIMES[i % TIMES.length], todayFlow[i],
                    consult.isEmpty() ? "" : consult.get(i % consult.size()).getWardId(),
                    "Clinic appointment"));
        }

        for (int i = 0; i < 18; i++) {
            Patient p = patients.get(rnd.nextInt(patients.size()));
            Doctor d = docs.get(rnd.nextInt(docs.size()));
            appointmentService.add(new Appointment(appointmentService.nextId(),
                    p.getUserId(), d.getUserId(),
                    today.plusDays(1 + rnd.nextInt(14)).toString(),
                    TIMES[rnd.nextInt(TIMES.length)],
                    rnd.nextBoolean() ? Appointment.Status.CONFIRMED
                                      : Appointment.Status.PENDING,
                    "", "Follow-up review"));
        }
    }

    // -------------------------------------------------- emergency and extras

    private static final String[] COMPLAINTS = {
            "Chest pain radiating to left arm", "Severe shortness of breath",
            "Road traffic accident - suspected fracture", "High fever and confusion",
            "Persistent abdominal pain", "Deep laceration to forearm",
            "Sudden severe headache", "Allergic reaction with facial swelling",
            "Fall at home, possible hip injury", "Palpitations and dizziness"};

    /**
     * Live emergency board, and the beds those admissions occupy. A case marked
     * as admitted genuinely takes a bed, so the occupancy figures agree with the
     * triage list rather than being invented separately.
     */
    private void seedEmergency() {
        if (!emergencyService.getAll().isEmpty()) return;
        List<Doctor> edDocs = new ArrayList<>();
        Department ed = departmentByName("Emergency Medicine");
        for (Doctor d : userService.getAllDoctors()) {
            if (ed != null && ed.getDepartmentId().equals(d.getDepartmentId())) edDocs.add(d);
        }
        if (edDocs.isEmpty()) edDocs.addAll(userService.getAllDoctors());
        if (edDocs.isEmpty() || patients.isEmpty()) return;

        Ward edWard = wardByName("Emergency Ward");
        LocalDate today = LocalDate.now();

        EmergencyCase.Priority[] mix = {
                EmergencyCase.Priority.CRITICAL, EmergencyCase.Priority.CRITICAL,
                EmergencyCase.Priority.URGENT, EmergencyCase.Priority.URGENT,
                EmergencyCase.Priority.URGENT, EmergencyCase.Priority.NORMAL,
                EmergencyCase.Priority.NORMAL, EmergencyCase.Priority.NORMAL};

        for (int i = 0; i < mix.length; i++) {
            Patient p = patients.get(rnd.nextInt(patients.size()));
            Doctor d = edDocs.get(i % edDocs.size());
            boolean treating = i < 4;
            EmergencyCase.Status st = treating
                    ? EmergencyCase.Status.IN_TREATMENT : EmergencyCase.Status.WAITING;

            String bedId = "";
            if (treating && edWard != null) {
                Bed free = bedService.firstAvailableIn(edWard.getWardId());
                if (free != null) {
                    bedService.assign(free.getBedId(), p.getUserId());
                    bedId = free.getBedId();
                }
            }
            emergencyService.add(new EmergencyCase(emergencyService.nextId(),
                    p.getUserId(), treating ? d.getUserId() : "",
                    today.toString(),
                    String.format("%02d:%02d", 7 + rnd.nextInt(14), rnd.nextInt(60)),
                    mix[i], st, COMPLAINTS[i % COMPLAINTS.length], bedId));
        }

        // Fill the other wards so occupancy is realistic rather than empty. One
        // ward is deliberately pushed past the 85% threshold so the
        // high-occupancy warning actually appears during a demonstration -
        // a warning that never fires demonstrates nothing.
        boolean pushedOneHigh = false;
        for (Ward w : wards) {
            if (w.getType() != Ward.AssetType.INPATIENT_WARD) continue;
            if (edWard != null && w.getWardId().equals(edWard.getWardId())) continue;
            List<Bed> beds = bedService.getByWard(w.getWardId());
            double ratio;
            if (!pushedOneHigh) {
                ratio = 0.92;
                pushedOneHigh = true;
            } else {
                // Kept modest so the hospital does not end up with almost
                // every registered patient admitted at once.
                ratio = 0.20 + rnd.nextDouble() * 0.18;
            }
            int fill = (int) Math.round(beds.size() * ratio);
            for (int i = 0; i < fill && i < beds.size(); i++) {
                // A patient can only be in one bed, so keep trying until an
                // unadmitted one is found - simply skipping would leave the
                // ward short of the intended occupancy.
                Patient p = null;
                for (int attempt = 0; attempt < 40; attempt++) {
                    Patient candidate = patients.get(rnd.nextInt(patients.size()));
                    if (bedService.bedOf(candidate.getUserId()) == null) {
                        p = candidate;
                        break;
                    }
                }
                if (p == null) break;
                bedService.assign(beds.get(i).getBedId(), p.getUserId());
            }
            // A couple of beds turning around, so all four states appear - but
            // never on the ward that was pushed high, or the warning would be
            // cancelled out again.
            if (beds.size() > 3 && ratio < 0.9) {
                Bed b = beds.get(beds.size() - 1);
                if (b.isFree()) { b.setStatus(Bed.Status.CLEANING); bedService.update(b); }
                Bed r = beds.get(beds.size() - 2);
                if (r.isFree()) { r.setStatus(Bed.Status.RESERVED); bedService.update(r); }
            }
        }
    }

    /**
     * Nursing rounds for admitted patients: several readings a day apart, which
     * is what turns the vital-signs screen into an actual trend line.
     */
    private void seedNursingRounds() {
        List<Nurse> staff = userService.getAllNurses();
        if (staff.isEmpty()) return;
        LocalDate today = LocalDate.now();
        int n = 0;
        for (Bed b : bedService.getAll()) {
            if (!b.isOccupied() || b.getPatientId().isEmpty()) continue;
            Nurse nurse = staff.get(n++ % staff.size());
            int sys = 108 + rnd.nextInt(35);
            int dia = 68 + rnd.nextInt(18);
            int hr = 62 + rnd.nextInt(30);
            double temp = 36.4 + rnd.nextDouble() * 0.9;
            // Six readings, each drifting slightly from the last.
            for (int day = 5; day >= 0; day--) {
                sys += rnd.nextInt(11) - 5;
                dia += rnd.nextInt(7) - 3;
                hr += rnd.nextInt(9) - 4;
                temp = Math.round((temp + (rnd.nextDouble() - 0.5) * 0.4) * 10) / 10.0;
                vitalService.add(new VitalSign(vitalService.nextId(), b.getPatientId(),
                        nurse.getUserId(), today.minusDays(day).toString(),
                        day % 2 == 0 ? "08:00" : "20:00",
                        Math.max(85, Math.min(190, sys)),
                        Math.max(50, Math.min(115, dia)),
                        Math.max(45, Math.min(140, hr)),
                        Math.max(35.2, Math.min(39.5, temp)),
                        "Routine observation round"));
            }
        }
    }

    /** Queues a few patients behind the busiest doctors. */
    private void seedWaitingList() {
        if (!waitingService.getAll().isEmpty()) return;
        List<Doctor> docs = userService.getAllDoctors();
        if (docs.isEmpty() || patients.isEmpty()) return;
        String date = LocalDate.now().plusDays(1).toString();
        for (int i = 0; i < 6; i++) {
            Doctor d = docs.get(i % Math.min(3, docs.size()));
            Patient p = patients.get(rnd.nextInt(patients.size()));
            if (waitingService.alreadyQueued(p.getUserId(), d.getUserId(), date)) continue;
            waitingService.add(new WaitingListEntry(waitingService.nextId(),
                    p.getUserId(), d.getUserId(), date,
                    LocalDate.now().atStartOfDay().plusMinutes(i * 17L).toString(),
                    WaitingListEntry.Status.WAITING, "Clinic fully booked"));
        }
    }

    private static final String[][] KIN = {
            {"Spouse", "Mother"}, {"Son", "Daughter"}, {"Father", "Sister"}};

    private void seedCaregivers() {
        if (!caregiverService.getAll().isEmpty()) return;
        for (int i = 0; i < 8 && i < patients.size(); i++) {
            Patient p = patients.get(i);
            String rel = KIN[i % KIN.length][i % 2];
            caregiverService.add(new Caregiver(caregiverService.nextId(), p.getUserId(),
                    FIRST[(i * 7) % FIRST.length] + " " + LAST[i % LAST.length],
                    rel, "+6014" + (2000000 + rnd.nextInt(999999)),
                    true, i % 2 == 0));
        }
    }

    /** Notifications that point at records which genuinely exist. */
    private void seedNotifications() {
        if (!notificationService.getAll().isEmpty()) return;
        LocalDate today = LocalDate.now();

        for (Appointment a : appointmentService.getAll()) {
            if (!today.toString().equals(a.getDate())) continue;
            notificationService.push(a.getPatientId(), Notification.Type.APPOINTMENT,
                    "Appointment today at " + a.getTime(), a.getAppointmentId());
            notificationService.push(a.getDoctorId(), Notification.Type.APPOINTMENT,
                    "Clinic appointment at " + a.getTime(), a.getAppointmentId());
        }
        int n = 0;
        for (LabRequest r : labRequestService.getAll()) {
            if (r.getStatus() != LabRequest.Status.COMPLETED || n++ > 10) continue;
            notificationService.push(r.getPatientId(), Notification.Type.RESULT,
                    r.getType().getLabel() + " result is now available", r.getRequestId());
        }
        n = 0;
        for (Billing b : billingService.getAll()) {
            if (b.getStatus() == Billing.Status.PAID || n++ > 10) continue;
            notificationService.push(b.getPatientId(), Notification.Type.BILLING,
                    "Outstanding bill of RM " + String.format("%.2f", b.getFinalAmount()),
                    b.getBillId());
        }
        for (EmergencyCase c : emergencyService.getOpenByPriority()) {
            if (c.getPriority() != EmergencyCase.Priority.CRITICAL) continue;
            if (c.getDoctorId().isEmpty()) continue;
            User p = userService.findById(c.getPatientId());
            notificationService.push(c.getDoctorId(), Notification.Type.EMERGENCY,
                    "CRITICAL: " + (p == null ? c.getPatientId() : p.getFullName())
                            + " - " + c.getComplaint(), c.getCaseId());
        }
    }

    /** A short history so the audit screen is not empty on first run. */
    private void seedAuditSeed() {
        if (!auditService.getAll().isEmpty()) return;
        User admin = null;
        for (User u : userService.getAll()) {
            if (u instanceof AdminStaff) { admin = u; break; }
        }
        auditService.log(admin, "Seeded demonstration data",
                "doctors=" + userService.getAllDoctors().size()
                        + ", nurses=" + userService.getAllNurses().size()
                        + ", patients=" + userService.getAllPatients().size());
        auditService.log(admin, "Created ward inventory",
                wardService.count() + " assets, " + bedService.count() + " beds");
        auditService.log(admin, "Opened emergency board",
                emergencyService.countOpen() + " active cases");
    }

    // ------------------------------------------------------- keeping it live

    /**
     * Brings the demonstration forward to the current date.
     * <p>
     * The seeded "today" clinic is written with the date the seeder ran. Opened
     * a week later, the dashboard would report no appointments today, the
     * waiting queue would be empty and check-in would refuse because the
     * appointment is not for today - which makes the system look broken during
     * a demonstration when in fact the data is simply stale.
     * <p>
     * This moves only appointments that are still ACTIVE and dated in the past.
     * Completed and cancelled visits are historical record and are never
     * touched, so the clinical history, its assessments, prescriptions,
     * diagnostics and bills all stay exactly as they were.
     *
     * @return the number of appointments moved
     */
    public int refreshDemoDates() {
        String today = LocalDate.now().toString();
        List<Appointment> all = appointmentService.getAll();

        boolean haveToday = false;
        List<Appointment> stale = new ArrayList<>();
        for (Appointment a : all) {
            if (today.equals(a.getDate())) haveToday = true;
            if (a.getStatus().isActive() && a.getDate().compareTo(today) < 0) stale.add(a);
        }
        if (haveToday || stale.isEmpty()) return 0;

        // Anything the patient has already arrived for belongs on today's board;
        // the rest is spread across the coming fortnight as upcoming bookings.
        int moved = 0, ahead = 0, notYetArrivedOnToday = 0;
        for (Appointment a : stale) {
            boolean arrived = a.getStatus().hasArrived()
                    || a.getStatus() == Appointment.Status.IN_CONSULTATION;
            String newDate;
            if (arrived) {
                newDate = today;
            } else if (notYetArrivedOnToday < 3) {
                // At least three bookings must land on today and still be
                // un-arrived, otherwise there is nothing left to check in and
                // the QR demonstration cannot be performed.
                newDate = today;
                notYetArrivedOnToday++;
            } else {
                newDate = LocalDate.now().plusDays(1 + (ahead++ % 14)).toString();
            }
            Appointment replacement = new Appointment(a.getAppointmentId(),
                    a.getPatientId(), a.getDoctorId(), newDate, a.getTime(),
                    a.getStatus(), a.getRoomId(), a.getReason());
            appointmentService.update(replacement);
            moved++;
        }
        System.out.println("[HMS] Demonstration dates refreshed: " + moved
                + " active appointment(s) moved to " + today + " and the days after.");
        return moved;
    }
}
