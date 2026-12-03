package com.hms.util;

import java.util.List;

/**
 * Generates sequential, human-readable primary keys such as {@code U001} or
 * {@code AP012} by scanning the highest existing key in a data file.
 * <p>
 * The prefix comparison is deliberately strict: a prefix only matches when the
 * remainder of the key is numeric. That stops the {@code "A"} prefix used for
 * assessments from ever colliding with the {@code "AT"} prefix used for
 * assessment types if the two ever shared a file.
 */
public final class IdGenerator {

    private IdGenerator() { /* static utility - never instantiated */ }

    /**
     * @param prefix   letter prefix for this entity, e.g. {@code "AP"}
     * @param fileName data file to scan for the current maximum
     * @return the next free id, zero-padded to three digits
     */
    public static String nextId(String prefix, String fileName) {
        List<String> lines = FileStorage.readLines(fileName);
        int max = 0;
        for (String line : lines) {
            String[] parts = line.split("\\|", -1);
            if (parts.length == 0) continue;
            String key = parts[0].trim();
            if (!key.startsWith(prefix) || key.length() <= prefix.length()) continue;
            String digits = key.substring(prefix.length());
            if (!digits.matches("\\d+")) continue; // e.g. "AT001" must not match prefix "A"
            try {
                int n = Integer.parseInt(digits);
                if (n > max) max = n;
            } catch (NumberFormatException ignored) {
                // Unreachable given the regex above, but harmless to guard twice.
            }
        }
        return prefix + String.format("%03d", max + 1);
    }
}
