package vn.edu.studygroup.server.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;

/** Opens SQLite connections and applies ordered, transactional schema migrations. */
public final class Database {
    public static final int SCHEMA_VERSION = 6;
    private static final Logger LOG = LoggerFactory.getLogger(Database.class);
    private final Path file;
    private final String url;

    public Database(Path file) throws IOException, SQLException {
        this.file = file.toAbsolutePath().normalize();
        Files.createDirectories(this.file.getParent());
        url = "jdbc:sqlite:" + this.file;
        migrate();
    }

    public Connection openConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try {
            execute(connection, "PRAGMA busy_timeout=5000");
            execute(connection, "PRAGMA foreign_keys=ON");
            return connection;
        } catch (SQLException exception) {
            try { connection.close(); } catch (SQLException closeFailure) { exception.addSuppressed(closeFailure); }
            throw exception;
        }
    }

    private void migrate() throws SQLException {
        try (Connection connection = openConnection()) {
            execute(connection, "PRAGMA journal_mode=WAL");
            connection.setAutoCommit(false);
            try {
                execute(connection, "CREATE TABLE IF NOT EXISTS schema_version (version INTEGER PRIMARY KEY, applied_at TEXT NOT NULL)");
                int version = 0;
                try (PreparedStatement statement = connection.prepareStatement("SELECT version FROM schema_version ORDER BY version");
                     ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        if (rows.getInt(1) != ++version) throw new SQLException("Non-contiguous schema_version history");
                    }
                }
                if (version > SCHEMA_VERSION) throw new SQLException("Database schema is newer than this server");
                for (int next = version + 1; next <= SCHEMA_VERSION; next++) {
                    if (next == 1) migrateBase(connection);
                    if (next == 2) migrateCourseDetails(connection);
                    if (next == 3) migrateAccounts(connection);
                    if (next == 4) migrateCollaboration(connection);
                    if (next == 5) vn.edu.studygroup.server.repository.impl.LearningMigration.apply(connection);
                    if (next == 6) vn.edu.studygroup.server.repository.impl.DuelMigration.apply(connection);
                    try (PreparedStatement insert = connection.prepareStatement("INSERT INTO schema_version(version, applied_at) VALUES (?, ?)")) {
                        insert.setInt(1, next);
                        insert.setString(2, java.time.Instant.now().toString());
                        insert.executeUpdate();
                    }
                }
                connection.commit();
                LOG.info("Database ready: {} (schema {})", file, SCHEMA_VERSION);
            } catch (SQLException exception) {
                try { connection.rollback(); } catch (SQLException rollbackFailure) { exception.addSuppressed(rollbackFailure); }
                throw exception;
            }
        }
    }

    private void migrateBase(Connection connection) throws SQLException {
        execute(connection, "CREATE TABLE IF NOT EXISTS messages (id INTEGER PRIMARY KEY AUTOINCREMENT, sender TEXT NOT NULL, content TEXT NOT NULL, created_at TEXT NOT NULL)");
        addColumn(connection, "PRAGMA table_info(messages)", "channel", "ALTER TABLE messages ADD COLUMN channel TEXT NOT NULL DEFAULT 'Chung'");
        execute(connection, "CREATE TABLE IF NOT EXISTS channels (name TEXT PRIMARY KEY)");
        execute(connection, "INSERT OR IGNORE INTO channels(name) VALUES ('Chung')");
        execute(connection, "CREATE TABLE IF NOT EXISTS reviews (channel TEXT NOT NULL, reviewer TEXT NOT NULL, stars INTEGER NOT NULL CHECK(stars BETWEEN 1 AND 5), comment TEXT NOT NULL, created_at TEXT NOT NULL, PRIMARY KEY(channel, reviewer))");
        execute(connection, "CREATE INDEX IF NOT EXISTS messages_channel_id ON messages(channel, id)");
    }

    private void migrateCourseDetails(Connection connection) throws SQLException {
        addColumn(connection, "PRAGMA table_info(channels)", "course_name", "ALTER TABLE channels ADD COLUMN course_name TEXT NOT NULL DEFAULT ''");
        addColumn(connection, "PRAGMA table_info(channels)", "class_name", "ALTER TABLE channels ADD COLUMN class_name TEXT NOT NULL DEFAULT ''");
        addColumn(connection, "PRAGMA table_info(channels)", "lecturer", "ALTER TABLE channels ADD COLUMN lecturer TEXT NOT NULL DEFAULT ''");
        addColumn(connection, "PRAGMA table_info(channels)", "school", "ALTER TABLE channels ADD COLUMN school TEXT NOT NULL DEFAULT ''");
        execute(connection, "UPDATE channels SET course_name=name WHERE course_name=''");
        execute(connection, "CREATE UNIQUE INDEX IF NOT EXISTS course_identity ON channels(course_name, class_name, lecturer, school)");
    }

    private void migrateAccounts(Connection connection) throws SQLException {
        execute(connection, "CREATE TABLE users (id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL COLLATE NOCASE UNIQUE, email TEXT NOT NULL UNIQUE, full_name TEXT NOT NULL, student_id TEXT NOT NULL DEFAULT '', password_hash TEXT NOT NULL, created_at INTEGER NOT NULL, failed_attempts INTEGER NOT NULL DEFAULT 0, locked_until INTEGER NOT NULL DEFAULT 0)");
        // token contains a SHA-256 fingerprint, never the bearer credential itself.
        execute(connection, "CREATE TABLE sessions (token TEXT PRIMARY KEY, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, created_at INTEGER NOT NULL, expires_at INTEGER NOT NULL)");
        execute(connection, "CREATE INDEX sessions_expiry ON sessions(expires_at)");
        execute(connection, "CREATE INDEX sessions_user ON sessions(user_id)");
    }

    private void migrateCollaboration(Connection connection) throws SQLException {
        // Existing course discussions retain their IDs and contents under an explicit legacy name.
        execute(connection, "ALTER TABLE messages RENAME TO legacy_messages");
        execute(connection, "CREATE TABLE study_groups (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL CHECK(length(name) BETWEEN 3 AND 50), description TEXT NOT NULL DEFAULT '' CHECK(length(description)<=300), course_code TEXT, invite_code TEXT NOT NULL UNIQUE CHECK(length(invite_code)=8), owner_id INTEGER NOT NULL REFERENCES users(id), created_at INTEGER NOT NULL, is_archived INTEGER NOT NULL DEFAULT 0 CHECK(is_archived IN (0,1)))");
        execute(connection, "CREATE TABLE group_members (group_id INTEGER NOT NULL REFERENCES study_groups(id) ON DELETE CASCADE, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, role TEXT NOT NULL CHECK(role IN ('OWNER','MEMBER')), joined_at INTEGER NOT NULL, last_read_message_id INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(group_id,user_id))");
        execute(connection, "CREATE UNIQUE INDEX one_group_owner ON group_members(group_id) WHERE role='OWNER'");
        execute(connection, "CREATE INDEX group_members_user ON group_members(user_id)");
        execute(connection, "CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, group_id INTEGER REFERENCES study_groups(id) ON DELETE CASCADE, sender_id INTEGER NOT NULL REFERENCES users(id), recipient_id INTEGER REFERENCES users(id), content TEXT NOT NULL CHECK(length(content) BETWEEN 1 AND 2000), created_at INTEGER NOT NULL, edited_at INTEGER, deleted_at INTEGER, client_msg_id TEXT NOT NULL CHECK(length(client_msg_id) BETWEEN 1 AND 128), request_hash TEXT NOT NULL, CHECK((group_id IS NOT NULL AND recipient_id IS NULL) OR (group_id IS NULL AND recipient_id IS NOT NULL)), CHECK(recipient_id IS NULL OR sender_id<>recipient_id), UNIQUE(sender_id,client_msg_id))");
        execute(connection, "CREATE INDEX messages_group_id ON messages(group_id,id)");
        execute(connection, "CREATE INDEX messages_sender_recipient_id ON messages(sender_id,recipient_id,id)");
    }

    private void execute(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) { statement.execute(); }
    }

    // Complete SQL strings below are fixed migration constants, never assembled identifiers.
    private void addColumn(Connection connection, String inspectionSql, String column, String alterSql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(inspectionSql);
             ResultSet columns = statement.executeQuery()) {
            while (columns.next()) if (columns.getString("name").equals(column)) return;
        }
        execute(connection, alterSql);
    }

    public Path getFile() { return file; }
}
