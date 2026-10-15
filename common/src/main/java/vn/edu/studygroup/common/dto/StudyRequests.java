package vn.edu.studygroup.common.dto;

/** Version-2 group/chat request payloads; authorization is always performed by the server. */
public final class StudyRequests {
    private StudyRequests() { }
    public record GroupCreate(String name, String description, String courseCode) { }
    public record GroupJoin(String inviteCode) { }
    public record GroupId(long groupId) { }
    public record GroupUpdate(long groupId, String name, String description, String courseCode) { }
    public record GroupMember(long groupId, long userId) { }
    public record GroupDelete(long groupId, boolean archive) { }
    public record ChatSend(Long groupId, Long recipientId, String content, String clientMsgId) {
        @Override public String toString() { return "ChatSend[redacted]"; }
    }
    public record ChatHistory(Long groupId, Long recipientId, Long beforeId, int limit) { }
    public record ChatEdit(long messageId, String content) {
        @Override public String toString() { return "ChatEdit[messageId=" + messageId + "]"; }
    }
    public record MessageId(long messageId) { }
    public record MarkRead(long groupId, long lastReadMessageId) { }
}
