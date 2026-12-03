package com.hms.i18n;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * The single point of translation for the whole application.
 * <p>
 * ENCAPSULATION: every screen calls {@link #t(String)} and never touches a
 * {@link ResourceBundle} itself, so the fact that translations live in
 * {@code .properties} files is hidden here. Swapping language at runtime is
 * therefore one field assignment plus a repaint, not a rewrite of the GUI.
 * <p>
 * English is the default and is also the fallback: if a key is missing from a
 * translated bundle the English text is shown rather than an exception or an
 * empty label, so a partial translation can never blank out a screen.
 */
public final class Messages {

    /** The languages offered in the selector. */
    public enum Language {
        ENGLISH("en", "English"),
        CHINESE("zh", "中文"),
        MALAY("ms", "Bahasa Melayu");

        private final String code;
        private final String label;

        Language(String code, String label) { this.code = code; this.label = label; }

        public String getCode() { return code; }
        /** The language's own name, shown in the selector. */
        public String getLabel() { return label; }

        public static Language fromCode(String code) {
            if (code != null) {
                for (Language l : values()) {
                    if (l.code.equalsIgnoreCase(code.trim())) return l;
                }
            }
            return ENGLISH;
        }

        @Override public String toString() { return label; }
    }

    private static final String BUNDLE = "com.hms.i18n.messages";

    private static Language current = Language.ENGLISH;
    private static ResourceBundle bundle = load(Language.ENGLISH);
    private static ResourceBundle english = load(Language.ENGLISH);

    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private Messages() { /* static utility - never instantiated */ }

    private static ResourceBundle load(Language lang) {
        try {
            return ResourceBundle.getBundle(BUNDLE, new Locale(lang.getCode()));
        } catch (MissingResourceException ex) {
            System.err.println("[HMS] Translation bundle missing for " + lang.getCode()
                    + "; falling back to English.");
            try {
                return ResourceBundle.getBundle(BUNDLE, Locale.ENGLISH);
            } catch (MissingResourceException fatal) {
                return null;
            }
        }
    }

    public static Language getLanguage() { return current; }

    /**
     * Switches language for the rest of the session and tells every registered
     * screen to relabel itself.
     */
    public static void setLanguage(Language lang) {
        if (lang == null || lang == current) return;
        current = lang;
        bundle = load(lang);
        for (Runnable r : new ArrayList<>(LISTENERS)) {
            try {
                r.run();
            } catch (RuntimeException ex) {
                // One screen failing to relabel must not stop the others.
                System.err.println("[HMS] Language refresh failed: " + ex.getMessage());
            }
        }
    }

    /**
     * Registers a callback fired whenever the language changes, so open windows
     * can relabel without being rebuilt.
     */
    public static void addChangeListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void removeChangeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    /**
     * Translates one key.
     *
     * @return the translation, the English text if the key is missing from the
     *         current bundle, or the key itself if it is unknown everywhere -
     *         which makes an untranslated string obvious on screen instead of
     *         throwing.
     */
    public static String t(String key) {
        if (key == null) return "";
        try {
            if (bundle != null && bundle.containsKey(key)) return bundle.getString(key);
        } catch (MissingResourceException ignored) {
            // fall through to English
        }
        try {
            if (english != null && english.containsKey(key)) return english.getString(key);
        } catch (MissingResourceException ignored) {
            // fall through to the key
        }
        return key;
    }

    /** Translates a key and substitutes {0}, {1}, ... positionally. */
    public static String t(String key, Object... args) {
        String pattern = t(key);
        if (args == null) return pattern;
        for (int i = 0; i < args.length; i++) {
            pattern = pattern.replace("{" + i + "}", String.valueOf(args[i]));
        }
        return pattern;
    }

    /** Every selectable language, for populating the combo box. */
    public static List<Language> languages() {
        return Collections.unmodifiableList(java.util.Arrays.asList(Language.values()));
    }
}