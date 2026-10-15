package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.client.ui.Style;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.StudyResponses.Conversation;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/** Three-column workspace. Models, renderers and dialogs only; no network or filesystem access. */
public final class MainPanel extends JPanel {
    public enum Delivery { PENDING, SENT, ERROR }
    public record MessageRow(ChatMessageDto message, Delivery delivery, String failure) { }
    public record GroupForm(String name, String description, String courseCode) { }
    public final JTextField search = new JTextField();
    public final JButton create = Style.authButton("+  Tạo nhóm", true);
    public final JButton join = Style.authButton("Tham gia bằng mã", false);
    public final JButton settings = Style.authButton("Cài đặt nhóm", false);
    public final JButton send = Style.authButton("Gửi", true);
    public final JButton logout = Style.authButton("Đăng xuất", false);
    public final JButton theme = Style.authButton("Sáng / Tối", false);
    public final JButton newMessages = Style.authButton("Có tin mới ↓", false);
    public final JLabel title = Style.authLabel("Không gian học tập", 22, "title");
    public final JLabel subtitle = Style.authLabel("Chọn nhóm hoặc tạo nhóm để bắt đầu", 12, "muted");
    public final JLabel banner = Style.authLabel(" ", 12, "muted");
    public final JLabel typing = Style.authLabel(" ", 12, "muted");
    public final JLabel toast = Style.authLabel(" ", 12, "success");
    public final JLabel historyStatus = Style.authLabel(" ", 11, "muted");
    public final JLabel memberCaption = Style.authLabel("THÀNH VIÊN", 11, "muted");
    public final JTextArea composer = new JTextArea(3, 20);
    public final DefaultListModel<GroupDto> groupModel = new DefaultListModel<>();
    public final DefaultListModel<Conversation> conversationModel = new DefaultListModel<>();
    public final DefaultListModel<MemberDto> memberModel = new DefaultListModel<>();
    public final DefaultListModel<MessageRow> messageModel = new DefaultListModel<>();
    public final JList<GroupDto> groups = new JList<>(groupModel);
    public final JList<Conversation> conversations = new JList<>(conversationModel);
    public final JList<MemberDto> members = new JList<>(memberModel);
    public final JList<MessageRow> messages = new JList<>(messageModel);
    public final JScrollPane chatScroll = scroll(messages);
    private final Set<Long> online = new HashSet<>();
    private final Set<Long> activeGroups = new HashSet<>();
    private final Map<Long, Integer> directUnread = new HashMap<>();
    private final long currentUser;

