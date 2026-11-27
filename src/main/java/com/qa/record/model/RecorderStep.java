package com.qa.record.model;

import java.util.Objects;

/**
 * One recorded step.  {@code action=true} means "act on the element" (click,
 * type); {@code action=false} means "assert / check" (text or screenshot check).
 */
public final class RecorderStep {

    private final UIActionType type;
    private final String description;
    private final InspectElement target;
    private final String value;      // text to type, or expected text/selector
    private final boolean action;    // true = act, false = check
    private final boolean allure;    // add Allure attachment/step for this step
    private final String expected;   // for CHECK_* steps

    public RecorderStep(UIActionType type, String description, InspectElement target,
                        String value, boolean action, boolean allure, String expected) {
        this.type = Objects.requireNonNull(type);
        this.description = description;
        this.target = target;
        this.value = value;
        this.action = action;
        this.allure = allure;
        this.expected = expected;
    }

    public static RecorderStep launch(String exe, String workDir, boolean allure) {
        return new RecorderStep(UIActionType.LAUNCH, "Launch", null,
                exe + (workDir == null || workDir.isEmpty() ? "" : "|" + workDir),
                true, allure, null);
    }

    public static RecorderStep close(boolean allure) {
        return new RecorderStep(UIActionType.CLOSE, "Close", null, null, true, allure, null);
    }

    public UIActionType type() {
        return type;
    }

    public String description() {
        return description;
    }

    public InspectElement target() {
        return target;
    }

    public String value() {
        return value;
    }

    public boolean action() {
        return action;
    }

    public boolean allure() {
        return allure;
    }

    public String expected() {
        return expected;
    }

    public RecorderStep withTarget(InspectElement t) {
        return new RecorderStep(type, description, t, value, action, allure, expected);
    }

    public RecorderStep withValue(String v) {
        return new RecorderStep(type, description, target, v, action, allure, expected);
    }

    public RecorderStep withAction(boolean a) {
        return new RecorderStep(type, description, target, value, a, allure, expected);
    }

    public RecorderStep withAllure(boolean a) {
        return new RecorderStep(type, description, target, value, action, a, expected);
    }

    @Override
    public String toString() {
        return (action ? "ACTION " : "CHECK ") + type + " " + description;
    }
}
