package org.ucsiUni.ui;

import org.junit.jupiter.api.Test;
import org.ucsiUni.core.model.Role;
import org.ucsiUni.ui.screen.AppShell;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** R1 colours only in Theme, R2 ui layering, nav per role. No DB. */
class GuardTest {

    private static final Path UI = Path.of("src/main/java/org/ucsiUni/ui");

    private static List<Path> javaFiles() throws IOException {
        try (Stream<Path> s = Files.walk(UI)) {
            return s.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }

    @Test
    void colourLiteralsLiveOnlyInTheme() throws IOException {
        Pattern p = Pattern.compile("new\\s+(java\\.awt\\.)?Color\\s*\\(|Color\\.decode|\"#[0-9A-Fa-f]{6}\"|0x[0-9A-Fa-f]{6}");
        for (Path f : javaFiles()) {
            if (f.endsWith("theme/Theme.java")) {
                continue;
            }
            assertTrue(!p.matcher(Files.readString(f)).find(), "colour literal outside Theme: " + f);
        }
    }

    @Test
    void uiDoesNotImportInfrastructureOrSql() throws IOException {
        Pattern p = Pattern.compile("import\\s+(static\\s+)?(org\\.ucsiUni\\.infrastructure|java\\.sql)\\.");
        for (Path f : javaFiles()) {
            assertTrue(!p.matcher(Files.readString(f)).find(), "layering violation: " + f);
        }
    }

    @Test
    void navPerRole() {
        assertEquals(List.of("Dashboard", "Fleet", "Passengers", "Student approvals", "Routes", "Schedules",
                "Trips", "Tracking", "Alerts & notices"), AppShell.menuLabels(Role.ADMIN, false));
        assertEquals(List.of("Home \u00b7 Plan journey", "Nearest stops", "My pass", "Routes & schedules",
                "Record trip", "Trip history"), AppShell.menuLabels(Role.PASSENGER, false));
        assertEquals(List.of("My student pass", "Nearest stops", "Routes & schedules", "Record trip",
                "Trip history", "Verification"), AppShell.menuLabels(Role.PASSENGER, true));
    }
}
