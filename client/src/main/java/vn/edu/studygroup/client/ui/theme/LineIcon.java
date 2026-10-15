package vn.edu.studygroup.client.ui.theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/** Small scalable line icons, drawn locally without image assets or external fonts. */
public record LineIcon(Kind kind, int size) implements Icon {
    public enum Kind { USER, MAIL, LOCK, ID, EYE, EYE_OFF, BOOK, MOON, SUN, ARROW }
    @Override public int getIconWidth() { return size; }
    @Override public int getIconHeight() { return size; }
    @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(x, y); g.scale(size / 24.0, size / 24.0);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(ThemeManager.palette().muted()); g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (kind) {
            case USER -> { g.draw(new Ellipse2D.Double(8, 3, 8, 8)); g.draw(new Arc2D.Double(4, 13, 16, 14, 0, 180, Arc2D.OPEN)); }
            case MAIL -> { g.drawRoundRect(3, 5, 18, 14, 4, 4); g.drawLine(4, 6, 12, 12); g.drawLine(12, 12, 20, 6); }
            case LOCK -> { g.drawRoundRect(5, 10, 14, 11, 3, 3); g.draw(new Arc2D.Double(8, 2, 8, 15, 0, 180, Arc2D.OPEN)); g.drawLine(12, 14, 12, 17); }
            case ID -> { g.drawRoundRect(2, 5, 20, 14, 3, 3); g.drawOval(5, 8, 4, 4); g.drawLine(5, 15, 9, 15); g.drawLine(13, 9, 19, 9); g.drawLine(13, 14, 17, 14); }
            case EYE, EYE_OFF -> {
                Path2D path = new Path2D.Double(); path.moveTo(2, 12); path.curveTo(7, 3, 17, 3, 22, 12); path.curveTo(17, 21, 7, 21, 2, 12); g.draw(path); g.drawOval(9, 9, 6, 6);
                if (kind == Kind.EYE_OFF) g.drawLine(3, 3, 21, 21);
            }
            case BOOK -> { g.drawRoundRect(3, 4, 18, 16, 3, 3); g.drawLine(12, 5, 12, 19); g.drawLine(6, 8, 9, 8); g.drawLine(15, 8, 18, 8); }
            case MOON -> { g.draw(new Arc2D.Double(4, 3, 16, 18, 65, 285, Arc2D.OPEN)); g.draw(new Arc2D.Double(10, 1, 13, 14, 120, 215, Arc2D.OPEN)); }
            case SUN -> { g.drawOval(7, 7, 10, 10); for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; g.drawLine((int)(12 + 8 * Math.cos(a)), (int)(12 + 8 * Math.sin(a)), (int)(12 + 11 * Math.cos(a)), (int)(12 + 11 * Math.sin(a))); } }
            case ARROW -> { g.drawLine(4, 12, 20, 12); g.drawLine(15, 7, 20, 12); g.drawLine(15, 17, 20, 12); }
        }
        g.dispose();
    }
}
