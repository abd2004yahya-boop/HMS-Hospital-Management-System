package com.hms.service;

import com.hms.model.Feedback;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Patient ratings and comments on doctors and on the clinic visit. */
public class FeedbackService extends BaseService<Feedback> {

    @Override protected String fileName() { return "feedback.txt"; }
    @Override protected String idPrefix() { return "F"; }
    @Override protected int minimumFields() { return 8; }

    @Override
    protected Feedback parse(String[] p) {
        return new Feedback(p[0], p[1], p[2], p[3],
                Integer.parseInt(p[4].trim()), Integer.parseInt(p[5].trim()), p[6], p[7]);
    }

    /** One feedback per appointment - the rule that prevents rating spam. */
    public boolean feedbackExistsFor(String appointmentId) {
        for (Feedback f : getAll()) {
            if (f.getAppointmentId().equals(appointmentId)) return true;
        }
        return false;
    }

    public List<Feedback> getByDoctor(String doctorId) {
        List<Feedback> result = new ArrayList<>();
        for (Feedback f : getAll()) {
            if (f.getDoctorId().equals(doctorId)) result.add(f);
        }
        result.sort(Comparator.comparing(Feedback::getDate).reversed());
        return result;
    }

    public List<Feedback> getByPatient(String patientId) {
        List<Feedback> result = new ArrayList<>();
        for (Feedback f : getAll()) {
            if (f.getPatientId().equals(patientId)) result.add(f);
        }
        return result;
    }

    /** @return the doctor's mean rating out of 5, or {@code 0} when unrated. */
    public double averageRatingForDoctor(String doctorId) {
        List<Feedback> list = getByDoctor(doctorId);
        if (list.isEmpty()) return 0;
        double sum = 0;
        for (Feedback f : list) sum += f.getDoctorRating();
        return sum / list.size();
    }

    /** @return the hospital-wide mean facility rating, or {@code 0} when unrated. */
    public double averageFacilityRating() {
        List<Feedback> list = getAll();
        if (list.isEmpty()) return 0;
        double sum = 0;
        for (Feedback f : list) sum += f.getFacilityRating();
        return sum / list.size();
    }

    public int countForUser(String userId) {
        int n = 0;
        for (Feedback f : getAll()) {
            if (f.getPatientId().equals(userId) || f.getDoctorId().equals(userId)) n++;
        }
        return n;
    }
}
