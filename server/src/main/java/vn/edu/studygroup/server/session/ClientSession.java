package vn.edu.studygroup.server.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.studygroup.common.protocol.codec.MessageCodec;
import vn.edu.studygroup.common.protocol.message.Message;
import vn.edu.studygroup.server.config.ServerConfig;
import java.io.IOException;
import java.net.Socket;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** One TCP session with monotonic handshake/idle deadlines and serialized writes. */
public final class ClientSession implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(ClientSession.class);
    private final String id = UUID.randomUUID().toString();
    private final Socket socket;
    private final MessageCodec codec;
    private final long acceptedAt = System.nanoTime();
    private final long connectedAtMillis = System.currentTimeMillis();
    private final AtomicBoolean closed = new AtomicBoolean();
    private volatile long lastActivity = acceptedAt;
    private volatile boolean handshakeComplete;
    private volatile String tokenFingerprint;
    private volatile Long userId;
    private volatile long authExpiresAt;
    private final BlockingQueue<Outbound> outgoing = new ArrayBlockingQueue<>(256);
    private volatile Thread writer;
    private record Outbound(byte[] frame, CompletableFuture<Void> delivered) { }

    public ClientSession(Socket socket, MessageCodec codec) { this.socket = socket; this.codec = codec; }
    public String id() { return id; }
    public long connectedAtMillis() { return connectedAtMillis; }
    public long lastActivityMillis() { return System.currentTimeMillis()-TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-lastActivity); }
    public Socket socket() { return socket; }
    public boolean isClosed() { return closed.get(); }
    public boolean handshakeComplete() { return handshakeComplete; }
    public String ipAddress() { return socket.getInetAddress().getHostAddress(); }
    public String tokenFingerprint() { return tokenFingerprint; }
    public Long userId() { return userId; }
    public int maxMessageBytes() { return codec.getMaxBytes(); }
    public void authenticate(String fingerprint, long authenticatedUserId, long expiresAt) {
        authExpiresAt = expiresAt; userId = authenticatedUserId; tokenFingerprint = fingerprint;
    }
    public void clearAuthentication() { tokenFingerprint = null; userId = null; authExpiresAt = 0; }
    public void completeHandshake() { touch(); handshakeComplete = true; }
    public void touch() { lastActivity = System.nanoTime(); }

    public boolean expired(ServerConfig config, long now) {
        long since = handshakeComplete ? lastActivity : acceptedAt;
        int timeout = handshakeComplete ? config.sessionTimeoutMillis() : config.handshakeTimeoutMillis();
        return now - since >= TimeUnit.MILLISECONDS.toNanos(timeout)
                || (tokenFingerprint != null && authExpiresAt <= System.currentTimeMillis());
    }

    /** One bounded writer queue prevents a slow peer from blocking group broadcasts. */
    public synchronized void startWriter() {
        if (writer != null || isClosed()) return;
        writer = new Thread(this::writeLoop, "studygroup-writer-" + id);
        writer.setDaemon(true); writer.start();
    }
    public void send(Message message) throws IOException { enqueue(message); }
    private CompletableFuture<Void> enqueue(Message message) throws IOException {
        if (isClosed()) throw new IOException("Session is closed");
        CompletableFuture<Void> delivered = new CompletableFuture<>();
        byte[] frame = codec.encode(message);
        if (!outgoing.offer(new Outbound(frame, delivered))) {
            java.util.Arrays.fill(frame, (byte) 0); close(); throw new IOException("Client outbound queue is full");
        }
        return delivered;
    }
    public void sendAndWait(Message message) throws IOException {
        try { enqueue(message).get(1500, TimeUnit.MILLISECONDS); }
        catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new IOException("Write interrupted", exception); }
        catch (ExecutionException | TimeoutException exception) { throw new IOException("Cannot flush final response", exception); }
    }
    private void writeLoop() {
        try {
            var output = socket.getOutputStream();
            while (!isClosed()) {
                Outbound item = outgoing.take();
                try { output.write(item.frame()); output.flush(); item.delivered().complete(null); }
                catch (IOException exception) { item.delivered().completeExceptionally(new IOException("Connection closed")); throw exception; }
                finally { java.util.Arrays.fill(item.frame(), (byte) 0); }
            }
        } catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
        catch (IOException exception) { if (!isClosed()) LOG.debug("Connection writer ended for session {}", id); }
        finally { close(); discardPending(); }
    }
    private void discardPending() {
        Outbound item;
        while ((item = outgoing.poll()) != null) {
            java.util.Arrays.fill(item.frame(), (byte) 0); item.delivered().completeExceptionally(new IOException("Connection closed"));
        }
    }
    public void awaitWriter() {
        Thread current = writer;
        if (current != null && current != Thread.currentThread()) {
            try { current.join(1500); }
            catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
        }
    }

    // Not synchronized on send(): closing must unblock a worker stuck on a slow peer.
    @Override public void close() {
        if (!closed.compareAndSet(false, true)) return;
        if (writer != null) writer.interrupt();
        try { socket.close(); }
        catch (IOException exception) { LOG.debug("Socket close failed for session {}", id, exception); }
        discardPending();
    }
}
