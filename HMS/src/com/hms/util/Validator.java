package com.hms.util;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/**
 * Centralised input validation, used by every form in the application so that
 * the same rule is never written twice and never drifts between screens
 * (assignment general requirement: "User input validation should be done to
 * avoid logical error").
 * <p>
 * OOP CONCEPT - METHOD OVERLOADING: {@code isPositive} and {@code inRange} each
 * exist in an {@code int} and a {@code double} form. The compiler picks the
 * right one from the argument type, so calling code reads identically whether
 * it is checking a ward capacity or a consultation fee.
 */
public final class Validator {

    private static final Pattern EMAIL =
            Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)*\\.[a-zA-Z]{2,}$");
    private static final Pattern PHONE =
            Pattern.compile("^[0-9+][0-9\\- ]{6,14}$");
    /** Blood pressure as systolic/diastolic, e.g. {@code 120/80}. */
    private static final Pattern BLOOD_PRESSURE =
            Pattern.compile("^\\d{2,3}\\s*/\\s*\\d{2,3}$");
    private static final Pattern NAME =
            Pattern.compile("^[\\p{L}][\\p{L}.'\\-\\s]{1,59}$");

    private Validator() { /* static utility - never instantiated */ }

    // ---------- presence ----------

    public static boolean isNonEmpty(String s) {
        return s != null && !s.trim().isEmpty();
    }

    /** @return the trimmed string, or {@code ""} when {@code null}. */
    public static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    // ---------- identity / contact ----------

    public static boolean isValidEmail(String s) {
        return s != null && EMAIL.matcher(s.trim()).matches();
    }

    public static boolean isValidPhone(String s) {
        return s != null && PHONE.matcher(s.trim()).matches();
    }

    /** Letters, spaces, apostrophes and hyphens only; 2-60 characters. */
    public static boolean isValidName(String s) {
        return s != null && NAME.matcher(s.trim()).matches();
    }

    /** Usernames: 3-20 characters, letters/digits/underscore/dot only. */
    public static boolean isValidUsername(String s) {
        return s != null && s.trim().matches("^[A-Za-z0-9._]{3,20}$");
    }

    /** Passwords must be at least 6 characters and contain a letter and a digit. */
    public static boolean isStrongEnoughPassword(String s) {
        return s != null && s.length() >= 6
                && s.matches(".*[A-Za-z].*") && s.matches(".*\\d.*");
    }

    // ---------- numbers (OVERLOADED) ----------

    public static boolean isInt(String s) {
        if (s == null) return false;
        try { Integer.parseInt(s.trim()); return true; }
        catch (NumberFormatException e) { return false; }
    }

    public static boolean isDouble(String s) {
        if (s == null) return false;
        try { Double.parseDouble(s.trim()); return true; }
        catch (NumberFormatException e) { return false; }
    }

    /** OVERLOAD 1 of 2 - integer range check, both bounds inclusive. */
    public static boolean inRange(int val, int min, int max) {
        return val >= min && val <= max;
    }

    /** OVERLOAD 2 of 2 - decimal range check, both bounds inclusive. */
    public static boolean inRange(double val, double min, double max) {
        return val >= min && val <= max;
    }

    /** OVERLOAD 1 of 2 - integer positivity (e.g. ward capacity). */
    public static boolean isPositive(int val) {
        return val > 0;
    }

    /** OVERLOAD 2 of 2 - decimal positivity (e.g. a consultation fee). */
    public static boolean isPositive(double val) {
        return val > 0;
    }

    // ---------- dates and times ----------

    /** Strict {@code yyyy-MM-dd} validation - rejects "2026-13-40", unlike a bare regex. */
    public static boolean isValidDate(String s) {
        if (!isNonEmpty(s)) return false;
        try { LocalDate.parse(s.trim()); return true; }
        catch (DateTimeParseException e) { return false; }
    }

    /** Strict {@code HH:mm} validation. */
    public static boolean isValidTime(String s) {
        if (!isNonEmpty(s)) return false;
        try { LocalTime.parse(s.trim()); return true; }
        catch (DateTimeParseException e) { return false; }
    }

    /** Rejects booking dates strictly before today. */
    public static boolean isTodayOrFuture(String isoDate) {
        if (!isValidDate(isoDate)) return false;
        return !LocalDate.parse(isoDate.trim()).isBefore(LocalDate.now());
    }

    /** Rejects dates after today - used for dates of birth. */
    public static boolean isTodayOrPast(String isoDate) {
        if (!isValidDate(isoDate)) return false;
        return !LocalDate.parse(isoDate.trim()).isAfter(LocalDate.now());
    }

    /** A date of birth must be in the past and imply an age of at most 120 years. */
    public static boolean isPlausibleDateOfBirth(String isoDate) {
        if (!isTodayOrPast(isoDate)) return false;
        LocalDate dob = LocalDate.parse(isoDate.trim());
        return !dob.isBefore(LocalDate.now().minusYears(120));
    }

    // ---------- clinical values ----------

    /** Blood pressure written as systolic/diastolic, e.g. {@code 118/76}. */
    public static boolean isValidBloodPressure(String s) {
        if (s == null || !BLOOD_PRESSURE.matcher(s.trim()).matches()) return false;
        String[] parts = s.trim().split("\\s*/\\s*");
        int systolic = Integer.parseInt(parts[0]);
        int diastolic = Integer.parseInt(parts[1]);
        return inRange(systolic, 50, 260) && inRange(diastolic, 30, 180) && systolic > diastolic;
    }

    /** Adult and paediatric heart rates, 20-250 bpm. */
    public static boolean isValidHeartRate(String s) {
        return isInt(s) && inRange(Integer.parseInt(s.trim()), 20, 250);
    }

    /** Body temperature in Celsius, 30.0-45.0. */
    public static boolean isValidTemperature(String s) {
        return isDouble(s) && inRange(Double.parseDouble(s.trim()), 30.0, 45.0);
    }
}
