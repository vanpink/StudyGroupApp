package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.client.ui.Style;
import vn.edu.studygroup.client.ui.component.*;
import vn.edu.studygroup.client.ui.theme.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** Account forms and presentation state only; all network actions belong to the controller. */
public final class AuthPanel extends JPanel {
    public final JButton loginTab = Style.authButton("Đăng nhập", false);
    public final JButton registerTab = Style.authButton("Đăng ký", false);
    public final JButton theme = Style.authButton("", false);
    public final JButton retry = Style.authButton("Thử lại", false);
    public final JButton login = Style.authButton("Đăng nhập", true);
    public final JButton register = Style.authButton("Tạo tài khoản", true);
    public final JButton toRegister = Style.authButton("Tạo tài khoản", false);
    public final JButton toLogin = Style.authButton("Đăng nhập", false);
    public final JCheckBox remember = new JCheckBox("Ghi nhớ đăng nhập");
    public final JLabel connection = Style.authLabel("Đang kết nối server…", 12, "muted");
    public final JLabel notice = Style.authLabel(" ", 12, "muted");
    public final Map<String, FormField> loginFields = new LinkedHashMap<>();
    public final Map<String, FormField> registerFields = new LinkedHashMap<>();
    public final JProgressBar strength = new JProgressBar(0, 3);
    public final JLabel strengthText = Style.authLabel("8 ký tự trở lên, có cả chữ và số", 11, "muted");
    private final CardLayout cards = new CardLayout();
    private final JPanel formCards = Style.panel(cards);
    private boolean registering;
    private boolean online;
    private boolean busy;

