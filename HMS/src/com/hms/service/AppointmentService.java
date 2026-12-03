package com.hms.service;

import com.hms.model.Appointment;
import com.hms.model.RosterEntry;
import com.hms.util.Validator;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Appointment booking, rescheduling and cancellation.
 * <p>
 * Bookable slots are not a fixed list: they are generated from the shift the
 * Medical Manager rostered that doctor onto for that day of the week, and slots
 * already taken by another patient are removed. A doctor with no shift on a date
 * therefore has nothing bookable at all, which is what ties the manager's roster
 * to the patient's booking screen.
 */
public class AppointmentService extends BaseService<Appointment> {

    private final RosterService rosterService = new RosterService();

    @Override protected String fileName() { return "appointments.txt"; }
    @Override protected String idPrefix() { return "AP"; }
    @Override protected int minimumFields() { return 8; }

    @Override
    protected Appointment parse(String[] p) {
        return new Appointment(p[0], p[1], p[2], p[3], p[4],
                Appointment.Status.fromName(p[5], Appointment.Status.PENDING), p[6], p[7]);
    }

    // ---------------- conflict detection (OVERLOADED) ----------------

    /**
     * OVERLOAD 1 of 2 - is this doctor already booked at this date and time?
     */
    public boolean hasConflict(String doctorId, String date, String time) {
        return hasConflict(doctorId, date, time, null);
    }

    /**
     * OVERLOAD 2 of 2 - the same check, ignoring one booking. Used while
     * rescheduling, so an appointment is never treated as clashing with itself.
     */
    public boolean hasConflict(String doctorId, String date, String time, String excludingAppointmentId) {
        for (Appointment a : getAll()) {
            if (excludingAppointmentId != null
                    && a.getAppointmentId().equals(excludingAppointmentId)) continue;
            if (a.getDoctorId().equals(doctorId)
                    && a.getDate().equals(date)
                    && a.getTime().equals(time)
                    && a.getStatus().isActive()) {
                return true;
            }
        }
        return false;
    }

    // ---------------- slot generation (OVERLOADED) ----------------

    /** OVERLOAD 1 of 2 - free slots for a brand-new booking. */
    public List<String> availableSlotsFor(String doctorId, String isoDate) {
        return availableSlotsFor(doctorId, isoDate, null);
    }

    /**
     * OVERLOAD 2 of 2 - free slots while rescheduling, keeping the booking's own
     * current slot in the list so the patient can leave the time unchanged.
     *
     * @return hourly slot labels inside the rostered shift that are not taken,
     *         or an empty list when the doctor does not work that day
     */
    public List<String> availableSlotsFor(String doctorId, String isoDate, String excludingAppointmentId) {
        List<String> slots = new ArrayList<>();
        if (doctorId == null || !Validator.isValidDate(isoDate)) return slots;

        String dayName = LocalDate.parse(isoDate.trim())
                .getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        RosterEntry entry = rosterService.findByDoctorAndDay(doctorId, dayName);
        if (entry == null) return slots; // not rostered that day => nothing bookable

        RosterEntry.Shift shift = entry.getShift();
        int hours = shift.getLengthHours();
        for (int i = 0; i < hours; i++) {
            String label = String.format("%02d:00", (shift.getStartHour() + i) % 24);
            if (!hasConflict(doctorId, isoDate.trim(), label, excludingAppointmentId)) {
                slots.add(label);
            }
        }
        return slots;
    }

    /** Every hourly label in the doctor's shift that day, taken or not (for display). */
    public List<String> allSlotsFor(String doctorId, String isoDate) {
        List<String> slots = new ArrayList<>();
        if (doctorId == null || !Validator.isValidDate(isoDate)) return slots;
        String dayName = LocalDate.parse(isoDate.trim())
                .getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        RosterEntry entry = rosterService.findByDoctorAndDay(doctorId, dayName);
        if (entry == null) return slots;
        RosterEntry.Shift shift = entry.getShift();
        for (int i = 0; i < shift.getLengthHours(); i++) {
            slots.add(String.format("%02d:00", (shift.getStartHour() + i) % 24));
        }
        return slots;
    }

    // ---------------- state changes ----------------

    public void updateStatus(String appointmentId, Appointment.Status status) {
        List<Appointment> list = getAll();
        for (Appointment a : list) {
            if (a.getAppointmentId().equals(appointmentId)) a.setStatus(status);
        }
        saveAll(list);
    }

    /** Confirms a booking and records the consultation room allocated to it. */
    public void confirmWithRoom(String appointmentId, String roomId) {
        List<Appointment> list = getAll();
        for (Appointment a : list) {
            if (a.getAppointmentId().equals(appointmentId)) {
                a.setStatus(Appointment.Status.CONFIRMED);
                a.setRoomId(roomId);
            }
        }
        saveAll(list);
    }

    /**
     * Moves a booking to a new slot, keeping its id and history, and resetting it
     * to PENDING so the doctor re-confirms the new time.
     *
     * @return {@code true} when the appointment existed and was moved
     */
    public boolean reschedule(String appointmentId, String newDate, String newTime) {
        List<Appointment> list = getAll();
        boolean changed = false;
        for (Appointment a : list) {
            if (a.getAppointmentId().equals(appointmentId)) {
                a.setDate(newDate);
                a.setTime(newTime);
                a.setStatus(Appointment.Status.PENDING);
                a.setRoomId(""); // the old room allocation no longer applies
                changed = true;
            }
        }
        if (changed) saveAll(list);
        return changed;
    }

    // ---------------- queries ----------------

    public List<Appointment> getByPatient(String patientId) {
        return sorted(filter(patientId, true));
    }

    public List<Appointment> getByDoctor(String doctorId) {
        return sorted(filter(doctorId, false));
    }

    private List<Appointment> filter(String id, boolean byPatient) {
        List<Appointment> result = new ArrayList<>();
        for (Appointment a : getAll()) {
            String candidate = byPatient ? a.getPatientId() : a.getDoctorId();
            if (candidate.equals(id)) result.add(a);
        }
        return result;
    }

    private List<Appointment> sorted(List<Appointment> list) {
        list.sort(Comparator.comparing(Appointment::getDate)
                .thenComparing(Appointment::getTime).reversed());
        return list;
    }

    /** @return the doctor's bookings on one date, earliest first. */
    public List<Appointment> getByDoctorAndDate(String doctorId, String isoDate) {
        List<Appointment> result = new ArrayList<>();
        for (Appointment a : getAll()) {
            if (a.getDoctorId().equals(doctorId) && a.getDate().equals(isoDate)
                    && a.getStatus().isActive()) {
                result.add(a);
            }
        }
        result.sort(Comparator.comparing(Appointment::getTime));
        return result;
    }

    /** Referential-integrity helper used before deleting a user account. */
    public int countActiveForUser(String userId) {
        int n = 0;
        for (Appointment a : getAll()) {
            if ((a.getDoctorId().equals(userId) || a.getPatientId().equals(userId))
                    && a.getStatus().isActive()) n++;
        }
        return n;
    }

    /** @return how many bookings reference this user in any state. */
    public int countAllForUser(String userId) {
        int n = 0;
        for (Appointment a : getAll()) {
            if (a.getDoctorId().equals(userId) || a.getPatientId().equals(userId)) n++;
        }
        return n;
    }
}
