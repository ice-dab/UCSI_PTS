package org.ucsiUni.ui.screen;

import org.ucsiUni.core.model.Role;
import org.ucsiUni.core.model.StudentPassenger;
import org.ucsiUni.ui.component.Async;
import org.ucsiUni.ui.component.CardPanel;
import org.ucsiUni.ui.component.Pills;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class AppShell {
    /** True after a key press, false after a mouse press: focus ring only for keyboard users. */
    private static volatile boolean keyboardMode;

    static {
        java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            keyboardMode = event instanceof java.awt.event.KeyEvent;
        }, java.awt.AWTEvent.KEY_EVENT_MASK | java.awt.AWTEvent.MOUSE_EVENT_MASK);
    }

    /** One sidebar entry. key = routing key, label = exact design text. */
    public record NavItem(String key, String label, String title, String subtitle) {
    }

    private final Screens.Ctx ctx;
    private final JFrame frame = new JFrame(Theme.APP_NAME + " - Public Transportation System");
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();
    private String currentKey;
    private boolean loggedInMode;

    public AppShell(Screens.Ctx ctx) {
        this.ctx = ctx;
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(1100, 720));
        frame.setSize(new Dimension(1280, 800));
        ctx.onLogin = this::showShell;
        ctx.refreshUserChip = () -> {
            if (loggedInMode) {
                buildShell(currentKey);
                frame.revalidate();
                frame.repaint();
            }
        };
        wireSidebarOrLogin();
        frame.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                frame.revalidate();
                frame.repaint();
            }
        });
    }

    public JFrame frame() {
        return frame;
    }

    /** Root panel rendered by ScreenshotTool at exactly 1280x800 (no frame insets). */
    public JPanel rootPanel() {
        return (JPanel) frame.getContentPane();
    }

    public String currentKey() {
        return currentKey;
    }

    public void showLogin() {
        loggedInMode = false;
        wireSidebarOrLogin();
        frame.revalidate();
        frame.repaint();
    }

    /** Screenshot/test hook: show the register screen inside the login frame. */
    public void showRegister() {
        loggedInMode = false;
        frame.setContentPane(Screens.registerScreen(ctx, () -> {
        }));
        frame.revalidate();
        frame.repaint();
    }

    public void showShell() {
        loggedInMode = true;
        buildShell(currentKey);
        frame.revalidate();
        frame.repaint();
    }

    public void navigate(String key) {
        loggedInMode = true;
        buildShell(key);
        frame.revalidate();
        frame.repaint();
    }

    private void wireSidebarOrLogin() {
        Theme.setAccent(Theme.Accent.ADMIN);
        frame.setContentPane(Screens.loginScreen(ctx));
        currentKey = null;
    }

    /**
     * Nav entries for a role. Student only matters for Role.PASSENGER.
     * Keys: admin dashboard, fleet, passengers, approvals, admin-routes, schedules, admin-trips, tracking, alerts;
     * passenger home, nearest, pass, routes, record, history; student pass, nearest, routes, record, history, verification.
     */
    public static List<NavItem> navFor(Role role, boolean student) {
        List<NavItem> items = new ArrayList<>();
        if (role == Role.ADMIN) {
            items.add(new NavItem("dashboard", "Dashboard", "Operations dashboard", "Network overview"));
            items.add(new NavItem("fleet", "Fleet", "Fleet", "Buses and electric buses"));
            items.add(new NavItem("passengers", "Passengers", "Passengers", "Accounts, pass balances and discount type"));
            items.add(new NavItem("approvals", "Student approvals", "Student approvals",
                    "Verify student ID before applying the 20% discount"));
            items.add(new NavItem("admin-routes", "Routes", "Routes", "Manage routes and their stops"));
            items.add(new NavItem("schedules", "Schedules", "Schedules", "Departures by route, vehicle and day type"));
            items.add(new NavItem("admin-trips", "Trips", "All trips", "Every recorded trip. Voiding refunds the fare."));
            items.add(new NavItem("tracking", "Tracking", "Vehicle tracking", "Live location text per vehicle (no map)"));
            items.add(new NavItem("alerts", "Alerts & notices", "Alerts & notices",
                    "Messages shown to passengers on the home screen"));
            return items;
        }
        if (student) {
            items.add(new NavItem("pass", "My student pass", "Student travel", "Concession fares on every route \u00b7 20% off"));
        } else {
            items.add(new NavItem("home", "Home \u00b7 Plan journey", "Plan your journey", "Live service"));
            items.add(new NavItem("nearest", "Nearest stops", "Nearest stops",
                    "Status only \u2014 no map. Location fixed at UCSI University for the demo."));
            items.add(new NavItem("pass", "My pass", "My pass",
                    "Travel pass, balance and transactions \u00b7 demo, no real payment"));
        }
        if (student) {
            items.add(new NavItem("nearest", "Nearest stops", "Nearest stops",
                    "Status only \u2014 no map. Location fixed at UCSI University for the demo."));
        }
        items.add(new NavItem("routes", "Routes & schedules", "Routes & schedules", "Stops, ETAs and departures per route"));
        items.add(new NavItem("record", "Record trip", "Record a trip",
                "Fare and discount are shown before anything is charged \u00b7 demo, no real payment"));
        items.add(new NavItem("history", "Trip history", "Trip history", "Your recorded trips"));
        if (student) {
            items.add(new NavItem("verification", "Verification", "Verification",
                    "Keep your student status active to keep the 20% discount"));
        }
        return items;
    }

    /** Sidebar label texts for a role (nav-per-role test). */
    public static List<String> menuLabels(Role role, boolean student) {
        return navFor(role, student).stream().map(NavItem::label).toList();
    }

    private List<NavItem> menuItems() {
        return navFor(ctx.isAdmin() ? Role.ADMIN : Role.PASSENGER, ctx.passenger() instanceof StudentPassenger);
    }

    private void buildShell(String requestedKey) {
        Theme.setAccent(Theme.accentFor(ctx.isAdmin(), ctx.passenger() instanceof StudentPassenger));
        Theme theme = Theme.current();
        List<NavItem> items = menuItems();
        NavItem active = items.get(0);
        for (NavItem item : items) {
            if (item.key().equals(requestedKey)) {
                active = item;
            }
        }
        currentKey = active.key();

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(theme.background);
        root.add(buildSidebar(theme, items, active.key()), BorderLayout.WEST);

        JComponent page = pageFor(active);
        JPanel padded = new JPanel(new BorderLayout());
        padded.setOpaque(false);
        padded.setBorder(BorderFactory.createEmptyBorder(Theme.SP_32 - 3, Theme.SP_32, Theme.SP_32, Theme.SP_32) /* F10: title glyph top matches design */);
        padded.add(page, BorderLayout.CENTER);
        JScrollPane scroll = new JScrollPane(padded);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        root.add(scroll, BorderLayout.CENTER);

        frame.setContentPane(root);
        frame.setTitle(Theme.APP_NAME + " - " + active.title());
    }

    private JComponent pageFor(NavItem item) {
        Function<Screens.Ctx, JComponent> plugged = ScreenRegistry.page(item.key());
        if (plugged != null) {
            return plugged.apply(ctx);
        }
        JPanel content = switch (item.key()) {
            case "pass" -> Screens.passScreen(ctx);
            case "routes" -> Screens.routesScreen(ctx);
            case "record" -> Screens.tripRecordScreen(ctx);
            case "history" -> Screens.tripHistoryScreen(ctx);
            case "dashboard" -> Screens.adminDashboardScreen(ctx);
            case "fleet" -> Screens.adminVehiclesScreen(ctx);
            case "passengers" -> Screens.adminPassengersScreen(ctx);
            case "admin-routes" -> Screens.adminRoutesScreen(ctx);
            case "schedules" -> Screens.adminSchedulesScreen(ctx);
            case "admin-trips" -> Screens.adminTripsScreen(ctx);
            case "tracking" -> Screens.trackingScreen(ctx);
            default -> null;
        };
        if (content == null) {
            return ScreenRegistry.placeholder(item.title(), item.subtitle());
        }
        return Screens.page(item.title(), item.subtitle(), content);
    }

    private JPanel buildSidebar(Theme theme, List<NavItem> items, String activeKey) {
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(theme.sidebar);
        sidebar.setOpaque(true);
        boolean dark = theme.accentRole() == Theme.Accent.ADMIN;
        sidebar.setPreferredSize(new Dimension(Theme.SIDEBAR_WIDTH, 800));
        sidebar.setMinimumSize(new Dimension(Theme.SIDEBAR_WIDTH, 0));
        sidebar.setMaximumSize(new Dimension(Theme.SIDEBAR_WIDTH, Short.MAX_VALUE));
        // White sidebars get a 1px right border; the dark one has none (design).
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                dark ? BorderFactory.createEmptyBorder() : BorderFactory.createMatteBorder(0, 0, 0, 1, theme.border),
                BorderFactory.createEmptyBorder(Theme.SP_24, 14, 23, 14)));

        sidebar.add(buildBrand(theme, dark));
        sidebar.add(Box.createVerticalStrut(Theme.SP_20));

        navButtons.clear();
        for (NavItem item : items) {
            JButton button = navButton(theme, item, item.key().equals(activeKey));
            button.addActionListener(event -> navigate(item.key()));
            navButtons.put(item.key(), button);
            JPanel row = new JPanel(new BorderLayout());
            row.setOpaque(false);
            row.setMaximumSize(new Dimension(204, Theme.NAV_ITEM_HEIGHT));
            row.setPreferredSize(new Dimension(204, Theme.NAV_ITEM_HEIGHT));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.add(button, BorderLayout.CENTER);
            if ("approvals".equals(item.key()) && ctx.feeds != null && ctx.feeds.pendingCount() > 0) {
                JLabel badge = Pills.label(String.valueOf(ctx.feeds.pendingCount()),
                        Theme.Tone.WARN, 11);
                badge.getAccessibleContext().setAccessibleName(ctx.feeds.pendingCount() + " pending approvals");
                JPanel badgeSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 9));
                badgeSlot.setOpaque(false);
                badgeSlot.add(badge);
                button.setLayout(new BorderLayout());
                button.add(badgeSlot, BorderLayout.EAST);
            }
            sidebar.add(row);
            sidebar.add(Box.createVerticalStrut(6));
        }

        sidebar.add(Box.createVerticalGlue());
        sidebar.add(buildFooter(theme, dark));
        return sidebar;
    }

    private JPanel buildBrand(Theme theme, boolean dark) {
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brand.setOpaque(false);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.setMaximumSize(new Dimension(204, 30));
        brand.setPreferredSize(new Dimension(204, 30));
        brand.add(new LogoMark(theme, dark));
        JLabel name = new JLabel(dark ? Theme.APP_NAME + " Admin" : Theme.APP_NAME);
        name.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 18));
        name.setForeground(dark ? theme.onAccent : theme.text);
        brand.add(name);
        return brand;
    }

    private JPanel buildFooter(Theme theme, boolean dark) {
        JPanel footer = new JPanel();
        footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));
        footer.setOpaque(false);
        footer.setAlignmentX(Component.LEFT_ALIGNMENT);
        footer.setMaximumSize(new Dimension(204, 54));

        JPanel divider = new JPanel();
        divider.setBackground(theme.sidebarDivider);
        divider.setMaximumSize(new Dimension(204, 1));
        divider.setPreferredSize(new Dimension(204, 1));
        divider.setAlignmentX(Component.LEFT_ALIGNMENT);
        footer.add(divider);
        footer.add(Box.createVerticalStrut(17));

        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.add(avatar(theme, Screens.initialOf(ctx.displayName())), BorderLayout.WEST);

        JPanel text = new JPanel();
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.setOpaque(false);
        JButton nameButton = linkButton(ctx.displayName(), Theme.UiFonts.of(java.awt.Font.BOLD, 13),
                dark ? theme.onAccent : theme.text);
        nameButton.setToolTipText("Profile and password");
        nameButton.getAccessibleContext().setAccessibleName("Profile and password: " + ctx.displayName());
        nameButton.addActionListener(event -> Screens.showProfileDialog(ctx, nameButton));
        JPanel sub = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        sub.setOpaque(false);
        JLabel role = new JLabel(shortRole() + " \u00b7 ");
        role.setFont(Theme.UiFonts.caption());
        role.setForeground(dark ? theme.sidebarText : theme.textFaint);
        JButton logout = linkButton("Log out", Theme.UiFonts.caption(), dark ? theme.sidebarText : theme.textFaint);
        logout.getAccessibleContext().setAccessibleName("Log out");
        logout.addActionListener(event -> doLogout());
        sub.add(role);
        sub.add(logout);
        nameButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(nameButton);
        text.add(sub);
        row.add(text, BorderLayout.CENTER);
        footer.add(row);
        return footer;
    }

    private String shortRole() {
        if (ctx.isAdmin()) {
            return "Admin";
        }
        return ctx.passenger() instanceof StudentPassenger ? "Student" : "Passenger";
    }

    private static JButton linkButton(String text, java.awt.Font font, Color color) {
        JButton button = new JButton(text);
        button.setFont(font);
        button.setForeground(color);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(true);
        button.setMargin(new java.awt.Insets(0, 0, 0, 0));
        button.setHorizontalAlignment(JButton.LEFT);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    private static JComponent avatar(Theme theme, String initials) {
        boolean dark = theme.accentRole() == Theme.Accent.ADMIN;
        Color fill = dark ? theme.sidebarActive : theme.accentSoft;
        Color ink = dark ? theme.onAccent : theme.accent;
        JLabel label = new JLabel(initials, JLabel.CENTER) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(fill);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.dispose();
                super.paintComponent(graphics);
            }
        };
        label.setFont(Theme.UiFonts.avatar());
        label.setForeground(ink);
        label.setPreferredSize(new Dimension(Theme.AVATAR_SIZE, Theme.AVATAR_SIZE));
        label.getAccessibleContext().setAccessibleName(initials);
        return label;
    }

    private JButton navButton(Theme theme, NavItem item, boolean active) {
        JButton button = new JButton(item.label()) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (active) {
                    g2.setColor(theme.sidebarActive);
                } else if (getModel().isRollover()) {
                    g2.setColor(theme.sidebarHover);
                } else {
                    g2.setColor(theme.sidebar);
                }
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                if (isFocusOwner() && keyboardMode) {
                    g2.setColor(theme.focusRing);
                    g2.setStroke(new java.awt.BasicStroke(2f));
                    g2.drawRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 16, 16);
                }
                g2.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setFont(active ? Theme.UiFonts.bodyBold() : Theme.UiFonts.body());
        button.setForeground(active ? theme.sidebarActiveText : theme.sidebarText);
        button.setHorizontalAlignment(JButton.LEFT);
        button.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 14));
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(true);
        button.setOpaque(false);
        button.setRolloverEnabled(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setToolTipText(item.label());
        button.getAccessibleContext().setAccessibleName(item.label());
        return button;
    }

    /** Brand mark: 30x30 rounded tile with a bus outline (design logo()). */
    private static final class LogoMark extends JComponent {
        private final Color tile;
        private final Color ink;

        LogoMark(Theme theme, boolean dark) {
            tile = dark ? theme.onAccent : theme.accent;
            ink = dark ? theme.brandMark : theme.onAccent;
            setPreferredSize(new Dimension(30, 30));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(tile);
            g2.fillRoundRect(0, 0, 30, 30, 16, 16);
            g2.setColor(ink);
            g2.setStroke(new java.awt.BasicStroke(2.2f));
            g2.drawRoundRect(8, 9, 14, 11, 3, 3);
            g2.drawLine(10, 23, 12, 20);
            g2.drawLine(20, 23, 18, 20);
            g2.dispose();
        }
    }

    private void doLogout() {
        if (ctx.session == null) {
            showLogin();
            return;
        }
        Async.run(() -> {
            ctx.auth.logout(ctx.session);
            return Boolean.TRUE;
        }, List.of(), new Async.Handler<Boolean>() {
            @Override
            public void onSuccess(Boolean value) {
                ctx.session = null;
                showLogin();
            }

            @Override
            public void onError(org.ucsiUni.shared.AppException error) {
                ctx.session = null;
                showLogin();
            }
        });
    }

    /** Visible for reviews: sidebar items for the active role. */
    public List<String> navKeys() {
        return new ArrayList<>(navButtons.keySet());
    }

    /** Card wrapper kept for parity with screen cards in screenshots. */
    public static CardPanel card() {
        return new CardPanel();
    }
}
