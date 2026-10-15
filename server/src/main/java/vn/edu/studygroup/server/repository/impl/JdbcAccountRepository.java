package vn.edu.studygroup.server.repository.impl;

import vn.edu.studygroup.common.dto.UserDto;
import vn.edu.studygroup.server.repository.*;
import java.sql.*;

/** Prepared JDBC statements for users and sessions; each connection is scoped. */
public final class JdbcAccountRepository implements AccountRepository {
    private final Database database;
    public JdbcAccountRepository(Database database) { this.database = database; }
    @Override public UserDto create(String username, String email, String fullName, String studentId, String hash, long now) throws SQLException {
        try (var connection = database.openConnection(); var statement = connection.prepareStatement(
                "INSERT INTO users(username,email,full_name,student_id,password_hash,created_at) VALUES(?,?,?,?,?,?) RETURNING id")) {
            statement.setString(1, username); statement.setString(2, email); statement.setString(3, fullName);
            statement.setString(4, studentId); statement.setString(5, hash); statement.setLong(6, now);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) throw new SQLException("Account insert returned no ID");
                return new UserDto(rows.getLong(1), username, email, fullName, studentId);
            }
        }
    }
    @Override public Account findUsername(String username) throws SQLException {
        try (var connection = database.openConnection(); var statement = connection.prepareStatement("SELECT * FROM users WHERE username=?")) {
            statement.setString(1, username);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? new Account(user(rows), rows.getString("password_hash"), rows.getInt("failed_attempts"), rows.getLong("locked_until")) : null;
            }
        }
    }
    @Override public boolean emailExists(String email) throws SQLException {
        try (var connection = database.openConnection(); var statement = connection.prepareStatement("SELECT 1 FROM users WHERE email=?")) {
            statement.setString(1, email); try (var rows = statement.executeQuery()) { return rows.next(); }
        }
    }
    @Override public void updateFailures(long id, int attempts, long lockedUntil) throws SQLException {
        try (var connection = database.openConnection(); var statement = connection.prepareStatement("UPDATE users SET failed_attempts=?, locked_until=? WHERE id=?")) {
            statement.setInt(1, attempts); statement.setLong(2, lockedUntil); statement.setLong(3, id); statement.executeUpdate();
        }
    }
    @Override public void createSession(String fingerprint, long userId, long now, long expiresAt) throws SQLException {
        try (var connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try (var cleanup = connection.prepareStatement("DELETE FROM sessions WHERE expires_at<=?");
                 var insert = connection.prepareStatement("INSERT INTO sessions(token,user_id,created_at,expires_at) VALUES(?,?,?,?)")) {
                cleanup.setLong(1, now); cleanup.executeUpdate();
                insert.setString(1, fingerprint); insert.setLong(2, userId); insert.setLong(3, now); insert.setLong(4, expiresAt);
                insert.executeUpdate(); connection.commit();
            } catch (SQLException exception) { connection.rollback(); throw exception; }
        }
    }
    @Override public StoredSession findSession(String fingerprint, long now) throws SQLException {
        try (var connection = database.openConnection(); var statement = connection.prepareStatement(
                "SELECT u.*, s.expires_at FROM sessions s JOIN users u ON u.id=s.user_id WHERE s.token=? AND s.expires_at>?")) {
            statement.setString(1, fingerprint); statement.setLong(2, now);
            try (var rows = statement.executeQuery()) { return rows.next() ? new StoredSession(user(rows), rows.getLong("expires_at")) : null; }
        }
    }
    @Override public void deleteSession(String fingerprint) throws SQLException {
        try (var connection = database.openConnection(); var statement = connection.prepareStatement("DELETE FROM sessions WHERE token=?")) {
            statement.setString(1, fingerprint); statement.executeUpdate();
        }
    }
    private UserDto user(ResultSet row) throws SQLException {
        return new UserDto(row.getLong("id"), row.getString("username"), row.getString("email"), row.getString("full_name"), row.getString("student_id"));
    }
}
