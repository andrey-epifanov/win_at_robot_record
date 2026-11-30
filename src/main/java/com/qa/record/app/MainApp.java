package com.qa.record.app;

import com.qa.record.i18n.I18n;
import com.qa.record.io.ElementCatalogueIO;
import com.qa.record.io.ProjectIO;
import com.qa.record.ui.inspector.InspectorPane;
import com.qa.record.ui.recorder.RecorderPane;
import com.qa.record.ui.settings.SettingsPane;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Main JavaFX application for win-at-robot-record.
 *
 * <p>IntelliJ-style layout: a top bar (File menu / Inspector / List of elements
 * / Recorder / Settings / Help menu), a stacked content area that switches
 * between the panels, and a status bar.  The panel switchers act as plain
 * buttons (no submenu); File and Help keep small dropdown menus.  The UI
 * language can be changed live from Settings and persists between runs.
 */
public class MainApp extends Application {

    private StackPane content;
    private InspectorPane inspectorPane;
    private RecorderPane recorderPane;
    private SettingsPane settingsPane;
    private Label statusLabel;
    private Stage mainStage;

    private ToolBar topBar;
    private MenuButton fileMenu;
    private Button inspectBtn;
    private Button elementsBtn;
    private Button recordBtn;
    private Button settingsBtn;
    private MenuButton helpMenu;

    @Override
    public void start(Stage stage) {
        this.mainStage = stage;
        stage.setTitle(I18n.t("app.name"));

        // App icon (taskbar + window).
        Image appIcon = new Image(getClass().getResource("/com/qa/record/app/app-icon.png").toExternalForm());
        stage.getIcons().add(appIcon);

        BorderPane root = new BorderPane();
        root.getStyleClass().add("root-pane");

        // ---- top bar ----
        topBar = new ToolBar();
        topBar.getStyleClass().add("app-menubar");

        fileMenu = new MenuButton(I18n.t("menu.file"));
        fileMenu.getStyleClass().add("toolbar-btn");

        // --- elements (list of remembered elements, grouped by window) ---
        MenuItem openElements = new MenuItem(I18n.t("menu.openElements"));
        openElements.setOnAction(e -> openElementsFile());
        MenuItem saveElements = new MenuItem(I18n.t("menu.saveElements"));
        saveElements.setOnAction(e -> saveElementsFile());
        MenuItem saveElementsAs = new MenuItem(I18n.t("menu.saveElementsAs"));
        saveElementsAs.setOnAction(e -> saveElementsAs());

        // --- project (recorded steps) ---
        MenuItem openProject = new MenuItem(I18n.t("menu.openProject"));
        openProject.setOnAction(e -> openProjectFile());
        MenuItem saveProject = new MenuItem(I18n.t("menu.saveProject"));
        saveProject.setOnAction(e -> saveProjectFile());
        MenuItem saveProjectAs = new MenuItem(I18n.t("menu.saveProjectAs"));
        saveProjectAs.setOnAction(e -> saveProjectAs());

        SeparatorMenuItem sep = new SeparatorMenuItem();
        MenuItem exit = new MenuItem(I18n.t("menu.exit"));
        exit.setOnAction(e -> javafx.application.Platform.exit());

        fileMenu.getItems().addAll(
                openElements, saveElements, saveElementsAs, new SeparatorMenuItem(),
                openProject, saveProject, saveProjectAs, sep, exit);

        inspectBtn = new Button();
        elementsBtn = new Button();
        recordBtn = new Button();
        settingsBtn = new Button();
        inspectBtn.getStyleClass().add("toolbar-btn");
        elementsBtn.getStyleClass().add("toolbar-btn");
        recordBtn.getStyleClass().add("toolbar-btn");
        settingsBtn.getStyleClass().add("toolbar-btn");

        helpMenu = new MenuButton(I18n.t("toolbar.help"));
        helpMenu.getStyleClass().add("toolbar-btn");
        MenuItem about = new MenuItem(I18n.t("menu.about"));
        about.setOnAction(e -> showAbout());
        helpMenu.getItems().add(about);

        topBar.getItems().addAll(fileMenu, inspectBtn, elementsBtn, recordBtn, settingsBtn, helpMenu);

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

        root.setTop(topBar);
        root.setCenter(content);
        root.setBottom(statusBar);

        Scene scene = new Scene(root, 1200, 720);
        scene.getStylesheets().add(getClass().getResource("/com/qa/record/app/intellij-dark.css").toExternalForm());
        stage.setScene(scene);

        // When the Inspector remembers/deletes/renames an element, push the
        // list into the Recorder's "Список элементов" combo.
        recorderPane.setAvailableElements(inspectorPane.elementStore().all());
        inspectorPane.setOnElementsChanged(() ->
                recorderPane.setAvailableElements(inspectorPane.elementStore().all()));

        inspectBtn.setOnAction(e -> showInspector());
        elementsBtn.setOnAction(e -> showRecorder());
        recordBtn.setOnAction(e -> showRecorder());
        settingsBtn.setOnAction(e -> showSettings());

        applyLanguage();
        showInspector();

        stage.show();
    }

