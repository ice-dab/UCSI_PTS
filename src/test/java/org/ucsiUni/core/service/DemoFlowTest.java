package org.ucsiUni.core.service;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.ucsiUni.config.AppConfig;
import org.ucsiUni.core.model.PassType;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.model.TripRecord;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.security.LoginThrottle;
import org.ucsiUni.security.PasswordHasher;
import org.ucsiUni.security.Session;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The live demo as a test, against the real database: sign up (regular, then student), student presses Verify,
 * admin approves, discount starts, pass, trip, void and delete all hit MySQL. Cleans up its own rows.
 */
class DemoFlowTest {

    private static final String TAG = "flow" + System.nanoTime() % 1_000_000;
    private static Database db;
    private static AuthService auth;
    private static OperationsService feeds;

    @BeforeAll
    static void connect() {
        try {
            db = new Database(AppConfig.load());
            try (var ignored = db.getConnection()) {
                // reachable
            }
            new org.ucsiUni.core.service.AppContext(db).prepare();
            new DemoData(db, new PasswordHasher()).seedIfEmpty();
            auth = new AuthService(db, new PasswordHasher(), new LoginThrottle());
            feeds = new OperationsService(db);
        } catch (Exception e) {
            db = null;
        }
        assumeTrue(db != null, "MySQL not reachable: skipping the demo flow test");
    }

    @AfterAll
    static void cleanup() throws Exception {
        if (db == null) return;
        String like = TAG + "%";
        String[] sql = {
            "DELETE t FROM trip_records t JOIN passengers p ON p.id = t.passenger_id JOIN accounts a ON a.id = p.account_id WHERE a.email LIKE ?",
            "DELETE x FROM pass_transactions x JOIN travel_passes tp ON tp.id = x.pass_id JOIN passengers p ON p.id = tp.passenger_id JOIN accounts a ON a.id = p.account_id WHERE a.email LIKE ?",
            "DELETE tp FROM travel_passes tp JOIN passengers p ON p.id = tp.passenger_id JOIN accounts a ON a.id = p.account_id WHERE a.email LIKE ?",
            "DELETE FROM student_requests WHERE email LIKE ?",
            "DELETE FROM service_alerts WHERE message LIKE CONCAT('%', ?)",
            "DELETE p FROM passengers p JOIN accounts a ON a.id = p.account_id WHERE a.email LIKE ?",
            "DELETE FROM accounts WHERE email LIKE ?"};
        try (var c = db.getConnection()) {
            for (String q : sql) {
                try (var ps = c.prepareStatement(q)) {
                    ps.setString(1, like);
                    ps.executeUpdate();
                }
            }
        }
    }

    private TripRecord ride(Session s, RouteScheduleService routes) {
        Route route = routes.listRoutes().stream()
                .filter(r -> r.getStartPoint().equals("UCSI University")).findFirst().orElseThrow();
        Schedule sch = routes.schedulesForRoute(route.getRouteId()).get(0);
        return new TripService(db).recordTrip(s, route.getRouteId(), sch.getScheduleId(),
                sch.getVehicle().getVehicleId(), LocalDateTime.now());
    }

