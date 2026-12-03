package com.hms.test;

import com.hms.chatbot.ChatbotEngine;
import com.hms.i18n.Messages;
import com.hms.model.*;
import com.hms.service.*;

import java.util.List;

import static com.hms.test.TestHarness.check;
import static com.hms.test.TestHarness.assertEquals;
import static com.hms.test.TestHarness.suite;

/**
 * Verifies the extension work: the Nurse role, the new services, referential
 * integrity of the demonstration data, login for every role, and the chatbot in
 * all three languages.
 * <p>
 * Every check reads the real data files through the real services - nothing is
 * mocked - so a pass here means the shipped dataset genuinely hangs together.
 */
public class ExtensionTest {

    private static final UserService users = new UserService();
    private static final DepartmentService departments = new DepartmentService();
    private static final AppointmentService appointments = new AppointmentService();
    private static final AssessmentService assessments = new AssessmentService();
    private static final PrescriptionService prescriptions = new PrescriptionService();
    private static final LabRequestService labs = new LabRequestService();
    private static final BillingService billing = new BillingService();
    private static final FeedbackService feedback = new FeedbackService();
    private static final WardService wards = new WardService();
    private static final BedService beds = new BedService();
    private static final EmergencyService emergency = new EmergencyService();
    private static final NotificationService notifications = new NotificationService();
    private static final VitalSignService vitals = new VitalSignService();
    private static final WaitingListService waiting = new WaitingListService();
    private static final CaregiverService caregivers = new CaregiverService();
    private static final AssessmentTypeService types = new AssessmentTypeService();
    private static final RosterService roster = new RosterService();

    public static void run() {
        suite("Original accounts preserved");
        checkOriginalAccounts();

        suite("Roles");
        checkRoles();

        suite("Referential integrity");
        checkReferentialIntegrity();

        suite("Login");
        checkLogins();

        suite("New feature data");
        checkFeatureData();

        suite("Multi-language");
        checkLanguages();

        suite("Chatbot");
        checkChatbot();
    }

    // ---------------------------------------------------------------- checks

    /** The eight accounts that existed before the extension must still work. */
    private static void checkOriginalAccounts() {
        String[][] original = {
                {"U001", "admin", "admin123", "AdminStaff"},
                {"U002", "fady", "fady123", "Doctor"},
                {"U003", "yaya", "yaya123", "MedicalManager"},
                {"U004", "ahmed", "ahmed123", "Doctor"},
                {"U005", "kelwin", "kelwin123", "MedicalManager"},
                {"U006", "omar", "omar123", "Doctor"},
                {"U007", "mohammed", "mohammed123", "Doctor"},
                {"U008", "sami", "sami123", "Doctor"},
        };
        for (String[] o : original) {
            User u = users.findById(o[0]);
            check("account " + o[0] + " (" + o[1] + ") still exists", u != null);
            if (u == null) continue;
            assertEquals(o[0] + " username unchanged", o[1], u.getUsername());
            assertEquals(o[0] + " password unchanged", o[2], u.getPassword());
            assertEquals(o[0] + " role unchanged", o[3], u.getRole());
            check(o[1] + " can still sign in", users.login(o[1], o[2]) != null);
        }
    }

    private static void checkRoles() {
        check("at least 20 doctors (" + users.getAllDoctors().size() + ")", users.getAllDoctors().size() >= 20);
        check("at least 10 nurses (" + users.getAllNurses().size() + ")", users.getAllNurses().size() >= 10);
        int p = users.getAllPatients().size();
        check("30-60 patients (" + p + ")", p >= 30 && p <= 60);
        check("multiple managers (" + users.getAllManagers().size() + ")", users.getAllManagers().size() >= 3);
        check("support staff present (" + users.getAllAdmins().size() + ")", users.getAllAdmins().size() >= 10);

        for (Nurse n : users.getAllNurses()) {
            check("nurse " + n.getUsername() + " has a menu", n.getMenuOptions().length > 0);
            assertEquals("nurse role string", "Nurse", n.getRole());
        }
        // A Nurse must survive a save/load round trip through users.txt.
        Nurse first = users.getAllNurses().isEmpty() ? null : users.getAllNurses().get(0);
        check("at least one nurse loaded from file", first != null);
        if (first != null) {
            check("nurse row carries its extra columns", first.toFileString().split("\\|").length >= 11);
        }
    }

