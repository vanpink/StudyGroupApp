package vn.edu.studygroup.server.repository;

import vn.edu.studygroup.common.dto.UserDto;
import java.sql.SQLException;

/** Account and durable session storage contract. */
public interface AccountRepository {
    record Account(UserDto user, String passwordHash, int failedAttempts, long lockedUntil) {
        @Override public String toString() { return "Account[redacted]"; }
    }
    record StoredSession(UserDto user, long expiresAt) { }
    UserDto create(String username, String email, String fullName, String studentId, String hash, long now) throws SQLException;
    Account findUsername(String username) throws SQLException;
    boolean emailExists(String email) throws SQLException;
    void updateFailures(long id, int attempts, long lockedUntil) throws SQLException;
    void createSession(String fingerprint, long userId, long now, long expiresAt) throws SQLException;
    StoredSession findSession(String fingerprint, long now) throws SQLException;
    void deleteSession(String fingerprint) throws SQLException;
}
