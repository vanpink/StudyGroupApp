package vn.edu.studygroup.common.protocol.codec;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.common.error.ProtocolException;
import vn.edu.studygroup.common.protocol.message.Message;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/** Frames JSON as a 4-byte big-endian byte length followed by strict UTF-8. */
public final class MessageCodec {
    public static final int DEFAULT_MAX_BYTES = 64 * 1024;
    public static final int HARD_MAX_BYTES = 16 * 1024 * 1024;
    private static final Set<String> FIELDS = Set.of("type", "requestId", "timestamp", "payload");
    private final int maxBytes;
    private final ObjectMapper mapper;

    public MessageCodec(int maxBytes) {
        if (maxBytes < 1 || maxBytes > HARD_MAX_BYTES) throw new IllegalArgumentException("Invalid maximum frame size");
        this.maxBytes = maxBytes;
        JsonFactory factory = JsonFactory.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(64)
                        .maxStringLength(maxBytes).maxNumberLength(100).build()).build();
        mapper = new ObjectMapper(factory).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    public int getMaxBytes() { return maxBytes; }

    public byte[] encode(Message message) throws IOException {
        ObjectNode json = mapper.createObjectNode();
        json.put("type", message.type());
        json.put("requestId", message.requestId());
        json.put("timestamp", message.timestamp());
        json.set("payload", message.payload());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        // Bound output too, before a huge serialization can allocate an unbounded buffer.
        OutputStream bounded = new OutputStream() {
            @Override public void write(int value) throws IOException {
                check(1); bytes.write(value);
            }
            @Override public void write(byte[] buffer, int offset, int length) throws IOException {
                check(length); bytes.write(buffer, offset, length);
            }
            private void check(int additional) throws ProtocolException {
                if (additional > maxBytes - bytes.size()) throw new ProtocolException(ErrorCode.MESSAGE_TOO_LARGE, "Message exceeds configured byte limit");
            }
        };
        mapper.writeValue(bounded, json);
        byte[] payload = bytes.toByteArray();
        return ByteBuffer.allocate(4 + payload.length).putInt(payload.length).put(payload).array();
    }

    public void write(OutputStream output, Message message) throws IOException {
        output.write(encode(message));
        output.flush();
    }

    /** Returns null only for EOF before any header byte; truncated frames throw EOFException. */
    public Message read(InputStream input) throws IOException {
        int first = input.read();
        if (first == -1) return null;
        DataInputStream data = new DataInputStream(input);
        byte[] header = new byte[4];
        header[0] = (byte) first;
        data.readFully(header, 1, 3);
        int length = ByteBuffer.wrap(header).getInt();
        if (length <= 0) throw new ProtocolException(ErrorCode.BAD_REQUEST, "Frame length must be positive");
        if (length > maxBytes) throw new ProtocolException(ErrorCode.MESSAGE_TOO_LARGE, "Message exceeds configured byte limit");
        byte[] payload = new byte[length];
        data.readFully(payload);
        try {
            String utf8 = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(payload)).toString();
            JsonNode root = mapper.readTree(utf8);
            if (root == null || !root.isObject() || root.size() != 4) throw new IllegalArgumentException("Expected four envelope fields");
            for (String field : FIELDS) if (!root.has(field)) throw new IllegalArgumentException("Missing " + field);
            if (!root.get("type").isTextual() || !root.get("requestId").isTextual()
                    || !root.get("timestamp").isIntegralNumber() || !root.get("timestamp").canConvertToLong()) {
                throw new IllegalArgumentException("Invalid envelope field types");
            }
            return new Message(root.get("type").textValue(), root.get("requestId").textValue(),
                    root.get("timestamp").longValue(), root.get("payload"));
        } catch (IOException | IllegalArgumentException exception) {
            throw new ProtocolException(ErrorCode.BAD_REQUEST, "Malformed UTF-8, JSON or message envelope", exception);
        }
    }

    public Message decode(byte[] frame) throws IOException {
        ByteArrayInputStream input = new ByteArrayInputStream(frame);
        Message message = read(input);
        if (message == null) throw new EOFException("Missing frame");
        if (input.available() != 0) throw new ProtocolException(ErrorCode.BAD_REQUEST, "Unexpected bytes after frame");
        return message;
    }
}
