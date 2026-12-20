package org.ucsiUni.ui.screen;

import org.ucsiUni.core.model.DayType;
import org.ucsiUni.core.model.PassTransaction;
import org.ucsiUni.core.model.PassTransactionType;
import org.ucsiUni.core.model.PassType;
import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.RouteStop;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.model.StudentPassenger;
import org.ucsiUni.core.model.TravelPass;
import org.ucsiUni.core.model.TripRecord;
import org.ucsiUni.core.service.OperationsService;
import org.ucsiUni.shared.AppException;
import org.ucsiUni.ui.component.Async;
import org.ucsiUni.ui.component.Buttons;
import org.ucsiUni.ui.component.CardPanel;
import org.ucsiUni.ui.component.FitLabel;
import org.ucsiUni.ui.component.ConfirmDialog;
import org.ucsiUni.ui.component.FormKit;
import org.ucsiUni.ui.component.Pills;
import org.ucsiUni.ui.component.StandardTable;
import org.ucsiUni.ui.component.Toast;
import org.ucsiUni.ui.component.UiKit;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.OverlayLayout;
import javax.swing.WindowConstants;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

public final class PassengerScreens {

    static {
        ScreenRegistry.register("home", PassengerScreens::home);
        ScreenRegistry.register("nearest", PassengerScreens::nearest);
        ScreenRegistry.register("pass", ctx -> isStudent(ctx) ? StudentScreens.studentPass(ctx) : pass(ctx));
        ScreenRegistry.register("routes", PassengerScreens::routes);
        ScreenRegistry.register("record", PassengerScreens::record);
        ScreenRegistry.register("history", PassengerScreens::history);
    }

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("d MMM, HH:mm");
    private static final DateTimeFormatter LONG_STAMP = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");
    private static final int LEFT = 0;
    private static final int CENTER = 1;
    private static final int RIGHT = 2;

    private PassengerScreens() {
    }

    private static boolean isStudent(Screens.Ctx ctx) {
        return ctx.passenger() instanceof StudentPassenger;
    }

