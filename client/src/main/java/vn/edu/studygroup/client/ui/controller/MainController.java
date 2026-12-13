package vn.edu.studygroup.client.ui.controller;

import vn.edu.studygroup.client.service.*;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.*;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.StudyRequests.*;
import vn.edu.studygroup.common.dto.StudyResponses.*;
import vn.edu.studygroup.common.protocol.message.MessageType;
import javax.swing.*;
import java.awt.event.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static vn.edu.studygroup.client.ui.view.MainPanel.Delivery.*;

/** Owns the workspace state on the EDT; every request executes on the supplied worker. */
public final class MainController {
    private enum ContextMode { NONE, GROUP, DIRECT }
    private final UserDto user;
    private final CollaborationService service;
    private final ExecutorService worker;
    private final Consumer<Exception> disconnected;
    private final MainFrame frame;
    private final MainPanel view;
    private final NotificationsController notifications;
    private final Set<Long> online = new HashSet<>();
    private final Map<Long, TypingEvent> typing = new HashMap<>();
    private final Map<String, MainPanel.MessageRow> outbox = new LinkedHashMap<>();
    private final Map<Long, Integer> directUnread = new HashMap<>();
    private final javax.swing.Timer refreshTimer;
    private final javax.swing.Timer typingTimer;
    private List<GroupDto> groups = List.of();
    private Long groupId, recipientId;
    private ContextMode contextMode = ContextMode.NONE;
    private GroupDto group;
    private long epoch, lastTyping, lastTyped, markedRead;
    private boolean suppressSelection, connected = true, disposed, loading, hasMore, typingSent;

