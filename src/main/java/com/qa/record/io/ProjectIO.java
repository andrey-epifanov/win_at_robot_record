package com.qa.record.io;

import com.qa.record.model.InspectElement;
import com.qa.record.model.RecorderStep;
import com.qa.record.model.UIActionType;
import com.qa.record.recorder.ActionRecorder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persists a recorded project (the list of {@link RecorderStep}s plus their
 * element targets and per-step values) to JSON.  A project can be re-opened,
 * edited and re-exported to Java later.
 */
public final class ProjectIO {

    private ProjectIO() {
    }

    public static String toJson(List<RecorderStep> steps) {
        List<Object> arr = new ArrayList<>();
        for (RecorderStep s : steps) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", s.type().code());
            m.put("description", s.description());
            m.put("action", s.action());
            m.put("allure", s.allure());
            m.put("value", s.value());
            m.put("expected", s.expected());
            m.put("target", s.target() == null ? null : elementToMap(s.target()));
            arr.add(m);
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("version", 1);
        root.put("steps", arr);
        return Json.write(root);
    }

    public static List<RecorderStep> fromJson(String text) {
        List<RecorderStep> out = new ArrayList<>();
        Object root = Json.parse(text);
        Object steps = Json.asObject(root).get("steps");
        if (steps == null) {
            return out;
        }
        for (Object o : Json.asArray(steps)) {
            Map<String, Object> m = Json.asObject(o);
            UIActionType type = UIActionType.fromCode(Json.asString(m.get("type")));
            InspectElement t = m.get("target") == null ? null : elementFromMap(Json.asObject(m.get("target")));
            out.add(new RecorderStep(type, Json.asString(m.get("description")), t,
                    Json.asString(m.get("value")), Json.asBool(m.get("action")),
                    Json.asBool(m.get("allure")), Json.asString(m.get("expected"))));
        }
        return out;
    }

    private static Map<String, Object> elementToMap(InspectElement e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("source", e.source().name());
        m.put("hwnd", e.hwnd());
        m.put("pid", e.pid());
        m.put("className", e.className());
        m.put("text", e.text());
        m.put("locator", e.locator());
        m.put("visible", e.visible());
        m.put("enabled", e.enabled());
        if (e.rect() != null) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("x", e.rect().x());
            r.put("y", e.rect().y());
            r.put("width", e.rect().width());
            r.put("height", e.rect().height());
            m.put("rect", r);
        }
        return m;
    }

    private static InspectElement elementFromMap(Map<String, Object> m) {
        com.qa.record.model.Rect rect = null;
        if (m.get("rect") != null) {
            Map<String, Object> r = Json.asObject(m.get("rect"));
            rect = new com.qa.record.model.Rect(Json.asInt(r.get("x")), Json.asInt(r.get("y")),
                    Json.asInt(r.get("width")), Json.asInt(r.get("height")));
        }
        return new InspectElement(InspectElement.Source.valueOf(Json.asString(m.get("source"))),
                Json.asLong(m.get("hwnd")), Json.asLong(m.get("pid")),
                Json.asString(m.get("className")), Json.asString(m.get("text")),
                Json.asString(m.get("locator")), rect,
                Json.asBool(m.get("visible")), Json.asBool(m.get("enabled")), List.of());
    }
}
