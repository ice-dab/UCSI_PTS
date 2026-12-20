package org.ucsiUni.ui;

import org.ucsiUni.Main;
import org.ucsiUni.config.AppConfig;
import org.ucsiUni.core.service.AppContext;
import org.ucsiUni.core.service.DemoData;
import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.model.TripRecord;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.security.PasswordHasher;
import org.ucsiUni.ui.screen.AppShell;
import org.ucsiUni.ui.screen.PassengerScreens;
import org.ucsiUni.ui.screen.Screens;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import javax.imageio.ImageIO;

/**
 * Renders every major screen (real demo data, light theme only, 1280x800) to
 * docs/screenshots/<stem>.png (24 stems, light only). Not a JUnit test: run it by hand from the
 * IDE with PTS_DB_URL/USER/PASSWORD in the environment.
 * The shell root JPanel is painted directly at 1280x800 (no JFrame), so
 * window insets can never letterbox the image with unpainted bars.
 */
public final class ScreenshotTool {

    private static final Logger LOG = Logger.getLogger(ScreenshotTool.class.getName());
    private static final int WIDTH = 1280;
    private static final int HEIGHT = 800;

    private ScreenshotTool() {
    }

    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.load();
        Database database = new Database(config);
        new AppContext(database).prepare();
        new DemoData(database, new PasswordHasher()).seedIfEmpty();
        Screens.Ctx ctx = Main.newCtx(database);
        // The database ships without passengers: create real throwaway accounts through the services, remove them after.
        String tag = "passenger1";
        String regEmail = "passenger1";
        String stuEmail = "student1";
        try (java.sql.Connection c = database.getConnection();
             java.sql.PreparedStatement ps = c.prepareStatement(
                     "SELECT COUNT(*) FROM accounts WHERE email IN (?, ?)")) {
            ps.setString(1, regEmail);
            ps.setString(2, stuEmail);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                rs.next();
                if (rs.getInt(1) > 0) {
                    throw new IllegalStateException("Accounts passenger1 or student1 already exist; not touching them.");
                }
            }
        }
        try {
            prepareAccounts(ctx, tag, regEmail, stuEmail);
            run(args, ctx, regEmail, stuEmail);
        } finally {
            cleanup(database, regEmail);
            cleanup(database, stuEmail);
        }
    }

    private static void prepareAccounts(Screens.Ctx ctx, String tag, String regEmail, String stuEmail) {
        ctx.auth.registerPassenger(regEmail, "Shots1234", false);
        ctx.auth.registerPassenger(stuEmail, "Shots1234", true);
        Screens.loginSync(ctx, stuEmail, "Shots1234");
        org.ucsiUni.core.model.StudentPassenger me = (org.ucsiUni.core.model.StudentPassenger) ctx.passenger();
        ctx.feeds.requestVerification(me.getName(), me.getStudentId(), me.getUniversity(), stuEmail);
        Screens.loginSync(ctx, DemoData.ADMIN_EMAIL, DemoData.ADMIN_PASSWORD);
        ctx.feeds.pendingRequests().stream().filter(r -> r.studentId().equals(me.getStudentId()))
                .forEach(r -> ctx.feeds.approve(r.id()));
        for (String email : new String[]{regEmail, stuEmail}) {
            Screens.loginSync(ctx, email, "Shots1234");
            ctx.pass.buyPass(ctx.session, org.ucsiUni.core.model.PassType.MONTHLY);
        }
    }

    private static void cleanup(Database database, String tag) throws Exception {
        String like = tag; // exact login name, no wildcard
        String[] sql = {
            "DELETE t FROM trip_records t JOIN passengers p ON p.id = t.passenger_id JOIN accounts a ON a.id = p.account_id WHERE a.email LIKE ?",
            "DELETE x FROM pass_transactions x JOIN travel_passes tp ON tp.id = x.pass_id JOIN passengers p ON p.id = tp.passenger_id JOIN accounts a ON a.id = p.account_id WHERE a.email LIKE ?",
            "DELETE tp FROM travel_passes tp JOIN passengers p ON p.id = tp.passenger_id JOIN accounts a ON a.id = p.account_id WHERE a.email LIKE ?",
            "DELETE FROM student_requests WHERE email LIKE ?",
            "DELETE p FROM passengers p JOIN accounts a ON a.id = p.account_id WHERE a.email LIKE ?",
            "DELETE FROM accounts WHERE email LIKE ?"};
        try (java.sql.Connection c = database.getConnection()) {
            for (String q : sql) {
                try (java.sql.PreparedStatement ps = c.prepareStatement(q)) {
                    ps.setString(1, like);
                    ps.executeUpdate();
                }
            }
        }
    }

    private static void run(String[] args, Screens.Ctx ctx, String regEmail, String stuEmail) throws Exception {
        File outDir = args.length > 0 ? new File(args[0]) : new File("docs/screenshots");
        outDir.mkdirs();

        Theme.apply(Theme.Mode.LIGHT);
        for (File old : outDir.listFiles((d, n) -> n.endsWith(".png"))) {
            old.delete(); // obsolete names (*-light/-dark) must not linger
        }
        render(outDir, "01-login", () -> {
            ctx.session = null;
            return new AppShell(ctx).rootPanel();
        });
        render(outDir, "02-register", () -> {
            ctx.session = null;
            AppShell shell = new AppShell(ctx);
            shell.showRegister();
            return shell.rootPanel();
        });
        Screens.loginSync(ctx, DemoData.ADMIN_EMAIL, DemoData.ADMIN_PASSWORD);
        String[][] admin = {{"10-admin-dashboard", "dashboard"}, {"11-admin-fleet", "fleet"},
            {"12-admin-passengers", "passengers"}, {"13-admin-student-approvals", "approvals"},
            {"14-admin-routes", "admin-routes"}, {"15-admin-schedules", "schedules"},
            {"16-admin-trips", "admin-trips"}, {"17-admin-tracking", "tracking"}, {"18-admin-alerts", "alerts"}};
        for (String[] s : admin) {
            render(outDir, s[0], shellFor(ctx, s[1]));
        }
        Screens.loginSync(ctx, regEmail, "Shots1234");
        String[][] passenger = {{"20-passenger-home", "home"}, {"21-passenger-nearest", "nearest"},
            {"22-passenger-pass", "pass"}, {"23-passenger-routes", "routes"},
            {"24-passenger-record", "record"}, {"25-passenger-history", "history"}};
        for (String[] s : passenger) {
            render(outDir, s[0], shellFor(ctx, s[1]));
        }
        renderReceipt(outDir, "26-passenger-receipt", ctx, regEmail);
        Screens.loginSync(ctx, stuEmail, "Shots1234");
        String[][] student = {{"30-student-pass", "pass"}, {"31-student-nearest", "nearest"},
            {"32-student-routes", "routes"}, {"33-student-record", "record"},
            {"34-student-history", "history"}, {"35-student-verification", "verification"}};
        for (String[] s : student) {
            render(outDir, s[0], shellFor(ctx, s[1]));
        }
        System.out.println("SCREENSHOTS-OK dir=" + outDir.getAbsolutePath());
    }

    // ---- text dump / settle helpers (test scope only) ----
    private static String dumpTexts(java.awt.Container root) {
        StringBuilder sb = new StringBuilder("kind\ttext\tx\ty\tw\th\ttruncated\n");
        walk(root, root, sb);
        return sb.toString();
    }

    private static void row(StringBuilder sb, String kind, String text, int x, int y, int w, int h, boolean trunc) {
        if (text == null || text.isBlank()) {
            return;
        }
        sb.append(kind).append('\t').append(text.replace('\t', ' ').replace('\n', ' ')).append('\t')
                .append(x).append('\t').append(y).append('\t').append(w).append('\t').append(h).append('\t')
                .append(trunc ? 1 : 0).append('\n');
    }

    private static boolean tooWide(String text, java.awt.Font font, int avail, java.awt.Component c) {
        if (text == null) {
            return false;
        }
        if (text.endsWith("...") || text.endsWith("\u2026")) {
            return true;
        }
        if (text.regionMatches(true, 0, "<html>", 0, 6)) {
            return false;
        }
        return c.getFontMetrics(font).stringWidth(text) > avail;
    }

    private static void walk(java.awt.Container root, java.awt.Container parent, StringBuilder sb) {
        for (java.awt.Component c : parent.getComponents()) {
            if (!c.isShowing()) {
                continue;
            }
            java.awt.Point p = SwingUtilities.convertPoint(c, 0, 0, root);
            int x = p.x, y = p.y, w = c.getWidth(), h = c.getHeight();
            if (x + w <= 0 || y + h <= 0 || x >= WIDTH || y >= HEIGHT) {
                continue;
            }
            if (c instanceof javax.swing.JTable table) {
                dumpTable(root, table, sb);
                continue;
            }
            if (c instanceof javax.swing.JComboBox<?> combo) {
                Object sel = combo.getSelectedItem();
                String t = sel == null ? "" : sel.toString();
                if (sel != null) {
                    @SuppressWarnings("unchecked")
                    javax.swing.ListCellRenderer<Object> rd = (javax.swing.ListCellRenderer<Object>) combo.getRenderer();
                    JLabel rl = findLabel(rd.getListCellRendererComponent(new javax.swing.JList<>(), sel, -1, false, false));
                    if (rl != null && rl.getText() != null) {
                        t = rl.getText();
                    }
                }
                java.awt.Insets in = combo.getInsets();
                row(sb, "combo", t, x, y, w, h, tooWide(t, combo.getFont(), w - in.left - in.right - 24, c));
                continue;
            }
            if (c instanceof javax.swing.text.JTextComponent tc && !(c instanceof javax.swing.JEditorPane)) {
                String t = tc.getText();
                java.awt.Insets in = tc.getInsets();
                int avail = w - in.left - in.right;
                if (t != null && !t.isEmpty()) {
                    row(sb, "field", t, x, y, w, h,
                            !(tc instanceof javax.swing.JTextArea) && tooWide(t, tc.getFont(), avail, c));
                } else {
                    Object ph = tc.getClientProperty("JTextField.placeholderText");
                    if (ph != null) {
                        row(sb, "placeholder", ph.toString(), x, y, w, h, tooWide(ph.toString(), tc.getFont(), avail, c));
                    }
                }
                continue;
            }
            if (c instanceof javax.swing.AbstractButton b) {
                java.awt.Insets in = b.getInsets();
                int avail = w - in.left - in.right
                        - (b.getIcon() != null ? b.getIcon().getIconWidth() + b.getIconTextGap() : 0);
                row(sb, "button", b.getText(), x, y, w, h, tooWide(b.getText(), b.getFont(), avail, c));
            } else if (c instanceof JLabel l) {
                java.awt.Insets in = l.getInsets();
                int avail = w - in.left - in.right
                        - (l.getIcon() != null ? l.getIcon().getIconWidth() + l.getIconTextGap() : 0);
                java.awt.Font tf = l instanceof org.ucsiUni.ui.component.FitLabel
                        ? l.getFont().deriveFont(16f) : l.getFont(); // FitLabel shrinks to its 16px floor
                row(sb, "label", l.getText(), x, y, w, h, tooWide(l.getText(), tf, avail, c));
            }
            if (c instanceof java.awt.Container ct) {
                walk(root, ct, sb);
            }
        }
    }

    private static void dumpTable(java.awt.Container root, javax.swing.JTable table, StringBuilder sb) {
        java.awt.Point o = SwingUtilities.convertPoint(table, 0, 0, root);
        java.awt.Rectangle vis = table.getVisibleRect();
        javax.swing.table.JTableHeader hd = table.getTableHeader();
        if (hd != null && hd.isShowing()) {
            java.awt.Point hp = SwingUtilities.convertPoint(hd, 0, 0, root);
            for (int c = 0; c < table.getColumnCount(); c++) {
                java.awt.Rectangle r = hd.getHeaderRect(c);
                String t = String.valueOf(table.getColumnName(c));
                row(sb, "header", t, hp.x + r.x, hp.y, r.width, hd.getHeight(),
                        tooWide(t, hd.getFont(), r.width - 16, hd));
            }
        }
        for (int r = 0; r < table.getRowCount(); r++) {
            for (int c = 0; c < table.getColumnCount(); c++) {
                java.awt.Rectangle cell = table.getCellRect(r, c, false);
                if (!vis.intersects(cell)) {
                    continue;
                }
                java.awt.Component comp = table.prepareRenderer(table.getCellRenderer(r, c), r, c);
                comp.setSize(cell.width, cell.height);
                JLabel lab = findLabel(comp);
                String t;
                boolean tr;
                if (lab != null) {
                    t = lab.getText();
                    java.awt.Insets in = lab.getInsets();
                    tr = tooWide(t, lab.getFont(), cell.width - in.left - in.right - 6, lab);
                    Object html = lab.getClientProperty("html");
                    if (html instanceof javax.swing.text.View view) {
                        view.setSize(cell.width - in.left - in.right, 0);
                        tr = view.getPreferredSpan(javax.swing.text.View.Y_AXIS) > cell.height;
                    }
                } else {
                    Object v = table.getValueAt(r, c);
                    t = v == null ? "" : v.toString();
                    tr = tooWide(t, table.getFont(), cell.width - 12, table);
                }
                row(sb, "cell", t, o.x + cell.x, o.y + cell.y, cell.width, cell.height, tr);
            }
        }
    }

    private static JLabel findLabel(java.awt.Component c) {
        if (c instanceof JLabel l) {
            return l;
        }
        if (c instanceof java.awt.Container ct) {
            for (java.awt.Component k : ct.getComponents()) {
                JLabel l = findLabel(k);
                if (l != null) {
                    return l;
                }
            }
        }
        return null;
    }

    private static boolean containsText(java.awt.Container root, String needle) {
        for (java.awt.Component component : root.getComponents()) {
            if (component instanceof JLabel label && label.getText() != null
                    && label.getText().contains(needle)) {
                return true;
            }
            if (component instanceof java.awt.Container container && containsText(container, needle)) {
                return true;
            }
        }
        return false;
    }

    private interface PanelSupplier {
        JPanel get() throws Exception;
    }

    private static PanelSupplier shellFor(Screens.Ctx ctx, String key) {
        return () -> {
            AppShell shell = new AppShell(ctx);
            shell.navigate(key);
            return shell.rootPanel();
        };
    }

    private static void render(File dir, String name, PanelSupplier supplier) throws Exception {
        AtomicReference<BufferedImage> image = new AtomicReference<>();
        AtomicReference<Exception> error = new AtomicReference<>();
        AtomicReference<JPanel> rootRef = new AtomicReference<>();
        AtomicReference<javax.swing.JFrame> hostRef = new AtomicReference<>();
        Runnable build = () -> {
            try {
                JPanel root = supplier.get();
                rootRef.set(root);
                // Undecorated peer host: no title bar/insets, yet the panel gets
                // a real peer so Swing paints it (a peer-less panel paints blank).
                javax.swing.JFrame host = new javax.swing.JFrame("screenshot");
                host.setUndecorated(true);
                host.setType(java.awt.Window.Type.UTILITY);
                host.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
                host.setContentPane(root);
                host.setSize(new Dimension(WIDTH, HEIGHT));
                host.setLocation(-10000, -10000);
                host.setVisible(true);
                hostRef.set(host);
                root.setPreferredSize(new Dimension(WIDTH, HEIGHT));
                root.setSize(new Dimension(WIDTH, HEIGHT));
                root.doLayout();
                root.validate();
            } catch (Exception e) {
                error.set(e);
            }
        };
        SwingUtilities.invokeAndWait(build);
        if (error.get() != null) {
            throw error.get();
        }
        // Wait OFF the EDT so Async.done() can land; then paint on the EDT.
        JPanel root = rootRef.get();
        // settle: visible-text snapshot unchanged for 4 consecutive 250 ms polls (max ~12 s)
        String last = null;
        int stable = 0;
        for (int i = 0; i < 48 && stable < 4; i++) {
            Thread.sleep(250);
            AtomicReference<String> snap = new AtomicReference<>("");
            SwingUtilities.invokeAndWait(() -> snap.set(dumpTexts(root)));
            stable = snap.get().equals(last) ? stable + 1 : 0;
            last = snap.get();
        }
        String dumpDir = System.getenv("PTS_TEXT_DUMP_DIR");
        if (dumpDir != null && !dumpDir.isBlank()) {
            File d = new File(dumpDir);
            d.mkdirs();
            java.nio.file.Files.writeString(new File(d, name + ".texts.tsv").toPath(), last == null ? "" : last);
        }
        Runnable paint = () -> {
            try {
                root.setPreferredSize(new Dimension(WIDTH, HEIGHT));
                root.setSize(new Dimension(WIDTH, HEIGHT));
                root.doLayout();
                root.validate();
                BufferedImage buffered = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = buffered.createGraphics();
                Color background = root.getBackground() != null ? root.getBackground()
                        : Theme.current().background;
                graphics.setColor(background);
                graphics.fillRect(0, 0, WIDTH, HEIGHT);
                root.paintAll(graphics);
                graphics.dispose();
                image.set(buffered);
                javax.swing.JFrame host = hostRef.get();
                if (host != null) {
                    host.dispose();
                }
            } catch (Exception e) {
                error.set(e);
            }
        };
        SwingUtilities.invokeAndWait(paint);
        if (error.get() != null) {
            throw error.get();
        }
        File file = new File(dir, name + ".png");
        ImageIO.write(image.get(), "png", file);
        LOG.info("wrote " + file.getAbsolutePath() + " bytes=" + file.length());
        System.out.println("screenshot " + name + ".png bytes=" + file.length());
    }

    private static void renderReceipt(File dir, String stem, Screens.Ctx ctx, String regEmail) throws Exception {
        // Reuse an existing trip of the demo passenger; record one only if history is empty.
        Screens.loginSync(ctx, regEmail, "Shots1234");
        List<TripRecord> trips = Screens.loadMyTripsSync(ctx);
        if (trips.isEmpty()) {
            outer:
            for (Route route : Screens.loadRoutesForTripSync(ctx)) {
                for (Schedule option : Screens.loadSchedulesSync(ctx, route.getRouteId())) {
                    try {
                        ctx.trips.recordTrip(ctx.session, route.getRouteId(), option.getScheduleId(),
                                option.getVehicle().getVehicleId(), LocalDateTime.now());
                        break outer;
                    } catch (RuntimeException seatTaken) {
                        // try next schedule
                    }
                }
            }
            trips = Screens.loadMyTripsSync(ctx);
        }
        if (trips.isEmpty()) {
            throw new IllegalStateException("No trip available for receipt screenshot");
        }
        TripRecord trip = trips.get(0);
        render(dir, stem, () -> PassengerScreens.receiptOverHistory(ctx, trip));
    }

    private static void renderPanel(File dir, String name, JPanel panel) throws Exception {
        AtomicReference<BufferedImage> image = new AtomicReference<>();
        AtomicReference<Exception> error = new AtomicReference<>();
        Runnable work = () -> {
            try {
                javax.swing.JFrame host = new javax.swing.JFrame("receipt");
                host.setUndecorated(true);
                host.setType(java.awt.Window.Type.UTILITY);
                host.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
                JPanel wrap = new JPanel(new java.awt.GridBagLayout());
                wrap.setBackground(Theme.current().background);
                panel.setPreferredSize(new Dimension(520, panel.getPreferredSize().height));
                wrap.add(panel);
                host.setContentPane(wrap);
                host.setSize(new Dimension(WIDTH, HEIGHT));
                host.setLocation(-10000, -10000);
                host.setVisible(true);
                wrap.setPreferredSize(new Dimension(WIDTH, HEIGHT));
                wrap.setSize(new Dimension(WIDTH, HEIGHT));
                wrap.doLayout();
                wrap.validate();
                BufferedImage buffered = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = buffered.createGraphics();
                graphics.setColor(Theme.current().background);
                graphics.fillRect(0, 0, WIDTH, HEIGHT);
                wrap.paintAll(graphics);
                graphics.dispose();
                image.set(buffered);
                host.dispose();
            } catch (Exception e) {
                error.set(e);
            }
        };
        SwingUtilities.invokeAndWait(work);
        if (error.get() != null) {
            throw error.get();
        }
        File file = new File(dir, name + ".png");
        ImageIO.write(image.get(), "png", file);
        System.out.println("screenshot " + name + ".png bytes=" + file.length());
    }
}
