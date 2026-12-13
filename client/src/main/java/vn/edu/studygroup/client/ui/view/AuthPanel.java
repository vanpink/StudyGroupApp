package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.client.ui.Style;
import vn.edu.studygroup.client.ui.component.*;
import vn.edu.studygroup.client.ui.theme.*;
import vn.edu.studygroup.common.ui.component.PageDeck;
import vn.edu.studygroup.common.ui.component.Ui;
import vn.edu.studygroup.common.ui.theme.AppTheme;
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
    public final JLabel connection = Style.authLabel("Đang kết nối…", AppTheme.CAPTION, "muted");
    public final JLabel notice = Style.authLabel(" ", AppTheme.CAPTION, "muted");
    public final Map<String, FormField> loginFields = new LinkedHashMap<>();
    public final Map<String, FormField> registerFields = new LinkedHashMap<>();
    public final JProgressBar strength = new JProgressBar(0, 3);
    public final JLabel strengthText = Style.authLabel("8 ký tự trở lên, có cả chữ và số", AppTheme.CAPTION, "muted");
    private final PageDeck formCards = new PageDeck();
    private boolean registering;
    private boolean online;
    private boolean busy;

    public AuthPanel() {
        super(new BorderLayout());
        setName("authPanel");
        add(new BrandPanel(), BorderLayout.WEST);
        JPanel right = Style.panel(new BorderLayout(0, AppTheme.S));
        right.setMaximumSize(new Dimension(ThemeManager.FORM_MAX_WIDTH, ThemeManager.FORM_MAX_HEIGHT));
        right.setBorder(new EmptyBorder(AppTheme.M, AppTheme.XXL, AppTheme.M, AppTheme.XXL));
        JPanel toolbar = Style.panel(new BorderLayout());
        JLabel caption = Style.authLabel("Tài khoản StudyGroup", AppTheme.TITLE, "title"); toolbar.add(caption, BorderLayout.WEST);
        theme.setPreferredSize(new Dimension(38, 34)); theme.setName("themeToggle"); toolbar.add(theme, BorderLayout.EAST);
        JPanel heading = Style.panel(new BorderLayout(0, AppTheme.S)); heading.add(toolbar, BorderLayout.NORTH);
        JPanel tabs = Style.panel(new GridLayout(1, 2, AppTheme.S, 0)); tabs.add(loginTab); tabs.add(registerTab);
        loginTab.setName("loginTab"); registerTab.setName("registerTab"); heading.add(tabs, BorderLayout.SOUTH);
        right.add(heading, BorderLayout.NORTH);
        formCards.add(loginForm(), "login"); formCards.add(registerForm(), "register");
        right.add(formCards, BorderLayout.CENTER);
        JPanel footer = Style.panel(new BorderLayout(0, 2)); footer.add(notice, BorderLayout.NORTH);
        JPanel status = Style.panel(new BorderLayout(8, 0)); status.add(connection, BorderLayout.CENTER); status.add(retry, BorderLayout.EAST);
        retry.setPreferredSize(new Dimension(85, 32)); retry.setName("retry"); footer.add(status, BorderLayout.SOUTH); right.add(footer, BorderLayout.SOUTH);
        JPanel center = new JPanel();
        center.setLayout(new OverlayLayout(center));
        center.putClientProperty("studygroup.role", "surface");
        center.add(right);
        add(center, BorderLayout.CENTER);
        remember.setOpaque(false); remember.setName("remember");
        login.setName("loginSubmit"); register.setName("registerSubmit");
        toRegister.setPreferredSize(new Dimension(160, 34));
        showForm(false); refreshTheme();
    }
    private JPanel loginForm() {
        JPanel content = column();
        content.add(Box.createVerticalStrut(AppTheme.S));
        FormField username = field(loginFields, "username", "Tên đăng nhập", "Nhập tên đăng nhập", LineIcon.Kind.USER, false);
        FormField password = field(loginFields, "password", "Mật khẩu", "Nhập mật khẩu", LineIcon.Kind.LOCK, true);
        addFull(content, username); content.add(Box.createVerticalStrut(AppTheme.S)); addFull(content, password);
        content.add(Box.createVerticalStrut(AppTheme.XS)); addFull(content, remember);
        return formPage(content, login, "Bạn chưa có tài khoản?", toRegister);
    }
    private JPanel registerForm() {
        JPanel content = column(); content.add(Box.createVerticalStrut(AppTheme.S));
        FormField fullName = field(registerFields, "fullName", "Họ và tên", "Nguyễn Văn An", LineIcon.Kind.USER, false);
        FormField studentId = field(registerFields, "studentId", "MSSV (không bắt buộc)", "VD: 22110001", LineIcon.Kind.ID, false);
        FormField email = field(registerFields, "email", "Email", "ban@example.com", LineIcon.Kind.MAIL, false);
        FormField username = field(registerFields, "username", "Tên đăng nhập", "4–20 chữ, số hoặc dấu _", LineIcon.Kind.USER, false);
        FormField password = field(registerFields, "password", "Mật khẩu", "Tạo mật khẩu", LineIcon.Kind.LOCK, true);
        FormField confirm = field(registerFields, "confirmPassword", "Nhập lại mật khẩu", "Xác nhận mật khẩu", LineIcon.Kind.LOCK, true);
        addFull(content, pair(fullName, studentId)); content.add(Box.createVerticalStrut(AppTheme.XS));
        addFull(content, pair(email, username)); content.add(Box.createVerticalStrut(AppTheme.XS));
        addFull(content, pair(password, confirm));
        strength.setName("passwordStrength"); strength.setPreferredSize(new Dimension(AppTheme.FIELD_WIDTH, AppTheme.XS)); strength.setBorderPainted(false);
        addFull(content, strength); content.add(Box.createVerticalStrut(AppTheme.XS)); addFull(content, strengthText);
        return formPage(content, register, "Đã có tài khoản?", toLogin);
    }

    private JPanel formPage(JPanel fields, JButton submit, String caption, JButton switchForm) {
        fields.add(Box.createVerticalGlue());
        var scroll = Ui.scroll(fields);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setOpaque(false);
        scroll.setOpaque(false);
        var page = Style.panel(new BorderLayout(0, AppTheme.S));
        var actions = Style.panel(new BorderLayout(0, AppTheme.XS));
        var link = Style.panel(new FlowLayout(FlowLayout.CENTER, AppTheme.XS, 0));
        link.add(Style.authLabel(caption, AppTheme.CAPTION, "muted"));
        link.add(switchForm);
        actions.add(submit, BorderLayout.NORTH);
        actions.add(link, BorderLayout.SOUTH);
        page.add(scroll, BorderLayout.CENTER);
        page.add(actions, BorderLayout.SOUTH);
        return page;
    }
    private JPanel column() { JPanel panel = Style.panel(null); panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS)); return panel; }
    private JPanel pair(Component left, Component right) { JPanel row = Style.panel(new GridLayout(1, 2, AppTheme.M, 0)); row.add(left); row.add(right); return row; }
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
        registering = showRegister; formCards.open(showRegister ? "register" : "login");
        loginTab.putClientProperty("JButton.buttonType", showRegister ? "borderless" : "roundRect");
        registerTab.putClientProperty("JButton.buttonType", showRegister ? "roundRect" : "borderless");
        loginTab.setFont(loginTab.getFont().deriveFont(showRegister ? Font.PLAIN : Font.BOLD));
        registerTab.setFont(registerTab.getFont().deriveFont(showRegister ? Font.BOLD : Font.PLAIN));
        JRootPane root = SwingUtilities.getRootPane(this); if (root != null) root.setDefaultButton(showRegister ? register : login);
        SwingUtilities.invokeLater(() -> (showRegister ? registerFields.get("fullName") : loginFields.get("username")).input.requestFocusInWindow());
    }
    public void connection(boolean connected, boolean connecting) {
        online = connected;
        connection.setText(connecting ? "●  Đang kết nối…" : connected ? "●  Đã kết nối" : "●  Mất kết nối");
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
