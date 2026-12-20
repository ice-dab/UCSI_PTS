package org.ucsiUni.integration;

import org.junit.jupiter.api.Test;
import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.Role;
import org.ucsiUni.core.model.StudentPassenger;
import org.ucsiUni.core.service.AdminService;
import org.ucsiUni.core.service.AuthService;
import org.ucsiUni.core.service.DemoData;
import org.ucsiUni.infrastructure.db.SchemaInstaller;
import org.ucsiUni.security.PasswordHasher;
import org.ucsiUni.security.Session;
import org.ucsiUni.shared.AppException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration flow over the REAL services against a disposable *_test schema:
 * schema install idempotency, DemoData seed + second-seed idempotency,
 * demo logins (admin/regular/student), identical generic failure message
 * (AC-A6 integration side), topUp minimum rejection.
 */
class IntegrationFlowTest extends IntegrationTestBase {

    @Test
    void schemaInstallIsIdempotent() {
        // Running the installer again on an already-installed schema must not fail.
        new SchemaInstaller(database()).installIfNeeded();
        new SchemaInstaller(database()).installIfNeeded();
        for (String table : new String[]{"accounts", "passengers", "travel_passes",
                "pass_transactions", "routes", "route_stops", "vehicles", "schedules", "trip_records"}) {
            assertTrue(countRows(table) >= 0, "table missing after install: " + table);
        }
    }

    @Test
    void demoDataSeedsExpectedCountsAndSecondSeedDoesNotDuplicate() {
        boolean seededAgain = new DemoData(database(), new PasswordHasher()).seedIfEmpty();
        assertFalse(seededAgain, "second seedIfEmpty must be a no-op on a populated database");
        // Exact counts over DEMO rows only: sibling tests legitimately add
        // their own passengers/vehicles, so whole-table totals are run-history
        // dependent. The seed contract is about the demo corpus itself.
        assertEquals(13, countDemoAccounts(), "1 admin + 12 demo passengers");
        assertEquals(12, countDemoPassengers());
        assertEquals(6, countRows("routes"));
        // >=8 vehicles: sibling tests may legitimately add probe vehicles via
        // AdminService; the seed contract is a floor, not an exact total.
        assertTrue(countRows("vehicles") >= 8,
                "expected >=8 vehicles, got " + countRows("vehicles"));
        assertTrue(countRows("schedules") >= 30,
                "expected >=30 schedules, got " + countRows("schedules"));
        assertTrue(countRows("trip_records") >= 60,
                "expected >=60 historical trips, got " + countRows("trip_records"));
        long students = countRowsStudentPassengers();
        assertEquals(3, students, "expected exactly 3 STUDENT passengers in demo corpus");
    }

    @Test
    void adminLoginSucceedsWithAdminRole() {
        Session session = loginAdmin();
        assertTrue(session.isLoggedIn());
        assertTrue(session.isAdmin());
        assertEquals(Role.ADMIN, session.getRole());
        assertNull(session.getPassenger(), "admin accounts have no passenger row");
        // Admin dashboard through the real service reflects the seeded data.
        AdminService.DashboardStats stats = new AdminService(database()).dashboard(session);
        assertTrue(stats.passengerCount() >= 12,
                "dashboard passengerCount must include the 12 demo passengers, got "
                        + stats.passengerCount());
        assertEquals(6, stats.routeCount());
        assertTrue(stats.vehicleCount() >= 8,
                "dashboard vehicleCount must reflect seeded fleet (>=8), got " + stats.vehicleCount());
    }

    @Test
    void regularPassengerLoginSucceeds() {
        Session session = loginRegular();
        assertEquals(Role.PASSENGER, session.getRole());
        Passenger passenger = session.requirePassenger();
        assertEquals("Demo Passenger 1", passenger.getName());
        assertFalse(passenger instanceof StudentPassenger);
        assertNotNull(passenger.getTravelPass(), "demo passengers must carry a pass");
        assertEquals(BigDecimal.ZERO, passenger.getDiscountRate());
    }

    @Test
    void studentPassengerLoginSucceedsWithTwentyPercentDiscount() {
        Session session = loginStudent();
        Passenger passenger = session.requirePassenger();
        assertInstanceOf(StudentPassenger.class, passenger);
        assertEquals(new BigDecimal("0.20"), passenger.getDiscountRate(),
                "student discount rate must be 20%");
    }

    @Test
    void genericLoginFailureIdenticalForUnknownEmailAndWrongPassword() {
        // Fresh AuthService (fresh throttle) so failure counts never interfere.
        var auth = new AuthService(database(), new PasswordHasher(),
                new org.ucsiUni.security.LoginThrottle());
        AppException unknownEmail = assertThrows(AppException.class,
                () -> auth.login("nobody@pts.local", "Whatever123"));
        AppException wrongPassword = assertThrows(AppException.class,
                () -> auth.login(DemoData.REGULAR_EMAIL, "WrongPassword1"));
        assertEquals(AuthService.GENERIC_LOGIN_FAILURE, unknownEmail.getMessage());
        assertEquals(AuthService.GENERIC_LOGIN_FAILURE, wrongPassword.getMessage());
        assertEquals(unknownEmail.getMessage(), wrongPassword.getMessage(),
                "unknown email and wrong password must be indistinguishable (AC-A6)");
    }

    @Test
    void topUpBelowMinimumIsRejected() {
        Session session = loginRegular();
        var passService = new org.ucsiUni.core.service.PassService(database());
        var rejected = assertThrows(RuntimeException.class,
                () -> passService.topUp(session, new BigDecimal("4.99")));
        assertTrue(rejected.getMessage().contains("RM5.00"),
                "rejection must name the RM5.00 minimum, got: " + rejected.getMessage());
    }

    private long countDemoAccounts() {
        // DemoData corpus pattern only (admin@, passengerN@, studentN@ with
        // N in 1..9); concurrency-test accounts use a different local-part.
        try (var connection = database().getConnection();
             var statement = connection.createStatement();
             var rs = statement.executeQuery(
                     "SELECT COUNT(*) FROM accounts WHERE email = 'admin@pts.local' "
                             + "OR email REGEXP '^(passenger|student)[1-9]@pts[.]local$'")) {
            rs.next();
            return rs.getLong(1);
        } catch (Exception e) {
            throw new IllegalStateException("demo account count failed", e);
        }
    }

    private long countDemoPassengers() {
        try (var connection = database().getConnection();
             var statement = connection.createStatement();
             var rs = statement.executeQuery(
                     "SELECT COUNT(*) FROM passengers p JOIN accounts a ON a.id = p.account_id "
                             + "WHERE a.email REGEXP '^(passenger|student)[1-9]@pts[.]local$'")) {
            rs.next();
            return rs.getLong(1);
        } catch (Exception e) {
            throw new IllegalStateException("demo passenger count failed", e);
        }
    }

    private long countRowsStudentPassengers() {
        try (var connection = database().getConnection();
             var statement = connection.createStatement();
             var rs = statement.executeQuery(
                     "SELECT COUNT(*) FROM passengers WHERE passenger_type = 'STUDENT'")) {
            rs.next();
            return rs.getLong(1);
        } catch (Exception e) {
            throw new IllegalStateException("student count failed", e);
        }
    }
}