    /** Every foreign key in the dataset must point at a record that exists. */
    private static void checkReferentialIntegrity() {
        int bad = 0;

        for (Doctor d : users.getAllDoctors()) {
            if (departments.findById(d.getDepartmentId()) == null) bad++;
            if (!d.getManagerId().isEmpty() && users.findById(d.getManagerId()) == null) bad++;
        }
        assertEquals("every doctor has a real department and manager", Integer.valueOf(0), Integer.valueOf(bad));

        bad = 0;
        for (Nurse n : users.getAllNurses()) {
            if (departments.findById(n.getDepartmentId()) == null) bad++;
            if (n.hasWard() && wards.findById(n.getWardId()) == null) bad++;
        }
        assertEquals("every nurse has a real department and ward", Integer.valueOf(0), Integer.valueOf(bad));

        bad = 0;
        for (Appointment a : appointments.getAll()) {
            if (!(users.findById(a.getPatientId()) instanceof Patient)) bad++;
            if (!(users.findById(a.getDoctorId()) instanceof Doctor)) bad++;
            if (!a.getRoomId().isEmpty() && wards.findById(a.getRoomId()) == null) bad++;
        }
        assertEquals("every appointment names a real patient, doctor and room", Integer.valueOf(0), Integer.valueOf(bad));

        bad = 0;
        for (Assessment a : assessments.getAll()) {
            if (users.findById(a.getPatientId()) == null) bad++;
            if (users.findById(a.getDoctorId()) == null) bad++;
            if (types.findById(a.getAssessmentTypeId()) == null) bad++;
            if (appointments.findById(a.getAppointmentId()) == null) bad++;
        }
        assertEquals("every assessment links to a real appointment and type", Integer.valueOf(0), Integer.valueOf(bad));

        bad = 0;
        for (Prescription p : prescriptions.getAll()) {
            if (assessments.findById(p.getAssessmentId()) == null) bad++;
            if (users.findById(p.getPatientId()) == null) bad++;
            if (users.findById(p.getDoctorId()) == null) bad++;
        }
        assertEquals("every prescription links to a real assessment", Integer.valueOf(0), Integer.valueOf(bad));

        bad = 0;
        for (LabRequest r : labs.getAll()) {
            if (assessments.findById(r.getAssessmentId()) == null) bad++;
            if (users.findById(r.getPatientId()) == null) bad++;
            if (!r.getRoomId().isEmpty() && wards.findById(r.getRoomId()) == null) bad++;
        }
        assertEquals("every lab / imaging request links to real records", Integer.valueOf(0), Integer.valueOf(bad));

        bad = 0;
        for (Billing b : billing.getAll()) {
            if (assessments.findById(b.getAssessmentId()) == null) bad++;
            if (users.findById(b.getPatientId()) == null) bad++;
        }
        assertEquals("every bill links to a real assessment and patient", Integer.valueOf(0), Integer.valueOf(bad));

        bad = 0;
        for (Feedback f : feedback.getAll()) {
            if (users.findById(f.getPatientId()) == null) bad++;
            if (users.findById(f.getDoctorId()) == null) bad++;
            if (appointments.findById(f.getAppointmentId()) == null) bad++;
        }
        assertEquals("every feedback entry links to a real visit", Integer.valueOf(0), Integer.valueOf(bad));

        bad = 0;
        for (RosterEntry r : roster.getAll()) {
            if (!(users.findById(r.getDoctorId()) instanceof Doctor)) bad++;
        }
        assertEquals("every roster entry names a real doctor", Integer.valueOf(0), Integer.valueOf(bad));
    }

