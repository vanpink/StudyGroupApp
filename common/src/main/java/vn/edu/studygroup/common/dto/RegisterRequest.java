package vn.edu.studygroup.common.dto;

import java.util.Arrays;

/** Registration data; owns the supplied password buffer. */
public record RegisterRequest(String username, String email, String fullName, String studentId,
                              char[] password) implements AutoCloseable {
    @Override public void close() { if (password != null) Arrays.fill(password, '\0'); }
    @Override public String toString() { return "RegisterRequest[redacted]"; }
}
