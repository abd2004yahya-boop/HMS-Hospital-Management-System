package com.hms.service;

import com.hms.report.AssetUtilisationReport;
import com.hms.report.ClinicalActivityReport;
import com.hms.report.DoctorPerformanceReport;
import com.hms.report.FullHospitalReport;
import com.hms.report.Report;
import com.hms.report.RevenueReport;
import com.hms.util.FileStorage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

/**
 * Supplies the Medical Manager's analytical reports.
 * <p>
 * OOP CONCEPT - POLYMORPHISM: this class hands the GUI a {@code List<Report>}.
 * The reports panel simply puts that list into a combo box and calls
 * {@code generate()} on whichever element is selected; it contains no
 * {@code if (report is a RevenueReport)} logic whatsoever. A new report type is
 * added by writing one subclass and adding it to the list below.
 */
public class ReportService {

    /** Every report the manager can run, in menu order. */
    public List<Report> getAvailableReports() {
        return Arrays.asList(
                new ClinicalActivityReport(),
                new RevenueReport(),
                new DoctorPerformanceReport(),
                new AssetUtilisationReport(),
                new FullHospitalReport());
    }

    /** Backwards-compatible entry point: the consolidated report as plain text. */
    public String generateHospitalReport() {
        return new FullHospitalReport().generate();
    }

    /**
     * Writes a generated report into {@code data/} as a plain .txt file.
     *
     * @return the path written, or {@code null} if the export failed
     */
    public String export(String content, String fileName) {
        try {
            FileStorage.ensureDataDir();
            java.nio.file.Path path = Paths.get(FileStorage.DATA_DIR, fileName);
            Files.write(path, content.getBytes(StandardCharsets.UTF_8));
            return path.toString();
        } catch (IOException e) {
            System.err.println("[HMS] Report export failed: " + e.getMessage());
            return null;
        }
    }
}
