package org.ucsiUni.ui.theme;

import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.fonts.inter.FlatInterFont;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;

/**
 * Single source of every visual token (PTS_UCSI design, light only).
 * This is the ONLY class allowed to call new Color(...) or hold raw hex values.
 */
public final class Theme {

    /** Light only (design has no dark variant, brief R7). Kept so Theme.apply(Theme.Mode.LIGHT) compiles. */
    public enum Mode { LIGHT }

    /** Per-role accent: Admin navy + dark sidebar, Passenger teal, Student purple (white sidebars). */
    public enum Accent { ADMIN, PASSENGER, STUDENT }

    /** Pill colour pairs from the design: ok / warn / err / info / purple / neutral / navy. */
    public enum Tone { OK, WARN, ERR, INFO, PURPLE, NEUTRAL, NAVY }

    // Spacing scale (authoritative set; components must not invent other gaps).
    public static final int SP_0 = 0;
    /** Product name shown in headers, sidebars and window titles. */
    public static final String APP_NAME = "PTS_UCSI";

    public static final int SP_4 = 4;
    public static final int SP_8 = 8;
    public static final int SP_12 = 12;
    public static final int SP_16 = 16;
    public static final int SP_20 = 20;
    public static final int SP_24 = 24;
    public static final int SP_32 = 32;

    public static final int CARD_RADIUS = 12;
    public static final int CONTROL_RADIUS = 8;
    public static final int TABLE_ROW_HEIGHT = 46;
    public static final int SIDEBAR_WIDTH = 232;
    public static final int NAV_ITEM_HEIGHT = 40;
    public static final int PAGE_TITLE_SIZE = 28;
    public static final int CARD_TITLE_SIZE = 16;
    public static final int BODY_SIZE = 14;
    public static final int CAPTION_SIZE = 12;
    public static final int PASS_BALANCE_SIZE = 30;
    public static final int ICON_SIZE = 20;
    public static final int AVATAR_SIZE = 34;
    public static final int AVATAR_TEXT_SIZE = 14;

    private static volatile Accent currentAccent = Accent.PASSENGER;
    private static volatile Theme current;

    private final Accent accentRole;
    public final Color background;
    public final Color surface;
    public final Color surfaceAlt;
    public final Color surfaceMuted;
    public final Color sidebar;
    public final Color sidebarHover;
    public final Color sidebarText;
    public final Color sidebarMuted;
    public final Color sidebarActive;
    public final Color sidebarActiveText;
    public final Color sidebarDivider;
    public final Color accent;
    public final Color accentHover;
    public final Color accentPressed;
    public final Color accentSoft;
    public final Color onAccent;
    public final Color link;
    public final Color brandMark;
    public final Color text;
    public final Color textSecondary;
    public final Color textFaint;
    public final Color textPlaceholder;
    public final Color border;
    public final Color borderStrong;
    public final Color fieldBorder;
    public final Color success;
    public final Color warning;
    public final Color error;
    public final Color danger;
    public final Color info;
    public final Color successBg;
    public final Color successText;
    public final Color warningBg;
    public final Color warningText;
    public final Color errorBg;
    public final Color errorText;
    public final Color infoBg;
    public final Color infoText;
    public final Color purpleBg;
    public final Color purpleText;
    public final Color navyBg;
    public final Color navyText;
    public final Color neutralBg;
    public final Color neutralText;
    public final Color passGradStart;
    public final Color passGradEnd;
    public final Color onPass;
    public final Color onPassMuted;
    public final Color rowHover;
    public final Color focusRing;
    public final Color printInk;
    public final Color printPaper;

