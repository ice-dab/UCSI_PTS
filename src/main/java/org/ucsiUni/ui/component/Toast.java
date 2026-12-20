package org.ucsiUni.ui.component;

import org.ucsiUni.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/** Non-modal toast stack anchored to the bottom-right of the owner window. */
public final class Toast {

    public enum Kind { SUCCESS, ERROR, WARNING, INFO }

    private static final List<JOverlay> ACTIVE = new ArrayList<>();

    private Toast() {
    }

    public static void showSuccess(Component anchor, String message) {
        show(anchor, Kind.SUCCESS, message);
    }

    public static void showError(Component anchor, String message) {
        show(anchor, Kind.ERROR, message);
    }

    public static void showWarning(Component anchor, String message) {
        show(anchor, Kind.WARNING, message);
    }

    public static void showInfo(Component anchor, String message) {
        show(anchor, Kind.INFO, message);
    }

    public static void show(Component anchor, Kind kind, String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        Runnable show = () -> showOnEdt(anchor, kind, message);
        if (SwingUtilities.isEventDispatchThread()) {
            show.run();
        } else {
            SwingUtilities.invokeLater(show);
        }
    }

    private static void showOnEdt(Component anchor, Kind kind, String message) {
        java.awt.Window window = UiKit.windowOf(anchor);
        if (window == null) {
            return;
        }
        JOverlay overlay = JOverlay.forWindow(window);
        ToastCard card = new ToastCard(kind, message);
        overlay.addCard(card);
        Timer timer = new Timer(4200, event -> overlay.removeCard(card));
        timer.setRepeats(false);
        timer.start();
    }

    /** Paints stacked toast cards; layout is manual so screenshots stay deterministic. */
    public static final class ToastCard extends JPanel {
        private final Kind kind;
        private final String message;

        public ToastCard(Kind kind, String message) {
            this.kind = kind;
            this.message = message;
            Theme theme = Theme.current();
            setOpaque(false);
            setLayout(new BorderLayout(Theme.SP_12, Theme.SP_4));
            setBorder(BorderFactory.createEmptyBorder(Theme.SP_12, Theme.SP_16, Theme.SP_12, Theme.SP_12));
            setPreferredSize(new Dimension(360, 56));

            Icon icon = UiKit.icon(iconName(kind), 20);
            JLabel iconLabel = new JLabel(icon, JLabel.LEFT);
            iconLabel.setForeground(Theme.current().text);
            iconLabel.getAccessibleContext().setAccessibleName(kind.name().toLowerCase());

            JLabel text = new JLabel("<html>" + escape(message) + "</html>");
            text.setFont(Theme.UiFonts.body());
            text.setForeground(kind == Kind.ERROR ? theme.errorText
                    : kind == Kind.WARNING ? theme.warningText
                    : kind == Kind.SUCCESS ? theme.successText : theme.infoText);

            javax.swing.JButton close = new javax.swing.JButton(UiKit.icon("close", 16));
            close.setToolTipText("Dismiss");
            close.getAccessibleContext().setAccessibleName("Dismiss notification");
            close.setPreferredSize(new Dimension(36, 36));
            close.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            close.addActionListener(event -> {
                Component parent = getParent();
                if (parent instanceof JOverlay overlay) {
                    overlay.removeCard(this);
                }
            });

            JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.SP_8, Theme.SP_4));
            row.setOpaque(false);
            row.add(iconLabel);
            row.add(text);
            add(row, BorderLayout.CENTER);
            add(close, BorderLayout.EAST);
        }

        private static String iconName(Kind kind) {
            return switch (kind) {
                case SUCCESS -> "check";
                case ERROR, WARNING -> "warning";
                case INFO -> "info";
            };
        }

        private static String escape(String text) {
            return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Theme theme = Theme.current();
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color bg = switch (kind) {
                case SUCCESS -> theme.successBg;
                case ERROR -> theme.errorBg;
                case WARNING -> theme.warningBg;
                case INFO -> theme.infoBg;
            };
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), Theme.CONTROL_RADIUS, Theme.CONTROL_RADIUS);
            g2.setColor(theme.border);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1,
                    Theme.CONTROL_RADIUS, Theme.CONTROL_RADIUS);
            g2.dispose();
        }
    }

    /** Transparent layer over a window that stacks cards bottom-right. */
    public static final class JOverlay extends JPanel {
        private final java.awt.Window window;
        private final List<ToastCard> cards = new ArrayList<>();

        private JOverlay(java.awt.Window window) {
            this.window = window;
            setOpaque(false);
            setLayout(null);
        }

        /** Glass pane must not swallow clicks: only the toast cards themselves are hit-testable. */
        @Override
        public boolean contains(int x, int y) {
            for (ToastCard card : cards) {
                if (card.getBounds().contains(x, y)) {
                    return true;
                }
            }
            return false;
        }

        public static JOverlay forWindow(java.awt.Window window) {
            Component[] roots = window instanceof javax.swing.JFrame f
                    ? f.getRootPane().getComponents() : new Component[0];
            for (Component component : roots) {
                if (component instanceof JOverlay existing && existing.window == window) {
                    return existing;
                }
                if (component instanceof javax.swing.JRootPane root) {
                    for (Component glass : ((java.awt.Container) root.getGlassPane()).getComponents()) {
                        if (glass instanceof JOverlay existing) {
                            return existing;
                        }
                    }
                }
            }
            JOverlay overlay = new JOverlay(window);
            if (window instanceof javax.swing.JFrame frame) {
                frame.getRootPane().setGlassPane(overlay);
                overlay.setVisible(true);
            } else if (window instanceof javax.swing.JDialog dialog) {
                dialog.getRootPane().setGlassPane(overlay);
                overlay.setVisible(true);
            }
            return overlay;
        }

        public void addCard(ToastCard card) {
            cards.add(card);
            add(card);
            setVisible(true);
            card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            layoutCards();
            revalidate();
            repaint();
        }

        public void removeCard(ToastCard card) {
            cards.remove(card);
            remove(card);
            if (cards.isEmpty()) {
                setVisible(false);
            }
            layoutCards();
            revalidate();
            repaint();
        }

        @Override
        public void setBounds(int x, int y, int width, int height) {
            super.setBounds(x, y, width, height);
            layoutCards();
        }

        private void layoutCards() {
            // real window size (screenshots render before the overlay has a size: fall back to the design size)
            int width = getWidth() > 0 ? getWidth() : 1280;
            int height = getHeight() > 0 ? getHeight() : 800;
            int y = height - Theme.SP_24;
            for (int i = cards.size() - 1; i >= 0; i--) {
                ToastCard card = cards.get(i);
                Dimension size = card.getPreferredSize();
                y -= size.height;
                card.setBounds(width - size.width - Theme.SP_24, y, size.width, size.height);
                y -= Theme.SP_8;
            }
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            // Transparent overlay: cards paint themselves.
        }
    }

    /** Inline toast used inside screenshots and dialogs where a window overlay is awkward. */
    public static JPanel inline(Component anchor, Kind kind, String message) {
        ToastCard card = new ToastCard(kind, message);
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.add(card, BorderLayout.CENTER);
        return wrapper;
    }
}
