package vn.edu.studygroup.server.handler;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.LoggerFactory;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.common.protocol.message.*;
import vn.edu.studygroup.server.service.*;
import vn.edu.studygroup.server.session.ClientSession;
import java.sql.SQLException;

/** Maps validated auth payloads to the account service; never logs request contents. */
public final class AuthHandler implements MessageHandler {
    private final AuthService service;
    public AuthHandler(AuthService service) { this.service = service; }
    @Override public Message handle(Message request, ClientSession session) throws RequestException {
        try {
            if (!request.type().equals("LOGOUT") && session.tokenFingerprint() != null)
                throw new RequestException(ErrorCode.BAD_REQUEST, "Vui lòng đăng xuất trước khi đổi tài khoản.", false);
            return switch (request.type()) {
                case "REGISTER" -> {
                    try (RegisterRequest data = AuthJson.register(request.payload())) {
                        yield request.reply(MessageType.REGISTER_OK, AuthJson.write(service.register(data)));
                    }
                }
                case "LOGIN" -> {
                    try (LoginRequest data = AuthJson.login(request.payload())) {
                        yield signedIn(request, session, service.login(data));
                    }
                }
                case "RESUME_SESSION" -> signedIn(request, session, service.resume(AuthJson.token(request.payload())));
                case "LOGOUT" -> {
                    AuthJson.empty(request.payload());
                    service.logout(session.tokenFingerprint()); session.clearAuthentication();
                    yield request.reply(MessageType.LOGOUT_OK, com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode());
                }
                default -> throw new IllegalArgumentException("Unsupported auth message");
            };
        } catch (IllegalArgumentException exception) {
            throw new RequestException(ErrorCode.VALIDATION_FAILED, "Dữ liệu yêu cầu không hợp lệ.", false);
        } catch (SQLException exception) {
            // SQL messages can contain input values; log only the engine code.
            LoggerFactory.getLogger(AuthHandler.class).error("Account storage failure (SQL code {})", exception.getErrorCode());
            throw new RequestException(ErrorCode.INTERNAL_ERROR, "Không thể xử lý tài khoản lúc này. Vui lòng thử lại.", false);
        } finally { if (request.payload() instanceof ObjectNode object) object.removeAll(); }
    }
    private Message signedIn(Message request, ClientSession session, AuthResult result) {
        session.authenticate(SessionTokens.fingerprint(result.token()), result.user().id(), result.expiresAt());
        return request.reply(MessageType.LOGIN_OK, AuthJson.write(result));
    }
}
