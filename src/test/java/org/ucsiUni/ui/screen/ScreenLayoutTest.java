package org.ucsiUni.ui.screen;

import org.junit.jupiter.api.Test;
import org.ucsiUni.core.model.DayType;
import org.ucsiUni.core.service.OperationsService;
import org.ucsiUni.ui.component.FitLabel;

import javax.swing.JButton;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScreenLayoutTest {

    @Test
    void f1ButtonFitNeverNarrowerThanRequested() {
        JButton b = new JButton("Void trip");
        assertTrue(Screens.fit(b, 10, 36).width >= b.getPreferredSize().width - 1);
        assertEquals(500, Screens.fit(b, 500, 36).width);
    }

    @Test
    void f7DashboardSubtitleFormat() {
        assertEquals("Network overview · live · Sat 19 Dec 2026, 08:10",
                AdminScreens.dashboardSubtitle(LocalDateTime.of(2026, 12, 19, 8, 10)));
    }

    @Test
    void f4IdCardFileNameAndF5PreviewValidation() {
        assertEquals("student-id-1042.jpg · 240 KB", AdminScreens.idCardFileName("STU2026-1042"));
        assertNotNull(AdminScreens.previewProblem("", "Until 10:00"));
        assertNull(AdminScreens.previewProblem("Delay", "Until 10:00"));
    }

    @Test
    void f8FitSizeShrinksToFloorThenClips() {
        assertEquals(28, FitLabel.fitSize(16, 28, 200, s -> s * 5));
        assertEquals(20, FitLabel.fitSize(16, 28, 100, s -> s * 5));
        assertEquals(16, FitLabel.fitSize(16, 28, 10, s -> s * 5));
        var fm = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics()
                .getFontMetrics(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        String clipped = FitLabel.clip("Taman Connaught MRT - Bukit Bintang", 80, fm);
        assertTrue(clipped.endsWith("…") && fm.stringWidth(clipped) <= 80);
        assertEquals("UCSI", FitLabel.clip("UCSI", 80, fm));
    }

    @Test
    void f9EmptyDayText() {
        assertEquals("No service on Weekend", PassengerScreens.frequency(List.of(), DayType.WEEKEND));
        assertEquals("No service on Weekday", PassengerScreens.frequency(List.of(), DayType.WEEKDAY));
    }

    @Test
    void f13StudentDetailsUseGivenIdentity() {
        var d = new OperationsService(null).studentDetails("Aiman Hakim", "STU9", "UCSI University", "a@b.c");
        assertEquals(6, d.size());
        assertEquals("Aiman Hakim", d.get(0).value());
        assertEquals("STU9", d.get(1).value());
    }
}
