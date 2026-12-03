package com.hms.test;

import com.hms.util.FileStorage;

/**
 * Entry point for {@link RoleWorkflowTest}.
 * <p>
 * The workflow suite writes real records, so this launcher refuses to start
 * unless storage has been redirected away from the shipped {@code data/} folder.
 * Run it as:
 * <pre>
 *   java -cp bin -Dhms.data.dir=/path/to/scratch/copy com.hms.test.RunRoleWorkflows
 * </pre>
 */
public final class RunRoleWorkflows {

    private RunRoleWorkflows() { /* utility */ }

    public static void main(String[] args) {
        String dir = System.getProperty("hms.data.dir");
        if (dir == null || dir.trim().isEmpty()) {
            System.err.println("REFUSING TO RUN.");
            System.err.println("This suite creates and modifies records. Point it at a copy:");
            System.err.println("  java -cp bin -Dhms.data.dir=<scratch copy> "
                    + "com.hms.test.RunRoleWorkflows");
            System.exit(2);
        }

        System.out.println("APU MEDICAL CENTRE - HMS  |  role workflow verification");
        System.out.println("Data folder: " + FileStorage.dataDirPath());

        RoleWorkflowTest.run();

        int failed = TestHarness.summarise();
        System.out.println(failed > 0 ? "RESULT: FAILURES PRESENT" : "RESULT: ALL CHECKS PASSED");
        System.exit(failed > 0 ? 1 : 0);
    }
}
