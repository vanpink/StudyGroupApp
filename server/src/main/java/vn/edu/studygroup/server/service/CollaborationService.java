package vn.edu.studygroup.server.service;

import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.StudyRequests.*;
import vn.edu.studygroup.common.dto.StudyResponses.*;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.common.protocol.message.MessageType;
import vn.edu.studygroup.server.repository.CollaborationRepository;
import vn.edu.studygroup.server.session.RealtimeHub;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.*;

/** Authorizes and serializes group/chat changes so committed IDs and queued events share one order. */
public final class CollaborationService {
    private static final char[] INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final long EDIT_WINDOW = Duration.ofMinutes(15).toMillis();
    private final CollaborationRepository repository;
    private final RealtimeHub hub;
    private final int groupsPerUser;
    private final int membersPerGroup;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final Map<Long, ArrayDeque<Long>> recentMessages = new HashMap<>();

    public CollaborationService(CollaborationRepository repository, RealtimeHub hub, int groupsPerUser, int membersPerGroup, Clock clock) {
        if (groupsPerUser<1 || membersPerGroup<1) throw new IllegalArgumentException("Group limits must be positive");
        this.repository = Objects.requireNonNull(repository); this.hub = Objects.requireNonNull(hub);
        this.groupsPerUser = groupsPerUser; this.membersPerGroup = membersPerGroup; this.clock = Objects.requireNonNull(clock);
    }

