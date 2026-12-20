package org.ucsiUni.ui.component;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** Small icon and paint helpers shared by every screen. */
public final class UiKit {

    private UiKit() {
    }

    public static Icon icon(String name) {
        return icon(name, Theme.ICON_SIZE);
    }

    public static Icon icon(String name, int size) {
        URL url = UiKit.class.getResource("/icons/" + name + ".svg");
        if (url == null) {
            return null;
        }
        try {
            // FlatSVGIcon(URL) keeps the SVG viewBox size; derive() applies the
            // requested pixel size so 18/20px slots never inflate the layout.
            return new FlatSVGIcon(url).derive(size, size);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public static Icon icon(String name, int size, java.awt.Color color) {
        Icon base = icon(name, size);
        if (base instanceof FlatSVGIcon svg) {
            try {
                return svg;
            } catch (RuntimeException ignored) {
                return base;
            }
        }
        return base;
    }

    public static JLabel iconLabel(String name, String accessibleName) {
        JLabel label = new JLabel(icon(name, 18));
        label.getAccessibleContext().setAccessibleName(accessibleName);
        return label;
    }

    /** Filled accent circle with onAccent initials, 36px (UI-NOTES top-bar chip). */
    public static JPanel avatar(String initials) {
        Theme theme = Theme.current();
        String text = initials == null || initials.isBlank() ? "?" : initials.trim();
        JPanel panel = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(theme.accent);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.dispose();
                super.paintComponent(graphics);
            }
        };
        panel.setOpaque(false);
        panel.setPreferredSize(new Dimension(Theme.AVATAR_SIZE, Theme.AVATAR_SIZE));
        panel.setMinimumSize(new Dimension(Theme.AVATAR_SIZE, Theme.AVATAR_SIZE));
        panel.setMaximumSize(new Dimension(Theme.AVATAR_SIZE, Theme.AVATAR_SIZE));
        JLabel label = new JLabel(text, JLabel.CENTER);
        label.setFont(Theme.UiFonts.avatar());
        label.setForeground(theme.onAccent);
        label.getAccessibleContext().setAccessibleName(text);
        FontMetrics metrics = label.getFontMetrics(label.getFont());
        int natural = metrics.stringWidth(text) + Theme.SP_16;
        if (natural > Theme.AVATAR_SIZE) {
            panel.setPreferredSize(new Dimension(natural, Theme.AVATAR_SIZE));
            panel.setMaximumSize(new Dimension(natural, Theme.AVATAR_SIZE));
        }
        panel.add(label, BorderLayout.CENTER);
        return panel;
    }

    private static javax.accessibility.AccessibleContext netAccessible(JLabel label, String name) {
        label.getAccessibleContext().setAccessibleName(name);
        return label.getAccessibleContext();
    }

    public static JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.UiFonts.body());
        label.setForeground(Theme.current().text);
        return label;
    }

    public static JLabel labelSecondary(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.UiFonts.body());
        label.setForeground(Theme.current().textSecondary);
        return label;
    }

    public static JLabel caption(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.UiFonts.caption());
        label.setForeground(Theme.current().textSecondary);
        return label;
    }

    public static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.UiFonts.cardTitle());
        label.setForeground(Theme.current().text);
        return label;
    }

    public static JLabel pageTitle(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.UiFonts.pageTitle());
        label.setForeground(Theme.current().text);
        return label;
    }

    public static JPanel verticalBox(Component... components) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        for (Component component : components) {
            panel.add(component);
            panel.add(Box.createVerticalStrut(Theme.SP_8));
        }
        if (panel.getComponentCount() > 0) {
            panel.remove(panel.getComponentCount() - 1);
        }
        for (int i = 0; i < panel.getComponentCount(); i++) {
            ((javax.swing.JComponent) panel.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        return panel;
    }

    public static JPanel horizontalBox(Component... components) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.X_AXIS));
        panel.setOpaque(false);
        for (Component component : components) {
            panel.add(component);
            panel.add(Box.createHorizontalStrut(Theme.SP_8));
        }
        if (panel.getComponentCount() > 0) {
            panel.remove(panel.getComponentCount() - 1);
        }
        return panel;
    }

    public static Dimension strut(int width, int height) {
        return new Dimension(width, height);
    }

    /** Finds the nearest ancestor window for toast placement, or null headless. */
    public static Window windowOf(Component component) {
        if (component == null) {
            return null;
        }
        return SwingUtilities.windowForComponent(component);
    }

    public static List<Component> list(Component... components) {
        List<Component> list = new ArrayList<>();
        for (Component component : components) {
            if (component != null) {
                list.add(component);
            }
        }
        return list;
    }

    public static JPanel borderPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(Theme.SP_12, Theme.SP_12, Theme.SP_12, Theme.SP_12));
        return panel;
    }
}
