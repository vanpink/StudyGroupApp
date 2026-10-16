package vn.edu.studygroup.common.ui.theme;

import com.formdev.flatlaf.FlatLaf;
import java.awt.*;

/** Desktop-only design tokens. Does not change the approved authentication theme. */
public final class AppTheme {
    private AppTheme() { }
    public static final int XS=4, S=8, M=12, L=16, XL=24, XXL=32;
    public static final int CONTROL_RADIUS=8, CARD_RADIUS=12;
    public static boolean dark() { return FlatLaf.isLafDark(); }
    public static Color color(String token) { return color(token, dark()); }
    public static Color color(String token, boolean dark) {
        int value = switch (token) {
            case "background", "alt" -> dark ? 0x0F1A1D : 0xF4F7F7;
            case "surface", "other" -> dark ? 0x16262A : 0xFFFFFF;
            case "border" -> dark ? 0x354A4F : 0xE1E7E7;
            case "muted" -> dark ? 0x9DB3B3 : 0x5B6B6E;
            case "nav" -> dark ? 0x0A2A30 : 0x0F3D45;
            case "navText" -> 0xC4DEDA;
            case "primary", "mine" -> dark ? 0x2BB3A3 : 0x0B7F73;
            case "onPrimary" -> dark ? 0x08201F : 0xFFFFFF;
            case "soft" -> dark ? 0x1A3F3F : 0xE3F3F0;
            case "success" -> dark ? 0x4CC27A : 0x207C46;
            case "warning" -> dark ? 0xF0B94A : 0x84560F;
            case "danger" -> dark ? 0xF2827F : 0xB93832;
            case "dangerSoft" -> dark ? 0x3B2325 : 0xFDEDEB;
            case "onDanger" -> dark ? 0x291313 : 0xFFFFFF;
            case "log" -> 0x101F23;
            case "logText" -> 0xC4DEDA;
            case "logWarn" -> 0xF0B94A;
            case "logError" -> 0xF2827F;
            default -> dark ? 0xE6F0EF : 0x16282B;
        };
        return new Color(value);
    }
    public static Font font(int size) { return new Font("Segoe UI", Font.PLAIN, size); }
    /** Fits the usable monitor area, including Windows taskbar and display scaling. */
    public static void sizeWindow(Window window) {
        Rectangle bounds = window.getGraphicsConfiguration().getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(window.getGraphicsConfiguration());
        int width = bounds.width-insets.left-insets.right, height=bounds.height-insets.top-insets.bottom;
        window.setMinimumSize(new Dimension(Math.min(1000,width), Math.min(640,height)));
        window.setSize(Math.min(1280,width), Math.min(800,height));
        window.setLocation(bounds.x+insets.left+(width-window.getWidth())/2, bounds.y+insets.top+(height-window.getHeight())/2);
    }
}
