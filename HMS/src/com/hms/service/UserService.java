package com.hms.service;

import com.hms.model.AdminStaff;
import com.hms.model.Doctor;
import com.hms.model.MedicalManager;
import com.hms.model.Nurse;
import com.hms.model.StaffProfile;
import com.hms.model.Patient;
import com.hms.model.User;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * All user-account CRUD and authentication.
 * <p>
 * OOP CONCEPT - POLYMORPHISM in persistence. Every account lives in a single
 * {@code users.txt}, and each row is written by the polymorphic
 * {@link User#toFileString()}. Because each subclass overrides that method to
 * append its own extra columns, an admin row is 8 fields long, a manager row is
 * 9, and doctor and patient rows are 11 - all written by the same
 * {@code user.toFileString()} call in {@link #saveAllUsers(List)}, with no
 * {@code if/else} over roles anywhere in the writing code.
 * <p>
 * Reading is the mirror image: {@link #parseUser(String[])} is the one place
 * that decides which concrete subclass to instantiate, based on the role column.
 * <p>
 * File format ({@code users.txt}, pipe-delimited):
 * <pre>
 *  id|role|username|password|fullName|email|phone|active            (AdminStaff)
 *  ...|departmentId                                                 (MedicalManager)
 *  ...|departmentId|specialty|managerId                             (Doctor)
 *  ...|dob|insuranceNetwork|medicalHistorySummary                   (Patient)
 * </pre>
 */
public class UserService extends BaseService<User> {

    /** Failed-attempt counter for the login lockout. Deliberately in-memory only. */
    private static final Map<String, Integer> FAILED_ATTEMPTS = new HashMap<>();
    private static final int MAX_ATTEMPTS = 3;

    @Override protected String fileName() { return "users.txt"; }
    @Override protected String idPrefix() { return "U"; }
    @Override protected int minimumFields() { return 8; }

    /** Delegates to the role-aware factory below. */
    @Override
    protected User parse(String[] p) { return parseUser(p); }

    /**
     * The single place in the system that turns a stored role name into a
     * concrete subclass. Rows whose role is unrecognised are treated as admin
     * staff rather than discarded, so no account can silently vanish.
     */
    private User parseUser(String[] p) {
        String id = p[0], role = p[1], username = p[2], password = p[3];
        String fullName = p[4], email = p[5], phone = p[6];
        boolean active = Boolean.parseBoolean(p[7].trim());

        User u;
        if ("Doctor".equals(role)) {
            u = new Doctor(id, username, password, fullName, email, phone,
                    at(p, 8), at(p, 9), at(p, 10));
        } else if ("MedicalManager".equals(role)) {
            u = new MedicalManager(id, username, password, fullName, email, phone, at(p, 8));
        } else if ("Nurse".equals(role)) {
            u = new Nurse(id, username, password, fullName, email, phone,
                    at(p, 8), at(p, 9), at(p, 10));
        } else if ("Patient".equals(role)) {
            Patient pat = new Patient(id, username, password, fullName, email, phone,
                    at(p, 8), at(p, 9).isEmpty() ? "None" : at(p, 9));
            pat.setMedicalHistorySummary(at(p, 10));
            u = pat;
        } else {
            // Ninth column is the job profile. It is optional: rows written before
            // profiles existed have eight columns, and are classified from their
            // username instead, so no stored account had to be edited.
            u = new AdminStaff(id, username, password, fullName, email, phone,
                    StaffProfile.fromName(at(p, 8),
                            StaffProfile.inferFromUsername(username)));
        }
        u.setActive(active);
        return u;
    }

    /** Safe column access: a truncated row yields "" instead of an exception. */
    private static String at(String[] p, int index) {
        return index < p.length ? p[index] : "";
    }

    // ---------------- account management ----------------

    public List<User> loadAllUsers() { return getAll(); }

    public void saveAllUsers(List<User> users) { saveAll(users); }

    public String generateUserId() { return nextId(); }

    public boolean usernameExists(String username) {
        if (username == null) return false;
        for (User u : getAll()) {
            if (u.getUsername().equalsIgnoreCase(username.trim())) return true;
        }
        return false;
    }

    /** Same check, but ignoring one account - used when editing an existing user. */
    public boolean usernameExists(String username, String excludingUserId) {
        if (username == null) return false;
        for (User u : getAll()) {
            if (u.getUsername().equalsIgnoreCase(username.trim())
                    && !u.getUserId().equals(excludingUserId)) return true;
        }
        return false;
    }

    public void addUser(User u) { add(u); }

    public void updateUser(User updated) { update(updated); }

    /**
     * Soft delete: the account can no longer log in, but every assessment,
     * prescription, bill and feedback row that references it still resolves to a
     * real name. This is the default and safest way to remove a user.
     */
    public void deactivateUser(String userId) {
        setActive(userId, false);
    }

    public void activateUser(String userId) {
        setActive(userId, true);
        FAILED_ATTEMPTS.remove(usernameOf(userId));
    }

    private void setActive(String userId, boolean active) {
        List<User> users = getAll();
        for (User u : users) {
            if (u.getUserId().equals(userId)) u.setActive(active);
        }
        saveAll(users);
    }

    private String usernameOf(String userId) {
        User u = findById(userId);
        return u == null ? "" : u.getUsername().toLowerCase();
    }

    /**
     * Hard delete. The caller (Admin's Manage Users screen) is responsible for
     * first checking, via {@link #describeDependencies(String)}, that the account
     * has no clinical history - otherwise deleting it would orphan those records.
     *
     * @return {@code true} when a row was removed
     */
    public boolean deleteUser(String userId) { return delete(userId); }

    /**
     * Referential-integrity report used before a hard delete.
     *
     * @return a human-readable list of what still references this account, or an
     *         empty string when the account is safe to remove permanently
     */
    public String describeDependencies(String userId) {
        StringBuilder sb = new StringBuilder();
        int appointments = new AppointmentService().countAllForUser(userId);
        int assessments = new AssessmentService().countForUser(userId);
        int prescriptions = new PrescriptionService().countForUser(userId);
        int labs = new LabRequestService().countForUser(userId);
        int feedback = new FeedbackService().countForUser(userId);
        int managed = getDoctorsByManager(userId).size();

        append(sb, appointments, "appointment");
        append(sb, assessments, "assessment");
        append(sb, prescriptions, "prescription");
        append(sb, labs, "lab/imaging request");
        append(sb, feedback, "feedback entry");
        append(sb, managed, "supervised doctor");
        return sb.toString();
    }

    private static void append(StringBuilder sb, int count, String noun) {
        if (count <= 0) return;
        if (sb.length() > 0) sb.append(", ");
        sb.append(count).append(' ').append(noun).append(count == 1 ? "" : "s");
    }

    // ---------------- authentication ----------------

    /**
     * Authenticates a user.
     *
     * @return the signed-in account, or {@code null} for a bad username, a bad
     *         password, a deactivated account or a locked-out username
     */
    public User login(String username, String password) {
        if (username == null || password == null) return null;
        String key = username.trim().toLowerCase();
        if (FAILED_ATTEMPTS.getOrDefault(key, 0) >= MAX_ATTEMPTS) return null;

        for (User u : getAll()) {
            if (u.getUsername().equalsIgnoreCase(username.trim())) {
                if (!u.isActive()) return null;
                if (u.getPassword().equals(password)) {
                    FAILED_ATTEMPTS.remove(key);
                    return u;
                }
                FAILED_ATTEMPTS.put(key, FAILED_ATTEMPTS.getOrDefault(key, 0) + 1);
                return null;
            }
        }
        // Count attempts against unknown usernames too, so the lockout cannot be
        // side-stepped by guessing names.
        FAILED_ATTEMPTS.put(key, FAILED_ATTEMPTS.getOrDefault(key, 0) + 1);
        return null;
    }

    public boolean isLockedOut(String username) {
        if (username == null) return false;
        return FAILED_ATTEMPTS.getOrDefault(username.trim().toLowerCase(), 0) >= MAX_ATTEMPTS;
    }

    public int attemptsLeft(String username) {
        if (username == null) return MAX_ATTEMPTS;
        return Math.max(0, MAX_ATTEMPTS
                - FAILED_ATTEMPTS.getOrDefault(username.trim().toLowerCase(), 0));
    }

    /** Clears the lockout - used by Admin when re-activating an account. */
    public void resetLockout(String username) {
        if (username != null) FAILED_ATTEMPTS.remove(username.trim().toLowerCase());
    }

    // ---------------- role-filtered queries ----------------

    /**
     * OOP CONCEPT - POLYMORPHISM via {@code instanceof} narrowing: one stored
     * list of {@code User} yields role-specific views without any role column
     * being consulted.
     */
    public List<Doctor> getAllDoctors() {
        List<Doctor> result = new ArrayList<>();
        for (User u : getAll()) if (u instanceof Doctor) result.add((Doctor) u);
        result.sort(Comparator.comparing(User::getFullName));
        return result;
    }

    /** Only doctors who can actually be booked - i.e. active accounts. */
    public List<Doctor> getActiveDoctors() {
        List<Doctor> result = new ArrayList<>();
        for (Doctor d : getAllDoctors()) if (d.isActive()) result.add(d);
        return result;
    }

    public List<Patient> getAllPatients() {
        List<Patient> result = new ArrayList<>();
        for (User u : getAll()) if (u instanceof Patient) result.add((Patient) u);
        result.sort(Comparator.comparing(User::getFullName));
        return result;
    }

    public List<Patient> getActivePatients() {
        List<Patient> result = new ArrayList<>();
        for (Patient p : getAllPatients()) if (p.isActive()) result.add(p);
        return result;
    }

    public List<MedicalManager> getAllManagers() {
        List<MedicalManager> result = new ArrayList<>();
        for (User u : getAll()) if (u instanceof MedicalManager) result.add((MedicalManager) u);
        result.sort(Comparator.comparing(User::getFullName));
        return result;
    }

    public List<Nurse> getAllNurses() {
        List<Nurse> result = new ArrayList<>();
        for (User u : getAll()) if (u instanceof Nurse) result.add((Nurse) u);
        result.sort(Comparator.comparing(User::getFullName));
        return result;
    }

    /** Only nurses who can actually be rostered - i.e. active accounts. */
    public List<Nurse> getActiveNurses() {
        List<Nurse> result = new ArrayList<>();
        for (Nurse n : getAllNurses()) if (n.isActive()) result.add(n);
        return result;
    }

    /** The nurses posted to one ward. */
    public List<Nurse> getNursesByWard(String wardId) {
        List<Nurse> result = new ArrayList<>();
        if (wardId == null || wardId.trim().isEmpty()) return result;
        for (Nurse n : getAllNurses()) {
            if (wardId.trim().equals(n.getWardId())) result.add(n);
        }
        return result;
    }

    /** The nurses attached to one department. */
    public List<Nurse> getNursesByDepartment(String departmentId) {
        List<Nurse> result = new ArrayList<>();
        if (departmentId == null || departmentId.trim().isEmpty()) return result;
        for (Nurse n : getAllNurses()) {
            if (departmentId.trim().equals(n.getDepartmentId())) result.add(n);
        }
        return result;
    }

    public List<AdminStaff> getAllAdmins() {
        List<AdminStaff> result = new ArrayList<>();
        for (User u : getAll()) if (u instanceof AdminStaff) result.add((AdminStaff) u);
        return result;
    }

    /** The doctors reporting to one Medical Manager. */
    public List<Doctor> getDoctorsByManager(String managerId) {
        List<Doctor> result = new ArrayList<>();
        if (managerId == null || managerId.isEmpty()) return result;
        for (Doctor d : getAllDoctors()) {
            if (managerId.equals(d.getManagerId())) result.add(d);
        }
        return result;
    }

    /** Doctors Admin has not yet assigned to any Medical Manager. */
    public List<Doctor> getUnassignedDoctors() {
        List<Doctor> result = new ArrayList<>();
        for (Doctor d : getAllDoctors()) if (!d.hasManager()) result.add(d);
        return result;
    }

    public List<Doctor> getDoctorsByDepartment(String departmentId) {
        List<Doctor> result = new ArrayList<>();
        if (departmentId == null) return result;
        for (Doctor d : getActiveDoctors()) {
            if (departmentId.equals(d.getDepartmentId())) result.add(d);
        }
        return result;
    }

    /**
     * Assigns a doctor to a Medical Manager - the brief's explicit Admin duty.
     *
     * @return {@code true} when the doctor existed and was reassigned
     */
    public boolean assignDoctorToManager(String doctorId, String managerId) {
        List<User> users = getAll();
        boolean changed = false;
        for (User u : users) {
            if (u.getUserId().equals(doctorId) && u instanceof Doctor) {
                ((Doctor) u).setManagerId(managerId == null ? "" : managerId);
                changed = true;
            }
        }
        if (changed) saveAll(users);
        return changed;
    }

    /** Sets a doctor's clinical department. */
    public boolean assignDoctorToDepartment(String doctorId, String departmentId) {
        List<User> users = getAll();
        boolean changed = false;
        for (User u : users) {
            if (u.getUserId().equals(doctorId) && u instanceof Doctor) {
                ((Doctor) u).setDepartmentId(departmentId == null ? "" : departmentId);
                changed = true;
            }
        }
        if (changed) saveAll(users);
        return changed;
    }

    /** Convenience for tables: a user id rendered as a name. */
    public String nameOf(String userId) {
        User u = findById(userId);
        return u != null ? u.getFullName() : (userId == null || userId.isEmpty() ? "-" : userId);
    }

    /** Seeds the very first administrator so the system is usable out of the box. */
    public void seedDefaultAdminIfEmpty() {
        if (!getAll().isEmpty()) return;
        addUser(new AdminStaff(generateUserId(), "admin", "admin123",
                "System Administrator", "admin@apumedical.edu.my", "+60312345678"));
    }
}
