package vn.edu.studygroup.server.ui;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;

/** Màu sắc và thành phần Swing dùng chung, không cần thư viện giao diện. */
public class Style {
    public static final Color NAVY = new Color(0x243A34);
    public static final Color BLUE = new Color(0x257563);
    public static final Color BACKGROUND = new Color(0xF4F6F3);
    public static final Color TEXT = new Color(0x24312C);
    public static final Color MUTED = new Color(0x738078);
    public static final Color LINE = new Color(0xDEE5DE);
    public static final Color SOFT = new Color(0xEAF3ED);

    public static void install() {
        Font font = new Font("Segoe UI", Font.PLAIN, 14);
        for (String key : new String[]{"Label.font", "Button.font", "TextField.font", "TextArea.font",
                "TabbedPane.font", "ToolTip.font", "ComboBox.font", "List.font", "OptionPane.messageFont", "OptionPane.buttonFont"}) UIManager.put(key, font);
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("TextField.caretForeground", BLUE);
        UIManager.put("TabbedPane.selected", Color.WHITE);
        UIManager.put("TabbedPane.contentAreaColor", Color.WHITE);
        UIManager.put("TabbedPane.focus", Color.WHITE);
        UIManager.put("TabbedPane.tabInsets", new Insets(10, 18, 10, 18));
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ComboBox.background", Color.WHITE);
        UIManager.put("OptionPane.okButtonText", "Xác nhận");
        UIManager.put("OptionPane.cancelButtonText", "Hủy");
    }

    public static JLabel label(String text, int size, boolean bold) {
        JLabel label = new JLabel(text);
        label.putClientProperty("html.disable", Boolean.TRUE);
        label.setFont(new Font("Segoe UI", bold ? Font.BOLD : Font.PLAIN, size));
        label.setForeground(TEXT);
        return label;
    }

    public static JPanel panel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    public static JTabbedPane tabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("Segoe UI", Font.BOLD, 14));
        tabs.setUI(new javax.swing.plaf.basic.BasicTabbedPaneUI() {
            @Override protected Insets getContentBorderInsets(int placement) { return new Insets(0, 0, 0, 0); }
            @Override protected void paintContentBorder(Graphics g, int placement, int selected) { }
            @Override protected void paintFocusIndicator(Graphics g, int placement, Rectangle[] rects,
                    int index, Rectangle icon, Rectangle text, boolean selected) { }
            @Override protected void paintTabBorder(Graphics g, int placement, int index,
                    int x, int y, int width, int height, boolean selected) {
                if (selected) { g.setColor(BLUE); g.fillRect(x + 12, y + height - 3, width - 24, 3); }
            }
            @Override protected void paintTabBackground(Graphics g, int placement, int index,
                    int x, int y, int width, int height, boolean selected) {
                g.setColor(BACKGROUND); g.fillRect(x, y, width, height);
            }
        });
        return tabs;
    }

    public static JPanel surface(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(new LineBorder(LINE), new EmptyBorder(20, 22, 20, 22)));
        return panel;
    }

    public static JPanel header(String title, String subtitle) {
        JPanel panel = surface(new BorderLayout(0, 4));
        panel.add(label(title, 23, true), BorderLayout.NORTH);
        JLabel detail = label(subtitle, 13, false);
        detail.setForeground(MUTED);
        panel.add(detail, BorderLayout.SOUTH);
        return panel;
    }

    public static JPanel card(String title) {
        JPanel panel = surface(new BorderLayout(12, 16));
        panel.add(label(title, 16, true), BorderLayout.NORTH);
        return panel;
    }

    public static void input(JTextField field) {
        field.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        field.setBackground(Color.WHITE);
        field.setForeground(TEXT);
        field.setDisabledTextColor(MUTED);
        field.setBorder(BorderFactory.createCompoundBorder(new LineBorder(LINE), new EmptyBorder(9, 11, 9, 11)));
    }

    public static JPanel field(String title, JTextField field) {
        JPanel panel = panel(new BorderLayout(0, 6));
        JLabel label = label(title, 12, true);
        label.setLabelFor(field);
        input(field);
        panel.add(label, BorderLayout.NORTH);
        panel.add(field, BorderLayout.CENTER);
        return panel;
    }

    public static JButton button(String title, boolean primary) {
        JButton button = new JButton(title) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill = !isEnabled() ? BACKGROUND : primary ? BLUE : Color.WHITE;
                if (isEnabled() && getModel().isRollover()) fill = primary ? BLUE.darker() : SOFT;
                g.setColor(fill);
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g.setColor(isFocusOwner() ? BLUE : primary && isEnabled() ? BLUE : LINE);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setFont(new Font("Segoe UI", Font.BOLD, 13));
        button.setForeground(primary ? Color.WHITE : TEXT);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(10, 16, 10, 16));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addPropertyChangeListener("enabled", event -> button.setForeground(!button.isEnabled() ? MUTED : primary ? Color.WHITE : TEXT));
        return button;
    }

    public static JTextArea textArea() {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        area.setMargin(new Insets(16, 18, 16, 18));
        area.setForeground(TEXT);
        area.setBackground(Color.WHITE);
        return area;
    }

    public static JScrollPane scroll(Component component) {
        JScrollPane scroll = new JScrollPane(component);
        scroll.setBorder(new LineBorder(LINE));
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        return scroll;
    }
}
