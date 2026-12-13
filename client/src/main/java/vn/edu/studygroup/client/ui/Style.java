package vn.edu.studygroup.client.ui;

import vn.edu.studygroup.common.ui.theme.AppTheme;
import vn.edu.studygroup.common.ui.component.ActionButton;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;

/** Shared Swing helpers; account screens use the central FlatLaf theme. */
public class Style {
    public static JLabel authLabel(String text, int size, String role) {
        JLabel label = new JLabel(text);
        label.putClientProperty("html.disable", Boolean.TRUE);
        label.setFont(AppTheme.font(size).deriveFont(role.equals("title") ? Font.BOLD : Font.PLAIN));
        label.putClientProperty("studygroup.role", role);
        refresh(label);
        return label;
    }

    public static JButton authButton(String text, boolean primary) {
        JButton button = new ActionButton(text);
        button.putClientProperty("studygroup.role", primary ? "primary" : "link");
        button.setFont(AppTheme.font(AppTheme.BODY).deriveFont(Font.BOLD));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setPreferredSize(new Dimension(primary ? 220 : 130, primary ? 46 : 34));
        if (primary) button.putClientProperty("FlatLaf.styleClass", "authPrimary");
        if (!primary) button.putClientProperty("JButton.buttonType", "borderless");
        refresh(button);
        return button;
    }

    public static void refresh(Component component) {
        var palette = vn.edu.studygroup.client.ui.theme.ThemeManager.palette();
        if (component instanceof JComponent swing) {
            Object role = swing.getClientProperty("studygroup.role");
            if (role != null) {
                switch (role.toString()) {
                    case "muted" -> swing.setForeground(palette.muted());
                    case "error" -> swing.setForeground(palette.error());
                    case "success" -> swing.setForeground(palette.success());
                    case "title", "text" -> swing.setForeground(palette.text());
                    case "primary" -> { swing.setBackground(palette.accent()); swing.setForeground(AppTheme.color("onPrimary")); }
                    case "link" -> swing.setForeground(palette.accent());
                    case "surface" -> swing.setBackground(palette.surface());
                    case "background" -> swing.setBackground(palette.background());
                    default -> { }
                }
            }
        }
        if (component instanceof Container container) for (Component child : container.getComponents()) refresh(child);
    }
    public static final Color NAVY = AppTheme.color("nav");
    public static final Color BLUE = AppTheme.color("primary");
    public static final Color BACKGROUND = AppTheme.color("background");
    public static final Color TEXT = AppTheme.color("onSurface");
    public static final Color MUTED = AppTheme.color("muted");
    public static final Color LINE = AppTheme.color("border");
    public static final Color SOFT = AppTheme.color("soft");

    public static void install() {
        Font font = AppTheme.font(AppTheme.BODY);
        for (String key : new String[]{"Label.font", "Button.font", "TextField.font", "TextArea.font",
                "TabbedPane.font", "ToolTip.font", "ComboBox.font", "List.font", "OptionPane.messageFont", "OptionPane.buttonFont"}) UIManager.put(key, font);
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("TextField.caretForeground", BLUE);
        UIManager.put("TabbedPane.selected", AppTheme.color("surface"));
        UIManager.put("TabbedPane.contentAreaColor", AppTheme.color("surface"));
        UIManager.put("TabbedPane.focus", AppTheme.color("surface"));
        UIManager.put("TabbedPane.tabInsets", new Insets(10, 18, 10, 18));
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ComboBox.background", AppTheme.color("surface"));
        UIManager.put("OptionPane.okButtonText", "Xác nhận");
        UIManager.put("OptionPane.cancelButtonText", "Hủy");
    }

    public static JLabel label(String text, int size, boolean bold) {
        JLabel label = new JLabel(text);
        label.putClientProperty("html.disable", Boolean.TRUE);
        label.setFont(AppTheme.font(size).deriveFont(bold ? Font.BOLD : Font.PLAIN));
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
        tabs.setFont(AppTheme.font(AppTheme.BODY).deriveFont(Font.BOLD));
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
        panel.setBackground(AppTheme.color("surface"));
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
        field.setFont(AppTheme.font(AppTheme.BODY));
        field.setBackground(AppTheme.color("surface"));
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
                Color fill = !isEnabled() ? BACKGROUND : primary ? BLUE : AppTheme.color("surface");
                if (isEnabled() && getModel().isRollover()) fill = primary ? BLUE.darker() : SOFT;
                g.setColor(fill);
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g.setColor(isFocusOwner() ? BLUE : primary && isEnabled() ? BLUE : LINE);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setFont(AppTheme.font(AppTheme.SMALL).deriveFont(Font.BOLD));
        button.setForeground(primary ? AppTheme.color("surface") : TEXT);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(10, 16, 10, 16));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addPropertyChangeListener("enabled", event -> button.setForeground(!button.isEnabled() ? MUTED : primary ? AppTheme.color("surface") : TEXT));
        return button;
    }

    public static JTextArea textArea() {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(AppTheme.font(AppTheme.BODY));
        area.setMargin(new Insets(16, 18, 16, 18));
        area.setForeground(TEXT);
        area.setBackground(AppTheme.color("surface"));
        return area;
    }

    public static JScrollPane scroll(Component component) {
        JScrollPane scroll = new JScrollPane(component);
        scroll.setBorder(new LineBorder(LINE));
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        return scroll;
    }
}
