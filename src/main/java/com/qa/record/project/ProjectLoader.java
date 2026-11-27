package com.qa.record.project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Scans an opened win-at-robot project for element definitions and locators so
 * the recorder can reuse existing elements (screenshots, HWND addresses,
 * locators) instead of always re-inspecting.
 *
 * <p>This is a lightweight scanner: it reads {@code *.java} and {@code *.properties}
 * and extracts the names/locators of controls already addressed via the
 * win-at-robot API (By.* / locator(...) / elementAt(...)).  It is not a full
 * Java parser; it is a heuristic for an element catalogue.
 */
public final class ProjectLoader {

    private ProjectLoader() {
    }

    private static final Pattern BY_PATTERN = Pattern.compile(
            "By\\.(className|text|textContains|title)\\s*\\(\\s*\"([^\"]*)\"\\s*\\)");

    /**
     * Load the win-at-robot project at {@code root}: collect {@link LoadedElement}s
     * from its Java sources and resources.
     */
    public static List<LoadedElement> loadProject(Path root) throws IOException {
        List<LoadedElement> result = new ArrayList<>();
        Path src = root.resolve("src");
        if (!Files.isDirectory(src)) {
            return result;
        }
        try (Stream<Path> stream = Files.walk(src)) {
            List<Path> files = stream.filter(p -> Files.isRegularFile(p)
                            && (p.toString().endsWith(".java") || p.toString().endsWith(".properties")))
                    .toList();
            for (Path f : files) {
                String content = Files.readString(f, StandardCharsets.UTF_8);
                collect(f, content, result);
            }
        }
        return result;
    }

    private static void collect(Path file, String content, List<LoadedElement> out) {
        String[] lines = content.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            Matcher m = BY_PATTERN.matcher(lines[i]);
            if (m.find()) {
                String kind = m.group(1);
                String value = m.group(2);
                out.add(new LoadedElement(kind + "(" + value + ")",
                        "By." + kind + "(\"" + value + "\")", null, file.toString(), i + 1));
            }
        }
    }
}
