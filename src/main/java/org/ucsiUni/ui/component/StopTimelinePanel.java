package org.ucsiUni.ui.component;

import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.RouteStop;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.service.RouteScheduleService;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Vertical stop timeline; ETA is shown per schedule when one is supplied. */
public class StopTimelinePanel extends JPanel {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final int ROW_HEIGHT = 44;
    private static final int DOT = 14;

    public StopTimelinePanel(Route route, List<Schedule> schedules, RouteScheduleService service) {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        if (route == null || route.getStops() == null || route.getStops().isEmpty()) {
            JLabel empty = UiKit.caption("No stops recorded for this route yet.");
            add(empty);
            return;
        }
        List<RouteStop> stops = route.getStops();
        Schedule first = schedules == null || schedules.isEmpty() ? null : schedules.get(0);
        for (int i = 0; i < stops.size(); i++) {
            add(stopRow(stops.get(i), i, stops.size(), first, service));
            if (i < stops.size() - 1) {
                add(Box.createVerticalStrut(Theme.SP_4));
            }
        }
        scheduleEtaNote(schedules, route, first, service);
    }

    private void scheduleEtaNote(List<Schedule> schedules, Route route, Schedule first,
                                 RouteScheduleService service) {
        if (schedules == null || schedules.isEmpty()) {
            return;
        }
        add(Box.createVerticalStrut(Theme.SP_12));
        JLabel heading = UiKit.caption("ETAs use the first schedule below for preview; "
                + "pick a schedule in the table for its exact times.");
        ((javax.swing.JComponent) heading).setAlignmentX(Component.LEFT_ALIGNMENT);
        add(heading);
        if (first != null && service != null) {
            JLabel preview = UiKit.caption("Preview departure " + TIME.format(first.getDepartureTime())
                    + " - " + first.getDayType());
            ((javax.swing.JComponent) preview).setAlignmentX(Component.LEFT_ALIGNMENT);
            add(Box.createVerticalStrut(Theme.SP_4));
            add(preview);
        }
    }

    private Component stopRow(RouteStop stop, int index, int total, Schedule schedule,
                              RouteScheduleService service) {
        Theme theme = Theme.current();
        JPanel row = new JPanel();
        row.setOpaque(false);
        row.setLayout(new javax.swing.GroupLayout(row));
        javax.swing.GroupLayout layout = (javax.swing.GroupLayout) row.getLayout();
        layout.setAutoCreateGaps(true);
        layout.setAutoCreateContainerGaps(false);

        boolean first = index == 0;
        boolean last = index == total - 1;
        DotPanel dot = new DotPanel(first || last, theme.accent, theme.surface);
        dot.setPreferredSize(new Dimension(28, ROW_HEIGHT));

        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        String name = stop.getName() + (first ? "  - Start" : last ? "  - End" : "");
        JLabel nameLabel = new JLabel(name);
        nameLabel.setFont(Theme.UiFonts.bodyBold());
        nameLabel.setForeground(theme.text);
        JLabel offsetLabel = new JLabel("+" + stop.getOffsetMinutes() + " min");
        offsetLabel.setFont(Theme.UiFonts.caption());
        offsetLabel.setForeground(theme.textSecondary);
        texts.add(nameLabel);
        texts.add(offsetLabel);

        JLabel etaLabel = new JLabel(etaText(stop, schedule, service));
        etaLabel.setFont(Theme.UiFonts.body());
        etaLabel.setForeground(theme.text);
        etaLabel.setHorizontalAlignment(JLabel.RIGHT);

        layout.setHorizontalGroup(layout.createSequentialGroup()
                .addComponent(dot, Theme.SP_32, Theme.SP_32, Theme.SP_32)
                .addComponent(texts, 0, 320, Short.MAX_VALUE)
                .addComponent(etaLabel, Theme.SP_32 + Theme.SP_32,
                        Theme.SP_32 + Theme.SP_32,
                        Theme.SP_32 + Theme.SP_32 + Theme.SP_32));
        layout.setVerticalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                .addComponent(dot, ROW_HEIGHT, ROW_HEIGHT, ROW_HEIGHT)
                .addComponent(texts)
                .addComponent(etaLabel));

        // Vertical connector drawn behind dots via a custom paint on the row.
        row.putClientProperty("timelineLast", last);
        return row;
    }

    private String etaText(RouteStop stop, Schedule schedule, RouteScheduleService service) {
        if (schedule == null) {
            return "—";
        }
        try {
            LocalTime eta = service == null ? schedule.etaAt(stop) : service.etaAt(schedule, stop);
            return TIME.format(eta);
        } catch (RuntimeException ignored) {
            return "—";
        }
    }

    /** Dot + connecting line rendered by the row itself through this child. */
    private static final class DotPanel extends JPanel {
        private final boolean filled;
        private final Color accent;
        private final Color surface;

        private DotPanel(boolean filled, Color accent, Color surface) {
            this.filled = filled;
            this.accent = accent;
            this.surface = surface;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int cx = getWidth() / 2;
            // Connector spine (2px accent) runs the full height of each dot cell.
            g2.setColor(accent);
            g2.fillRect(cx - 1, 0, 2, getHeight());
            int x = cx - DOT / 2;
            int y = (getHeight() - DOT) / 2;
            if (filled) {
                g2.setColor(accent);
                g2.fillOval(x, y, DOT, DOT);
            } else {
                g2.setColor(surface);
                g2.fillOval(x, y, DOT, DOT);
                g2.setColor(accent);
                g2.drawOval(x, y, DOT - 1, DOT - 1);
            }
            g2.dispose();
        }
    }

    /** Measures tabular ETA text without importing extra fonts. */
    public static int etaWidth(String text) {
        JLabel probe = new JLabel(text);
        probe.setFont(Theme.UiFonts.body());
        FontMetrics metrics = probe.getFontMetrics(probe.getFont());
        return metrics.stringWidth(text);
    }
}
