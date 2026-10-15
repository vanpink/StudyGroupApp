package vn.edu.studygroup.client.session;

import vn.edu.studygroup.common.dto.AuthResult;

/** In-memory account session; only the controller mutates it on the EDT. */
public final class CurrentSession {
    private AuthResult value;
    public AuthResult get() { return value; }
    public void set(AuthResult result) { value = result; }
    public void clear() { value = null; }
}