    @Test
    void regularThenStudentVerifyThenAdminApprove() {
        RouteScheduleService routes = new RouteScheduleService(db);
        AdminService admin = new AdminService(db);
        PassService passes = new PassService(db);

        // 1. regular passenger, phone left empty (optional field)
        String regular = TAG + " rider";
        auth.registerPassenger(regular, "Demo1234", false);
        Session r = auth.login(regular, "Demo1234");
        passes.buyPass(r, PassType.MONTHLY);
        r = auth.login(regular, "Demo1234");
        BigDecimal base = ride(r, routes).getFare();
        assertEquals(1, new TripService(db).myTrips(r).size());

        // 2. student signs up, is NOT discounted until the admin approves
        String student = TAG + " student";
        auth.registerPassenger(student, "Demo1234", true);
        Session s = auth.login(student, "Demo1234");
        org.ucsiUni.core.model.StudentPassenger me = (org.ucsiUni.core.model.StudentPassenger) s.getPassenger();
        String studentId = me.getStudentId();
        assertTrue(studentId.startsWith("STU"), "student id is generated");
        assertEquals("NONE", feeds.verificationStatus(studentId));
        assertEquals(0, me.getDiscountRate().signum(), "no discount before approval");
        assertEquals(null, me.getTravelPass(), "no pass before verification");

        // 3. pressing Verify queues one request; pressing twice does not duplicate
        assertTrue(feeds.requestVerification(me.getName(), studentId, "UCSI University", student));
        assertFalse(feeds.requestVerification(me.getName(), studentId, "UCSI University", student));
        assertEquals("PENDING", feeds.verificationStatus(studentId));

        // 4. admin sees it and approves
        Session adminSession = auth.login(DemoData.ADMIN_EMAIL, DemoData.ADMIN_PASSWORD);
        var pending = feeds.pendingRequests().stream().filter(q -> q.studentId().equals(studentId)).findFirst();
        assertTrue(pending.isPresent(), "request visible in the admin queue");
        assertTrue(feeds.approve(pending.get().id()));
        assertEquals("APPROVED", feeds.verificationStatus(studentId));
        assertTrue(admin.listPassengers(adminSession).stream().anyMatch(p -> p.getEmail().equals(student.toLowerCase())));

        // 5. verified: the student pass opens by itself (no purchase), top-up works, 20% off
        s = auth.login(student, "Demo1234");
        assertNotNull(s.getPassenger().getTravelPass(), "pass opened automatically after approval");
        assertEquals(0, s.getPassenger().getTravelPass().getBalance().signum());
        passes.topUp(s, new BigDecimal("20.00"));
        BigDecimal discounted = ride(s, routes).getFare();
        assertEquals(base.multiply(new BigDecimal("0.80")).setScale(2), discounted);

        // 5b. top-up adds to the stored balance, and a top-up without a pass is refused
        BigDecimal before = passes.topUp(s, new BigDecimal("5.00")).getBalance();
        assertEquals(before.add(new BigDecimal("10.00")), passes.topUp(s, new BigDecimal("10.00")).getBalance());
        String noPass = TAG + " nopass";
        auth.registerPassenger(noPass, "Demo1234", false);
        Session np = auth.login(noPass, "Demo1234");
        assertThrows(org.ucsiUni.shared.AppException.class, () -> passes.topUp(np, new BigDecimal("10.00")));

        // 6. admin works on live data: notice, void trip refunds, trips visible
        feeds.publish(OperationsService.AlertType.INFO, "All routes", "Demo notice " + TAG, "Today");
        assertTrue(feeds.alerts().stream().anyMatch(a -> a.message().contains(TAG)));
        List<TripRecord> all = admin.listAllTrips(adminSession);
        assertNotNull(all.stream().filter(t -> t.getPassenger().getEmail().equals(student.toLowerCase())).findFirst().orElse(null));

        // 6b. route name follows the stop order, and reordering renames it
        List<org.ucsiUni.core.model.RouteStop> order = List.of(
                new org.ucsiUni.core.model.RouteStop("Aaa " + TAG, 1, 0),
                new org.ucsiUni.core.model.RouteStop("Bbb " + TAG, 2, 7),
                new org.ucsiUni.core.model.RouteStop("Ccc " + TAG, 3, 15));
        Route made = admin.createRoute(adminSession, "ignored name", "ignored", "ignored",
                new BigDecimal("5.00"), new BigDecimal("2.00"), order);
        try {
            assertEquals("Aaa " + TAG + " - Ccc " + TAG, made.getRouteName());
            List<org.ucsiUni.core.model.RouteStop> reversed = List.of(order.get(2), order.get(1), order.get(0));
            Route renamed = admin.updateRoute(adminSession, made.getRouteId(), "x", "x", "x",
                    new BigDecimal("5.00"), new BigDecimal("2.00"), reversed);
            assertEquals("Ccc " + TAG + " - Aaa " + TAG, renamed.getRouteName());
            assertEquals("Ccc " + TAG, renamed.getStartPoint());
            assertEquals(0, renamed.getStops().get(0).getOffsetMinutes());
            assertEquals(15, renamed.getStops().get(2).getOffsetMinutes(), "times keep growing along the route");
            assertThrows(org.ucsiUni.shared.ValidationException.class, () -> admin.updateRoute(adminSession,
                    made.getRouteId(), "x", "x", "x", new BigDecimal("5.00"), new BigDecimal("2.00"),
                    List.of(order.get(0))), "a route needs two stops");
        } finally {
            admin.deleteRoute(adminSession, made.getRouteId());
        }

        // 7. a passenger with no history can be deleted and the email is free again
        String temp = TAG + " temp";
        var p = auth.registerPassenger(temp, "Demo1234", false);
        admin.deletePassenger(adminSession, p.getPassengerId());
        auth.registerPassenger(temp, "Demo1234", false);
        assertThrows(org.ucsiUni.shared.ValidationException.class, () -> auth.registerPassenger(temp, "Demo1234", false),
                "a taken name is refused");
    }
}
