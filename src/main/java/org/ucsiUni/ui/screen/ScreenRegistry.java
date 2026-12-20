package org.ucsiUni.ui.screen;

import org.ucsiUni.ui.component.CardPanel;
import org.ucsiUni.ui.component.UiKit;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.JComponent;
import java.awt.BorderLayout;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class ScreenRegistry {

    private static final Map<String, Function<Screens.Ctx, JComponent>> PAGES = new ConcurrentHashMap<>();
    // Note: fixed class-name list; ceiling = three extra screen files. Add a name here for a fourth.
    private static final String[] PLUGIN_CLASSES = {
        "org.ucsiUni.ui.screen.AdminScreens",
        "org.ucsiUni.ui.screen.PassengerScreens",
        "org.ucsiUni.ui.screen.StudentScreens",
    };
    private static boolean installed;

    private ScreenRegistry() {
    }

    /** Replaces any previous factory for the key (nav keys: see AppShell.navFor). */
    public static void register(String key, Function<Screens.Ctx, JComponent> factory) {
        PAGES.put(key, factory);
    }

    /** Factory for the key, or null when no screen has been plugged in. */
    public static synchronized Function<Screens.Ctx, JComponent> page(String key) {
        install();
        return PAGES.get(key);
    }

    private static void install() {
        if (installed) {
            return;
        }
        installed = true;
        for (String name : PLUGIN_CLASSES) {
            try {
                Class.forName(name);
            } catch (ClassNotFoundException ignored) {
                // Not written yet.
            }
        }
    }

    /** Neutral stand-in for keys nobody has built yet. */
    static JComponent placeholder(String title, String subtitle) {
        CardPanel card = new CardPanel(Theme.current().surface);
        card.add(UiKit.labelSecondary("This screen is not available yet."), BorderLayout.CENTER);
        return Screens.page(title, subtitle, card);
    }
}
