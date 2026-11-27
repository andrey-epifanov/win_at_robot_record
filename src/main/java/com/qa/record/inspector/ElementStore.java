package com.qa.record.inspector;

import com.qa.record.model.InspectElement;
import com.qa.record.model.StoredElement;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Collection of elements the user saved with the inspector, each bound to its
 * owning window and grouped by that window.  Elements are stored as
 * {@link StoredElement} (which carries the window key, window title and the
 * on-disk screenshot).  The recorder can reuse them to generate stable locators
 * / screenshot-backed elements instead of re-inspecting.
 */
public final class ElementStore {

    // preserves insertion order; windowKey -> its saved elements
    private final Map<String, List<StoredElement>> byWindow = new LinkedHashMap<>();
    private final Map<String, String> windowTitles = new LinkedHashMap<>();

    public void add(StoredElement e) {
        if (e == null) {
            return;
        }
        String key = e.windowKey() == null || e.windowKey().isEmpty() ? "(default)" : e.windowKey();
        byWindow.computeIfAbsent(key, k -> new ArrayList<>()).add(e);
        if (e.windowTitle() != null && !e.windowTitle().isEmpty()) {
            windowTitles.putIfAbsent(key, e.windowTitle());
        }
    }

    public void add(InspectElement e) {
        add(new StoredElement(e, ElementNamer.name(e),
                windowKey(e), windowTitle(e), null));
    }

    public void clear() {
        byWindow.clear();
        windowTitles.clear();
    }

    public List<StoredElement> all() {
        List<StoredElement> out = new ArrayList<>();
        for (List<StoredElement> list : byWindow.values()) {
            out.addAll(list);
        }
        return List.copyOf(out);
    }

    public List<StoredElement> byWindow(String windowKey) {
        return List.copyOf(byWindow.getOrDefault(normalizeKey(windowKey), List.of()));
    }

    public Map<String, List<StoredElement>> windows() {
        Map<String, List<StoredElement>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<StoredElement>> en : byWindow.entrySet()) {
            copy.put(en.getKey(), List.copyOf(en.getValue()));
        }
        return copy;
    }

    public boolean remove(StoredElement e) {
        if (e == null) {
            return false;
        }
        String key = normalizeKey(e.windowKey());
        List<StoredElement> list = byWindow.get(key);
        if (list == null) {
            return false;
        }
        boolean removed = list.remove(e);
        if (list.isEmpty()) {
            byWindow.remove(key);
            windowTitles.remove(key);
        }
        return removed;
    }

    /** Replace an existing saved element with {@code updated} (e.g. after rename). */
    public boolean replace(StoredElement old, StoredElement updated) {
        if (old == null || updated == null) {
            return false;
        }
        String oldKey = normalizeKey(old.windowKey());
        List<StoredElement> list = byWindow.get(oldKey);
        if (list == null) {
            return false;
        }
        int idx = list.indexOf(old);
        if (idx < 0) {
            return false;
        }
        list.set(idx, updated);
        if (updated.windowTitle() != null && !updated.windowTitle().isEmpty()) {
            windowTitles.putIfAbsent(normalizeKey(updated.windowKey()), updated.windowTitle());
        }
        return true;
    }

    /** Unique, human-friendly window label for the UI. */
    public String windowTitle(String windowKey) {
        String k = normalizeKey(windowKey);
        String t = windowTitles.get(k);
        if (t != null && !t.isEmpty()) {
            return t;
        }
        return k.isEmpty() ? "(default)" : "window " + k;
    }

    private static String normalizeKey(String key) {
        return key == null || key.isEmpty() ? "(default)" : key;
    }

    private static String windowKey(InspectElement e) {
        if (e == null || e.hwnd() == 0) {
            return "(default)";
        }
        return com.qa.record.win.WinInspect.windowKey(e);
    }

    private static String windowTitle(InspectElement e) {
        if (e == null || e.hwnd() == 0) {
            return "";
        }
        return com.qa.record.win.WinInspect.windowTitle(e);
    }
}
