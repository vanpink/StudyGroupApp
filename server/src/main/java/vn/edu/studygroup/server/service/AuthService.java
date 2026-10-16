package vn.edu.studygroup.server.service;

import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.server.repository.AccountRepository;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.*;

/** Account validation, password lockout and seven-day durable sessions. */
public final class AuthService {
    public static final String INVALID_LOGIN = "Tên đăng nhập hoặc mật khẩu không đúng";
    private final AccountRepository accounts;
    private final PasswordHasher passwords;
    private final SessionTokens tokens = new SessionTokens();
    private final Clock clock;
    private final String dummyHash;
    private final Object[] loginLocks = new Object[64];
    public AuthService(AccountRepository accounts, PasswordHasher passwords, Clock clock) {
        this.accounts = accounts; this.passwords = passwords; this.clock = clock;
        char[] dummy = tokens.create().toCharArray();
        try { dummyHash = passwords.hash(dummy); } finally { Arrays.fill(dummy, '\0'); }
        Arrays.setAll(loginLocks, ignored -> new Object());
    }
    public UserDto register(RegisterRequest request) throws RequestException, SQLException {
        var normalized = new RegisterRequest(request.username(), trim(request.email()).toLowerCase(Locale.ROOT),
                trim(request.fullName()), trim(request.studentId()), request.password());
        Map<String, String> errors = AccountValidation.registration(normalized);
        if (!errors.isEmpty()) throw new RequestException(errors.size() == 1 && errors.containsKey("password")
                ? ErrorCode.WEAK_PASSWORD : ErrorCode.VALIDATION_FAILED, "Vui lòng kiểm tra thông tin đã nhập.", false, errors);
        if (accounts.findUsername(normalized.username()) != null) throw taken(ErrorCode.USERNAME_TAKEN, "username", "Tên đăng nhập đã được sử dụng.");
        if (accounts.emailExists(normalized.email())) throw taken(ErrorCode.EMAIL_TAKEN, "email", "Email đã được sử dụng.");
        String hash = passwords.hash(normalized.password());
        try { return accounts.create(normalized.username(), normalized.email(), normalized.fullName(), normalized.studentId(), hash, clock.millis()); }
        catch (SQLException exception) {
            // Resolve uniqueness races without exposing SQL or user input in a response/log.
            if (accounts.findUsername(normalized.username()) != null) throw taken(ErrorCode.USERNAME_TAKEN, "username", "Tên đăng nhập đã được sử dụng.");
            if (accounts.emailExists(normalized.email())) throw taken(ErrorCode.EMAIL_TAKEN, "email", "Email đã được sử dụng.");
            throw exception;
        }
    }
    public AuthResult login(LoginRequest request) throws RequestException, SQLException {
        if (request.username() == null || request.username().length() > 20 || request.password() == null || request.password().length > 128) throw invalid();
        String username = request.username().toLowerCase(Locale.ROOT);
        synchronized (loginLocks[Math.floorMod(username.hashCode(), loginLocks.length)]) {
            var account = accounts.findUsername(username);
            boolean matches = passwords.verify(request.password(), account == null ? dummyHash : account.passwordHash());
            long now = clock.millis();
            if (account == null) throw invalid();
            if (account.lockedUntil() > now) {
                // Wrong credentials always get the same code/message, even for locked accounts.
                if (!matches) throw invalid();
                throw new RequestException(ErrorCode.ACCOUNT_LOCKED, account.lockedUntil()==Long.MAX_VALUE
                        ? "Tài khoản đã bị quản trị viên khóa. Vui lòng liên hệ quản trị viên."
                        : "Tài khoản tạm khóa. Vui lòng thử lại sau 5 phút.", false);
            }
            if (!matches) {
                int attempts = (account.lockedUntil() != 0 ? 0 : account.failedAttempts()) + 1;
                accounts.updateFailures(account.user().id(), attempts, attempts >= 5 ? now + Duration.ofMinutes(5).toMillis() : 0);
                throw invalid();
            }
            accounts.updateFailures(account.user().id(), 0, 0);
            String token = tokens.create();
            long expires = now + Duration.ofDays(7).toMillis();
            accounts.createSession(SessionTokens.fingerprint(token), account.user().id(), now, expires);
            return new AuthResult(token, expires, account.user());
        }
    }
    public AuthResult resume(String token) throws RequestException, SQLException {
        if (!SessionTokens.valid(token)) throw expired();
        var stored = requireSession(SessionTokens.fingerprint(token));
        return new AuthResult(token, stored.expiresAt(), stored.user());
    }
    public AccountRepository.StoredSession requireSession(String fingerprint) throws RequestException, SQLException {
        var stored = accounts.findSession(fingerprint, clock.millis());
        if (stored == null) throw expired();
        return stored;
    }
    public void logout(String fingerprint) throws SQLException { accounts.deleteSession(fingerprint); }
    @FunctionalInterface public interface AccountAction { void run() throws SQLException; }
    /** Serializes local admin lock/revocation with login for the same account. */
    public void adminAccountAction(String username,AccountAction action) throws SQLException {
        synchronized(loginLocks[Math.floorMod(username.toLowerCase(Locale.ROOT).hashCode(),loginLocks.length)]) { action.run(); }
    }
    private String trim(String value) { return value == null ? "" : value.trim(); }
    private RequestException taken(ErrorCode code, String field, String detail) { return new RequestException(code, detail, false, Map.of(field, detail)); }
    private RequestException invalid() { return new RequestException(ErrorCode.INVALID_CREDENTIALS, INVALID_LOGIN, false); }
    private RequestException expired() { return new RequestException(ErrorCode.SESSION_EXPIRED, "Phiên đăng nhập đã hết hạn hoặc không còn hiệu lực.", false); }
}
