package com.hms.test;

import com.hms.model.AdminStaff;
import com.hms.model.Doctor;
import com.hms.model.MedicalManager;
import com.hms.model.Nurse;
import com.hms.model.Patient;
import com.hms.model.StaffProfile;
import com.hms.model.User;
import com.hms.security.AccessControl;
import com.hms.service.UserService;

import java.util.ArrayList;
import java.util.List;

/**
 * Prints the role-to-screen permission matrix as tab-separated text, computed by
 * calling {@link AccessControl#canOpen(User, String)} for every combination of
 * working role and screen.
 * <p>
 * The matrix printed in the report is rendered from this output, so the document
 * cannot claim a permission the compiled system does not grant. Nothing is
 * written and nothing is hard-coded: the columns come from the real accounts in
 * {@code users.txt} and the rows from the screen catalogue.
 */
public final class AccessMatrix {

    private AccessMatrix() { /* utility */ }

    public static void main(String[] args) {
        UserService users = new UserService();
        List<String> names = new ArrayList<>();
        List<User> columns = new ArrayList<>();

        // One representative account per working role, in report order.
        for (StaffProfile p : StaffProfile.values()) {
            AdminStaff a = firstWithProfile(users, p);
            if (a == null) continue;
            names.add(p.getLabel());
            columns.add(a);
        }
        List<MedicalManager> managers = users.getAllManagers();
        if (!managers.isEmpty()) { names.add("Medical Manager"); columns.add(managers.get(0)); }
        List<Doctor> doctors = users.getActiveDoctors();
        if (!doctors.isEmpty()) { names.add("Doctor"); columns.add(doctors.get(0)); }
        List<Nurse> nurses = users.getActiveNurses();
        if (!nurses.isEmpty()) { names.add("Nurse"); columns.add(nurses.get(0)); }
        List<Patient> patients = users.getActivePatients();
        if (!patients.isEmpty()) { names.add("Patient"); columns.add(patients.get(0)); }

        StringBuilder head = new StringBuilder("Screen\tArea");
        for (String n : names) head.append('\t').append(n);
        System.out.println(head);

        int granted = 0;
        int total = 0;
        for (String screen : AccessControl.allScreens()) {
            StringBuilder row = new StringBuilder(screen);
            row.append('\t').append(AccessControl.domainOf(screen).getLabel());
            for (User u : columns) {
                boolean ok = AccessControl.canOpen(u, screen);
                total++;
                if (ok) granted++;
                row.append('\t').append(ok ? "Y" : "");
            }
            System.out.println(row);
        }
        System.err.println("cells=" + total + " granted=" + granted
                + " refused=" + (total - granted)
                + " roles=" + columns.size()
                + " screens=" + AccessControl.allScreens().size());
    }

    private static AdminStaff firstWithProfile(UserService users, StaffProfile p) {
        for (AdminStaff a : users.getAllAdmins()) {
            if (a.getProfile() == p) return a;
        }
        return null;
    }
}
