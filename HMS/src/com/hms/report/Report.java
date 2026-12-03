package com.hms.report;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * OOP CONCEPT - ABSTRACTION + POLYMORPHISM (Template Method pattern).
 * <p>
 * Every analytical report the Medical Manager can run is a subclass of this
 * class. {@link #generate()} is declared {@code final}: it fixes the shape every
 * report shares - the hospital banner, the title, the timestamp, the separator
 * rules and the footer - and delegates only the part that actually differs to
 * the abstract {@link #buildBody(StringBuilder)}.
 * <p>
 * The payoff is visible in {@code ReportService.getAvailableReports()}, which
 * hands back a {@code List<Report>}. The GUI loops over that list and calls
 * {@code report.generate()} on each element without ever knowing whether it is
 * holding a {@link RevenueReport} or a {@link DoctorPerformanceReport} - adding
 * a sixth report type later requires no change to the GUI at all.
 */
public abstract class Report {

    protected static final String LINE =
            "==================================================================";
    protected static final String THIN =
            "------------------------------------------------------------------";

    /** ABSTRACTION: each subclass names itself. */
    public abstract String getTitle();

    /** ABSTRACTION: a one-line explanation shown next to the report chooser. */
    public abstract String getDescription();

    /**
     * ABSTRACTION: the only part a subclass has to write. Called by the fixed
     * {@link #generate()} algorithm below.
     *
     * @param sb the buffer to append this report's content to
     */
    protected abstract void buildBody(StringBuilder sb);

    /**
     * TEMPLATE METHOD - deliberately {@code final} so no subclass can change the
     * report's overall structure, only its content.
     *
     * @return the fully-formatted, printable report
     */
    public final String generate() {
        StringBuilder sb = new StringBuilder();
        sb.append(LINE).append('\n');
        sb.append("            APU MEDICAL CENTRE - HOSPITAL MANAGEMENT SYSTEM\n");
        sb.append(LINE).append('\n');
        sb.append("Report    : ").append(getTitle()).append('\n');
        sb.append("Generated : ")
          .append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))
          .append('\n');
        sb.append(LINE).append("\n\n");

        buildBody(sb);

        sb.append('\n').append(THIN).append('\n');
        sb.append("End of report. Figures are calculated live from the data/ text files.\n");
        return sb.toString();
    }

    // ---- small shared formatting helpers, inherited by every subclass ----

    protected void section(StringBuilder sb, String heading) {
        sb.append('\n').append(heading).append('\n').append(THIN).append('\n');
    }

    protected void row(StringBuilder sb, String label, Object value) {
        sb.append(String.format("  %-38s %s%n", label, value));
    }

    protected void money(StringBuilder sb, String label, double value) {
        sb.append(String.format("  %-38s RM %,12.2f%n", label, value));
    }

    /** A simple text bar chart, so the report reads well in a plain .txt export. */
    protected String bar(int value, int max) {
        if (max <= 0) return "";
        int width = (int) Math.round((value / (double) max) * 24);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < width; i++) b.append('#');
        return b.toString();
    }

    @Override
    public String toString() { return getTitle(); }
}