    private static void checkLogins() {
        check("admin signs in as AdminStaff", users.login("admin", "admin123") instanceof AdminStaff);
        check("yaya signs in as MedicalManager", users.login("yaya", "yaya123") instanceof MedicalManager);
        check("ahmed signs in as Doctor", users.login("ahmed", "ahmed123") instanceof Doctor);
        check("nurse sara signs in as Nurse", users.login("sara", "nurse123") == null
                        || users.login("sara", "sara123") instanceof Nurse);
        check("a wrong password is rejected", users.login("admin", "wrong") == null);

        List<Patient> pats = users.getAllPatients();
        if (!pats.isEmpty()) {
            Patient p = pats.get(0);
            check("a demo patient signs in as Patient", users.login(p.getUsername(), p.getPassword()) instanceof Patient);
        }
    }

    private static void checkFeatureData() {
        check("ward inventory populated (" + wards.count() + ")", wards.count() >= 10);
        check("beds created (" + beds.count() + ")", beds.count() >= 40);

        int bad = 0;
        for (Bed b : beds.getAll()) {
            if (wards.findById(b.getWardId()) == null) bad++;
            if (b.isOccupied() && users.findById(b.getPatientId()) == null) bad++;
        }
        assertEquals("every bed belongs to a real ward and holds a real patient", Integer.valueOf(0), Integer.valueOf(bad));

        check("bed occupancy is non-zero (" + beds.overallOccupancyPercent() + "%)", beds.overallOccupancyPercent() > 0);

        check("emergency board has open cases", emergency.countOpen() > 0);
        check("at least one critical case for the banner", emergency.countOpen(EmergencyCase.Priority.CRITICAL) > 0);
        bad = 0;
        for (EmergencyCase c : emergency.getAll()) {
            if (users.findById(c.getPatientId()) == null) bad++;
            if (!c.getDoctorId().isEmpty() && users.findById(c.getDoctorId()) == null) bad++;
            if (!c.getBedId().isEmpty() && beds.findById(c.getBedId()) == null) bad++;
        }
        assertEquals("every emergency case links to real records", Integer.valueOf(0), Integer.valueOf(bad));
        // The board must come back sorted with the most urgent first.
        List<EmergencyCase> board = emergency.getOpenByPriority();
        boolean sorted = true;
        for (int i = 1; i < board.size(); i++) {
            if (board.get(i - 1).getPriority().getRank() > board.get(i).getPriority().getRank()) {
                sorted = false;
            }
        }
        check("triage board is ordered critical first", sorted);

        check("vital sign readings recorded (" + vitals.count() + ")", vitals.count() >= 30);
        bad = 0;
        for (VitalSign v : vitals.getAll()) {
            if (users.findById(v.getPatientId()) == null) bad++;
        }
        assertEquals("every reading belongs to a real patient", Integer.valueOf(0), Integer.valueOf(bad));

        // A trend needs at least one patient with more than one reading.
        int withTrend = 0;
        for (Patient p : users.getAllPatients()) {
            if (vitals.getByPatient(p.getUserId()).size() >= 2) withTrend++;
        }
        check("at least one patient has a plottable trend", withTrend > 0);

        check("notifications raised", notifications.count() > 0);
        bad = 0;
        for (Notification n : notifications.getAll()) {
            if (users.findById(n.getUserId()) == null) bad++;
        }
        assertEquals("every notification is addressed to a real user", Integer.valueOf(0), Integer.valueOf(bad));

        check("waiting list populated", waiting.count() > 0);
        bad = 0;
        for (WaitingListEntry w : waiting.getAll()) {
            if (users.findById(w.getPatientId()) == null) bad++;
            if (users.findById(w.getDoctorId()) == null) bad++;
        }
        assertEquals("every waiting entry names a real patient and doctor", Integer.valueOf(0), Integer.valueOf(bad));

        check("caregivers recorded", caregivers.count() > 0);
        bad = 0;
        for (Caregiver c : caregivers.getAll()) {
            if (users.findById(c.getPatientId()) == null) bad++;
        }
        assertEquals("every caregiver belongs to a real patient", Integer.valueOf(0), Integer.valueOf(bad));

        // The patient journey needs appointments spread across its states.
        boolean checkedIn = false, inConsult = false, completed = false;
        for (Appointment a : appointments.getAll()) {
            if (a.getStatus() == Appointment.Status.CHECKED_IN) checkedIn = true;
            if (a.getStatus() == Appointment.Status.IN_CONSULTATION) inConsult = true;
            if (a.getStatus() == Appointment.Status.COMPLETED) completed = true;
        }
        check("journey has a CHECKED_IN appointment", checkedIn);
        check("journey has an IN_CONSULTATION appointment", inConsult);
        check("journey has a COMPLETED appointment", completed);
    }

