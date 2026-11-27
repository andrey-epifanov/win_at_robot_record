package com.qa.record.model;

import java.nio.file.Path;
import java.util.Objects;

/**
 * A remembered UI element bound to its owning top-level window.  The window is
 * identified by a stable {@code windowKey} (HWND address or window title) plus a
 * human-readable {@code windowTitle}.  The element keeps its auto-generated
 * {@code name} and an optional on-disk {@code screenshot} stored under the
 * {@code elements/<window>/} folder.
 */
public final class StoredElement {

    private final InspectElement element;
    private final String name;
    private final String windowKey;     // stable key: long HWND / or window title
    private final String windowTitle;   // human-readable window caption
    private final Path screenshot;      // saved element PNG (or null)

    public StoredElement(InspectElement element, String name,
                         String windowKey, String windowTitle, Path screenshot) {
        this.element = Objects.requireNonNull(element);
        this.name = name;
        this.windowKey = windowKey;
        this.windowTitle = windowTitle;
        this.screenshot = screenshot;
    }

    public InspectElement element() {
        return element;
    }

    public String name() {
        return name;
    }

    public String windowKey() {
        return windowKey;
    }

    public String windowTitle() {
        return windowTitle;
    }

    public Path screenshot() {
        return screenshot;
    }

    public String nameOrDefault() {
        return name == null || name.isBlank() ? "element" : name;
    }

    @Override
    public String toString() {
        return nameOrDefault();
    }
}
