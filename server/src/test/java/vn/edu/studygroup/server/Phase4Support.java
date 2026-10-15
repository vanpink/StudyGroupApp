package vn.edu.studygroup.server;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vn.edu.studygroup.common.protocol.codec.MessageCodec;
import vn.edu.studygroup.common.protocol.message.Message;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.network.ChatServer;
import java.io.*;
import java.net.Socket;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Predicate;
import static org.junit.jupiter.api.Assertions.*;

/** Real TCP fixture: replies are correlated while unsolicited events remain available. */
final class Phase4Support implements AutoCloseable {
    static final ObjectMapper JSON = new ObjectMapper();
    final ChatServer server = new ChatServer();
    final Path database;
    private final List<Peer> peers = new CopyOnWriteArrayList<>();

    Phase4Support(Path directory) throws Exception { this(directory, 20, 50, 60000); }
    Phase4Support(Path directory, int groupLimit, int memberLimit, int timeout) throws Exception {
        database = directory.resolve("collaboration.db");
        server.start(new ServerConfig("127.0.0.1", 0, database, 262144, 64,
                10000, timeout, Math.min(500, timeout / 3), 5000, directory.resolve("logs"),
                1000, 1000, groupLimit, memberLimit));
    }
    Peer connect() throws Exception {
        Peer peer = new Peer(server.getPort()); peers.add(peer);
        peer.ok("HELLO", object("protocolVersion", Message.PROTOCOL_VERSION), "HELLO_OK");
        return peer;
    }
    Peer account(String username) throws Exception {
        Peer peer = connect();
        peer.ok("REGISTER", object("username", username, "email", username + "@example.edu",
                "fullName", "Sinh viên " + username, "studentId", username, "password", "Study12345"), "REGISTER_OK");
        peer.login(username);
        return peer;
    }
    Peer resume(Peer previous) throws Exception {
        Peer peer = connect();
        JsonNode response = peer.ok("RESUME_SESSION", object("token", previous.token), "LOGIN_OK");
        peer.identity(response); return peer;
    }
    @Override public void close() throws Exception {
        IOException failure = null;
        for (Peer peer : peers) try { peer.close(); } catch (IOException exception) { failure = exception; }
        server.close();
        assertTrue(server.isTerminated(), "All server executors must terminate");
        if (failure != null) throw failure;
    }
    static ObjectNode object(Object... entries) {
        ObjectNode node = JSON.createObjectNode();
        for (int i = 0; i < entries.length; i += 2) node.set((String) entries[i], JSON.valueToTree(entries[i + 1]));
        return node;
    }
    static Set<Long> ids(JsonNode array, String field) {
        Set<Long> ids = new LinkedHashSet<>();
        for (JsonNode item : array) ids.add(field == null ? item.asLong() : item.path(field).asLong());
        return ids;
    }

    static final class Peer implements AutoCloseable {
        private final Socket socket;
        private final MessageCodec codec = new MessageCodec(262144);
        private final Map<String, CompletableFuture<Message>> replies = new ConcurrentHashMap<>();
        private final BlockingQueue<Message> events = new LinkedBlockingQueue<>();
        private final Thread reader;
        private volatile boolean closed;
        private volatile Throwable readFailure;
        long userId;
        String token;

        Peer(int port) throws IOException {
            socket = new Socket("127.0.0.1", port); socket.setTcpNoDelay(true);
            reader = new Thread(this::readLoop, "test-peer-reader-" + socket.getLocalPort());
            reader.start();
        }
        private void readLoop() {
            try {
                while (!closed) {
                    Message message = codec.read(socket.getInputStream());
                    if (message == null) throw new EOFException("Server closed connection");
                    CompletableFuture<Message> reply = replies.remove(message.requestId());
                    if (reply != null) reply.complete(message); else events.add(message);
                }
            } catch (IOException | RuntimeException exception) {
                readFailure = exception;
                replies.values().forEach(reply -> reply.completeExceptionally(exception));
            }
        }
        Message request(String type, ObjectNode payload) throws Exception {
            if (readFailure != null) throw new IOException("Peer is disconnected", readFailure);
            Message request = new Message(type, UUID.randomUUID().toString(), System.currentTimeMillis(), payload);
            CompletableFuture<Message> reply = new CompletableFuture<>();
            replies.put(request.requestId(), reply);
            try {
                synchronized (codec) { codec.write(socket.getOutputStream(), request); }
                return reply.get(12, TimeUnit.SECONDS);
            } finally { replies.remove(request.requestId()); }
        }
        JsonNode ok(String type, ObjectNode payload) throws Exception { return ok(type, payload, type); }
        JsonNode ok(String type, ObjectNode payload, String expected) throws Exception {
            Message reply = request(type, payload);
            assertEquals(expected, reply.type(), () -> "Unexpected response for " + type + ": " + reply.payload().path("code").asText());
            return reply.payload();
        }
        void error(String type, ObjectNode payload, String expectedCode) throws Exception {
            Message reply = request(type, payload);
            assertEquals("ERROR", reply.type(), "Expected error for " + type);
            assertEquals(expectedCode, reply.payload().path("code").asText());
        }
        void login(String username) throws Exception {
            identity(ok("LOGIN", object("username", username, "password", "Study12345"), "LOGIN_OK"));
        }
        private void identity(JsonNode login) { userId = login.path("user").path("id").asLong(); token = login.path("token").asText(); assertTrue(userId > 0); }
        JsonNode create(String name) throws Exception { return ok("GROUP_CREATE", object("name", name, "description", "Nhóm kiểm thử", "courseCode", "JAVA17")); }
        void join(JsonNode group) throws Exception { ok("GROUP_JOIN", object("inviteCode", group.path("inviteCode").asText())); }
        JsonNode send(long groupId, String content) throws Exception { return send(groupId, content, UUID.randomUUID().toString()); }
        JsonNode send(long groupId, String content, String clientId) throws Exception {
            return ok("CHAT_SEND", object("groupId", groupId, "recipientId", null, "content", content, "clientMsgId", clientId));
        }
        JsonNode history(long groupId, Long before, int limit) throws Exception {
            return ok("CHAT_HISTORY", object("groupId", groupId, "recipientId", null, "beforeId", before, "limit", limit));
        }
        Message event(String type, Predicate<JsonNode> filter, long timeoutMillis) throws InterruptedException {
            List<Message> skipped = new ArrayList<>();
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
            try {
                while (true) {
                    long remaining = deadline - System.nanoTime();
                    if (remaining <= 0) return null;
                    Message message = events.poll(remaining, TimeUnit.NANOSECONDS);
                    if (message == null) return null;
                    if (message.type().equals(type) && filter.test(message.payload())) return message;
                    skipped.add(message);
                }
            } finally { events.addAll(skipped); }
        }
        Message requireEvent(String type, Predicate<JsonNode> filter) throws InterruptedException {
            Message event = event(type, filter, 6000); assertNotNull(event, "Missing " + type + " event"); return event;
        }
        boolean disconnected() { return readFailure != null; }
        @Override public void close() throws IOException {
            if (closed) return; closed = true; socket.close();
            try { reader.join(2000); } catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new IOException(exception); }
            assertFalse(reader.isAlive(), "Peer reader leaked");
        }
    }
}
