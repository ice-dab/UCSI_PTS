package org.ucsiUni.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.ucsiUni.config.AppConfig;
import org.ucsiUni.infrastructure.db.Database;

import java.io.File;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Opens every screen of every role (login, register, admin 9, passenger 7, student 6) and expects a PNG for each. */
class AllScreensRenderTest {

    @Test
    void everyScreenRenders(@TempDir Path out) throws Exception {
        boolean dbUp;
        try (var ignored = new Database(AppConfig.load()).getConnection()) {
            dbUp = true;
        } catch (Exception e) {
            dbUp = false;
        }
        assumeTrue(dbUp, "MySQL not reachable: skipping render-all-screens check");
        ScreenshotTool.main(new String[]{out.toString()});
        File[] pngs = out.toFile().listFiles((d, n) -> n.endsWith(".png"));
        assertEquals(24, pngs == null ? 0 : pngs.length, "one PNG per design screen");
    }
}
