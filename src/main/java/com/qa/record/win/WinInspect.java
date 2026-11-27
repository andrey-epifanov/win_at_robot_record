package com.qa.record.win;

import com.qa.record.model.InspectElement;
import com.qa.record.model.Rect;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinDef.POINT;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.ptr.IntByReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Native bridge that maps a screen cursor position to the deepest visible Win32
 * control (WindowFromPoint + ChildWindowFromPoint walk), builds a shallow
 * {@link InspectElement} from it, and can expand a full, bounded element tree
 * rooted at a top-level window (used by the Inspect-style tree view).
 */
public final class WinInspect {

    private static final Logger log = LoggerFactory.getLogger(WinInspect.class);

    private static final int MAX_TREE_DEPTH = 8;

    private WinInspect() {
    }

    /** The Win32 control under the given screen point, or {@code null} if none. */
    public static InspectElement hitTest(long screenX, long screenY) {
        POINT.ByValue pt = new POINT.ByValue();
        pt.x = (int) screenX;
        pt.y = (int) screenY;
        Pointer top = WinApi.INSTANCE.WindowFromPoint(pt);
        if (top == null || top == Pointer.NULL) {
            return null;
        }
        Pointer hwnd = deepestChild(top, pt);
        return describe(hwnd);
    }

    /** Walk ChildWindowFromPoint down to the deepest control at the point. */
    private static Pointer deepestChild(Pointer top, POINT.ByValue pt) {
        Pointer cur = top;
        int guard = 0;
        while (cur != null && cur != Pointer.NULL && guard++ < 64) {
            Pointer child = WinApi.INSTANCE.ChildWindowFromPoint(cur, pt);
            if (child == null || child == Pointer.NULL || child.equals(cur)) {
                break;
            }
            cur = child;
        }
        return cur;
    }

    /**
     * Describe one element (shallow: no children).  Safe against recursion; the
     * caller builds the tree with {@link #buildTree} where a visited-set and a
     * depth bound prevent cycles.
     */
    public static InspectElement describe(Pointer hwnd) {
        if (hwnd == null || hwnd == Pointer.NULL) {
            return null;
        }
        RECT r = new RECT();
        WinApi.INSTANCE.GetWindowRect(hwnd, r);
        Rect rect = new Rect(r.left, r.top, r.right - r.left, r.bottom - r.top);
        long hw = Pointer.nativeValue(hwnd);
        long pid = pidOf(hwnd);
        String cls = classNameOf(hwnd);
        String text = textOf(hwnd);
        boolean visible = WinApi.INSTANCE.IsWindowVisible(hwnd);
        boolean enabled = WinApi.INSTANCE.IsWindowEnabled(hwnd);
        return new InspectElement(InspectElement.Source.HWND, hw, pid, cls, text,
                rect, visible, enabled, List.of());
    }

    /**
     * Build a full, bounded element tree rooted at {@code rootHwnd}.  Children are
     * loaded recursively up to {@value #MAX_TREE_DEPTH} levels and guarded against
     * HWND cycles.  Returns {@code null} for an invalid root.
     */
    public static InspectElement buildTree(Pointer rootHwnd) {
        if (rootHwnd == null || rootHwnd == Pointer.NULL) {
            return null;
        }
        return buildTree(rootHwnd, 0, new HashSet<>());
    }

    private static InspectElement buildTree(Pointer hwnd, int depth, Set<Long> visited) {
        if (hwnd == null || hwnd == Pointer.NULL || depth > MAX_TREE_DEPTH) {
            return null;
        }
        long hw = Pointer.nativeValue(hwnd);
        if (!visited.add(hw)) {
            return null; // cycle guard
        }
        InspectElement node = describe(hwnd);
        if (node == null) {
            return null;
        }
        List<InspectElement> kids = new ArrayList<>();
        for (Pointer child : childHwnds(hwnd)) {
            InspectElement k = buildTree(child, depth + 1, visited);
            if (k != null) {
                kids.add(k);
            }
        }
        return new InspectElement(node.source(), node.hwnd(), node.pid(), node.className(),
                node.text(), node.locator(), node.rect(), node.visible(), node.enabled(), kids);
    }

