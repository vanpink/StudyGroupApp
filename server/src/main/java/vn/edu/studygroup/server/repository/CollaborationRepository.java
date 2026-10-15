package vn.edu.studygroup.server.repository;

import vn.edu.studygroup.common.dto.*;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;

/** Persistence contract for memberships, cursor histories and idempotent chat writes. */
public interface CollaborationRepository {
    record Membership(long userId, String username, String fullName, String role, long joinedAt, long lastReadMessageId) { }
    record Deduplicated(ChatMessageDto message, String requestHash) { }
    GroupDto createGroup(long owner, String name, String description, String courseCode, String invite, long now) throws SQLException;
    GroupDto group(long groupId, long viewer) throws SQLException;
    Long groupByInvite(String invite) throws SQLException;
    int groupCount(long userId) throws SQLException;
    List<GroupDto> groups(long userId) throws SQLException;
    Membership membership(long groupId, long userId) throws SQLException;
    List<Membership> members(long groupId) throws SQLException;
    Set<Long> memberIds(long groupId) throws SQLException;
    Set<Long> peerIds(long userId) throws SQLException;
    boolean sharedGroup(long first, long second) throws SQLException;
    void join(long groupId, long userId, long now) throws SQLException;
    void leave(long groupId, long userId) throws SQLException;
    void updateGroup(long groupId, String name, String description, String courseCode) throws SQLException;
    void regenerateInvite(long groupId, String invite) throws SQLException;
    void transfer(long groupId, long oldOwner, long newOwner) throws SQLException;
    void archive(long groupId) throws SQLException;
    void deleteGroup(long groupId) throws SQLException;
    Deduplicated deduplicated(long sender, String clientMsgId) throws SQLException;
    ChatMessageDto insertMessage(Long groupId, long sender, Long recipient, String content, String clientMsgId, String requestHash, long now) throws SQLException;
    ChatMessageDto message(long messageId) throws SQLException;
    List<ChatMessageDto> history(long viewer, Long groupId, Long recipient, long beforeId, int limit) throws SQLException;
    ChatMessageDto edit(long id, String content, long now) throws SQLException;
    ChatMessageDto deleteMessage(long id, long now) throws SQLException;
    long markRead(long groupId, long userId, long messageId) throws SQLException;
    List<StudyResponses.Conversation> conversations(long userId) throws SQLException;
}
