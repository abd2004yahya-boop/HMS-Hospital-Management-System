package com.hms.report;

import com.hms.model.Appointment;
import com.hms.model.Doctor;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.DepartmentService;
import com.hms.service.FeedbackService;
import com.hms.service.PrescriptionService;
import com.hms.service.UserService;

import java.util.List;

/** INHERITANCE: per-doctor workload and the patient satisfaction ratings they earned. */
public class DoctorPerformanceReport extends Report {

    private final UserService userService = new UserService();
    private final AssessmentService assessmentService = new AssessmentService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final PrescriptionService prescriptionService = new PrescriptionService();
    private final FeedbackService feedbackService = new FeedbackService();
    private final DepartmentService departmentService = new DepartmentService();

    @Override
    public String getTitle() { return "Doctor Performance & Patient Ratings"; }

    @Override
    public String getDescription() {
        return "Workload, completion rates and average patient ratings for every doctor.";
    }

    @Override
    protected void buildBody(StringBuilder sb) {
        List<Doctor> doctors = userService.getAllDoctors();
        if (doctors.isEmpty()) {
            sb.append("  No doctor accounts exist yet.\n");
            return;
        }

        section(sb, "PER-DOCTOR SUMMARY");
        sb.append(String.format("  %-22s %-16s %6s %6s %6s %8s%n",
                "DOCTOR", "DEPARTMENT", "APPTS", "ASSESS", "SCRIPTS", "RATING"));
        sb.append("  ").append(THIN).append('\n');

        for (Doctor d : doctors) {
            List<Appointment> appts = appointmentService.getByDoctor(d.getUserId());
            double rating = feedbackService.averageRatingForDoctor(d.getUserId());
            sb.append(String.format("  %-22s %-16s %6d %6d %6d %8s%n",
                    trim(d.getFullName(), 22),
                    trim(departmentService.nameOf(d.getDepartmentId()), 16),
                    appts.size(),
                    assessmentService.getByDoctor(d.getUserId()).size(),
                    prescriptionService.getByDoctor(d.getUserId()).size(),
                    rating > 0 ? String.format("%.1f/5", rating) : "-"));
        }

        section(sb, "SUPERVISION STRUCTURE (DOCTOR -> MEDICAL MANAGER)");
        for (Doctor d : doctors) {
            row(sb, d.getFullName(), d.hasManager()
                    ? userService.nameOf(d.getManagerId())
                    : "** NOT ASSIGNED TO A MANAGER **");
        }

        section(sb, "PATIENT SATISFACTION");
        double facility = feedbackService.averageFacilityRating();
        row(sb, "Feedback entries received", feedbackService.count());
        row(sb, "Average clinic / facility rating",
                facility > 0 ? String.format("%.2f / 5", facility) : "No ratings yet");

        Doctor best = null;
        double bestScore = 0;
        for (Doctor d : doctors) {
            double r = feedbackService.averageRatingForDoctor(d.getUserId());
            if (r > bestScore) { bestScore = r; best = d; }
        }
        row(sb, "Highest rated doctor", best != null
                ? best.getFullName() + String.format(" (%.2f / 5)", bestScore)
                : "No ratings yet");
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + ".";
    }
}