    /** All direct child HWNDs of {@code hwnd}, shallow-described. */
    public static List<InspectElement> childrenOf(Pointer hwnd) {
        List<InspectElement> out = new ArrayList<>();
        for (Pointer child : childHwnds(hwnd)) {
            InspectElement e = describe(child);
            if (e != null) {
                out.add(e);
            }
        }
        return out;
    }

    private static List<Pointer> childHwnds(Pointer hwnd) {
        final List<Pointer> out = new ArrayList<>();
        WinApi.INSTANCE.EnumChildWindows(hwnd, (child, lparam) -> {
            out.add(child);
            return true;
        }, Pointer.NULL);
        return out;
    }

    /** All top-level (root) windows in the system, described as elements. */
    public static List<InspectElement> topWindows() {
        final List<InspectElement> out = new ArrayList<>();
        WinApi.INSTANCE.EnumWindows((hwnd, lparam) -> {
            InspectElement e = describe(hwnd);
            if (e != null) {
                out.add(e);
            }
            return true;
        }, Pointer.NULL);
        return out;
    }

    /**
     * The top-level ancestor (root) HWND of {@code hwnd}, or {@code hwnd} itself
     * if it already is a root.  Returns {@code Pointer.NULL} if unavailable.
     */
    public static Pointer rootOf(Pointer hwnd) {
        if (hwnd == null || hwnd == Pointer.NULL) {
            return hwnd;
        }
        Pointer root = WinApi.INSTANCE.GetAncestor(hwnd, WinApi.GA_ROOT);
        if (root == null || root == Pointer.NULL) {
            return hwnd;
        }
        return root;
    }

    /** A stable key identifying the owning window of {@code hwnd} (HWND address as hex). */
    public static String windowKey(Pointer hwnd) {
        Pointer root = hwnd == null ? null : rootOf(hwnd);
        if (root == null || root == Pointer.NULL) {
            return hwnd == null ? "" : Long.toHexString(Pointer.nativeValue(hwnd));
        }
        return Long.toHexString(Pointer.nativeValue(root));
    }

    /** Human-readable owning-window title of {@code hwnd}. */
    public static String windowTitle(Pointer hwnd) {
        Pointer root = hwnd == null ? null : rootOf(hwnd);
        if (root == null || root == Pointer.NULL) {
            return "";
        }
        return textOf(root);
    }

    /** Human-readable owning-window title for an element whose HWND field holds the handle. */
    public static String windowTitle(InspectElement el) {
        if (el == null || el.hwnd() == 0) {
            return "";
        }
        return windowTitle(new Pointer(el.hwnd()));
    }

    /** Human-readable owning-window key for an element whose HWND field holds the handle. */
    public static String windowKey(InspectElement el) {
        if (el == null || el.hwnd() == 0) {
            return "";
        }
        return windowKey(new Pointer(el.hwnd()));
    }