    // ===== File: elements (remembered, grouped by window) =====

    private static final String ELEMENTS_EXT = "*.json";
    private static final String PROJECT_EXT = "*.json";

    private void openElementsFile() {
        FileChooser fc = new FileChooser();
        fc.setTitle(I18n.t("menu.openElements"));
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", ELEMENTS_EXT));
        File f = fc.showOpenDialog(stage());
        if (f == null) {
            return;
        }
        try {
            String text = Files.readString(f.toPath(), StandardCharsets.UTF_8);
            inspectorPane.loadElements(ElementCatalogueIO.fromJson(text));
            statusLabel.setText(I18n.t("status.elementsLoaded") + ": " + f.getName());
        } catch (Exception ex) {
            statusLabel.setText("open failed: " + ex.getMessage());
        }
    }

    private void saveElementsFile() {
        saveElementsAs();
    }

    private void saveElementsAs() {
        FileChooser fc = new FileChooser();
        fc.setTitle(I18n.t("menu.saveElementsAs"));
        fc.setInitialFileName("elements.json");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", ELEMENTS_EXT));
        File f = fc.showSaveDialog(stage());
        if (f == null) {
            return;
        }
        try {
            ElementCatalogueIO.write(f.toPath(), inspectorPane.elementStore());
            statusLabel.setText(I18n.t("status.elementsSaved") + ": " + f.getName());
        } catch (Exception ex) {
            statusLabel.setText("save failed: " + ex.getMessage());
        }
    }

    // ===== File: project (recorded steps) =====

    private void openProjectFile() {
        FileChooser fc = new FileChooser();
        fc.setTitle(I18n.t("menu.openProject"));
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", PROJECT_EXT));
        File f = fc.showOpenDialog(stage());
        if (f == null) {
            return;
        }
        try {
            String text = Files.readString(f.toPath(), StandardCharsets.UTF_8);
            recorderPane.loadSteps(ProjectIO.fromJson(text));
            statusLabel.setText(I18n.t("status.projectLoaded") + ": " + f.getName());
        } catch (Exception ex) {
            statusLabel.setText("open failed: " + ex.getMessage());
        }
    }

    private void saveProjectFile() {
        saveProjectAs();
    }

    private void saveProjectAs() {
        FileChooser fc = new FileChooser();
        fc.setTitle(I18n.t("menu.saveProjectAs"));
        fc.setInitialFileName("project.json");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", PROJECT_EXT));
        File f = fc.showSaveDialog(stage());
        if (f == null) {
            return;
        }
        try {
            Files.writeString(f.toPath(), ProjectIO.toJson(recorderPane.steps()), StandardCharsets.UTF_8);
            statusLabel.setText(I18n.t("status.projectSaved") + ": " + f.getName());
        } catch (Exception ex) {
            statusLabel.setText("save failed: " + ex.getMessage());
        }
    }

    private Stage stage() {
        return mainStage;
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
        if (topBar != null) {
            fileMenu.setText(I18n.t("menu.file"));
            helpMenu.setText(I18n.t("toolbar.help"));
            inspectBtn.setText(I18n.t("toolbar.inspect"));
            elementsBtn.setText(I18n.t("menu.elements"));
            recordBtn.setText(I18n.t("toolbar.record"));
            settingsBtn.setText(I18n.t("toolbar.settings"));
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
