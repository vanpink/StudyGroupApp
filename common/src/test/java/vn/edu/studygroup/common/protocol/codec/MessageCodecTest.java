package vn.edu.studygroup.common.protocol.codec;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.Test;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.common.error.ProtocolException;
import vn.edu.studygroup.common.protocol.message.Message;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class MessageCodecTest {
    private final MessageCodec codec = new MessageCodec(1024);
    private Message message() {
        return new Message("HELLO", "request-1", 123L,
                JsonNodeFactory.instance.objectNode().put("text", "Tiếng Việt 😀"));
    }

    @Test void roundTripUsesByteLengthAndBigEndian() throws Exception {
        byte[] frame = codec.encode(message());
        assertEquals(frame.length - 4, ByteBuffer.wrap(frame).getInt());
        assertEquals(message(), codec.decode(frame));
        assertEquals(0, frame[0]);
    }

    @Test void acceptsExactlyConfiguredLimit() throws Exception {
        byte[] frame = codec.encode(message());
        MessageCodec exact = new MessageCodec(frame.length - 4);
        assertArrayEquals(frame, exact.encode(message()));
        assertEquals(message(), exact.decode(frame));
        assertEquals(ErrorCode.MESSAGE_TOO_LARGE, assertThrows(ProtocolException.class,
                () -> new MessageCodec(frame.length - 5).encode(message())).getCode());
    }

    @Test void rejectsOversizedHeaderBeforeReadingPayload() {
        assertEquals(ErrorCode.MESSAGE_TOO_LARGE, assertThrows(ProtocolException.class,
                () -> codec.decode(ByteBuffer.allocate(4).putInt(Integer.MAX_VALUE).array())).getCode());
    }

    @Test void rejectsOversizedOutput() {
        Message huge = new Message("PING", "1", 0, JsonNodeFactory.instance.objectNode().put("text", "x".repeat(10000)));
        assertEquals(ErrorCode.MESSAGE_TOO_LARGE, assertThrows(ProtocolException.class, () -> codec.encode(huge)).getCode());
    }

    @Test void rejectsEveryTruncatedHeaderAndPayload() throws Exception {
        byte[] frame = codec.encode(message());
        assertNull(codec.read(new ByteArrayInputStream(new byte[0])));
        assertThrows(EOFException.class, () -> codec.decode(new byte[0]));
        for (int length = 1; length < frame.length; length++) {
            byte[] partial = Arrays.copyOf(frame, length);
            assertThrows(EOFException.class, () -> codec.decode(partial), "length=" + length);
        }
    }

    @Test void handlesFragmentationAndConsecutiveFrames() throws Exception {
        byte[] frame = codec.encode(message());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(frame); bytes.write(frame);
        InputStream fragmented = new FilterInputStream(new ByteArrayInputStream(bytes.toByteArray())) {
            @Override public int read(byte[] b, int offset, int length) throws IOException {
                return super.read(b, offset, Math.min(1, length));
            }
        };
        assertEquals(message(), codec.read(fragmented));
        assertEquals(message(), codec.read(fragmented));
        assertNull(codec.read(fragmented));
        assertThrows(ProtocolException.class, () -> codec.decode(bytes.toByteArray()));
    }

    @Test void rejectsMalformedJsonAndEnvelopes() {
        for (String json : new String[]{"{", "[]", "{}", "null",
                "{\"type\":\"PING\",\"requestId\":\"1\",\"timestamp\":0,\"payload\":{}} {}",
                "{\"type\":\"PING\",\"type\":\"HELLO\",\"requestId\":\"1\",\"timestamp\":0,\"payload\":{}}",
                "{\"type\":\"PING\",\"requestId\":\"\",\"timestamp\":0,\"payload\":{}}",
                "{\"type\":\"PING\",\"requestId\":\"1\",\"timestamp\":-1,\"payload\":{}}",
                "{\"type\":\"PING\",\"requestId\":\"1\",\"timestamp\":0,\"payload\":null}"}) {
            assertEquals(ErrorCode.BAD_REQUEST, assertThrows(ProtocolException.class,
                    () -> codec.decode(frame(json.getBytes(StandardCharsets.UTF_8)))).getCode());
        }
    }

    @Test void rejectsInvalidUtf8AndNonpositiveLengths() {
        assertEquals(ErrorCode.BAD_REQUEST, assertThrows(ProtocolException.class,
                () -> codec.decode(frame(new byte[]{(byte) 0xC3, 0x28}))).getCode());
        for (int length : new int[]{0, -1}) {
            assertEquals(ErrorCode.BAD_REQUEST, assertThrows(ProtocolException.class,
                    () -> codec.decode(ByteBuffer.allocate(4).putInt(length).array())).getCode());
        }
    }

    private byte[] frame(byte[] payload) {
        return ByteBuffer.allocate(4 + payload.length).putInt(payload.length).put(payload).array();
    }
}
