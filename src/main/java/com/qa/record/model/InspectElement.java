package com.qa.record.model;

import java.util.List;

/**
 * A UI element inspected at the cursor: either a real HWND-backed control or an
 * OCR/image-derived region (when the element has no HWND, e.g. a custom-drawn
 * menu, toolbar button or grid cell).
 */
public final class InspectElement {

    public enum Source { HWND, OCR_IMAGE }

    private final Source source;
    private final long hwnd;          // 0 when not an HWND source
    private final long pid;           // owning process id (0 if unknown)
    private final String className;   // Win32 class (or "" for image)
    private final String text;        // caption / window text (or OCR text)
    private final String locator;     // optional locator hint (By.XX("...") or variable name)
    private final Rect rect;          // screen-space rectangle
    private final boolean visible;
    private final boolean enabled;
    private final List<InspectElement> children;

    public InspectElement(Source source, long hwnd, long pid, String className, String text,
                          Rect rect, boolean visible, boolean enabled, List<InspectElement> children) {
        this(source, hwnd, pid, className, text, "", rect, visible, enabled, children);
    }

    public InspectElement(Source source, long hwnd, long pid, String className, String text,
                          String locator, Rect rect, boolean visible, boolean enabled,
                          List<InspectElement> children) {
        this.source = source;
        this.hwnd = hwnd;
        this.pid = pid;
        this.className = className;
        this.text = text;
        this.locator = locator == null ? "" : locator;
        this.rect = rect;
        this.visible = visible;
        this.enabled = enabled;
        this.children = children == null ? List.of() : children;
    }

    public Source source() {
        return source;
    }

    public long hwnd() {
        return hwnd;
    }

    public long pid() {
        return pid;
    }

    public String className() {
        return className;
    }

    public String text() {
        return text;
    }

    public String locator() {
        return locator;
    }

    public Rect rect() {
        return rect;
    }

    public boolean visible() {
        return visible;
    }

    public boolean enabled() {
        return enabled;
    }

    public List<InspectElement> children() {
        return children;
    }

    /** A human-readable summary for the status bar / codegen comments. */
    public String summary() {
        if (source == Source.HWND) {
            return className + (text.isEmpty() ? "" : " : " + text) + " [hwnd=" + hwnd + "]";
        }
        return "OCR element " + text + " at " + rect;
    }
}
