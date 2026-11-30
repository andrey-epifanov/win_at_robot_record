package com.qa.record.ui.recorder;

import com.qa.record.i18n.I18n;
import com.qa.record.model.InspectElement;
import com.qa.record.model.RecorderStep;
import com.qa.record.model.StoredElement;
import com.qa.record.model.UIActionType;
import com.qa.record.project.LoadedElement;
import com.qa.record.recorder.ActionRecorder;
import com.qa.record.recorder.CodeGenerator;
import com.qa.record.win.WinInspect;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.Group;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Recorder panel: captures clicks/typing against the target app and presents the
 * recorded sequence as an editable table.  Each row carries the owning window,
 * the element type, the element (image or text — a checkbox defaults to text),
 * the action and an optional user-entered value.  It can replay the sequence
 * (Play) and translate it into Java test code once recording is finished.
 */
public final class RecorderPane extends BorderPane {

    private static final Logger log = LoggerFactory.getLogger(RecorderPane.class);

    private final ActionRecorder recorder;
    private final TableView<StepRow> table = new TableView<>();
    private final ComboBox<String> actionCombo = new ComboBox<>();
    private final TextField typeField = new TextField();
    private final TextField descField = new TextField();
    private final ComboBox<String> projectCombo = new ComboBox<>();
    private final ComboBox<String> memoryCombo = new ComboBox<>();
    private final Button applyMemoryBtn = new Button();
    private final Label status = new Label();
    private final Button recordBtn = new Button();
    private final Button stopBtn = new Button();
    private final Button clearBtn = new Button();
    private final Button playBtn = new Button();
    private final Button generateBtn = new Button();
    private final Button addBtn = new Button();
    private final Button updateBtn = new Button();
    private final Button deleteStepBtn = new Button();
    private final Button openProjectBtn = new Button();
    private final Button applyProjectBtn = new Button();

    private final List<LoadedElement> projectElements = new ArrayList<>();
    private final List<StoredElement> memoryElements = new ArrayList<>();
    private InspectElement currentTarget;
    private final Stage owner;

    private final ObservableList<StepRow> rows = FXCollections.observableArrayList();

    public RecorderPane(Stage owner) {
        this.owner = owner;
        this.recorder = new ActionRecorder(this::onStepsChanged);
        build();
        refreshTexts();
        recorder.start();
    }

    // ===== table row =======================================================

    /** Mutable row shown in the steps table; writes edits back to the step. */
    private static final class StepRow {
        final StringProperty window;
        final StringProperty elementType;
        final StringProperty elementRef;
        final BooleanProperty useText;
        final StringProperty action;
        final StringProperty value;
        private RecorderStep step;

        StepRow(RecorderStep s) {
            this.step = s;
            InspectElement t = s.target();
            String win = "—";
            String type = "—";
            String ref = "—";
            if (t != null) {
                win = safe(WinInspect.windowTitle(t), windowFallback(t));
                type = t.source() == InspectElement.Source.HWND
                        ? WinInspect.controlType(t.className()) : "OCR/image";
                ref = t.source() == InspectElement.Source.HWND
                        ? (t.text() == null || t.text().isBlank() ? t.className() : t.text())
                        : (t.text() == null || t.text().isBlank() ? t.className() : t.text());
            }
            if (s.type() == UIActionType.LAUNCH) {
                win = "launch";
                type = "";
                ref = splitLaunch(s.value());
            } else if (s.type() == UIActionType.CLOSE) {
                win = "close";
                type = "";
                ref = "";
            }
            this.window = new SimpleStringProperty(win);
            this.elementType = new SimpleStringProperty(type);
            this.elementRef = new SimpleStringProperty(ref);
            this.useText = new SimpleBooleanProperty(true);   // default: text
            this.action = new SimpleStringProperty(actionText(s));
            this.value = new SimpleStringProperty(s.value() == null ? "" : s.value());
        }

        RecorderStep step() {
            return step;
        }

        void rebind(RecorderStep s) {
            this.step = s;
        }

        InspectElement target() {
            return step.target();
        }

        boolean isLaunch() {
            return step.type() == UIActionType.LAUNCH;
        }

        boolean isClose() {
            return step.type() == UIActionType.CLOSE;
        }

        private static String windowFallback(InspectElement t) {
            return t.source() == InspectElement.Source.HWND ? "window 0x" + Long.toHexString(t.hwnd()) : "window";
        }

