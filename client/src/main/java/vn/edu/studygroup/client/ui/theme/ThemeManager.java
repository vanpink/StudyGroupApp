package vn.edu.studygroup.client.ui.theme;

import com.formdev.flatlaf.*;
import javax.swing.*;
import javax.swing.plaf.FontUIResource;
import java.awt.*;

/** Central palette, typography and light/dark FlatLaf setup. */
public final class ThemeManager {
    public record Palette(Color background, Color surface, Color text, Color muted, Color line,
                          Color accent, Color error, Color success, Color field) { }
    private static boolean dark;
    private ThemeManager() { }
    public static boolean isDark() { return dark; }
    public static Palette palette() {
        return dark ? new Palette(color(0x121C24), color(0x19262F), color(0xE8F0F4), color(0xA0B2BF), color(0x354651),
                color(0x218F82), color(0xFF9090), color(0x70D6B5), color(0x22333E))
                : new Palette(color(0xF1F5F4), Color.WHITE, color(0x16303B), color(0x697C86), color(0xDCE5E8),
                color(0x087E71), color(0xC44046), color(0x087C59), color(0xF7F9FA));
    }
    public static void install(boolean useDark) {
        dark = useDark;
        if (dark) FlatDarkLaf.setup(); else FlatLightLaf.setup();
        Palette p = palette();
        UIManager.put("defaultFont", new FontUIResource("Segoe UI", Font.PLAIN, 14));
        UIManager.put("Panel.background", p.surface());
        UIManager.put("Label.foreground", p.text());
        UIManager.put("Component.arc", 14);
        UIManager.put("Button.arc", 14);
        UIManager.put("TextComponent.arc", 14);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.focusColor", p.accent());
        UIManager.put("Component.borderColor", p.line());
        UIManager.put("Component.error.borderColor", p.error());
        UIManager.put("TextField.background", p.field());
        UIManager.put("PasswordField.background", p.field());
        UIManager.put("TextField.foreground", p.text());
        UIManager.put("PasswordField.foreground", p.text());
        UIManager.put("TextField.caretForeground", p.accent());
        UIManager.put("PasswordField.caretForeground", p.accent());
        UIManager.put("CheckBox.icon.selectedBackground", p.accent());
        UIManager.put("CheckBox.icon.selectedBorderColor", p.accent());
        UIManager.put("Button.default.background", p.accent());
        UIManager.put("Button.default.foreground", Color.WHITE);
        UIManager.put("ProgressBar.arc", 8);
        UIManager.put("ScrollBar.width", 8);
        FlatLaf.updateUI();
    }
    public static Color color(int hex) { return new Color(hex); }
}
