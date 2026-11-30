package com.qa.record.ui.inspector;

import com.qa.record.i18n.I18n;
import com.qa.record.inspector.ElementNamer;
import com.qa.record.inspector.ElementStore;
import com.qa.record.inspector.OcrElementDetector;
import com.qa.record.model.InspectElement;
import com.qa.record.model.Rect;
import com.qa.record.model.StoredElement;
import com.qa.record.win.PinkOverlay;
import com.qa.record.win.ScreenCapture;
import com.qa.record.win.WinInspect;
import com.sun.jna.Pointer;
import javafx.animation.AnimationTimer;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.io.File;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Inspect-style panel (mirrors the Windows Inspect UIA/MSAA tool): a title bar
 * with the current element HWND, a toolbar (follow cursor / refresh / action
 * buttons), a full expandable element tree rooted at the owning top-level
 * window, and a data view of element properties. The cursor-hovered element is
 * highlighted with the pink overlay and selected in the tree; properties,
 * preview and the saved-elements list follow the selection.
 */
public final class InspectorPane extends BorderPane {

    private final PinkOverlay overlay = new PinkOverlay();
    private final ElementStore store = new ElementStore();
    private Runnable onElementsChanged;   // notified when the remembered list changes

    private final Label status = new Label();
    private final TreeView<InspectElement> tree = new TreeView<>();
    private final ListView<String> props = new ListView<>();
    private final ImageView preview = new ImageView();
    private final ListView<StoredElement> savedList = new ListView<>();

    private final ToggleButton followBtn = new ToggleButton();
    private final ToggleButton inspectBtn = new ToggleButton();
    private final ToggleButton frameBtn = new ToggleButton();
    private final ToggleButton cropBtn = new ToggleButton();
    private final Button applyCropBtn = new Button();
    private final Button resetCropBtn = new Button();
    private final Button refreshBtn = new Button();
    private final Button rememberBtn = new Button();
    private final Button ocrBtn = new Button();
    private final Button saveShotBtn = new Button();
    private final Button deleteSavedBtn = new Button();
    private final Button renameSavedBtn = new Button();

    private final Pane previewLayer = new Pane();
    private final javafx.scene.shape.Rectangle cropSel = new javafx.scene.shape.Rectangle();

    private final Map<Long, TreeItem<InspectElement>> hwndToItem = new HashMap<>();

    private AnimationTimer timer;
    private List<InspectElement> ocrCandidates = List.of();
    private int ocrIndex = -1;
    private boolean captureEnabled = true;
    private boolean follow = true;
    private boolean frozen = false;      // latch: stop live-updating the tree/preview
    private boolean wasMouseDown = false; // previous left-button state (for press lock)
    private static final long OWN_PID = ProcessHandle.current().pid();
    private boolean inspectActive = false;  // win-element inspection mode (armed by button)
    private boolean frameHighlight = true;  // pink frame over the element while inspecting
    private java.awt.image.BufferedImage previewSource;  // full element capture
    private Rect previewCrop;                            // crop within previewSource (null = full)
    private Rect pendingCrop;                            // in-progress drag selection
    private double dragX, dragY;
    private long treeRootHwnd = 0;

    public InspectorPane() {
        setFocusTraversable(true);
        build();
        startTimer();
    }

