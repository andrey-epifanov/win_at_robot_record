package com.qa.record.inspector;

import java.util.prefs.Preferences;

/**
 * Persistent shortcut for "remember the currently hovered/selected element" in
 * the Inspector.  Stored via {@link Preferences} so it survives restarts.
 * The default is the Insert key.
 */
public final class ShortcutSettings {

    private static final String KEY_REMEMBER = "rememberKey";
    private static final String DEFAULT_REMEMBER = "INSERT";

    private ShortcutSettings() {
    }

    public static String rememberKey() {
        return Preferences.userNodeForPackage(ShortcutSettings.class)
                .get(KEY_REMEMBER, DEFAULT_REMEMBER).trim().toUpperCase();
    }

    public static void setRememberKey(String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        Preferences.userNodeForPackage(ShortcutSettings.class)
                .put(KEY_REMEMBER, value.trim().toUpperCase());
    }

    public static String defaultRememberKey() {
        return DEFAULT_REMEMBER;
    }
}
