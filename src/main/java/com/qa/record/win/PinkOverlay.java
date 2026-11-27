package com.qa.record.win;

import com.qa.record.model.Rect;
import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.platform.win32.WinDef.POINT;
import com.sun.jna.ptr.PointerByReference;

import java.util.List;

/**
 * A native, always-on-top, transparent overlay window that paints a pink
 * frame over the inspected element of the target application.
 *
 * <p>JavaFX {@code Stage} cannot punch through other applications' windows,
 * so the highlight is drawn by a real Win32 layered window
 * ({@code WS_EX_LAYERED | WS_EX_TOPMOST | WS_EX_NOACTIVATE | WS_EX_TRANSPARENT | WS_EX_TOOLWINDOW})
 * flying above everything at the element's screen rectangle.  Content is a
 * premultiplied 32-bit surface uploaded with {@code UpdateLayeredWindow}: a
 * crisp pink border with a fully transparent interior, so the real control
 * stays visible underneath.
 */
public final class PinkOverlay implements AutoCloseable {

    private static final int LWA_ALPHA = 0x2;
    private static final byte OPAQUE = (byte) 0xFF;
    private static final String CLASS = "STATIC";

    /** Border colour (DeepPink) and thickness in pixels. */
    private static final int FRAME_R = 0xFF;
    private static final int FRAME_G = 0x14;
    private static final int FRAME_B = 0x93;
    private static final int BORDER = 2;

    private Pointer hwnd;

    public static boolean supported() {
        return true;
    }

    public void show(Rect rect) {
        move(rect);
    }

    public void move(Rect rect) {
        if (!rect.valid()) {
            return;
        }
        if (hwnd == null || hwnd == Pointer.NULL) {
            hwnd = createOverlayWindow();
        }
        if (hwnd == null || hwnd == Pointer.NULL) {
            System.err.println("[overlay] createOverlayWindow returned null");
            return;
        }
        applyStyle();
        paint(rect);
        WinApi.INSTANCE.MoveWindow(hwnd, rect.x(), rect.y(), rect.width(), rect.height(), true);
        WinApi.INSTANCE.ShowWindow(hwnd, WinApi.SW_SHOWNA);
    }

    public void hide() {
        if (hwnd != null && hwnd != Pointer.NULL) {
            WinApi.INSTANCE.ShowWindow(hwnd, 0);
        }
    }

    public boolean visible() {
        return hwnd != null && hwnd != Pointer.NULL;
    }

    @Override
    public void close() {
        if (hwnd != null && hwnd != Pointer.NULL) {
            WinApi.INSTANCE.DestroyWindow(hwnd);
            hwnd = null;
        }
    }

    private Pointer createOverlayWindow() {
        registerClass();
        int ex = WinApi.WS_EX_LAYERED | WinApi.WS_EX_TOPMOST | WinApi.WS_EX_NOACTIVATE
                | WinApi.WS_EX_TRANSPARENT | WinApi.WS_EX_TOOLWINDOW;
        Pointer h = WinApi.INSTANCE.CreateWindowExW(ex, CLASS, "", WinApi.WS_POPUP,
                0, 0, 1, 1, null, null, null, null);
        if (h == null || h == Pointer.NULL) {
            int err = com.sun.jna.platform.win32.Kernel32.INSTANCE.GetLastError();
            System.err.println("[overlay] CreateWindowExW failed, GetLastError=" + err);
        }
        return h;
    }

    /** window-class proc (STATIC-like, does nothing) */
    private static final WinApi.WNDPROC WNDPROC = (hwnd, msg, wParam, lParam) ->
            WinApi.INSTANCE.DefWindowProcW(hwnd, msg, wParam, lParam);

    private void registerClass() {
        try {
            WinApi.WNDCLASSEX wc = new WinApi.WNDCLASSEX();
            wc.hInstance = null;
            wc.lpfnWndProc = WNDPROC;
            wc.lpszClassName = CLASS;
            wc.cbSize = (int) wc.size();
            wc.hCursor = null;
            wc.hbrBackground = null;
            int atom = WinApi.INSTANCE.RegisterClassExW(wc);
            if (atom == 0) {
                int err = com.sun.jna.platform.win32.Kernel32.INSTANCE.GetLastError();
                // 1410 = ERROR_CLASS_ALREADY_EXISTS -> fine
                if (err != 1410) {
                    System.err.println("[overlay] RegisterClassExW atom=0 GetLastError=" + err);
                }
            }
        } catch (Throwable t) {
            System.err.println("[overlay] registerClass failed: " + t);
        }
    }

    private void applyStyle() {
        if (hwnd == null || hwnd == Pointer.NULL) {
            return;
        }
        long ex = WinApi.INSTANCE.GetWindowLongPtrW(hwnd, WinApi.GWL_EXSTYLE);
        long needed = WinApi.WS_EX_LAYERED | WinApi.WS_EX_TOPMOST | WinApi.WS_EX_NOACTIVATE
                | WinApi.WS_EX_TRANSPARENT | WinApi.WS_EX_TOOLWINDOW;
        if ((ex & needed) != needed) {
            WinApi.INSTANCE.SetWindowLongPtrW(hwnd, WinApi.GWL_EXSTYLE, ex | needed);
        }
    }

