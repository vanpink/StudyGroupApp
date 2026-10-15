package vn.edu.studygroup.server;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.repository.impl.JdbcAccountRepository;
import vn.edu.studygroup.server.service.*;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {
    @TempDir Path directory;
    private Database database;
    private JdbcAccountRepository repository;
    private AuthService service;
    private final MutableClock clock = new MutableClock();
    @BeforeEach void setup() throws Exception {
        database = new Database(directory.resolve("accounts.db"));
        repository = new JdbcAccountRepository(database);
        service = new AuthService(repository, new PasswordHasher(), clock);
    }
    private UserDto register(String username, String email, String password) throws Exception {
        try (var request = new RegisterRequest(username, email, "Nguyễn An", "SV001", password.toCharArray())) { return service.register(request); }
    }
    private AuthResult login(String username, String password) throws Exception {
        try (var request = new LoginRequest(username, password.toCharArray())) { return service.login(request); }
    }
    @Test void registersAndHashesEachPasswordWithRandomSalt() throws Exception {
        register("student1", "AN@example.com", "Learning123");
        register("student2", "binh@example.com", "Learning123");
        var first = repository.findUsername("STUDENT1");
        var second = repository.findUsername("student2");
        assertEquals("an@example.com", first.user().email());
        assertNotEquals(first.passwordHash(), second.passwordHash());
        String[] hash = first.passwordHash().split("\\$");
        assertTrue(Integer.parseInt(hash[1]) >= 120000);
        assertEquals(16, Base64.getDecoder().decode(hash[2]).length);
        assertFalse(first.passwordHash().contains("Learning123"));
        assertTrue(new PasswordHasher().verify("Learning123".toCharArray(), first.passwordHash()));
    }
    @Test void rejectsDuplicateUsernameCaseAndNormalizedEmail() throws Exception {
        register("student1", "an@example.com", "Learning123");
        assertEquals(ErrorCode.USERNAME_TAKEN, assertThrows(RequestException.class,
                () -> register("STUDENT1", "second@example.com", "Learning123")).code());
        assertEquals(ErrorCode.EMAIL_TAKEN, assertThrows(RequestException.class,
                () -> register("student2", " AN@EXAMPLE.COM ", "Learning123")).code());
    }
    @Test void validatesEveryRegistrationFieldOnServer() throws Exception {
        for (String weak : List.of("short1", "12345678", "abcdefgh")) {
            var exception = assertThrows(RequestException.class, () -> register("student1", "an@example.com", weak));
            assertEquals(ErrorCode.WEAK_PASSWORD, exception.code());
            assertTrue(exception.fields().containsKey("password"));
        }
        try (var request = new RegisterRequest("a!", "bad@", " ", "x".repeat(33), "Learning123".toCharArray())) {
            var exception = assertThrows(RequestException.class, () -> service.register(request));
            assertEquals(ErrorCode.VALIDATION_FAILED, exception.code());
            assertEquals(Set.of("username", "email", "fullName", "studentId"), exception.fields().keySet());
        }
    }
    @Test void loginWrongCredentialsNeverRevealAccountExistence() throws Exception {
        register("student1", "an@example.com", "Learning123");
        var existing = assertThrows(RequestException.class, () -> login("student1", "incorrect1"));
        var missing = assertThrows(RequestException.class, () -> login("unknown1", "incorrect1"));
        assertEquals(ErrorCode.INVALID_CREDENTIALS, existing.code());
        assertEquals(existing.code(), missing.code());
        assertEquals(AuthService.INVALID_LOGIN, existing.getMessage());
        assertEquals(existing.getMessage(), missing.getMessage());
        assertNotNull(login("STUDENT1", "Learning123").token());
        assertEquals(0, repository.findUsername("student1").failedAttempts());
    }
    @Test void fiveFailuresLockForFiveMinutesAndPersistAcrossServiceRestart() throws Exception {
        register("student1", "an@example.com", "Learning123");
        for (int i = 0; i < 5; i++) assertEquals(ErrorCode.INVALID_CREDENTIALS,
                assertThrows(RequestException.class, () -> login("student1", "incorrect1")).code());
        assertEquals(clock.millis() + Duration.ofMinutes(5).toMillis(), repository.findUsername("student1").lockedUntil());
        service = new AuthService(repository, new PasswordHasher(), clock);
        assertEquals(ErrorCode.ACCOUNT_LOCKED, assertThrows(RequestException.class, () -> login("student1", "Learning123")).code());
        assertEquals(ErrorCode.INVALID_CREDENTIALS, assertThrows(RequestException.class, () -> login("student1", "incorrect1")).code());
        clock.advance(Duration.ofMinutes(5));
        assertNotNull(login("student1", "Learning123"));
        assertEquals(0, repository.findUsername("student1").lockedUntil());
    }
    @Test void concurrentFailuresCannotLoseLockoutUpdates() throws Exception {
        register("student1", "an@example.com", "Learning123");
        ExecutorService workers = Executors.newFixedThreadPool(5);
        try {
            List<Callable<ErrorCode>> attempts = new ArrayList<>();
            for (int i = 0; i < 5; i++) attempts.add(() -> {
                try { login("STUDENT1", "incorrect1"); return null; } catch (RequestException e) { return e.code(); }
            });
            for (var result : workers.invokeAll(attempts)) assertEquals(ErrorCode.INVALID_CREDENTIALS, result.get());
            assertEquals(5, repository.findUsername("student1").failedAttempts());
        } finally { workers.shutdownNow(); }
    }
    @Test void tokenResumesAfterRestartExpiresAtSevenDaysAndLogoutRevokes() throws Exception {
        var user = register("student1", "an@example.com", "Learning123");
        var auth = login("student1", "Learning123");
        assertEquals(32, Base64.getUrlDecoder().decode(auth.token()).length);
        assertEquals(clock.millis() + Duration.ofDays(7).toMillis(), auth.expiresAt());
        try (var connection = database.openConnection(); var statement = connection.createStatement(); var rows = statement.executeQuery("SELECT token FROM sessions")) {
            assertTrue(rows.next()); assertNotEquals(auth.token(), rows.getString(1));
            assertEquals(SessionTokens.fingerprint(auth.token()), rows.getString(1));
        }
        var restarted = new AuthService(new JdbcAccountRepository(new Database(database.getFile())), new PasswordHasher(), clock);
        assertEquals(user, restarted.resume(auth.token()).user());
        clock.advance(Duration.ofDays(7));
        assertEquals(ErrorCode.SESSION_EXPIRED, assertThrows(RequestException.class, () -> restarted.resume(auth.token())).code());
        var another = login("student1", "Learning123");
        service.logout(SessionTokens.fingerprint(another.token()));
        assertEquals(ErrorCode.SESSION_EXPIRED, assertThrows(RequestException.class, () -> service.resume(another.token())).code());
    }
    @Test void rateLimitsAreIndependentByIpAndOperationAndRecoverAfterWindow() {
        var login = new IpRateLimiter(2, clock);
        var register = new IpRateLimiter(1, clock);
        assertTrue(login.allow("127.0.0.1")); assertTrue(login.allow("127.0.0.1"));
        assertFalse(login.allow("127.0.0.1")); assertTrue(login.allow("127.0.0.2"));
        assertTrue(register.allow("127.0.0.1")); assertFalse(register.allow("127.0.0.1"));
        clock.advance(Duration.ofMinutes(1)); assertTrue(login.allow("127.0.0.1")); assertTrue(register.allow("127.0.0.1"));
    }
    private static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-10-09T00:00:00Z");
        void advance(Duration duration) { now = now.plus(duration); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
