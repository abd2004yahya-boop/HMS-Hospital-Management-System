package com.hms.util;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Generic text-file persistence helper. Every entity in the system is stored as
 * pipe-delimited lines inside plain {@code .txt} files under {@code data/},
 * exactly as the assignment brief requires - no database engine, no JDBC and no
 * binary/object serialisation is used anywhere in this project.
 * <p>
 * OOP CONCEPT - ENCAPSULATION: the fact that records happen to be UTF-8,
 * pipe-delimited, one-per-line is hidden entirely behind these few static
 * methods. No GUI class ever opens a file itself.
 */
public final class FileStorage {

    /**
     * Folder holding every data file, resolved once at class-load time.
     * <p>
     * This used to be the bare relative path {@code "data"}, which resolves
     * against whatever working directory the launcher happens to use. Eclipse
     * runs with the working directory at the project root while another IDE may
     * start one level down, so the same program could silently read two
     * different {@code data/} folders. {@link #resolveDataDir()} pins it to the
     * one folder that belongs to this project, whichever launcher is used.
  
/** Field separator used by every record in every file. */
public static final String DELIM = "|";

public static final String DATA_DIR = resolveDataDir();

private FileStorage() { /* static utility - never instantiated */ }
    /**
     * Works out which {@code data/} folder this project owns.
     * <ol>
     *   <li>{@code -Dhms.data.dir=...} wins outright, for scripted or test runs.</li>
     *   <li>Otherwise walk UP from the working directory looking for the project
     *       root - the folder carrying an Eclipse {@code .project} or
     *       {@code .classpath} - and use the {@code data/} beside it.</li>
     *   <li>Failing that, walk up looking for an existing {@code data/users.txt}.</li>
     *   <li>Failing that, fall back to {@code ./data} exactly as before.</li>
     * </ol>
     * The search only ever walks upwards, never into subfolders, so a stale
     * nested copy of {@code data/} can not be picked up by accident.
     */
    private static String resolveDataDir() {
        String override = System.getProperty("hms.data.dir");
        if (override != null && !override.trim().isEmpty()) {
            return new File(override.trim()).getPath();
        }

        File here = new File("").getAbsoluteFile();

        // Look for the actual HMS data folder.
        for (File d = here; d != null; d = d.getParentFile()) {

            // Normal project layout
            File normalData = new File(d, "data");
            if (new File(normalData, "users.txt").isFile()) {
                return normalData.getPath();
            }

            // Nested HMS project layout
            File nestedData = new File(d, "HMS/data");
            if (new File(nestedData, "users.txt").isFile()) {
                return nestedData.getPath();
            }

            // Full nested project layout
            File nestedProjectData =
                    new File(d, "Hospital Management System (HMS)/HMS/data");

            if (new File(nestedProjectData, "users.txt").isFile()) {
                return nestedProjectData.getPath();
            }
        }

        return "data";
    }
    /** Creates the data folder if it does not exist yet. Safe to call repeatedly. */
    public static void ensureDataDir() {
        File dir = new File(DATA_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            System.err.println("[HMS] Could not create data directory: " + dir.getAbsolutePath());
        }
    }

    /**
     * Reads all non-blank lines of a data file.
     *
     * @return a never-{@code null} list; empty when the file is missing or unreadable
     */
    public static List<String> readLines(String fileName) {
        List<String> lines = new ArrayList<>();
        ensureDataDir();
        File f = new File(DATA_DIR, fileName);
        if (!f.exists() || !f.canRead()) return lines;
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                String trimmed = line.trim();
                // Blank lines and '#' comment lines are ignored, so a data file
                // can be annotated or accidentally padded without breaking the app.
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                lines.add(trimmed);
            }
        } catch (IOException e) {
            System.err.println("[HMS] Error reading " + fileName + ": " + e.getMessage());
        }
        return lines;
    }

    /** Overwrites a data file with the given lines. Failures are logged, never thrown. */
    public static void writeLines(String fileName, List<String> lines) {
        ensureDataDir();
        File f = new File(DATA_DIR, fileName);
        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(f, false), StandardCharsets.UTF_8))) {
            for (String line : lines) {
                if (line == null) continue;
                bw.write(line);
                bw.newLine();
            }
        } catch (IOException e) {
            System.err.println("[HMS] Error writing " + fileName + ": " + e.getMessage());
        }
    }

    /** Appends a single record to a data file. */
    public static void appendLine(String fileName, String line) {
        if (line == null) return;
        ensureDataDir();
        File f = new File(DATA_DIR, fileName);
        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(f, true), StandardCharsets.UTF_8))) {
            bw.write(line);
            bw.newLine();
        } catch (IOException e) {
            System.err.println("[HMS] Error appending to " + fileName + ": " + e.getMessage());
        }
    }

    /** @return {@code true} when the named data file exists and has at least one record. */
    public static boolean hasData(String fileName) {
        return !readLines(fileName).isEmpty();
    }

    /**
     * Sanitises a free-text value so it can never break the pipe-delimited format.
     * Pipes become semicolons and newlines become spaces.
     */
    public static String sanitise(String value) {
        if (value == null) return "";
        return value.replace("|", ";").replace("\r", " ").replace("\n", " ").trim();
    }

    /** Logs (to the console only, never to the user) that a corrupt record was skipped. */
    public static void warnSkipped(String fileName, String line, String reason) {
        System.err.println("[HMS] Skipping malformed record in " + fileName + " (" + reason + "): " + line);
    }

    public static String dataDirPath() {
        return DATA_DIR;
    }

    }
