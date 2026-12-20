package org.ucsiUni.ui.screen;

import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.Trackable;
import org.ucsiUni.core.model.TransportVehicle;
import org.ucsiUni.core.model.VehicleStatus;
import org.ucsiUni.core.service.AdminService;
import org.ucsiUni.core.service.OperationsService.Alert;
import org.ucsiUni.core.service.OperationsService.AlertType;
import org.ucsiUni.core.service.OperationsService.NetworkHealth;
import org.ucsiUni.core.service.OperationsService.RouteHealth;
import org.ucsiUni.core.service.OperationsService.StudentRequest;
import org.ucsiUni.shared.AppException;
import org.ucsiUni.shared.Money;
import org.ucsiUni.ui.component.Async;
import org.ucsiUni.ui.component.Buttons;
import org.ucsiUni.ui.component.CardPanel;
import org.ucsiUni.ui.component.FitLabel;
import org.ucsiUni.ui.component.Pills;
import org.ucsiUni.ui.component.StatCard;
import org.ucsiUni.ui.component.Toast;
import org.ucsiUni.ui.component.UiKit;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

final class AdminScreens {

    static {
        ScreenRegistry.register("dashboard", AdminScreens::dashboard);
        ScreenRegistry.register("fleet", c -> listPage("Fleet", "Buses and electric buses", Screens.adminVehiclesScreen(c)));
        ScreenRegistry.register("passengers", c -> listPage("Passengers",
                "Accounts, pass balances and discount type", Screens.adminPassengersScreen(c)));
        ScreenRegistry.register("approvals", AdminScreens::approvals);
        ScreenRegistry.register("admin-routes", c -> listPage("Routes",
                "Manage stops and travel times", Screens.adminRoutesScreen(c)));
        ScreenRegistry.register("schedules", c -> listPage("Schedules",
                "Departures by route, vehicle and day type", Screens.adminSchedulesScreen(c)));
        ScreenRegistry.register("admin-trips", c -> listPage("All trips",
                "Every recorded trip. Voiding refunds the fare.", Screens.adminTripsScreen(c)));
        ScreenRegistry.register("tracking", AdminScreens::tracking);
        ScreenRegistry.register("alerts", AdminScreens::alerts);
    }

    private AdminScreens() {
    }

    /** Page with header actions taken from the body's "pts.actions" client property. */
    private static JComponent listPage(String title, String subtitle, JPanel body) {
        JComponent[] actions = (JComponent[]) body.getClientProperty("pts.actions");
        return Screens.page(title, subtitle, body, actions == null ? new JComponent[0] : actions);
    }

