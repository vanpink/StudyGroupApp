package vn.edu.studygroup.client.service;

import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.StudyResponses.*;
import vn.edu.studygroup.common.protocol.message.*;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.io.IOException;
import java.util.*;

/** Typed group/chat API with bounded validation of untrusted server payloads. */
public final class CollaborationService {
    private final AccountService accounts;
    public CollaborationService(AccountService accounts) { this.accounts = accounts; }
    public LearningService resources() { return new LearningService(accounts); }
    public <T> T call(MessageType type, Object data, Class<T> result) throws IOException {
        var payload = data == null ? JsonNodeFactory.instance.objectNode() : StudyJson.write(data);
        var response = accounts.connection().request(type, payload, type);
        try { T value = StudyJson.read(response.payload(), result); validate(value); return value; }
        catch (IllegalArgumentException failure) { throw new IOException("Dữ liệu server không hợp lệ.", failure); }
    }
    public Object event(Message message) {
        Object result = switch (message.type()) {
            case "CHAT_EVENT" -> StudyJson.read(message.payload(), ChatEvent.class);
            case "GROUP_EVENT" -> StudyJson.read(message.payload(), GroupEvent.class);
            case "PRESENCE_SNAPSHOT" -> StudyJson.read(message.payload(), PresenceSnapshot.class);
            case "PRESENCE_UPDATE" -> StudyJson.read(message.payload(), PresenceUpdate.class);
            case "TYPING_START", "TYPING_STOP" -> StudyJson.read(message.payload(), TypingEvent.class);
            case "DUEL_EVENT" -> StudyJson.read(message.payload(), vn.edu.studygroup.common.dto.DuelData.DuelEvent.class);
            default -> throw new IllegalArgumentException("Unknown event");
        };
        validate(result); return result;
    }
    public static void validate(Object value) {
        if (value == null) bad();
        if (value instanceof GroupDto group) {
            id(group.id()); id(group.ownerId()); text(group.name(), 50, false); text(group.description(), 300, true);
            if (group.courseCode() != null) text(group.courseCode(), 100, true);
            if (group.inviteCode() == null || !group.inviteCode().matches("[A-Z2-9]{8}")) bad();
            if (group.createdAt() < 0 || group.memberCount() < 1 || group.memberCount() > 10000 || group.unreadCount() < 0) bad();
        } else if (value instanceof MemberDto member) {
            id(member.userId()); text(member.username(), 20, false); text(member.fullName(), 100, false);
            if (member.role() == null || !Set.of("OWNER", "MEMBER").contains(member.role()) || member.joinedAt() < 0) bad();
        } else if (value instanceof ChatMessageDto message) {
            id(message.id()); id(message.senderId());
            if ((message.groupId() == null) == (message.recipientId() == null)) bad();
            if (message.groupId() != null) id(message.groupId()); if (message.recipientId() != null) id(message.recipientId());
            text(message.senderName(), 100, false); text(message.content(), 2000, message.deletedAt() != null);
            text(message.clientMsgId(), 128, false);
            if (message.createdAt() < 0 || (message.editedAt() != null && message.editedAt() < 0)
                    || (message.deletedAt() != null && message.deletedAt() < 0)) bad();
        } else if (value instanceof GroupList list) { list(list.groups(), 1000); list.groups().forEach(CollaborationService::validate);
        } else if (value instanceof GroupDetail detail) {
            validate(detail.group()); list(detail.members(), 10000); detail.members().forEach(CollaborationService::validate);
        } else if (value instanceof History history) {
            list(history.messages(), 50); long previous = 0;
            for (ChatMessageDto message : history.messages()) { validate(message); if (message.id() <= previous) bad(); previous = message.id(); }
        } else if (value instanceof GroupChanged changed) { id(changed.groupId());
        } else if (value instanceof ReadState state) { id(state.groupId()); if (state.lastReadMessageId() < 0 || state.unreadCount() < 0) bad();
        } else if (value instanceof ChatEvent event) {
            if (event.action() == null || !Set.of("NEW", "EDIT", "DELETE").contains(event.action())) bad(); validate(event.message());
        } else if (value instanceof GroupEvent event) { id(event.groupId()); text(event.action(), 40, false); if (event.userId() != null) id(event.userId());
        } else if (value instanceof PresenceSnapshot snapshot) { list(snapshot.userIds(), 10000); snapshot.userIds().forEach(CollaborationService::id);
        } else if (value instanceof PresenceUpdate update) { id(update.userId());
        } else if (value instanceof TypingEvent event) { id(event.groupId()); id(event.userId()); text(event.fullName(), 100, false); if (event.expiresAt() < 0) bad();
        } else if (value instanceof vn.edu.studygroup.common.dto.DuelData.DuelEvent event) { id(event.groupId()); if(event.roomId()<0)bad(); text(event.action(),40,false);
        } else if (value instanceof vn.edu.studygroup.common.dto.DuelData.QuizSummary
                || value instanceof vn.edu.studygroup.common.dto.DuelData.QuizSheet
                || value instanceof vn.edu.studygroup.common.dto.DuelData.PlayState
                || value instanceof vn.edu.studygroup.common.dto.DuelData.AnswerReview
                || value instanceof vn.edu.studygroup.common.dto.DuelData.QuizPage
                || value instanceof vn.edu.studygroup.common.dto.DuelData.QuizDetail
                || value instanceof vn.edu.studygroup.common.dto.DuelData.PracticeResult
                || value instanceof vn.edu.studygroup.common.dto.DuelData.DuelRoom
                || value instanceof vn.edu.studygroup.common.dto.DuelData.DuelState
                || value instanceof vn.edu.studygroup.common.dto.DuelData.AnswerAck
                || value instanceof vn.edu.studygroup.common.dto.DuelData.Leaderboard
                || value instanceof vn.edu.studygroup.common.dto.DuelData.Done) {
            DuelClientService.validate(value);
        } else if (value instanceof Conversations conversations) { list(conversations.conversations(), 1000); conversations.conversations().forEach(CollaborationService::validate);
        } else if (value instanceof Conversation conversation) {
            id(conversation.userId()); text(conversation.username(), 20, false); text(conversation.fullName(), 100, false);
            text(conversation.preview(), 2000, true); if (conversation.lastMessageId() < 0 || conversation.updatedAt() < 0) bad();
        } else bad();
    }
    private static void list(List<?> values, int max) { if (values == null || values.size() > max || values.stream().anyMatch(Objects::isNull)) bad(); }
    private static void id(Long value) { if (value == null || value <= 0) bad(); }
    private static void text(String value, int max, boolean empty) {
        if (value == null || value.length() > max || (!empty && value.isBlank()) || value.indexOf('\0') >= 0) bad();
    }
    private static void bad() { throw new IllegalArgumentException("Invalid server payload"); }
}
