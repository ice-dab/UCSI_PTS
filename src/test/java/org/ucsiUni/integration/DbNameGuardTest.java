package org.ucsiUni.integration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit proof of the integration safety guard (AC-A2): database names not
 * ending in _test are rejected. Pure logic, runs green with and without DB.
 */
class DbNameGuardTest {

    @Test
    void extractsDatabaseNameFromJdbcUrl() {
        assertEquals("pts_test",
                DbNameGuard.databaseName("jdbc:mysql://127.0.0.1:3399/pts_test"));
        assertEquals("pts_test",
                DbNameGuard.databaseName("jdbc:mysql://127.0.0.1:3399/pts_test?useSSL=false"));
        assertEquals("pts_db",
                DbNameGuard.databaseName("jdbc:mysql://127.0.0.1:3306/pts_db"));
    }

    @Test
    void acceptsDatabaseNamesEndingWithTest() {
        assertDoesNotThrow(() -> DbNameGuard.requireTestDatabase("pts_test"));
        assertDoesNotThrow(() -> DbNameGuard.requireTestDatabase("pts_be_test"));
        assertDoesNotThrow(() -> DbNameGuard.requireTestDatabase("anything_test"));
    }

    @Test
    void rejectsDatabaseNamesNotEndingWithTest() {
        AssertionError error = assertThrows(AssertionError.class,
                () -> DbNameGuard.requireTestDatabase("pts_db"));
        assertTrue(error.getMessage().contains("pts_db"));
        assertTrue(error.getMessage().contains("_test"));
        assertThrows(AssertionError.class, () -> DbNameGuard.requireTestDatabase("pts"));
        assertThrows(AssertionError.class, () -> DbNameGuard.requireTestDatabase("test"));
        assertThrows(AssertionError.class, () -> DbNameGuard.requireTestDatabase("pts_test1"));
        assertThrows(AssertionError.class, () -> DbNameGuard.requireTestDatabase(""));
    }
}
