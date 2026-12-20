package org.ucsiUni.config;

import org.junit.jupiter.api.Test;
import org.ucsiUni.shared.ConfigException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppConfigTest {

    @Test
    void environmentWinsOverPropertiesFile() throws Exception {
        Path dir = Files.createTempDirectory("pts-config");
        Path file = dir.resolve("db.properties");
        Files.writeString(file, "db.url=jdbc:mysql://127.0.0.1:1111/file_db\ndb.user=file_user\ndb.password=file_pass\n");
        AppConfig config = AppConfig.load(file, Map.of(
                "PTS_DB_URL", "jdbc:mysql://127.0.0.1:2222/env_db",
                "PTS_DB_USER", "env_user",
                "PTS_DB_PASSWORD", "env_pass"));
        assertEquals("jdbc:mysql://127.0.0.1:2222/env_db", config.getUrl());
        assertEquals("env_user", config.getUser());
        assertEquals("env_pass", config.getPassword());
        assertTrue(!config.toString().contains("env_pass"));
    }

    @Test
    void defaultsApplyWhenNothingConfiguredExceptPassword() throws Exception {
        Path dir = Files.createTempDirectory("pts-config-empty");
        AppConfig config = AppConfig.load(dir.resolve("missing.properties"),
                Map.of("PTS_DB_PASSWORD", "only_pass"));
        assertEquals("jdbc:mysql://127.0.0.1:3306/pts_db", config.getUrl());
        assertEquals("pts_app", config.getUser());
    }

    @Test
    void missingPasswordIsClearConfigError() throws Exception {
        Path dir = Files.createTempDirectory("pts-config-nopass");
        ConfigException error = assertThrows(ConfigException.class,
                () -> AppConfig.load(dir.resolve("missing.properties"), Map.of()));
        assertTrue(error.getMessage().contains("PTS_DB_PASSWORD"));
    }

    @Test
    void placeholderPasswordIsRejected() {
        ConfigException error = assertThrows(ConfigException.class,
                () -> new AppConfig("jdbc:mysql://127.0.0.1:3306/pts_db", "pts_app", "CHANGE_ME"));
        assertTrue(error.getMessage().contains("CHANGE_ME"));
    }
}
