package com.qa.record.inspector;

import com.qa.record.model.InspectElement;
import com.qa.record.model.Rect;
import com.qa.record.win.WinInspect;
import com.sun.jna.Pointer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Live check of the native inspector against the running project_34
 * (DiasoftClient) window.  Requires the app to be running; otherwise the test
 * reports the target window could not be found (but still exercises the Win32
 * enumeration path).
 */
class InspectorOnProject34Test {

    private static final String TITLE_FRAGMENT = "Клиент версии";

    @Test
    void enumeratesTopLevelWindows() {
        List<InspectElement> tops = WinInspect.topWindows();
        assertNotNull(tops);
        assertFalse(tops.isEmpty(), "no top-level windows enumerated - Win32 not accessible?");

        InspectElement target = null;
        for (InspectElement e : tops) {
            if (e.text() != null && e.text().contains(TITLE_FRAGMENT)) {
                target = e;
                break;
            }
        }
        assertNotNull(target, "DiasoftClient window (title contains '" + TITLE_FRAGMENT
                + "') not found - is project_34 running?");

        // The main window must be HWND-backed, on-screen and have a valid rect.
        assertEquals(InspectElement.Source.HWND, target.source());
        assertTrue(target.hwnd() != 0, "main window has no HWND");
        assertTrue(target.rect().valid(), "main window rect is invalid");
        System.out.println("[project34] main window hwnd=0x" + Long.toHexString(target.hwnd())
                + " rect=" + target.rect() + " class=" + target.className());
    }

    @Test
    void buildTreeOnDiasoftWindow() {
        InspectElement target = findTarget();
        assertNotNull(target, "DiasoftClient window not found");
        Pointer root = new Pointer(target.hwnd());
        InspectElement tree = WinInspect.buildTree(root);
        assertNotNull(tree, "buildTree returned null for the registered root");
        // The root and its full subtree should be present (depth-bounded).
        assertSame(InspectElement.Source.HWND, tree.source());
        System.out.println("[project34] tree root " + tree.className()
                + " children=" + tree.children().size());
        // At least the header/panel child hierarchy should expose some children.
        assertFalse(tree.children().isEmpty(), "expected child controls under the DiasoftClient window");
    }

    @Test
    void controlTypeMapping() {
        // The custom-drawn toolbar/panels are NOT separate HWND, so hit-test on a
        // toolbar button returns a single window (not a child button).  Verify the
        // control-type classifier does not crash and yields something for static.
        assertEquals("Text", WinInspect.controlType("STATIC"));
        assertEquals("Button", WinInspect.controlType("TButton"));
        assertEquals("Edit", WinInspect.controlType("TEdit"));
        assertEquals("Window", WinInspect.controlType("#32770"));
    }

    private static InspectElement findTarget() {
        for (InspectElement e : WinInspect.topWindows()) {
            if (e.text() != null && e.text().contains(TITLE_FRAGMENT)) {
                return e;
            }
        }
        return null;
    }
}