    public AuthPanel() {
        super(new BorderLayout());
        setName("authPanel");
        add(new BrandPanel(), BorderLayout.WEST);
        JPanel right = new JPanel(new BorderLayout(0, 12)); right.putClientProperty("studygroup.role", "surface");
        right.setBorder(new EmptyBorder(24, 40, 20, 40));
        JPanel toolbar = Style.panel(new BorderLayout());
        JLabel caption = Style.authLabel("CHÀO MỪNG ĐẾN STUDYGROUP", 10, "muted"); toolbar.add(caption, BorderLayout.WEST);
        theme.setPreferredSize(new Dimension(38, 34)); theme.setName("themeToggle"); toolbar.add(theme, BorderLayout.EAST);
        JPanel heading = Style.panel(new BorderLayout(0, 12)); heading.add(toolbar, BorderLayout.NORTH);
        JPanel tabs = Style.panel(new GridLayout(1, 2, 8, 0)); tabs.add(loginTab); tabs.add(registerTab);
        loginTab.setName("loginTab"); registerTab.setName("registerTab"); heading.add(tabs, BorderLayout.SOUTH);
        right.add(heading, BorderLayout.NORTH);
        formCards.add(loginForm(), "login"); formCards.add(registerForm(), "register");
        JScrollPane scroll = new JScrollPane(formCards); scroll.setBorder(null); scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18); right.add(scroll, BorderLayout.CENTER);
        JPanel footer = Style.panel(new BorderLayout(0, 2)); footer.add(notice, BorderLayout.NORTH);
        JPanel status = Style.panel(new BorderLayout(8, 0)); status.add(connection, BorderLayout.CENTER); status.add(retry, BorderLayout.EAST);
        retry.setPreferredSize(new Dimension(85, 32)); retry.setName("retry"); footer.add(status, BorderLayout.SOUTH); right.add(footer, BorderLayout.SOUTH);
        add(right, BorderLayout.CENTER);
        remember.setOpaque(false); remember.setName("remember");
        login.setName("loginSubmit"); register.setName("registerSubmit");
        toRegister.setPreferredSize(new Dimension(160, 34));
        showForm(false); refreshTheme();
    }
    private JPanel loginForm() {
        JPanel content = column();
        content.add(Box.createVerticalStrut(44));
        addFull(content, Style.authLabel("Rất vui được gặp lại bạn.", 27, "title")); content.add(Box.createVerticalStrut(10));
        addFull(content, Style.authLabel("Đăng nhập để tiếp tục hành trình học tập.", 13, "muted")); content.add(Box.createVerticalStrut(28));
        FormField username = field(loginFields, "username", "Tên đăng nhập", "Nhập tên đăng nhập", LineIcon.Kind.USER, false);
        FormField password = field(loginFields, "password", "Mật khẩu", "Nhập mật khẩu", LineIcon.Kind.LOCK, true);
        addFull(content, username); content.add(Box.createVerticalStrut(10)); addFull(content, password);
        content.add(Box.createVerticalStrut(4)); addFull(content, remember); content.add(Box.createVerticalStrut(24));
        addFull(content, login); content.add(Box.createVerticalStrut(20));
        JPanel link = Style.panel(new FlowLayout(FlowLayout.CENTER, 2, 0));
        link.add(Style.authLabel("Bạn chưa có tài khoản?", 12, "muted")); link.add(toRegister); addFull(content, link);
        content.add(Box.createVerticalGlue()); return content;
    }
    private JPanel registerForm() {
        JPanel content = column(); content.add(Box.createVerticalStrut(20));
        addFull(content, Style.authLabel("Bắt đầu từ hôm nay.", 27, "title")); content.add(Box.createVerticalStrut(7));
        addFull(content, Style.authLabel("Tạo tài khoản StudyGroup của riêng bạn.", 13, "muted")); content.add(Box.createVerticalStrut(20));
        FormField fullName = field(registerFields, "fullName", "Họ và tên", "Nguyễn Văn An", LineIcon.Kind.USER, false);
        FormField studentId = field(registerFields, "studentId", "MSSV (không bắt buộc)", "VD: 22110001", LineIcon.Kind.ID, false);
        FormField email = field(registerFields, "email", "Email", "ban@example.com", LineIcon.Kind.MAIL, false);
        FormField username = field(registerFields, "username", "Tên đăng nhập", "4–20 chữ, số hoặc dấu _", LineIcon.Kind.USER, false);
        FormField password = field(registerFields, "password", "Mật khẩu", "Tạo mật khẩu", LineIcon.Kind.LOCK, true);
        FormField confirm = field(registerFields, "confirmPassword", "Nhập lại mật khẩu", "Xác nhận mật khẩu", LineIcon.Kind.LOCK, true);
        addFull(content, pair(fullName, studentId)); content.add(Box.createVerticalStrut(5));
        addFull(content, email); content.add(Box.createVerticalStrut(5));
        addFull(content, username); content.add(Box.createVerticalStrut(5));
        addFull(content, pair(password, confirm));
        strength.setName("passwordStrength"); strength.setPreferredSize(new Dimension(100, 5)); strength.setBorderPainted(false);
        addFull(content, strength); content.add(Box.createVerticalStrut(6)); addFull(content, strengthText);
        content.add(Box.createVerticalStrut(18)); addFull(content, register); content.add(Box.createVerticalStrut(10));
        JPanel link = Style.panel(new FlowLayout(FlowLayout.CENTER, 2, 0));
        link.add(Style.authLabel("Đã có tài khoản?", 12, "muted")); link.add(toLogin); addFull(content, link);
        content.add(Box.createVerticalGlue()); return content;
    }
    private JPanel column() { JPanel panel = Style.panel(null); panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS)); return panel; }
    private JPanel pair(Component left, Component right) { JPanel row = Style.panel(new GridLayout(1, 2, 14, 0)); row.add(left); row.add(right); return row; }
    private void addFull(JPanel panel, JComponent component) {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height)); panel.add(component);
    }
    private FormField field(Map<String, FormField> target, String key, String title, String placeholder, LineIcon.Kind icon, boolean password) {
        FormField field = new FormField((target == loginFields ? "login." : "register.") + key, title, placeholder, icon, password);
        target.put(key, field); return field;
    }
    public boolean registering() { return registering; }
    public void showForm(boolean showRegister) {
        registering = showRegister; cards.show(formCards, showRegister ? "register" : "login");
        loginTab.putClientProperty("JButton.buttonType", showRegister ? "borderless" : "roundRect");
        registerTab.putClientProperty("JButton.buttonType", showRegister ? "roundRect" : "borderless");
        loginTab.setFont(loginTab.getFont().deriveFont(showRegister ? Font.PLAIN : Font.BOLD));
        registerTab.setFont(registerTab.getFont().deriveFont(showRegister ? Font.BOLD : Font.PLAIN));
        JRootPane root = SwingUtilities.getRootPane(this); if (root != null) root.setDefaultButton(showRegister ? register : login);
        SwingUtilities.invokeLater(() -> (showRegister ? registerFields.get("fullName") : loginFields.get("username")).input.requestFocusInWindow());
    }
    public void connection(boolean connected, boolean connecting) {
        online = connected;
        connection.setText(connecting ? "●  Đang kết nối server…" : connected ? "●  Đã kết nối server" : "●  Mất kết nối server");
        connection.putClientProperty("studygroup.role", connected ? "success" : connecting ? "muted" : "error");
        retry.setVisible(!connected); retry.setEnabled(!connecting && !busy); updateButtons(); Style.refresh(connection);
    }
    public void busy(boolean value) {
        busy = value; updateButtons();
        loginTab.setEnabled(!busy); registerTab.setEnabled(!busy); toLogin.setEnabled(!busy); toRegister.setEnabled(!busy);
        remember.setEnabled(!busy); retry.setEnabled(!busy);
        for (var fields : java.util.List.of(loginFields, registerFields)) for (FormField field : fields.values()) {
            field.input.setEnabled(!busy); if (field.reveal != null) field.reveal.setEnabled(!busy);
        }
    }
    private void updateButtons() {
        login.setEnabled(online && !busy); register.setEnabled(online && !busy);
        login.setText(busy && !registering ? "Đang xử lý…" : "Đăng nhập");
        register.setText(busy && registering ? "Đang xử lý…" : "Tạo tài khoản");
    }
    public void notice(String message, boolean success) {
        notice.setText(message == null || message.isBlank() ? " " : message);
        notice.setToolTipText(message); notice.putClientProperty("studygroup.role", success ? "success" : "error"); Style.refresh(notice);
    }
    public void clearErrors() { loginFields.values().forEach(field -> field.error(null)); registerFields.values().forEach(field -> field.error(null)); }
    public void clearPasswords() {
        for (var fields : java.util.List.of(loginFields, registerFields)) for (FormField field : fields.values()) {
            if (field.input instanceof JPasswordField) { field.input.setText(""); field.hidePassword(); }
        }
    }
    public void refreshTheme() {
        SwingUtilities.updateComponentTreeUI(this);
        Style.refresh(this);
        formCards.setOpaque(true); formCards.setBackground(ThemeManager.palette().surface());
        theme.setIcon(new LineIcon(ThemeManager.isDark() ? LineIcon.Kind.SUN : LineIcon.Kind.MOON, 20));
        theme.setToolTipText(ThemeManager.isDark() ? "Chuyển sang giao diện sáng" : "Chuyển sang giao diện tối");
        theme.getAccessibleContext().setAccessibleName(theme.getToolTipText());
        strength.setForeground(ThemeManager.palette().accent());
        revalidate(); repaint();
    }
}
