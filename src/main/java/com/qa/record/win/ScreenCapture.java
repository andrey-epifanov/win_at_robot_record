package com.qa.record.win;

import com.qa.record.model.Rect;
import com.qa.winat.robot.Screenshot;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Screen capture helpers built on the win-at-robot {@link Screenshot} GDI
 * capture (works from a forked JVM without an interactive desktop) plus a
 * rectangle crop for element screenshots and validation regions.
 */
public final class ScreenCapture {

    private ScreenCapture() {
    }

    /** Capture the whole screen into a {@link BufferedImage}. */
    public static BufferedImage captureScreen() throws IOException {
        Path tmp = Files.createTempDirectory("record");
        File f = Screenshot.captureScreen(tmp, "screen.png");
        return ImageIO.read(f);
    }

    /** Crop the whole-screen capture to {@code rect}. */
    public static BufferedImage captureRect(Rect rect) throws IOException {
        BufferedImage full = captureScreen();
        int x = Math.max(0, Math.min(rect.x(), full.getWidth() - 1));
        int y = Math.max(0, Math.min(rect.y(), full.getHeight() - 1));
        int w = Math.min(rect.width(), Math.max(1, full.getWidth() - x));
        int h = Math.min(rect.height(), Math.max(1, full.getHeight() - y));
        return full.getSubimage(x, y, w, h);
    }

    /** Save a crop to a PNG file. */
    public static File saveRect(Rect rect, Path dir, String name) throws IOException {
        Files.createDirectories(dir);
        BufferedImage img = captureRect(rect);
        File out = dir.resolve(name).toFile();
        ImageIO.write(img, "png", out);
        return out;
    }

    /** Save an arbitrary image to a PNG file. */
    public static File saveImage(BufferedImage img, Path dir, String name) throws IOException {
        Files.createDirectories(dir);
        File out = dir.resolve(name).toFile();
        ImageIO.write(img, "png", out);
        return out;
    }
}