    /**
     * Build a premultiplied ARGB surface with a pink border and a transparent
     * interior, then upload it to the layered window.
     */
    private boolean paint(Rect rect) {
        int w = rect.width();
        int h = rect.height();
        if (w <= 0 || h <= 0) {
            return false;
        }

        Pointer screenDc = WinApi.INSTANCE.GetDC(null);
        Pointer memDc = WinApi.GDI.CreateCompatibleDC(screenDc);
        Pointer dib = null;
        Pointer old = null;
        try {
            BITMAPINFO bmi = new BITMAPINFO();
            bmi.bmiHeader.biSize = (int) new BITMAPINFOHEADER().size();
            bmi.bmiHeader.biWidth = w;
            bmi.bmiHeader.biHeight = -h; // top-down
            bmi.bmiHeader.biPlanes = 1;
            bmi.bmiHeader.biBitCount = 32;
            bmi.bmiHeader.biCompression = 0; // BI_RGB
            bmi.write();

            PointerByReference bits = new PointerByReference();
            dib = WinApi.GDI.CreateDIBSection(memDc, bmi.getPointer(), 0, bits, null, 0);
            if (dib == null || dib == Pointer.NULL) {
                return false;
            }
            old = WinApi.GDI.SelectObject(memDc, dib);

            Memory pixels = new Memory((long) w * h * 4);
            pixels.clear();
            byte[] buf = new byte[w * h * 4];
            int border = Math.min(BORDER, Math.max(1, Math.min(w, h) / 2));
            for (int y = 0; y < h; y++) {
                boolean edgeRow = y < border || y >= h - border;
                for (int x = 0; x < w; x++) {
                    boolean edgeCol = x < border || x >= w - border;
                    if (!edgeRow && !edgeCol) {
                        continue; // transparent interior
                    }
                    int i = (y * w + x) * 4;
                    // premultiplied BGRA, alpha = 255
                    buf[i] = (byte) FRAME_B;
                    buf[i + 1] = (byte) FRAME_G;
                    buf[i + 2] = (byte) FRAME_R;
                    buf[i + 3] = OPAQUE;
                }
            }
            pixels.write(0, buf, 0, buf.length);
            bits.getValue().write(0, buf, 0, buf.length);

            POINT dst = new POINT(rect.x(), rect.y());
            POINT size = new POINT(w, h);
            POINT src = new POINT(0, 0);
            BLENDFUNCTION blend = new BLENDFUNCTION();
            blend.BlendOp = (byte) WinApi.AC_SRC_OVER;
            blend.BlendFlags = 0;
            blend.SourceConstantAlpha = OPAQUE;
            blend.AlphaFormat = (byte) WinApi.AC_SRC_ALPHA;
            blend.write();

            return WinApi.INSTANCE.UpdateLayeredWindow(hwnd, screenDc, dst, size, memDc, src,
                    0, blend.getPointer(), 2 /* ULW_ALPHA */);
        } finally {
            if (old != null) {
                WinApi.GDI.SelectObject(memDc, old);
            }
            if (dib != null) {
                WinApi.GDI.DeleteObject(dib);
            }
            if (memDc != null) {
                WinApi.GDI.DeleteDC(memDc);
            }
            if (screenDc != null) {
                WinApi.INSTANCE.ReleaseDC(null, screenDc);
            }
        }
    }

    /** 40-byte Win32 BITMAPINFOHEADER. */
    public static class BITMAPINFOHEADER extends Structure {
        public int biSize;
        public int biWidth;
        public int biHeight;
        public short biPlanes;
        public short biBitCount;
        public int biCompression;
        public int biSizeImage;
        public int biXPelsPerMeter;
        public int biYPelsPerMeter;
        public int biClrUsed;
        public int biClrImportant;

        @Override
        protected List<String> getFieldOrder() {
            return List.of("biSize", "biWidth", "biHeight", "biPlanes", "biBitCount",
                    "biCompression", "biSizeImage", "biXPelsPerMeter", "biYPelsPerMeter",
                    "biClrUsed", "biClrImportant");
        }
    }

    public static class BITMAPINFO extends Structure {
        public BITMAPINFOHEADER bmiHeader = new BITMAPINFOHEADER();
        public int[] bmiColors = new int[1];

        @Override
        protected List<String> getFieldOrder() {
            return List.of("bmiHeader", "bmiColors");
        }
    }

    public static class BLENDFUNCTION extends Structure {
        public byte BlendOp;
        public byte BlendFlags;
        public byte SourceConstantAlpha;
        public byte AlphaFormat;

        @Override
        protected List<String> getFieldOrder() {
            return List.of("BlendOp", "BlendFlags", "SourceConstantAlpha", "AlphaFormat");
        }
    }
}
