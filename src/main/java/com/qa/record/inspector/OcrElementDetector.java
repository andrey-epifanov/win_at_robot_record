package com.qa.record.inspector;

import com.qa.record.model.InspectElement;
import com.qa.record.model.Rect;
import com.qa.record.win.ScreenCapture;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Fallback inspector for elements that have NO HWND (custom-drawn menus, toolbar
 * buttons, grid cells).  It captures the screen region, segments it into
 * non-background connected regions (simple flood-style analysis) and proposes
 * those regions as candidate elements.  The user can cycle through them with the
 * arrow keys / an interval, and pick one to remember or screenshot.
 *
 * <p>This is deliberately basic: it guesses blocks of uniform background
 * separated by content.  It is a heuristic, not a full CV pipeline.
 */
public final class OcrElementDetector {

    private OcrElementDetector() {
    }

    /**
     * Detect candidate element regions (screen-space rects) inside {@code cropRect}
     * by finding non-background connected regions.
     */
    public static List<InspectElement> detect(Rect cropRect) {
        List<InspectElement> result = new ArrayList<>();
        try {
            BufferedImage img = ScreenCapture.captureRect(cropRect);
            int[][] labels = segment(img);
            // group labelled pixels into bounding boxes
            java.util.Map<Integer, int[]> boxes = new java.util.HashMap<>();
            for (int y = 0; y < labels.length; y++) {
                for (int x = 0; x < labels[0].length; x++) {
                    int lab = labels[y][x];
                    if (lab == 0) {
                        continue;
                    }
                    int[] b = boxes.get(lab);
                    if (b == null) {
                        boxes.put(lab, new int[]{x, y, x, y});
                    } else {
                        b[0] = Math.min(b[0], x);
                        b[1] = Math.min(b[1], y);
                        b[2] = Math.max(b[2], x);
                        b[3] = Math.max(b[3], y);
                    }
                }
            }
            for (int[] b : boxes.values()) {
                int x = cropRect.x() + b[0];
                int y = cropRect.y() + b[1];
                int w = b[2] - b[0] + 1;
                int h = b[3] - b[1] + 1;
                result.add(new InspectElement(InspectElement.Source.OCR_IMAGE, 0, 0, "",
                        "", new Rect(x, y, w, h), true, true, List.of()));
            }
        } catch (Exception ex) {
            // nothing detected; return empty list
        }
        return result;
    }

    /** Very simple background-vs-foreground segmentation + connected components. */
    private static int[][] segment(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        int[][] labels = new int[h][w];
        int next = 1;
        java.util.ArrayDeque<int[]> stack = new java.util.ArrayDeque<>();
        int bg = img.getRGB(0, 0);
        boolean defaultBg = true;
        // If the top-left pixel is the assumed background, treat near-equal pixels as background.
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (labels[y][x] != 0) {
                    continue;
                }
                int rgb = img.getRGB(x, y);
                if (sameColor(rgb, bg)) {
                    continue; // background
                }
                labels[y][x] = next;
                stack.push(new int[]{x, y});
                while (!stack.isEmpty()) {
                    int[] p = stack.pop();
                    int px = p[0], py = p[1];
                    for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        int nx = px + d[0], ny = py + d[1];
                        if (nx < 0 || ny < 0 || nx >= w || ny >= h || labels[ny][nx] != 0) {
                            continue;
                        }
                        int nrgb = img.getRGB(nx, ny);
                        if (sameColor(nrgb, bg)) {
                            continue;
                        }
                        labels[ny][nx] = next;
                        stack.push(new int[]{nx, ny});
                    }
                }
                next++;
            }
        }
        return labels;
    }

    private static boolean sameColor(int a, int b) {
        int dr = Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF));
        int dg = Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF));
        int db = Math.abs((a & 0xFF) - (b & 0xFF));
        return dr < 24 && dg < 24 && db < 24;
    }
}
