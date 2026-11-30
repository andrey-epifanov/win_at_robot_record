package com.qa.record.recorder;

import java.util.prefs.Preferences;

/**
 * Persistent shortcut for "add a check step while recording" in the Recorder.
 * Stored via {@link Preferences} so it survives restarts.  The default is Insert.
 */
public final class RecorderSettings {

    private static final String KEY_CHECK = "recorderCheckKey";
    private static final String DEFAULT_CHECK = "INSERT";

    private RecorderSettings() {
    }

    public static String checkKey() {
        return Preferences.userNodeForPackage(RecorderSettings.class)
                .get(KEY_CHECK, DEFAULT_CHECK).trim().toUpperCase();
    }

    public static void setCheckKey(String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        Preferences.userNodeForPackage(RecorderSettings.class)
                .put(KEY_CHECK, value.trim().toUpperCase());
    }

    public static String defaultCheckKey() {
        return DEFAULT_CHECK;
    }

    /** Keys offered in the Settings combo. */
    public static String[] supportedKeys() {
        return new String[]{
                "INSERT", "DELETE", "F2", "F3", "F4", "F5", "F6", "F7", "F8",
                "F9", "F10", "F11", "F12", "HOME", "END", "PAGE_UP", "PAGE_DOWN",
                "MULTIPLY", "ADD", "SUBTRACT"};
    }

    /** Windows virtual-key code for a supported key name, or -1 if unknown. */
    public static int vkCode(String key) {
        if (key == null) {
            return -1;
        }
        switch (key) {
            case "INSERT": return 0x2D;
            case "DELETE": return 0x2E;
            case "HOME": return 0x24;
            case "END": return 0x23;
            case "PAGE_UP": return 0x21;
            case "PAGE_DOWN": return 0x22;
            case "MULTIPLY": return 0x6A;
            case "ADD": return 0x6B;
            case "SUBTRACT": return 0x6D;
            default:
                if (key.matches("F([1-9]|1[0-2])")) {
                    int n = Integer.parseInt(key.substring(1));
                    return 0x6F + n; // F1 = 0x70
                }
                return -1;
        }
    }

    /** Convenience: the virtual-key code for the configured check key. */
    public static int checkVk() {
        return vkCode(checkKey());
    }
}
