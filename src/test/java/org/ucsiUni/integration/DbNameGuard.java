package org.ucsiUni.integration;

import org.ucsiUni.config.AppConfig;

import java.util.Optional;

/**
 * Safety guard for integration tests (SPEC F, AC-A2): integration tests may
 * only run against a database whose name ends with {@code _test}. This guard
 * is a pure function of the JDBC URL / database name so its accept/reject
 * logic is proven by green unit tests (DbNameGuardTest) in every run, while
 * the integration base class calls {@link #requireTestDatabase} whenever DB
 * env vars are present — a hostile env pointing at pts_db fails loudly with
 * an AssertionError instead of silently skipping or touching real data.
 */
final class DbNameGuard {

    private DbNameGuard() {
    }

    /** Config from PTS_DB_* env vars; empty when any var is missing/blank/placeholder (clean skip, AC-A1). */
    static Optional<AppConfig> configFromEnv() {
        String url = System.getenv("PTS_DB_URL");
        String user = System.getenv("PTS_DB_USER");
        String password = System.getenv("PTS_DB_PASSWORD");
        if (isBlank(url) || isBlank(user) || isBlank(password) || "CHANGE_ME".equals(password.trim())) {
            return Optional.empty();
        }
        return Optional.of(new AppConfig(url, user, password));
    }

    /** Database name from a JDBC URL: text after the last '/', query string stripped. */
    static String databaseName(String jdbcUrl) {
        if (jdbcUrl == null) {
            return "";
        }
        int slash = jdbcUrl.lastIndexOf('/');
        String tail = slash >= 0 ? jdbcUrl.substring(slash + 1) : jdbcUrl;
        int query = tail.indexOf('?');
        if (query >= 0) {
            tail = tail.substring(0, query);
        }
        return tail.trim();
    }

    /** Rejects any database name not ending with {@code _test} (e.g. pts_db). */
    static void requireTestDatabase(String databaseName) {
        if (databaseName == null || !databaseName.endsWith("_test")) {
            throw new AssertionError("Refusing to run integration tests against database '"
                    + databaseName + "': PTS_DB_URL must name a database ending in _test.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
