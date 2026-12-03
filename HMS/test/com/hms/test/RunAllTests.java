package com.hms.test;

/**
 * Runs every headless test suite in order and exits non-zero if anything failed,
 * so the whole set can be driven from one command:
 * <pre>
 *   java -cp out;test-out com.hms.test.RunAllTests     (Windows)
 *   java -cp out:test-out com.hms.test.RunAllTests     (macOS / Linux)
 * </pre>
 * These tests are development artefacts. They drive the service layer and the
 * text-file persistence directly, with no GUI, and they rewrite the {@code data/}
 * folder as they run - so run them in a scratch copy, not over demo data you
 * want to keep.
 */
public class RunAllTests {

    public static void main(String[] args) {
        // These suites wipe and corrupt data files on purpose. Point storage at
        // a temporary folder FIRST, before any service class is loaded, so the
        // real data/ folder is never touched.
        if (System.getProperty("hms.data.dir") == null) {
            try {
                java.nio.file.Path tmp =
                        java.nio.file.Files.createTempDirectory("hms-test-data");
                System.setProperty("hms.data.dir", tmp.toAbsolutePath().toString());
            } catch (java.io.IOException e) {
                System.err.println("Could not create a temporary data folder: " + e);
                System.exit(2);
            }
        }
        System.out.println("APU MEDICAL CENTRE - HMS  |  headless test run");
        System.out.println("Sandbox data folder: " + System.getProperty("hms.data.dir"));
        System.out.println("Java " + System.getProperty("java.version")
                + "  |  " + java.time.LocalDateTime.now());

        PersistenceTest.run();
        RobustnessTest.run();
        WorkflowTest.run();

        int failed = TestHarness.summarise();
        if (failed > 0) {
            System.out.println("RESULT: FAILURES PRESENT");
            System.exit(1);
        }
        System.out.println("RESULT: ALL CHECKS PASSED");
    }

    private RunAllTests() { }
}
