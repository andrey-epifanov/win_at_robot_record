package com.qa.record.project;

import java.nio.file.Path;

/**
 * An element catalogued from an opened win-at-robot project: a name, the state
 * it came from (source line / locator), plus optional artifacts.
 */
public final class LoadedElement {

    private final String name;
    private final String locator;   // rendered like By.text("OK") or a variable name
    private final Path screenshot;  // optional element screenshot
    private final String sourceFile;
    private final int line;

    public LoadedElement(String name, String locator, Path screenshot, String sourceFile, int line) {
        this.name = name;
        this.locator = locator;
        this.screenshot = screenshot;
        this.sourceFile = sourceFile;
        this.line = line;
    }

    public String name() {
        return name;
    }

    public String locator() {
        return locator;
    }

    public Path screenshot() {
        return screenshot;
    }

    public String sourceFile() {
        return sourceFile;
    }

    public int line() {
        return line;
    }

    @Override
    public String toString() {
        return name + " [" + locator + "]";
    }
}
