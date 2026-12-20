package org.ucsiUni.ui.component;

import org.ucsiUni.ui.theme.Theme;

import javax.swing.Icon;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;

/** Token-backed buttons (design: 8px radius, 14px bold): primary, secondary, destructive, ghost icon. */
public final class Buttons {

    private Buttons() {
    }

    /** Filled with the role accent (navy admin, teal passenger, purple student). */
    public static JButton primary(String text) {
        Theme theme = Theme.current();
        JButton button = new JButton(text);
        style(button, theme.accent, theme.onAccent, theme.accentHover, null);
        return button;
    }

    /** White with a 1.5px accent outline and accent text. */
    public static JButton secondary(String text) {
        Theme theme = Theme.current();
        JButton button = new JButton(text);
        style(button, theme.surface, theme.accent, theme.accentSoft, theme.accent);
        return button;
    }

    /** White with a red outline and red text. */
    public static JButton destructive(String text) {
        Theme theme = Theme.current();
        JButton button = new JButton(text);
        style(button, theme.surface, theme.error, theme.errorBg, theme.danger);
        return button;
    }

    public static JButton ghostIcon(String iconName, String tooltip) {
        JButton button = new JButton(UiKit.icon(iconName, 20));
        Theme theme = Theme.current();
        style(button, theme.surface, theme.text, theme.rowHover, theme.border);
        button.putClientProperty("FlatLaf.style", "arc: 16; borderWidth: 1; focusWidth: 0; innerFocusWidth: 2; focusColor: " + Theme.css(theme.text) + "; margin: 4,4,4,4; borderColor: "
                + Theme.css(theme.border));
        button.setToolTipText(tooltip);
        button.getAccessibleContext().setAccessibleName(tooltip);
        button.setPreferredSize(new Dimension(36, 36));
        button.setMinimumSize(new Dimension(36, 36));
        button.setMaximumSize(new Dimension(36, 36));
        return button;
    }

    public static JButton iconButton(String iconName, String accessibleName) {
        return ghostIcon(iconName, accessibleName);
    }

    public static JButton actionIcon(String iconName, String accessibleName) {
        return ghostIcon(iconName, accessibleName);
    }

    public static void withIcon(JButton button, String iconName) {
        Icon icon = UiKit.icon(iconName, 18);
        button.setIcon(icon);
    }

    private static void style(JButton button, Color background, Color foreground, Color hoverBackground,
                              Color outline) {
        button.setFont(Theme.UiFonts.bodyBold());
        button.setBackground(background);
        button.setForeground(foreground);
        button.setOpaque(true);
        button.setFocusPainted(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // arc 16 = 8px radius; outline buttons draw a 1.5px border in the outline colour.
        button.putClientProperty("FlatLaf.style", "arc: 16; focusWidth: 0; innerFocusWidth: 2; focusColor: " + Theme.css(foreground) + "; margin: 9,18,9,18; "
                + (outline == null ? "borderWidth: 0" : "borderWidth: 1.5; borderColor: " + Theme.css(outline)));
        button.setBorderPainted(outline != null);
        Dimension natural = button.getPreferredSize();
        button.setPreferredSize(new Dimension(Math.max(64, natural.width), 40));
        button.setMinimumSize(new Dimension(64, 40));
        // Hover feedback uses tokens only.
        button.addChangeListener(event -> {
            if (!button.isEnabled()) {
                return;
            }
            button.setBackground(button.getModel().isPressed() || button.getModel().isRollover()
                    ? hoverBackground : background);
        });
    }
}