    private static String rm(BigDecimal amount) {
        return "RM " + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String percent(Passenger p) {
        BigDecimal rate = p == null ? null : p.getDiscountRate();
        return rate == null ? "0%" : rate.movePointRight(2).stripTrailingZeros().toPlainString() + "%";
    }

    private static boolean hasDiscount(Passenger p) {
        return p != null && p.getDiscountRate() != null && p.getDiscountRate().signum() > 0;
    }

    private static BigDecimal balanceOf(Screens.Ctx ctx) {
        TravelPass pass = ctx.passenger() == null ? null : ctx.passenger().getTravelPass();
        return pass == null ? BigDecimal.ZERO : pass.getBalance();
    }

    /** Null-layout panel whose children are positioned in DESIGN coordinates (origin = x,y). */
    private static JPanel mk(boolean card, int x, int y, int w, int h) {
        JPanel panel = card ? new CardPanel() : new JPanel();
        panel.setLayout(null);
        panel.setOpaque(false);
        panel.setBorder(null);
        panel.putClientProperty("o", new Point(x, y));
        panel.setPreferredSize(new Dimension(w, h));
        return panel;
    }

    private static <T extends JComponent> T put(Container parent, T c, int x, int y, int w, int h) {
        Point o = (Point) ((JComponent) parent).getClientProperty("o");
        c.setBounds(x - o.x, y - o.y, w, h);
        parent.add(c, 0); // index 0 paints last = on top, so later puts sit above earlier ones
        return c;
    }

    private static JPanel card(Container parent, int x, int y, int w, int h, String title, String sub) {
        Theme t = Theme.current();
        JPanel c = mk(true, x, y, w, h);
        put(parent, c, x, y, w, h);
        if (title != null) {
            text(c, x + 20, y + 34, title, 16, true, t.text, LEFT);
        }
        if (sub != null) {
            text(c, x + 20, y + 54, sub, 12, false, t.textFaint, LEFT);
        }
        return c;
    }

    /** Label whose baseline sits at (x, base); align LEFT/CENTER/RIGHT relative to x. */
    private static JLabel text(Container p, int x, int base, String s, int size, boolean bold, Color color, int align) {
        JLabel label = new JLabel(s);
        Font font = Theme.UiFonts.of(bold ? Font.BOLD : Font.PLAIN, size);
        label.setFont(font);
        label.setForeground(color);
        FontMetrics fm = label.getFontMetrics(font);
        int w = fm.stringWidth(s) + 4;
        int lx = align == LEFT ? x : align == CENTER ? x - w / 2 : x - w;
        return put(p, label, lx, base - fm.getAscent(), w, fm.getHeight());
    }

    /** Pill (design pill()); right=true anchors x as the right edge. Returns the width. */
    private static int pill(Container p, int x, int y, String s, Theme.Tone tone, boolean right, int size) {
        JLabel label = Pills.label(s, tone, size);
        int w = label.getFontMetrics(label.getFont()).stringWidth(s) + 18;
        put(p, label, right ? x - w : x, y, w, 22);
        return w;
    }

    private static JTextField input(Container p, int x, int y, int w, String label, String value, String placeholder) {
        Theme t = Theme.current();
        if (label != null) {
            text(p, x, y - 8, label, 12, true, t.textSecondary, LEFT);
        }
        JTextField field = FormKit.textField(label == null ? placeholder : label);
        field.setFont(Theme.UiFonts.body());
        if (value != null) {
            field.setText(value);
        }
        if (placeholder != null) {
            field.putClientProperty("JTextField.placeholderText", placeholder);
        }
        return put(p, field, x, y, w, 42);
    }

    @SafeVarargs
    private static <T> JComboBox<T> combo(Container p, int x, int y, int w, String label, T... items) {
        Theme t = Theme.current();
        if (label != null) {
            text(p, x, y - 8, label, 12, true, t.textSecondary, LEFT);
        }
        JComboBox<T> box = new JComboBox<>(items);
        box.setFont(Theme.UiFonts.body());
        if (label != null) {
            box.getAccessibleContext().setAccessibleName(label);
        }
        return put(p, box, x, y, w, 42);
    }

    private static JButton button(Container p, JButton b, int x, int y, int w, int h) {
        return put(p, b, x, y, w, h);
    }

    /** Narrow buttons: shrink the horizontal margin so the label is not clipped. */
    private static JButton tight(JButton b) {
        b.putClientProperty("FlatLaf.style", b.getClientProperty("FlatLaf.style") + "; margin: 9,4,9,4");
        return b;
    }

    /** Design table: borderless pane, left-aligned muted header, no header separators. */
    private static void flat(StandardTable table) {
        Theme t = Theme.current();
        table.scrollPane().setBorder(BorderFactory.createEmptyBorder());
        table.scrollPane().setViewportBorder(null);
        table.scrollPane().putClientProperty("FlatLaf.style", "background: " + Theme.css(t.surface)
                );
        table.scrollPane().getViewport().setBackground(t.surface);
        javax.swing.table.JTableHeader h = table.table().getTableHeader();
        h.setBackground(t.surface);
        h.putClientProperty("FlatLaf.style", "separatorColor: " + Theme.css(t.surface)
                + "; bottomSeparatorColor: " + Theme.css(t.border));
        h.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(javax.swing.JTable tb, Object v, boolean s, boolean f, int r, int c) {
                super.getTableCellRendererComponent(tb, v, false, false, r, c);
                setHorizontalAlignment(LEFT);
                setFont(Theme.UiFonts.of(Font.BOLD, 12));
                setForeground(t.textSecondary);
                setBackground(t.surface);
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0));
                return this;
            }
        });
    }

    private static JLabel link(Container p, String s, int rightX, int base, Runnable action) {
        JLabel label = text(p, rightX, base, s, 13, true, Theme.current().accent, RIGHT);
        label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        label.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                action.run();
            }
        });
        return label;
    }

    private static void hline(Container p, int x1, int x2, int y, Color color) {
        put(p, new Rect(color, null, 0, 0), x1, y, x2 - x1, 1);
    }

    /** Page = header (title, subtitle, action buttons right) + fixed content. */
    private static JPanel page(String title, String subtitle, JComponent content, JButton... actions) {
        JPanel root = new JPanel(new BorderLayout(0, 18));
        root.setOpaque(false);
        JPanel head = new JPanel();
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.setOpaque(false);
        JLabel titleLabel = UiKit.pageTitle(title);
        JLabel sub = UiKit.labelSecondary(subtitle);
        sub.setFont(Theme.UiFonts.of(Font.PLAIN, 13));
        head.add(titleLabel);
        head.add(Box.createVerticalStrut(Theme.SP_4));
        head.add(sub);
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(head, BorderLayout.WEST);
        if (actions.length > 0) {
            JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
            bar.setOpaque(false);
            for (JButton action : actions) {
                action.setPreferredSize(new Dimension(Math.max(96, action.getPreferredSize().width + 24), 40));
                bar.add(action);
            }
            header.add(bar, BorderLayout.EAST);
        }
        root.add(header, BorderLayout.NORTH);
        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        wrap.setOpaque(false);
        wrap.add(content);
        root.add(wrap, BorderLayout.CENTER);
        return root;
    }

    private static JPanel root() {
        return mk(false, 264, 104, 984, 612);
    }

    private static final class Rect extends JComponent {
        private final Color fill;
        private final Color line;
        private final float stroke;
        private final int arc;

        Rect(Color fill, Color line, float stroke, int arc) {
            this.fill = fill;
            this.line = line;
            this.stroke = stroke;
            this.arc = arc;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float half = stroke / 2f;
            if (fill != null) {
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc * 2, arc * 2);
            }
            if (line != null && stroke > 0) {
                g2.setColor(line);
                g2.setStroke(new BasicStroke(stroke));
                g2.drawRoundRect((int) half, (int) half, getWidth() - (int) stroke, getHeight() - (int) stroke,
                        arc * 2, arc * 2);
            }
            g2.dispose();
        }
    }

    private static final class Dot extends JComponent {
        private final Color fill;
        private final Color line;
        private final String label;
        private final Color ink;

        Dot(Color fill, Color line, String label, Color ink) {
            this.fill = fill;
            this.line = line;
            this.label = label;
            this.ink = ink;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fill);
            g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
            if (line != null) {
                g2.setColor(line);
                g2.setStroke(new BasicStroke(3f));
                g2.drawOval(2, 2, getWidth() - 5, getHeight() - 5);
            }
            if (label != null) {
                g2.setColor(ink);
                g2.setFont(Theme.UiFonts.of(Font.BOLD, 13));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(label, (getWidth() - fm.stringWidth(label)) / 2f,
                        (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
            }
            g2.dispose();
        }
    }

    /** Pill drawn by a JLabel in a table cell; tone chosen per value. */
    private static final class TonePills extends DefaultTableCellRenderer {
        private final Map<String, Theme.Tone> tones;

        TonePills(Map<String, Theme.Tone> tones) {
            this.tones = tones;
        }

        @Override
        public Component getTableCellRendererComponent(javax.swing.JTable table, Object value, boolean sel,
                                                       boolean focus, int row, int col) {
            String s = value == null ? "" : value.toString();
            Theme theme = Theme.current();
            Theme.Tone tone = tones.getOrDefault(s, Theme.Tone.NEUTRAL);
            JLabel label = new JLabel(s) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(sel ? theme.accentSoft : theme.surface);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    int w = getFontMetrics(getFont()).stringWidth(getText()) + 18;
                    g2.setColor(theme.toneBg(tone));
                    g2.fillRoundRect(8, (getHeight() - 22) / 2, w, 22, 22, 22);
                    g2.dispose();
                    super.paintComponent(g);
                }
            };
            label.setOpaque(false);
            label.setFont(Theme.UiFonts.captionBold());
            label.setForeground(theme.toneFg(tone));
            label.setBorder(BorderFactory.createEmptyBorder(0, 17, 0, 0));
            return label;
        }
    }

    private static final class PassCard extends JPanel {
        private final JLabel kind = new JLabel();
        private final JLabel name = new JLabel();
        private final JLabel sub = new JLabel();
        private final JLabel value = new JLabel();
        private final JLabel valid = new JLabel();

        PassCard(int w, int h) {
            super(null);
            setOpaque(false);
            setPreferredSize(new Dimension(w, h));
            Theme t = Theme.current();
            style(kind, 12, true, t.onPassMuted, 24, 36 - 12, w);
            style(name, 22, true, t.onPass, 24, 70 - 18, w - 170);
            style(sub, 13, false, t.onPassMuted, 24, 94 - 11, w - 170);
            style(value, 30, true, t.onPass, 24, 144 - 25, w - 170);
            style(valid, 12, false, t.onPassMuted, 24, 168 - 10, w - 40);
        }

        private void style(JLabel l, int size, boolean bold, Color c, int x, int y, int w) {
            l.setFont(Theme.UiFonts.of(bold ? Font.BOLD : Font.PLAIN, size));
            l.setForeground(c);
            l.setBounds(x, y, w, l.getFontMetrics(l.getFont()).getHeight());
            add(l);
        }

        void set(String k, String n, String s, String v, String vv) {
            kind.setText(k);
            name.setText(n);
            sub.setText(s);
            value.setText(v);
            valid.setText(vv);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Theme t = Theme.current();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setPaint(new GradientPaint(0, 0, t.passGradStart, getWidth(), getHeight(), t.passGradEnd));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 28, 28);
            int qx = getWidth() - 140;
            int qy = 24;
            g2.setColor(t.surface);
            g2.fillRoundRect(qx, qy, 116, 116, 20, 20);
            g2.setColor(t.text);
            Random rnd = new Random(7);
            for (int i = 0; i < 9; i++) {
                for (int j = 0; j < 9; j++) {
                    boolean corner = (i < 3 && j < 3) || (i < 3 && j > 5) || (i > 5 && j < 3);
                    if (corner || rnd.nextDouble() < 0.45) {
                        g2.fillRect(qx + 8 + Math.round(i * 11.1f), qy + 8 + Math.round(j * 11.1f), 11, 11);
                    }
                }
            }
            g2.dispose();
        }
    }

    private static void refreshPassenger(Screens.Ctx ctx, Runnable then) {
        if (ctx.session == null || ctx.passenger() == null) {
            then.run();
            return;
        }
        Async.run(() -> ctx.auth.loadPassengerWithPass(ctx.session.getAccount()), List.of(),
                new Async.Handler<Passenger>() {
                    @Override
                    public void onSuccess(Passenger updated) {
                        if (updated != null) {
                            ctx.session.setPassenger(updated);
                        }
                        then.run();
                    }

                    @Override
                    public void onError(AppException error) {
                        then.run();
                    }
                });
    }

    private static void topUp(Screens.Ctx ctx, Component anchor, BigDecimal amount, Runnable after) {
        Async.run(() -> ctx.pass.topUp(ctx.session, amount), List.of(), new Async.Handler<TravelPass>() {
            @Override
            public void onSuccess(TravelPass updated) {
                Toast.showSuccess(anchor, "Balance topped up to " + rm(updated.getBalance()) + ".");
                refreshPassenger(ctx, after);
            }

            @Override
            public void onError(AppException error) {
                Toast.showError(anchor, error.getMessage());
            }
        });
    }

    /** Asks for an amount (RM 5-500, service validates) then tops up. */
    static void topUpPrompt(Screens.Ctx ctx, Component anchor, Runnable after) {
        String raw = JOptionPane.showInputDialog(anchor, "Top-up amount (RM 5.00 - RM 500.00). Demo, no real payment.",
                "Top up", JOptionPane.PLAIN_MESSAGE);
        if (raw == null) {
            return;
        }
        try {
            topUp(ctx, anchor, FormKit.parseDecimal(raw), after);
        } catch (RuntimeException e) {
            Toast.showError(anchor, e.getMessage());
        }
    }

    private static List<Schedule> forDay(List<Schedule> all, DayType day) {
        return all.stream().filter(s -> s.getDayType() == day || s.getDayType() == DayType.DAILY)
                .sorted(Comparator.comparing(Schedule::getDepartureTime)).toList();
    }

    /** Card of the design's nearest_panel at design position (x,y); compact = 3 rows (home). */
    static JPanel nearestPanel(Screens.Ctx ctx, int x, int y, int w, int h, boolean compact) {
        Theme t = Theme.current();
        JPanel c = mk(true, x, y, w, h);
        text(c, x + 20, y + 34, "Nearest stops", 16, true, t.text, LEFT);
        text(c, x + 20, y + 54, "Your location: " + ctx.feeds.userLocation() + " (demo)", 12, false, t.textFaint, LEFT);
        pill(c, x + w - 20, y + 20, "● GPS demo", Theme.Tone.OK, true, 11);
        List<OperationsService.NearStop> stops = ctx.feeds.nearestStops();
        int n = Math.min(compact ? 3 : 4, stops.size());
        int rowH = (h - 80) / n;
        for (int i = 0; i < n; i++) {
            OperationsService.NearStop s = stops.get(i);
            int yy = y + 72 + i * rowH;
            put(c, new Dot(t.accentSoft, null, String.valueOf(s.order()), t.accent), x + 20, yy + 10, 32, 32);
            text(c, x + 64, yy + 22, s.name(), 14, true, t.text, LEFT);
            text(c, x + 64, yy + 42, s.distance() + " · " + s.walk() + " · " + s.summaryLine(), 12, false, t.textFaint, LEFT);
            pill(c, x + w - 20, yy + 10, s.summaryEta(),
                    s.summaryEta().contains("Delay") ? Theme.Tone.WARN : Theme.Tone.INFO, true, 11);
            pill(c, x + w - 20, yy + 36, s.badge(), s.badge().contains("out") ? Theme.Tone.ERR : Theme.toneOf(s.badge()),
                    true, 11);
            if (i < n - 1) {
                hline(c, x + 20, x + w - 20, yy + rowH - 4, t.border);
            }
        }
        return c;
    }

    static JComponent nearest(Screens.Ctx ctx) {
        Theme t = Theme.current();
        JPanel root = root();
        JButton refresh = Buttons.secondary("Refresh");
        refresh.addActionListener(e -> Toast.showInfo(root, "Stops updated " + ctx.feeds.updatedAt() + "."));
        put(root, new Rect(t.accentSoft, null, 0, 12), 264, 104, 984, 64);
        text(root, 288, 132, "You are at", 12, true, t.textSecondary, LEFT);
        text(root, 288, 154, ctx.feeds.userAddressLine(), 15, true, t.accent, LEFT);
        pill(root, 1228, 124, "Updated " + ctx.feeds.updatedAt(), Theme.Tone.NEUTRAL, true, 11);
        List<OperationsService.NearStop> stops = ctx.feeds.nearestStops();
        for (int i = 0; i < stops.size(); i++) {
            OperationsService.NearStop s = stops.get(i);
            int x = 264 + (i % 2) * 502;
            int y = 188 + (i / 2) * 266;
            JPanel c = card(root, x, y, 482, 250, null, null);
            put(c, new Dot(t.accentSoft, null, String.valueOf(s.order()), t.accent), x + 18, y + 20, 36, 36);
            text(c, x + 66, y + 34, s.name(), 16, true, t.text, LEFT);
            text(c, x + 66, y + 54, s.distance() + " · " + s.walk(), 12, false, t.textFaint, LEFT);
            pill(c, x + 462, y + 22, s.status().label(),
                    s.status() == OperationsService.StopStatus.ACCESS ? Theme.Tone.INFO : Theme.toneOf(s.status().label()),
                    true, 12);
            for (int j = 0; j < Math.min(2, s.departures().size()); j++) {
                OperationsService.Departure d = s.departures().get(j);
                int yy = y + 82 + j * 54;
                put(c, new Rect(t.rowHover, null, 0, 8), x + 20, yy, 442, 46);
                put(c, new Rect(t.accent, null, 0, 6), x + 32, yy + 11, 46, 24);
                text(c, x + 55, yy + 28, d.code(), 12, true, t.onAccent, CENTER);
                text(c, x + 92, yy + 28, d.destination(), 14, true, t.text, LEFT);
                text(c, x + 446, yy + 28, d.eta(), 14, true, d.eta().contains("Delay") ? t.warningText : t.accent, RIGHT);
            }
            boolean issue = s.status() != OperationsService.StopStatus.NORMAL;
            text(c, x + 20, y + 228, s.note(), 12, false, issue ? t.errorText : t.textFaint, LEFT);
        }
        return page("Nearest stops", "Status only — no map. Location fixed at UCSI University for the demo.", root, refresh);
    }

    static JComponent home(Screens.Ctx ctx) {
        Theme t = Theme.current();
        JPanel root = root();
        List<OperationsService.QuickItem> q = ctx.feeds.quickItems();
        JPanel plan = card(root, 264, 104, 400, 356, "Where to?", null);
        JTextField from = input(plan, 284, 178, 360, "From", q.get(0).value(), null);
        JTextField to = input(plan, 284, 250, 360, "To", q.get(1).value(), null);
        JComboBox<String> date = combo(plan, 284, 322, 172, "Date", "Today", "Tomorrow");
        JComboBox<String> depart = combo(plan, 472, 322, 172, "Depart at", q.get(3).value(), "09:00", "12:00", "17:30", "20:00");
        JButton search = button(plan, Buttons.primary("Search routes"), 284, 392, 276, 44);
        JButton swap = button(plan, tight(Buttons.secondary("Swap")), 572, 392, 72, 44);
        swap.addActionListener(e -> {
            String a = from.getText();
            from.setText(to.getText());
            to.setText(a);
        });

        put(root, nearestPanel(ctx, 684, 104, 564, 356, true), 684, 104, 564, 356);

        JPanel sugg = card(root, 264, 480, 400, 236, "Suggested routes", null);
        JPanel dyn = mk(false, 264, 480, 400, 236);
        put(sugg, dyn, 264, 480, 400, 236);
        Runnable runSearch = () -> {
            dyn.removeAll();
            try {
                List<OperationsService.SuggestedRoute> found = ctx.feeds.plan(from.getText(), to.getText(),
                        (String) date.getSelectedItem(), (String) depart.getSelectedItem());
                for (int i = 0; i < found.size(); i++) {
                    OperationsService.SuggestedRoute r = found.get(i);
                    int y = 540 + i * 82;
                    text(dyn, 284, y, r.times(), 14, true, t.text, LEFT);
                    text(dyn, 284, y + 20, r.detail(), 12, false, t.textFaint, LEFT);
                    pill(dyn, 644, y - 16, r.tag(), "Fastest".equals(r.tag()) ? Theme.Tone.INFO : Theme.Tone.OK, true, 11);
                    text(dyn, 644, y + 24, r.price(), 14, true, t.text, RIGHT);
                    if (i == 0 && found.size() > 1) {
                        hline(dyn, 284, 644, y + 40, t.border);
                    }
                }
            } catch (IllegalArgumentException ex) {
                Toast.showWarning(root, "Enter both From and To.");
            }
            dyn.revalidate();
            dyn.repaint();
        };
        search.addActionListener(e -> runSearch.run());
        runSearch.run();

        JPanel myPass = card(root, 684, 480, 272, 236, "My pass", null);
        text(myPass, 704, 560, "Stored value", 13, false, t.textSecondary, LEFT);
        JPanel balanceSlot = mk(false, 684, 480, 272, 236);
        put(myPass, balanceSlot, 684, 480, 272, 236);
        Runnable paintBalance = () -> {
            balanceSlot.removeAll();
            text(balanceSlot, 704, 600, rm(balanceOf(ctx)), 30, true, t.accent, LEFT);
            text(balanceSlot, 704, 626, hasDiscount(ctx.passenger()) ? "Student fare · " + percent(ctx.passenger()) + " off"
                    : "Regular fare · no discount", 12, false, t.textFaint, LEFT);
            balanceSlot.revalidate();
            balanceSlot.repaint();
        };
        paintBalance.run();
        JButton topUp = button(myPass, Buttons.primary("Top up"), 704, 652, 232, 40);
        topUp.addActionListener(e -> topUpPrompt(ctx, root, paintBalance));
        refreshPassenger(ctx, paintBalance);

        JPanel alerts = card(root, 976, 480, 272, 236, "Service alerts", null);
        List<OperationsService.Alert> notices = ctx.feeds.homeAlerts();
        for (int i = 0; i < notices.size(); i++) {
            OperationsService.Alert a = notices.get(i);
            int y = 548 + i * 70;
            text(alerts, 996, y, a.message(), 12, true, t.text, LEFT);
            pill(alerts, 996, y + 12, a.type().label(),
                    "Access".equals(a.type().label()) ? Theme.Tone.INFO : Theme.toneOf(a.type().label()), false, 11);
        }
        JButton bell = Buttons.secondary("Service alerts (" + notices.size() + ")");
        bell.addActionListener(e -> {
            StringBuilder sb = new StringBuilder();
            for (OperationsService.Alert a : ctx.feeds.alerts()) {
                sb.append(a.type().label()).append(" · ").append(a.route()).append(": ").append(a.message()).append('\n');
            }
            JOptionPane.showMessageDialog(root, sb.toString().trim(), "Service alerts", JOptionPane.PLAIN_MESSAGE);
        });
        return page("Plan your journey", "Live service · updated just now", root, bell);
    }

    static JComponent pass(Screens.Ctx ctx) {
        Theme t = Theme.current();
        JPanel root = root();
        PassCard cardView = put(root, new PassCard(600, 196), 264, 104, 600, 196);
        Runnable paintPass = () -> {
            Passenger p = ctx.passenger();
            TravelPass pass = p == null ? null : p.getTravelPass();
            String name = p == null ? "Passenger" : p.getName();
            if (pass == null) {
                cardView.set("NO PASS YET", name, "Buy a pass to start travelling", rm(BigDecimal.ZERO), "Available balance");
            } else {
                long days = ChronoUnit.DAYS.between(LocalDate.now(), pass.getExpiryDate());
                cardView.set("STORED VALUE PASS · " + pass.getPassType().name() + (hasDiscount(p) ? " · STUDENT" : " · REGULAR"),
                        name, "Pass ID " + pass.getPassId() + " · valid until " + pass.getExpiryDate(),
                        rm(pass.getBalance()), "Available balance · " + (days < 0 ? "expired" : days + " days left"));
            }
            cardView.repaint();
        };
        paintPass.run();

        JPanel buy = card(root, 884, 104, 364, 196, "Buy or top up", null);
        int[] amounts = {10, 20, 50};
        int[] chosen = {1};
        List<Tile> tiles = new ArrayList<>();
        JButton topUp = Buttons.primary("Top up RM 20.00");
        for (int i = 0; i < 3; i++) {
            Tile tile = new Tile("RM " + amounts[i]);
            tile.selected = i == 1;
            final int idx = i;
            tile.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    chosen[0] = idx;
                    for (int k = 0; k < tiles.size(); k++) {
                        tiles.get(k).selected = k == idx;
                        tiles.get(k).repaint();
                    }
                    topUp.setText("Top up RM " + amounts[idx] + ".00");
                }
            });
            tiles.add(tile);
            put(buy, tile, 904 + i * 112, 154, 100, 44);
        }
        JComboBox<PassType> type = combo(buy, 904, 206, 150, null, PassType.values());
        type.setFont(Theme.UiFonts.of(Font.PLAIN, 12));
        type.setBounds(type.getX(), type.getY(), 150, 30);
        type.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> tb, Object v, int r, boolean s, boolean f) {
                return super.getListCellRendererComponent(tb, v instanceof PassType pt
                        ? pt.name().charAt(0) + pt.name().substring(1).toLowerCase() + " · " + rm(pt.getFee()) : v, r, s, f);
            }
        });
        JButton buyBtn = tight(Buttons.secondary("Buy"));
        JButton renewBtn = tight(Buttons.secondary("Renew"));
        put(buy, buyBtn, 1062, 206, 80, 30);
        put(buy, renewBtn, 1148, 206, 80, 30);
        put(buy, topUp, 904, 244, 324, 40);

        JPanel txCard = card(root, 264, 320, 984, 396, "Transactions", null);
        JComboBox<Object> filter = combo(txCard, 1078, 332, 150, null, "All types", PassTransactionType.PURCHASE,
                PassTransactionType.TOPUP, PassTransactionType.FARE, PassTransactionType.REFUND);
        filter.setBounds(filter.getX(), filter.getY(), 150, 32);
        filter.getAccessibleContext().setAccessibleName("Transaction type filter");
        StandardTable table = new StandardTable(new String[]{"Date", "Description", "Type", "Amount", "Balance"}, false);
        table.table().setRowHeight(52);
        flat(table);
        table.setColumnWidths(140, 300, 130, 190, 184);
        table.table().getColumnModel().getColumn(2).setCellRenderer(new TonePills(Map.of(
                "Fare", Theme.Tone.NEUTRAL, "Top up", Theme.Tone.OK, "Refund", Theme.Tone.INFO, "Purchase", Theme.Tone.PURPLE)));
        put(txCard, table, 284, 376, 944, 324);
        table.setEmptyState("No transactions yet. Buy a pass to see your balance history here.", null, null);

        Runnable[] reload = new Runnable[1];
        reload[0] = () -> {
            Object sel = filter.getSelectedItem();
            Async.run(() -> sel instanceof PassTransactionType ty ? ctx.pass.transactionHistory(ctx.session, ty)
                            : ctx.pass.transactionHistory(ctx.session), List.of(),
                    new Async.Handler<List<PassTransaction>>() {
                        @Override
                        public void onSuccess(List<PassTransaction> rows) {
                            List<Object[]> data = new ArrayList<>();
                            for (PassTransaction tx : rows) {
                                boolean out = tx.getType() == PassTransactionType.FARE;
                                String label = switch (tx.getType()) {
                                    case FARE -> "Fare";
                                    case TOPUP -> "Top up";
                                    case REFUND -> "Refund";
                                    default -> "Purchase";
                                };
                                String desc = switch (tx.getType()) {
                                    case FARE -> "Trip fare";
                                    case TOPUP -> "Top up (simulated)";
                                    case REFUND -> "Refund · voided trip";
                                    default -> "Pass purchase";
                                };
                                data.add(new Object[]{STAMP.format(tx.getCreatedAt()), desc, label,
                                        (out ? "−" : "+") + rm(tx.getAmount().abs()), rm(tx.getBalanceAfter())});
                            }
                            table.setRows(data);
                        }

                        @Override
                        public void onError(AppException error) {
                            table.showError(error.getMessage(), null);
                        }
                    });
        };
        Runnable all = () -> refreshPassenger(ctx, () -> {
            paintPass.run();
            reload[0].run();
        });
        filter.addActionListener(e -> reload[0].run());

        topUp.addActionListener(e -> topUp(ctx, root, new BigDecimal(amounts[chosen[0]]), all));
        buyBtn.addActionListener(e -> buyOrRenew(ctx, root, (PassType) type.getSelectedItem(), all));
        renewBtn.addActionListener(e -> Async.run(() -> ctx.pass.renewPass(ctx.session, (PassType) type.getSelectedItem()),
                List.of(buyBtn, renewBtn), new Async.Handler<TravelPass>() {
                    @Override
                    public void onSuccess(TravelPass v) {
                        Toast.showSuccess(root, "Pass renewed until " + v.getExpiryDate() + ".");
                        all.run();
                    }

                    @Override
                    public void onError(AppException error) {
                        Toast.showError(root, error.getMessage());
                    }
                }));
        JButton headerTop = Buttons.primary("Top up");
        headerTop.addActionListener(e -> topUp.doClick());
        all.run();
        return page("My pass", "Travel pass, balance and transactions · demo, no real payment", root, headerTop);
    }

    private static void buyOrRenew(Screens.Ctx ctx, Component anchor, PassType selected, Runnable after) {
        boolean hasPass = ctx.passenger() != null && ctx.passenger().getTravelPass() != null;
        Async.run(() -> hasPass ? ctx.pass.renewPass(ctx.session, selected) : ctx.pass.buyPass(ctx.session, selected),
                List.of(), new Async.Handler<TravelPass>() {
                    @Override
                    public void onSuccess(TravelPass v) {
                        Toast.showSuccess(anchor, "Pass saved. Balance " + rm(v.getBalance()) + ", expires "
                                + v.getExpiryDate() + ".");
                        after.run();
                    }

                    @Override
                    public void onError(AppException error) {
                        Toast.showError(anchor, error.getMessage());
                    }
                });
    }

    private static final class Tile extends JComponent {
        private final String label;
        boolean selected;

        Tile(String label) {
            this.label = label;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Theme t = Theme.current();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(selected ? t.accentSoft : t.surface);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
            g2.setColor(selected ? t.accent : t.fieldBorder);
            g2.setStroke(new BasicStroke(selected ? 2f : 1f));
            g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
            g2.setColor(selected ? t.accent : t.text);
            g2.setFont(Theme.UiFonts.of(Font.BOLD, 14));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(label, (getWidth() - fm.stringWidth(label)) / 2f, (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    }

    private record RouteInfo(Route route, List<Schedule> schedules) {
    }

    private static final class RouteRow extends JComponent {
        private final String name;
        private final String detail;
        private final String price;
        boolean selected;

        RouteRow(String name, String detail, String price) {
            this.name = name;
            this.detail = detail;
            this.price = price;
            setPreferredSize(new Dimension(396, 84));
            setMaximumSize(new Dimension(396, 84));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Theme t = Theme.current();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (selected) {
                g2.setColor(t.accentSoft);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                g2.setColor(t.accent);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
            }
            g2.setFont(Theme.UiFonts.of(Font.BOLD, 14));
            g2.setColor(t.text);
            FontMetrics nm = g2.getFontMetrics();
            int maxW = getWidth() - 40 - g2.getFontMetrics().stringWidth(price) - 8;
            if (nm.stringWidth(name) <= maxW) {
                g2.drawString(name, 20, 34);
            } else { // wrap on the last space that fits; second line stays inside the 84px row
                int cut = name.length();
                while (cut > 0 && (name.charAt(cut - 1) != ' ' || nm.stringWidth(name.substring(0, cut - 1)) > maxW)) {
                    cut--;
                }
                cut = cut == 0 ? name.length() / 2 : cut - 1;
                g2.drawString(name.substring(0, cut).trim(), 20, 26);
                g2.drawString(FitLabel.clip(name.substring(cut).trim(), getWidth() - 40, nm), 20, 42);
                setToolTipText(name);
            }
            g2.setColor(t.accent);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(price, getWidth() - 16 - fm.stringWidth(price), 34);
            g2.setFont(Theme.UiFonts.of(Font.PLAIN, 12));
            g2.setColor(t.textFaint);
            g2.drawString(detail, 20, 62);
            g2.dispose();
        }
    }

    static String frequency(List<Schedule> day, DayType dt) {
        if (day.isEmpty()) {
            return "No service on " + (dt == DayType.WEEKEND ? "Weekend" : "Weekday");
        }
        int best = Integer.MAX_VALUE;
        for (int i = 1; i < day.size(); i++) {
            int gap = (int) ChronoUnit.MINUTES.between(day.get(i - 1).getDepartureTime(), day.get(i).getDepartureTime());
            if (gap > 0) {
                best = Math.min(best, gap);
            }
        }
        return best == Integer.MAX_VALUE ? "1 departure" : "Every " + best + " min";
    }

    private static int tripMinutes(Route route) {
        return route.getStops().stream().mapToInt(RouteStop::getOffsetMinutes).max().orElse(0);
    }

    /** One clickable route in the list: name and price on one line (name ends with "…"), details below. */
    private static final class RouteItem extends JPanel {
        boolean selected;

        RouteItem(String name, String detail, String price, Runnable onClick) {
            setLayout(new BorderLayout(Theme.SP_12, 2));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            JLabel title = new JLabel(name);
            title.setFont(Theme.UiFonts.of(Font.BOLD, 14));
            title.setForeground(Theme.current().text);
            title.setToolTipText(name);
            title.setMinimumSize(new Dimension(40, 20));
            title.setPreferredSize(new Dimension(10, 20)); // takes what is left of the row, long names end with "…"
            JLabel cost = new JLabel(price);
            cost.setFont(Theme.UiFonts.of(Font.BOLD, 14));
            cost.setForeground(Theme.current().accent);
            JLabel info = new JLabel(detail);
            info.setFont(Theme.UiFonts.of(Font.PLAIN, 12));
            info.setForeground(Theme.current().textFaint);
            JPanel top = new JPanel(new BorderLayout(Theme.SP_12, 0));
            top.setOpaque(false);
            top.add(title, BorderLayout.CENTER);
            top.add(cost, BorderLayout.EAST);
            add(top, BorderLayout.NORTH);
            add(info, BorderLayout.CENTER);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    onClick.run();
                }
            });
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(super.getPreferredSize().width, 76);
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (selected) {
                Theme t = Theme.current();
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(t.accentSoft);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                g2.setColor(t.accent);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
                g2.dispose();
            }
        }
    }

    static JComponent routes(Screens.Ctx ctx) {
        Theme t = Theme.current();
        boolean weekend = LocalDate.now().getDayOfWeek() == DayOfWeek.SATURDAY || LocalDate.now().getDayOfWeek() == DayOfWeek.SUNDAY;
        JTextField search = FormKit.textField("Search route or stop");
        search.setPreferredSize(new Dimension(300, 42));
        search.putClientProperty("JTextField.placeholderText", "Search route or stop");
        JComboBox<String> day = Screens.selectBox("Day type", 160, "Weekday", "Weekend");
        day.setSelectedIndex(weekend ? 1 : 0);
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        filters.setOpaque(false);
        filters.add(search);
        filters.add(Box.createHorizontalStrut(Theme.SP_16));
        filters.add(day);

        JPanel rows = new JPanel();
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        rows.setOpaque(false);
        JPanel rowsTop = new JPanel(new BorderLayout());
        rowsTop.setOpaque(false);
        rowsTop.add(rows, BorderLayout.NORTH);
        CardPanel list = new CardPanel();
        JPanel listBody = new JPanel(new BorderLayout(0, Theme.SP_12));
        listBody.setOpaque(false);
        listBody.add(UiKit.title("Routes"), BorderLayout.NORTH);
        listBody.add(Screens.scrollable(rowsTop), BorderLayout.CENTER);
        list.add(listBody, BorderLayout.CENTER);
        CardPanel detail = new CardPanel();
        JPanel detailBody = new JPanel(new BorderLayout());
        detailBody.setOpaque(false);
        detail.add(detailBody, BorderLayout.CENTER);

        JPanel split = new JPanel(new java.awt.GridBagLayout());
        split.setOpaque(false);
        java.awt.GridBagConstraints gc = new java.awt.GridBagConstraints();
        gc.fill = java.awt.GridBagConstraints.BOTH;
        gc.weighty = 1;
        gc.weightx = 4;
        gc.insets = new java.awt.Insets(0, 0, 0, Theme.SP_20);
        list.setMinimumSize(new Dimension(280, 200));
        list.setPreferredSize(new Dimension(380, 540));
        split.add(list, gc);
        gc.weightx = 6;
        gc.insets = new java.awt.Insets(0, 0, 0, 0);
        detail.setMinimumSize(new Dimension(300, 200));
        detail.setPreferredSize(new Dimension(520, 540));
        split.add(detail, gc);

        JPanel content = new JPanel(new BorderLayout(0, Theme.SP_16));
        content.setOpaque(false);
        content.add(filters, BorderLayout.NORTH);
        content.add(split, BorderLayout.CENTER);

        List<RouteInfo> all = new ArrayList<>();
        RouteInfo[] selected = {null};
        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            DayType dt = day.getSelectedIndex() == 1 ? DayType.WEEKEND : DayType.WEEKDAY;
            String q = search.getText().trim().toLowerCase();
            List<RouteInfo> shown = all.stream().filter(r -> q.isEmpty()
                    || r.route().getRouteName().toLowerCase().contains(q)
                    || r.route().getStartPoint().toLowerCase().contains(q)
                    || r.route().getEndPoint().toLowerCase().contains(q)
                    || r.route().getStops().stream().anyMatch(s -> s.getName().toLowerCase().contains(q))).toList();
            if (selected[0] == null || !shown.contains(selected[0])) {
                selected[0] = shown.isEmpty() ? null : shown.get(0);
            }
            rows.removeAll();
            for (RouteInfo info : shown) {
                RouteItem row = new RouteItem(info.route().getRouteName(),
                        frequency(forDay(info.schedules(), dt), dt) + " · " + tripMinutes(info.route()) + " min trip",
                        rm(ctx.trips.calculateFare(info.route(), ctx.passenger())), () -> {
                            selected[0] = info;
                            render[0].run();
                        });
                row.selected = info == selected[0];
                rows.add(row);
                rows.add(Box.createVerticalStrut(Theme.SP_8));
            }
            rows.revalidate();
            rows.repaint();
            detailBody.removeAll();
            if (selected[0] == null) {
                detailBody.add(UiKit.labelSecondary("No routes match your search."), BorderLayout.NORTH);
            } else {
                detailBody.add(routeDetail(ctx, selected[0], dt), BorderLayout.CENTER);
            }
            detailBody.revalidate();
            detailBody.repaint();
        };
        search.addActionListener(e -> render[0].run());
        search.getDocument().addDocumentListener((SimpleDoc) () -> render[0].run());
        day.addActionListener(e -> render[0].run());
        detailBody.add(UiKit.labelSecondary("Loading routes..."), BorderLayout.NORTH);

        Async.run(() -> {
            List<RouteInfo> loaded = new ArrayList<>();
            for (Route r : ctx.routes.listRoutes()) {
                loaded.add(new RouteInfo(ctx.routes.getRoute(r.getRouteId()), ctx.routes.schedulesForRoute(r.getRouteId())));
            }
            return loaded;
        }, List.of(), new Async.Handler<List<RouteInfo>>() {
            @Override
            public void onSuccess(List<RouteInfo> loaded) {
                all.addAll(loaded);
                render[0].run();
            }

            @Override
            public void onError(AppException error) {
                detailBody.removeAll();
                JLabel err = UiKit.labelSecondary(error.getMessage());
                err.setForeground(t.errorText);
                detailBody.add(err, BorderLayout.NORTH);
                detailBody.revalidate();
                detailBody.repaint();
            }
        });
        return page("Routes & schedules", "Stops, ETAs and departures per route", content);
    }

    @FunctionalInterface
    private interface SimpleDoc extends javax.swing.event.DocumentListener {
        void changed();

        @Override
        default void insertUpdate(javax.swing.event.DocumentEvent e) {
            changed();
        }

        @Override
        default void removeUpdate(javax.swing.event.DocumentEvent e) {
            changed();
        }

        @Override
        default void changedUpdate(javax.swing.event.DocumentEvent e) {
            changed();
        }
    }

    /** Right-hand card: next departures as three tiles, then the stops with their ETA, then the record button. */
    private static JComponent routeDetail(Screens.Ctx ctx, RouteInfo info, DayType dt) {
        Theme t = Theme.current();
        Route route = info.route();
        String dayWord = dt == DayType.WEEKEND ? "weekend" : "weekday";
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setOpaque(false);
        JLabel name = UiKit.title(route.getRouteName());
        name.setToolTipText(route.getRouteName());
        body.add(left(name));
        body.add(left(UiKit.caption("Next departures · " + dayWord)));
        body.add(Box.createVerticalStrut(Theme.SP_12));

        List<Schedule> day = forDay(info.schedules(), dt);
        LocalTime now = LocalTime.now();
        List<Schedule> next = new ArrayList<>(day.stream().filter(s -> !s.getDepartureTime().isBefore(now)).limit(3).toList());
        int upcoming = next.size();
        for (int i = 0; next.size() < 3 && i < day.size(); i++) {
            if (!next.contains(day.get(i))) {
                next.add(day.get(i));
            }
        }
        if (next.isEmpty()) {
            body.add(left(UiKit.labelSecondary("No " + dayWord + " departures.")));
        } else {
            JPanel tiles = new JPanel(new java.awt.GridLayout(1, 3, Theme.SP_12, 0));
            tiles.setOpaque(false);
            for (int i = 0; i < 3; i++) {
                if (i >= next.size()) {
                    tiles.add(Box.createGlue());
                    continue;
                }
                Schedule s = next.get(i);
                CardPanel tile = new CardPanel(t.rowHover);
                tile.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
                JPanel col = new JPanel();
                col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
                col.setOpaque(false);
                JLabel time = new JLabel(s.getDepartureTime().toString());
                time.setFont(Theme.UiFonts.of(Font.BOLD, 18));
                time.setForeground(t.text);
                String bus = s.getVehicle() == null ? "—" : s.getVehicle().getVehicleName();
                JLabel busLabel = UiKit.caption(bus);
                // electric buses report "IN_SERVICE (Battery: 78%)": only the leading word is the status
                String status = s.getVehicle() == null ? "IN_SERVICE" : s.getVehicle().getStatus().split(" ")[0];
                String eta;
                Theme.Tone tone = Theme.Tone.INFO;
                if (!"IN_SERVICE".equals(status) && !"IDLE".equals(status)) {
                    eta = status.charAt(0) + status.substring(1).toLowerCase().replace('_', ' ');
                    tone = Theme.Tone.WARN;
                } else if (i < upcoming) {
                    long m = ChronoUnit.MINUTES.between(now, s.getDepartureTime());
                    eta = m < 60 ? m + " min" : (m / 60) + " h " + (m % 60) + " min";
                } else {
                    eta = "Tomorrow";
                }
                col.add(left(time));
                col.add(left(busLabel));
                col.add(Box.createVerticalStrut(Theme.SP_8));
                col.add(left(Pills.tone(eta, tone)));
                tile.add(col, BorderLayout.CENTER);
                tiles.add(tile);
            }
            body.add(left(tiles));
        }
        body.add(Box.createVerticalStrut(Theme.SP_16));
        JLabel stopsTitle = new JLabel("Stops & ETA");
        stopsTitle.setFont(Theme.UiFonts.of(Font.BOLD, 13));
        stopsTitle.setForeground(t.textSecondary);
        body.add(left(stopsTitle));
        body.add(Box.createVerticalStrut(Theme.SP_8));

        Schedule ref = next.isEmpty() ? null : next.get(0);
        List<RouteStop> stops = route.getStops();
        for (int i = 0; i < stops.size(); i++) {
            RouteStop stop = stops.get(i);
            boolean first = i == 0;
            boolean last = i == stops.size() - 1;
            JPanel line = new JPanel(new BorderLayout(Theme.SP_12, 0));
            line.setOpaque(false);
            line.add(new StopMark(first, last), BorderLayout.WEST);
            JLabel stopName = new JLabel(stop.getName());
            stopName.setFont(Theme.UiFonts.of(Font.BOLD, 14));
            stopName.setForeground(t.text);
            JLabel stopEta = new JLabel(ref == null ? "+" + stop.getOffsetMinutes() + " min"
                    : Screens.TIME_FMT.format(ref.etaAt(stop)));
            stopEta.setFont(Theme.UiFonts.of(Font.BOLD, 13));
            stopEta.setForeground(t.textSecondary);
            line.add(stopName, BorderLayout.CENTER);
            line.add(stopEta, BorderLayout.EAST);
            line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            line.setPreferredSize(new Dimension(10, 40));
            body.add(left(line));
        }
        body.add(Box.createVerticalGlue());
        body.add(Box.createVerticalStrut(Theme.SP_16));

        JButton rec = Buttons.primary("Record this trip");
        rec.setPreferredSize(new Dimension(200, 40));
        rec.setEnabled(ref != null);
        rec.addActionListener(e -> {
            Schedule s = ref;
            BigDecimal fare = ctx.trips.calculateFare(route, ctx.passenger());
            if (!ConfirmDialog.confirm(rec, "Record this trip",
                    route.getRouteName() + " at " + Screens.TIME_FMT.format(s.getDepartureTime()) + " for " + rm(fare)
                            + ". Charged to your pass.", "Record trip")) {
                return;
            }
            recordTrip(ctx, rec, route, s, null);
        });
        body.add(left(rec));
        return body;
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }

    /** Timeline marker for one stop: a dot with a line running down to the next stop. */
    private static final class StopMark extends JComponent {
        private final boolean first;
        private final boolean last;

        StopMark(boolean first, boolean last) {
            this.first = first;
            this.last = last;
            setPreferredSize(new Dimension(18, 40));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Theme t = Theme.current();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int cx = getWidth() / 2;
            int cy = getHeight() / 2;
            g2.setColor(t.accent);
            if (!last) {
                g2.fillRect(cx - 1, cy, 3, getHeight() - cy);
            }
            if (!first) {
                g2.fillRect(cx - 1, 0, 3, cy);
            }
            g2.fillOval(cx - 8, cy - 8, 17, 17);
            if (!first) {
                g2.setColor(t.surface);
                g2.fillOval(cx - 5, cy - 5, 11, 11);
            }
            g2.dispose();
        }
    }

    private static void recordTrip(Screens.Ctx ctx, Component anchor, Route route, Schedule schedule, Runnable after) {
        Async.run(() -> ctx.trips.recordTrip(ctx.session, route.getRouteId(), schedule.getScheduleId(),
                        schedule.getVehicle().getVehicleId(), LocalDateTime.now()), List.of(),
                new Async.Handler<TripRecord>() {
                    @Override
                    public void onSuccess(TripRecord trip) {
                        refreshPassenger(ctx, () -> {
                            if (after != null) {
                                after.run();
                            }
                            showReceipt(ctx, anchor, trip, true);
                        });
                    }

                    @Override
                    public void onError(AppException error) {
                        Toast.showError(anchor, error.getMessage());
                    }
                });
    }

    static JComponent record(Screens.Ctx ctx) {
        Theme t = Theme.current();
        boolean student = hasDiscount(ctx.passenger());
        JPanel root = root();
        JPanel details = card(root, 264, 104, 600, 612, "Trip details", null);
        JComboBox<Route> route = combo(details, 284, 180, 560, "Route");
        JComboBox<String> from = combo(details, 284, 258, 272, "From stop");
        JComboBox<String> to = combo(details, 572, 258, 272, "To stop");
        JComboBox<Schedule> departure = combo(details, 284, 336, 272, "Departure");
        JComboBox<String> pay = combo(details, 572, 336, 272, "Pay with", "Travel pass balance");
        put(details, new Rect(t.accentSoft, null, 0, 8), 284, 410, 560, 64);
        text(details, 300, 436, "Pass balance", 12, true, t.textSecondary, LEFT);
        JPanel dynBal = mk(false, 264, 104, 600, 612);
        put(details, dynBal, 264, 104, 600, 612);
        JButton confirm = button(details, Buttons.primary("Confirm & pay"), 284, 648, 260, 44);
        JButton cancel = button(details, Buttons.secondary("Cancel"), 556, 648, 140, 44);
        confirm.setEnabled(false);

        JPanel fare = card(root, 884, 104, 364, 612, "Fare summary", null);
        JPanel dyn = mk(false, 884, 104, 364, 612);
        put(fare, dyn, 884, 104, 364, 612);
        JPanel how = mk(true, 904, 560, 324, 132);
        put(fare, how, 904, 560, 324, 132);
        text(how, 920, 588, "How fares work", 13, true, t.text, LEFT);
        text(how, 920, 612, "Fare = base fare × (1 − discount).", 12, false, t.textSecondary, LEFT);
        text(how, 920, 632, "Students: 20% · Regular: 0%.", 12, false, t.textSecondary, LEFT);
        text(how, 920, 652, "Voided trips are refunded in full.", 12, false, t.textSecondary, LEFT);

        Runnable paintFare = () -> {
            dynBal.removeAll();
            text(dynBal, 300, 458, rm(balanceOf(ctx)), 16, true, t.accent, LEFT);
            boolean noPass = ctx.passenger() == null || ctx.passenger().getTravelPass() == null;
            link(dynBal, noPass ? (student ? "Get verified" : "Buy pass") : "Top up", 828, 452, () -> {
                if (noPass) {
                    // no pass yet: top-up cannot work. Students verify (their pass opens by itself), others buy one.
                    StudentScreens.reopen(root, student ? "Verification" : "My pass");
                } else {
                    topUpPrompt(ctx, root, () -> {
                    });
                }
            });
            dyn.removeAll();
            Route r = (Route) route.getSelectedItem();
            if (r != null) {
                BigDecimal base = r.getBaseFare();
                BigDecimal pays = ctx.trips.calculateFare(r, ctx.passenger());
                BigDecimal off = base.subtract(pays);
                String[][] lines = {{"Base fare", rm(base)}, {"Passenger type", student ? "Student" : "Regular"},
                        {"Discount", student ? "−" + rm(off) + " (" + percent(ctx.passenger()) + ")" : "—"}};
                for (int i = 0; i < lines.length; i++) {
                    int y = 168 + i * 44;
                    text(dyn, 904, y, lines[i][0], 14, false, t.textSecondary, LEFT);
                    text(dyn, 1228, y, lines[i][1], 14, true, student && i == 2 ? t.successText : t.text, RIGHT);
                }
                hline(dyn, 904, 1228, 296, t.border);
                text(dyn, 904, 336, "You pay", 16, true, t.text, LEFT);
                text(dyn, 1228, 336, rm(pays), 26, true, t.accent, RIGHT);
                text(dyn, 904, 372, "Balance after trip", 13, false, t.textFaint, LEFT);
                BigDecimal after = balanceOf(ctx).subtract(pays);
                boolean negative = after.signum() < 0;
                text(dyn, 1228, 372, rm(after), 13, true, negative ? t.errorText : t.textSecondary, RIGHT);
                if (negative) {
                    text(dyn, 904, 392, "Top up your pass first.", 12, false, t.errorText, LEFT);
                }
                if (student) {
                    pill(dyn, 904, student && balanceOf(ctx).subtract(pays).signum() < 0 ? 412 : 398, "Student discount applied", Theme.Tone.PURPLE, false, 12);
                }
            }
            dynBal.revalidate();
            dynBal.repaint();
            dyn.revalidate();
            dyn.repaint();
        };
        route.addActionListener(e -> {
            Route r = (Route) route.getSelectedItem();
            departure.removeAllItems();
            confirm.setEnabled(false);
            if (r == null) {
                return;
            }
            from.removeAllItems();
            from.addItem(r.getStartPoint());
            to.removeAllItems();
            to.addItem(r.getEndPoint());
            paintFare.run();
            Async.run(() -> ctx.routes.schedulesForRoute(r.getRouteId()), List.of(), new Async.Handler<List<Schedule>>() {
                @Override
                public void onSuccess(List<Schedule> schedules) {
                    for (Schedule s : schedules.stream().sorted(Comparator.comparing(Schedule::getDepartureTime)).toList()) {
                        departure.addItem(s);
                    }
                    confirm.setEnabled(departure.getItemCount() > 0);
                }

                @Override
                public void onError(AppException error) {
                    Toast.showError(root, error.getMessage());
                }
            });
        });
        route.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> tb, Object v, int r, boolean s, boolean f) {
                return super.getListCellRendererComponent(tb, v instanceof Route rt ? rt.getRouteName() : v, r, s, f);
            }
        });
        departure.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> tb, Object v, int r, boolean s, boolean f) {
                String label = v instanceof Schedule sc ? "Today · " + Screens.TIME_FMT.format(sc.getDepartureTime()) : "";
                return super.getListCellRendererComponent(tb, label, r, s, f);
            }
        });
        confirm.addActionListener(e -> {
            Route r = (Route) route.getSelectedItem();
            Schedule s = (Schedule) departure.getSelectedItem();
            if (r == null || s == null) {
                Toast.showWarning(root, "Choose a route and departure first.");
                return;
            }
            confirm.setEnabled(false);
            recordTrip(ctx, root, r, s, paintFare);
            Async.run(() -> null, List.of(), new Async.Handler<Object>() {
                @Override
                public void onSuccess(Object v) {
                    confirm.setEnabled(true);
                }
            });
        });
        cancel.addActionListener(e -> {
            if (route.getItemCount() > 0) {
                route.setSelectedIndex(0);
            }
        });
        Async.run(() -> ctx.routes.listRoutes(), List.of(), new Async.Handler<List<Route>>() {
            @Override
            public void onSuccess(List<Route> routes) {
                for (Route r : routes) {
                    route.addItem(r);
                }
                if (route.getItemCount() > 0) {
                    route.setSelectedIndex(0);
                }
                refreshPassenger(ctx, paintFare);
            }

            @Override
            public void onError(AppException error) {
                Toast.showError(root, error.getMessage());
            }
        });
        paintFare.run();
        return page("Record a trip", "Fare and discount are shown before anything is charged · demo, no real payment", root);
    }

    static JComponent history(Screens.Ctx ctx) {
        Theme t = Theme.current();
        JPanel root = root();
        JButton export = Buttons.secondary("Export");
        String[] captions = {"Trips this month", "Spent this month", "Saved with discount", "Most used stop"};
        JLabel[] values = new JLabel[4];
        for (int i = 0; i < 4; i++) {
            JPanel c = card(root, 264 + i * 251, 104, 233, 100, null, null);
            text(c, 284 + i * 251, 136, captions[i], 13, false, t.textSecondary, LEFT);
            Font vf = Theme.UiFonts.of(Font.BOLD, 28);
            FitLabel fv = new FitLabel("—", vf); // shrinks to 16px, then ellipsis + tooltip (card inner width 193)
            fv.setForeground(t.text);
            FontMetrics vm = fv.getFontMetrics(vf);
            values[i] = put(c, fv, 284 + i * 251, 178 - vm.getAscent(), 193, vm.getHeight());
        }
        JPanel tableCard = card(root, 264, 224, 984, 492, null, null);
        StandardTable table = new StandardTable(new String[]{"Date", "Route", "From → To", "Fare", "Status"}, false);
        table.table().setRowHeight(52);
        flat(table);
        table.setColumnWidths(130, 260, 270, 110, 100);
        table.setPillColumns(4);
        put(tableCard, table, 284, 244, 944, 400);
        table.setEmptyState("No trips yet. Record your first trip.", null, null);
        JButton view = button(tableCard, Buttons.secondary("View receipt"), 1088, 662, 140, 36);
        view.setEnabled(false);
        List<TripRecord> shown = new ArrayList<>();

        Runnable load = () -> Async.run(() -> ctx.trips.myTrips(ctx.session), List.of(),
                new Async.Handler<List<TripRecord>>() {
                    @Override
                    public void onSuccess(List<TripRecord> trips) {
                        shown.clear();
                        shown.addAll(trips.stream().sorted(Comparator.comparing(TripRecord::getBoardedAt).reversed()).toList());
                        List<Object[]> data = new ArrayList<>();
                        for (TripRecord tr : shown) {
                            data.add(new Object[]{STAMP.format(tr.getBoardedAt()), tr.getRoute().getRouteName(),
                                    tr.getRoute().getStartPoint() + " → " + tr.getRoute().getEndPoint(), rm(tr.getFare()),
                                    tr.isVoided() ? "Voided" : "Paid"});
                        }
                        table.setRows(data);
                        LocalDate today = LocalDate.now();
                        List<TripRecord> month = shown.stream().filter(x -> !x.isVoided()
                                && x.getBoardedAt().getMonth() == today.getMonth()
                                && x.getBoardedAt().getYear() == today.getYear()).toList();
                        BigDecimal spent = month.stream().map(TripRecord::getFare).reduce(BigDecimal.ZERO, BigDecimal::add);
                        BigDecimal saved = month.stream().map(x -> x.getRoute().getBaseFare().subtract(x.getFare()))
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                        Map<String, Integer> use = new HashMap<>();
                        month.forEach(x -> use.merge(x.getRoute().getStartPoint(), 1, Integer::sum));
                        values[0].setText(String.valueOf(month.size()));
                        values[1].setText(rm(spent));
                        values[2].setText(rm(saved));
                        values[3].setText(use.entrySet().stream().max(Map.Entry.comparingByValue())
                                .map(Map.Entry::getKey).orElse("—"));
                        view.setEnabled(!shown.isEmpty());
                        if (!shown.isEmpty()) {
                            table.table().setRowSelectionInterval(0, 0);
                        }
                    }

                    @Override
                    public void onError(AppException error) {
                        table.showError(error.getMessage(), null);
                    }
                });
        view.addActionListener(e -> {
            int row = table.selectedRow();
            if (row >= 0 && row < shown.size()) {
                showReceipt(ctx, root, shown.get(row), false);
            }
        });
        export.addActionListener(e -> exportCsv(root, shown));
        load.run();
        return page("Trip history", "Your recorded trips · "
                + LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy")), root, export);
    }

    private static void exportCsv(Component anchor, List<TripRecord> trips) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export trip history");
        chooser.setSelectedFile(new File("trip-history.csv"));
        if (chooser.showSaveDialog(anchor) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        StringBuilder sb = new StringBuilder("Boarded,Route,From,To,Fare (RM),Status\n");
        for (TripRecord tr : trips) {
            sb.append(Screens.DATE_TIME.format(tr.getBoardedAt())).append(",\"").append(tr.getRoute().getRouteName())
                    .append("\",\"").append(tr.getRoute().getStartPoint()).append("\",\"").append(tr.getRoute().getEndPoint())
                    .append("\",").append(tr.getFare().setScale(2, RoundingMode.HALF_UP)).append(',')
                    .append(tr.isVoided() ? "Voided" : "Paid").append('\n');
        }
        try {
            java.nio.file.Files.writeString(chooser.getSelectedFile().toPath(), sb.toString());
            Toast.showSuccess(anchor, "Exported " + trips.size() + " trips.");
        } catch (java.io.IOException ex) {
            Toast.showError(anchor, "Export failed. Please try again.");
        }
    }

    /** Receipt card at design position (440,110), 400x580. fresh = right after recording. */
    private static JPanel receiptBody(Screens.Ctx ctx, TripRecord trip, boolean fresh) {
        Theme t = Theme.current();
        JPanel c = mk(true, 440, 110, 400, 580);
        Route r = trip.getRoute();
        Passenger p = trip.getPassenger();
        put(c, new Dot(t.successBg, null, null, t.successText), 614, 142, 52, 52);
        text(c, 640, 176, "✓", 22, true, t.successText, CENTER);
        text(c, 640, 226, "Trip recorded", 20, true, t.text, CENTER);
        text(c, 640, 248, "Receipt TR-" + trip.getTripId() + " · " + LONG_STAMP.format(trip.getBoardedAt()), 12, false, t.textFaint, CENTER);
        BigDecimal off = r.getBaseFare().subtract(trip.getFare());
        String[][] rows = {{"Passenger", p.getName()}, {"Route", r.getRouteName()}, {"From", r.getStartPoint()},
                {"To", r.getEndPoint()}, {"Base fare", rm(r.getBaseFare())},
                {"Discount", off.signum() > 0 ? "−" + rm(off) + " (" + percent(p) + ")" : "—"}};
        for (int i = 0; i < rows.length; i++) {
            int y = 296 + i * 38;
            text(c, 468, y, rows[i][0], 13, false, t.textSecondary, LEFT);
            text(c, 812, y, rows[i][1], 13, true, t.text, RIGHT);
        }
        hline(c, 468, 812, 528, t.border);
        text(c, 468, 566, "Total paid", 16, true, t.text, LEFT);
        text(c, 812, 566, rm(trip.getFare()), 22, true, t.accent, RIGHT);
        text(c, 468, 592, (fresh ? "Balance remaining " : "Current balance ") + rm(balanceOf(ctx)), 12, false, t.textFaint, LEFT);
        return c;
    }

    /** Modal receipt (design 26): Print and Done (design 26). */
    static void showReceipt(Screens.Ctx ctx, Component parent, TripRecord trip, boolean fresh) {
        Theme t = Theme.current();
        Window owner = UiKit.windowOf(parent);
        JDialog dialog = new JDialog(owner, "Trip receipt", JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel body = receiptBody(ctx, trip, fresh);
        JButton print = button(body, Buttons.secondary("Print"), 468, 624, 166, 40);
        JButton done = button(body, Buttons.primary("Done"), 646, 624, 166, 40);
        print.addActionListener(e -> Screens.printReceipt(trip, body));
        done.addActionListener(e -> dialog.dispose());
        JPanel frame = new JPanel(new BorderLayout());
        frame.setBackground(t.background);
        frame.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        frame.add(body, BorderLayout.CENTER);
        dialog.setContentPane(frame);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        Async.keyboard(body, done::doClick, done::doClick);
        dialog.setVisible(true);
    }

    /** Whole window of design 26: history page under a scrim with the receipt card (screenshots). */
    public static JPanel receiptOverHistory(Screens.Ctx ctx, TripRecord trip) {
        Theme t = Theme.current();
        AppShell shell = new AppShell(ctx);
        shell.navigate("history");
        JPanel scrim = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setComposite(AlphaComposite.SrcOver.derive(0.45f));
                g2.setColor(t.text);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        scrim.setOpaque(false);
        JPanel body = receiptBody(ctx, trip, true);
        body.setBounds(440, 110, 400, 580);
        button(body, Buttons.secondary("Print"), 468, 624, 166, 40);
        button(body, Buttons.primary("Done"), 646, 624, 166, 40);
        scrim.add(body);
        JPanel stack = new JPanel();
        stack.setLayout(new OverlayLayout(stack));
        stack.add(scrim);
        stack.add(shell.rootPanel());
        return stack;
    }

    // keep Consumer import honest for future callbacks
    @SuppressWarnings("unused")
    private static final Consumer<Object> NOOP = o -> {
    };
}
