package com.hms.model;

/**
 * One set of observations taken for a patient at a point in time.
 * <p>
 * The existing {@link Assessment} keeps a free-text {@code vitalSigns} note,
 * which is fine for a consultation record but cannot be plotted. This class
 * stores the same observations as numbers so a trend across visits can be drawn,
 * and it records who took them so nursing and medical entries are told apart.
 * <p>
 * The class reports readings only. It deliberately draws no clinical conclusion.
 */
public class VitalSign implements Identifiable {

    private final String vitalId;
    private final String patientId;
    private final String recordedBy;
    private final String date;
    private final String time;
    private final int systolic;
    private final int diastolic;
    private final int heartRate;
    private final double temperature;
    private final String notes;

    public VitalSign(String vitalId, String patientId, String recordedBy, String date,
                     String time, int systolic, int diastolic, int heartRate,
                     double temperature, String notes) {
        this.vitalId = vitalId;
        this.patientId = patientId == null ? "" : patientId;
        this.recordedBy = recordedBy == null ? "" : recordedBy;
        this.date = date == null ? "" : date;
        this.time = time == null ? "" : time;
        this.systolic = systolic;
        this.diastolic = diastolic;
        this.heartRate = heartRate;
        this.temperature = temperature;
        this.notes = notes == null ? "" : notes;
    }

    @Override public String getId() { return vitalId; }
    public String getVitalId() { return vitalId; }
    public String getPatientId() { return patientId; }
    public String getRecordedBy() { return recordedBy; }
    public String getDate() { return date; }
    public String getTime() { return time; }
    public int getSystolic() { return systolic; }
    public int getDiastolic() { return diastolic; }
    public int getHeartRate() { return heartRate; }
    public double getTemperature() { return temperature; }
    public String getNotes() { return notes; }

    /** Blood pressure formatted the way it is written on a chart. */
    public String getBloodPressure() { return systolic + "/" + diastolic; }

    /**
     * Whether any reading sits outside the usual adult reference range. This is
     * a display hint for staff - a value to look at - and is not a diagnosis.
     */
    public boolean isOutsideUsualRange() {
        return systolic >= 140 || systolic <= 90
                || diastolic >= 90 || diastolic <= 60
                || heartRate >= 100 || heartRate <= 50
                || temperature >= 37.8 || temperature <= 35.5;
    }

    @Override
    public String toFileString() {
        return String.join("|", vitalId, patientId, recordedBy, date, time,
                String.valueOf(systolic), String.valueOf(diastolic),
                String.valueOf(heartRate), String.valueOf(temperature), notes);
    }
}
