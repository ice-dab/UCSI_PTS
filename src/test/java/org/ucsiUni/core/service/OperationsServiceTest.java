package org.ucsiUni.core.service;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.ucsiUni.config.AppConfig;
import org.ucsiUni.core.service.OperationsService.AlertType;
import org.ucsiUni.core.service.OperationsService.NearStop;
import org.ucsiUni.core.service.OperationsService.NetworkHealth;
import org.ucsiUni.core.service.OperationsService.StepState;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.security.PasswordHasher;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Read-only checks of the DB-backed feeds. Skipped when MySQL is not reachable. */
class OperationsServiceTest {

    private static OperationsService feeds;

    @BeforeAll
    static void connect() {
        try {
            Database db = new Database(AppConfig.load());
            try (var ignored = db.getConnection()) {
                // reachable
            }
            new AppContext(db).prepare();
            new DemoData(db, new PasswordHasher()).seedIfEmpty();
            feeds = new OperationsService(db);
        } catch (Exception e) {
            feeds = null;
        }
        assumeTrue(feeds != null, "MySQL not reachable: skipping OperationsService checks");
    }

    @Test void approvalsAndAlertsComeFromTheDatabase() {
        assertTrue(feeds.studentRequests().size() >= 0);
        assertTrue(feeds.pendingCount() >= 0);
        assertFalse(feeds.alerts().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> feeds.publish(AlertType.INFO, "", "x", "y"));
        assertEquals(2, feeds.homeAlerts().size());
    }

    @Test void nearestStopsAreFixedAroundUcsi() {
        List<NearStop> s = feeds.nearestStops();
        assertEquals(4, s.size());
        assertEquals("UCSI University (Block G)", s.get(0).name());
        assertEquals("80 m", s.get(0).distance());
        assertEquals("1.1 km", s.get(3).distance());
        assertFalse(s.get(0).departures().isEmpty(), "departures come from the real schedules");
    }

    @Test void planAndHealth() {
        assertFalse(feeds.plan("UCSI", "LRT Bandar", "Today", "00:00").isEmpty());
        assertEquals("Fastest", feeds.plan("UCSI", "LRT Bandar", "Today", "00:00").get(0).tag());
        assertTrue(feeds.plan("UCSI", "KLCC", "Today", "00:00").isEmpty(), "no direct bus UCSI to KLCC");
        assertThrows(IllegalArgumentException.class, () -> feeds.plan("", "KLCC", "Today", "08:10"));
        NetworkHealth h = feeds.networkHealth();
        assertEquals(5, h.routes().size());
        assertEquals(3, feeds.verificationSteps("STU2026-1").size());
        assertEquals(StepState.DUE, feeds.verificationSteps("STU2026-1").get(2).state());
        assertEquals(6, feeds.studentDetails("A", "S1", "UCSI University", "a@b.c").size());
    }
}