    private void build() {
        setPadding(new Insets(6));
        setStyle("-fx-background-color: #ffffff;");

        // ---- header toolbar (inspect / follow / frame / refresh / remember / shot / ocr) ----
        HBox toolbar = new HBox(8);
        toolbar.getStyleClass().add("ide-toolbar");
        inspectBtn.getStyleClass().add("toolbar-btn");
        followBtn.getStyleClass().add("toolbar-btn");
        frameBtn.getStyleClass().add("toolbar-btn");
        refreshBtn.getStyleClass().add("toolbar-btn");
        rememberBtn.getStyleClass().add("toolbar-btn");
        saveShotBtn.getStyleClass().add("toolbar-btn");
        ocrBtn.getStyleClass().add("toolbar-btn");
        toolbar.getChildren().addAll(inspectBtn, followBtn, frameBtn, refreshBtn,
                rememberBtn, saveShotBtn, ocrBtn);
        inspectBtn.setGraphic(mouseCursorIcon());
        inspectBtn.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        inspectBtn.setTooltip(new Tooltip(I18n.t("inspector.inspect")));
        // Start released: the first press arms scanning (button turns pressed),
        // the next press stops it (Windows Inspect "point at element" behaviour).
        inspectBtn.setSelected(false);
        inspectActive = false;
        followBtn.setSelected(true);
        frameBtn.setSelected(true);
        frameBtn.setTooltip(new Tooltip(I18n.t("inspector.frame")));
        inspectBtn.setId("inspector.inspectBtn");

        VBox top = new VBox(0);
        top.getChildren().add(toolbar);

        // ---- left: element tree ----
        VBox left = new VBox(6);
        left.getChildren().add(header("inspector.tree"));
        tree.setPrefWidth(380);
        tree.setCellFactory(t -> new InspectTreeCell());
        VBox.setVgrow(tree, Priority.ALWAYS);
        left.getChildren().add(tree);

        // ---- right: data view + preview + saved ----
        VBox right = new VBox(6);
        right.getChildren().add(header("inspector.properties"));
        props.setPrefHeight(260);
        VBox.setVgrow(props, Priority.ALWAYS);
        right.getChildren().add(props);

        right.getChildren().add(header("Preview"));
        preview.setFitWidth(430);
        preview.setPreserveRatio(true);
        preview.setStyle("-fx-border-color: #d0d0d0; -fx-border-width: 1;");
        previewLayer.getStyleClass().add("crop-pane");
        previewLayer.getChildren().add(preview);
        cropSel.getStyleClass().add("crop-selection");
        cropSel.setVisible(false);
        cropSel.setManaged(false);
        cropSel.setMouseTransparent(true);
        previewLayer.getChildren().add(cropSel);
        cropSel.setManaged(false);
        installCropHandlers();
        HBox cropActions = new HBox(8);
        cropBtn.getStyleClass().add("toolbar-btn");
        applyCropBtn.getStyleClass().add("toolbar-btn");
        resetCropBtn.getStyleClass().add("toolbar-btn");
        cropActions.getChildren().addAll(cropBtn, applyCropBtn, resetCropBtn);
        applyCropBtn.setDisable(true);
        right.getChildren().addAll(previewLayer, cropActions);

        right.getChildren().add(header("inspector.saved"));
        savedList.setPrefHeight(140);
        right.getChildren().add(savedList);
        HBox savedActions = new HBox(8);
        deleteSavedBtn.getStyleClass().add("toolbar-btn");
        renameSavedBtn.getStyleClass().add("toolbar-btn");
        savedActions.getChildren().addAll(deleteSavedBtn, renameSavedBtn);
        right.getChildren().add(savedActions);
        refreshSavedList();

        // ---- status ----
        HBox bottom = new HBox(6);
        bottom.getChildren().add(status);
        status.getStyleClass().add("status-label");

        SplitPane split = new SplitPane(left, right);
        split.setDividerPositions(0.45);
        setTop(top);
        setCenter(split);
        setBottom(bottom);

        refreshTexts();
        status.setText(I18n.t("inspector.idle"));

        followBtn.setOnAction(e -> {
            follow = followBtn.isSelected();
            if (follow) {
                frozen = false;   // resuming tracking unfreezes the latch
            }
        });
        inspectBtn.setOnAction(e -> setInspectActive(inspectBtn.isSelected()));
        frameBtn.setOnAction(e -> {
            frameHighlight = frameBtn.isSelected();
            if (!frameHighlight) {
                overlay.hide();
            }
        });
        refreshBtn.setOnAction(e -> rebuildTree());
        rememberBtn.setOnAction(e -> rememberSelection());
        saveShotBtn.setOnAction(e -> screenshotSelection());
        ocrBtn.setOnAction(e -> toggleOcr());
        deleteSavedBtn.setOnAction(e -> deleteSaved());
        renameSavedBtn.setOnAction(e -> renameSaved());
        cropBtn.setOnAction(e -> setCropMode(cropBtn.isSelected()));
        applyCropBtn.setOnAction(e -> applyCrop());
        resetCropBtn.setOnAction(e -> {
            previewCrop = null;
            pendingCrop = null;
            cropSel.setVisible(false);
            applyCropBtn.setDisable(true);
            renderPreview();
        });

        tree.getSelectionModel().selectedItemProperty().addListener((obs, old, item) -> {
            if (item != null) {
                showElement(item.getValue(), false);
            }
        });

        setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.RIGHT || e.getCode() == KeyCode.DOWN) {
                cycleOcr(1);
            } else if (e.getCode() == KeyCode.LEFT || e.getCode() == KeyCode.UP) {
                cycleOcr(-1);
            } else if (isRememberKey(e.getCode())) {
                rememberSelection();
                e.consume();
            }
        });
    }

    /** True if the pressed key matches the configured "remember element" shortcut. */
    private static boolean isRememberKey(KeyCode code) {
        String key = com.qa.record.inspector.ShortcutSettings.rememberKey();
        return code != null && code.name().equalsIgnoreCase(key.trim());
    }

    private void startTimer() {
        timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (!captureEnabled || !inspectActive || frozen) {
                    return;
                }
                if (follow) {
                    pollHover();
                } else {
                    pollPressLock();
                }
            }
        };
        timer.start();
    }

    /**
     * Arm/disarm the win-element inspection mode.  When armed, hovering over a
     * Windows control populates the tree (left pane) and the data view (right
     * pane); when disarmed, live capture stops and the overlay hides.
     */
    private void setInspectActive(boolean active) {
        inspectActive = active;
        inspectBtn.setSelected(active);
        frozen = false;
        wasMouseDown = false;
        if (!active) {
            overlay.hide();
            status.setText(I18n.t("inspector.idle"));
        } else {
            status.setText(I18n.t("inspector.active"));
            requestFocus();
        }
    }

    /**
     * A mouse-cursor (arrow pointer) glyph for the inspect button, matching the
     * Windows Inspect "point at an element" cursor style.
     */
    private static Group mouseCursorIcon() {
        javafx.scene.shape.Path p = new javafx.scene.shape.Path();
        p.setFill(Color.web("#9cdcfe"));
        p.getElements().add(new javafx.scene.shape.MoveTo(0, 0));
        p.getElements().add(new javafx.scene.shape.LineTo(0, 12));
        p.getElements().add(new javafx.scene.shape.LineTo(3.2, 8.8));
        p.getElements().add(new javafx.scene.shape.LineTo(5.6, 14));
        p.getElements().add(new javafx.scene.shape.LineTo(7.6, 13));
        p.getElements().add(new javafx.scene.shape.LineTo(5.2, 8.2));
        p.getElements().add(new javafx.scene.shape.LineTo(9, 8));
        p.getElements().add(new javafx.scene.shape.ClosePath());
        Group g = new Group(p);
        g.setPickOnBounds(false);
        return g;
    }

    /** Live tracking: Follow ON. The tree follows the cursor every frame. */
    private void pollHover() {
        captureHover();
    }

    /**
     * Follow OFF: wait for the user to press the left mouse button while the
     * cursor is over a foreign element, then lock on it and stop tracking.
     */
    private void pollPressLock() {
        boolean down = (com.qa.record.win.WinApi.INSTANCE.GetAsyncKeyState(0x01) & 0x8000) != 0;
        boolean edge = down && !wasMouseDown;
        wasMouseDown = down;
        if (!edge) {
            return;
        }
        if (captureHover() != null) {
            frozen = true;
        }
    }

    /** Resolve the element under the cursor; null if none/own window. */
    private InspectElement captureHover() {
        com.sun.jna.platform.win32.WinDef.POINT pt = new com.sun.jna.platform.win32.WinDef.POINT();
        if (!com.qa.record.win.WinApi.INSTANCE.GetCursorPos(pt)) {
            return null;
        }
        InspectElement el = WinInspect.hitTest(pt.x, pt.y);
        if (el == null || el.pid() == OWN_PID) {
            return null;
        }
        showElement(el, true);
        return el;
    }

    private void showElement(InspectElement el, boolean fromHover) {
        if (el == null) {
            overlay.hide();
            status.setText(I18n.t("inspector.noelement"));
            return;
        }
        long rootHw = rootHwnd(el);
        if (tree.getRoot() == null || rootHw != treeRootHwnd) {
            populateTree(rootHw);
            treeRootHwnd = rootHw;
        }
        updateData(el, fromHover);
    }

    private void populateTree(long rootHw) {
        if (rootHw == 0) {
            tree.setRoot(null);
            hwndToItem.clear();
            return;
        }
        InspectElement rootTree = WinInspect.buildTree(new Pointer(rootHw));
        if (rootTree == null) {
            tree.setRoot(null);
            hwndToItem.clear();
            return;
        }
        hwndToItem.clear();
        TreeItem<InspectElement> root = toItem(rootTree);
        root.setExpanded(true);
        expandChildren(root, 1);
        tree.setRoot(root);
    }

    private void expandChildren(TreeItem<InspectElement> parent, int depth) {
        if (depth > 4) {
            return;
        }
        for (InspectElement c : parent.getValue().children()) {
            TreeItem<InspectElement> item = toItem(c);
            parent.getChildren().add(item);
            expandChildren(item, depth + 1);
        }
    }

    private TreeItem<InspectElement> toItem(InspectElement e) {
        TreeItem<InspectElement> item = new TreeItem<>(e);
        if (e.hwnd() != 0) {
            hwndToItem.put(e.hwnd(), item);
        }
        return item;
    }

    private void rebuildTree() {
        if (treeRootHwnd == 0) {
            return;
        }
        populateTree(treeRootHwnd);
    }

    private void updateData(InspectElement el, boolean fromHover) {
        // Pink frame over the real element ("скриншот по рамке" option).
        if (el != null && el.rect().valid() && frameHighlight) {
            overlay.move(el.rect());
        } else {
            overlay.hide();
        }

        String hw = el.hwnd() == 0 ? "" : "0x" + Long.toHexString(el.hwnd());

        if (el.hwnd() != 0) {
            TreeItem<InspectElement> item = hwndToItem.get(el.hwnd());
            if (item != null) {
                expandPath(item);
                tree.getSelectionModel().select(item);
            }
        }

        props.getItems().clear();
        props.getItems().add(I18n.t("inspector.runtimeId") + ": " + runtimeId(el));
        props.getItems().add(I18n.t("inspector.boundingRect") + ": " + el.rect());
        props.getItems().add(I18n.t("inspector.processId") + ": " + el.pid());
        props.getItems().add(I18n.t("inspector.controlType") + ": " + controlType(el));
        props.getItems().add(I18n.t("inspector.localizedType") + ": " + controlType(el));
        props.getItems().add(I18n.t("inspector.name") + ": " + el.text());
        props.getItems().add(I18n.t("inspector.className") + ": " + el.className());
        props.getItems().add(I18n.t("inspector.hwnd") + ": " + hw);
        props.getItems().add(I18n.t("inspector.accessKey") + ": " + (el.hwnd() == 0 ? "" : ""));
        props.getItems().add(I18n.t("inspector.focusable") + ": " + (el.hwnd() == 0 ? "false" : "true"));
        props.getItems().add(I18n.t("inspector.enabled") + ": " + el.enabled());
        props.getItems().add(I18n.t("inspector.offscreen") + ": " + !el.visible());
        props.getItems().add("source: " + (el.source() == InspectElement.Source.HWND ? "HWND" : "OCR/image"));

        status.setText(el.summary() + "  " + el.rect());

        try {
            if (el.rect().valid()) {
                previewSource = ScreenCapture.captureRect(el.rect());
                // Reset a previous crop when a different element is inspected.
                if (fromHover) {
                    previewCrop = null;
                    pendingCrop = null;
                    cropSel.setVisible(false);
                    applyCropBtn.setDisable(true);
                }
                renderPreview();
            } else {
                previewSource = null;
                preview.setImage(null);
            }
        } catch (Exception ex) {
            previewSource = null;
            preview.setImage(null);
        }
    }

    /** Render {@link #previewSource} honouring the current {@link #previewCrop}. */
    private void renderPreview() {
        if (previewSource == null) {
            preview.setImage(null);
            return;
        }
        java.awt.image.BufferedImage img = previewSource;
        if (previewCrop != null && previewCrop.valid()) {
            int x = Math.max(0, Math.min(previewCrop.x(), img.getWidth() - 1));
            int y = Math.max(0, Math.min(previewCrop.y(), img.getHeight() - 1));
            int w = Math.min(previewCrop.width(), img.getWidth() - x);
            int h = Math.min(previewCrop.height(), img.getHeight() - y);
            if (w > 0 && h > 0) {
                img = img.getSubimage(x, y, w, h);
            }
        }
        preview.setImage(toFxImage(img));
        syncPreviewLayerSize();
    }

    private void syncPreviewLayerSize() {
        Image im = preview.getImage();
        if (im == null) {
            previewLayer.setMinSize(0, 0);
            return;
        }
        double w = Math.min(430, im.getWidth());
        double h = im.getHeight() * (w / im.getWidth());
        previewLayer.setMinSize(w, h);
        previewLayer.setPrefSize(w, h);
        preview.setFitWidth(w);
        preview.setFitHeight(h);
    }

    // ---- crop editor ------------------------------------------------------

    private void setCropMode(boolean on) {
        if (on) {
            overlay.hide(); // don't fight the frame while dragging a crop
        }
        if (!on) {
            pendingCrop = null;
            cropSel.setVisible(false);
        }
    }

    private void installCropHandlers() {
        previewLayer.addEventHandler(MouseEvent.MOUSE_PRESSED, e -> {
            if (!cropBtn.isSelected()) {
                return;
            }
            dragX = e.getX();
            dragY = e.getY();
            pendingCrop = null;
            cropSel.setVisible(false);
        });
        previewLayer.addEventHandler(MouseEvent.MOUSE_DRAGGED, e -> {
            if (!cropBtn.isSelected()) {
                return;
            }
            double x = Math.min(dragX, e.getX());
            double y = Math.min(dragY, e.getY());
            double w = Math.abs(e.getX() - dragX);
            double h = Math.abs(e.getY() - dragY);
            cropSel.setX(x);
            cropSel.setY(y);
            cropSel.setWidth(w);
            cropSel.setHeight(h);
            cropSel.setVisible(w > 1 && h > 1);
        });
        previewLayer.addEventHandler(MouseEvent.MOUSE_RELEASED, e -> {
            if (!cropBtn.isSelected() || !cropSel.isVisible()) {
                return;
            }
            pendingCrop = toImageRect(cropSel.getX(), cropSel.getY(),
                    cropSel.getWidth(), cropSel.getHeight());
            applyCropBtn.setDisable(pendingCrop == null || !pendingCrop.valid());
        });
    }

    /** Map a selection in preview-layer coordinates to source-image pixels. */
    private Rect toImageRect(double x, double y, double w, double h) {
        if (previewSource == null) {
            return null;
        }
        Image im = preview.getImage();
        if (im == null || im.getWidth() <= 0 || im.getHeight() <= 0) {
            return null;
        }
        // displayed image size
        double dispW = preview.getFitWidth() > 0 ? preview.getFitWidth() : im.getWidth();
        double dispH = dispW * (im.getHeight() / im.getWidth());
        double sx = previewSource.getWidth() / dispW;
        double sy = previewSource.getHeight() / dispH;
        int ix = (int) Math.round(x * sx);
        int iy = (int) Math.round(y * sy);
        int iw = (int) Math.round(w * sx);
        int ih = (int) Math.round(h * sy);
        return new Rect(Math.max(0, ix), Math.max(0, iy), Math.max(1, iw), Math.max(1, ih));
    }

    private void applyCrop() {
        if (pendingCrop == null || !pendingCrop.valid()) {
            return;
        }
        // Compose with an existing crop so repeated crops stay relative to source.
        if (previewCrop != null && previewCrop.valid()) {
            previewCrop = new Rect(previewCrop.x() + pendingCrop.x(),
                    previewCrop.y() + pendingCrop.y(),
                    pendingCrop.width(), pendingCrop.height());
        } else {
            previewCrop = pendingCrop;
        }
        pendingCrop = null;
        cropSel.setVisible(false);
        cropBtn.setSelected(false);
        applyCropBtn.setDisable(true);
        renderPreview();
    }

    private void expandPath(TreeItem<InspectElement> item) {
        TreeItem<InspectElement> cur = item.getParent();
        while (cur != null) {
            cur.setExpanded(true);
            cur = cur.getParent();
        }
    }

    private long rootHwnd(InspectElement el) {
        if (el == null || el.hwnd() == 0) {
            return 0;
        }
        Pointer root = WinInspect.rootOf(new Pointer(el.hwnd()));
        return root == null || root == Pointer.NULL ? el.hwnd() : Pointer.nativeValue(root);
    }

    private static String controlType(InspectElement el) {
        if (el == null) {
            return "";
        }
        return WinInspect.controlType(el.className());
    }

    private static String runtimeId(InspectElement el) {
        return el.hwnd() == 0 ? "(none)" : Long.toHexString(el.hwnd());
    }

    private void screenshotSelection() {
        InspectElement el = selected();
        if (el == null) {
            return;
        }
        try {
            Path dir = Path.of(".", "screenshots");
            String name = System.currentTimeMillis() + "_element.png";
            File f;
            if (previewSource != null) {
                // Save exactly what the preview shows (honours any crop).
                java.awt.image.BufferedImage img = previewSource;
                if (previewCrop != null && previewCrop.valid()) {
                    int x = Math.max(0, Math.min(previewCrop.x(), img.getWidth() - 1));
                    int y = Math.max(0, Math.min(previewCrop.y(), img.getHeight() - 1));
                    int w = Math.min(previewCrop.width(), img.getWidth() - x);
                    int h = Math.min(previewCrop.height(), img.getHeight() - y);
                    img = img.getSubimage(x, y, w, h);
                }
                f = ScreenCapture.saveImage(img, dir, name);
            } else if (el.rect().valid()) {
                f = ScreenCapture.saveRect(el.rect(), dir, name);
            } else {
                return;
            }
            status.setText(I18n.t("inspector.screenshotSaved") + ": " + f);
        } catch (Exception ex) {
            status.setText("screenshot failed: " + ex.getMessage());
        }
    }

    private void rememberSelection() {
        InspectElement el = selected();
        if (el == null) {
            return;
        }
        try {
            String wKey = WinInspect.windowKey(el);
            String wTitle = WinInspect.windowTitle(el);
            String name = ElementNamer.name(el);
            java.util.Set<String> taken = new java.util.HashSet<>();
            for (StoredElement s : store.byWindow(wKey)) {
                taken.add(s.name().toLowerCase());
            }
            name = ElementNamer.resolveUnique(name, taken);

            Path dir = Path.of("elements", sanitizeFolder(wKey), sanitizeFolder(wTitle));
            File shot = null;
            if (el.rect().valid()) {
                shot = ScreenCapture.saveRect(el.rect(), dir, name + ".png");
            }

            StoredElement stored = new StoredElement(el, name, wKey, wTitle,
                    shot == null ? null : shot.toPath());
            store.add(stored);
            refreshSavedList();
            if (onElementsChanged != null) {
                onElementsChanged.run();
            }
            frozen = true;                  // stop live-updating the tree/preview
            overlay.hide();
            status.setText(I18n.t("inspector.remembered") + ": " + name);
        } catch (Exception ex) {
            status.setText("save failed: " + ex.getMessage());
        }
    }

    private void deleteSaved() {
        StoredElement sel = savedList.getSelectionModel().getSelectedItem();
        if (sel == null) {
            return;
        }
        store.remove(sel);
        refreshSavedList();
        if (onElementsChanged != null) {
            onElementsChanged.run();
        }
        status.setText(I18n.t("inspector.remembered") + " -> removed");
    }

    private void renameSaved() {
        StoredElement sel = savedList.getSelectionModel().getSelectedItem();
        if (sel == null) {
            return;
        }
        TextInputDialog dlg = new TextInputDialog(sel.name());
        dlg.setTitle(I18n.t("inspector.rename"));
        dlg.setHeaderText(null);
        dlg.setContentText(I18n.t("inspector.newName"));
        dlg.showAndWait().ifPresent(newName -> {
            if (newName == null || newName.isBlank()) {
                return;
            }
            StoredElement updated = new StoredElement(sel.element(), newName.trim(),
                    sel.windowKey(), sel.windowTitle(), sel.screenshot());
            if (store.replace(sel, updated)) {
                refreshSavedList();
                if (onElementsChanged != null) {
                    onElementsChanged.run();
                }
            }
        });
    }

    private void refreshSavedList() {
        savedList.getItems().clear();
        for (StoredElement s : store.all()) {
            savedList.getItems().add(s);
        }
    }

    private static String sanitizeFolder(String s) {
        if (s == null || s.isBlank()) {
            return "default";
        }
        return s.replaceAll("[^\\p{L}0-9_.-]+", "_").replaceAll("_+", "_");
    }

    private void toggleOcr() {
        InspectElement el = selected();
        if (el == null) {
            return;
        }
        if (ocrCandidates.isEmpty()) {
            ocrCandidates = OcrElementDetector.detect(el.rect());
            ocrIndex = -1;
        } else {
            ocrCandidates = List.of();
        }
        if (ocrCandidates.isEmpty()) {
            status.setText(I18n.t("inspector.noelement"));
            overlay.hide();
            return;
        }
        showElement(ocrCandidates.get(0), false);
        ocrIndex = 0;
    }

    private void cycleOcr(int step) {
        if (ocrCandidates.isEmpty()) {
            return;
        }
        ocrIndex = (ocrIndex + step + ocrCandidates.size()) % ocrCandidates.size();
        showElement(ocrCandidates.get(ocrIndex), false);
    }

    private InspectElement selected() {
        TreeItem<InspectElement> item = tree.getSelectionModel().getSelectedItem();
        if (item == null && tree.getRoot() != null) {
            return tree.getRoot().getValue();
        }
        return item == null ? null : item.getValue();
    }

    private Label header(String key) {
        Label l = new Label(I18n.t(key));
        l.getStyleClass().add("section-header");
        l.setStyle("-fx-padding: 0 15 0 0;");
        return l;
    }

    private static Image toFxImage(java.awt.image.BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        javafx.scene.image.WritableImage out = new javafx.scene.image.WritableImage(w, h);
        javafx.scene.image.PixelWriter pw = out.getPixelWriter();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                int a = (argb >> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                pw.setArgb(x, y, (a << 24) | (r << 16) | (g << 8) | b);
            }
        }
        return out;
    }

    private final class InspectTreeCell extends TreeCell<InspectElement> {
        @Override
        protected void updateItem(InspectElement item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
            } else {
                setText(treeLabel(item));
            }
        }
    }

    private static String treeLabel(InspectElement e) {
        String type = e.source() == InspectElement.Source.HWND
                ? WinInspect.controlType(e.className()) : "OCR/image";
        String name = e.text();
        if (name == null || name.isBlank()) {
            return type;
        }
        return type + "  " + name;
    }

    public void refreshTexts() {
        followBtn.setText(I18n.t("inspector.follow"));
        frameBtn.setText(I18n.t("inspector.frame"));
        cropBtn.setText(I18n.t("inspector.crop"));
        applyCropBtn.setText(I18n.t("inspector.cropApply"));
        resetCropBtn.setText(I18n.t("inspector.cropReset"));
        refreshBtn.setText(I18n.t("inspector.refresh"));
        rememberBtn.setText(I18n.t("inspector.remember"));
        saveShotBtn.setText(I18n.t("inspector.saveScreenshot"));
        ocrBtn.setText("OCR");
        deleteSavedBtn.setText(I18n.t("inspector.delete"));
        renameSavedBtn.setText(I18n.t("inspector.rename"));
    }

    public ElementStore elementStore() {
        return store;
    }

    /** Replace the whole catalogue and refresh the UI + listeners. */
    public void loadElements(ElementStore newStore) {
        if (newStore == null) {
            return;
        }
        // Rebuild the in-memory store from the loaded one.
        var current = store;
        store.clear();
        for (com.qa.record.model.StoredElement s : newStore.all()) {
            store.add(s);
        }
        refreshSavedList();
        if (onElementsChanged != null) {
            onElementsChanged.run();
        }
    }

    public void setOnElementsChanged(Runnable r) {
        this.onElementsChanged = r;
    }

    public void setCaptureEnabled(boolean v) {
        captureEnabled = v;
    }
}
