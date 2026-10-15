package vn.edu.studygroup.server.service;

import vn.edu.studygroup.common.error.ErrorCode;

/** A validated request failed; controls the public error and whether to close its session. */
public final class RequestException extends Exception {
    private final ErrorCode code;
    private final boolean closeConnection;
    private final java.util.Map<String, String> fields;
    public RequestException(ErrorCode code, String message, boolean closeConnection) {
        this(code, message, closeConnection, java.util.Map.of());
    }
    public RequestException(ErrorCode code, String message, boolean closeConnection, java.util.Map<String, String> fields) {
        super(message); this.code = code; this.closeConnection = closeConnection; this.fields = java.util.Map.copyOf(fields);
    }
    public ErrorCode code() { return code; }
    public boolean closeConnection() { return closeConnection; }
    public java.util.Map<String, String> fields() { return fields; }
}
