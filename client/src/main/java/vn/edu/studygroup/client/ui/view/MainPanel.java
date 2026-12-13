package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.client.ui.Style;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import vn.edu.studygroup.common.ui.component.*;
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
    public final JButton create = Ui.button("Tạo nhóm",null,"primary");
    public final JButton join = Ui.button("Tham gia bằng mã",null,"secondary");
    public final JButton settings = Ui.button("Cài đặt nhóm",null,"secondary");
    public final JButton clearGroup = Ui.button("Bỏ chọn nhóm",null,"secondary");
    public final JButton send = Ui.button("Gửi",null,"primary");
    public final JButton logout = Ui.button("Đăng xuất",null,"secondary");
    public final JButton theme = Ui.button("Sáng / Tối",null,"secondary");
    public final JButton newMessages = Ui.button("Có tin mới ↓",null,"secondary");
    public final JLabel title = Ui.label("Không gian học tập",AppTheme.TITLE,"text");
    public final JLabel subtitle = Ui.label("Chọn nhóm hoặc tạo nhóm để bắt đầu",AppTheme.CAPTION,"muted");
    public final JLabel banner = Ui.label(" ",AppTheme.CAPTION,"muted");
    public final JLabel typing = Ui.label(" ",AppTheme.CAPTION,"muted");
    public final JLabel toast = Ui.label(" ",AppTheme.CAPTION,"success");
    public final JLabel historyStatus = Ui.label(" ",AppTheme.CAPTION,"muted");
    public final JLabel memberCaption = Ui.label("Thành viên",AppTheme.CAPTION,"muted");
    public final JTextArea composer = new JTextArea(3, 20);
    public final DefaultListModel<GroupDto> groupModel = new DefaultListModel<>();
    public final DefaultListModel<Conversation> conversationModel = new DefaultListModel<>();
    public final DefaultListModel<MemberDto> memberModel = new DefaultListModel<>();
    public final DefaultListModel<MessageRow> messageModel = new DefaultListModel<>();
    public final JList<GroupDto> groups = new WidthList<>(groupModel);
    public final JList<Conversation> conversations = new WidthList<>(conversationModel);
    public final JList<MemberDto> members = new WidthList<>(memberModel);
    public final JList<MessageRow> messages = new WidthList<>(messageModel);
    public final JScrollPane chatScroll = scroll(messages);
    private final Set<Long> online = new HashSet<>();
    private final Set<Long> activeGroups = new HashSet<>();
    private final Map<Long, Integer> directUnread = new HashMap<>();
    private final long currentUser;
    public final AppShell shell;

    public MainPanel(UserDto user) {
        super(new BorderLayout()); currentUser = user.id(); setName("mainPanel"); putClientProperty("studygroup.role", "surface");
        groups.setCellRenderer(new GroupRenderer()); groups.setFixedCellHeight(AppTheme.GROUP_ROW);
        conversations.setCellRenderer(new ConversationRenderer()); conversations.setFixedCellHeight(AppTheme.CONVERSATION_ROW);
        members.setCellRenderer(new MemberRenderer()); members.setFixedCellHeight(AppTheme.MEMBER_ROW);
        messages.setCellRenderer(new MessageRenderer());
        messages.addComponentListener(new java.awt.event.ComponentAdapter(){@Override public void componentResized(java.awt.event.ComponentEvent event){reflowMessages();}});
        for(JList<?> list:List.of(groups,conversations,members,messages))list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Ui.textInput(composer);shell = new AppShell(this, user); add(shell, BorderLayout.CENTER);
        groups.setName("groupList"); messages.setName("messageList"); composer.setName("messageInput"); send.setName("sendMessage");
        create.setName("createGroup"); join.setName("joinGroup"); logout.setName("logout");
        setConversationEnabled(false); refreshTheme();
    }
    public void setConversationEnabled(boolean value) { composer.setEnabled(value); send.setEnabled(value); }
    public void presence(Set<Long> ids) { online.clear(); online.addAll(ids); members.repaint(); conversations.repaint(); groups.repaint(); shell.memberSummary(); }
    public void activeGroups(Set<Long> ids) { activeGroups.clear(); activeGroups.addAll(ids); groups.repaint(); }
    public boolean online(long id) { return online.contains(id); }
    public void directUnread(Map<Long, Integer> counts) { directUnread.clear(); directUnread.putAll(counts); conversations.repaint(); shell.directUnread(counts.values().stream().anyMatch(value->value>0)); }
    public boolean atBottom() { JScrollBar bar = chatScroll.getVerticalScrollBar(); return bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - AppTheme.BOTTOM_TOLERANCE; }
    public void scrollBottom() {
        SwingUtilities.invokeLater(() -> { if (!messageModel.isEmpty()) messages.ensureIndexIsVisible(messageModel.size() - 1); newMessages.setVisible(false); });
    }
    public void reflowMessages(){messages.setCellRenderer(null);messages.setCellRenderer(new MessageRenderer());messages.revalidate();}
    public void refreshTheme() {
        SwingUtilities.updateComponentTreeUI(this); refreshInputs(this); shell.refreshTheme();
        messages.setBackground(AppTheme.color("background"));
        search.setBackground(AppTheme.color("soft")); search.setForeground(AppTheme.color("text"));
        groups.repaint(); members.repaint(); conversations.repaint(); messages.repaint();
    }
    private void refreshInputs(Container parent) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JScrollPane scroll) { scroll.setBorder(null); scroll.getViewport().setBackground(AppTheme.color("surface")); }
            if (child instanceof JList<?> list) list.setBackground(AppTheme.color("surface"));
            if (child instanceof JTextArea text) { text.setBackground(AppTheme.color("surface")); text.setForeground(AppTheme.color("text")); text.setCaretColor(AppTheme.color("primary")); }
            if (child instanceof Container nested) refreshInputs(nested);
        }
    }
    public static JPanel surface(LayoutManager layout, int padding) {
        JPanel panel = new JPanel(layout); panel.putClientProperty("studygroup.role", "surface"); panel.setBorder(new EmptyBorder(padding, padding, padding, padding)); return panel;
    }
    private static JScrollPane scroll(Component component) {
        JScrollPane scroll = new JScrollPane(component); scroll.setBorder(null); scroll.getVerticalScrollBar().setUnitIncrement(AppTheme.LIST_SCROLL_STEP); return scroll;
    }
    public GroupForm groupForm(Component owner, GroupDto group) {
        return GroupDialogs.group(owner, group);
    }
    private JLabel label(String text, int size, String role) { return Ui.label(text, Math.max(AppTheme.CAPTION, size), role.equals("link") ? "primary" : role); }
    private JPanel row(boolean selected) {
        JPanel row = new JPanel(new BorderLayout(AppTheme.S,AppTheme.FOCUS_WIDTH)); row.setBorder(new EmptyBorder(AppTheme.S,AppTheme.XS,AppTheme.S,AppTheme.XS));
        row.setBackground(selected ? AppTheme.color("soft") : AppTheme.color("surface")); return row;
    }
    private JLabel avatar(String name) {
        return Ui.avatar(name, true);
    }
    private final class GroupRenderer implements ListCellRenderer<GroupDto> {
        @Override public Component getListCellRendererComponent(JList<? extends GroupDto> list, GroupDto value, int index, boolean selected, boolean focus) {
            JPanel row = row(selected); row.add(avatar(value.name()), BorderLayout.WEST);
            JPanel content = Ui.panel(new GridLayout(2, 1, 0,AppTheme.FOCUS_WIDTH)); content.add(label(value.name(),AppTheme.SMALL,"text"));
            content.add(label(value.memberCount() + " thành viên" + (value.archived() ? " · Lưu trữ" : ""),AppTheme.CAPTION,"muted")); row.add(content, BorderLayout.CENTER);
            if (value.unreadCount() > 0) row.add(Ui.badge(value.unreadCount()), BorderLayout.EAST); return row;
        }
    }
    private final class ConversationRenderer implements ListCellRenderer<Conversation> {
        @Override public Component getListCellRendererComponent(JList<? extends Conversation> list, Conversation value, int index, boolean selected, boolean focus) {
            JPanel row = row(selected); row.add(avatar(value.fullName()), BorderLayout.WEST);
            JPanel info = Ui.panel(new GridLayout(2, 1, 0,AppTheme.FOCUS_WIDTH)); info.add(label(value.fullName(),AppTheme.SMALL,"text")); info.add(label(online.contains(value.userId()) ? "Trực tuyến" : "Ngoại tuyến",AppTheme.CAPTION,"muted")); row.add(info);
            int unread = directUnread.getOrDefault(value.userId(), 0); if (unread > 0) row.add(Ui.badge(unread), BorderLayout.EAST); return row;
        }
    }
    private final class MemberRenderer implements ListCellRenderer<MemberDto> {
        @Override public Component getListCellRendererComponent(JList<? extends MemberDto> list, MemberDto value, int index, boolean selected, boolean focus) {
            JPanel row = row(selected); row.add(Ui.dot(online.contains(value.userId())), BorderLayout.WEST);
            row.add(label(value.fullName(),AppTheme.CAPTION,"text"));if("OWNER".equals(value.role()))row.add(Ui.chip("Chủ"),BorderLayout.EAST);return row;
        }
    }
    private final class MessageRenderer implements ListCellRenderer<MessageRow> {
        @Override public Component getListCellRendererComponent(JList<? extends MessageRow> list, MessageRow row, int index, boolean selected, boolean focus) {
            ChatMessageDto message = row.message(); boolean mine = message.senderId() == currentUser;
            LocalDate day = date(message.createdAt()); ChatMessageDto prior = index > 0 ? list.getModel().getElementAt(index - 1).message() : null;
            boolean dayBreak = prior == null || !day.equals(date(prior.createdAt()));
            boolean grouped = !dayBreak && prior.senderId() == message.senderId() && message.createdAt() - prior.createdAt() < 300000;
            JPanel outer = new JPanel(new BorderLayout(0,AppTheme.S)); outer.setBackground(AppTheme.color("background")); outer.setBorder(new EmptyBorder(grouped ? AppTheme.XS : AppTheme.S,AppTheme.XS,AppTheme.FOCUS_WIDTH,AppTheme.XS));
            if (dayBreak) { JLabel separator = label(day.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),AppTheme.CAPTION,"muted"); separator.setHorizontalAlignment(SwingConstants.CENTER); separator.setBorder(new EmptyBorder(AppTheme.S, 0,AppTheme.M, 0)); outer.add(separator, BorderLayout.NORTH); }
            JPanel alignment = Ui.panel(new BorderLayout()); JPanel bubble = Ui.card(new BorderLayout(0,AppTheme.S),mine?"mine":"other",AppTheme.L);
            bubble.setBackground(mine ? AppTheme.color("primary") : AppTheme.color("surface")); bubble.setBorder(new EmptyBorder(AppTheme.S,AppTheme.L,AppTheme.S,AppTheme.L));
            if (!grouped && !mine) { JLabel sender = label(message.senderName(),AppTheme.CAPTION,"link"); bubble.add(sender, BorderLayout.NORTH); }
            JTextArea text = new JTextArea(message.deletedAt() != null ? "Tin nhắn đã bị xóa" : message.content()); text.setEditable(false); text.setOpaque(false); text.setLineWrap(true); text.setWrapStyleWord(true);
            text.setFont(AppTheme.font(AppTheme.BODY)); text.setForeground(mine ? AppTheme.color("onPrimary") : AppTheme.color("text"));
            if (message.deletedAt() != null) text.setFont(text.getFont().deriveFont(Font.ITALIC));
            int natural=java.util.Arrays.stream(text.getText().split("\n",-1)).mapToInt(line->text.getFontMetrics(text.getFont()).stringWidth(line)).max().orElse(AppTheme.MESSAGE_MIN_WIDTH)+AppTheme.M;
            int width = Math.max(AppTheme.MESSAGE_MIN_WIDTH, Math.min(Math.min(AppTheme.MESSAGE_MAX_WIDTH,natural), Math.max(AppTheme.MESSAGE_LIST_MIN_WIDTH, list.getWidth()) - AppTheme.MESSAGE_GUTTER)); text.setSize(width, Short.MAX_VALUE);
            Dimension preferred = text.getPreferredSize(); text.setPreferredSize(new Dimension(width, Math.max(AppTheme.TEXT_LINE_HEIGHT, preferred.height))); bubble.add(text, BorderLayout.CENTER);
            String state = row.delivery() == Delivery.PENDING ? " · Đang gửi…" : row.delivery() == Delivery.ERROR ? " · Lỗi — bấm để gửi lại" : mine ? " · Đã gửi" : "";
            String time = Instant.ofEpochMilli(message.createdAt()).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"));
            JLabel meta = label(time + (message.editedAt() == null ? "" : " · Đã sửa") + state,AppTheme.CAPTION,"muted"); if (mine) meta.setForeground(AppTheme.color("onPrimary"));
            if (row.delivery() == Delivery.ERROR) meta.setForeground(AppTheme.color("onPrimary")); bubble.add(meta, BorderLayout.SOUTH);
            alignment.add(bubble, mine ? BorderLayout.EAST : BorderLayout.WEST); outer.add(alignment, BorderLayout.CENTER); return outer;
        }
        private LocalDate date(long timestamp) { return Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate(); }
    }
    private static final class WidthList<T> extends JList<T> {
        WidthList(ListModel<T> model){super(model);setToolTipText("");}
        @Override public boolean getScrollableTracksViewportWidth(){return true;}
        @Override public JToolTip createToolTip(){JToolTip tip=super.createToolTip();tip.putClientProperty("html.disable",true);return tip;}
        @Override public String getToolTipText(java.awt.event.MouseEvent e){int i=locationToIndex(e.getPoint());if(i<0||!getCellBounds(i,i).contains(e.getPoint()))return null;Object item=getModel().getElementAt(i);return item instanceof GroupDto g?g.name():item instanceof MemberDto m?m.fullName():item instanceof Conversation c?c.fullName():null;}
    }
}
