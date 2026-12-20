package org.ucsiUni.ui.component;

import org.ucsiUni.core.model.VehicleStatus;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** Pill badges (22px high, text + colour, never colour alone). Tones live in Theme.Tone. */
public final class Pills {

    private Pills() {
    }

    public static JPanel status(VehicleStatus status) {
        if (status == null) {
            return tone("Unknown", Theme.Tone.NEUTRAL);
        }
        return switch (status) {
            case IN_SERVICE -> tone("In service", Theme.Tone.OK);
            case IDLE -> tone("Idle", Theme.Tone.NEUTRAL);
            case MAINTENANCE -> tone("Maintenance", Theme.Tone.WARN);
            case CHARGING -> tone("Charging", Theme.Tone.WARN);
            default -> tone(status.name(), Theme.Tone.NEUTRAL);
        };
    }

    public static JPanel statusText(String rawStatus) {
        if (rawStatus == null) {
            return status(null);
        }
        String base = rawStatus;
        String suffix = "";
        int batteryStart = rawStatus.indexOf("(Battery");
        if (batteryStart >= 0) {
            base = rawStatus.substring(0, batteryStart).trim();
            suffix = rawStatus.substring(batteryStart).trim();
        }
        VehicleStatus parsed = null;
        try {
            parsed = VehicleStatus.valueOf(base.trim());
        } catch (IllegalArgumentException ignored) {
            parsed = null;
        }
        JPanel pill = status(parsed);
        if (!suffix.isBlank()) {
            JLabel label = (JLabel) pill.getComponent(0);
            label.setText(label.getText() + " " + suffix);
            label.getAccessibleContext().setAccessibleName(label.getText());
            fit(pill, label);
        }
        return pill;
    }

    public static JPanel neutral(String text) {
        return tone(text, Theme.Tone.NEUTRAL);
    }

    public static JPanel success(String text) {
        return tone(text, Theme.Tone.OK);
    }

    public static JPanel warning(String text) {
        return tone(text, Theme.Tone.WARN);
    }

    public static JPanel error(String text) {
        return tone(text, Theme.Tone.ERR);
    }

    public static JPanel info(String text) {
        return tone(text, Theme.Tone.INFO);
    }

    /** Pill coloured by keyword (same rules as the design's status_kind). */
    public static JPanel auto(String text) {
        return tone(text, Theme.toneOf(text));
    }

    public static JPanel tone(String text, Theme.Tone tone) {
        Theme theme = Theme.current();
        return pill(text, theme.toneBg(tone), theme.toneFg(tone));
    }

    public static JPanel pill(String text, Color bg, Color fg) {
        JPanel panel = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
            }
        };
        panel.setOpaque(false);
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(Theme.UiFonts.captionBold());
        label.setForeground(fg);
        label.getAccessibleContext().setAccessibleName(text);
        panel.add(label, BorderLayout.CENTER);
        fit(panel, label);
        return panel;
    }

    private static void fit(JPanel panel, JLabel label) {
        FontMetrics metrics = label.getFontMetrics(label.getFont());
        int width = metrics.stringWidth(label.getText()) + 18;
        panel.setPreferredSize(new Dimension(width, 22));
        panel.setMinimumSize(new Dimension(width, 22));
        panel.setMaximumSize(new Dimension(width, 22));
    }

    /** Pill as a plain JLabel (sidebar badge, inline use). */
    public static JLabel label(String text, Theme.Tone tone, int fontSize) {
        Theme theme = Theme.current();
        Color bg = theme.toneBg(tone);
        JLabel label = new JLabel(text, SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(graphics);
            }
        };
        label.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, fontSize));
        label.setForeground(theme.toneFg(tone));
        label.setBorder(new EmptyBorder(3, 9, 3, 9));
        label.getAccessibleContext().setAccessibleName(text);
        return label;
    }
}
