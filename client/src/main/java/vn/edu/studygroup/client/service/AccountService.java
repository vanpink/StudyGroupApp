package vn.edu.studygroup.client.service;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import vn.edu.studygroup.client.config.ClientConfig;
import vn.edu.studygroup.client.network.ProtocolClient;
import vn.edu.studygroup.client.network.ChatClient;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.protocol.codec.MessageCodec;
import vn.edu.studygroup.common.protocol.message.MessageType;
import java.io.IOException;
import java.util.function.Consumer;
import vn.edu.studygroup.common.protocol.message.Message;

/** Account requests on background workers; lifecycle transitions serialize transport replacement. */
public final class AccountService implements AutoCloseable {
    private final ClientConfig config;
    private volatile ProtocolClient client;
    private volatile int heartbeatMillis = 10000;
    private Consumer<Message> eventListener = event -> { };
    private Consumer<IOException> disconnectListener = error -> { };
    public AccountService(ClientConfig config) { this.config = config; }
    public void listeners(Consumer<Message> events, Consumer<IOException> disconnected) {
        eventListener = events; disconnectListener = disconnected;
    }
    public synchronized void connect() throws IOException {
        close();
        ProtocolClient connected = new ChatClient();
        client = connected;
        connected.onEvent(event -> { if (client == connected) eventListener.accept(event); });
        connected.onDisconnect(error -> { if (client == connected) disconnectListener.accept(error); });
        var hello = connected.connect(config.host(), config.port(), config.connectTimeoutMillis());
        connected.setReadTimeout(config.requestTimeoutMillis());
        heartbeatMillis = Math.max(50, hello.payload().path("heartbeatIntervalMillis").asInt(10000));
    }
    public int heartbeatMillis() { return heartbeatMillis; }
    public void ping() throws IOException { connection().ping(); }
    public UserDto register(RegisterRequest data) throws IOException {
        var payload = AuthJson.write(data);
        try {
            var response = connection().request(MessageType.REGISTER, payload, MessageType.REGISTER_OK);
            UserDto user = new com.fasterxml.jackson.databind.ObjectMapper().convertValue(response.payload(), UserDto.class);
            validateUser(user); return user;
        } finally { payload.removeAll(); data.close(); }
    }
    public AuthResult login(LoginRequest data) throws IOException {
        var payload = AuthJson.write(data);
        try { return result(connection().request(MessageType.LOGIN, payload, MessageType.LOGIN_OK).payload()); }
        finally { payload.removeAll(); data.close(); }
    }
    public AuthResult resume(String token) throws IOException {
        var payload = AuthJson.write(new ResumeSessionRequest(token));
        try { return result(connection().request(MessageType.RESUME_SESSION, payload, MessageType.LOGIN_OK).payload()); }
        finally { payload.removeAll(); }
    }
    public void logout() throws IOException { connection().request(MessageType.LOGOUT, JsonNodeFactory.instance.objectNode(), MessageType.LOGOUT_OK); }
    private AuthResult result(com.fasterxml.jackson.databind.JsonNode payload) throws IOException {
        try {
            AuthResult result = AuthJson.result(payload); validateUser(result.user());
            if (result.token() == null || !result.token().matches("[A-Za-z0-9_-]{43}") || result.expiresAt() <= 0)
                throw new IOException("Phiên server không hợp lệ.");
            return result;
        } catch (IllegalArgumentException exception) { throw new IOException("Dữ liệu tài khoản không hợp lệ.", exception); }
    }
    private void validateUser(UserDto user) throws IOException {
        if (user == null || user.id() <= 0 || AccountValidation.username(user.username()) != null
                || AccountValidation.email(user.email()) != null || user.fullName() == null || user.fullName().isBlank()
                || user.fullName().length() > 100 || user.studentId() == null || user.studentId().length() > 32)
            throw new IOException("Dữ liệu tài khoản server không hợp lệ.");
    }
    public ProtocolClient connection() throws IOException {
        if (client == null) throw new IOException("Chưa kết nối server.");
        return client;
    }
    @Override public synchronized void close() throws IOException {
        ProtocolClient previous = client; client = null;
        if (previous != null) previous.close();
    }
}
