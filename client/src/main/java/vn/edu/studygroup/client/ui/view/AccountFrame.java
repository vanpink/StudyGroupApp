package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.dto.UserDto;
import vn.edu.studygroup.client.ui.Style;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Temporary signed-in screen: greeting and logout, without other product features. */
public final class AccountFrame extends JFrame {
    public final JButton logout = Style.authButton("Đăng xuất", true);
    public final JButton retry = Style.authButton("Thử lại", false);
    public final JButton theme = Style.authButton("Sáng / Tối", false);
    public final JLabel status = Style.authLabel("●  Đã kết nối server", 12, "success");
    public final JLabel notice = Style.authLabel(" ", 12, "muted");
    public AccountFrame(UserDto user) {
        super("StudyGroup · Xin chào " + user.fullName());
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        JPanel panel = new JPanel(new BorderLayout(0, 36)); panel.setBorder(new EmptyBorder(35, 44, 35, 44));
        JPanel top = Style.panel(new BorderLayout()); top.add(Style.authLabel("StudyGroup", 22, "title"), BorderLayout.WEST); top.add(theme, BorderLayout.EAST);
        panel.add(top, BorderLayout.NORTH);
        JPanel center = Style.panel(null); center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        center.add(Style.authLabel("TÀI KHOẢN CỦA BẠN", 11, "muted")); center.add(Box.createVerticalStrut(18));
        center.add(Style.authLabel("Xin chào, " + user.fullName() + ".", 28, "title")); center.add(Box.createVerticalStrut(14));
        center.add(Style.authLabel("Bạn đã đăng nhập thành công.", 15, "text")); center.add(Box.createVerticalStrut(8));
        center.add(Style.authLabel(user.username() + "  ·  " + user.email(), 13, "muted")); center.add(Box.createVerticalStrut(32));
        logout.setAlignmentX(Component.LEFT_ALIGNMENT); logout.setName("logout"); center.add(logout); center.add(Box.createVerticalStrut(18)); center.add(notice);
        panel.add(center, BorderLayout.CENTER);
        JPanel footer = Style.panel(new BorderLayout()); footer.add(status, BorderLayout.CENTER); footer.add(retry, BorderLayout.EAST); retry.setVisible(false); panel.add(footer, BorderLayout.SOUTH);
        setContentPane(panel); setSize(760, 460); setMinimumSize(new Dimension(700, 430)); setLocationRelativeTo(null);
    }
    public void connection(boolean online, boolean connecting) {
        status.setText(connecting ? "●  Đang kết nối server…" : online ? "●  Đã kết nối server" : "●  Mất kết nối server");
        status.putClientProperty("studygroup.role", online ? "success" : connecting ? "muted" : "error");
        retry.setVisible(!online); retry.setEnabled(!connecting); Style.refresh(status);
    }
    public void busy(boolean value) { logout.setEnabled(!value); logout.setText(value ? "Đang xử lý…" : "Đăng xuất"); retry.setEnabled(!value); }
    public void notice(String message) { notice.setText(message); notice.setToolTipText(message); }
    public void refreshTheme() { Style.refresh(getContentPane()); repaint(); }
}