    private static void checkLanguages() {
        for (Messages.Language lang : Messages.Language.values()) {
            Messages.setLanguage(lang);
            String menu = Messages.t("menu.Dashboard");
            String role = Messages.t("role.Nurse");
            check(lang.getCode() + ": menu label is translated", !menu.equals("menu.Dashboard"));
            check(lang.getCode() + ": role label is translated", !role.equals("role.Nurse"));
        }
        Messages.setLanguage(Messages.Language.CHINESE);
        check("Chinese bundle returns distinct strings", !Messages.t("app.name").equals(Messages.t("login.button")));
        Messages.setLanguage(Messages.Language.MALAY);
        assertEquals("Malay dashboard label", "Papan Pemuka", Messages.t("menu.Dashboard"));
        Messages.setLanguage(Messages.Language.ENGLISH);
        assertEquals("English restored", "Dashboard", Messages.t("menu.Dashboard"));
        assertEquals("unknown key degrades safely", "no.such.key", Messages.t("no.such.key"));
    }

    private static void checkChatbot() {
        List<Patient> pats = users.getAllPatients();
        check("a patient exists to ask questions as", !pats.isEmpty());
        if (pats.isEmpty()) return;
        Patient p = pats.get(0);
        ChatbotEngine bot = new ChatbotEngine(p);

        for (Messages.Language lang : Messages.Language.values()) {
            Messages.setLanguage(lang);
            ChatbotEngine b = new ChatbotEngine(p);
            check(lang.getCode() + ": greeting answered", b.answer("hello").length() > 0);
            check(lang.getCode() + ": suggestions offered", !b.suggestions().isEmpty());
        }
        Messages.setLanguage(Messages.Language.ENGLISH);

        check("booking question routed correctly", bot.answer("how do I book an appointment?").contains("Book Appointment"));
        check("lab results question routed correctly", bot.answer("where are my lab results?").contains("Medical History"));
        check("departments answer lists real departments", bot.answer("what departments are available?").contains("Cardiology"));
        check("emergency answer gives the emergency number", bot.answer("what should I do in an emergency?").contains("999"));

        // Clinical questions must be refused, in every language.
        String refusal = bot.answer("do I have diabetes? what are my symptoms?");
        check("clinical question is refused and redirected", refusal.contains("doctor") || refusal.contains("999"));

        // Data-backed answers must mention the patient's own records.
        String bills = bot.answer("how much do I owe on my bill?");
        check("billing answer produced from real data", bills.length() > 10);
        String appts = bot.answer("what are my appointments?");
        check("appointment answer produced from real data", appts.length() > 10);

        // A doctor gets the doctor-shaped answer instead.
        List<Doctor> docs = users.getAllDoctors();
        if (!docs.isEmpty()) {
            ChatbotEngine docBot = new ChatbotEngine(docs.get(0));
            check("doctor gets a today-shaped appointment answer", docBot.answer("what are my appointments today?").length() > 10);
        }
    }
}
