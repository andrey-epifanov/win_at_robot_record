package com.qa.record.inspector;

import java.util.prefs.Preferences;

/**
 * Persistent limits for auto-naming elements: the max label length after which
 * a caption is truncated, and the truncation suffix style.  Stored via
 * {@link Preferences} so they survive restarts.
 */
public final class NameSettings {

    public enum Truncation {
        ELLIPSIS("…"),
        DOTS("..."),
        NONE("");

        private final String suffix;

        Truncation(String suffix) {
            this.suffix = suffix;
        }

        public String suffix() {
            return suffix;
        }
    }

    private static final int DEFAULT_MAX = 15;
    private static final String KEY_MAX = "elementNameMaxLength";
    private static final String KEY_TRUNC = "elementNameTruncation";

    private NameSettings() {
    }

    public static int maxLength() {
        return Preferences.userNodeForPackage(NameSettings.class).getInt(KEY_MAX, DEFAULT_MAX);
    }

    public static void setMaxLength(int value) {
        Preferences.userNodeForPackage(NameSettings.class).putInt(KEY_MAX, Math.max(1, value));
    }

    public static Truncation truncation() {
        String s = Preferences.userNodeForPackage(NameSettings.class).get(KEY_TRUNC, Truncation.ELLIPSIS.name());
        try {
            return Truncation.valueOf(s);
        } catch (IllegalArgumentException e) {
            return Truncation.ELLIPSIS;
        }
    }

    public static void setTruncation(Truncation t) {
        Preferences.userNodeForPackage(NameSettings.class).put(KEY_TRUNC, t.name());
    }
}