    private Theme(Accent role) {
        this.accentRole = role;
        background = new Color(0xF4F5F8);
        surface = new Color(0xFFFFFF);
        surfaceAlt = new Color(0xFFFFFF);
        surfaceMuted = new Color(0xF7F8FA);
        text = new Color(0x111827);
        textSecondary = new Color(0x4B5563);
        textFaint = new Color(0x6B7280);
        textPlaceholder = new Color(0x9CA3AF);
        border = new Color(0xE3E6EC);
        borderStrong = new Color(0xCBD2DC);
        fieldBorder = new Color(0xCBD2DC);
        success = new Color(0x146C3A);
        warning = new Color(0x8A5300);
        error = new Color(0xB42318);
        danger = new Color(0xD92D20);
        info = new Color(0x0B5A7A);
        successBg = new Color(0xDDF3E4);
        successText = new Color(0x146C3A);
        warningBg = new Color(0xFDEBC8);
        warningText = new Color(0x8A5300);
        errorBg = new Color(0xFBE0E0);
        errorText = new Color(0xA3221B);
        infoBg = new Color(0xE0EEF8);
        infoText = new Color(0x0B5A7A);
        purpleBg = new Color(0xEDE7F8);
        purpleText = new Color(0x4B2A85);
        navyBg = new Color(0xE4E8F2);
        navyText = new Color(0x14213D);
        neutralBg = new Color(0xECEEF2);
        neutralText = new Color(0x3E4A57);
        link = new Color(0x0B5A7A);
        brandMark = new Color(0x14213D);
        rowHover = new Color(0xF4F5F8);
        onAccent = new Color(0xFFFFFF);
        onPass = new Color(0xFFFFFF);
        onPassMuted = new Color(0xD8D4EE);
        switch (role) {
            case ADMIN -> {
                accent = new Color(0x14213D);
                accentHover = new Color(0x263A64);
                accentPressed = new Color(0x0C1630);
                accentSoft = new Color(0xE4E8F2);
                sidebar = new Color(0x14213D);
                sidebarHover = new Color(0x1C2D52);
                sidebarText = new Color(0xC9D1E3);
                sidebarMuted = new Color(0xC9D1E3);
                sidebarActive = new Color(0x263A64);
                sidebarActiveText = new Color(0xFFFFFF);
                sidebarDivider = new Color(0x2C3D63);
                passGradStart = new Color(0x14213D);
                passGradEnd = new Color(0x263A64);
            }
            case STUDENT -> {
                accent = new Color(0x4B2A85);
                accentHover = new Color(0x3D2170);
                accentPressed = new Color(0x2E1760);
                accentSoft = new Color(0xEDE7F8);
                sidebar = new Color(0xFFFFFF);
                sidebarHover = new Color(0xF4F5F8);
                sidebarText = new Color(0x374151);
                sidebarMuted = new Color(0x6B7280);
                sidebarActive = new Color(0xEDE7F8);
                sidebarActiveText = new Color(0x4B2A85);
                sidebarDivider = new Color(0xE3E6EC);
                passGradStart = new Color(0x2E1760);
                passGradEnd = new Color(0x4B2A85);
            }
            default -> {
                accent = new Color(0x0B5A7A);
                accentHover = new Color(0x094B66);
                accentPressed = new Color(0x073B4C);
                accentSoft = new Color(0xE0F0F7);
                sidebar = new Color(0xFFFFFF);
                sidebarHover = new Color(0xF4F5F8);
                sidebarText = new Color(0x374151);
                sidebarMuted = new Color(0x6B7280);
                sidebarActive = new Color(0xE0F0F7);
                sidebarActiveText = new Color(0x0B5A7A);
                sidebarDivider = new Color(0xE3E6EC);
                passGradStart = new Color(0x073B4C);
                passGradEnd = new Color(0x0B5A7A);
            }
        }
        focusRing = accent;
        // Receipt printing is always black on white.
        printInk = new Color(0x000000);
        printPaper = new Color(0xFFFFFF);
    }

    public Accent accentRole() {
        return accentRole;
    }

    public Mode mode() {
        return Mode.LIGHT;
    }

    /** Theme for the current accent (mode is ignored: light only). */
    public static Theme get(Mode mode) {
        return current();
    }

    /** Theme for one role accent, independent of the current selection. */
    public static Theme get(Accent role) {
        return new Theme(role);
    }

    public static Theme current() {
        Theme t = current;
        if (t == null) {
            t = new Theme(currentAccent);
            current = t;
        }
        return t;
    }

    public static Mode currentMode() {
        return Mode.LIGHT;
    }

    public static Accent accentFor(boolean admin, boolean student) {
        return admin ? Accent.ADMIN : student ? Accent.STUDENT : Accent.PASSENGER;
    }

    /** Components built after this call pick the accent up through Theme.current(). */
    public static void setAccent(Accent role) {
        currentAccent = role;
        current = new Theme(role);
    }

    public static Accent currentAccent() {
        return currentAccent;
    }

    /** Pill background for a tone. */
    public Color toneBg(Tone tone) {
        return switch (tone) {
            case WARN -> warningBg;
            case ERR -> errorBg;
            case INFO -> infoBg;
            case PURPLE -> purpleBg;
            case NEUTRAL -> neutralBg;
            case NAVY -> navyBg;
            default -> successBg;
        };
    }

    /** Pill text for a tone. */
    public Color toneFg(Tone tone) {
        return switch (tone) {
            case WARN -> warningText;
            case ERR -> errorText;
            case INFO -> infoText;
            case PURPLE -> purpleText;
            case NEUTRAL -> neutralText;
            case NAVY -> navyText;
            default -> successText;
        };
    }

