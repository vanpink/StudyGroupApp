package vn.edu.studygroup.client.ui.component;

import vn.edu.studygroup.client.ui.Style;
import vn.edu.studygroup.client.ui.theme.LineIcon;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/** Label/input/error row with an independent password reveal control. */
public final class FormField extends JPanel {
    public final JTextField input;
    public final JLabel error = Style.authLabel(" ", 11, "error");
    public final JLabel caps = Style.authLabel(" ", 11, "muted");
    public final JToggleButton reveal;
    private final char echo;
    public FormField(String name, String title, String placeholder, LineIcon.Kind icon, boolean password) {
        super(new BorderLayout(0, 5)); setOpaque(false);
        input = password ? new JPasswordField() : new JTextField(); input.setName(name);
        input.getAccessibleContext().setAccessibleName(title);
        input.putClientProperty("JTextField.placeholderText", placeholder);
        input.putClientProperty("JTextField.leadingIcon", new LineIcon(icon, 19));
        input.setPreferredSize(new Dimension(200, 44));
        input.setMargin(new Insets(8, 12, 8, 12));
        JLabel label = Style.authLabel(title, 12, "text"); label.setLabelFor(input);
        add(label, BorderLayout.NORTH); add(input, BorderLayout.CENTER);
        JPanel feedback = new JPanel(new GridLayout(password ? 2 : 1, 1, 0, 0)); feedback.setOpaque(false);
        error.setPreferredSize(new Dimension(100, 16)); feedback.add(error);
        if (password) {
            JPasswordField secret = (JPasswordField) input;
            echo = secret.getEchoChar();
            reveal = new JToggleButton(new LineIcon(LineIcon.Kind.EYE, 18));
            reveal.setName(name + "Reveal");
            reveal.putClientProperty("JButton.buttonType", "toolBarButton");
            reveal.setToolTipText("Hiện mật khẩu"); reveal.getAccessibleContext().setAccessibleName("Hiện mật khẩu: " + title);
            reveal.addActionListener(event -> {
                secret.setEchoChar(reveal.isSelected() ? (char) 0 : echo);
                reveal.setIcon(new LineIcon(reveal.isSelected() ? LineIcon.Kind.EYE_OFF : LineIcon.Kind.EYE, 18));
                reveal.setToolTipText(reveal.isSelected() ? "Ẩn mật khẩu" : "Hiện mật khẩu");
                reveal.getAccessibleContext().setAccessibleName(reveal.getToolTipText() + ": " + title);
            });
            input.putClientProperty("JTextField.trailingComponent", reveal);
            caps.setPreferredSize(new Dimension(100, 14)); feedback.add(caps);
            secret.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent event) { updateCaps(); }
                @Override public void focusLost(FocusEvent event) { caps.setText(" "); }
            });
            secret.addKeyListener(new KeyAdapter() {
                @Override public void keyReleased(KeyEvent event) { updateCaps(); }
            });
        } else { reveal = null; echo = 0; }
        add(feedback, BorderLayout.SOUTH);
    }
    private void updateCaps() {
        try { caps.setText(Toolkit.getDefaultToolkit().getLockingKeyState(KeyEvent.VK_CAPS_LOCK) ? "Caps Lock đang bật" : " "); }
        catch (UnsupportedOperationException | SecurityException exception) { caps.setText(" "); }
    }
    public void error(String message) {
        error.setText(message == null || message.isBlank() ? " " : message);
        error.setToolTipText(message);
        input.putClientProperty("JComponent.outline", message == null || message.isBlank() ? null : "error");
    }
    public void hidePassword() {
        if (input instanceof JPasswordField password) {
            password.setEchoChar(echo); reveal.setSelected(false); reveal.setIcon(new LineIcon(LineIcon.Kind.EYE, 18));
            reveal.setToolTipText("Hiện mật khẩu");
        }
    }
}
