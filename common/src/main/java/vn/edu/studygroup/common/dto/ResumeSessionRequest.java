package vn.edu.studygroup.common.dto;

/** Bearer token request; excluded from diagnostic strings. */
public record ResumeSessionRequest(String token) {
    @Override public String toString() { return "ResumeSessionRequest[redacted]"; }
}
