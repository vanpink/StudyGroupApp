package vn.edu.studygroup.server.repository.impl;

import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.service.RequestException;
import java.sql.*;
import java.util.*;

/** Prepared-statement persistence for phase 5; permission checks share the mutation transaction. */
public final class JdbcLearningRepository {
    private final Database database;
    public JdbcLearningRepository(Database database) { this.database = database; }
    @FunctionalInterface public interface Work<T> { T run(Tx tx) throws SQLException, RequestException; }
    @FunctionalInterface private interface Row<T> { T map(ResultSet rs) throws SQLException; }
    public record Access(long ownerId, boolean archived) { }
    public record StoredDocument(Document document, String storageKey) { }

    public synchronized <T> T transaction(Work<T> work) throws SQLException, RequestException {
        try (Connection c = database.openConnection()) {
            try (PreparedStatement s = c.prepareStatement("BEGIN IMMEDIATE")) { s.execute(); }
            try {
                T value = work.run(new Tx(c));
                try (PreparedStatement s = c.prepareStatement("COMMIT")) { s.execute(); }
                return value;
            }
            catch (SQLException | RequestException | RuntimeException e) {
                try (PreparedStatement s = c.prepareStatement("ROLLBACK")) { s.execute(); }
                catch (SQLException failure) { e.addSuppressed(failure); }
                throw e;
            }
        }
    }
    /** A transaction-scoped API; the service owns validation and authorization decisions. */
    public static final class Tx {
        private final Connection c;
        private Tx(Connection c) { this.c = c; }
        private PreparedStatement prepare(String sql, Object... args) throws SQLException {
            PreparedStatement s = c.prepareStatement(sql);
            try { for (int i = 0; i < args.length; i++) s.setObject(i + 1, args[i]); return s; }
            catch (SQLException e) { s.close(); throw e; }
        }
        private int update(String sql, Object... args) throws SQLException {
            try (PreparedStatement s = prepare(sql, args)) { return s.executeUpdate(); }
        }
        private <T> List<T> rows(String sql, Row<T> row, Object... args) throws SQLException {
            try (PreparedStatement s = prepare(sql, args); ResultSet r = s.executeQuery()) {
                List<T> result = new ArrayList<>(); while (r.next()) result.add(row.map(r)); return List.copyOf(result);
            }
        }
        private long insertedId() throws SQLException { return rows("SELECT last_insert_rowid()", r -> r.getLong(1)).get(0); }
        private static <T> T first(List<T> rows) { return rows.isEmpty() ? null : rows.get(0); }
        private static Long nullable(ResultSet r, String column) throws SQLException {
            long value = r.getLong(column); return r.wasNull() ? null : value;
        }
        public Access access(long group, long user) throws SQLException {
            return first(rows("SELECT g.owner_id,g.is_archived FROM study_groups g JOIN group_members m ON m.group_id=g.id WHERE g.id=? AND m.user_id=?",
                    r -> new Access(r.getLong(1), r.getBoolean(2)), group, user));
        }
        public List<Long> members(long group) throws SQLException {
            return rows("SELECT user_id FROM group_members WHERE group_id=? ORDER BY user_id", r -> r.getLong(1), group);
        }
        private static Document documentRow(ResultSet r) throws SQLException {
            return new Document(r.getLong("id"), r.getLong("group_id"), r.getString("name"), r.getLong("uploader_id"),
                    r.getString("full_name"), r.getLong("size"), r.getString("sha256"), r.getLong("created_at"));
        }
        public List<Document> documents(long group, long before) throws SQLException {
            return rows("SELECT d.*,u.full_name FROM documents d JOIN users u ON u.id=d.uploader_id WHERE d.group_id=? AND d.id<? ORDER BY d.id DESC LIMIT 21",
                    Tx::documentRow, group, cursor(before));
        }
        public StoredDocument document(long group, long id) throws SQLException {
            return first(rows("SELECT d.*,u.full_name FROM documents d JOIN users u ON u.id=d.uploader_id WHERE d.group_id=? AND d.id=?",
                    r -> new StoredDocument(documentRow(r), r.getString("storage_key")), group, id));
        }
        public Document addDocument(long group, long user, String name, long size, String hash, String key, long now) throws SQLException {
            update("INSERT INTO documents(group_id,uploader_id,name,size,sha256,storage_key,created_at) VALUES(?,?,?,?,?,?,?)",
                    group, user, name, size, hash, key, now);
            return document(group, insertedId()).document();
        }
        public void deleteDocument(long group, long id) throws SQLException {
            update("DELETE FROM documents WHERE group_id=? AND id=?", group, id);
        }
        public boolean storageExists(String key) throws SQLException {
            return !rows("SELECT 1 FROM documents WHERE storage_key=?", r -> r.getInt(1), key).isEmpty();
        }
        private static Schedule scheduleRow(ResultSet r) throws SQLException {
            return new Schedule(r.getLong("id"), r.getLong("group_id"), r.getLong("creator_id"), r.getString("title"),
                    r.getLong("starts_at"), r.getLong("ends_at"), r.getString("location"), r.getString("notes"), r.getLong("created_at"));
        }
        public List<Schedule> schedules(ScheduleQuery q) throws SQLException {
            return rows("SELECT * FROM schedules WHERE group_id=? AND starts_at>=? AND starts_at<? AND id<? ORDER BY id DESC LIMIT 21",
                    Tx::scheduleRow, q.groupId(), q.from(), q.to(), cursor(q.beforeId()));
        }
        public Schedule schedule(long group, long id) throws SQLException {
            return first(rows("SELECT * FROM schedules WHERE group_id=? AND id=?", Tx::scheduleRow, group, id));
        }
        public Schedule saveSchedule(long user, ScheduleSave q, long now) throws SQLException {
            long id = q.id();
            if (id == 0) {
                update("INSERT INTO schedules(group_id,creator_id,title,starts_at,ends_at,location,notes,created_at) VALUES(?,?,?,?,?,?,?,?)",
                        q.groupId(), user, q.title(), q.startsAt(), q.endsAt(), q.location(), q.notes(), now);
                id = insertedId();
            } else update("UPDATE schedules SET title=?,starts_at=?,ends_at=?,location=?,notes=? WHERE group_id=? AND id=?",
                    q.title(), q.startsAt(), q.endsAt(), q.location(), q.notes(), q.groupId(), id);
            return schedule(q.groupId(), id);
        }
        public void deleteSchedule(long group, long id) throws SQLException {
            update("DELETE FROM schedules WHERE group_id=? AND id=?", group, id);
        }
        private static Task taskRow(ResultSet r) throws SQLException {
            return new Task(r.getLong("id"), r.getLong("group_id"), r.getLong("creator_id"), r.getString("title"),
                    r.getString("description"), nullable(r,"assignee_id"), r.getString("full_name"), r.getLong("due_at"),
                    TaskStatus.valueOf(r.getString("status")), r.getLong("created_at"), r.getLong("revision"));
        }
        public List<Task> tasks(TaskQuery q) throws SQLException {
            String status = q.status() == null ? null : q.status().name();
            return rows("SELECT t.*,u.full_name FROM tasks t LEFT JOIN users u ON u.id=t.assignee_id WHERE t.group_id=? AND (? IS NULL OR t.status=?) AND (? IS NULL OR t.assignee_id=?) AND t.id<? ORDER BY t.id DESC LIMIT 21",
                    Tx::taskRow, q.groupId(), status, status, q.assigneeId(), q.assigneeId(), cursor(q.beforeId()));
        }
        public Task task(long group, long id) throws SQLException {
            return first(rows("SELECT t.*,u.full_name FROM tasks t LEFT JOIN users u ON u.id=t.assignee_id WHERE t.group_id=? AND t.id=?",
                    Tx::taskRow, group, id));
        }
        public Task saveTask(long user, TaskSave q, long now) throws SQLException {
            long id = q.id();
            if (id == 0) {
                update("INSERT INTO tasks(group_id,creator_id,title,description,assignee_id,due_at,status,created_at) VALUES(?,?,?,?,?,?,?,?)",
                        q.groupId(), user, q.title(), q.description(), q.assigneeId(), q.dueAt(), q.status().name(), now);
                id = insertedId();
            } else update("UPDATE tasks SET title=?,description=?,assignee_id=?,due_at=?,status=?,revision=revision+1 WHERE group_id=? AND id=?",
                    q.title(), q.description(), q.assigneeId(), q.dueAt(), q.status().name(), q.groupId(), id);
            return task(q.groupId(), id);
        }
        public void deleteTask(long group, long id) throws SQLException {
            update("DELETE FROM tasks WHERE group_id=? AND id=?", group, id);
        }
        public boolean notify(long group, long user, String kind, String title, long entity, String key, long now) throws SQLException {
            return update("INSERT OR IGNORE INTO notifications(group_id,user_id,kind,title,entity_id,dedup_key,created_at) SELECT ?,?,?,?,?,?,? WHERE EXISTS(SELECT 1 FROM group_members WHERE group_id=? AND user_id=?)",
                    group, user, kind, title, entity, key, now, group, user) == 1;
        }
        private static Notification notificationRow(ResultSet r) throws SQLException {
            return new Notification(r.getLong("id"), r.getLong("group_id"), r.getString("kind"), r.getString("title"),
                    r.getLong("entity_id"), r.getLong("created_at"), nullable(r,"read_at"));
        }
        public List<Notification> notifications(long user, long before) throws SQLException {
            return rows("SELECT n.* FROM notifications n JOIN group_members m ON m.group_id=n.group_id AND m.user_id=n.user_id WHERE n.user_id=? AND n.id<? ORDER BY n.id DESC LIMIT 21",
                    Tx::notificationRow, user, cursor(before));
        }
        public long unread(long user) throws SQLException {
            return rows("SELECT COUNT(*) FROM notifications n JOIN group_members m ON m.group_id=n.group_id AND m.user_id=n.user_id WHERE n.user_id=? AND n.read_at IS NULL",
                    r -> r.getLong(1), user).get(0);
        }
        public void readNotification(long user, long id, long now) throws SQLException {
            update("UPDATE notifications SET read_at=COALESCE(read_at,?) WHERE user_id=? AND id=? AND EXISTS(SELECT 1 FROM group_members m WHERE m.group_id=notifications.group_id AND m.user_id=?)",
                    now, user, id, user);
        }
        public List<Task> due(long now) throws SQLException {
            return rows("SELECT t.*,u.full_name FROM tasks t JOIN users u ON u.id=t.assignee_id JOIN group_members m ON m.group_id=t.group_id AND m.user_id=t.assignee_id JOIN study_groups g ON g.id=t.group_id WHERE t.status<>'DONE' AND g.is_archived=0 AND t.due_at>? AND t.due_at<=? AND NOT EXISTS(SELECT 1 FROM notifications n WHERE n.user_id=t.assignee_id AND n.dedup_key=('due:'||t.id||':'||t.due_at||':'||t.assignee_id||':'||CASE WHEN t.due_at<=? THEN '1h' ELSE '24h' END)) ORDER BY t.due_at LIMIT 200",
                    Tx::taskRow, now, now + 86400000L, now + 3600000L);
        }
        public long documentCount() throws SQLException { return rows("SELECT COUNT(*) FROM documents", r -> r.getLong(1)).get(0); }
        public long taskCount() throws SQLException { return rows("SELECT COUNT(*) FROM tasks", r -> r.getLong(1)).get(0); }
        private static long cursor(long value) { return value == 0 ? Long.MAX_VALUE : value; }
    }
}

