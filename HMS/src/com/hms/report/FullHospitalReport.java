package com.hms.report;

import java.util.Arrays;
import java.util.List;

/**
 * OOP CONCEPT - POLYMORPHISM, demonstrated as directly as it gets.
 * <p>
 * This report contains no statistics of its own. It holds a
 * {@code List<Report>} of its siblings and, in {@link #buildBody(StringBuilder)},
 * calls {@code section.generate()} on each of them. Which implementation of
 * {@code generate()} - strictly, which {@code buildBody} - actually runs is
 * decided at runtime by the object's real class, not by the {@code Report}
 * reference type the loop is written against. This is the composite/consolidated
 * report the Medical Manager exports for hospital board meetings.
 */
public class FullHospitalReport extends Report {

    private final List<Report> sections = Arrays.asList(
            new ClinicalActivityReport(),
            new RevenueReport(),
            new DoctorPerformanceReport(),
            new AssetUtilisationReport());

    @Override
    public String getTitle() { return "Consolidated Hospital Report (all sections)"; }

    @Override
    public String getDescription() {
        return "Every analytical section above, combined into a single printable document.";
    }

    @Override
    protected void buildBody(StringBuilder sb) {
        for (Report section : sections) {
            // POLYMORPHIC CALL: the runtime type of `section` picks the implementation.
            sb.append(section.generate()).append("\n\n");
        }
    }
}
