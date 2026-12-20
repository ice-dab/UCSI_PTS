package org.ucsiUni.ui;

import org.junit.jupiter.api.Test;
import org.ucsiUni.ui.screen.Screens;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.JDialog;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class FleetFormScrollTest {

    private static Component byName(Component c, String name) {
        if (name.equals(c.getAccessibleContext().getAccessibleName()) && c.isShowing() && !(c instanceof javax.swing.JLabel)) {
            return c;
        }
        if (c instanceof Container k) {
            for (Component child : k.getComponents()) {
                Component hit = byName(child, name);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return null;
    }

    private static Rectangle inView(JScrollPane pane, Component c) {
        return SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), pane.getViewport().getView());
    }

    /** Opens the real private dialog on the EDT, runs checks on the EDT, always disposes. */
    private static void withDialog(String method, String title, java.util.function.Consumer<JDialog> checks)
            throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        Theme.apply(Theme.Mode.LIGHT);
        Method m = Screens.class.getDeclaredMethod(method,
                Screens.Ctx.class, Component.class,
                method.equals("showVehicleForm") ? org.ucsiUni.core.model.TransportVehicle.class
                        : org.ucsiUni.core.model.Route.class,
                Runnable.class);
        m.setAccessible(true);
        SwingUtilities.invokeLater(() -> {
            try {
                m.invoke(null, null, null, null, null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        AtomicReference<JDialog> found = new AtomicReference<>();
        for (int i = 0; i < 100 && found.get() == null; i++) {
            Thread.sleep(50);
            for (Window w : Window.getWindows()) {
                if (w instanceof JDialog d && d.isShowing() && title.equals(d.getTitle())) {
                    found.set(d);
                }
            }
        }
        assertNotNull(found.get(), title + " dialog did not open");
        try {
            SwingUtilities.invokeAndWait(() -> checks.accept(found.get()));
        } finally {
            SwingUtilities.invokeAndWait(() -> found.get().dispose());
        }
    }

    private static void checkScrolls(JDialog d, String first, String last) {
        Component firstField = byName(d.getContentPane(), first);
        assertNotNull(firstField, first);
        JScrollPane pane = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, firstField);
        assertNotNull(pane, first + " must sit inside a JScrollPane");

        d.setSize(560, 360);
        d.validate();
        assertTrue(pane.getVerticalScrollBar().isShowing(), "vertical scrollbar visible when short");
        pane.getVerticalScrollBar().setValue(pane.getVerticalScrollBar().getMaximum());
        d.validate();
        Component lastField = byName(d.getContentPane(), last);
        assertNotNull(lastField, last);
        Rectangle visible = pane.getViewport().getViewRect();
        assertTrue(visible.contains(inView(pane, lastField)), last + " reachable at scroll max");

        for (String button : new String[] {"Cancel", null}) {
            Component b = button != null ? byName(d.getContentPane(), button) : primary(d);
            assertNotNull(b);
            assertNull(SwingUtilities.getAncestorOfClass(JScrollPane.class, b), "button outside scroll");
            Rectangle r = SwingUtilities.convertRectangle(b.getParent(), b.getBounds(), d.getContentPane());
            assertTrue(d.getContentPane().getBounds().contains(0, 0)
                    && r.y >= 0 && r.y + r.height <= d.getContentPane().getHeight(), "button visible");
        }
    }

    private static void assertNull(Object o, String msg) {
        org.junit.jupiter.api.Assertions.assertNull(o, msg);
    }

    private static Component primary(JDialog d) {
        Component c = byName(d.getContentPane(), "Create vehicle");
        return c != null ? c : byName(d.getContentPane(), "Create route");
    }

    @Test
    void vehicleDialogScrollsAndKeepsButtonsPinned() throws Exception {
        withDialog("showVehicleForm", "Add vehicle", d -> checkScrolls(d, "Vehicle name", "Fuel type"));
    }

    @Test
    void routeDialogScrollsAndKeepsButtonsPinned() throws Exception {
        withDialog("showRouteForm", "Add route", d -> checkScrolls(d, "Distance (km)", "Remove selected stop"));
    }

    @Test
    void fitCapsOversizedAndKeepsSmallRequest() throws Exception {
        Method fit = Screens.class.getDeclaredMethod("fit", Window.class, int.class, int.class);
        fit.setAccessible(true);
        assertEquals(new Dimension(100, 100), fit.invoke(null, null, 100, 100));
        if (GraphicsEnvironment.isHeadless()) {
            return; // no screen to measure; helper must simply not crash
        }
        Dimension big = (Dimension) fit.invoke(null, null, 9000, 9000);
        var cfg = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice()
                .getDefaultConfiguration();
        Insets in = Toolkit.getDefaultToolkit().getScreenInsets(cfg);
        Rectangle b = cfg.getBounds();
        assertTrue(big.height <= b.height - in.top - in.bottom, "height capped to usable area");
        assertTrue(big.width <= b.width - in.left - in.right, "width capped to usable area");
    }
}
