package vn.edu.studygroup.common.dto;

import java.util.List;

/** Response and unsolicited event DTOs for groups, chat and presence. */
public final class StudyResponses {
    private StudyResponses() { }
    public record GroupList(List<GroupDto> groups) { }
    public record GroupDetail(GroupDto group, List<MemberDto> members) { }
    public record GroupChanged(long groupId) { }
    public record History(List<ChatMessageDto> messages, boolean hasMore) { }
    public record ReadState(long groupId, long lastReadMessageId, long unreadCount) { }
    public record ChatEvent(String action, ChatMessageDto message) { }
    public record GroupEvent(long groupId, String action, Long userId) { }
    public record PresenceSnapshot(List<Long> userIds) { }
    public record PresenceUpdate(long userId, boolean online) { }
    public record TypingEvent(long groupId, long userId, String fullName, long expiresAt) { }
    public record Conversation(long userId, String username, String fullName, long lastMessageId, String preview,
                               long updatedAt, boolean online) { }
    public record Conversations(List<Conversation> conversations) { }
}