    public MainController(UserDto user, CollaborationService service, ExecutorService worker,
                          Runnable logout, Runnable shutdown, Consumer<Exception> disconnected) {
        this(user, service, worker, logout, shutdown, disconnected, true);
    }
    /** Windowless mode exercises the same Swing models/listeners in automated tests. */
    public MainController(UserDto user, CollaborationService service, ExecutorService worker,
                          Runnable logout, Runnable shutdown, Consumer<Exception> disconnected, boolean windows) {
        requireEdt(); this.user = user; this.service = service; this.worker = worker; this.disconnected = disconnected;
        frame = windows ? new MainFrame(user) : null;
        view = frame == null ? new MainPanel(user) : frame.view();
        var resources=service.resources();
        view.shell.bind(new vn.edu.studygroup.client.ui.workspace.WorkspaceContext(user.id(),resources,service,disconnected));
        notifications=new NotificationsController(resources,view.shell,disconnected);
        refreshTimer = new javax.swing.Timer(150, event -> refresh()); refreshTimer.setRepeats(false);
        typingTimer = new javax.swing.Timer(500, event -> expireTyping()); typingTimer.start();
        view.logout.addActionListener(event -> logout.run());
        view.theme.addActionListener(event -> { boolean dark=!ThemeManager.isDark();ThemeManager.install(dark);view.refreshTheme();worker.execute(()->{try{vn.edu.studygroup.common.ui.theme.ThemePreference.save("client",dark);}catch(IOException failure){SwingUtilities.invokeLater(()->{if(!disposed)notice("Không lưu được lựa chọn giao diện.");});}}); });
        if(windows)worker.execute(()->{try{boolean dark=vn.edu.studygroup.common.ui.theme.ThemePreference.load("client",ThemeManager.isDark());SwingUtilities.invokeLater(()->{if(!disposed&&dark!=ThemeManager.isDark()){ThemeManager.install(dark);view.refreshTheme();}});}catch(IOException failure){SwingUtilities.invokeLater(()->{if(!disposed)notice("Không đọc được lựa chọn giao diện đã lưu.");});}});
        view.create.addActionListener(event -> { var form = view.groupForm(view, null); if (form != null) createGroup(form); });
        view.join.addActionListener(event -> { String code = GroupDialogs.join(view); if (code != null) joinGroup(code); });
        view.settings.addActionListener(event -> settings());
        view.clearGroup.addActionListener(event -> clearConversation());
        view.search.getDocument().addDocumentListener(AuthController.changes(this::renderGroups));
        view.groups.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !suppressSelection && view.groups.getSelectedValue() != null)
                selectGroup(view.groups.getSelectedValue().id());
        });
        view.conversations.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !suppressSelection && view.conversations.getSelectedValue() != null) {
                Conversation peer = view.conversations.getSelectedValue(); selectDirect(peer.userId(), peer.fullName());
            }
        });
        view.members.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent event){memberPopup(event);}
            @Override public void mouseReleased(MouseEvent event){memberPopup(event);}
            @Override public void mouseClicked(MouseEvent event) {
                MemberDto member = view.members.getSelectedValue();
                if (event.getClickCount() == 2 && member != null && member.userId() != user.id()) selectDirect(member.userId(), member.fullName());
            }
        });
        view.send.addActionListener(event -> send());
        view.composer.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "send");
        view.composer.getActionMap().put("send", new AbstractAction() { public void actionPerformed(ActionEvent event) { send(); } });
        view.composer.getInputMap().put(KeyStroke.getKeyStroke("shift ENTER"), "insert-break");
        view.composer.getDocument().addDocumentListener(AuthController.changes(this::typed));
        view.newMessages.addActionListener(event -> { view.scrollBottom(); markRead(); });
        view.chatScroll.getVerticalScrollBar().addAdjustmentListener(event -> {
            if (disposed || loading || event.getValueIsAdjusting()) return;
            if (view.atBottom()) { view.newMessages.setVisible(false); markRead(); }
            if (event.getValue() == 0 && view.messageModel.size() > 0 && hasMore) loadOlder();
        });
        view.messages.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) {
                int index = view.messages.locationToIndex(event.getPoint());
                if (index < 0 || !view.messages.getCellBounds(index, index).contains(event.getPoint())) return;
                var row = view.messageModel.get(index);
                if (SwingUtilities.isLeftMouseButton(event) && row.delivery() == ERROR) retry(row.message().clientMsgId());
            }
            @Override public void mousePressed(MouseEvent event) { popup(event); }
            @Override public void mouseReleased(MouseEvent event) { popup(event); }
        });
        if (frame != null) frame.addWindowListener(new WindowAdapter() { @Override public void windowClosing(WindowEvent event) { shutdown.run(); } });
    }
    public MainPanel view() { return view; }
    public void show() { requireEdt(); if (frame != null) frame.setVisible(true); refresh(); snapshot(); notifications.refresh(); }
    public void resourceEvent(){requireEdt();notifications.refresh();}
    public NotificationsController notifications(){return notifications;}
    public void notice(String text) { view.toast.setText(text == null ? " " : text); }
    public void offline() {
        view.shell.connectionChanged(false);notifications.connection(false);
        requireEdt(); connected = false; epoch++; loading = false; typing.clear(); online.clear();
        view.presence(online); view.typing.setText(" "); view.banner.setText("Mất kết nối · Đang tự kết nối lại…"); controls();
        for (var entry : new ArrayList<>(outbox.entrySet())) if (entry.getValue().delivery() == PENDING) {
            var row = new MainPanel.MessageRow(entry.getValue().message(), ERROR, "Mất kết nối"); outbox.put(entry.getKey(), row); putRow(row);
        }
    }
    public void reconnected() {
        view.shell.connectionChanged(true);notifications.connection(true);
        requireEdt(); connected = true; view.banner.setText("Đã kết nối lại · Đang đồng bộ tin nhắn");
        refresh(); snapshot(); if (contextMode==ContextMode.GROUP&&groupId!=null) selectGroup(groupId); else if(contextMode==ContextMode.DIRECT&&recipientId!=null) selectDirect(recipientId,view.title.getText());
        controls();
    }
    public void dispose() {
        requireEdt(); disposed = true; epoch++; refreshTimer.stop(); typingTimer.stop(); outbox.clear();
        notifications.close();view.shell.close(); if (frame != null) frame.dispose();
    }
    public CompletableFuture<GroupDto> createGroup(MainPanel.GroupForm form) {
        notice("Đang tạo nhóm…");
        return run(() -> service.call(MessageType.GROUP_CREATE, new GroupCreate(form.name(), form.description(), form.courseCode()), GroupDto.class),
                value -> { notice("Đã tạo nhóm. Mã mời: " + value.inviteCode()); refresh(); selectGroup(value.id()); });
    }
    public CompletableFuture<GroupDto> joinGroup(String code) {
        notice("Đang tham gia nhóm…");
        return run(() -> service.call(MessageType.GROUP_JOIN, new GroupJoin(code.strip().toUpperCase(Locale.ROOT)), GroupDto.class),
                value -> { notice("Đã tham gia " + value.name()); refresh(); selectGroup(value.id()); });
    }
    private void refresh() {
        if (!connected || disposed) return;
        Long requestedGroup = groupId;
        run(() -> service.call(MessageType.GROUP_LIST, null, GroupList.class), result -> {
            groups = result.groups(); renderGroups();
            if (groupId != null && Objects.equals(groupId, requestedGroup) && groups.stream().noneMatch(item -> item.id() == groupId)) clearConversation();
        });
        run(() -> service.call(MessageType.CHAT_CONVERSATIONS, null, Conversations.class), result -> {
            suppressSelection = true; view.conversationModel.clear(); result.conversations().forEach(view.conversationModel::addElement); suppressSelection = false;
        });
    }
    private void renderGroups() {
        suppressSelection = true; view.groupModel.clear(); String query = view.search.getText().strip().toLowerCase(Locale.ROOT);
        for (GroupDto item : groups) if (item.name().toLowerCase(Locale.ROOT).contains(query)) {
            view.groupModel.addElement(item); if (Objects.equals(groupId, item.id())) view.groups.setSelectedValue(item, true);
        }
        suppressSelection = false;
        view.shell.searchMembers(query,member->selectDirect(member.userId(),member.fullName()));
    }
    public void selectGroup(long id) {
        requireEdt(); beginConversation(id, null);
        view.title.setText(groups.stream().filter(item -> item.id() == id).map(GroupDto::name).findFirst().orElse("Đang mở nhóm…"));
        view.subtitle.setText("Đang tải thông tin nhóm…");view.memberCaption.setText("Thành viên");
        long version = epoch;
        run(() -> service.call(MessageType.GROUP_DETAIL, new GroupId(id), GroupDetail.class), detail -> {
            if (epoch != version) return;
            group = detail.group(); view.title.setText(group.name()); view.subtitle.setText(group.description().isBlank() ? "Mã mời: " + group.inviteCode() : group.description());
            view.memberModel.clear(); detail.members().forEach(view.memberModel::addElement);
            view.shell.memberSummary(); controls(); loadHistory(null);
        }).exceptionally(failure -> { historyFailed(version); return null; });
    }
    public void selectDirect(long id, String name) {
        requireEdt(); if (id == user.id()) return; beginConversation(null, id);
        view.title.setText(name); view.subtitle.setText("Tin nhắn riêng · Cần cùng tham gia một nhóm");
        view.memberCaption.setText("Tin nhắn riêng"); directUnread.remove(id); view.directUnread(directUnread); controls(); loadHistory(null);
    }
    private void beginConversation(Long targetGroup, Long peer) {
        if(targetGroup!=null&&peer!=null)throw new IllegalArgumentException("Chỉ được chọn một ngữ cảnh hội thoại.");
        view.shell.groupChanged(targetGroup);
        stopTyping(); epoch++; loading = false; markedRead = 0; groupId = targetGroup; recipientId = peer; group = null; hasMore = false;
        contextMode=targetGroup!=null?ContextMode.GROUP:peer!=null?ContextMode.DIRECT:ContextMode.NONE;
        view.messageModel.clear(); view.memberModel.clear(); view.typing.setText(" "); view.composer.setText(""); typing.clear();
        suppressSelection=true;
        view.groups.clearSelection();view.conversations.clearSelection();
        if(targetGroup!=null)for(int i=0;i<view.groupModel.size();i++)if(view.groupModel.get(i).id()==targetGroup){view.groups.setSelectedIndex(i);break;}
        if(peer!=null)for(int i=0;i<view.conversationModel.size();i++)if(view.conversationModel.get(i).userId()==peer){view.conversations.setSelectedIndex(i);break;}
        suppressSelection=false;
        view.title.setText(targetGroup!=null?groups.stream().filter(item->item.id()==targetGroup).map(GroupDto::name).findFirst().orElse("Nhóm học"):peer!=null?view.title.getText():"Không gian học tập");
        if(targetGroup==null&&peer==null){view.memberCaption.setText("Thành viên");view.subtitle.setText("Chọn nhóm hoặc mở Tin nhắn riêng");}
        view.shell.chatState(targetGroup == null && peer == null ? AppShell.ChatState.NO_CONVERSATION : AppShell.ChatState.LOADING);
        view.historyStatus.setText(" "); view.newMessages.setVisible(false); controls();
    }
    private void clearConversation() { beginConversation(null, null); view.title.setText("Không gian học tập"); view.subtitle.setText("Chọn nhóm hoặc mở Tin nhắn riêng"); view.memberCaption.setText("Thành viên"); view.historyStatus.setText(" "); }
    public void loadOlder() {
        requireEdt(); if (loading || !hasMore || !connected) return;
        Long before = null;
        for (int i = 0; i < view.messageModel.size(); i++) { long id = view.messageModel.get(i).message().id(); if (id > 0) { before = id; break; } }
        if (before != null) loadHistory(before);
    }
    private void loadHistory(Long before) {
        if (!connected || loading || (groupId == null && recipientId == null)) return;
        loading = true; long version = epoch; Long targetGroup = groupId, peer = recipientId;
        int oldHeight = view.chatScroll.getVerticalScrollBar().getMaximum(), oldPosition = view.chatScroll.getVerticalScrollBar().getValue();
        run(() -> service.call(MessageType.CHAT_HISTORY, new ChatHistory(targetGroup, peer, before, 50), History.class), page -> {
            if (version != epoch) return;
            for (ChatMessageDto message : page.messages()) {
                if (message.senderId() == user.id()) outbox.remove(message.clientMsgId());
                putRow(new MainPanel.MessageRow(message, SENT, null));
            }
            for (var row : outbox.values()) if (matches(row.message())) putRow(row);
            trim(before != null); hasMore = page.hasMore();
            view.shell.chatState(AppShell.ChatState.READY);
            view.historyStatus.setText(view.messageModel.isEmpty() ? " " : hasMore ? "Cuộn lên để xem tin cũ" : "Đã đến đầu cuộc trò chuyện");
            view.banner.setText("Đã kết nối server");
            SwingUtilities.invokeLater(() -> {
                if (disposed || version != epoch) return;
                if (before == null) { view.scrollBottom(); markRead(); }
                else view.chatScroll.getVerticalScrollBar().setValue(oldPosition + view.chatScroll.getVerticalScrollBar().getMaximum() - oldHeight);
                loading = false;
            });
        }).exceptionally(failure -> { historyFailed(version); return null; });
    }
    private void historyFailed(long version) {
        if (disposed || version != epoch) return;
        loading = false;
        view.shell.chatState(AppShell.ChatState.FAILED);
        view.historyStatus.setText("Không tải được lịch sử trò chuyện");
    }
    public void send() {
        requireEdt(); if (!connected || !view.send.isEnabled()) return;
        String content = view.composer.getText().strip();
        if (content.isEmpty() || content.length() > 2000) { notice("Tin nhắn cần từ 1 đến 2000 ký tự."); return; }
        if (outbox.size() >= 50) { notice("Có quá nhiều tin chưa gửi. Hãy gửi lại hoặc bỏ các tin lỗi trước."); return; }
        String key = UUID.randomUUID().toString();
        ChatMessageDto draft = new ChatMessageDto(0, groupId, user.id(), user.fullName(), recipientId, content, System.currentTimeMillis(), null, null, key);
        view.composer.setText(""); stopTyping(); transmit(draft);
    }
    public void retry(String clientMsgId) {
        requireEdt(); var row = outbox.get(clientMsgId);
        if (connected && row != null && row.delivery() == ERROR) transmit(row.message());
    }
    private void transmit(ChatMessageDto draft) {
        var row = new MainPanel.MessageRow(draft, PENDING, null); outbox.put(draft.clientMsgId(), row); putRow(row); trim(false); view.scrollBottom();
        run(() -> service.call(MessageType.CHAT_SEND, new ChatSend(draft.groupId(), draft.recipientId(), draft.content(), draft.clientMsgId()), ChatMessageDto.class), saved -> {
            outbox.remove(draft.clientMsgId()); putRow(new MainPanel.MessageRow(saved, SENT, null)); trim(false); markRead(); refreshTimer.restart();
        }).exceptionally(failure -> {
            if (!disposed && outbox.containsKey(draft.clientMsgId())) {
                var failed = new MainPanel.MessageRow(draft, ERROR, "Không gửi được. Bấm để thử lại."); outbox.put(draft.clientMsgId(), failed); putRow(failed);
            }
            return null;
        });
    }
    public CompletableFuture<ChatMessageDto> editMessage(long id, String text) {
        return run(() -> service.call(MessageType.CHAT_EDIT, new ChatEdit(id, text.strip()), ChatMessageDto.class), value -> putRow(new MainPanel.MessageRow(value, SENT, null)));
    }
    public CompletableFuture<ChatMessageDto> deleteMessage(long id) {
        return run(() -> service.call(MessageType.CHAT_DELETE, new MessageId(id), ChatMessageDto.class), value -> putRow(new MainPanel.MessageRow(value, SENT, null)));
    }
    private boolean matches(ChatMessageDto message) {
        return contextMode==ContextMode.GROUP ? Objects.equals(groupId, message.groupId()) : contextMode==ContextMode.DIRECT&&recipientId != null && message.groupId() == null
                && (message.senderId() == user.id() && Objects.equals(recipientId, message.recipientId()) || message.senderId() == recipientId && Objects.equals(message.recipientId(), user.id()));
    }
    private void putRow(MainPanel.MessageRow row) {
        if (!matches(row.message())) return;
        for (int i = 0; i < view.messageModel.size(); i++) {
            ChatMessageDto item = view.messageModel.get(i).message();
            if (item.senderId() == row.message().senderId() && item.clientMsgId().equals(row.message().clientMsgId())) {
                long oldRevision = item.deletedAt() != null ? item.deletedAt() : item.editedAt() != null ? item.editedAt() : 0;
                long revision = row.message().deletedAt() != null ? row.message().deletedAt() : row.message().editedAt() != null ? row.message().editedAt() : 0;
                if (oldRevision > revision || item.id() > 0 && row.message().id() == 0) return;
                if (item.id() == row.message().id()) { view.messageModel.set(i, row); return; }
                view.messageModel.remove(i); break;
            }
        }
        int index = 0; long id = row.message().id();
        while (index < view.messageModel.size() && (id == 0 || view.messageModel.get(index).message().id() > 0 && view.messageModel.get(index).message().id() < id)) index++;
        view.messageModel.add(index, row);
    }
    private void trim(boolean older) { while (view.messageModel.size() > 500) view.messageModel.remove(older ? view.messageModel.size() - 1 : 0); }
    private void markRead() {
        if (!connected || groupId == null || disposed) return;
        long max = markedRead; for (int i = 0; i < view.messageModel.size(); i++) max = Math.max(max, view.messageModel.get(i).message().id());
        if (max <= markedRead) return; markedRead = max; long id = groupId, sent = max;
        run(() -> service.call(MessageType.CHAT_MARK_READ, new MarkRead(id, sent), ReadState.class), result -> refreshTimer.restart());
    }
    public void event(String type, Object value) {
        requireEdt(); if (disposed) return;
        view.shell.workspaceTabs().event(type,value);
        if (value instanceof ChatEvent chat) {
            ChatMessageDto message = chat.message(); boolean bottom = view.atBottom();
            if (message.senderId() == user.id()) outbox.remove(message.clientMsgId());
            if (matches(message)) {
                putRow(new MainPanel.MessageRow(message, SENT, null)); trim(false);
                if (bottom) { view.scrollBottom(); markRead(); } else if (chat.action().equals("NEW")) view.newMessages.setVisible(true);
            } else if (chat.action().equals("NEW") && message.senderId() != user.id()) {
                notice("Có tin nhắn mới từ " + message.senderName());
                if (message.groupId() == null) { directUnread.merge(message.senderId(), 1, Integer::sum); view.directUnread(directUnread); }
            }
            refreshTimer.restart();
        } else if (value instanceof GroupEvent changed) {
            if (Objects.equals(groupId, changed.groupId())) {
                if (changed.action().equals("DELETED") || Set.of("KICKED", "LEFT").contains(changed.action()) && Objects.equals(changed.userId(), user.id())) clearConversation();
                else {
                    long version = epoch;
                    run(() -> service.call(MessageType.GROUP_DETAIL, new GroupId(changed.groupId()), GroupDetail.class), detail -> {
                        if (version != epoch) return; group = detail.group(); view.title.setText(group.name());
                        view.subtitle.setText("Mã mời: " + group.inviteCode()); view.memberModel.clear(); detail.members().forEach(view.memberModel::addElement);
                        view.shell.memberSummary(); controls();
                    });
                }
            }
            refreshTimer.restart(); snapshot();
        } else if (value instanceof PresenceSnapshot snapshot) { online.clear(); online.addAll(snapshot.userIds()); view.presence(online);
        } else if (value instanceof PresenceUpdate update) { if (update.online()) online.add(update.userId()); else online.remove(update.userId()); view.presence(online);
        } else if (value instanceof TypingEvent status && Objects.equals(groupId, status.groupId()) && status.userId() != user.id()) {
            if (type.equals("TYPING_STOP")) typing.remove(status.userId()); else typing.put(status.userId(), status); renderTyping();
        }
    }
    private void snapshot() { if (connected) run(() -> service.call(MessageType.PRESENCE_SNAPSHOT, null, PresenceSnapshot.class), value -> event("PRESENCE_SNAPSHOT", value)); }
    private void typed() {
        lastTyped = System.currentTimeMillis();
        if (!connected || groupId == null || !view.composer.isEnabled()) return;
        if (view.composer.getText().isBlank()) { stopTyping(); return; }
        if (lastTyped - lastTyping > 2500) {
            lastTyping = lastTyped; typingSent = true; long id = groupId;
            run(() -> service.call(MessageType.TYPING_START, new GroupId(id), GroupChanged.class), ignored -> { });
        }
    }
    private void stopTyping() {
        if (typingSent && connected && groupId != null) { long id = groupId; run(() -> service.call(MessageType.TYPING_STOP, new GroupId(id), GroupChanged.class), ignored -> { }); }
        typingSent = false;
    }
    private void expireTyping() {
        long now = System.currentTimeMillis(); typing.values().removeIf(value -> value.expiresAt() <= now); renderTyping();
        if (typingSent && now - lastTyped > 2000) stopTyping();
    }
    private void renderTyping() { view.typing.setText(typing.isEmpty() ? " " : typing.values().stream().limit(3).map(TypingEvent::fullName).reduce((a, b) -> a + ", " + b).orElse("") + " đang nhập…"); }
    private void controls() {
        view.create.setEnabled(connected); view.join.setEnabled(connected);
        view.setConversationEnabled(connected && (contextMode==ContextMode.DIRECT&&recipientId!=null || contextMode==ContextMode.GROUP&&group != null && !group.archived()));
        view.shell.groupControls(contextMode==ContextMode.GROUP,connected);
    }
    private void popup(MouseEvent event) {
        if (!event.isPopupTrigger() || !connected) return; int index = view.messages.locationToIndex(event.getPoint()); if (index < 0) return;
        var row = view.messageModel.get(index); ChatMessageDto message = row.message(); JPopupMenu menu = new JPopupMenu();
        if (row.delivery() == ERROR) { item(menu, "Gửi lại", () -> retry(message.clientMsgId())); item(menu, "Bỏ tin lỗi", () -> { outbox.remove(message.clientMsgId()); view.messageModel.removeElement(row); }); }
        if (row.delivery() == SENT && message.deletedAt() == null) {
            boolean own = message.senderId() == user.id(), recent = System.currentTimeMillis() - message.createdAt() <= 900000;
            if (own && recent) item(menu, "Sửa tin nhắn", () -> { String text = GroupDialogs.editMessage(view,message.content()); if (text != null) editMessage(message.id(), text); });
            if (own && recent || group != null && group.ownerId() == user.id()) item(menu, "Xóa tin nhắn", () -> { if (confirm("Xóa tin nhắn này?")) deleteMessage(message.id()); });
        }
        if (menu.getComponentCount() > 0) menu.show(view.messages, event.getX(), event.getY());
    }
    private void settings() {
        if (group == null) return; GroupDto selected = group; JPopupMenu menu = new JPopupMenu();
        item(menu, "Xem mã mời", () -> notice("Mã mời: " + selected.inviteCode()));
        if (selected.ownerId() == user.id()) {
            item(menu, "Đổi tên / mô tả", () -> { var form = view.groupForm(view, selected); if (form != null) groupAction(MessageType.GROUP_UPDATE, new GroupUpdate(selected.id(), form.name(), form.description(), form.courseCode()), GroupDto.class); });
            item(menu, "Tạo mã mời mới", () -> { if (confirm("Mã cũ sẽ không dùng được. Tiếp tục?")) groupAction(MessageType.GROUP_REGEN_INVITE, new GroupId(selected.id()), GroupDto.class); });
            item(menu, "Chuyển quyền chủ nhóm", () -> memberAction(MessageType.GROUP_TRANSFER_OWNER));
            item(menu, "Mời thành viên rời nhóm", () -> memberAction(MessageType.GROUP_KICK));
            if (!selected.archived()) item(menu, "Lưu trữ nhóm", () -> { if (confirm("Lưu trữ nhóm và dừng gửi tin mới?")) groupAction(MessageType.GROUP_DELETE, new GroupDelete(selected.id(), true), GroupChanged.class); });
            item(menu, "Xóa nhóm", () -> { if (confirm("Xóa nhóm và lịch sử của nhóm? Không thể hoàn tác.")) groupAction(MessageType.GROUP_DELETE, new GroupDelete(selected.id(), false), GroupChanged.class); });
        }
        item(menu, "Rời nhóm", () -> { if (confirm("Rời nhóm này? Chủ nhóm cần chuyển quyền trước.")) groupAction(MessageType.GROUP_LEAVE, new GroupId(selected.id()), GroupChanged.class); });
        GroupDialogs.showSettings(view,selected,selected.ownerId()==user.id(),menu);
    }
    private void memberPopup(MouseEvent event){
        if(!event.isPopupTrigger()||!connected)return;int index=view.members.locationToIndex(event.getPoint());
        if(index<0||!view.members.getCellBounds(index,index).contains(event.getPoint()))return;
        MemberDto member=view.memberModel.get(index);if(member.userId()==user.id())return;view.members.setSelectedIndex(index);JPopupMenu menu=new JPopupMenu();
        item(menu,"Nhắn riêng",()->selectDirect(member.userId(),member.fullName()));
        if(group!=null&&group.ownerId()==user.id()){
            item(menu,"Chuyển quyền chủ nhóm",()->{if(confirm("Chuyển quyền cho "+member.fullName()+"? Bạn sẽ trở thành thành viên."))groupAction(MessageType.GROUP_TRANSFER_OWNER,new GroupMember(group.id(),member.userId()),GroupChanged.class);});
            item(menu,"Mời rời nhóm",()->{if(confirm("Mời "+member.fullName()+" rời nhóm? Thành viên sẽ mất quyền đọc và gửi tin của nhóm."))groupAction(MessageType.GROUP_KICK,new GroupMember(group.id(),member.userId()),GroupChanged.class);});
        }
        menu.show(view.members,event.getX(),event.getY());
    }
    private void memberAction(MessageType type) {
        if (group == null) return;
        List<MemberDto> choices = Collections.list(view.memberModel.elements()).stream().filter(member -> member.userId() != user.id()).toList();
        if (choices.isEmpty()) { notice("Chưa có thành viên khác."); return; }
        String[] labels = choices.stream().map(member -> member.fullName() + " (@" + member.username() + ")").toArray(String[]::new);
        String picked = GroupDialogs.pickMember(view,labels);
        if (picked != null && confirm(type==MessageType.GROUP_KICK?picked+" sẽ mất quyền truy cập nhóm. Tiếp tục?":"Chuyển quyền chủ nhóm cho "+picked+"? Bạn sẽ trở thành thành viên.")) {
            MemberDto member = choices.get(Arrays.asList(labels).indexOf(picked));
            groupAction(type, new GroupMember(group.id(), member.userId()), GroupChanged.class);
        }
    }
    private <T> void groupAction(MessageType type, Object request, Class<T> response) { notice("Đang cập nhật nhóm…"); run(() -> service.call(type, request, response), ignored -> { notice("Đã cập nhật nhóm."); refresh(); if (groupId != null) selectGroup(groupId); }); }
    private boolean confirm(String text) { return vn.edu.studygroup.common.ui.component.Dialogs.confirm(view,"Xác nhận",text,"Xác nhận"); }
    private void item(JPopupMenu menu, String label, Runnable action) { JMenuItem item = new JMenuItem(label); item.addActionListener(event -> action.run()); menu.add(item); }
    private <T> CompletableFuture<T> run(Callable<T> task, Consumer<T> success) {
        requireEdt(); CompletableFuture<T> result = new CompletableFuture<>();
        if (disposed || !connected) { result.completeExceptionally(new IOException("Mất kết nối server.")); return result; }
        worker.execute(() -> {
            try {
                T value = task.call(); SwingUtilities.invokeLater(() -> { if (disposed) { result.cancel(false); return; } try { success.accept(value); result.complete(value); } catch (RuntimeException failure) { result.completeExceptionally(failure); notice("Không thể cập nhật giao diện."); } });
            } catch (Exception failure) {
                SwingUtilities.invokeLater(() -> {
                    if (!disposed) {
                        notice(failure instanceof AuthFailure ? failure.getMessage() : "Không thể kết nối server. Đang thử lại…");
                        if (!(failure instanceof AuthFailure auth) || Set.of("SESSION_EXPIRED", "AUTH_REQUIRED", "AUTH_FAILED").contains(auth.code().name())) disconnected.accept(failure);
                    }
                    result.completeExceptionally(failure);
                });
            }
        });
        return result;
    }
    private static void requireEdt() { if (!SwingUtilities.isEventDispatchThread()) throw new IllegalStateException("Controller phải chạy trên EDT."); }
}
