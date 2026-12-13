package vn.edu.studygroup.server.dispatcher;

import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.common.protocol.message.Message;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.handler.*;
import vn.edu.studygroup.server.service.*;
import vn.edu.studygroup.server.session.ClientSession;
import java.util.Map;
import java.util.Set;
import java.time.Clock;
import java.sql.SQLException;
import java.util.HashMap;

/** Enforces handshake state and selects a handler by message type. */
public final class MessageDispatcher {
    private final Map<String, MessageHandler> handlers;
    private static final Set<String> PUBLIC_TYPES = Set.of("HELLO", "PING", "REGISTER", "LOGIN", "RESUME_SESSION");
    private final AuthService auth;
    private final IpRateLimiter loginLimit;
    private final IpRateLimiter registerLimit;
    public MessageDispatcher(ServerConfig config, AuthService auth, CollaborationService collaboration) {
        this(config, auth, collaboration, null);
    }
    public MessageDispatcher(ServerConfig config, AuthService auth, CollaborationService collaboration, LearningService learning) {
        this(config,auth,collaboration,learning,null);
    }
    public MessageDispatcher(ServerConfig config, AuthService auth, CollaborationService collaboration, LearningService learning,
                             vn.edu.studygroup.server.service.DuelService duel) {
        this.auth = auth;
        loginLimit = new IpRateLimiter(config.loginLimitPerMinute(), Clock.systemUTC());
        registerLimit = new IpRateLimiter(config.registerLimitPerMinute(), Clock.systemUTC());
        AuthHandler accounts = new AuthHandler(auth);
        Map<String, MessageHandler> routes = new HashMap<>();
        routes.put("HELLO", new HelloHandler(new HandshakeService(config)));
        routes.put("PING", new PingHandler(new HeartbeatService()));
        for (String type : Set.of("REGISTER", "LOGIN", "RESUME_SESSION", "LOGOUT")) routes.put(type, accounts);
        CollaborationHandler groups = new CollaborationHandler(collaboration);
        for (String type : Set.of("GROUP_CREATE", "GROUP_JOIN", "GROUP_LEAVE", "GROUP_LIST", "GROUP_DETAIL", "GROUP_UPDATE",
                "GROUP_KICK", "GROUP_TRANSFER_OWNER", "GROUP_DELETE", "GROUP_REGEN_INVITE", "CHAT_SEND", "CHAT_HISTORY",
                "CHAT_EDIT", "CHAT_DELETE", "CHAT_MARK_READ", "CHAT_CONVERSATIONS", "PRESENCE_SNAPSHOT", "TYPING_START", "TYPING_STOP")) routes.put(type, groups);
        if (learning != null) {
            LearningHandler resources = new LearningHandler(learning);
            for (String type : LearningHandler.TYPES) routes.put(type, resources);
        }
        if(duel!=null){DuelHandler handler=new DuelHandler(duel);for(String type:DuelHandler.TYPES)routes.put(type,handler);}
        handlers = Map.copyOf(routes);
    }

    public Message dispatch(Message request, ClientSession session) throws RequestException {
        if (!session.handshakeComplete() && !request.type().equals("HELLO")) {
            throw new RequestException(ErrorCode.HANDSHAKE_REQUIRED, "Send HELLO first", true);
        }
        IpRateLimiter limit = request.type().equals("LOGIN") ? loginLimit : request.type().equals("REGISTER") ? registerLimit : null;
        if (limit != null && !limit.allow(session.ipAddress()))
            throw new RequestException(ErrorCode.RATE_LIMITED, "Bạn thao tác quá nhanh. Vui lòng chờ một phút rồi thử lại.", false);
        if (!PUBLIC_TYPES.contains(request.type())) {
            if (session.tokenFingerprint() == null) throw new RequestException(ErrorCode.AUTH_REQUIRED, "Vui lòng đăng nhập để tiếp tục.", false);
            try {
                var authenticated = auth.requireSession(session.tokenFingerprint());
                if (!java.util.Objects.equals(session.userId(), authenticated.user().id())) {
                    session.clearAuthentication(); throw new RequestException(ErrorCode.AUTH_REQUIRED, "Vui lòng đăng nhập lại.", false);
                }
            }
            catch (RequestException exception) { session.clearAuthentication(); throw exception; }
            catch (SQLException exception) { throw new RequestException(ErrorCode.INTERNAL_ERROR, "Không thể kiểm tra phiên đăng nhập.", false); }
        }
        MessageHandler handler = handlers.get(request.type());
        if (handler == null) throw new RequestException(ErrorCode.UNSUPPORTED_TYPE, "Unsupported message type", false);
        return handler.handle(request, session);
    }
}
