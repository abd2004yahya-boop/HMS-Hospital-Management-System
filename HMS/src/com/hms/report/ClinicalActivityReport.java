package com.hms.report;

import com.hms.model.Appointment;
import com.hms.model.Assessment;
import com.hms.model.AssessmentType;
import com.hms.model.Department;
import com.hms.model.LabRequest;
import com.hms.model.MedicalGrade;
import com.hms.service.AppointmentService;
import com.hms.service.AssessmentService;
import com.hms.service.AssessmentTypeService;
import com.hms.service.DepartmentService;
import com.hms.service.LabRequestService;
import com.hms.service.UserService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** INHERITANCE: hospital-wide clinical throughput and case-mix metrics. */
public class ClinicalActivityReport extends Report {

    private final UserService userService = new UserService();
    private final AssessmentService assessmentService = new AssessmentService();
    private final AssessmentTypeService typeService = new AssessmentTypeService();
    private final DepartmentService departmentService = new DepartmentService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final LabRequestService labRequestService = new LabRequestService();

    @Override
    public String getTitle() { return "Clinical Activity & Case Mix"; }

    @Override
    public String getDescription() {
        return "Patient volumes, appointment outcomes, medical grade distribution and diagnostics workload.";
    }

    @Override
    protected void buildBody(StringBuilder sb) {
        List<Assessment> assessments = assessmentService.getAll();
        List<Appointment> appts = appointmentService.getAll();
        List<LabRequest> labs = labRequestService.getAll();

        section(sb, "HOSPITAL AT A GLANCE");
        row(sb, "Registered patients", userService.getAllPatients().size());
        row(sb, "Active doctors", userService.getActiveDoctors().size());
        row(sb, "Medical managers", userService.getAllManagers().size());
        row(sb, "Clinical departments", departmentService.count());
        row(sb, "Assessment types configured", typeService.count());
        row(sb, "Assessments logged", assessments.size());

        section(sb, "APPOINTMENT OUTCOMES");
        if (appts.isEmpty()) {
            sb.append("  No appointments have been booked yet.\n");
        } else {
            Map<String, Integer> byStatus = new LinkedHashMap<>();
            for (Appointment.Status s : Appointment.Status.values()) byStatus.put(s.getLabel(), 0);
            for (Appointment a : appts) byStatus.merge(a.getStatus().getLabel(), 1, Integer::sum);
            int max = byStatus.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            for (Map.Entry<String, Integer> e : byStatus.entrySet()) {
                sb.append(String.format("  %-24s %4d  %s%n",
                        e.getKey(), e.getValue(), bar(e.getValue(), max)));
            }
            long completed = appts.stream()
                    .filter(a -> a.getStatus() == Appointment.Status.COMPLETED).count();
            long cancelled = appts.stream()
                    .filter(a -> a.getStatus() == Appointment.Status.CANCELLED).count();
            row(sb, "Completion rate", String.format("%.1f%%", (completed * 100.0) / appts.size()));
            row(sb, "Cancellation rate", String.format("%.1f%%", (cancelled * 100.0) / appts.size()));
        }

        section(sb, "MEDICAL GRADE DISTRIBUTION");
        if (assessments.isEmpty()) {
            sb.append("  No assessments logged yet.\n");
        } else {
            Map<String, Integer> grades = new LinkedHashMap<>();
            for (MedicalGrade g : MedicalGrade.values()) grades.put(g.getLabel(), 0);
            for (Assessment a : assessments) grades.merge(a.getGrade().getLabel(), 1, Integer::sum);
            int max = grades.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            for (Map.Entry<String, Integer> e : grades.entrySet()) {
                sb.append(String.format("  %-24s %4d  %s%n",
                        e.getKey(), e.getValue(), bar(e.getValue(), max)));
            }
            double avgSeverity = assessments.stream()
                    .mapToInt(Assessment::getSeverityScore).average().orElse(0);
            row(sb, "Mean severity score", String.format("%.1f / 100", avgSeverity));
        }

        section(sb, "ASSESSMENTS PER DEPARTMENT");
        Map<String, Integer> perDept = new LinkedHashMap<>();
        for (Department d : departmentService.getAll()) perDept.put(d.getName(), 0);
        for (Assessment a : assessments) {
            AssessmentType t = typeService.findById(a.getAssessmentTypeId());
            Department d = t != null ? departmentService.findById(t.getDepartmentId()) : null;
            perDept.merge(d != null ? d.getName() : "Unattributed", 1, Integer::sum);
        }
        if (perDept.isEmpty()) {
            sb.append("  No departments configured yet.\n");
        } else {
            int max = perDept.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            for (Map.Entry<String, Integer> e : perDept.entrySet()) {
                sb.append(String.format("  %-24s %4d  %s%n",
                        e.getKey(), e.getValue(), bar(e.getValue(), max)));
            }
        }

        section(sb, "DIAGNOSTICS WORKLOAD (LAB / IMAGING)");
        if (labs.isEmpty()) {
            sb.append("  No lab or imaging requests raised yet.\n");
        } else {
            Map<String, Integer> byType = new LinkedHashMap<>();
            Map<String, Integer> byStatus = new LinkedHashMap<>();
            for (LabRequest r : labs) {
                byType.merge(r.getType().getLabel(), 1, Integer::sum);
                byStatus.merge(r.getStatus().getLabel(), 1, Integer::sum);
            }
            for (Map.Entry<String, Integer> e : byType.entrySet()) row(sb, e.getKey(), e.getValue());
            sb.append('\n');
            for (Map.Entry<String, Integer> e : byStatus.entrySet()) {
                row(sb, "Status: " + e.getKey(), e.getValue());
            }
            long withResult = labs.stream().filter(LabRequest::hasResult).count();
            row(sb, "Results returned to patient record", withResult + " of " + labs.size());
        }
    }
}
