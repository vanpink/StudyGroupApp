package vn.edu.studygroup.server.repository.impl;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Version 6 adds quiz banks and group duel history without changing existing tables. */
public final class DuelMigration {
    private DuelMigration() { }

    public static void apply(Connection connection) throws SQLException {
        String[] statements = {
            "CREATE TABLE quiz_sets(id INTEGER PRIMARY KEY AUTOINCREMENT, owner_id INTEGER NOT NULL REFERENCES users(id), group_id INTEGER REFERENCES study_groups(id) ON DELETE CASCADE, scope TEXT NOT NULL CHECK(scope IN ('GROUP_BANK','PUBLIC_BANK')), subject TEXT NOT NULL CHECK(length(subject) BETWEEN 1 AND 80), title TEXT NOT NULL CHECK(length(title) BETWEEN 1 AND 120), description TEXT NOT NULL CHECK(length(description)<=1000), created_at INTEGER NOT NULL, CHECK((scope='PUBLIC_BANK' AND group_id IS NULL) OR (scope='GROUP_BANK' AND group_id IS NOT NULL)))",
            "CREATE INDEX quiz_sets_public_search ON quiz_sets(scope,subject,id)",
            "CREATE INDEX quiz_sets_group_search ON quiz_sets(group_id,subject,id)",
            "CREATE TABLE quiz_questions(id INTEGER PRIMARY KEY AUTOINCREMENT, quiz_id INTEGER NOT NULL REFERENCES quiz_sets(id) ON DELETE CASCADE, position INTEGER NOT NULL CHECK(position>=0), prompt TEXT NOT NULL CHECK(length(prompt) BETWEEN 1 AND 1000), UNIQUE(quiz_id,position))",
            "CREATE TABLE quiz_options(question_id INTEGER NOT NULL REFERENCES quiz_questions(id) ON DELETE CASCADE, option_key TEXT NOT NULL CHECK(option_key IN ('A','B','C','D')), option_text TEXT NOT NULL CHECK(length(option_text) BETWEEN 1 AND 500), is_correct INTEGER NOT NULL CHECK(is_correct IN (0,1)), PRIMARY KEY(question_id,option_key))",
            "CREATE INDEX quiz_questions_quiz ON quiz_questions(quiz_id,position)",
            "CREATE TABLE duel_rooms(id INTEGER PRIMARY KEY AUTOINCREMENT, room_code TEXT NOT NULL UNIQUE, group_id INTEGER NOT NULL REFERENCES study_groups(id) ON DELETE CASCADE, quiz_id INTEGER NOT NULL REFERENCES quiz_sets(id), creator_id INTEGER NOT NULL REFERENCES users(id), status TEXT NOT NULL CHECK(status IN ('WAITING','RUNNING','FINISHED')), question_seconds INTEGER NOT NULL CHECK(question_seconds BETWEEN 15 AND 120), created_at INTEGER NOT NULL, started_at INTEGER, finished_at INTEGER)",
            "CREATE INDEX duel_rooms_group ON duel_rooms(group_id,id)",
            "CREATE TABLE duel_participants(room_id INTEGER NOT NULL REFERENCES duel_rooms(id) ON DELETE CASCADE, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, joined_at INTEGER NOT NULL, score INTEGER NOT NULL DEFAULT 0 CHECK(score>=0), correct_count INTEGER NOT NULL DEFAULT 0 CHECK(correct_count>=0), answered_count INTEGER NOT NULL DEFAULT 0 CHECK(answered_count>=0), finished_at INTEGER, PRIMARY KEY(room_id,user_id))",
            "CREATE INDEX duel_participants_user ON duel_participants(user_id,room_id)",
            "CREATE TABLE duel_answers(room_id INTEGER NOT NULL REFERENCES duel_rooms(id) ON DELETE CASCADE, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, question_id INTEGER NOT NULL REFERENCES quiz_questions(id) ON DELETE CASCADE, selected_options TEXT NOT NULL, is_correct INTEGER NOT NULL CHECK(is_correct IN (0,1)), response_ms INTEGER NOT NULL CHECK(response_ms>=0), points INTEGER NOT NULL CHECK(points>=0), PRIMARY KEY(room_id,user_id,question_id))"
        };
        try (Statement statement = connection.createStatement()) {
            for (String sql : statements) statement.execute(sql);
        }
    }
}
