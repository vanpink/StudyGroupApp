package vn.edu.studygroup.common.protocol.message;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import vn.edu.studygroup.common.error.ErrorCode;
import java.util.UUID;

/** JSON envelope. Timestamp is Unix epoch milliseconds; payload is a JSON object. */
public record Message(String type, String requestId, long timestamp, JsonNode payload) {
    public static final int PROTOCOL_VERSION = 2;

    public Message {
        if (type == null || !type.matches("[A-Z][A-Z0-9_]{0,63}")) throw new IllegalArgumentException("Invalid type");
        if (requestId == null || requestId.isBlank() || requestId.length() > 128
                || requestId.chars().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Invalid requestId");
        if (timestamp < 0) throw new IllegalArgumentException("Invalid timestamp");
        if (payload == null || !payload.isObject()) throw new IllegalArgumentException("Payload must be an object");
        payload = payload.deepCopy();
    }

    public static Message request(MessageType type, JsonNode payload) {
        return new Message(type.name(), UUID.randomUUID().toString(), System.currentTimeMillis(), payload);
    }

    public Message reply(MessageType responseType, JsonNode responsePayload) {
        return new Message(responseType.name(), requestId, System.currentTimeMillis(), responsePayload);
    }

    public static Message error(String requestId, ErrorCode code, String detail) {
        return new Message(MessageType.ERROR.name(), requestId, System.currentTimeMillis(),
                JsonNodeFactory.instance.objectNode().put("code", code.name()).put("message", detail));
    }

    /** Never include payloads: they may contain passwords or bearer tokens. */
    @Override public String toString() { return "Message[type=" + type + ", requestId=" + requestId + "]"; }
}
