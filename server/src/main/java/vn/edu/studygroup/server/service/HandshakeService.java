package vn.edu.studygroup.server.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.common.protocol.message.Message;
import vn.edu.studygroup.common.protocol.message.MessageType;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.session.ClientSession;

/** Negotiates protocol version only; HELLO is not user authentication. */
public final class HandshakeService {
    private final ServerConfig config;
    public HandshakeService(ServerConfig config) { this.config = config; }

    public Message hello(Message request, ClientSession session) throws RequestException {
        if (session.handshakeComplete()) throw new RequestException(ErrorCode.BAD_REQUEST, "HELLO already completed", false);
        JsonNode version = request.payload().get("protocolVersion");
        if (request.payload().size() != 1 || version == null || !version.isIntegralNumber() || !version.canConvertToInt()) {
            throw new RequestException(ErrorCode.BAD_REQUEST, "HELLO requires integer protocolVersion", true);
        }
        if (version.intValue() != Message.PROTOCOL_VERSION) {
            throw new RequestException(ErrorCode.PROTOCOL_MISMATCH, "Unsupported protocol version", true);
        }
        session.completeHandshake();
        return request.reply(MessageType.HELLO_OK, JsonNodeFactory.instance.objectNode()
                .put("protocolVersion", Message.PROTOCOL_VERSION).put("sessionId", session.id())
                .put("maxMessageBytes", config.maxMessageBytes()).put("sessionTimeoutMillis", config.sessionTimeoutMillis())
                .put("heartbeatIntervalMillis", config.heartbeatIntervalMillis()));
    }
}