        private static String safe(String v, String fb) {
            return v == null || v.isBlank() ? fb : v;
        }

        private static String actionText(RecorderStep s) {
            if (s.type() == UIActionType.LAUNCH) {
                return "launch";
            }
            if (s.type() == UIActionType.CLOSE) {
                return "close";
            }
            if (s.type() == UIActionType.CHECK_TEXT || s.type() == UIActionType.CHECK_SCREENSHOT) {
                return "check " + s.type().code();
            }
            return s.type().code();
        }
    }

    private static String splitLaunch(String value) {
        if (value == null) {
            return "";
        }
        int i = value.indexOf('|');
        return i < 0 ? value : value.substring(0, i);
    }

    private void build() {
        setPadding(new Insets(8));
        setStyle("-fx-background-color: #ffffff;");

        // ---- left: editable steps table ----
        VBox left = new VBox(6);
        left.getChildren().add(sectionLabel("recorder.steps"));
        buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);
        left.getChildren().add(table);

        HBox recActions = new HBox(8);
        recordBtn.getStyleClass().add("toolbar-btn");
        stopBtn.getStyleClass().add("toolbar-btn");
        clearBtn.getStyleClass().add("toolbar-btn");
        playBtn.getStyleClass().add("toolbar-btn");
        recordBtn.setGraphic(recordIcon());
        stopBtn.setGraphic(stopIcon());
        clearBtn.setGraphic(clearIcon());
        playBtn.setGraphic(playIcon());
        recordBtn.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        stopBtn.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        clearBtn.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        playBtn.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        recActions.getChildren().addAll(recordBtn, stopBtn, clearBtn, playBtn);
        left.getChildren().add(recActions);

        // ---- right: element project + remembered elements + manual step editor + generate ----
        VBox right = new VBox(6);
        right.getChildren().add(sectionLabel("recorder.project"));
        HBox projBtn = new HBox(8);
        openProjectBtn.getStyleClass().add("toolbar-btn");
        projectCombo.setPrefWidth(360);
        projBtn.getChildren().addAll(openProjectBtn, projectCombo, applyProjectBtn);
        right.getChildren().add(projBtn);

        right.getChildren().add(sectionLabel("recorder.memoryElements"));
        HBox memRow = new HBox(8);
        applyMemoryBtn.getStyleClass().add("toolbar-btn");
        memoryCombo.setPrefWidth(360);
        memRow.getChildren().addAll(memoryCombo, applyMemoryBtn);
        right.getChildren().add(memRow);

        HBox row = new HBox(6);
        actionCombo.getItems().addAll("click", "type", "wait", "checkText", "checkScreenshot", "launch", "close");
        actionCombo.setValue("click");
        typeField.setPromptText("user value");
        descField.setPromptText("description");
        row.getChildren().addAll(actionCombo, typeField, descField, addBtn);
        right.getChildren().add(row);

        HBox editRow = new HBox(8);
        updateBtn.getStyleClass().add("toolbar-btn");
        deleteStepBtn.getStyleClass().add("toolbar-btn");
        editRow.getChildren().addAll(updateBtn, deleteStepBtn);
        right.getChildren().add(editRow);

        HBox genRow = new HBox(8);
        generateBtn.getStyleClass().add("toolbar-btn");
        genRow.getChildren().add(generateBtn);
        right.getChildren().add(genRow);

        HBox bottom = new HBox(status);
        status.getStyleClass().add("status-label");
        setCenter(new SplitPane(left, right));
        setBottom(bottom);

