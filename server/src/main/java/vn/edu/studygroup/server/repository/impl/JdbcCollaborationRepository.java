package vn.edu.studygroup.server.repository.impl;

import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.server.repository.*;
import java.sql.*;
import java.util.*;

/** Prepared SQLite statements; multi-row membership changes commit atomically. */
public final class JdbcCollaborationRepository implements CollaborationRepository {
    private java.util.function.LongConsumer committed = ignored -> { };
    public void onMessageCommitted(java.util.function.LongConsumer observer) { committed=java.util.Objects.requireNonNull(observer); }
    private final Database database;
    public JdbcCollaborationRepository(Database database) { this.database = database; }

    @Override public GroupDto createGroup(long owner, String name, String description, String courseCode, String invite, long now) throws SQLException {
        long id;
        try (Connection connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement group = connection.prepareStatement("INSERT INTO study_groups(name,description,course_code,invite_code,owner_id,created_at) VALUES(?,?,?,?,?,?) RETURNING id");
                 PreparedStatement member = connection.prepareStatement("INSERT INTO group_members(group_id,user_id,role,joined_at) VALUES(?,?,'OWNER',?)")) {
                group.setString(1, name); group.setString(2, description); group.setString(3, courseCode);
                group.setString(4, invite); group.setLong(5, owner); group.setLong(6, now);
                try (ResultSet rows = group.executeQuery()) { if (!rows.next()) throw new SQLException("Missing group id"); id = rows.getLong(1); }
                member.setLong(1, id); member.setLong(2, owner); member.setLong(3, now); member.executeUpdate();
                connection.commit();
            } catch (SQLException exception) { rollback(connection, exception); throw exception; }
        }
        return group(id, owner);
    }

    @Override public GroupDto group(long groupId, long viewer) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("SELECT g.*, (SELECT COUNT(*) FROM group_members x WHERE x.group_id=g.id) AS member_count, (SELECT COUNT(*) FROM messages m WHERE m.group_id=g.id AND m.id>COALESCE((SELECT last_read_message_id FROM group_members r WHERE r.group_id=g.id AND r.user_id=?),0) AND m.sender_id<>? AND m.deleted_at IS NULL) AS unread_count FROM study_groups g WHERE g.id=?")) {
            statement.setLong(1, viewer); statement.setLong(2, viewer); statement.setLong(3, groupId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next() ? group(rows) : null; }
        }
    }

    @Override public List<GroupDto> groups(long userId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("SELECT g.*, (SELECT COUNT(*) FROM group_members x WHERE x.group_id=g.id) AS member_count, (SELECT COUNT(*) FROM messages m WHERE m.group_id=g.id AND m.id>gm.last_read_message_id AND m.sender_id<>? AND m.deleted_at IS NULL) AS unread_count FROM study_groups g JOIN group_members gm ON gm.group_id=g.id WHERE gm.user_id=? ORDER BY g.is_archived,g.id DESC")) {
            statement.setLong(1, userId); statement.setLong(2, userId);
            try (ResultSet rows = statement.executeQuery()) {
                List<GroupDto> groups = new ArrayList<>(); while (rows.next()) groups.add(group(rows)); return List.copyOf(groups);
            }
        }
    }

    private GroupDto group(ResultSet rows) throws SQLException {
        return new GroupDto(rows.getLong("id"), rows.getString("name"), rows.getString("description"), rows.getString("course_code"), rows.getString("invite_code"), rows.getLong("owner_id"), rows.getLong("created_at"), rows.getBoolean("is_archived"), rows.getInt("member_count"), rows.getLong("unread_count"));
    }

    @Override public Long groupByInvite(String invite) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("SELECT id FROM study_groups WHERE invite_code=?")) {
            statement.setString(1, invite); try (ResultSet rows = statement.executeQuery()) { return rows.next() ? rows.getLong(1) : null; }
        }
    }
    @Override public int groupCount(long userId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM group_members WHERE user_id=?")) {
            statement.setLong(1, userId); try (ResultSet rows = statement.executeQuery()) { rows.next(); return rows.getInt(1); }
        }
    }
    @Override public Membership membership(long groupId, long userId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("SELECT gm.*,u.username,u.full_name FROM group_members gm JOIN users u ON u.id=gm.user_id WHERE gm.group_id=? AND gm.user_id=?")) {
            statement.setLong(1, groupId); statement.setLong(2, userId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next() ? membership(rows) : null; }
        }
    }
    @Override public List<Membership> members(long groupId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("SELECT gm.*,u.username,u.full_name FROM group_members gm JOIN users u ON u.id=gm.user_id WHERE gm.group_id=? ORDER BY CASE gm.role WHEN 'OWNER' THEN 0 ELSE 1 END,gm.joined_at,gm.user_id")) {
            statement.setLong(1, groupId); try (ResultSet rows = statement.executeQuery()) {
                List<Membership> members = new ArrayList<>(); while (rows.next()) members.add(membership(rows)); return List.copyOf(members);
            }
        }
    }
    private Membership membership(ResultSet rows) throws SQLException {
        return new Membership(rows.getLong("user_id"), rows.getString("username"), rows.getString("full_name"), rows.getString("role"), rows.getLong("joined_at"), rows.getLong("last_read_message_id"));
    }
    @Override public Set<Long> memberIds(long groupId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("SELECT user_id FROM group_members WHERE group_id=?")) {
            statement.setLong(1, groupId); return ids(statement);
        }
    }
    @Override public Set<Long> peerIds(long userId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("SELECT DISTINCT peers.user_id FROM group_members mine JOIN group_members peers ON peers.group_id=mine.group_id WHERE mine.user_id=? AND peers.user_id<>?")) {
            statement.setLong(1, userId); statement.setLong(2, userId); return ids(statement);
        }
    }
    private Set<Long> ids(PreparedStatement statement) throws SQLException {
        try (ResultSet rows = statement.executeQuery()) { Set<Long> ids = new HashSet<>(); while (rows.next()) ids.add(rows.getLong(1)); return Set.copyOf(ids); }
    }
    @Override public boolean sharedGroup(long first, long second) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM group_members a JOIN group_members b ON a.group_id=b.group_id WHERE a.user_id=? AND b.user_id=? LIMIT 1")) {
            statement.setLong(1, first); statement.setLong(2, second); try (ResultSet rows = statement.executeQuery()) { return rows.next(); }
        }
    }
    @Override public void join(long groupId, long userId, long now) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("INSERT INTO group_members(group_id,user_id,role,joined_at,last_read_message_id) VALUES(?,?,'MEMBER',?,COALESCE((SELECT MAX(id) FROM messages WHERE group_id=?),0))")) {
            statement.setLong(1, groupId); statement.setLong(2, userId); statement.setLong(3, now); statement.setLong(4, groupId); statement.executeUpdate();
        }
    }
    @Override public void leave(long groupId, long userId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("DELETE FROM group_members WHERE group_id=? AND user_id=?")) {
            statement.setLong(1, groupId); statement.setLong(2, userId); statement.executeUpdate();
        }
    }
    @Override public void updateGroup(long groupId, String name, String description, String courseCode) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("UPDATE study_groups SET name=?,description=?,course_code=? WHERE id=?")) {
            statement.setString(1, name); statement.setString(2, description); statement.setString(3, courseCode); statement.setLong(4, groupId); statement.executeUpdate();
        }
    }
    @Override public void regenerateInvite(long groupId, String invite) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("UPDATE study_groups SET invite_code=? WHERE id=?")) {
            statement.setString(1, invite); statement.setLong(2, groupId); statement.executeUpdate();
        }
    }
    @Override public void transfer(long groupId, long oldOwner, long newOwner) throws SQLException {
        try (Connection connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement oldRole = connection.prepareStatement("UPDATE group_members SET role='MEMBER' WHERE group_id=? AND user_id=? AND role='OWNER'");
                 PreparedStatement newRole = connection.prepareStatement("UPDATE group_members SET role='OWNER' WHERE group_id=? AND user_id=? AND role='MEMBER'");
                 PreparedStatement owner = connection.prepareStatement("UPDATE study_groups SET owner_id=? WHERE id=? AND owner_id=?")) {
                oldRole.setLong(1, groupId); oldRole.setLong(2, oldOwner);
                newRole.setLong(1, groupId); newRole.setLong(2, newOwner);
                owner.setLong(1, newOwner); owner.setLong(2, groupId); owner.setLong(3, oldOwner);
                if (oldRole.executeUpdate()!=1 || newRole.executeUpdate()!=1 || owner.executeUpdate()!=1) throw new SQLException("Owner transfer invariant failed");
                connection.commit();
            } catch (SQLException exception) { rollback(connection, exception); throw exception; }
        }
    }
    @Override public void archive(long groupId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("UPDATE study_groups SET is_archived=1 WHERE id=?")) {
            statement.setLong(1, groupId); statement.executeUpdate();
        }
    }
    @Override public void deleteGroup(long groupId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("DELETE FROM study_groups WHERE id=?")) {
            statement.setLong(1, groupId); statement.executeUpdate();
        }
    }

    @Override public Deduplicated deduplicated(long sender, String clientMsgId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("SELECT m.*,u.full_name AS sender_name FROM messages m JOIN users u ON u.id=m.sender_id WHERE m.sender_id=? AND m.client_msg_id=?")) {
            statement.setLong(1, sender); statement.setString(2, clientMsgId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next() ? new Deduplicated(message(rows), rows.getString("request_hash")) : null; }
        }
    }
    @Override public ChatMessageDto insertMessage(Long groupId, long sender, Long recipient, String content, String clientMsgId, String requestHash, long now) throws SQLException {
        long id;
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("INSERT INTO messages(group_id,sender_id,recipient_id,content,created_at,client_msg_id,request_hash) VALUES(?,?,?,?,?,?,?) RETURNING id")) {
            nullable(statement, 1, groupId); statement.setLong(2, sender); nullable(statement, 3, recipient);
            statement.setString(4, content); statement.setLong(5, now); statement.setString(6, clientMsgId); statement.setString(7, requestHash);
            try (ResultSet rows = statement.executeQuery()) { if (!rows.next()) throw new SQLException("Missing message id"); id = rows.getLong(1); }
        }
        committed.accept(now);
        return message(id);
    }
    @Override public ChatMessageDto message(long messageId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("SELECT m.*,u.full_name AS sender_name FROM messages m JOIN users u ON u.id=m.sender_id WHERE m.id=?")) {
            statement.setLong(1, messageId); try (ResultSet rows = statement.executeQuery()) { return rows.next() ? message(rows) : null; }
        }
    }
    @Override public List<ChatMessageDto> history(long viewer, Long groupId, Long recipient, long beforeId, int limit) throws SQLException {
        String sql = groupId != null
                ? "SELECT m.*,u.full_name AS sender_name FROM messages m JOIN users u ON u.id=m.sender_id WHERE m.group_id=? AND m.id<? ORDER BY m.id DESC LIMIT ?"
                : "SELECT m.*,u.full_name AS sender_name FROM messages m JOIN users u ON u.id=m.sender_id WHERE m.group_id IS NULL AND ((m.sender_id=? AND m.recipient_id=?) OR (m.sender_id=? AND m.recipient_id=?)) AND m.id<? ORDER BY m.id DESC LIMIT ?";
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            if (groupId != null) { statement.setLong(1, groupId); statement.setLong(2, beforeId); statement.setInt(3, limit); }
            else { statement.setLong(1, viewer); statement.setLong(2, recipient); statement.setLong(3, recipient); statement.setLong(4, viewer); statement.setLong(5, beforeId); statement.setInt(6, limit); }
            try (ResultSet rows = statement.executeQuery()) {
                List<ChatMessageDto> result = new ArrayList<>(); while (rows.next()) result.add(message(rows)); Collections.reverse(result); return List.copyOf(result);
            }
        }
    }
    private ChatMessageDto message(ResultSet rows) throws SQLException {
        Long deleted = nullable(rows, "deleted_at");
        return new ChatMessageDto(rows.getLong("id"), nullable(rows, "group_id"), rows.getLong("sender_id"), rows.getString("sender_name"), nullable(rows, "recipient_id"), deleted == null ? rows.getString("content") : "", rows.getLong("created_at"), nullable(rows, "edited_at"), deleted, rows.getString("client_msg_id"));
    }
    @Override public ChatMessageDto edit(long id, String content, long now) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("UPDATE messages SET content=?,edited_at=? WHERE id=? AND deleted_at IS NULL")) {
            statement.setString(1, content); statement.setLong(2, now); statement.setLong(3, id); statement.executeUpdate();
        }
        return message(id);
    }
    @Override public ChatMessageDto deleteMessage(long id, long now) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("UPDATE messages SET deleted_at=? WHERE id=? AND deleted_at IS NULL")) {
            statement.setLong(1, now); statement.setLong(2, id); statement.executeUpdate();
        }
        return message(id);
    }
    @Override public long markRead(long groupId, long userId, long messageId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("UPDATE group_members SET last_read_message_id=MAX(last_read_message_id,?) WHERE group_id=? AND user_id=? RETURNING last_read_message_id")) {
            statement.setLong(1, messageId); statement.setLong(2, groupId); statement.setLong(3, userId);
            try (ResultSet rows = statement.executeQuery()) { if (!rows.next()) throw new SQLException("Membership disappeared"); return rows.getLong(1); }
        }
    }
    @Override public List<StudyResponses.Conversation> conversations(long userId) throws SQLException {
        try (Connection connection = database.openConnection(); PreparedStatement statement = connection.prepareStatement("WITH peers AS (SELECT DISTINCT CASE WHEN sender_id=? THEN recipient_id ELSE sender_id END AS peer_id FROM messages WHERE group_id IS NULL AND (sender_id=? OR recipient_id=?)), latest AS (SELECT p.peer_id,(SELECT MAX(m.id) FROM messages m WHERE m.group_id IS NULL AND ((m.sender_id=? AND m.recipient_id=p.peer_id) OR (m.sender_id=p.peer_id AND m.recipient_id=?))) AS message_id FROM peers p) SELECT u.id,u.username,u.full_name,m.id AS message_id,m.content,m.deleted_at,m.created_at FROM latest l JOIN users u ON u.id=l.peer_id JOIN messages m ON m.id=l.message_id WHERE EXISTS(SELECT 1 FROM group_members a JOIN group_members b ON a.group_id=b.group_id WHERE a.user_id=? AND b.user_id=u.id) ORDER BY m.id DESC LIMIT 500")) {
            for (int i=1;i<=6;i++) statement.setLong(i, userId);
            try (ResultSet rows = statement.executeQuery()) {
                List<StudyResponses.Conversation> list = new ArrayList<>();
                while (rows.next()) {
                    String text = nullable(rows, "deleted_at") == null ? rows.getString("content") : "Tin nhắn đã xóa";
                    if (text.length()>100) text=text.substring(0,100);
                    list.add(new StudyResponses.Conversation(rows.getLong("id"), rows.getString("username"), rows.getString("full_name"), rows.getLong("message_id"), text, rows.getLong("created_at"), false));
                }
                return List.copyOf(list);
            }
        }
    }
    private void nullable(PreparedStatement statement, int index, Long value) throws SQLException {
        if (value == null) statement.setNull(index, Types.BIGINT); else statement.setLong(index, value);
    }
    private Long nullable(ResultSet rows, String column) throws SQLException {
        long value = rows.getLong(column); return rows.wasNull() ? null : value;
    }
    private void rollback(Connection connection, SQLException original) {
        try { connection.rollback(); } catch (SQLException failure) { original.addSuppressed(failure); }
    }
}
