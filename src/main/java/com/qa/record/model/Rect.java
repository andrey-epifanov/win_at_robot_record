package com.qa.record.model;

/** A simple screen-space rectangle (top-left + width/height). */
public record Rect(int x, int y, int width, int height) {

    public int right() {
        return x + width;
    }

    public int bottom() {
        return y + height;
    }

    public boolean valid() {
        return width > 0 && height > 0;
    }

    @Override
    public String toString() {
        return x + "," + y + " " + width + "x" + height;
    }
}
