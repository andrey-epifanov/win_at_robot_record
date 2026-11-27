package com.qa.record.i18n;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;

/**
 * Runtime message bundle with live language switching.  Changing the language
 * updates an observable value; UI nodes either re-read {@link #get(String)} on
 * refresh or bind to the future-looking helpers.  The selection is persisted in
 * {@link java.util.prefs.Preferences} so it survives restarts.
 */
public final class I18n {

    private static final String BUNDLE = "messages";
    private static final String PREFS_KEY = "language";

    private static final ObjectProperty<Lang> lang = new SimpleObjectProperty<>(Lang.RU);
    private static final StringProperty statusText = new SimpleStringProperty("");

    private I18n() {
    }

    static {
        Preferences prefs = Preferences.userNodeForPackage(I18n.class);
        String saved = prefs.get(PREFS_KEY, null);
        if (saved != null) {
            try {
                lang.set(Lang.valueOf(saved));
            } catch (IllegalArgumentException ignored) {
                // keep default
            }
        }
    }

    public static Lang lang() {
        return lang.get();
    }

    public static ObjectProperty<Lang> langProperty() {
        return lang;
    }

    public static void setLang(Lang value) {
        lang.set(value);
        Preferences.userNodeForPackage(I18n.class).put(PREFS_KEY, value.name());
    }

    public static StringProperty statusProperty() {
        return statusText;
    }

    public static String get(String key) {
        Locale loc = lang.get() == Lang.RU ? new Locale("ru") : Locale.ENGLISH;
        try {
            return ResourceBundle.getBundle(BUNDLE, loc).getString(key);
        } catch (MissingResourceException e) {
            return key;
        }
    }

    /** Returns text for a key, falling back to the key itself. */
    public static String t(String key) {
        return get(key);
    }

    /** Returns text for a key, or {@code fallback} if the key is missing. */
    public static String t(String key, String fallback) {
        try {
            Locale loc = lang.get() == Lang.RU ? new Locale("ru") : Locale.ENGLISH;
            return ResourceBundle.getBundle(BUNDLE, loc).getString(key);
        } catch (MissingResourceException e) {
            return fallback;
        }
    }
}
