package com.qa.record.io;

import com.qa.record.inspector.ElementStore;
import com.qa.record.model.InspectElement;
import com.qa.record.model.StoredElement;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persists the remembered element catalogue as JSON, grouped by the owning
 * window.  The format maps directly to reusable Java: each window becomes a
 * {@code Window} object and each element a named locator/field a test can use.
 */
public final class ElementCatalogueIO {

    private ElementCatalogueIO() {
    }

    /** Write the store to a JSON file. */
    public static void write(Path path, ElementStore store) throws IOException {
        Files.writeString(path, toJson(store), StandardCharsets.UTF_8);
    }

    /** Read a catalogue JSON file into a fresh store. */
    public static ElementStore read(Path path) throws IOException {
        return fromJson(Files.readString(path, StandardCharsets.UTF_8));
    }

    /** Serialize the store's contents to JSON text (grouped by window). */
    public static String toJson(ElementStore store) {
        List<Object> windows = new ArrayList<>();
        for (StoredElement se : store.all()) {
            Map<String, Object> win = findWindow(windows, se.windowKey());
            if (win == null) {
                win = new LinkedHashMap<>();
                win.put("key", se.windowKey());
                win.put("title", se.windowTitle());
                win.put("elements", new ArrayList<Object>());
                windows.add(win);
            }
            @SuppressWarnings("unchecked")
            List<Object> els = (List<Object>) win.get("elements");
            els.add(elementToMap(se));
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("version", 1);
        root.put("windows", windows);
        return Json.write(root);
    }

    private static Map<String, Object> findWindow(List<Object> windows, String key) {
        for (Object w : windows) {
            Map<String, Object> m = Json.asObject(w);
            if (key == null ? m.get("key") == null : key.equals(m.get("key"))) {
                return m;
            }
        }
        return null;
    }

    private static Map<String, Object> elementToMap(StoredElement se) {
        InspectElement e = se.element();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", se.name());
        m.put("source", e.source().name());
        m.put("hwnd", e.hwnd());
        m.put("pid", e.pid());
        m.put("className", e.className());
        m.put("text", e.text());
        m.put("locator", e.locator());
        m.put("rect", rectToMap(e));
        m.put("visible", e.visible());
        m.put("enabled", e.enabled());
        if (se.screenshot() != null) {
            m.put("screenshot", se.screenshot().toString());
        }
        return m;
    }

    private static Map<String, Object> rectToMap(InspectElement e) {
        Map<String, Object> r = new LinkedHashMap<>();
        if (e.rect() != null) {
            r.put("x", e.rect().x());
            r.put("y", e.rect().y());
            r.put("width", e.rect().width());
            r.put("height", e.rect().height());
        }
        return r;
    }

    /** Load a catalogue JSON file back into a fresh {@link ElementStore}. */
    public static ElementStore fromJson(String text) {
        ElementStore store = new ElementStore();
        Object root = Json.parse(text);
        Object w = Json.asObject(root).get("windows");
        if (w == null) {
            return store;
        }
        for (Object win : Json.asArray(w)) {
            Map<String, Object> winMap = Json.asObject(win);
            String key = Json.asString(winMap.get("key"));
            String title = Json.asString(winMap.get("title"));
            Object els = winMap.get("elements");
            if (els == null) {
                continue;
            }
            for (Object elObj : Json.asArray(els)) {
                Map<String, Object> elMap = Json.asObject(elObj);
                InspectElement e = new InspectElement(
                        InspectElement.Source.valueOf(Json.asString(elMap.get("source"))),
                        Json.asLong(elMap.get("hwnd")), Json.asLong(elMap.get("pid")),
                        Json.asString(elMap.get("className")), Json.asString(elMap.get("text")),
                        Json.asString(elMap.get("locator")), rectFromMap(elMap.get("rect")),
                        Json.asBool(elMap.get("visible")), Json.asBool(elMap.get("enabled")), List.of());
                String screenshot = Json.asString(elMap.get("screenshot"));
                store.add(new StoredElement(e, Json.asString(elMap.get("name")), key, title,
                        screenshot == null || screenshot.isBlank() ? null : Path.of(screenshot)));
            }
        }
        return store;
    }

    private static com.qa.record.model.Rect rectFromMap(Object o) {
        if (o == null) {
            return new com.qa.record.model.Rect(0, 0, 0, 0);
        }
        Map<String, Object> r = Json.asObject(o);
        return new com.qa.record.model.Rect(Json.asInt(r.get("x")), Json.asInt(r.get("y")),
                Json.asInt(r.get("width")), Json.asInt(r.get("height")));
    }
}
