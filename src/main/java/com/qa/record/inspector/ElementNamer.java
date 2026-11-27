package com.qa.record.inspector;

import com.qa.record.model.InspectElement;

import java.util.Set;

/**
 * Builds a short, stable element name from the element's caption text.
 *
 * <p>A name is derived from {@code element.text()} (or the class name as a
 * fallback).  If it is longer than {@link NameSettings#maxLength()} characters it
 * is truncated and the configured suffix ({@link NameSettings.Truncation#suffix()})
 * is appended.  Duplicate base names can be serialized with a numeric suffix
 * ({@code "_2"}, {@code "_3"}, …) via {@link #resolveUnique}.
 */
public final class ElementNamer {

    private ElementNamer() {
    }

    /** Base name from the element's caption, truncated/suffixed per settings. */
    public static String name(InspectElement e) {
        String raw = labelOf(e);
        int max = NameSettings.maxLength();
        String suffix = NameSettings.truncation().suffix();
        if (raw.isEmpty()) {
            return "element";
        }
        if (max > 0 && raw.length() > max) {
            int keep = Math.max(0, max - suffix.length());
            raw = raw.substring(0, keep) + suffix;
        }
        return normalize(raw);
    }

    /** A unique name under {@code taken} (case-insensitive), numbering {@code _2}, {@code _3}, … */
    public static String resolveUnique(String base, Set<String> taken) {
        if (taken == null || taken.isEmpty()) {
            return base;
        }
        String cand = base;
        int n = 2;
        while (taken.contains(cand.toLowerCase())) {
            cand = base + "_" + n++;
        }
        return cand;
    }

    private static String labelOf(InspectElement e) {
        if (e == null) {
            return "";
        }
        String text = e.text();
        if (text != null && !text.isBlank()) {
            return text.trim();
        }
        String cls = e.className();
        return cls == null ? "" : cls.trim();
    }

    private static String normalize(String s) {
        return s.trim().replaceAll("[^\\p{L}0-9_.-]+", "_").replaceAll("_+", "_");
    }
}
