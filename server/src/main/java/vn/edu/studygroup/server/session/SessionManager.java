package vn.edu.studygroup.server.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.studygroup.server.config.ServerConfig;
import java.util.concurrent.ConcurrentHashMap;

/** Tracks sessions and expires them even when peers drip partial frames. */
public final class SessionManager {
    public record ConnectionInfo(String id,Long userId,String ip,long connectedAt,long lastHeartbeat) { }
    public java.util.List<ConnectionInfo> snapshot() {
        return sessions.values().stream().filter(s->!s.isClosed()).map(s->new ConnectionInfo(s.id(),s.userId(),s.ipAddress(),s.connectedAtMillis(),s.lastActivityMillis())).sorted(java.util.Comparator.comparing(ConnectionInfo::connectedAt)).toList();
    }
    public boolean disconnect(String id) { ClientSession session=sessions.get(id);if(session==null)return false;session.close();remove(session);return true; }
    public void disconnectUser(long id) { sessions.values().stream().filter(s->java.util.Objects.equals(s.userId(),id)).forEach(s->disconnect(s.id())); }
    private static final Logger LOG = LoggerFactory.getLogger(SessionManager.class);
    private final ConcurrentHashMap<String, ClientSession> sessions = new ConcurrentHashMap<>();
    private volatile java.util.function.Consumer<ClientSession> onDisconnect = session -> { };
    public void onDisconnect(java.util.function.Consumer<ClientSession> listener) { onDisconnect = listener; }
    public void add(ClientSession session) { sessions.put(session.id(), session); }
    public void remove(ClientSession session) { if (sessions.remove(session.id(), session)) onDisconnect.accept(session); }
    public int size() { return sessions.size(); }
    public int activeCount() { return (int) sessions.values().stream().filter(s -> s.handshakeComplete() && !s.isClosed()).count(); }

    public void expire(ServerConfig config) {
        long now = System.nanoTime();
        for (ClientSession session : sessions.values()) {
            if (session.expired(config, now)) {
                LOG.info("Session {} expired ({})", session.id(), session.handshakeComplete() ? "idle timeout" : "handshake timeout");
                session.close();
                remove(session);
            }
        }
    }

    public void closeAll() {
        sessions.values().forEach(session -> { session.close(); remove(session); });
    }
}
