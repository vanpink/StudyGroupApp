package vn.edu.studygroup.server.repository.impl;

import java.sql.*;

/** Version 5 adds group resources without altering existing tables. */
public final class LearningMigration {
    private LearningMigration() { }
    public static void apply(Connection c) throws SQLException {
        String[] statements = {
            "CREATE TABLE documents(id INTEGER PRIMARY KEY AUTOINCREMENT, group_id INTEGER NOT NULL REFERENCES study_groups(id) ON DELETE CASCADE, uploader_id INTEGER NOT NULL REFERENCES users(id), name TEXT NOT NULL, size INTEGER NOT NULL CHECK(size>=0), sha256 TEXT NOT NULL, storage_key TEXT NOT NULL UNIQUE, created_at INTEGER NOT NULL)",
            "CREATE INDEX documents_group ON documents(group_id,id)",
            "CREATE TABLE schedules(id INTEGER PRIMARY KEY AUTOINCREMENT, group_id INTEGER NOT NULL REFERENCES study_groups(id) ON DELETE CASCADE, creator_id INTEGER NOT NULL REFERENCES users(id), title TEXT NOT NULL, starts_at INTEGER NOT NULL, ends_at INTEGER NOT NULL CHECK(ends_at>starts_at), location TEXT NOT NULL, notes TEXT NOT NULL, created_at INTEGER NOT NULL)",
            "CREATE INDEX schedules_group_time ON schedules(group_id,starts_at,id)",
            "CREATE TABLE tasks(id INTEGER PRIMARY KEY AUTOINCREMENT, group_id INTEGER NOT NULL REFERENCES study_groups(id) ON DELETE CASCADE, creator_id INTEGER NOT NULL REFERENCES users(id), title TEXT NOT NULL, description TEXT NOT NULL, assignee_id INTEGER REFERENCES users(id) ON DELETE SET NULL, due_at INTEGER NOT NULL, status TEXT NOT NULL CHECK(status IN ('TODO','IN_PROGRESS','DONE')), created_at INTEGER NOT NULL, revision INTEGER NOT NULL DEFAULT 1)",
            "CREATE INDEX tasks_group ON tasks(group_id,id)",
            "CREATE INDEX tasks_due ON tasks(status,due_at)",
            "CREATE TABLE notifications(id INTEGER PRIMARY KEY AUTOINCREMENT, group_id INTEGER NOT NULL REFERENCES study_groups(id) ON DELETE CASCADE, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, kind TEXT NOT NULL, title TEXT NOT NULL, entity_id INTEGER NOT NULL, dedup_key TEXT NOT NULL, created_at INTEGER NOT NULL, read_at INTEGER, UNIQUE(user_id,dedup_key))",
            "CREATE INDEX notifications_user ON notifications(user_id,id)",
            "CREATE INDEX notifications_unread ON notifications(user_id,read_at)"
        };
        for (String sql : statements) try (PreparedStatement s = c.prepareStatement(sql)) { s.execute(); }
    }
}
