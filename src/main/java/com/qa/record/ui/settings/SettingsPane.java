package com.qa.record.ui.settings;

import com.qa.record.i18n.I18n;
import com.qa.record.i18n.Lang;
import com.qa.record.inspector.NameSettings;
import com.qa.record.inspector.ShortcutSettings;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

/**
 * Settings panel.  Exposes the UI language (RU/EN) with live switching and the
 * element auto-naming limits (max label length and truncation style).  All
 * values are persisted via {@link java.util.prefs.Preferences} so they survive
 * restarts.  Hook point for later options (exe path, working dir, timeouts,
 * screenshot folder, Allure toggle default).
 */
public final class SettingsPane extends VBox {

    private final Runnable onLanguageChanged;
    private final Spinner<Integer> maxLenSpinner = new Spinner<>(1, 200, NameSettings.maxLength(), 1);
    private final ComboBox<NameSettings.Truncation> truncCombo =
            new ComboBox<>(FXCollections.observableArrayList(NameSettings.Truncation.values()));
    private final ComboBox<String> rememberKeyCombo = new ComboBox<>();
    private final ComboBox<String> checkKeyCombo = new ComboBox<>();

    public SettingsPane(Runnable onLanguageChanged) {
        this.onLanguageChanged = onLanguageChanged;
        build();
        refreshTexts();
    }

    private void build() {
        setSpacing(12);
        setPadding(new Insets(16));
        getStyleClass().add("settings-pane");

        Label langLabel = new Label();
        langLabel.setId("settings.language.label");
        langLabel.getStyleClass().add("settings-label");

        ComboBox<Lang> combo = new ComboBox<>(FXCollections.observableArrayList(Lang.values()));
        combo.setValue(I18n.lang());
        combo.valueProperty().addListener((obs, old, val) -> {
            if (val != null) {
                I18n.setLang(val);
                onLanguageChanged.run();
            }
        });

        // element auto-name limits
        Label maxLabel = new Label();
        maxLabel.setId("settings.maxlen.label");
        maxLabel.getStyleClass().add("settings-label");
        Label truncLabel = new Label();
        truncLabel.setId("settings.trunc.label");
        truncLabel.getStyleClass().add("settings-label");

        maxLenSpinner.setPrefWidth(110);
        maxLenSpinner.valueProperty().addListener((obs, old, val) -> {
            if (val != null) {
                NameSettings.setMaxLength(val);
            }
        });

        truncCombo.setValue(NameSettings.truncation());
        truncCombo.valueProperty().addListener((obs, old, val) -> {
            if (val != null) {
                NameSettings.setTruncation(val);
            }
        });

        // remember-element shortcut (rarely-used keys; default Insert)
        rememberKeyCombo.getItems().addAll(
                "INSERT", "DELETE", "F2", "F3", "F4", "F7", "F8", "F9", "F10", "F11", "F12",
                "HOME", "END", "PAGE_UP", "PAGE_DOWN", "MULTIPLY", "ADD", "SUBTRACT");
        rememberKeyCombo.setValue(ShortcutSettings.rememberKey());
        rememberKeyCombo.setEditable(true);
        rememberKeyCombo.valueProperty().addListener((obs, old, val) -> {
            if (val != null) {
                ShortcutSettings.setRememberKey(val);
            }
        });

        Label remLabel = new Label();
        remLabel.setId("settings.rememberKey.label");
        remLabel.getStyleClass().add("settings-label");

        // recorder check-step shortcut (default Insert)
        Label checkLabel = new Label();
        checkLabel.setId("settings.checkKey.label");
        checkLabel.getStyleClass().add("settings-label");
        checkKeyCombo.getItems().addAll(
                "INSERT", "DELETE", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12",
                "HOME", "END", "PAGE_UP", "PAGE_DOWN", "MULTIPLY", "ADD", "SUBTRACT");
        checkKeyCombo.setValue(com.qa.record.recorder.RecorderSettings.checkKey());
        checkKeyCombo.setEditable(true);
        checkKeyCombo.valueProperty().addListener((obs, old, val) -> {
            if (val != null) {
                com.qa.record.recorder.RecorderSettings.setCheckKey(val);
            }
        });

        getChildren().addAll(langLabel, combo, maxLabel, maxLenSpinner, truncLabel, truncCombo,
                remLabel, rememberKeyCombo, checkLabel, checkKeyCombo);
    }

    public void refreshTexts() {
        for (var n : getChildren()) {
            if (n instanceof Label l && "settings.language.label".equals(l.getId())) {
                l.setText(I18n.t("settings.language"));
            } else if (n instanceof Label l && "settings.maxlen.label".equals(l.getId())) {
                l.setText(I18n.t("settings.maxLength"));
            } else if (n instanceof Label l && "settings.trunc.label".equals(l.getId())) {
                l.setText(I18n.t("settings.truncation"));
            } else if (n instanceof Label l && "settings.rememberKey.label".equals(l.getId())) {
                l.setText(I18n.t("settings.rememberKey"));
            } else if (n instanceof Label l && "settings.checkKey.label".equals(l.getId())) {
                l.setText(I18n.t("settings.checkKey"));
            }
        }
    }
}
