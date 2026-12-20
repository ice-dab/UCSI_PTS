package org.ucsiUni.config;

import org.ucsiUni.shared.ConfigException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

/**
 * Database configuration. Environment variables PTS_DB_URL / PTS_DB_USER /
 * PTS_DB_PASSWORD win over db.properties in the working directory.
 * The password has NO default: missing or placeholder password is a clear
 * ConfigException, never a raw driver error.
 */
public final class AppConfig {

    public static final String DEFAULT_URL = "jdbc:mysql://127.0.0.1:3306/pts_db";
    public static final String DEFAULT_USER = "pts_app";
    private static final String PLACEHOLDER_PASSWORD = "CHANGE_ME";

    private final String url;
    private final String user;
    private final String password;

    public AppConfig(String url, String user, String password) {
        if (isBlank(url)) {
            throw new ConfigException("Database URL is not configured. "
                    + "Set PTS_DB_URL or db.url in db.properties.");
        }
        if (isBlank(user)) {
            throw new ConfigException("Database user is not configured. "
                    + "Set PTS_DB_USER or db.user in db.properties.");
        }
        if (isBlank(password)) {
            throw new ConfigException("Database password is not configured. "
                    + "Set PTS_DB_PASSWORD or db.password in db.properties.");
        }
        if (PLACEHOLDER_PASSWORD.equals(password.trim())) {
            throw new ConfigException("Database password is still the placeholder CHANGE_ME. "
                    + "Set a real PTS_DB_PASSWORD or edit db.password in db.properties.");
        }
        this.url = url.trim();
        this.user = user.trim();
        this.password = password;
    }

    public static AppConfig load() {
        return load(Path.of("db.properties"), System.getenv());
    }

    static AppConfig load(Path propertiesFile, Map<String, String> env) {
        Properties props = new Properties();
        if (propertiesFile != null && Files.isRegularFile(propertiesFile)) {
            try (InputStream in = Files.newInputStream(propertiesFile)) {
                props.load(in);
            } catch (IOException e) {
                throw new ConfigException("Cannot read the configuration file " + propertiesFile + ".");
            }
        }
        String url = firstNonBlank(env.get("PTS_DB_URL"), props.getProperty("db.url"), DEFAULT_URL);
        String user = firstNonBlank(env.get("PTS_DB_USER"), props.getProperty("db.user"), DEFAULT_USER);
        String password = firstNonBlank(env.get("PTS_DB_PASSWORD"), props.getProperty("db.password"), null);
        return new AppConfig(url, user, password);
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (!isBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public String getUrl() {
        return url;
    }

    public String getUser() {
        return user;
    }

    public String getPassword() {
        return password;
    }

    @Override
    public String toString() {
        // Password deliberately excluded: config objects end up in logs.
        return "AppConfig[url=" + url + ", user=" + user + "]";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AppConfig other)) {
            return false;
        }
        return url.equals(other.url) && user.equals(other.user)
                && Objects.equals(password, other.password);
    }

    @Override
    public int hashCode() {
        return Objects.hash(url, user, password);
    }
}
