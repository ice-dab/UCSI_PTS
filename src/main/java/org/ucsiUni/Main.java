package org.ucsiUni;

import org.ucsiUni.config.AppConfig;
import org.ucsiUni.core.service.AdminService;
import org.ucsiUni.core.service.AppContext;
import org.ucsiUni.core.service.AuthService;
import org.ucsiUni.core.service.DemoData;
import org.ucsiUni.core.service.PassService;
import org.ucsiUni.core.service.RouteScheduleService;
import org.ucsiUni.core.service.TripService;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.security.LoginThrottle;
import org.ucsiUni.security.PasswordHasher;
import org.ucsiUni.shared.AppException;
import org.ucsiUni.ui.component.Async;
import org.ucsiUni.ui.screen.AppShell;
import org.ucsiUni.ui.screen.Screens;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.util.logging.Logger;

/**
 * Desktop entry point. No arguments opens the Swing UI; --smoke builds every
 * major screen against the real database and prints UI-SMOKE-OK.
 * (Headless smoke/screenshot runs never construct a visible window.)
 */
public final class Main {

    private static final Logger LOG = Logger.getLogger(Main.class.getName());

    private Main() {
    }

    public static void main(String[] args) {
        boolean smoke = args != null && java.util.Arrays.asList(args).contains("--smoke");
        int exit = smoke ? runSmoke() : runGui();
        if (exit != 0) {
            System.exit(exit);
        }
    }

    public static Screens.Ctx newCtx(Database database) {
        PasswordHasher hasher = new PasswordHasher();
        AuthService auth = new AuthService(database, hasher, new LoginThrottle());
        Screens.Ctx ctx = new Screens.Ctx(auth, new PassService(database),
                new RouteScheduleService(database), new TripService(database),
                new AdminService(database));
        ctx.feeds = new org.ucsiUni.core.service.OperationsService(database);
        return ctx;
    }

    static int runGui() {
        if (GraphicsEnvironment.isHeadless()) {
            // Headless CLI hosts run --smoke or screenshots instead of a window.
            return 0;
        }
        AppConfig config;
        try {
            config = AppConfig.load();
        } catch (RuntimeException e) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    Async.humanMessage(e), "Cannot start PTS", JOptionPane.ERROR_MESSAGE));
            return 1;
        }
        Database database = new Database(config);
        AppContext appContext = new AppContext(database);
        try {
            appContext.prepare();
        } catch (RuntimeException e) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Cannot reach the database.\n"
                            + "Check PTS_DB_URL, PTS_DB_USER, PTS_DB_PASSWORD and that MySQL is running.\n\n"
                            + Async.humanMessage(e),
                    "Database unavailable", JOptionPane.ERROR_MESSAGE));
            return 1;
        }
        Screens.Ctx ctx = newCtx(database);
        new DemoData(database, new PasswordHasher()).seedIfEmpty();
        Theme.apply(Theme.currentMode());
        SwingUtilities.invokeLater(() -> {
            AppShell shell = new AppShell(ctx);
            JFrame frame = shell.frame();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
        return 0;
    }

    static int runSmoke() {
        try {
            AppConfig config = AppConfig.load();
            Database database = new Database(config);
            AppContext appContext = new AppContext(database);
            appContext.prepare();
            new DemoData(database, new PasswordHasher()).seedIfEmpty();
            Screens.Ctx ctx = newCtx(database);
            // Load every major screen's data on this (non-EDT) thread via Async.callSync.
            Screens.loginSync(ctx, DemoData.ADMIN_EMAIL, DemoData.ADMIN_PASSWORD);
            Async.callSync(() -> ctx.admin.dashboard(ctx.session));
            Async.callSync(() -> ctx.routes.listRoutes());
            Async.callSync(() -> ctx.admin.listVehicles(ctx.session));
            Async.callSync(() -> ctx.admin.listSchedules(ctx.session));
            Async.callSync(() -> ctx.admin.listPassengers(ctx.session));
            Async.callSync(() -> ctx.admin.listAllTrips(ctx.session));
            // Throwaway passenger (the database ships with none): sign up, load, then delete again.
            String smokeEmail = "smoke " + System.nanoTime();
            org.ucsiUni.core.model.Passenger smoker = Async.callSync(() -> ctx.auth.registerPassenger(
                    smokeEmail, "Smoke1234", false));
            Screens.loginSync(ctx, smokeEmail, "Smoke1234");
            Async.callSync(() -> ctx.pass.transactionHistory(ctx.session));
            Async.callSync(() -> ctx.trips.myTrips(ctx.session));
            // Construct screens off-EDT too; painting is not required for smoke.
            Screens.passScreen(ctx);
            Screens.routesScreen(ctx);
            Screens.tripRecordScreen(ctx);
            Screens.tripHistoryScreen(ctx);
            Screens.loginSync(ctx, DemoData.ADMIN_EMAIL, DemoData.ADMIN_PASSWORD);
            Async.callSync(() -> {
                ctx.admin.deletePassenger(ctx.session, smoker.getPassengerId());
                return null;
            });
            Screens.adminDashboardScreen(ctx);
            Screens.adminVehiclesScreen(ctx);
            Screens.adminPassengersScreen(ctx);
            Screens.adminRoutesScreen(ctx);
            Screens.adminSchedulesScreen(ctx);
            Screens.adminTripsScreen(ctx);
            Screens.trackingScreen(ctx);
            System.out.println("UI-SMOKE-OK");
            return 0;
        } catch (AppException e) {
            System.err.println("UI-SMOKE-FAILED: " + e.getMessage());
            LOG.warning("Smoke failed: " + e.getMessage());
            return 1;
        } catch (RuntimeException e) {
            System.err.println("UI-SMOKE-FAILED: " + Async.humanMessage(e));
            LOG.warning("Smoke failed: " + Async.humanMessage(e));
            return 1;
        }
    }
}
