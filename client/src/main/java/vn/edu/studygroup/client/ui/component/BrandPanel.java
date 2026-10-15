package vn.edu.studygroup.client.ui.component;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Brand illustration painted as vectors, independent of network and account state. */
public final class BrandPanel extends JPanel {
    public BrandPanel() {
        super(new BorderLayout()); setPreferredSize(new Dimension(380, 720)); setBorder(new EmptyBorder(42, 38, 34, 32));
        JPanel top = transparent(); top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(text("S / G", 18, true, new Color(0x8FDACC))); top.add(Box.createVerticalStrut(12));
        top.add(text("StudyGroup", 30, true, Color.WHITE));
        add(top, BorderLayout.NORTH);
        JPanel bottom = transparent(); bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.add(text("Mỗi hành trình học tập", 23, true, Color.WHITE));
        bottom.add(text("bắt đầu từ bạn.", 23, true, Color.WHITE));
        bottom.add(Box.createVerticalStrut(18));
        bottom.add(text("Một tài khoản cho hành trình học tập.", 13, false, new Color(0xBDD7D8)));
        bottom.add(Box.createVerticalStrut(8));
        bottom.add(text("Hồ sơ của bạn. Kết nối của bạn.", 13, false, new Color(0xBDD7D8)));
        bottom.add(Box.createVerticalStrut(28));
        bottom.add(text("01   Tạo tài khoản", 12, false, new Color(0xD4E9E8)));
        bottom.add(Box.createVerticalStrut(10));
        bottom.add(text("02   Đăng nhập và sẵn sàng", 12, false, new Color(0xD4E9E8)));
        bottom.add(Box.createVerticalStrut(40));
        bottom.add(text("KHÔNG GIAN HỌC TẬP CỦA BẠN", 10, true, new Color(0x91B9BD)));
        add(bottom, BorderLayout.SOUTH);
    }
    private JPanel transparent() { JPanel panel = new JPanel(); panel.setOpaque(false); return panel; }
    private JLabel text(String text, int size, boolean bold, Color color) {
        JLabel label = new JLabel(text); label.setFont(new Font("Segoe UI", bold ? Font.BOLD : Font.PLAIN, size)); label.setForeground(color); return label;
    }
    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(0x12313D), getWidth(), getHeight(), new Color(0x17685E)));
        g.fillRect(0, 0, getWidth(), getHeight());
        int centerX = getWidth() / 2, centerY = Math.max(240, getHeight() / 2 - 62);
        g.setColor(new Color(255, 255, 255, 13)); g.fillOval(centerX - 140, centerY - 135, 280, 280);
        g.setColor(new Color(255, 255, 255, 22)); g.drawOval(centerX - 112, centerY - 108, 224, 224);
        g.rotate(-0.12, centerX, centerY);
        g.setColor(new Color(0, 0, 0, 30)); g.fillRoundRect(centerX - 80, centerY - 55, 172, 127, 20, 20);
        g.setColor(new Color(0xE9F4EE)); g.fillRoundRect(centerX - 88, centerY - 65, 172, 124, 16, 16);
        g.setColor(new Color(0xD1E8DE)); g.fillRoundRect(centerX - 1, centerY - 65, 85, 124, 16, 16);
        g.setColor(new Color(0x96BBB0)); g.setStroke(new BasicStroke(2)); g.drawLine(centerX, centerY - 54, centerX, centerY + 48);
        for (int i = 0; i < 4; i++) {
            g.setColor(new Color(0xAAC8BE)); g.fillRoundRect(centerX - 68, centerY - 38 + i * 19, i == 3 ? 30 : 48, 4, 4, 4);
            g.fillRoundRect(centerX + 17, centerY - 38 + i * 19, i == 3 ? 28 : 48, 4, 4, 4);
        }
        g.setColor(new Color(0xE6B779)); g.fillRoundRect(centerX + 39, centerY - 84, 13, 54, 4, 4);
        g.dispose();
    }
}