    public synchronized GroupDto create(long user, GroupCreate request) throws SQLException, RequestException {
        identity(user); limit(user);
        GroupDto group = repository.createGroup(user, name(request.name()), description(request.description()), courseCode(request.courseCode()), invite(), clock.millis());
        groupEvent(Set.of(user), group.id(), "CREATED", user);
        return group;
    }
    public synchronized GroupDto join(long user, GroupJoin request) throws SQLException, RequestException {
        identity(user);
        String code = request.inviteCode() == null ? "" : request.inviteCode().trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-HJ-NP-Z2-9]{8}")) throw failure(ErrorCode.INVALID_INVITE_CODE, "Mã mời không hợp lệ.");
        Long id = repository.groupByInvite(code);
        if (id == null) throw failure(ErrorCode.INVALID_INVITE_CODE, "Mã mời không hợp lệ hoặc đã được thay đổi.");
        GroupDto group = requireGroup(id, user);
        if (repository.membership(id, user) != null) throw failure(ErrorCode.ALREADY_MEMBER, "Bạn đã tham gia nhóm này.");
        active(group); limit(user);
        if (group.memberCount() >= membersPerGroup) throw failure(ErrorCode.GROUP_FULL, "Nhóm đã đạt số thành viên tối đa.");
        repository.join(id, user, clock.millis());
        Set<Long> audience = repository.memberIds(id);
        groupEvent(audience, id, "JOINED", user); hub.refreshPresence(audience);
        return repository.group(id, user);
    }
    public synchronized GroupChanged leave(long user, GroupId request) throws SQLException, RequestException {
        member(user, request.groupId());
        GroupDto group = requireGroup(request.groupId(), user);
        if (group.ownerId()==user) throw failure(ErrorCode.BAD_REQUEST, "Trưởng nhóm cần chuyển quyền hoặc xóa nhóm trước khi rời.");
        Set<Long> audience = repository.memberIds(group.id());
        repository.leave(group.id(), user);
        groupEvent(audience, group.id(), "LEFT", user); hub.refreshPresence(audience);
        return new GroupChanged(group.id());
    }
    public synchronized GroupList list(long user) throws SQLException, RequestException {
        identity(user); return new GroupList(repository.groups(user));
    }
    public synchronized GroupDetail detail(long user, GroupId request) throws SQLException, RequestException {
        member(user, request.groupId());
        Set<Long> online = hub.onlineUserIds();
        List<MemberDto> members = repository.members(request.groupId()).stream()
                .map(m -> new MemberDto(m.userId(), m.username(), m.fullName(), m.role(), m.joinedAt(), online.contains(m.userId()))).toList();
        return new GroupDetail(repository.group(request.groupId(), user), members);
    }
    public synchronized GroupDto update(long user, GroupUpdate request) throws SQLException, RequestException {
        GroupDto group = owner(user, request.groupId()); active(group);
        repository.updateGroup(group.id(), name(request.name()), description(request.description()), courseCode(request.courseCode()));
        groupEvent(repository.memberIds(group.id()), group.id(), "UPDATED", user);
        return repository.group(group.id(), user);
    }
    public synchronized GroupDto regenerate(long user, GroupId request) throws SQLException, RequestException {
        GroupDto group = owner(user, request.groupId()); active(group);
        repository.regenerateInvite(group.id(), invite());
        groupEvent(repository.memberIds(group.id()), group.id(), "UPDATED", user);
        return repository.group(group.id(), user);
    }
    public synchronized GroupChanged kick(long user, GroupMember request) throws SQLException, RequestException {
        GroupDto group = owner(user, request.groupId());
        if (request.userId()==user) throw failure(ErrorCode.BAD_REQUEST, "Không thể tự loại mình khỏi nhóm.");
        member(request.userId(), group.id());
        Set<Long> audience = repository.memberIds(group.id());
        repository.leave(group.id(), request.userId());
        groupEvent(audience, group.id(), "KICKED", request.userId()); hub.refreshPresence(audience);
        return new GroupChanged(group.id());
    }
    public synchronized GroupChanged transfer(long user, GroupMember request) throws SQLException, RequestException {
        GroupDto group = owner(user, request.groupId());
        if (request.userId()==user) throw failure(ErrorCode.BAD_REQUEST, "Vui lòng chọn thành viên khác để chuyển quyền.");
        member(request.userId(), group.id());
        repository.transfer(group.id(), user, request.userId());
        groupEvent(repository.memberIds(group.id()), group.id(), "OWNER_CHANGED", request.userId());
        return new GroupChanged(group.id());
    }
    public synchronized GroupChanged delete(long user, GroupDelete request) throws SQLException, RequestException {
        GroupDto group = owner(user, request.groupId());
        Set<Long> audience = repository.memberIds(group.id());
        if (request.archive()) repository.archive(group.id()); else repository.deleteGroup(group.id());
        groupEvent(audience, group.id(), request.archive() ? "ARCHIVED" : "DELETED", user);
        hub.refreshPresence(audience);
        return new GroupChanged(group.id());
    }

    public synchronized ChatMessageDto send(long user, ChatSend request) throws SQLException, RequestException {
        destination(user, request.groupId(), request.recipientId(), true);
        String content = content(request.content());
        if (request.clientMsgId()==null || !request.clientMsgId().matches("[A-Za-z0-9_-]{1,128}"))
            throw failure(ErrorCode.BAD_REQUEST, "Mã tin nhắn không hợp lệ.");
        String hash = hash(content);
        var previous = repository.deduplicated(user, request.clientMsgId());
        if (previous != null) {
            ChatMessageDto message = previous.message();
            if (!Objects.equals(message.groupId(), request.groupId()) || !Objects.equals(message.recipientId(), request.recipientId()) || !previous.requestHash().equals(hash))
                throw failure(ErrorCode.BAD_REQUEST, "Mã tin nhắn đã được dùng cho nội dung khác.");
            return message;
        }
        rateLimit(user);
        ChatMessageDto message = repository.insertMessage(request.groupId(), user, request.recipientId(), content, request.clientMsgId(), hash, clock.millis());
        chatEvent("NEW", message);
        return message;
    }
    public synchronized History history(long user, ChatHistory request) throws SQLException, RequestException {
        destination(user, request.groupId(), request.recipientId(), false);
        if (request.limit()<1 || request.limit()>50 || (request.beforeId()!=null && request.beforeId()<1))
            throw failure(ErrorCode.BAD_REQUEST, "Giới hạn lịch sử phải từ 1 đến 50, con trỏ phải là số dương.");
        List<ChatMessageDto> messages = repository.history(user, request.groupId(), request.recipientId(), request.beforeId()==null ? Long.MAX_VALUE : request.beforeId(), request.limit()+1);
        boolean more = messages.size()>request.limit();
        return new History(more ? List.copyOf(messages.subList(1,messages.size())) : messages, more);
    }
    public synchronized ChatMessageDto edit(long user, ChatEdit request) throws SQLException, RequestException {
        ChatMessageDto message = accessibleMessage(user, request.messageId(), true);
        if (message.senderId()!=user) throw failure(ErrorCode.NOT_OWNER, "Bạn chỉ được sửa tin nhắn của mình.");
        editWindow(message);
        if (message.deletedAt()!=null) throw failure(ErrorCode.MESSAGE_NOT_FOUND, "Tin nhắn đã được xóa.");
        ChatMessageDto updated = repository.edit(message.id(), content(request.content()), clock.millis());
        chatEvent("EDIT", updated); return updated;
    }
    public synchronized ChatMessageDto deleteMessage(long user, MessageId request) throws SQLException, RequestException {
        ChatMessageDto message = accessibleMessage(user, request.messageId(), true);
        if (message.senderId()!=user) {
            if (message.groupId()==null) throw failure(ErrorCode.NOT_OWNER, "Bạn không có quyền xóa tin nhắn này.");
            owner(user, message.groupId());
        } else editWindow(message);
        if (message.deletedAt()!=null) return message;
        ChatMessageDto updated = repository.deleteMessage(message.id(), clock.millis());
        chatEvent("DELETE", updated); return updated;
    }
    public synchronized ReadState markRead(long user, MarkRead request) throws SQLException, RequestException {
        member(user, request.groupId());
        if (request.lastReadMessageId()<0) throw failure(ErrorCode.BAD_REQUEST, "Mốc tin nhắn đã đọc không hợp lệ.");
        if (request.lastReadMessageId()>0) {
            ChatMessageDto message = repository.message(request.lastReadMessageId());
            if (message==null || !Objects.equals(message.groupId(), request.groupId()))
                throw failure(ErrorCode.MESSAGE_NOT_FOUND, "Tin nhắn không thuộc nhóm này.");
        }
        long lastRead = repository.markRead(request.groupId(), user, request.lastReadMessageId());
        return new ReadState(request.groupId(), lastRead, repository.group(request.groupId(), user).unreadCount());
    }
    public synchronized Conversations conversations(long user) throws SQLException, RequestException {
        identity(user); Set<Long> online = hub.onlineUserIds();
        return new Conversations(repository.conversations(user).stream().map(c -> new Conversation(c.userId(), c.username(), c.fullName(), c.lastMessageId(), c.preview(), c.updatedAt(), online.contains(c.userId()))).toList());
    }
    public synchronized PresenceSnapshot snapshot(long user) throws SQLException, RequestException {
        identity(user); return hub.snapshot(user);
    }
    public synchronized GroupChanged typing(long user, GroupId request, boolean active) throws SQLException, RequestException {
        var membership = member(user, request.groupId()); active(requireGroup(request.groupId(), user));
        hub.typing(user, membership.fullName(), request.groupId(), repository.memberIds(request.groupId()), active);
        return new GroupChanged(request.groupId());
    }

    private ChatMessageDto accessibleMessage(long user, long id, boolean active) throws SQLException, RequestException {
        identity(user);
        if (id<1) throw failure(ErrorCode.BAD_REQUEST, "Mã tin nhắn không hợp lệ.");
        ChatMessageDto message = repository.message(id);
        if (message==null) throw failure(ErrorCode.MESSAGE_NOT_FOUND, "Không tìm thấy tin nhắn.");
        if (message.groupId()!=null) destination(user, message.groupId(), null, active);
        else {
            if (message.senderId()!=user && !Objects.equals(message.recipientId(), user))
                throw failure(ErrorCode.DM_NOT_ALLOWED, "Bạn không được truy cập cuộc trò chuyện này.");
            destination(user, null, message.senderId()==user ? message.recipientId() : message.senderId(), false);
        }
        return message;
    }
    private void destination(long user, Long groupId, Long recipient, boolean active) throws SQLException, RequestException {
        identity(user);
        if ((groupId==null)==(recipient==null) || (groupId!=null && groupId<1) || (recipient!=null && recipient<1))
            throw failure(ErrorCode.BAD_REQUEST, "Chọn đúng một nhóm hoặc một người nhận.");
        if (groupId!=null) { member(user, groupId); if (active) active(requireGroup(groupId, user)); }
        else if (recipient==user || !repository.sharedGroup(user, recipient))
            throw failure(ErrorCode.DM_NOT_ALLOWED, "Chỉ có thể nhắn riêng với người cùng ít nhất một nhóm.");
    }
    private CollaborationRepository.Membership member(long user, long groupId) throws SQLException, RequestException {
        identity(user); requireGroup(groupId, user);
        var membership = repository.membership(groupId, user);
        if (membership==null) throw failure(ErrorCode.NOT_MEMBER, "Bạn không còn là thành viên của nhóm này.");
        return membership;
    }
    private GroupDto requireGroup(long groupId, long user) throws SQLException, RequestException {
        if (groupId<1) throw failure(ErrorCode.BAD_REQUEST, "Mã nhóm không hợp lệ.");
        GroupDto group = repository.group(groupId, user);
        if (group==null) throw failure(ErrorCode.GROUP_NOT_FOUND, "Nhóm không tồn tại hoặc đã bị xóa.");
        return group;
    }
    private GroupDto owner(long user, long groupId) throws SQLException, RequestException {
        var membership = member(user, groupId);
        GroupDto group = requireGroup(groupId, user);
        if (group.ownerId()!=user || !membership.role().equals("OWNER")) throw failure(ErrorCode.NOT_OWNER, "Chỉ trưởng nhóm được thực hiện thao tác này.");
        return group;
    }
    private void identity(long user) throws RequestException {
        if (user<1) throw failure(ErrorCode.AUTH_FAILED, "Vui lòng đăng nhập để tiếp tục.");
    }
    private void active(GroupDto group) throws RequestException {
        if (group.archived()) throw failure(ErrorCode.BAD_REQUEST, "Nhóm đã lưu trữ; chỉ có thể xem lịch sử.");
    }
    private void limit(long user) throws SQLException, RequestException {
        if (repository.groupCount(user)>=groupsPerUser) throw failure(ErrorCode.LIMIT_REACHED, "Bạn đã đạt số nhóm tối đa (" + groupsPerUser + ").");
    }
    private String invite() throws SQLException {
        for (int attempt=0;attempt<100;attempt++) {
            StringBuilder value = new StringBuilder(8);
            for (int i=0;i<8;i++) value.append(INVITE_ALPHABET[random.nextInt(INVITE_ALPHABET.length)]);
            if (repository.groupByInvite(value.toString())==null) return value.toString();
        }
        throw new SQLException("Could not allocate unique invite code");
    }
    private String name(String raw) throws RequestException {
        String value = sanitize(raw, false);
        if (value.length()<3 || value.length()>50) throw failure(ErrorCode.VALIDATION_FAILED, "Tên nhóm phải từ 3 đến 50 ký tự.");
        return value;
    }
    private String description(String raw) throws RequestException {
        String value = sanitize(raw, true);
        if (value.length()>300) throw failure(ErrorCode.VALIDATION_FAILED, "Mô tả không được quá 300 ký tự.");
        return value;
    }
    private String courseCode(String raw) throws RequestException {
        String value = sanitize(raw, false);
        if (value.length()>40) throw failure(ErrorCode.VALIDATION_FAILED, "Mã học phần không được quá 40 ký tự.");
        return value.isEmpty() ? null : value;
    }
    private String content(String raw) throws RequestException {
        String value = sanitize(raw, true);
        if (value.isEmpty()) throw failure(ErrorCode.VALIDATION_FAILED, "Tin nhắn không được để trống.");
        if (value.length()>2000) throw failure(ErrorCode.MESSAGE_TOO_LONG, "Tin nhắn không được quá 2000 ký tự.");
        return value;
    }
    private String sanitize(String raw, boolean multiline) {
        if (raw==null) return "";
        String normalized = raw.replace("\r\n", "\n").replace('\r','\n');
        StringBuilder value = new StringBuilder(normalized.length());
        normalized.codePoints().filter(c -> (!Character.isISOControl(c) || (multiline && c=='\n')) && Character.getType(c)!=Character.FORMAT).forEach(value::appendCodePoint);
        return value.toString().strip();
    }
    private void editWindow(ChatMessageDto message) throws RequestException {
        if (clock.millis()-message.createdAt()>EDIT_WINDOW) throw failure(ErrorCode.EDIT_WINDOW_EXPIRED, "Chỉ có thể sửa hoặc xóa tin của mình trong 15 phút.");
    }
    private String hash(String content) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException("SHA-256 unavailable", impossible); }
    }
    private void rateLimit(long user) throws RequestException {
        long now = clock.millis();
        recentMessages.values().forEach(times -> { while (!times.isEmpty() && now-times.peekFirst()>=3000) times.removeFirst(); });
        recentMessages.entrySet().removeIf(entry -> entry.getValue().isEmpty());
        ArrayDeque<Long> times = recentMessages.computeIfAbsent(user, ignored -> new ArrayDeque<>());
        if (times.size()>=5) throw failure(ErrorCode.RATE_LIMITED, "Bạn gửi quá nhanh. Vui lòng chờ vài giây.");
        times.addLast(now);
    }
    private void groupEvent(Set<Long> audience, long id, String action, Long user) {
        hub.sendUsers(audience, MessageType.GROUP_EVENT, new GroupEvent(id, action, user));
    }
    private void chatEvent(String action, ChatMessageDto message) throws SQLException {
        Set<Long> audience = message.groupId()!=null ? repository.memberIds(message.groupId()) : Set.of(message.senderId(), message.recipientId());
        hub.sendUsers(audience, MessageType.CHAT_EVENT, new ChatEvent(action, message));
    }
    private RequestException failure(ErrorCode code, String detail) { return new RequestException(code, detail, false); }
}
