package com.hms.util;

/**
 * Command-line entry point for preparing the demonstration data without
 * starting the GUI. Useful for verification and for regenerating the dataset
 * on a machine with no display.
 */
public final class SeedDemoData {

    private SeedDemoData() { /* utility */ }

    public static void main(String[] args) {
        FileStorage.ensureDataDir();
        System.out.println("[HMS] Data folder: " + FileStorage.dataDirPath());
        DemoDataExpander expander = new DemoDataExpander();
        expander.expand();
        expander.refreshDemoDates();
    }
}
