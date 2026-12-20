package org.ucsiUni.integration;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInfo;
import org.ucsiUni.config.AppConfig;
import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.service.AuthService;
import org.ucsiUni.core.service.DemoData;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.SchemaInstaller;
import org.ucsiUni.security.LoginThrottle;
import org.ucsiUni.security.PasswordHasher;
import org.ucsiUni.security.Session;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Base for all DB integration tests.
 *
 * Skip discipline (AC-A1): without PTS_DB_* env vars every integration test
 * is SKIPPED cleanly via JUnit assumptions (never failed/errored), so
 * {@code ./mvnw test} stays green with no database at all.
 * Safety (AC-A2 / SPEC F): when env vars ARE present, the database name must
 * end with {@code _test} (see DbNameGuard) or setup fails with AssertionError.
 *
 * Seeding: schema is installed once per JVM; demo data is seeded once per
 * JVM (DemoData.seedIfEmpty is idempotent, so the first test class pays the
 * seeding cost). Optionally the DB can be wiped by setting env
 * PTS_IT_WIPE=1 before a run (DROP is refused unless the name ends with _test).
 */
abstract class IntegrationTestBase {

    private static AppConfig config;
    private static Database database;
    private static AuthService authService;
    private static boolean prepared;

    @BeforeAll
    static void prepareDatabase(TestInfo testInfo) {
        Optional<AppConfig> maybeConfig = DbNameGuard.configFromEnv();
        // AC-A1: no DB env -> skip everything in this class subtree, cleanly.
        assumeTrue(maybeConfig.isPresent(),
                "Integration tests skipped: PTS_DB_URL/PTS_DB_USER/PTS_DB_PASSWORD not set.");
        config = maybeConfig.get();
        // AC-A2: env is set but points at a non-_test database -> refuse loudly.
        DbNameGuard.requireTestDatabase(DbNameGuard.databaseName(config.getUrl()));
        database = new Database(config);
        if (!prepared) {
            if ("1".equals(System.getenv("PTS_IT_WIPE"))) {
                wipeTestDatabase();
            }
            new SchemaInstaller(database).installIfNeeded();
            prepared = true;
        }
        authService = new AuthService(database, new PasswordHasher(), new LoginThrottle());
        // Seed once per JVM; later calls are expected no-ops (idempotency is
        // asserted explicitly in IntegrationFlowTest).
        new DemoData(database, new PasswordHasher()).seedWithSamplePeopleIfEmpty();
    }

    private static void wipeTestDatabase() {
        String name = DbNameGuard.databaseName(config.getUrl());
        // DbNameGuard already proved the name ends with _test; never wipe otherwise.
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("DROP DATABASE `" + name + "`");
            statement.execute("CREATE DATABASE `" + name + "` DEFAULT CHARACTER SET utf8mb4");
            statement.execute("USE `" + name + "`");
        } catch (Exception e) {
            fail("Wipe of test database '" + name + "' failed", e);
        }
    }

    protected static Database database() {
        return database;
    }

    protected static AppConfig config() {
        return config;
    }

    protected static AuthService auth() {
        return authService;
    }

    protected Session loginAsDemo(String email, String password) {
        return authService.login(email, password);
    }

    protected Session loginAdmin() {
        return loginAsDemo(DemoData.ADMIN_EMAIL, DemoData.ADMIN_PASSWORD);
    }

    protected Session loginRegular() {
        return loginAsDemo(DemoData.REGULAR_EMAIL, DemoData.REGULAR_PASSWORD);
    }

    protected Session loginStudent() {
        return loginAsDemo(DemoData.STUDENT_EMAIL, DemoData.STUDENT_PASSWORD);
    }

    /** Reloads the passenger (with fresh pass balance) through the real AuthService path. */
    protected Passenger reloadPassenger(Session session) {
        return authService.loadPassengerWithPass(session.getAccount());
    }

    protected long countRows(String table) {
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM `" + table + "`")) {
            if (rs.next()) {
                return rs.getLong(1);
            }
            throw new IllegalStateException("No count row returned for table " + table);
        } catch (Exception e) {
            throw new IllegalStateException("Row count failed for table " + table, e);
        }
    }
}
