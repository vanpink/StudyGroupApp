package vn.edu.studygroup.client.ui.component;

import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Brand illustration painted as vectors, independent of network and account state. */
public final class BrandPanel extends JPanel {
    public BrandPanel() {
        super(new BorderLayout());
        setPreferredSize(new Dimension(ThemeManager.BRAND_WIDTH, ThemeManager.FORM_MAX_HEIGHT));
        setBorder(new EmptyBorder(AppTheme.XXL, AppTheme.XXL, AppTheme.XXL, AppTheme.XXL));
        add(text("StudyGroup", true), BorderLayout.NORTH);
        JPanel bottom = transparent(); bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.add(text("Đã có mã mời?", true));
        bottom.add(Box.createVerticalStrut(AppTheme.S));
        bottom.add(text("Sau khi đăng nhập, chọn “Tham gia bằng mã”", false));
        bottom.add(text("để vào nhóm học của bạn.", false));
        add(bottom, BorderLayout.SOUTH);
    }
    private JPanel transparent() { JPanel panel = new JPanel(); panel.setOpaque(false); return panel; }
    private JLabel text(String text, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(bold ? AppTheme.font(AppTheme.TITLE).deriveFont(Font.BOLD) : AppTheme.font(AppTheme.BODY));
        label.setForeground(bold ? ThemeManager.BRAND_TITLE : ThemeManager.BRAND_BODY);
        return label;
    }
    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, ThemeManager.BRAND_START, getWidth(), getHeight(), ThemeManager.BRAND_END));
        g.fillRect(0, 0, getWidth(), getHeight());
        BorderLayout layout = (BorderLayout)getLayout();
        Component heading = layout.getLayoutComponent(BorderLayout.NORTH);
        Component footer = layout.getLayoutComponent(BorderLayout.SOUTH);
        int top = heading.getY() + heading.getHeight();
        int room = Math.max(0, footer.getY() - top);
        int centerX = getWidth() / 2, centerY = top + room / 2;
        double scale = Math.min(1d, room / 300d);
        g.translate(centerX, centerY);
        g.scale(scale, scale);
        g.translate(-centerX, -centerY);
        g.setColor(ThemeManager.BOOK_GLOW); g.fillOval(centerX - 140, centerY - 135, 280, 280);
        g.setColor(ThemeManager.BOOK_RING); g.drawOval(centerX - 112, centerY - 108, 224, 224);
        g.rotate(-0.12, centerX, centerY);
        g.setColor(ThemeManager.BOOK_SHADOW); g.fillRoundRect(centerX - 80, centerY - 55, 172, 127, 20, 20);
        g.setColor(ThemeManager.BOOK_LEFT); g.fillRoundRect(centerX - 88, centerY - 65, 172, 124, 16, 16);
        g.setColor(ThemeManager.BOOK_RIGHT); g.fillRoundRect(centerX - 1, centerY - 65, 85, 124, 16, 16);
        g.setColor(ThemeManager.BOOK_SPINE); g.setStroke(new BasicStroke(2)); g.drawLine(centerX, centerY - 54, centerX, centerY + 48);
        for (int i = 0; i < 4; i++) {
            g.setColor(ThemeManager.BOOK_LINES); g.fillRoundRect(centerX - 68, centerY - 38 + i * 19, i == 3 ? 30 : 48, 4, 4, 4);
            g.fillRoundRect(centerX + 17, centerY - 38 + i * 19, i == 3 ? 28 : 48, 4, 4, 4);
        }
        g.setColor(ThemeManager.BOOK_MARK); g.fillRoundRect(centerX + 39, centerY - 84, 13, 54, 4, 4);
        g.dispose();
    }
}
