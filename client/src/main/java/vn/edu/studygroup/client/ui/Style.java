package vn.edu.studygroup.client.ui;

import javax.swing.*;
import java.awt.*;

/** Chỉ định màu, font và khoảng cách bằng Swing có sẵn. */
public class Style {
    public static final Color NAVY = new Color(0x192A46);
    public static final Color BLUE = new Color(0x4F56D9);
    public static final Color BACKGROUND = new Color(0xF3F5FA);
    public static final Color TEXT = new Color(0x263550);
    public static final Color MUTED = new Color(0x66758B);

    public static void install() {
        Font font = new Font("Segoe UI", Font.PLAIN, 14);
        for (String key : new String[]{"Label.font", "Button.font", "TextField.font",
                "TextArea.font", "TabbedPane.font", "ToolTip.font"}) {
            UIManager.put(key, font);
        }
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("Button.gradient", null);
        UIManager.put("Button.disabledText", MUTED);
    }

    public static JLabel label(String text, int size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", bold ? Font.BOLD : Font.PLAIN, size));
        return label;
    }

    public static JPanel header(String title, String subtitle) {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(NAVY);
        panel.setBorder(BorderFactory.createEmptyBorder(22, 26, 22, 26));
        JLabel heading = label(title, 26, true);
        heading.setForeground(Color.WHITE);
        JLabel detail = label(subtitle, 13, false);
        detail.setForeground(new Color(0xC8D4E8));
        panel.add(heading, BorderLayout.NORTH);
        panel.add(detail, BorderLayout.SOUTH);
        return panel;
    }

    public static JPanel card(String title) {
        JPanel panel = new JPanel(new BorderLayout(12, 16));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE0E5EF)),
                BorderFactory.createEmptyBorder(18, 18, 18, 18)));
        panel.add(label(title, 17, true), BorderLayout.NORTH);
        return panel;
    }

    public static JPanel field(String title, JTextField field) {
        JPanel panel = new JPanel(new BorderLayout(0, 7));
        panel.setOpaque(false);
        JLabel label = label(title, 13, true);
        label.setLabelFor(field);
        field.setMargin(new Insets(4, 9, 4, 9));
        field.setDisabledTextColor(MUTED);
        panel.add(label, BorderLayout.NORTH);
        panel.add(field, BorderLayout.CENTER);
        return panel;
    }

    public static JButton button(String title, boolean primary) {
        JButton button = new JButton(title);
        button.setBackground(primary ? BLUE : new Color(0xEAEFFA));
        button.setForeground(primary ? Color.WHITE : TEXT);
        button.setFont(new Font("Segoe UI", Font.BOLD, 13));
        button.setMargin(new Insets(7, 13, 7, 13));
        button.addPropertyChangeListener("enabled", event -> button.setBackground(
                button.isEnabled() && primary ? BLUE : new Color(0xEAEFFA)));
        return button;
    }

    public static JTextArea textArea() {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setMargin(new Insets(14, 14, 14, 14));
        area.setForeground(TEXT);
        return area;
    }
}
