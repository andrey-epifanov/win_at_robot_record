package com.qa.record.recorder;

import com.qa.record.model.InspectElement;
import com.qa.record.model.RecorderStep;
import com.qa.record.model.UIActionType;

import java.util.List;

/**
 * Generates a Java + JUnit test that drives a Windows app via the
 * {@code com.qa.winat} library (win-at-robot).  Supports per-step action vs
 * check and optional Allure steps/attachments for step-completion reporting.
 */
public final class CodeGenerator {

    private CodeGenerator() {
    }

    public static String generate(String className, String packageName, List<RecorderStep> steps,
                                  boolean allure) {
        StringBuilder sb = new StringBuilder();
        if (packageName != null && !packageName.isBlank()) {
            sb.append("package ").append(packageName).append(";\n\n");
        }
        sb.append("import com.qa.winat.driver.*;\n");
        sb.append("import com.qa.winat.robot.*;\n");
        sb.append("import org.junit.jupiter.api.Test;\n");
        sb.append("import static org.junit.jupiter.api.Assertions.*;\n\n");
        if (allure) {
            sb.append("import io.qameta.allure.*;\n");
            sb.append("import io.qameta.allure.junit5.AllureJunit5;\n\n");
        }
        sb.append("public class ").append(className).append(" {\n\n");
        sb.append("    @Test\n");
        sb.append("    public void test() throws Exception {\n");

        String mainVar = "main";
        for (RecorderStep s : steps) {
            appendStep(sb, s, mainVar, allure);
        }

        sb.append("        // teardown\n");
        sb.append("        if (app != null) { app.terminate(); }\n");
        sb.append("    }\n");
        sb.append("}\n");
        return sb.toString();
    }

    private static void appendStep(StringBuilder sb, RecorderStep s, String mainVar, boolean allure) {
        if (allure) {
            sb.append("        Allure.step(\"").append(escape(s.description())).append("\");\n");
        }
        switch (s.type()) {
            case LAUNCH -> {
                String[] parts = splitLaunch(s.value());
                String exe = parts[0];
                String work = parts.length > 1 ? parts[1] : "";
                sb.append("        WinProcess app = WinDriver.launch(\"").append(escape(exe)).append("\"");
                if (!work.isBlank()) {
                    sb.append(", \"").append(escape(work)).append("\"");
                }
                sb.append(");\n");
                sb.append("        ").append(mainVar)
                  .append(" = app.mainWindow(\"").append(escape(mainTitle(s))).append("\", 15000);\n");
            }
            case CLOSE -> {
                sb.append("        app.terminate();\n");
            }
            case CLICK -> {
                appendLocatorSetup(sb, s, mainVar);
                sb.append("        ").append(elementVar(s)).append(".resolve().click();\n");
            }
            case TYPE -> {
                appendLocatorSetup(sb, s, mainVar);
                sb.append("        ").append(elementVar(s))
                  .append(".resolve().fill(\"").append(escape(s.value())).append("\");\n");
            }
            case WAIT -> {
                appendLocatorSetup(sb, s, mainVar);
                sb.append("        ").append(elementVar(s)).append(".waitFor(10000);\n");
            }
            case CHECK_TEXT -> {
                if (!s.action()) {
                    appendLocatorSetup(sb, s, mainVar);
                    sb.append("        assertEquals(\"").append(escape(s.expected())).append("\", ")
                      .append(elementVar(s)).append(".resolve().text());\n");
                }
            }
            case CHECK_SCREENSHOT -> {
                if (!s.action()) {
                    sb.append("        // TODO: ScreenshotChecks.compareScreen(...)\n");
                }
            }
            default -> {
            }
        }
    }

    private static String elementVar(RecorderStep s) {
        return "el";
    }

    private static void appendLocatorSetup(StringBuilder sb, RecorderStep s, String mainVar) {
        String var = elementVar(s);
        String selector = toLocator(s);
        sb.append("        ").append(var).append(" = ").append(mainVar).append(".locator(").append(selector).append(");\n");
        sb.append("        ").append(var).append(".waitFor(10000);\n");
    }

    private static String toLocator(RecorderStep s) {
        InspectElement t = s.target();
        if (t == null) {
            return "By.className(\"Button\")";
        }
        // an explicit locator hint (e.g. reusable element from a project) wins
        if (t.locator() != null && !t.locator().isBlank()) {
            String loc = t.locator();
            if (!loc.startsWith("By.") && !loc.startsWith("By ")) {
                return "By.className(\"" + escape(loc) + "\")";
            }
            return loc;
        }
        if (t.source() == InspectElement.Source.HWND && !t.className().isBlank()) {
            if (!t.text().isBlank()) {
                return "By.text(\"" + escape(t.text()) + "\")";
            }
            return "By.className(\"" + escape(t.className()) + "\")";
        }
        // OCR / image element -> screenshot locator placeholder.
        return "By.text(\"\")"; // TODO: image locator
    }

    private static String mainTitle(RecorderStep s) {
        return "My App";
    }

    private static String[] splitLaunch(String value) {
        if (value == null) {
            return new String[]{"", ""};
        }
        int i = value.indexOf('|');
        if (i < 0) {
            return new String[]{value, ""};
        }
        return new String[]{value.substring(0, i), value.substring(i + 1)};
    }

    private static String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}