    /** Same keyword rules as status_kind() in generate_designs.py. */
    public static Tone toneOf(String value) {
        String v = value == null ? "" : value.toLowerCase();
        if (containsAny(v, "delay", "pending", "charging", "due", "maint", "low")) {
            return Tone.WARN;
        }
        if (containsAny(v, "disrupt", "void", "rejected", "out of", "expired", "suspend")) {
            return Tone.ERR;
        }
        if (containsAny(v, "student", "electric")) {
            return Tone.PURPLE;
        }
        if (containsAny(v, "regular", "diesel", "weekday", "weekend", "daily", "scheduled", "departed", "info")) {
            return Tone.NEUTRAL;
        }
        return Tone.OK;
    }

    private static boolean containsAny(String v, String... keys) {
        for (String k : keys) {
            if (v.contains(k)) {
                return true;
            }
        }
        return false;
    }

    /** CSS hex for FlatLaf.style strings (e.g. "borderColor: #0B5A7A"). */
    public static String css(Color c) {
        return String.format("#%06X", c.getRGB() & 0xFFFFFF);
    }

    /** Applies FlatLaf + Inter (light only). */
    public static Theme apply(Mode mode) {
        Theme theme = current();
        try {
            FlatInterFont.install();
        } catch (RuntimeException ignored) {
            // Font stack falls back to system sans below; never block startup.
        }
        try {
            FlatLightLaf.setup();
        } catch (Throwable ignored) {
            // Headless or partial FlatLaf: components still use Theme tokens directly.
        }
        applyFlatLafTuning(theme);
        if (SwingUtilities.isEventDispatchThread()) {
            refreshAllFramesAndDialogs();
        } else {
            SwingUtilities.invokeLater(Theme::refreshAllFramesAndDialogs);
        }
        return theme;
    }

    private static void applyFlatLafTuning(Theme t) {
        try {
            UIManager.put("control", t.surface);
            UIManager.put("Panel.background", t.background);
            UIManager.put("Label.foreground", t.text);
            // FlatLaf arc is a diameter: 16 = 8px radius (design buttons and fields).
            UIManager.put("Button.arc", 16);
            UIManager.put("Component.arc", 16);
            UIManager.put("TextComponent.arc", 16);
            UIManager.put("Component.borderColor", t.fieldBorder);
            UIManager.put("ScrollBar.width", 12);
            // Inter via FlatInterLaf when present; harmless when absent.
            if (UIManager.getFont("Label.font") == null) {
                Font body = UiFonts.body();
                UIManager.put("Label.font", body);
                UIManager.put("Button.font", body);
                UIManager.put("TextField.font", body);
                UIManager.put("PasswordField.font", body);
                UIManager.put("ComboBox.font", body);
                UIManager.put("Table.font", body);
            }
        } catch (RuntimeException ignored) {
            // UIManager tuning is cosmetic; Theme tokens remain authoritative.
        }
    }

    private static void refreshAllFramesAndDialogs() {
        for (java.awt.Window window : java.awt.Window.getWindows()) {
            SwingUtilities.updateComponentTreeUI(window);
            window.repaint();
        }
    }

    /** Typography helpers; Inter is preferred. Design weights: 500 -> PLAIN, 600/700/800 -> BOLD. */
    public static final class UiFonts {
        private UiFonts() {
        }

        public static Font of(int style, int size) {
            return new Font(family(), style, size);
        }

        public static Font pageTitle() {
            return of(Font.BOLD, PAGE_TITLE_SIZE);
        }

        public static Font cardTitle() {
            return of(Font.BOLD, CARD_TITLE_SIZE);
        }

        public static Font body() {
            return of(Font.PLAIN, BODY_SIZE);
        }

        public static Font bodyBold() {
            return of(Font.BOLD, BODY_SIZE);
        }

        public static Font caption() {
            return of(Font.PLAIN, CAPTION_SIZE);
        }

        public static Font captionBold() {
            return of(Font.BOLD, CAPTION_SIZE);
        }

        public static Font statValue() {
            return of(Font.BOLD, PAGE_TITLE_SIZE);
        }

        public static Font passBalance() {
            return of(Font.BOLD, PASS_BALANCE_SIZE);
        }

        public static Font passNumber() {
            return new Font(Font.MONOSPACED, Font.PLAIN, BODY_SIZE);
        }

        public static Font avatar() {
            return of(Font.BOLD, AVATAR_TEXT_SIZE);
        }

        public static String family() {
            // FlatInterLaf registers "Inter" only when setup succeeded.
            Font inter = UIManager.getFont("Label.font");
            if (inter != null && "Inter".equalsIgnoreCase(inter.getFamily())) {
                return "Inter";
            }
            return Font.SANS_SERIF;
        }
    }

}
