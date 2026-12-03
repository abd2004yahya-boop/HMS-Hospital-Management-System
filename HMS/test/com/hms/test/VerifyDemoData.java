package com.hms.test;

/**
 * Non-destructive verification of the shipped demonstration data.
 * <p>
 * Unlike {@link RunAllTests}, this reads the real {@code data/} folder and
 * changes nothing. It confirms that the original accounts still work, that
 * every foreign key resolves, and that the new features have data behind them.
 */
public final class VerifyDemoData {

    private VerifyDemoData() { /* utility */ }

    public static void main(String[] args) {
        System.out.println("APU MEDICAL CENTRE - HMS  |  demonstration data verification");
        System.out.println("Data folder: " + com.hms.util.FileStorage.dataDirPath());
        ExtensionTest.run();
        RbacTest.run();
        int failed = TestHarness.summarise();
        if (failed > 0) {
            System.out.println("RESULT: FAILURES PRESENT");
            System.exit(1);
        }
        System.out.println("RESULT: ALL CHECKS PASSED");
        System.exit(0);
    }
}