        // ---- actions ----
        recordBtn.setOnAction(e -> record());
        stopBtn.setOnAction(e -> stop());
        clearBtn.setOnAction(e -> clear());
        playBtn.setOnAction(e -> play());
        generateBtn.setOnAction(e -> generateCode());
        addBtn.setOnAction(e -> addManualStep());
        updateBtn.setOnAction(e -> updateSelectedStep());
        deleteStepBtn.setOnAction(e -> deleteSelectedStep());
        openProjectBtn.setOnAction(e -> openProject());
        applyProjectBtn.setOnAction(e -> applyProjectElement());
        applyMemoryBtn.setOnAction(e -> applyMemoryElement());
    }

    private void buildTable() {
        TableColumn<StepRow, String> winCol = new TableColumn<>(I18n.t("recorder.window"));
        winCol.setCellValueFactory(c -> c.getValue().window);
        winCol.setPrefWidth(140);

        TableColumn<StepRow, String> typeCol = new TableColumn<>(I18n.t("recorder.elementType"));
        typeCol.setCellValueFactory(c -> c.getValue().elementType);
        typeCol.setPrefWidth(110);

        TableColumn<StepRow, String> elCol = new TableColumn<>(I18n.t("recorder.element"));
        elCol.setCellValueFactory(c -> c.getValue().useText.get()
                ? c.getValue().elementRef : new SimpleStringProperty("image"));
        elCol.setCellFactory(col -> new TableCell<>() {
            private final CheckBox check = new CheckBox();

            {
                check.setSelected(true);
                check.selectedProperty().addListener((o, a, b) -> {
                    StepRow r = getTableView().getItems().get(getIndex());
                    if (r != null) {
                        r.useText.set(b);
                        setText(b ? r.elementRef.get() : "image");
                    }
                });
                check.setOnAction(e -> {
                    StepRow r = getTableView().getItems().get(getIndex());
                    if (r != null) {
                        setText(r.useText.get() ? r.elementRef.get() : "image");
                    }
                });
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                StepRow r = getIndex() >= 0 && getIndex() < getTableView().getItems().size()
                        ? getTableView().getItems().get(getIndex()) : null;
                if (empty || r == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    check.setSelected(r.useText.get());
                    setGraphic(check);
                    setText(r.useText.get() ? r.elementRef.get() : "image");
                }
            }
        });
        elCol.setPrefWidth(320);

        TableColumn<StepRow, String> actCol = new TableColumn<>(I18n.t("recorder.action"));
        actCol.setCellValueFactory(c -> c.getValue().action);
        actCol.setPrefWidth(90);

        TableColumn<StepRow, String> valCol = new TableColumn<>(I18n.t("recorder.userValue"));
        valCol.setCellValueFactory(c -> c.getValue().value);
        valCol.setPrefWidth(160);
        valCol.setCellFactory(TextFieldTableCell.forTableColumn());
        valCol.setOnEditCommit(e -> {
            StepRow r = e.getRowValue();
            String text = e.getNewValue() == null ? "" : e.getNewValue();
            r.value.set(text);
            updateValue(r, text);
        });

        table.getColumns().setAll(List.of(winCol, typeCol, elCol, actCol, valCol));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setEditable(true);
        table.setItems(rows);

        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            if (b != null) {
                currentTarget = b.target();
                loadStep(b.step());
            }
        });
    }

    private void updateValue(StepRow r, String text) {
        RecorderStep cur = r.step();
        if (cur == null) {
            return;
        }
        RecorderStep updated = cur.withValue(text);
        recorder.updateStep(cur, updated);
        r.rebind(updated);
    }

    // ===== recording lifecycle ============================================

    private void onStepsChanged(List<RecorderStep> list) {
        Platform.runLater(() -> {
            rows.clear();
            for (RecorderStep s : list) {
                rows.add(new StepRow(s));
            }
        });
    }

    private void record() {
        recorder.setEnabled(true);
        log.info("Запись начата (recorder enabled)");
        status.setText(I18n.t("app.status.recorder"));
    }

    private void stop() {
        recorder.setEnabled(false);
        log.info("Запись остановлена");
        status.setText(I18n.t("status.ready"));
    }

    private void clear() {
        recorder.clear();
        log.debug("Шаги очищены");
    }

    // ===== play (replay recorded steps) ====================================

    private void play() {
        List<RecorderStep> steps = recorder.steps();
        if (steps.isEmpty()) {
            status.setText(I18n.t("recorder.steps.empty"));
            return;
        }
        Thread t = new Thread(() -> {
            for (RecorderStep s : steps) {
                Platform.runLater(() -> status.setText("play: " + s.description()));
                try {
                    runStep(s);
                } catch (Exception ex) {
                    log.warn("Плей шага не удался: {}", s.description(), ex);
                    Platform.runLater(() -> status.setText("play failed: " + ex.getMessage()));
                    return;
                }
            }
            Platform.runLater(() -> status.setText(I18n.t("status.ready")));
        }, "replay-thread");
        t.setDaemon(true);
        t.start();
    }

    private void runStep(RecorderStep s) {
        com.qa.winat.robot.ScreenDriver driver = new com.qa.winat.robot.ScreenDriver();
        switch (s.type()) {
            case CLICK -> {
                InspectElement t = s.target();
                if (t != null && t.rect().valid()) {
                    driver.clickAt(t.rect().x() + t.rect().width() / 2,
                            t.rect().y() + t.rect().height() / 2);
                } else {
                    status.setText("click: no rect");
                }
            }
            case TYPE -> driver.type(s.value() == null ? "" : s.value());
            case WAIT -> sleepMs(1000);
            case CHECK_TEXT, CHECK_SCREENSHOT -> { /* assertion steps are not replayed as actions */ }
            case LAUNCH, CLOSE -> { /* app launch/terminate handled externally */ }
            default -> { }
        }
        sleepMs(300);
    }

    private static void sleepMs(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ===== generate code ==================================================

    private void generateCode() {
        List<RecorderStep> steps = recorder.steps();
        if (steps.isEmpty()) {
            status.setText(I18n.t("recorder.steps.empty"));
            return;
        }
        String code = CodeGenerator.generate("GeneratedTest", "com.example", steps, false);
        TextArea area = new TextArea(code);
        area.setEditable(false);
        area.setStyle("-fx-font-monospace; -fx-control-inner-background: #ffffff; -fx-text-fill: #202020;");
        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle(I18n.t("recorder.generating"));
        dlg.getDialogPane().setContent(area);
        dlg.getDialogPane().setPrefSize(760, 480);
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dlg.show();
    }

    // ===== manual step editing ============================================

    private void addManualStep() {
        UIActionType type = UIActionType.fromCode(actionCombo.getValue());
        String value = typeField.getText() == null ? "" : typeField.getText();
        String desc = descField.getText() == null ? "" : descField.getText();
        RecorderStep step = new RecorderStep(type, desc.isEmpty() ? type.code() : desc,
                currentTarget, value, true, false, value);
        recorder.addStep(step);
        log.info("Добавлен шаг: {} / target={}", step.description(),
                currentTarget == null ? "-" : currentTarget.summary());
    }

    private RecorderStep selectedStep() {
        TableView.TableViewSelectionModel<StepRow> sel = table.getSelectionModel();
        if (sel.getSelectedItem() == null) {
            return null;
        }
        return sel.getSelectedItem().step();
    }

    private void loadStep(RecorderStep s) {
        actionCombo.setValue(s.type().code());
        typeField.setText(s.value() == null ? "" : s.value());
        descField.setText(s.description() == null ? "" : s.description());
        currentTarget = s.target();
    }

    private void updateSelectedStep() {
        RecorderStep sel = selectedStep();
        if (sel == null) {
            return;
        }
        UIActionType type = UIActionType.fromCode(actionCombo.getValue());
        String value = typeField.getText() == null ? "" : typeField.getText();
        String desc = descField.getText() == null ? "" : descField.getText();
        RecorderStep updated = new RecorderStep(type, desc.isEmpty() ? type.code() : desc,
                currentTarget, value, true, false, value);
        recorder.updateStep(sel, updated);
        log.debug("Шаг обновлён: {}", updated.description());
    }

    private void deleteSelectedStep() {
        RecorderStep sel = selectedStep();
        if (sel == null) {
            return;
        }
        recorder.removeStep(sel);
        log.debug("Шаг удалён: {}", sel.description());
    }

    // ===== project elements ===============================================

    private void applyProjectElement() {
        int idx = projectCombo.getSelectionModel().getSelectedIndex();
        if (idx < 0 || idx >= projectElements.size()) {
            return;
        }
        LoadedElement le = projectElements.get(idx);
        InspectElement el = new InspectElement(InspectElement.Source.HWND, 0, 0,
                le.name(), le.locator(), le.locator(), null, true, true, List.of());
        currentTarget = el;
        status.setText(I18n.t("recorder.apply") + ": " + le.name());
        log.info("Применён элемент проекта: {}", le.name());
    }

    private void applyMemoryElement() {
        int idx = memoryCombo.getSelectionModel().getSelectedIndex();
        if (idx < 0 || idx >= memoryElements.size()) {
            return;
        }
        StoredElement se = memoryElements.get(idx);
        currentTarget = se.element();
        status.setText(I18n.t("recorder.apply") + ": " + se.nameOrDefault());
        log.info("Применён запомненный элемент: {}", se.nameOrDefault());
    }

    /** Push the remembered elements into the recorder combo (from the inspector store). */
    public void setAvailableElements(List<StoredElement> elements) {
        memoryElements.clear();
        memoryElements.addAll(elements);
        memoryCombo.getItems().clear();
        for (StoredElement se : memoryElements) {
            memoryCombo.getItems().add(se.nameOrDefault());
        }
    }

    public void refreshAvailableElements() {
        // kept as a hook when showing the recorder; the list is refreshed on changes
    }

    /** Set the recorder's current element, exposed for the "Список элементов" menu. */
    public void selectElement(InspectElement el) {
        this.currentTarget = el;
    }

    private void openProject() {
        FileChooser fc = new FileChooser();
        fc.setTitle(I18n.t("recorder.openProject"));
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Maven project", "pom.xml"));
        File f = fc.showOpenDialog(owner);
        if (f == null) {
            return;
        }
        try {
            List<LoadedElement> els = com.qa.record.project.ProjectLoader.loadProject(f.toPath().getParent());
            projectElements.clear();
            projectElements.addAll(els);
            projectCombo.getItems().clear();
            for (LoadedElement el : els) {
                projectCombo.getItems().add(el.toString());
            }
            status.setText("elements: " + els.size());
        } catch (Exception ex) {
            status.setText("open failed: " + ex.getMessage());
        }
    }

    // ===== i18n ============================================================

    public void refreshTexts() {
        recordBtn.setText(I18n.t("recorder.record"));
        recordBtn.setTooltip(new Tooltip(I18n.t("recorder.record")));
        stopBtn.setText(I18n.t("recorder.stop"));
        stopBtn.setTooltip(new Tooltip(I18n.t("recorder.stop")));
        clearBtn.setText(I18n.t("recorder.clear"));
        clearBtn.setTooltip(new Tooltip(I18n.t("recorder.clear")));
        playBtn.setText(I18n.t("recorder.play"));
        playBtn.setTooltip(new Tooltip(I18n.t("recorder.play")));
        generateBtn.setText(I18n.t("recorder.generate"));
        addBtn.setText(I18n.t("recorder.add"));
        updateBtn.setText(I18n.t("recorder.update"));
        deleteStepBtn.setText(I18n.t("recorder.delete"));
        openProjectBtn.setText(I18n.t("recorder.openProject"));
        applyProjectBtn.setText(I18n.t("recorder.applyElement"));
        applyMemoryBtn.setText(I18n.t("recorder.applyElement"));
    }

    public void setCurrentElement(InspectElement el) {
        this.currentTarget = el;
    }

    /** The current recorded steps (for save). */
    public List<RecorderStep> steps() {
        return recorder.steps();
    }

    /** Replace the recorded steps (for open). */
    public void loadSteps(List<RecorderStep> steps) {
        recorder.setSteps(steps);
    }

    /** Section-title label with a right padding so it doesn't touch the edge. */
    private Label sectionLabel(String key) {
        Label l = new Label(I18n.t(key));
        l.getStyleClass().add("section-header");
        l.setStyle("-fx-padding: 0 15 0 0;");
        return l;
    }

    // ---- player-style icons (stage of a filled circle / square / triangle) ----

    private static Node recordIcon() {
        Circle c = new Circle(7, Color.web("#d9534f"));
        return new Group(c);
    }

    private static Node stopIcon() {
        Rectangle r = new Rectangle(12, 12, Color.web("#303030"));
        r.setArcWidth(2);
        r.setArcHeight(2);
        return new Group(r);
    }

    private static Node clearIcon() {
        // a cross (x) symbol
        Line a = new Line(3, 3, 13, 13);
        Line b = new Line(13, 3, 3, 13);
        a.setStroke(Color.web("#303030"));
        a.setStrokeWidth(2);
        b.setStroke(Color.web("#303030"));
        b.setStrokeWidth(2);
        return new Group(a, b);
    }

    private static Node playIcon() {
        Polygon p = new Polygon();
        p.getPoints().addAll(4.0, 2.0, 4.0, 14.0, 14.0, 8.0);
        p.setFill(Color.web("#3574f0"));
        return new Group(p);
    }
}