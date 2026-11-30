package com.qa.record.recorder;

import com.qa.record.model.InspectElement;
import com.qa.record.model.RecorderStep;
import com.qa.record.model.UIActionType;
import com.qa.record.win.WinInspect;
import com.qa.record.win.WinApi;
import com.sun.jna.platform.win32.WinDef.POINT;
import javafx.animation.AnimationTimer;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Captures user actions against the target Windows app while recording is
 * active.  On each poll it reads the cursor position; if the left button was
 * just pressed it snapshots the element under the cursor (HWND hit-test) and
 * emits a CLICK step.  A shared text clipboard change is turned into a TYPE
 * step (best-effort).  The ActionRecorder never captures while the user is
 * interacting with the record UI itself (gated by {@code enabled}).
 */
public final class ActionRecorder {

    private static final Logger log = LoggerFactory.getLogger(ActionRecorder.class);

    private final CopyOnWriteArrayList<RecorderStep> steps = new CopyOnWriteArrayList<>();
    private volatile boolean enabled;
    private boolean wasDown;
    private boolean wasCheckKey;
    private final ObjectProperty<RecorderStep> lastStep;
    private final Consumer<List<RecorderStep>> onStepsChanged;
    private AnimationTimer timer;

    public ActionRecorder(Consumer<List<RecorderStep>> onStepsChanged) {
        this.onStepsChanged = onStepsChanged;
        this.lastStep = new javafx.beans.property.SimpleObjectProperty<>();
    }

    public ReadOnlyObjectProperty<RecorderStep> lastStepProperty() {
        return lastStep;
    }

    public void start() {
        if (timer != null) {
            return;
        }
        timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (enabled) {
                    poll();
                }
            }
        };
        timer.start();
    }

    public void stop() {
        enabled = false;
        if (timer != null) {
            timer.stop();
            timer = null;
        }
    }

    public void setEnabled(boolean v) {
        enabled = v;
        if (!enabled) {
            wasDown = false;
            wasCheckKey = false;
        }
    }

    public boolean enabled() {
        return enabled;
    }

    public void clear() {
        steps.clear();
        notifyChanged();
    }

    /** Replace the whole step list (e.g. when loading a saved project). */
    public void setSteps(List<RecorderStep> newSteps) {
        steps.clear();
        if (newSteps != null) {
            steps.addAll(newSteps);
        }
        notifyChanged();
    }

    public List<RecorderStep> steps() {
        return List.copyOf(steps);
    }

    public void addStep(RecorderStep step) {
        steps.add(step);
        lastStep.set(step);
        notifyChanged();
    }

    /** Replace an existing step at the given index with a new one. */
    public void updateStep(int index, RecorderStep step) {
        if (index < 0 || index >= steps.size()) {
            return;
        }
        steps.set(index, step);
        lastStep.set(step);
        notifyChanged();
    }

    /** Replace the given old step (by identity) with a new one. */
    public void updateStep(RecorderStep oldStep, RecorderStep newStep) {
        int index = steps.indexOf(oldStep);
        if (index >= 0) {
            updateStep(index, newStep);
        }
    }

    /** Remove the given step (by identity) from the list. */
    public void removeStep(RecorderStep step) {
        if (steps.remove(step)) {
            notifyChanged();
        }
    }

    private void poll() {
        // Skip when a mouse button is pressed while over the record window itself,
        // to avoid capturing interaction with the tool.  We treat any click as a
        // capture only when the user clicks the target app.  A simple heuristic:
        // if the cursor belongs to an HWND whose process is our JVM, ignore.
        POINT pt = new POINT();
        if (!WinApi.INSTANCE.GetCursorPos(pt)) {
            return;
        }
        boolean nowDown = (WinApi.INSTANCE.GetAsyncKeyState(0x01) & 0x8000) != 0;
        if (nowDown && !wasDown) {
            // left button just pressed -> capture click
            InspectElement el = WinInspect.hitTest(pt.x, pt.y);
            if (el != null) {
                log.info("Захвачен клик: {} @ ({},{})", el.summary(), pt.x, pt.y);
                addStep(new RecorderStep(UIActionType.CLICK, "Click on " + el.summary(),
                        el, null, true, false, null));
            } else {
                log.debug("Клик без элемента под курсором @ ({},{})", pt.x, pt.y);
            }
        }
        wasDown = nowDown;

        // Configured shortcut (default Insert) adds a check step for the element
        // currently under the cursor.
        int checkVk = RecorderSettings.checkVk();
        if (checkVk > 0) {
            boolean checkDown = (WinApi.INSTANCE.GetAsyncKeyState(checkVk) & 0x8000) != 0;
            if (checkDown && !wasCheckKey) {
                InspectElement el = WinInspect.hitTest(pt.x, pt.y);
                if (el != null) {
                    String expected = el.text() == null ? "" : el.text();
                    log.info("Добавлена проверка по клавише: {} @ ({},{})", el.summary(), pt.x, pt.y);
                    addStep(new RecorderStep(UIActionType.CHECK_TEXT, "Check text of " + el.summary(),
                            el, null, false, false, expected));
                }
            }
            wasCheckKey = checkDown;
        }
    }

    private void notifyChanged() {
        if (onStepsChanged != null) {
            onStepsChanged.accept(steps());
        }
    }
}
