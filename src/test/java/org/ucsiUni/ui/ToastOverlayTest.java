package org.ucsiUni.ui;

import org.junit.jupiter.api.Test;
import org.ucsiUni.ui.component.Toast;

import java.lang.reflect.Constructor;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regression: a toast glass pane must not swallow clicks (window froze after "Select a departure first"). */
class ToastOverlayTest {

    @Test
    void overlayOnlyHitsToastCards() throws Exception {
        System.setProperty("java.awt.headless", "true");
        Constructor<Toast.JOverlay> ctor = Toast.JOverlay.class.getDeclaredConstructor(java.awt.Window.class);
        ctor.setAccessible(true);
        Toast.JOverlay overlay = ctor.newInstance((java.awt.Window) null);
        overlay.setBounds(0, 0, 1280, 800);
        assertFalse(overlay.contains(100, 100), "empty overlay must let clicks through");
        Toast.ToastCard card = new Toast.ToastCard(Toast.Kind.WARNING, "Select a departure first.");
        overlay.addCard(card);
        assertTrue(overlay.contains(card.getX() + 5, card.getY() + 5), "toast card itself is clickable");
        assertFalse(overlay.contains(100, 100), "background still passes clicks through");
        overlay.removeCard(card);
        assertFalse(overlay.isVisible(), "overlay hides when no toast is left");
    }
}
