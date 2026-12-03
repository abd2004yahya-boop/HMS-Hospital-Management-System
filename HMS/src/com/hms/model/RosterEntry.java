package com.hms.model;

/**
 * One doctor's shift assignment for one day of the week, designed by a Medical
 * Manager. A doctor may hold at most one shift per day, and the patient-facing
 * booking screen generates its consultation slots directly from this shift
 * window - so a day with no roster entry is simply not bookable.
 */
public class RosterEntry implements Identifiable {

    /** The three operational shift windows the hospital runs. */
    public enum Shift {
        MORNING("Morning (08:00 - 16:00)", 8, 16),
        EVENING("Evening (16:00 - 22:00)", 16, 22),
        NIGHT("Night (22:00 - 08:00)", 22, 8);

        private final String label;
        private final int startHour;
        private final int endHour;

        Shift(String label, int startHour, int endHour) {
            this.label = label;
            this.startHour = startHour;
            this.endHour = endHour;
        }

        public String getLabel() { return label; }
        public int getStartHour() { return startHour; }
        public int getEndHour() { return endHour; }

        /** @return how many whole hours the shift covers (handles wrapping past midnight). */
        public int getLengthHours() {
            return endHour > startHour ? endHour - startHour : (24 - startHour) + endHour;
        }

        public static Shift fromName(String name, Shift fallback) {
            if (name != null) {
                for (Shift s : values()) {
                    if (s.name().equalsIgnoreCase(name.trim())) return s;
                }
            }
            return fallback;
        }

        @Override
        public String toString() { return label; }
    }

    private final String doctorId;
    private final String dayOfWeek; // Monday .. Sunday
    private Shift shift;

    public RosterEntry(String doctorId, String dayOfWeek, Shift shift) {
        this.doctorId = doctorId;
        this.dayOfWeek = dayOfWeek;
        this.shift = shift == null ? Shift.MORNING : shift;
    }

    /**
     * A roster row is keyed by the pair (doctor, day) rather than a generated id,
     * which is exactly what enforces "one shift per doctor per day".
     */
    @Override
    public String getId() { return doctorId + "#" + dayOfWeek; }

    public String getDoctorId() { return doctorId; }
    public String getDayOfWeek() { return dayOfWeek; }

    public Shift getShift() { return shift; }
    public void setShift(Shift shift) { if (shift != null) this.shift = shift; }

    @Override
    public String toFileString() {
        return String.join("|", doctorId, dayOfWeek, shift.name());
    }

    @Override
    public String toString() { return dayOfWeek + " - " + shift.getLabel(); }
}
