package org.ucsiUni.ui.component;

import org.ucsiUni.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.util.concurrent.atomic.AtomicBoolean;

/** Modal confirmations for destructive actions (delete, void, logout). */
public final class ConfirmDialog {

    private ConfirmDialog() {
    }

    public static boolean confirm(Component parent, String title, String message, String confirmLabel) {
        AtomicBoolean result = new AtomicBoolean(false);
        Window owner = UiKit.windowOf(parent);
        JDialog dialog = new JDialog(owner, title, JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Theme theme = Theme.current();

        JPanel surface = new RoundedPanel(theme.surface, Theme.CARD_RADIUS, theme.border);
        surface.setLayout(new BorderLayout(Theme.SP_16, Theme.SP_16));
        surface.setBorder(BorderFactory.createEmptyBorder(
                Theme.SP_24, Theme.SP_24, Theme.SP_24, Theme.SP_24));
        surface.setPreferredSize(new Dimension(440, 210));

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.SP_12, 0));
        header.setOpaque(false);
        Icon warning = UiKit.icon("warning", 24);
        JLabel iconLabel = new JLabel(warning);
        iconLabel.setForeground(theme.warning);
        iconLabel.getAccessibleContext().setAccessibleName("Warning");
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(Theme.UiFonts.cardTitle());
        titleLabel.setForeground(theme.text);
        header.add(iconLabel);
        header.add(titleLabel);

        JLabel body = new JLabel("<html>" + escape(message) + "</html>");
        body.setFont(Theme.UiFonts.body());
        body.setForeground(theme.text);

        JButton cancel = Buttons.secondary("Cancel");
        cancel.setPreferredSize(new Dimension(120, 40));
        JButton confirm = Buttons.destructive(confirmLabel);
        confirm.setPreferredSize(new Dimension(160, 40));
        confirm.getAccessibleContext().setAccessibleName(confirmLabel);
        cancel.getAccessibleContext().setAccessibleName("Cancel");

        confirm.addActionListener(event -> {
            result.set(true);
            dialog.dispose();
        });
        cancel.addActionListener(event -> dialog.dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SP_8, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(confirm);

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);
        content.add(header);
        content.add(Box.createVerticalStrut(Theme.SP_12));
        content.add(body);
        content.add(Box.createVerticalStrut(Theme.SP_24));
        content.add(buttons);

        for (int i = 0; i < content.getComponentCount(); i++) {
            ((javax.swing.JComponent) content.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        surface.add(content, BorderLayout.CENTER);
        dialog.setContentPane(surface);
        dialog.setResizable(false);
        dialog.pack();
        if (owner != null) {
            dialog.setLocationRelativeTo(owner);
        }
        Async.keyboard((JPanel) dialog.getContentPane(), confirm::doClick, cancel::doClick);
        dialog.setVisible(true);
        return result.get();
    }

    private static String escape(String text) {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Rounded surface primitive reused by cards, dialogs and toasts. */
    public static final class RoundedPanel extends JPanel {
        private final Color fill;
        private final int radius;
        private final Color borderColor;

        public RoundedPanel(Color fill, int radius, Color borderColor) {
            this.fill = fill;
            this.radius = radius;
            this.borderColor = borderColor;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // Subtle self-painted shadow: two soft offset rects, no library.
            g2.setColor(Theme.current().border);
            g2.fillRoundRect(2, 6, getWidth() - 2, getHeight() - 4, radius, radius);
            if (borderColor == null) {
                g2.setColor(fill);
            } else {
                g2.setColor(fill);
            }
            g2.fillRoundRect(0, 0, getWidth() - 2, getHeight() - 6, radius, radius);
            if (borderColor != null) {
                g2.setColor(borderColor);
                g2.drawRoundRect(0, 0, getWidth() - 3, getHeight() - 7, radius, radius);
            }
            g2.dispose();
            super.paintComponent(graphics);
        }
    }
}