    private static JPanel column() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        return p;
    }

    private static <T extends JComponent> T left(T c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }

    private static JPanel flow(int align, Component... parts) {
        JPanel p = new JPanel(new FlowLayout(align, 0, 0));
        p.setOpaque(false);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                p.add(Box.createHorizontalStrut(Theme.SP_12));
            }
            p.add(parts[i]);
        }
        return p;
    }

    private static Theme.Tone statusTone(String label) {
        String s = label == null ? "" : label.toLowerCase();
        if (s.contains("disrupt")) {
            return Theme.Tone.ERR;
        }
        if (s.contains("delay") || s.contains("charg") || s.contains("maint")) {
            return Theme.Tone.WARN;
        }
        if (s.contains("normal") || s.contains("service") || s.contains("time")) {
            return Theme.Tone.OK;
        }
        return Theme.Tone.NEUTRAL;
    }

    private static JPanel slotWith(String loading) {
        JPanel slot = new JPanel(new BorderLayout());
        slot.setOpaque(false);
        slot.add(Screens.loadingCard(loading), BorderLayout.CENTER);
        return slot;
    }

    private static void show(JPanel slot, Component c) {
        slot.removeAll();
        slot.add(c, BorderLayout.CENTER);
        slot.revalidate();
        slot.repaint();
    }

    private static JPanel titledCard(String title, String sub, Component body) {
        CardPanel card = new CardPanel();
        JPanel inner = column();
        inner.add(left(UiKit.title(title)));
        if (sub != null) {
            inner.add(left(UiKit.caption(sub)));
        }
        inner.add(Box.createVerticalStrut(0));
        inner.add(left((JComponent) body));
        card.add(inner, BorderLayout.CENTER);
        return card;
    }

    private static void setSubtitle(JComponent page, String text) {
        for (Component c : allOf(page)) {
            if (c instanceof JLabel l && "page-subtitle".equals(l.getName())) {
                l.setText(text);
                return;
            }
        }
    }

    private static List<Component> allOf(Component root) {
        List<Component> out = new ArrayList<>();
        out.add(root);
        if (root instanceof java.awt.Container k) {
            for (Component c : k.getComponents()) {
                out.addAll(allOf(c));
            }
        }
        return out;
    }

    static JComponent dashboard(Screens.Ctx ctx) {
        JPanel slot = slotWith("Loading dashboard...");
        JButton publish = Buttons.primary("Publish alert");
        JButton export = Buttons.secondary("Export report");
        JPanel page = Screens.page("Operations dashboard", dashboardSubtitle(java.time.LocalDateTime.now()), slot, export, publish);
        publish.addActionListener(e -> Toast.showInfo(page, "Open Alerts & notices to publish a new alert."));
        export.addActionListener(e -> Toast.showInfo(page, "Report export is a demo action."));
        Async.run(() -> new Dash(ctx.admin.dashboard(ctx.session), ctx.admin.listVehicles(ctx.session)), List.of(), new Async.Handler<Dash>() {
            @Override
            public void onSuccess(Dash dash) {
                AdminService.DashboardStats stats = dash.stats();
                show(slot, dashboardBody(ctx, stats, dash.vehicles()));
            }

            @Override
            public void onError(AppException error) {
                show(slot, Screens.errorCard(error.getMessage(), null));
            }
        });
        return page;
    }

    /** Design subtitle: "Network overview · live · Sat 19 Dec 2026, 08:10". */
    static String dashboardSubtitle(java.time.LocalDateTime now) {
        return "Network overview · live · "
                + now.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm", java.util.Locale.ENGLISH));
    }

    private record Dash(AdminService.DashboardStats stats, List<org.ucsiUni.core.model.TransportVehicle> vehicles) {
    }

    /** Design stat(): 100px card, muted label, 28px value, pill right of the value (baseline-aligned). */
    static JComponent stat(String label, String value, String delta, Theme.Tone tone) {
        CardPanel card = new CardPanel(Theme.current().surface);
        card.setLayout(new BorderLayout());
        card.setBorder(new EmptyBorder(Theme.SP_16, Theme.SP_20, Theme.SP_16, Theme.SP_16));
        card.setPreferredSize(new Dimension(180, 100));
        card.setMinimumSize(new Dimension(0, 100));
        JLabel cap = UiKit.labelSecondary(label);
        cap.setFont(Theme.UiFonts.of(java.awt.Font.PLAIN, 13));
        JLabel val = new FitLabel(value, Theme.UiFonts.statValue());
        val.setForeground(Theme.current().text);
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.add(val, BorderLayout.CENTER);
        if (delta != null && !delta.isBlank()) {
            JPanel bottom = new JPanel(new BorderLayout());
            bottom.setOpaque(false);
            bottom.setBorder(new EmptyBorder(0, 0, 6, 0));
            bottom.add(Pills.label(delta, tone, 11), BorderLayout.SOUTH);
            row.add(bottom, BorderLayout.EAST);
        }
        card.add(cap, BorderLayout.NORTH);
        card.add(row, BorderLayout.CENTER);
        card.getAccessibleContext().setAccessibleName(label);
        return card;
    }

    private static JComponent divider() {
        JPanel d = new JPanel();
        d.setBackground(Theme.current().border);
        d.setPreferredSize(new Dimension(1, 1));
        d.setMaximumSize(new Dimension(Short.MAX_VALUE, 1));
        return d;
    }

    /** Sidebar navigation by its visible label (no navigate hook in Ctx). */
    private static void goTo(Component from, String label) {
        java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(from);
        for (Component c : allOf(w == null ? from : w)) {
            if (c instanceof javax.swing.AbstractButton b && b.getText() != null && b.getText().startsWith(label)) {
                b.doClick();
                return;
            }
        }
    }

    private static JComponent dashboardBody(Screens.Ctx ctx, AdminService.DashboardStats stats,
                                            List<org.ucsiUni.core.model.TransportVehicle> vehicles) {
        Map<VehicleStatus, Long> by = stats.vehiclesByStatus() == null ? Map.of() : stats.vehiclesByStatus();
        long inService = by.getOrDefault(VehicleStatus.IN_SERVICE, 0L);
        long charging = by.getOrDefault(VehicleStatus.CHARGING, 0L);
        NetworkHealth health = ctx.feeds.networkHealth();

        JPanel cards = new JPanel(new GridLayout(1, 4, 18, 0));
        cards.setOpaque(false);
        cards.add(stat("Vehicles in service", inService + " / " + stats.vehicleCount(),
                charging > 0 ? charging + " charging" : null, Theme.Tone.WARN));
        cards.add(stat("Passengers", String.valueOf(stats.passengerCount()),
                stats.accountCount() + " accounts", Theme.Tone.OK));
        cards.add(stat("Trips today", health.tripsToday(), health.revenueToday() + " collected", Theme.Tone.OK));
        cards.add(stat("Open incidents", String.valueOf(health.openIncidents()), health.incidentsNote(),
                Theme.Tone.ERR));

        // Route performance (demo table, pills drawn by Pills = JLabel based).
        JPanel table = new JPanel(new java.awt.GridBagLayout());
        table.setOpaque(false);
        double[] weights = {238, 104, 70, 62, 64};
        int[] rowIdx = {0};
        java.util.function.Consumer<Component[]> addRow = cells -> {
            for (int i = 0; i < cells.length; i++) {
                java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
                c.gridx = i;
                c.gridy = rowIdx[0];
                c.weightx = weights[i];
                c.fill = java.awt.GridBagConstraints.HORIZONTAL;
                c.anchor = java.awt.GridBagConstraints.WEST;
                c.insets = new java.awt.Insets(rowIdx[0] == 0 ? 5 : Theme.SP_12, 0, 11, Theme.SP_8);
                table.add(cells[i], c);
            }
            rowIdx[0]++;
            java.awt.GridBagConstraints dc = new java.awt.GridBagConstraints();
            dc.gridx = 0;
            dc.gridy = rowIdx[0]++;
            dc.gridwidth = cells.length;
            dc.fill = java.awt.GridBagConstraints.HORIZONTAL;
            table.add(divider(), dc);
        };
        addRow.accept(new Component[]{faint("Route"), faint("Status"), faint("Trips 7d"),
            faint("Departures"), faint("Vehicles")});
        for (RouteHealth r : health.routes()) {
            JPanel pill = new JPanel(new java.awt.GridBagLayout());
            pill.setOpaque(false);
            java.awt.GridBagConstraints pc = new java.awt.GridBagConstraints();
            pc.anchor = java.awt.GridBagConstraints.WEST;
            pc.weightx = 1;
            pill.add(Pills.tone(r.status().label(), statusTone(r.status().label())), pc);
            JLabel name = UiKit.label(r.route());
            name.setFont(Theme.UiFonts.bodyBold());
            name.setToolTipText(r.route());
            name.setPreferredSize(new Dimension(150, name.getPreferredSize().height)); // long names end with "…"
            name.setMinimumSize(new Dimension(60, name.getPreferredSize().height));
            addRow.accept(new Component[]{name, pill, UiKit.label(String.valueOf(r.trips7d())),
                UiKit.label(String.valueOf(r.departures())), UiKit.label(String.valueOf(r.vehicles()))});
        }
        JButton addRoute = Buttons.secondary("Add route");
        addRoute.addActionListener(e -> goTo(addRoute, "Routes"));
        JButton editTt = Buttons.secondary("Edit timetable");
        editTt.addActionListener(e -> goTo(editTt, "Schedules"));
        JPanel perf = new JPanel(new BorderLayout());
        perf.setOpaque(false);
        JPanel tableTop = new JPanel(new BorderLayout());
        tableTop.setOpaque(false);
        tableTop.add(table, BorderLayout.NORTH);
        JScrollPane tableScroll = Screens.scrollable(tableTop); // every route stays reachable
        tableScroll.setPreferredSize(new Dimension(10, 300));
        tableScroll.setMinimumSize(new Dimension(10, 120));
        tableScroll.getAccessibleContext().setAccessibleName("Route performance list");
        perf.add(tableScroll, BorderLayout.NORTH);
        JPanel btns = flow(FlowLayout.LEFT, addRoute, editTt);
        btns.setBorder(new EmptyBorder(Theme.SP_8, 0, 0, 0));
        perf.add(btns, BorderLayout.CENTER);
        JPanel statusCard = titledCard("Route performance", null, perf);

        // Fleet status (design structure, real counts).
        long dieselRun = vehicles.stream().filter(v -> v instanceof org.ucsiUni.core.model.Bus
                && !(v instanceof org.ucsiUni.core.model.ElectricBus)
                && v.getStatus().startsWith("IN_SERVICE")).count(); // electric adds " (Battery: n%)"
        long evRun = vehicles.stream().filter(v -> v instanceof org.ucsiUni.core.model.ElectricBus
                && v.getStatus().startsWith("IN_SERVICE")).count(); // electric adds " (Battery: n%)"
        String evText = evRun + " running" + (charging > 0 ? " · " + charging + " charging" : "");
        JPanel fleetBox = column();
        String[][] fleetRows = {{"Diesel buses", dieselRun + " running", "OK"},
            {"Electric buses", evText, charging > 0 ? "WARN" : "OK"},
            {"Maintenance", String.valueOf(by.getOrDefault(VehicleStatus.MAINTENANCE, 0L)), "NEUTRAL"}};
        for (int i = 0; i < fleetRows.length; i++) {
            JPanel r = new JPanel(new BorderLayout());
            r.setOpaque(false);
            JLabel nm = UiKit.label(fleetRows[i][0]);
            nm.setFont(Theme.UiFonts.bodyBold());
            r.add(nm, BorderLayout.WEST);
            r.add(flow(FlowLayout.RIGHT, Pills.tone(fleetRows[i][1], Theme.Tone.valueOf(fleetRows[i][2]))),
                    BorderLayout.EAST);
            r.setBorder(new EmptyBorder(13, 0, 14, 0));
            fleetBox.add(left(r));
            if (i < fleetRows.length - 1) {
                fleetBox.add(left(divider()));
            }
        }
        // Every vehicle with its live status; the list scrolls inside the card.
        JPanel vehicleList = column();
        for (org.ucsiUni.core.model.TransportVehicle v : vehicles) {
            JPanel r = new JPanel(new BorderLayout());
            r.setOpaque(false);
            JLabel nm = UiKit.label(v.getVehicleName());
            nm.setFont(Theme.UiFonts.bodyBold());
            r.add(nm, BorderLayout.WEST);
            r.add(flow(FlowLayout.RIGHT, Pills.statusText(v.getStatus())), BorderLayout.EAST);
            r.setBorder(new EmptyBorder(6, 0, 6, 4));
            vehicleList.add(left(r));
        }
        JScrollPane vehicleScroll = Screens.scrollable(vehicleList);
        vehicleScroll.setPreferredSize(new Dimension(10, 90));
        vehicleScroll.setMinimumSize(new Dimension(10, 60));
        vehicleScroll.getAccessibleContext().setAccessibleName("Fleet vehicles list");
        JPanel fleetTop = new JPanel(new BorderLayout());
        fleetTop.setOpaque(false);
        fleetTop.add(fleetBox, BorderLayout.NORTH);
        fleetTop.add(vehicleScroll, BorderLayout.CENTER);
        JPanel fleetCard = titledCard("Fleet status", null, fleetTop);

        // Student approvals (demo).
        JPanel apprSlot = new JPanel(new BorderLayout());
        apprSlot.setOpaque(false);
        JPanel apprCard = titledCard("Student approvals · " + ctx.feeds.pendingCount() + " pending", null, apprSlot);
        fillApprovalMini(ctx, apprSlot, apprCard);

        JPanel right = new JPanel(new java.awt.GridBagLayout());
        right.setOpaque(false);
        java.awt.GridBagConstraints rc = new java.awt.GridBagConstraints();
        rc.fill = java.awt.GridBagConstraints.BOTH;
        rc.gridx = 0;
        rc.weightx = 1;
        rc.gridy = 0;
        rc.weighty = 228;
        rc.insets = new java.awt.Insets(0, 0, 20, 0);
        right.add(fleetCard, rc);
        rc.gridy = 1;
        rc.weighty = 244;
        rc.insets = new java.awt.Insets(0, 0, 0, 0);
        right.add(apprCard, rc);
        JPanel main = new JPanel(new java.awt.GridBagLayout()) {
            @Override
            public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                return new Dimension(d.width, Math.max(d.height, 492)); // design: cards 492px tall
            }
        };
        main.setOpaque(false);
        java.awt.GridBagConstraints gc = new java.awt.GridBagConstraints();
        gc.fill = java.awt.GridBagConstraints.BOTH;
        gc.weighty = 1;
        gc.gridy = 0;
        gc.weightx = 578;
        gc.gridx = 0;
        gc.insets = new java.awt.Insets(0, 0, 0, 20);
        main.add(statusCard, gc);
        gc.weightx = 386;
        gc.gridx = 1;
        gc.insets = new java.awt.Insets(0, 0, 0, 0);
        main.add(right, gc);

        // Width is capped: children (long route names) must shrink, never push the page wider than the viewport.
        JPanel body = new JPanel(new BorderLayout(Theme.SP_16, 20)) {
            @Override
            public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                return new Dimension(Math.min(d.width, 984), d.height);
            }

            @Override
            public Dimension getMinimumSize() {
                return new Dimension(0, 0);
            }
        };
        body.setOpaque(false);
        body.add(cards, BorderLayout.NORTH);
        body.add(main, BorderLayout.CENTER);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(body, BorderLayout.NORTH);
        return top;
    }

    private static String pretty(VehicleStatus s) {
        String n = s.name().replace('_', ' ').toLowerCase();
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    private static JLabel faint(String text) {
        JLabel l = UiKit.caption(text);
        l.setForeground(Theme.current().textFaint);
        return l;
    }

    private static void fillApprovalMini(Screens.Ctx ctx, JPanel slot, JPanel card) {
        JPanel list = column();
        List<StudentRequest> pending = ctx.feeds.pendingRequests();
        for (int i = 0; i < Math.min(2, pending.size()); i++) {
            StudentRequest req = pending.get(i);
            JPanel who = column();
            JLabel nm = UiKit.label(req.name());
            nm.setFont(Theme.UiFonts.bodyBold());
            who.add(left(nm));
            who.add(left(UiKit.caption(req.institution() + " · " + req.studentId())));
            JButton ok = Buttons.primary("Approve");
            JButton no = Buttons.secondary("Reject");
            ok.setPreferredSize(Screens.fit(ok, 70, 36));
            no.setPreferredSize(Screens.fit(no, 58, 36));
            for (JButton b : new JButton[]{ok, no}) {
                b.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 13));
                b.putClientProperty("FlatLaf.style", "arc: 16; focusWidth: 0; margin: 0,0,0,0");
            }
            ok.addActionListener(e -> decide(ctx, req, true, card));
            no.addActionListener(e -> decide(ctx, req, false, card));
            JPanel r = new JPanel(new BorderLayout());
            r.setOpaque(false);
            r.setBorder(new EmptyBorder(13, 0, 14, 0));
            r.add(who, BorderLayout.CENTER);
            r.add(flow(FlowLayout.RIGHT, ok, no), BorderLayout.EAST);
            list.add(left(r));
            if (i == 0 && pending.size() > 1) {
                list.add(left(divider()));
            }
        }
        if (pending.isEmpty()) {
            list.add(left(UiKit.labelSecondary("No pending requests.")));
        }
        JButton all = new JButton("View all requests →");
        all.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 13));
        all.setForeground(Theme.current().accent);
        all.setBorderPainted(false);
        all.setContentAreaFilled(false);
        all.setFocusPainted(false);
        all.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        all.setMargin(new java.awt.Insets(0, 0, 0, 0));
        all.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        all.addActionListener(e -> goTo(all, "Student approvals"));
        list.add(Box.createVerticalStrut(Theme.SP_8));
        list.add(left(all));
        slot.removeAll();
        slot.add(list, BorderLayout.NORTH);
        slot.revalidate();
        slot.repaint();
    }

    /** Approve/reject from the dashboard card: re-render the card and its heading count. */
    private static void decide(Screens.Ctx ctx, StudentRequest req, boolean approve, JPanel card) {
        if (approve) {
            ctx.feeds.approve(req.id());
        } else {
            ctx.feeds.reject(req.id());
        }
        Toast.show(card, approve ? Toast.Kind.SUCCESS : Toast.Kind.INFO,
                (approve ? "Approved " : "Rejected ") + req.name() + ". " + ctx.feeds.pendingCount() + " pending.");
        goTo(card, "Dashboard"); // reload the whole page and the sidebar badge from the database
    }

    private static JPanel findSlot(JPanel card) {
        for (Component c : allOf(card)) {
            if (c instanceof JPanel p && p.getLayout() instanceof BorderLayout && p != card && !p.isOpaque()
                    && p.getParent() != null && p.getParent().getParent() == card.getComponent(0)) {
                return p;
            }
        }
        return null;
    }

    static JComponent approvals(Screens.Ctx ctx) {
        JPanel root = new JPanel(new GridLayout(1, 2, Theme.SP_16, Theme.SP_16));
        root.setOpaque(false);
        JPanel listBox = column();
        JPanel detailBox = column();
        JButton approveSel = Buttons.primary("Approve selected");
        JPanel page = Screens.page("Student approvals", ctx.feeds.pendingCount()
                + " pending · students press Verify, you approve here", root, approveSel);
        List<JCheckBox> checks = new ArrayList<>();
        StudentRequest[] current = new StudentRequest[1];
        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            listBox.removeAll();
            detailBox.removeAll();
            checks.clear();
            List<StudentRequest> pending = ctx.feeds.pendingRequests();
            setSubtitle(page, ctx.feeds.pendingCount()
                    + " pending · students press Verify, you approve here");
            if (current[0] == null || pending.stream().noneMatch(r -> r.id().equals(current[0].id()))) {
                current[0] = pending.isEmpty() ? null : pending.get(0);
            }
            if (pending.isEmpty()) {
                listBox.add(left(UiKit.labelSecondary("No pending requests.")));
            }
            for (StudentRequest req : pending) {
                JCheckBox box = new JCheckBox();
                box.setOpaque(false);
                box.putClientProperty("req", req);
                box.getAccessibleContext().setAccessibleName("Select " + req.name());
                checks.add(box);
                JPanel who = column();
                who.add(left(UiKit.label(req.name())));
                who.add(left(UiKit.caption(req.institution() + " · " + req.studentId())));
                JPanel r = new JPanel(new BorderLayout(Theme.SP_12, 0));
                r.setOpaque(current[0] != null && current[0].id().equals(req.id()));
                if (r.isOpaque()) {
                    r.setBackground(Theme.current().accentSoft);
                }
                r.setBorder(new EmptyBorder(Theme.SP_8, Theme.SP_8, Theme.SP_8, Theme.SP_8));
                JPanel boxSlot = new JPanel(new java.awt.GridBagLayout());
                boxSlot.setOpaque(false);
                boxSlot.add(box);
                r.add(boxSlot, BorderLayout.WEST);
                r.add(who, BorderLayout.CENTER);
                r.add(flow(FlowLayout.RIGHT, UiKit.caption(req.ago()), Pills.warning("Pending")), BorderLayout.EAST);
                r.setMaximumSize(new Dimension(Short.MAX_VALUE, 64));
                r.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
                r.addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseClicked(java.awt.event.MouseEvent e) {
                        current[0] = req;
                        render[0].run();
                    }
                });
                listBox.add(left(r));
                listBox.add(Box.createVerticalStrut(Theme.SP_4));
            }
            StudentRequest c = current[0];
            if (c != null) {
                String[][] kv = {{"Name", c.name()}, {"Student ID", c.studentId()}, {"Institution", c.institution()},
                    {"Email", c.email()}, {"Submitted", c.submitted()}};
                for (String[] p : kv) {
                    detailBox.add(left(UiKit.caption(p[0])));
                    detailBox.add(left(UiKit.label(p[1])));
                    detailBox.add(Box.createVerticalStrut(Theme.SP_8));
                }
                detailBox.add(left(idCardPlaceholder(c.studentId())));
                JButton ok = Buttons.primary("Approve");
                JButton no = Buttons.destructive("Reject");
                ok.setPreferredSize(Screens.fit(ok, 156, 44));
                no.setPreferredSize(Screens.fit(no, 156, 44));
                ok.addActionListener(e -> {
                    ctx.feeds.approve(c.id());
                    Toast.showSuccess(page, "Approved " + c.name() + ". The 20% student discount applies.");
                    render[0].run();
                });
                no.addActionListener(e -> {
                    ctx.feeds.reject(c.id());
                    Toast.showInfo(page, "Rejected " + c.name() + ".");
                    render[0].run();
                });
                detailBox.add(Box.createVerticalStrut(Theme.SP_12));
                detailBox.add(left(flow(FlowLayout.LEFT, ok, no)));
                detailBox.add(left(UiKit.caption("Approving applies the 20% student discount.")));
            } else {
                detailBox.add(left(UiKit.labelSecondary("Select a request to see its details.")));
            }
            approveSel.setEnabled(!pending.isEmpty());
            listBox.revalidate();
            listBox.repaint();
            detailBox.revalidate();
            detailBox.repaint();
            root.revalidate();
            root.repaint();
        };
        approveSel.addActionListener(e -> {
            int n = 0;
            for (JCheckBox box : new ArrayList<>(checks)) {
                if (box.isSelected()) {
                    ctx.feeds.approve(((StudentRequest) box.getClientProperty("req")).id());
                    n++;
                }
            }
            if (n == 0 && current[0] != null) {
                ctx.feeds.approve(current[0].id());
                n = 1;
            }
            Toast.showSuccess(page, "Approved " + n + " request" + (n == 1 ? "" : "s") + ".");
            render[0].run();
        });
        root.add(titledCard("Pending requests", null, listBox));
        root.add(titledCard("Request details", null, detailBox));
        render[0].run();
        return page;
    }

    /** Design "Student ID card preview": 324x150 box, two centred lines (demo, no real upload). */
    static String idCardFileName(String studentId) {
        String digits = studentId == null ? "" : studentId.replaceAll("\\D", "");
        return "student-id-" + (digits.length() > 4 ? digits.substring(digits.length() - 4) : digits) + ".jpg \u00B7 240 KB";
    }

    private static JComponent idCardPlaceholder(String studentId) {
        Theme t = Theme.current();
        JPanel box = new JPanel(new java.awt.GridBagLayout()) {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(t.surfaceMuted);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                g2.setColor(t.border);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                g2.dispose();
            }
        };
        box.setOpaque(false);
        JPanel lines = column();
        JLabel a = UiKit.label("Student ID card (uploaded)");
        a.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 13));
        a.setForeground(t.textFaint);
        JLabel b = UiKit.caption(idCardFileName(studentId));
        b.setForeground(t.textFaint);
        a.setAlignmentX(Component.CENTER_ALIGNMENT);
        b.setAlignmentX(Component.CENTER_ALIGNMENT);
        lines.add(a);
        lines.add(Box.createVerticalStrut(4));
        lines.add(b);
        box.add(lines);
        box.setPreferredSize(new Dimension(324, 150));
        box.setMaximumSize(new Dimension(324, 150));
        box.getAccessibleContext().setAccessibleName("Student ID card preview (placeholder)");
        return box;
    }

    static JComponent tracking(Screens.Ctx ctx) {
        JPanel slot = slotWith("Loading vehicle locations...");
        JButton refresh = Buttons.secondary("Refresh");
        JPanel page = Screens.page("Vehicle tracking", "Live location text per vehicle (no map)", slot, refresh);
        Runnable load = () -> Async.run(() -> {
            List<TransportVehicle> vs = ctx.isAdmin() ? ctx.admin.listVehicles(ctx.session) : ctx.routes.vehicles();
            return new ArrayList<Trackable>(vs);
        }, List.of(refresh), new Async.Handler<List<Trackable>>() {
            @Override
            public void onSuccess(List<Trackable> list) {
                setSubtitle(page, "Live location text per vehicle (no map) · updated "
                        + LocalTime.now().withNano(0));
                show(slot, trackingGrid(list));
            }

            @Override
            public void onError(AppException error) {
                show(slot, Screens.errorCard(error.getMessage(), null));
            }
        });
        refresh.addActionListener(e -> load.run());
        load.run();
        return page;
    }

    private static JComponent trackingGrid(List<Trackable> list) {
        if (list.isEmpty()) {
            return Screens.trackingPanel(list);
        }
        JPanel grid = new JPanel(new GridLayout(0, 2, Theme.SP_16, Theme.SP_16));
        grid.setOpaque(false);
        for (Trackable t : list) {
            grid.add(trackCard(t));
        }
        if (list.size() % 2 == 1) {
            JPanel pad = new JPanel();
            pad.setOpaque(false);
            grid.add(pad);
        }
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(grid, BorderLayout.NORTH);
        return Screens.scrollable(top);
    }

    private static JComponent trackCard(Trackable t) {
        CardPanel card = new CardPanel();
        String name = "Vehicle";
        String info = "";
        if (t instanceof TransportVehicle v) {
            name = v.getVehicleName();
            info = v.getVehicleType() + " · Capacity " + v.getCapacity();
            if (v.getCurrentRoute() != null && !v.getCurrentRoute().isBlank()) {
                info = v.getCurrentRoute() + " · " + info;
            }
        }
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(UiKit.title(name), BorderLayout.CENTER);
        head.add(flow(FlowLayout.RIGHT, Pills.statusText(t.getStatus())), BorderLayout.EAST);
        JPanel loc = new CardPanel(Theme.current().background, Theme.current().background);
        JPanel locIn = column();
        locIn.add(left(UiKit.caption("Current location")));
        locIn.add(left(UiKit.label(String.valueOf(t.getLocation()))));
        loc.add(locIn, BorderLayout.CENTER);
        JPanel in = column();
        in.add(left(head));
        in.add(left(UiKit.caption(info)));
        in.add(Box.createVerticalStrut(Theme.SP_8));
        in.add(left(loc));
        in.add(Box.createVerticalStrut(Theme.SP_8));
        in.add(left(UiKit.caption("Trackable · getLocation()")));
        card.add(in, BorderLayout.CENTER);
        card.setPreferredSize(new Dimension(400, 190));
        return card;
    }

    static JComponent alerts(Screens.Ctx ctx) {
        JPanel root = new JPanel(new GridLayout(1, 2, Theme.SP_16, Theme.SP_16));
        root.setOpaque(false);
        JPanel listBox = column();
        JButton newAlert = Buttons.primary("New alert");
        JPanel page = Screens.page("Alerts & notices", "Messages shown to passengers on the home screen", root, newAlert);

        JComboBox<AlertType> type = new JComboBox<>(AlertType.values());
        type.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> l, Object v, int i, boolean s,
                                                          boolean f) {
                return super.getListCellRendererComponent(l, v instanceof AlertType a ? a.label() : v, i, s, f);
            }
        });
        JComboBox<String> route = new JComboBox<>(new String[]{"All routes"});
        JTextArea message = new JTextArea(4, 20);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        message.getAccessibleContext().setAccessibleName("Message");
        JTextField until = new JTextField("Today, 22:00");
        until.getAccessibleContext().setAccessibleName("Show until");
        type.getAccessibleContext().setAccessibleName("Type");
        route.getAccessibleContext().setAccessibleName("Route");
        JLabel error = UiKit.caption(" ");
        error.setForeground(Theme.current().error);
        JButton publish = Buttons.primary("Publish alert");

        Async.run(() -> ctx.routes.listRoutes(), List.of(), new Async.Handler<List<Route>>() {
            @Override
            public void onSuccess(List<Route> routes) {
                for (Route r : routes) {
                    route.addItem(r.getRouteName());
                }
            }

            @Override
            public void onError(AppException e) {
                // keep "All routes" only
            }
        });

        Runnable render = () -> {
            listBox.removeAll();
            for (Alert a : ctx.feeds.alerts()) {
                CardPanel c = alertCard(a);
                c.setMaximumSize(new Dimension(Short.MAX_VALUE, 130));
                listBox.add(left(c));
                listBox.add(Box.createVerticalStrut(Theme.SP_8));
            }
            listBox.revalidate();
            listBox.repaint();
        };
        publish.addActionListener(e -> {
            try {
                Object sel = route.getSelectedItem();
                ctx.feeds.publish((AlertType) type.getSelectedItem(), sel == null ? "All routes" : sel.toString(),
                        message.getText().trim(), until.getText().trim());
                error.setText(" ");
                message.setText("");
                Toast.showSuccess(page, "Alert published.");
                render.run();
            } catch (IllegalArgumentException ex) {
                error.setText("Message and show-until are required.");
            }
        });
        newAlert.addActionListener(e -> message.requestFocusInWindow());
        JButton preview = Buttons.secondary("Preview");
        preview.addActionListener(e -> {
            Object sel = route.getSelectedItem();
            String problem = previewProblem(message.getText(), until.getText());
            if (problem != null) {
                error.setText(problem);
                return;
            }
            error.setText(" ");
            showAlertPreview(page, new Alert("preview", (AlertType) type.getSelectedItem(),
                    sel == null ? "All routes" : sel.toString(), message.getText().trim(), until.getText().trim()));
        });
        JPanel form = column();
        for (Object[] f : new Object[][]{{"Type", type}, {"Route", route}, {"Message", new JScrollPane(message)},
            {"Show until", until}}) {
            form.add(left(UiKit.caption((String) f[0])));
            form.add(Box.createVerticalStrut(Theme.SP_4));
            JComponent c = (JComponent) f[1];
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            c.setMaximumSize(new Dimension(Short.MAX_VALUE, c instanceof JScrollPane ? 120 : 40));
            form.add(c);
            form.add(Box.createVerticalStrut(Theme.SP_12));
        }
        form.add(left(error));
        form.add(left(publish));
        form.add(Box.createVerticalStrut(Theme.SP_12));
        form.add(left(preview));

        root.add(titledCard("Active alerts", null, Screens.scrollable(listBox)));
        root.add(titledCard("Publish alert", null, form));
        render.run();
        return page;
    }

    /** Same validation text as Publish (OperationsService.publish rejects blank message / show-until). */
    static String previewProblem(String message, String until) {
        return message == null || message.isBlank() || until == null || until.isBlank()
                ? "Message and show-until are required." : null;
    }

    private static CardPanel alertCard(Alert a) {
        CardPanel c = new CardPanel(Theme.current().surface);
        JPanel in = column();
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(flow(FlowLayout.LEFT, Pills.tone(a.type().label(), toneOf(a.type()))), BorderLayout.WEST);
        top.add(UiKit.caption(a.showUntil()), BorderLayout.EAST);
        in.add(left(top));
        in.add(Box.createVerticalStrut(Theme.SP_8));
        JLabel title = UiKit.label(a.route());
        title.setFont(Theme.UiFonts.bodyBold());
        in.add(left(title));
        in.add(left(UiKit.labelSecondary("<html><body style='width:300px'>"
                + a.message().replace("&", "&amp;").replace("<", "&lt;") + "</body></html>")));
        c.add(in, BorderLayout.CENTER);
        return c;
    }

    private static void showAlertPreview(Component anchor, Alert a) {
        java.awt.Window owner = UiKit.windowOf(anchor);
        javax.swing.JDialog dialog = new javax.swing.JDialog(owner, "Alert preview",
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        JPanel body = new JPanel(new BorderLayout(0, Theme.SP_16));
        body.setBackground(Theme.current().background);
        body.setBorder(new EmptyBorder(Theme.SP_20, Theme.SP_20, Theme.SP_20, Theme.SP_20));
        JLabel head = UiKit.title("As passengers will see it");
        body.add(head, BorderLayout.NORTH);
        body.add(alertCard(a), BorderLayout.CENTER);
        JButton close = Buttons.primary("Close");
        close.addActionListener(e -> dialog.dispose());
        JPanel south = flow(FlowLayout.RIGHT, close);
        body.add(south, BorderLayout.SOUTH);
        dialog.setContentPane(body);
        dialog.getRootPane().setDefaultButton(close);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(420, 0));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static Theme.Tone toneOf(AlertType t) {
        return switch (t) {
            case DELAY -> Theme.Tone.WARN;
            case DISRUPTION -> Theme.Tone.ERR;
            case ACCESS -> Theme.Tone.INFO;
            default -> Theme.Tone.NEUTRAL;
        };
    }
}
