package com.qa.record.win;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinDef.POINT;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.win32.StdCallLibrary;

/**
 * Extends the win-at-robot native surface with the Win32 functions a UI
 * inspector needs and the library does not already expose: cursor position,
 * window-under-point hit-testing, client<->screen mapping and layered-window
 * drawing (used by the pink overlay).
 */
public interface WinApi extends StdCallLibrary {

    WinApi INSTANCE = Native.load("user32", WinApi.class);
    WinApi GDI = Native.load("gdi32", WinApi.class);

    // --- cursor / hit-test -------------------------------------------------
    boolean GetCursorPos(POINT p);
    short GetAsyncKeyState(int vKey);
    Pointer WindowFromPoint(POINT.ByValue pt);
    Pointer ChildWindowFromPoint(Pointer hwndParent, POINT.ByValue pt);
    Pointer GetAncestor(Pointer hwnd, int flags);
    boolean GetClientRect(Pointer hwnd, RECT r);
    boolean ClientToScreen(Pointer hwnd, POINT pt);
    boolean ScreenToClient(Pointer hwnd, POINT pt);
    int GetDlgCtrlID(Pointer hwnd);
    long GetWindowLongPtrW(Pointer hwnd, int index);
    int GetWindowLongW(Pointer hwnd, int index);

    // --- enumeration ------------------------------------------------------
    interface WNDENUMPROC extends StdCallLibrary.StdCallCallback {
        boolean callback(Pointer hWnd, Pointer lParam);
    }

    boolean EnumWindows(WNDENUMPROC lpEnumFunc, Pointer lParam);
    boolean EnumChildWindows(Pointer hwndParent, WNDENUMPROC lpEnumFunc, Pointer lParam);

    // --- window class registration (needed for the overlay in non-GUI threads) ---
    interface WNDPROC extends StdCallLibrary.StdCallCallback {
        Pointer callback(Pointer hwnd, int msg, Pointer wParam, Pointer lParam);
    }

    int RegisterClassExW(WNDCLASSEX wc);
    Pointer DefWindowProcW(Pointer hwnd, int msg, Pointer wParam, Pointer lParam);

    // --- window geometry / visibility ------------------------------------
    boolean GetWindowRect(Pointer hwnd, RECT r);
    boolean IsWindowVisible(Pointer hwnd);
    boolean IsWindowEnabled(Pointer hwnd);
    int GetWindowTextW(Pointer hwnd, char[] buf, int nMax);
    int GetWindowTextLengthW(Pointer hwnd);
    int GetClassNameW(Pointer hwnd, char[] buf, int nMax);
    long GetWindowThreadProcessId(Pointer hwnd, com.sun.jna.ptr.IntByReference pid);
    Pointer GetParent(Pointer hwnd);

    // --- layered overlay window -------------------------------------------
    Pointer CreateWindowExW(int ex, String className, String title, int style,
                            int x, int y, int w, int h, Pointer parent, Pointer menu,
                            Pointer instance, Pointer param);
    boolean MoveWindow(Pointer hwnd, int x, int y, int w, int h, boolean repaint);
    boolean DestroyWindow(Pointer hwnd);
    long SetWindowLongPtrW(Pointer hwnd, int index, long value);
    Pointer SetParent(Pointer hwnd, Pointer parent);
    boolean SetLayeredWindowAttributes(Pointer hwnd, int colorKey, byte alpha, int flags);
    boolean ShowWindow(Pointer hwnd, int cmd);
    boolean UpdateLayeredWindow(Pointer hwnd, Pointer hdcDst, POINT pptDst, POINT psize,
                                Pointer hdcSrc, POINT pptSrc, int crKey, Pointer blend, int flags);
    Pointer GetDC(Pointer hwnd);
    int ReleaseDC(Pointer hwnd, Pointer hdc);

    // gdi32
    Pointer CreateCompatibleDC(Pointer hdc);
    Pointer CreateCompatibleBitmap(Pointer hdc, int w, int h);
    Pointer CreateDIBSection(Pointer hdc, Pointer bmi, int usage,
                             com.sun.jna.ptr.PointerByReference bits, Pointer section, int offset);
    Pointer SelectObject(Pointer hdc, Pointer obj);
    boolean DeleteDC(Pointer hdc);
    boolean DeleteObject(Pointer obj);

    // layered-window update flags
    int AC_SRC_OVER = 0x00;
    int AC_SRC_ALPHA = 0x01;

    // style / ex-style constants
    int WS_POPUP  = 0x80000000;
    int WS_LAYERED = 0x00080000;
    int WS_EX_LAYERED = 0x00080000;
    int WS_EX_TRANSPARENT = 0x00000020;
    int WS_EX_TOOLWINDOW = 0x00000080;
    int WS_EX_NOACTIVATE = 0x08000000;
    int WS_EX_TOPMOST = 0x00000008;

    int SW_SHOWNA = 8;
    int LWA_ALPHA = 0x2;

    int GA_ROOT = 2;
    int GWL_EXSTYLE = -20;

    // --- Win32 WNDCLASSEX structure (JNA WinDef lacks it) -----------------
    final class WNDCLASSEX extends com.sun.jna.Structure {
        public int cbSize;
        public int style;
        public WNDPROC lpfnWndProc;
        public int cbClsExtra;
        public int cbWndExtra;
        public Pointer hInstance;
        public Pointer hIcon;
        public Pointer hCursor;
        public Pointer hbrBackground;
        public String lpszMenuName;
        public String lpszClassName;
        public Pointer hIconSm;

        @Override
        protected java.util.List<String> getFieldOrder() {
            return java.util.List.of("cbSize", "style", "lpfnWndProc", "cbClsExtra", "cbWndExtra",
                    "hInstance", "hIcon", "hCursor", "hbrBackground", "lpszMenuName",
                    "lpszClassName", "hIconSm");
        }
    }
}