    public MainPanel(UserDto user) {
        super(new BorderLayout()); currentUser = user.id(); setName("mainPanel"); putClientProperty("studygroup.role", "surface");
        JPanel top = surface(new BorderLayout(18, 0), 16);
        JPanel mark = Style.panel(new GridLayout(2, 1, 0, 1));
        mark.add(Style.authLabel("StudyGroup", 23, "title"));
        mark.add(Style.authLabel("Cùng học. Cùng tiến bộ.", 11, "muted")); top.add(mark, BorderLayout.WEST);
        JPanel account = Style.panel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        account.add(Style.authLabel(user.fullName(), 13, "text")); account.add(theme); account.add(logout); top.add(account, BorderLayout.EAST);
        JPanel heading = Style.panel(new BorderLayout()); heading.add(top, BorderLayout.NORTH);
        banner.setBorder(new EmptyBorder(6, 24, 6, 24)); heading.add(banner, BorderLayout.SOUTH); add(heading, BorderLayout.NORTH);
        JPanel left = surface(new BorderLayout(0, 16), 18); left.setPreferredSize(new Dimension(265, 500));
        JPanel navigation = Style.panel(new BorderLayout(0, 14)); navigation.add(Style.authLabel("NHÓM CỦA BẠN", 11, "muted"), BorderLayout.NORTH);
        search.putClientProperty("JTextField.placeholderText", "Tìm nhóm học…"); search.setPreferredSize(new Dimension(210, 38));
        navigation.add(search, BorderLayout.SOUTH); left.add(navigation, BorderLayout.NORTH);
        groups.setCellRenderer(new GroupRenderer()); groups.setFixedCellHeight(68); groups.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        conversations.setCellRenderer(new ConversationRenderer()); conversations.setFixedCellHeight(61); conversations.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel lists = Style.panel(new GridLayout(2, 1, 0, 20)); lists.add(scroll(groups));
        JPanel direct = Style.panel(new BorderLayout(0, 10)); direct.add(Style.authLabel("TIN NHẮN RIÊNG", 11, "muted"), BorderLayout.NORTH);
        direct.add(scroll(conversations), BorderLayout.CENTER); lists.add(direct); left.add(lists, BorderLayout.CENTER);
        JPanel actions = Style.panel(new GridLayout(2, 1, 0, 5)); actions.add(create); actions.add(join); left.add(actions, BorderLayout.SOUTH);
        JPanel middle = new JPanel(new BorderLayout(0, 10)); middle.putClientProperty("studygroup.role", "background");
        middle.setBorder(new EmptyBorder(18, 22, 16, 22));
        JPanel chatHeader = Style.panel(new BorderLayout(12, 0)); JPanel names = Style.panel(new GridLayout(2, 1, 0, 3));
        names.add(title); names.add(subtitle); chatHeader.add(names, BorderLayout.CENTER); chatHeader.add(settings, BorderLayout.EAST);
        JPanel above = Style.panel(new BorderLayout(0, 8)); above.add(chatHeader, BorderLayout.NORTH); above.add(historyStatus, BorderLayout.SOUTH); middle.add(above, BorderLayout.NORTH);
        messages.setCellRenderer(new MessageRenderer()); messages.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        messages.setBackground(ThemeManager.palette().background()); chatScroll.setOpaque(false); chatScroll.getViewport().setOpaque(false);
        middle.add(chatScroll, BorderLayout.CENTER);
        JPanel bottom = Style.panel(new BorderLayout(0, 7));
        JPanel hints = Style.panel(new BorderLayout()); hints.add(typing, BorderLayout.CENTER); newMessages.setVisible(false); hints.add(newMessages, BorderLayout.EAST); bottom.add(hints, BorderLayout.NORTH);
        JPanel compose = surface(new BorderLayout(12, 0), 10); composer.setLineWrap(true); composer.setWrapStyleWord(true);
        composer.putClientProperty("JTextField.placeholderText", "Viết tin nhắn…"); composer.setBorder(new EmptyBorder(4, 6, 4, 6));
        compose.add(scroll(composer), BorderLayout.CENTER); send.setPreferredSize(new Dimension(90, 44)); compose.add(send, BorderLayout.EAST);
        bottom.add(compose, BorderLayout.CENTER); bottom.add(Style.authLabel("Enter để gửi · Shift + Enter xuống dòng", 10, "muted"), BorderLayout.SOUTH);
        middle.add(bottom, BorderLayout.SOUTH);
        JPanel right = surface(new BorderLayout(0, 16), 18); right.setPreferredSize(new Dimension(230, 500));
        right.add(memberCaption, BorderLayout.NORTH); members.setCellRenderer(new MemberRenderer()); members.setFixedCellHeight(59);
        right.add(scroll(members), BorderLayout.CENTER);
        JPanel body = new JPanel(new BorderLayout(1, 0)); body.setBackground(ThemeManager.palette().line()); body.add(left, BorderLayout.WEST); body.add(middle, BorderLayout.CENTER); body.add(right, BorderLayout.EAST);
        add(body, BorderLayout.CENTER); toast.setBorder(new EmptyBorder(9, 22, 9, 22)); add(toast, BorderLayout.SOUTH);
        groups.setName("groupList"); messages.setName("messageList"); composer.setName("messageInput"); send.setName("sendMessage");
        settings.setPreferredSize(new Dimension(160, 34));
        create.setName("createGroup"); join.setName("joinGroup"); logout.setName("logout");
        setConversationEnabled(false); refreshTheme();
    }
    public void setConversationEnabled(boolean value) { composer.setEnabled(value); send.setEnabled(value); settings.setEnabled(value); }
    public void presence(Set<Long> ids) { online.clear(); online.addAll(ids); members.repaint(); conversations.repaint(); groups.repaint(); }
    public void activeGroups(Set<Long> ids) { activeGroups.clear(); activeGroups.addAll(ids); groups.repaint(); }
    public boolean online(long id) { return online.contains(id); }
    public void directUnread(Map<Long, Integer> counts) { directUnread.clear(); directUnread.putAll(counts); conversations.repaint(); }
    public boolean atBottom() { JScrollBar bar = chatScroll.getVerticalScrollBar(); return bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - 35; }
    public void scrollBottom() {
        SwingUtilities.invokeLater(() -> { if (!messageModel.isEmpty()) messages.ensureIndexIsVisible(messageModel.size() - 1); newMessages.setVisible(false); });
    }
    public void refreshTheme() {
        SwingUtilities.updateComponentTreeUI(this); Style.refresh(this); refreshInputs(this);
        messages.setBackground(ThemeManager.palette().background());
        search.setBackground(ThemeManager.palette().field()); search.setForeground(ThemeManager.palette().text());
        groups.repaint(); members.repaint(); conversations.repaint(); messages.repaint();
    }
    private void refreshInputs(Container parent) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JScrollPane scroll) { scroll.setBorder(null); scroll.getViewport().setBackground(ThemeManager.palette().surface()); }
            if (child instanceof JList<?> list) list.setBackground(ThemeManager.palette().surface());
            if (child instanceof JTextArea text) { text.setBackground(ThemeManager.palette().surface()); text.setForeground(ThemeManager.palette().text()); text.setCaretColor(ThemeManager.palette().accent()); }
            if (child instanceof Container nested) refreshInputs(nested);
        }
    }
    public static JPanel surface(LayoutManager layout, int padding) {
        JPanel panel = new JPanel(layout); panel.putClientProperty("studygroup.role", "surface"); panel.setBorder(new EmptyBorder(padding, padding, padding, padding)); return panel;
    }
    private static JScrollPane scroll(Component component) {
        JScrollPane scroll = new JScrollPane(component); scroll.setBorder(null); scroll.getVerticalScrollBar().setUnitIncrement(20); return scroll;
    }
    public GroupForm groupForm(Component owner, GroupDto group) {
        JTextField name = new JTextField(group == null ? "" : group.name(), 25);
        JTextField code = new JTextField(group == null || group.courseCode() == null ? "" : group.courseCode());
        JTextArea description = new JTextArea(group == null ? "" : group.description(), 4, 25); description.setLineWrap(true); description.setWrapStyleWord(true);
        JPanel form = new JPanel(new GridBagLayout()); GridBagConstraints g = new GridBagConstraints(); g.gridx = 0; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL; g.insets = new Insets(5, 0, 5, 0);
        for (Component part : List.of(Style.authLabel("Tên nhóm (3–50 ký tự)", 12, "text"), name,
                Style.authLabel("Mã học phần (không bắt buộc)", 12, "text"), code,
                Style.authLabel("Mô tả (tối đa 300 ký tự)", 12, "text"), new JScrollPane(description))) { g.gridy++; form.add(part, g); }
        while (JOptionPane.showConfirmDialog(owner, form, group == null ? "Tạo nhóm học" : "Chỉnh sửa nhóm", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            String text = name.getText().strip();
            if (text.length() >= 3 && text.length() <= 50 && description.getText().strip().length() <= 300 && code.getText().strip().length() <= 40)
                return new GroupForm(text, description.getText().strip(), code.getText().strip().isEmpty() ? null : code.getText().strip());
            JOptionPane.showMessageDialog(owner, "Kiểm tra tên nhóm, mô tả và mã học phần (tối đa 40 ký tự).", "Thông tin chưa hợp lệ", JOptionPane.WARNING_MESSAGE);
        }
        return null;
    }
    private JLabel label(String text, int size, String role) { return Style.authLabel(text, size, role); }
    private JPanel row(boolean selected) {
        JPanel row = new JPanel(new BorderLayout(10, 2)); row.setBorder(new EmptyBorder(9, 8, 9, 8));
        row.setBackground(selected ? ThemeManager.palette().field() : ThemeManager.palette().surface()); return row;
    }
    private JLabel avatar(String name) {
        JLabel icon = label(name.isBlank() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT), 18, "link");
        icon.setHorizontalAlignment(SwingConstants.CENTER); icon.setPreferredSize(new Dimension(34, 34)); return icon;
    }
    private final class GroupRenderer implements ListCellRenderer<GroupDto> {
        @Override public Component getListCellRendererComponent(JList<? extends GroupDto> list, GroupDto value, int index, boolean selected, boolean focus) {
            JPanel row = row(selected); row.add(avatar(value.name()), BorderLayout.WEST);
            JPanel content = Style.panel(new GridLayout(2, 1, 0, 2)); content.add(label(value.name(), 13, "text"));
            content.add(label(value.memberCount() + " thành viên" + (value.archived() ? " · Lưu trữ" : ""), 10, "muted")); row.add(content, BorderLayout.CENTER);
            if (value.unreadCount() > 0) row.add(label(value.unreadCount() > 99 ? "99+" : Long.toString(value.unreadCount()), 12, "link"), BorderLayout.EAST); return row;
        }
    }
    private final class ConversationRenderer implements ListCellRenderer<Conversation> {
        @Override public Component getListCellRendererComponent(JList<? extends Conversation> list, Conversation value, int index, boolean selected, boolean focus) {
            JPanel row = row(selected); row.add(avatar(value.fullName()), BorderLayout.WEST);
            JPanel info = Style.panel(new GridLayout(2, 1, 0, 2)); info.add(label(value.fullName(), 13, "text")); info.add(label(online.contains(value.userId()) ? "● Đang online" : "○ Offline", 10, "muted")); row.add(info);
            int unread = directUnread.getOrDefault(value.userId(), 0); if (unread > 0) row.add(label(unread > 99 ? "99+" : Integer.toString(unread), 12, "link"), BorderLayout.EAST); return row;
        }
    }
    private final class MemberRenderer implements ListCellRenderer<MemberDto> {
        @Override public Component getListCellRendererComponent(JList<? extends MemberDto> list, MemberDto value, int index, boolean selected, boolean focus) {
            JPanel row = row(selected); JLabel dot = label(online.contains(value.userId()) ? "●" : "○", 13, online.contains(value.userId()) ? "success" : "muted"); row.add(dot, BorderLayout.WEST);
            JPanel info = Style.panel(new GridLayout(2, 1, 0, 2)); info.add(label(value.fullName(), 13, "text")); info.add(label(value.role().equals("OWNER") ? "CHỦ NHÓM" : "@" + value.username(), 10, "muted")); row.add(info); return row;
        }
    }
    private final class MessageRenderer implements ListCellRenderer<MessageRow> {
        @Override public Component getListCellRendererComponent(JList<? extends MessageRow> list, MessageRow row, int index, boolean selected, boolean focus) {
            ChatMessageDto message = row.message(); boolean mine = message.senderId() == currentUser;
            LocalDate day = date(message.createdAt()); ChatMessageDto prior = index > 0 ? list.getModel().getElementAt(index - 1).message() : null;
            boolean dayBreak = prior == null || !day.equals(date(prior.createdAt()));
            boolean grouped = !dayBreak && prior.senderId() == message.senderId() && message.createdAt() - prior.createdAt() < 300000;
            JPanel outer = new JPanel(new BorderLayout(0, 6)); outer.setBackground(ThemeManager.palette().background()); outer.setBorder(new EmptyBorder(grouped ? 1 : 10, 3, 2, 3));
            if (dayBreak) { JLabel separator = label(day.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), 10, "muted"); separator.setHorizontalAlignment(SwingConstants.CENTER); separator.setBorder(new EmptyBorder(5, 0, 12, 0)); outer.add(separator, BorderLayout.NORTH); }
            JPanel alignment = Style.panel(new BorderLayout()); JPanel bubble = new JPanel(new BorderLayout(0, 5));
            bubble.setBackground(mine ? ThemeManager.palette().accent() : ThemeManager.palette().surface()); bubble.setBorder(new EmptyBorder(10, 13, 8, 13));
            if (!grouped && !mine) { JLabel sender = label(message.senderName(), 11, "link"); bubble.add(sender, BorderLayout.NORTH); }
            JTextArea text = new JTextArea(message.deletedAt() != null ? "Tin nhắn đã bị xóa" : message.content()); text.setEditable(false); text.setOpaque(false); text.setLineWrap(true); text.setWrapStyleWord(true);
            text.setFont(new Font("Segoe UI", Font.PLAIN, 14)); text.setForeground(mine ? Color.WHITE : ThemeManager.palette().text());
            if (message.deletedAt() != null) text.setFont(text.getFont().deriveFont(Font.ITALIC));
            int width = Math.max(130, Math.min(440, Math.max(200, list.getWidth()) - 90)); text.setSize(width, Short.MAX_VALUE);
            Dimension preferred = text.getPreferredSize(); text.setPreferredSize(new Dimension(width, Math.max(20, preferred.height))); bubble.add(text, BorderLayout.CENTER);
            String state = row.delivery() == Delivery.PENDING ? " · Đang gửi…" : row.delivery() == Delivery.ERROR ? " · Lỗi — bấm để gửi lại" : mine ? " · Đã gửi" : "";
            String time = Instant.ofEpochMilli(message.createdAt()).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"));
            JLabel meta = label(time + (message.editedAt() == null ? "" : " · Đã sửa") + state, 10, "muted"); if (mine) meta.setForeground(new Color(230, 247, 244));
            if (row.delivery() == Delivery.ERROR) meta.setForeground(new Color(255, 211, 179)); bubble.add(meta, BorderLayout.SOUTH);
            alignment.add(bubble, mine ? BorderLayout.EAST : BorderLayout.WEST); outer.add(alignment, BorderLayout.CENTER); return outer;
        }
        private LocalDate date(long timestamp) { return Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate(); }
    }
}
