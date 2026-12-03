package com.hms.test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * A minimal assertion and reporting harness so the test classes can run with no
 * external testing library (the project is not allowed build dependencies).
 */
public class TestHarness {

    private static int passed = 0;
    private static int failed = 0;
    private static final List<String> failures = new ArrayList<>();
    private static String suite = "";

    public static void suite(String name) {
        suite = name;
        System.out.println();
        System.out.println("== " + name + " " + repeat('=', Math.max(0, 66 - name.length())));
    }

    public static void check(String description, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("  [PASS] " + description);
        } else {
            failed++;
            failures.add(suite + " -> " + description);
            System.out.println("  [FAIL] " + description);
        }
    }

    public static void assertEquals(String description, Object expected, Object actual) {
        boolean ok = expected == null ? actual == null : expected.equals(actual);
        if (!ok) description = description + "  (expected <" + expected + ">, got <" + actual + ">)";
        check(description, ok);
    }

    public static void assertEqualsDouble(String description, double expected, double actual) {
        boolean ok = Math.abs(expected - actual) < 0.005;
        if (!ok) description = description + String.format("  (expected %.2f, got %.2f)", expected, actual);
        check(description, ok);
    }

    /** Asserts that running the given code throws nothing at all. */
    public static void doesNotThrow(String description, Runnable action) {
        try {
            action.run();
            check(description, true);
        } catch (Throwable t) {
            check(description + "  (threw " + t.getClass().getSimpleName()
                    + ": " + t.getMessage() + ")", false);
        }
    }

    public static int summarise() {
        System.out.println();
        System.out.println(repeat('=', 70));
        System.out.println("TOTAL: " + (passed + failed) + " checks    PASSED: " + passed
                + "    FAILED: " + failed);
        if (!failures.isEmpty()) {
            System.out.println();
            System.out.println("Failures:");
            for (String f : failures) System.out.println("  - " + f);
        }
        System.out.println(repeat('=', 70));
        return failed;
    }

    /** Deletes every .txt in data/ so a suite starts from a known state. */
    public static void clearDataFolder() {
        // SAFETY: these suites are destructive by design. They must only ever
        // run against a throw-away folder, never the live data. RunAllTests
        // redirects FileStorage with -Dhms.data.dir before any service loads;
        // if that has not happened we refuse rather than delete real records.
        if (System.getProperty("hms.data.dir") == null) {
            throw new IllegalStateException(
                    "Refusing to clear the live data folder. Run the destructive "
                    + "suites through com.hms.test.RunAllTests, which redirects "
                    + "storage to a temporary folder first.");
        }
        File dir = new File(com.hms.util.FileStorage.DATA_DIR);
        if (!dir.exists()) {
            if (!dir.mkdirs()) System.err.println("Could not create data/");
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isFile() && !f.delete()) System.err.println("Could not delete " + f.getName());
        }
    }

    /** Writes deliberately broken content into a data file. */
    public static void corrupt(String fileName, String content) {
        try {
            java.nio.file.Files.write(
                    java.nio.file.Paths.get(com.hms.util.FileStorage.DATA_DIR, fileName),
                    content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception e) {
            System.err.println("Could not corrupt " + fileName + ": " + e.getMessage());
        }
    }

    private static String repeat(char c, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(c);
        return sb.toString();
    }

    private TestHarness() { }
}
