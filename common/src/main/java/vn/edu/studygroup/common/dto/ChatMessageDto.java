package vn.edu.studygroup.common.dto;

/** Persisted chat message. Deleted messages carry empty content. */
public record ChatMessageDto(long id, Long groupId, long senderId, String senderName, Long recipientId,
                             String content, long createdAt, Long editedAt, Long deletedAt, String clientMsgId) {
    @Override public String toString() { return "ChatMessageDto[id=" + id + "]"; }
}
