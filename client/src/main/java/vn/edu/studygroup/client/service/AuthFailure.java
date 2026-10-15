package vn.edu.studygroup.client.service;

import vn.edu.studygroup.common.error.ErrorCode;
import java.io.IOException;
import java.util.Map;

/** Public server error with optional per-field feedback. */
public final class AuthFailure extends IOException {
    private final ErrorCode code;
    private final Map<String, String> fields;
    public AuthFailure(ErrorCode code, String message, Map<String, String> fields) {
        super(message); this.code = code; this.fields = Map.copyOf(fields);
    }
    public ErrorCode code() { return code; }
    public Map<String, String> fields() { return fields; }
}
