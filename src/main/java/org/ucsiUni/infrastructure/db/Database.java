package org.ucsiUni.infrastructure.db;

import org.ucsiUni.config.AppConfig;
import org.ucsiUni.shared.AppException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC connection factory built from AppConfig. No pool on purpose (YAGNI):
 * this desktop app opens one short-lived connection per operation.
 */
public class Database {

    private static final Logger LOG = Logger.getLogger(Database.class.getName());

    private final AppConfig config;

    public Database(AppConfig config) {
        this.config = config;
    }

    public Connection getConnection() {
        try {
            return DriverManager.getConnection(config.getUrl(), config.getUser(), config.getPassword());
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "Database connection failed", e);
            throw new AppException("Cannot reach the database. Check PTS_DB_URL, PTS_DB_USER, "
                    + "PTS_DB_PASSWORD and that MySQL is running.", e);
        }
    }

    public AppConfig getConfig() {
        return config;
    }
}
