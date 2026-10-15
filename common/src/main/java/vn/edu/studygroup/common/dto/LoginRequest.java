package vn.edu.studygroup.common.dto;

import java.util.Arrays;

/** Owns the supplied password buffer; close immediately after processing/sending. */
public record LoginRequest(String username, char[] password) implements AutoCloseable {
    @Override public void close() { if (password != null) Arrays.fill(password, '\0'); }
    @Override public String toString() { return "LoginRequest[redacted]"; }
}
