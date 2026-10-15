package vn.edu.studygroup.common.dto;

/** Successful login/resume; expiresAt is Unix milliseconds. */
public record AuthResult(String token, long expiresAt, UserDto user) {
    @Override public String toString() { return "AuthResult[redacted]"; }
}
