package com.qa.record.app;

import com.qa.record.i18n.I18n;
import com.qa.record.ui.inspector.InspectorPane;
import com.qa.record.ui.recorder.RecorderPane;
import com.qa.record.ui.settings.SettingsPane;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Main JavaFX application for win-at-robot-record.
 *
 * <p>IntelliJ-style layout: top toolbar (Inspector / Recorder / Settings),
 * a stacked content area that switches between the panels, and a status bar.
 * The UI language can be changed live from Settings and persists between runs.
 */
public class MainApp extends Application {

    private StackPane content;
    private InspectorPane inspectorPane;
    private RecorderPane recorderPane;
    private SettingsPane settingsPane;
    private Label statusLabel;
    private Button inspectBtn;
    private Button recordBtn;
    private Button settingsBtn;
    private MenuButton fileBtn;
    private Button helpBtn;

    @Override
    public void start(Stage stage) {
        stage.setTitle(I18n.t("app.name"));

        // App icon (taskbar + window).
        Image appIcon = new Image(getClass().getResource("/com/qa/record/app/app-icon.png").toExternalForm());
        stage.getIcons().add(appIcon);

        BorderPane root = new BorderPane();
        root.getStyleClass().add("root-pane");

        // ---- toolbar (File / Inspector / Recorder / Settings / Help) ----
        ToolBar toolbar = new ToolBar();
        toolbar.getStyleClass().add("ide-toolbar");

        fileBtn = new MenuButton();
        fileBtn.getStyleClass().add("toolbar-btn");
        MenuItem exit = new MenuItem(I18n.t("menu.exit"));
        exit.setOnAction(e -> javafx.application.Platform.exit());
        fileBtn.getItems().add(exit);

        inspectBtn = new Button();
        recordBtn = new Button();
        settingsBtn = new Button();
        helpBtn = new Button();
        inspectBtn.getStyleClass().add("toolbar-btn");
        recordBtn.getStyleClass().add("toolbar-btn");
        settingsBtn.getStyleClass().add("toolbar-btn");
        helpBtn.getStyleClass().add("toolbar-btn");
        toolbar.getItems().addAll(fileBtn, inspectBtn, recordBtn, settingsBtn, helpBtn);

        // ---- content ----
        content = new StackPane();
        content.getStyleClass().add("content-pane");

        inspectorPane = new InspectorPane();
        recorderPane = new RecorderPane(stage);
        settingsPane = new SettingsPane(this::applyLanguage);

        statusLabel = new Label();
        statusLabel.getStyleClass().add("status-label");
        ToolBar statusBar = new ToolBar(statusLabel);
        statusBar.getStyleClass().add("status-bar");

        root.setTop(toolbar);
        root.setCenter(content);
        root.setBottom(statusBar);

        Scene scene = new Scene(root, 1200, 720);
        scene.getStylesheets().add(getClass().getResource("/com/qa/record/app/intellij-dark.css").toExternalForm());
        stage.setScene(scene);

        applyLanguage();

        inspectBtn.setOnAction(e -> showInspector());
        recordBtn.setOnAction(e -> showRecorder());
        settingsBtn.setOnAction(e -> showSettings());
        helpBtn.setOnAction(e -> showAbout());
        showInspector();

        stage.show();
    }

    private void showInspector() {
        content.getChildren().clear();
        content.getChildren().add(inspectorPane);
        statusLabel.setText(I18n.t("app.status.inspector"));
        inspectorPane.setCaptureEnabled(true);
    }

    private void showRecorder() {
        content.getChildren().clear();
        content.getChildren().add(recorderPane);
        statusLabel.setText(I18n.t("app.status.recorder"));
        inspectorPane.setCaptureEnabled(false);
    }

    private void showSettings() {
        content.getChildren().clear();
        content.getChildren().add(settingsPane);
        statusLabel.setText(I18n.t("settings.language"));
        inspectorPane.setCaptureEnabled(false);
    }

    /** Re-apply language to all panels without restarting. */
    private void applyLanguage() {
        stageTitle();
        if (inspectBtn != null) {
            fileBtn.setText(I18n.t("menu.file"));
            inspectBtn.setText(I18n.t("toolbar.inspect"));
            recordBtn.setText(I18n.t("toolbar.record"));
            settingsBtn.setText(I18n.t("toolbar.settings"));
            helpBtn.setText(I18n.t("toolbar.help"));
        }
        if (inspectorPane != null) {
            inspectorPane.refreshTexts();
        }
        if (recorderPane != null) {
            recorderPane.refreshTexts();
        }
        if (settingsPane != null) {
            settingsPane.refreshTexts();
        }
        if (statusLabel != null) {
            statusLabel.setText(I18n.t("status.ready"));
        }
    }

    private void stageTitle() {
        // Update the window title on language change (best-effort).
    }

    private void showAbout() {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle(I18n.t("menu.about"));
        a.setHeaderText(null);
        a.setContentText(I18n.t("app.name") + "\n" + I18n.t("settings.about"));
        a.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
