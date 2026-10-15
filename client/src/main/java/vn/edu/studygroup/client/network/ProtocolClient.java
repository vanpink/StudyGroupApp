package vn.edu.studygroup.client.network;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import vn.edu.studygroup.client.service.AuthFailure;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.common.protocol.codec.MessageCodec;
import vn.edu.studygroup.common.protocol.message.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** One reader demultiplexes correlated responses and unsolicited events; callers run off the EDT. */
public class ProtocolClient implements AutoCloseable {
    private final Socket socket = new Socket();
    private final MessageCodec codec;
    private final Object writeLock = new Object();
    private final ConcurrentMap<String, CompletableFuture<Message>> pending = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<Consumer<Message>> listeners = new CopyOnWriteArrayList<>();
    private final AtomicBoolean closed = new AtomicBoolean();
    private volatile boolean ready;
    private volatile int timeoutMillis = 10000;
    private volatile Consumer<IOException> disconnect = failure -> { };

    public ProtocolClient(int maxMessageBytes) { codec = new MessageCodec(maxMessageBytes); }
    public void onEvent(Consumer<Message> listener) { listeners.add(Objects.requireNonNull(listener)); }
    public void onDisconnect(Consumer<IOException> listener) { disconnect = Objects.requireNonNull(listener); }
    public boolean isConnected() { return ready && !closed.get(); }

    public Message connect(String host, int port, int timeout) throws IOException {
        requireBackground();
        if (port < 1 || port > 65535 || timeout < 1) throw new IllegalArgumentException("Địa chỉ kết nối không hợp lệ.");
        timeoutMillis = timeout;
        try {
            socket.connect(new InetSocketAddress(host, port), timeout);
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(0);
            Thread reader = new Thread(this::readLoop, "studygroup-reader");
            reader.setDaemon(true); reader.start();
            Message result = exchange(Message.request(MessageType.HELLO,
                    JsonNodeFactory.instance.objectNode().put("protocolVersion", Message.PROTOCOL_VERSION)), MessageType.HELLO_OK);
            if (result.payload().path("protocolVersion").asInt(-1) != Message.PROTOCOL_VERSION
                    || result.payload().path("heartbeatIntervalMillis").asInt(0) < 1)
                throw new IOException("Server trả về handshake không hợp lệ.");
            ready = true;
            return result;
        } catch (IOException | RuntimeException failure) {
            try { close(); } catch (IOException closeFailure) { failure.addSuppressed(closeFailure); }
            throw failure;
        }
    }
    public void setReadTimeout(int timeout) {
        if (timeout < 1) throw new IllegalArgumentException("Timeout phải lớn hơn 0.");
        timeoutMillis = timeout;
    }
    public Message ping() throws IOException { return request(MessageType.PING, JsonNodeFactory.instance.objectNode(), MessageType.PONG); }
    public Message request(MessageType type, JsonNode payload, MessageType expected) throws IOException {
        requireBackground();
        if (!isConnected()) throw new IOException("Mất kết nối server.");
        Message request = Message.request(type, payload);
        try { return exchange(request, expected); }
        finally { if (request.payload() instanceof com.fasterxml.jackson.databind.node.ObjectNode object) object.removeAll(); }
    }
    private Message exchange(Message request, MessageType expected) throws IOException {
        if (closed.get()) throw new IOException("Kết nối đã đóng.");
        if (pending.size() >= 32) throw new IOException("Đang có quá nhiều yêu cầu, vui lòng thử lại.");
        CompletableFuture<Message> result = new CompletableFuture<>();
        pending.put(request.requestId(), result);
        try {
            synchronized (writeLock) { codec.write(socket.getOutputStream(), request); }
            Message response = result.get(timeoutMillis, TimeUnit.MILLISECONDS);
            if (response.type().equals("ERROR")) throw error(response.payload());
            if (!response.type().equals(expected.name())) throw new IOException("Phản hồi server không đúng loại yêu cầu.");
            return response;
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt(); throw new IOException("Yêu cầu đã bị ngắt.", failure);
        } catch (ExecutionException failure) {
            throw new IOException("Mất kết nối server.", failure.getCause());
        } catch (TimeoutException failure) {
            IOException timeout = new IOException("Server phản hồi quá lâu. Đang kết nối lại.", failure);
            fail(timeout); throw timeout;
        } catch (IOException failure) {
            if (!(failure instanceof AuthFailure)) fail(failure);
            throw failure;
        } finally { pending.remove(request.requestId()); }
    }
    private AuthFailure error(JsonNode payload) throws IOException {
        if (!payload.path("code").isTextual() || !payload.path("message").isTextual()
                || payload.path("message").textValue().length() > 500) throw new IOException("Thông báo lỗi server không hợp lệ.");
        Map<String, String> fields = new LinkedHashMap<>();
        JsonNode feedback = payload.path("fields");
        if (feedback.isObject() && feedback.size() <= 16) feedback.fields().forEachRemaining(entry -> {
            if (entry.getKey().length() <= 40 && entry.getValue().isTextual() && entry.getValue().textValue().length() <= 300)
                fields.put(entry.getKey(), entry.getValue().textValue());
        });
        ErrorCode code;
        try { code = ErrorCode.valueOf(payload.path("code").textValue()); }
        catch (IllegalArgumentException ignored) { code = ErrorCode.INTERNAL_ERROR; }
        return new AuthFailure(code, payload.path("message").textValue(), fields);
    }
    private void readLoop() {
        try {
            while (!closed.get()) {
                Message message = codec.read(socket.getInputStream());
                if (message == null) throw new EOFException("Server đã đóng kết nối.");
                CompletableFuture<Message> response = pending.get(message.requestId());
                if (response != null) response.complete(message);
                else if (message.requestId().startsWith("event:")) {
                    for (Consumer<Message> listener : listeners) listener.accept(message);
                } else throw new IOException("Phản hồi server không khớp requestId.");
            }
        } catch (IOException failure) { fail(failure); }
        catch (RuntimeException failure) { fail(new IOException("Dữ liệu sự kiện server không hợp lệ.", failure)); }
    }
    private void fail(IOException failure) {
        if (!closed.compareAndSet(false, true)) return;
        ready = false;
        try { socket.close(); } catch (IOException closeFailure) { failure.addSuppressed(closeFailure); }
        pending.values().forEach(value -> value.completeExceptionally(failure)); pending.clear();
        disconnect.accept(failure);
    }
    @Override public void close() throws IOException {
        if (!closed.compareAndSet(false, true)) return;
        ready = false;
        pending.values().forEach(value -> value.completeExceptionally(new IOException("Kết nối đã đóng."))); pending.clear();
        socket.close();
    }
    private static void requireBackground() {
        if (javax.swing.SwingUtilities.isEventDispatchThread()) throw new IllegalStateException("Không được thao tác mạng trên EDT.");
    }
}
