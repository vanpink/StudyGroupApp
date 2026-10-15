package vn.edu.studygroup.server.service;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.common.protocol.message.Message;
import vn.edu.studygroup.common.protocol.message.MessageType;

/** Handles client-initiated heartbeat; successful requests refresh the session deadline. */
public final class HeartbeatService {
    public Message ping(Message request) throws RequestException {
        if (!request.payload().isEmpty()) throw new RequestException(ErrorCode.BAD_REQUEST, "PING payload must be empty", false);
        return request.reply(MessageType.PONG, JsonNodeFactory.instance.objectNode());
    }
}