    /**
     * Find the top-level (root) window that owns the given element.
     *
     * <p>Resolution order:
     * <ol>
     *   <li>if the element has a non-zero HWND, use {@code GetAncestor(GA_ROOT)};</li>
     *   <li>otherwise, if the element has a valid screen rectangle, scan the
     *       top-level windows and pick the smallest one whose bounds contain the
     *       element's center point (skipping zero-size/implicit windows).</li>
     * </ol>
     * Returns {@code null} if no owning window is found.
     */
    public static InspectElement windowForElement(InspectElement el) {
        if (el == null) {
            log.debug("windowForElement(null) -> null (no element)");
            return null;
        }
        if (el.hwnd() != 0) {
            Pointer root = rootOf(new Pointer(el.hwnd()));
            if (root != null && root != Pointer.NULL) {
                InspectElement w = describe(root);
                log.debug("windowForElement: element hwnd=0x{} -> root window hwnd=0x{}",
                        Long.toHexString(el.hwnd()), Long.toHexString(Pointer.nativeValue(root)));
                return w;
            }
        }
        Rect r = el.rect();
        if (r == null || !r.valid()) {
            log.debug("windowForElement: element has no valid rect -> null");
            return null;
        }
        int cx = r.x() + r.width() / 2;
        int cy = r.y() + r.height() / 2;
        InspectElement best = null;
        long bestArea = Long.MAX_VALUE;
        for (InspectElement top : topWindows()) {
            Rect tr = top.rect();
            if (tr == null || !tr.valid()) {
                continue;
            }
            // smallest window containing the element centre
            if (cx >= tr.x() && cx <= tr.right() && cy >= tr.y() && cy <= tr.bottom()) {
                long area = (long) tr.width() * tr.height();
                if (area < bestArea) {
                    bestArea = area;
                    best = top;
                }
            }
        }
        log.debug("windowForElement: centre=({},{}) -> {}", cx, cy,
                best == null ? "null" : best.summary());
        return best;
    }

    /**
     * Find the top-level window that owns a screenshot region (element rect).
     *
     * <p>The element whose rectangle is the screenshot (or its bounds) is matched
     * to a top-level window by {@link #windowForElement}.
     */
    public static InspectElement windowForScreenshot(Rect region) {
        if (region == null || !region.valid()) {
            log.debug("windowForScreenshot(null/invalid rect) -> null");
            return null;
        }
        InspectElement probe = new InspectElement(InspectElement.Source.OCR_IMAGE, 0, 0,
                "", "", region, true, true, List.of());
        InspectElement w = windowForElement(probe);
        log.debug("windowForScreenshot({}) -> {}", region, w == null ? "null" : w.summary());
        return w;
    }

    /** Approximate UIA/MSAA control type from the Win32 window class name. */
    public static String controlType(String className) {
        if (className == null || className.isEmpty()) {
            return "Custom";
        }
        String c = className.toLowerCase();
        if (c.contains("button")) return "Button";
        if (c.contains("edit") || c.contains("richedit")) return "Edit";
        if (c.contains("combobox")) return "ComboBox";
        if (c.contains("static")) return "Text";
        if (c.contains("listbox")) return "List";
        if (c.contains("listview")) return "List";
        if (c.contains("treeview")) return "Tree";
        if (c.contains("scrollbar")) return "ScrollBar";
        if (c.contains("progress") || c.contains("msctls_progress")) return "ProgressBar";
        if (c.contains("slider")) return "Slider";
        if (c.contains("tab")) return "TabItem";
        if (c.contains("checkbox")) return "CheckBox";
        if (c.contains("radio")) return "RadioButton";
        if (c.contains("menu")) return "MenuItem";
        if (c.contains("toolbar")) return "ToolBar";
        if (c.contains("status")) return "StatusBar";
        if (c.startsWith("#32770")) return "Window";
        if (c.startsWith("#32768")) return "Menu";
        return className;
    }

    private static long pidOf(Pointer hwnd) {
        IntByReference pid = new IntByReference();
        WinApi.INSTANCE.GetWindowThreadProcessId(hwnd, pid);
        return pid.getValue() & 0xFFFFFFFFL;
    }

    private static String classNameOf(Pointer hwnd) {
        char[] buf = new char[256];
        int n = WinApi.INSTANCE.GetClassNameW(hwnd, buf, buf.length);
        return n > 0 ? new String(buf, 0, n) : "";
    }

    private static String textOf(Pointer hwnd) {
        int len = WinApi.INSTANCE.GetWindowTextLengthW(hwnd);
        if (len <= 0) {
            return "";
        }
        char[] buf = new char[len + 1];
        WinApi.INSTANCE.GetWindowTextW(hwnd, buf, buf.length);
        return new String(buf, 0, len);
    }
}
