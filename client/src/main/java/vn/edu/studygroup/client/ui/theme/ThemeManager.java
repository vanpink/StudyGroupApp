package vn.edu.studygroup.client.ui.theme;

import vn.edu.studygroup.common.ui.theme.DesktopStyles;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import java.awt.*;

/** Central palette, typography and light/dark FlatLaf setup. */
public final class ThemeManager {
    public static final int FORM_MAX_WIDTH = 640, FORM_MAX_HEIGHT = 624, BRAND_WIDTH = 380;
    public static final Color BRAND_START = color(0x12313D), BRAND_END = color(0x17685E);
    public static final Color BRAND_TITLE = color(0xE4F1F0), BRAND_BODY = color(0xD4E9E8);
    public static final Color BOOK_GLOW = new Color(228, 241, 240, 15), BOOK_RING = new Color(228, 241, 240, 26);
    public static final Color BOOK_SHADOW = new Color(12, 22, 23, 40), BOOK_MARK = color(0xE6B779);
    public static final Color BOOK_LEFT = color(0xE9F4EE), BOOK_RIGHT = color(0xD1E8DE);
    public static final Color BOOK_SPINE = color(0x96BBB0), BOOK_LINES = color(0xAAC8BE);
    public record Palette(Color background, Color surface, Color text, Color muted, Color line,
                          Color accent, Color error, Color success, Color field) { }
    private static boolean dark;
    private ThemeManager() { }
    public static boolean isDark() { return dark; }
    public static Palette palette() {
        return new Palette(AppTheme.color("background",dark), AppTheme.color("surface",dark),
                AppTheme.color("onSurface",dark), AppTheme.color("muted",dark), AppTheme.color("border",dark),
                AppTheme.color("primary",dark), AppTheme.color("danger",dark), AppTheme.color("success",dark),
                AppTheme.color("surface",dark));
    }
    public static void install(boolean useDark) {
        dark = useDark;
        DesktopStyles.install(dark);
    }
    public static Color color(int hex) { return new Color(hex); }
}
