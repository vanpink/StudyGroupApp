package vn.edu.studygroup.server;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.common.protocol.codec.MessageCodec;
import vn.edu.studygroup.common.protocol.message.Message;
import vn.edu.studygroup.common.protocol.message.MessageType;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.network.ChatServer;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;

class ChatServerTest {
    @TempDir Path directory;
    private ServerConfig config(int workers, int handshake, int idle) {
        return new ServerConfig("127.0.0.1", 0, directory.resolve("test.db"), 1024,
                workers, handshake, idle, Math.min(100, idle / 2), 3000, directory.resolve("logs"));
    }

    @Test void severalClientsHandshakePingAndShutdownReleasesPort() throws Exception {
        try (ChatServer server = new ChatServer()) {
            server.start(config(4, 3000, 5000));
            int port = server.getPort();
            try (Peer a = new Peer(port); Peer b = new Peer(port); Peer c = new Peer(port)) {
                for (Peer peer : new Peer[]{a, b, c}) {
                    Message hello = peer.hello(Message.PROTOCOL_VERSION);
                    assertEquals("HELLO_OK", hello.type());
                    assertEquals(Message.PROTOCOL_VERSION, hello.payload().path("protocolVersion").asInt());
                    assertEquals(1024, hello.payload().path("maxMessageBytes").asInt());
                    assertFalse(hello.payload().path("sessionId").asText().isEmpty());
                }
                assertEquals(3, server.getClientCount());
                for (int i = 0; i < 5; i++) for (Peer peer : new Peer[]{a, b, c}) assertEquals("PONG", peer.ping().type());
                server.stop();
                for (Peer peer : new Peer[]{a, b, c}) assertNull(peer.read());
                assertTrue(server.isTerminated());
                assertEquals(0, server.getSessionCount());
                try (ServerSocket rebound = new ServerSocket()) {
                    rebound.setReuseAddress(true);
                    rebound.bind(new InetSocketAddress("127.0.0.1", port));
                }
            }
        }
    }

    @Test void rejectsMissingHandshakeAndVersionMismatch() throws Exception {
        try (ChatServer server = new ChatServer()) {
            server.start(config(4, 3000, 5000));
            try (Peer peer = new Peer(server.getPort())) {
                assertError("HANDSHAKE_REQUIRED", peer.ping());
                assertNull(peer.read());
            }
            try (Peer peer = new Peer(server.getPort())) {
                assertError("PROTOCOL_MISMATCH", peer.hello(99));
                assertNull(peer.read());
            }
        }
    }

    @Test void recoverableErrorsKeepSessionUsable() throws Exception {
        try (ChatServer server = new ChatServer()) {
            server.start(config(2, 3000, 5000));
            try (Peer peer = new Peer(server.getPort())) {
                peer.hello(Message.PROTOCOL_VERSION);
                assertError("BAD_REQUEST", peer.hello(Message.PROTOCOL_VERSION));
                assertError("AUTH_REQUIRED", peer.exchange(new Message("UNKNOWN", "unknown-1", 0, JsonNodeFactory.instance.objectNode())));
                assertError("BAD_REQUEST", peer.exchange(Message.request(MessageType.PING, JsonNodeFactory.instance.objectNode().put("extra", true))));
                assertEquals("PONG", peer.ping().type());
            }
        }
    }

    @Test void badFramesCloseOnlyOffendingConnection() throws Exception {
        try (ChatServer server = new ChatServer()) {
            server.start(config(4, 3000, 5000));
            try (Peer healthy = new Peer(server.getPort())) {
                healthy.hello(Message.PROTOCOL_VERSION);
                for (byte[] frame : new byte[][]{ByteBuffer.allocate(4).putInt(1025).array(), new byte[]{0, 0, 0, 1, '{'}}) {
                    try (Peer bad = new Peer(server.getPort())) {
                        bad.socket.getOutputStream().write(frame);
                        Message error = bad.read();
                        assertError(frame.length == 4 ? "MESSAGE_TOO_LARGE" : "BAD_REQUEST", error);
                        assertEquals("unavailable", error.requestId());
                        assertNull(bad.read());
                    }
                }
                try (Peer truncated = new Peer(server.getPort())) {
                    truncated.socket.getOutputStream().write(new byte[]{0, 0, 0, 10, '{'});
                    truncated.socket.shutdownOutput();
                    assertNull(truncated.read());
                }
                assertEquals("PONG", healthy.ping().type());
            }
        }
    }

    @Test void expiresHandshakeAndIdleConnections() throws Exception {
        try (ChatServer server = new ChatServer()) {
            server.start(config(3, 400, 700));
            try (Peer pending = new Peer(server.getPort()); Peer idle = new Peer(server.getPort())) {
                idle.hello(Message.PROTOCOL_VERSION);
                pending.socket.getOutputStream().write(0); // Incomplete header cannot hold a worker forever.
                assertNull(pending.read());
                assertNull(idle.read());
                await(() -> server.getSessionCount() == 0);
            }
        }
    }

    @Test void pingsExtendIdleDeadline() throws Exception {
        try (ChatServer server = new ChatServer()) {
            server.start(config(2, 3000, 1000));
            try (Peer active = new Peer(server.getPort())) {
                active.hello(Message.PROTOCOL_VERSION);
                for (int i = 0; i < 6; i++) {
                    Thread.sleep(250);
                    assertEquals("PONG", active.ping().type());
                }
                assertEquals(1, server.getClientCount());
            }
        }
    }

    @Test void boundedPoolRejectsOverflowAndRecovers() throws Exception {
        try (ChatServer server = new ChatServer()) {
            server.start(config(1, 3000, 5000));
            try (Peer first = new Peer(server.getPort())) {
                first.hello(Message.PROTOCOL_VERSION);
                try (Peer overflow = new Peer(server.getPort())) { assertNull(overflow.read()); }
                assertEquals("PONG", first.ping().type());
            }
            await(() -> server.getSessionCount() == 0);
            // SynchronousQueue worker may finish just after its session removal.
            Thread.sleep(50);
            try (Peer next = new Peer(server.getPort())) { assertEquals("HELLO_OK", next.hello(Message.PROTOCOL_VERSION).type()); }
        }
    }

    private static void assertError(String code, Message message) {
        assertNotNull(message);
        assertEquals("ERROR", message.type());
        assertEquals(code, message.payload().path("code").asText());
    }
    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 3_000_000_000L;
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) Thread.sleep(10);
        assertTrue(condition.getAsBoolean());
    }
    private static class Peer implements AutoCloseable {
        final Socket socket;
        final MessageCodec codec = new MessageCodec(4096);
        Peer(int port) throws IOException {
            socket = new Socket("127.0.0.1", port);
            socket.setSoTimeout(4000);
        }
        Message hello(int version) throws IOException {
            return exchange(Message.request(MessageType.HELLO, JsonNodeFactory.instance.objectNode().put("protocolVersion", version)));
        }
        Message ping() throws IOException { return exchange(Message.request(MessageType.PING, JsonNodeFactory.instance.objectNode())); }
        Message exchange(Message request) throws IOException {
            codec.write(socket.getOutputStream(), request);
            Message reply = read();
            assertNotNull(reply);
            assertEquals(request.requestId(), reply.requestId());
            return reply;
        }
        Message read() throws IOException { return codec.read(socket.getInputStream()); }
        @Override public void close() throws IOException { socket.close(); }
    }
}
