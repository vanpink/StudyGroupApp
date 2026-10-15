package vn.edu.studygroup.server.session;

import org.slf4j.LoggerFactory;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.protocol.message.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Multi-device presence and bounded asynchronous pushes to authorized audiences. */
public final class RealtimeHub {
    @FunctionalInterface public interface Audience { Set<Long> find(long id) throws SQLException; }
    private final ConcurrentHashMap<Long, ConcurrentHashMap<String, ClientSession>> users = new ConcurrentHashMap<>();
    private final Map<String, Long> bindings = new HashMap<>();
    private final Map<TypingKey, Typing> typings = new HashMap<>();
    private Audience peers = ignored -> Set.of();
    private Audience members = ignored -> Set.of();
    private record TypingKey(long groupId, long userId) { }
    private record Typing(String name, long expiresAt, long lastSignal) { }

    public synchronized void setAudience(Audience peers, Audience members) { this.peers = peers; this.members = members; }

    /** Called after the correlated LOGIN_OK is queued, or when authentication is cleared. */
    public synchronized void authenticationChanged(ClientSession session) {
        Long previous = bindings.get(session.id());
        Long current = session.isClosed() || session.tokenFingerprint() == null ? null : session.userId();
        if (Objects.equals(previous, current)) return;
        if (previous != null) disconnect(session);
        if (current == null) return;
        var connections = users.computeIfAbsent(current, ignored -> new ConcurrentHashMap<>());
        boolean wasOffline = connections.isEmpty();
        connections.put(session.id(), session); bindings.put(session.id(), current);
        try {
            if (wasOffline) sendUsers(peers.find(current), MessageType.PRESENCE_UPDATE, new StudyResponses.PresenceUpdate(current, true));
            sendOne(session, MessageType.PRESENCE_SNAPSHOT, snapshot(current));
        } catch (SQLException exception) { storageFailure(); }
    }

    public synchronized void disconnect(ClientSession session) {
        Long user = bindings.remove(session.id());
        if (user == null) return;
        var connections = users.get(user);
        if (connections == null) return;
        connections.remove(session.id());
        if (!connections.isEmpty()) return;
        users.remove(user, connections);
        try {
            sendUsers(peers.find(user), MessageType.PRESENCE_UPDATE, new StudyResponses.PresenceUpdate(user, false));
            var affected = typings.keySet().stream().filter(key -> key.userId() == user).toList();
            for (var key : affected) stopTyping(key, typings.remove(key));
        } catch (SQLException exception) { storageFailure(); }
    }

    /** A logout revokes the bearer session on every connection using the same token. */
    public synchronized void revokeToken(String fingerprint) {
        if (fingerprint == null) return;
        var affected = users.values().stream().flatMap(map -> map.values().stream())
                .filter(session -> fingerprint.equals(session.tokenFingerprint())).toList();
        for (var session : affected) { session.clearAuthentication(); disconnect(session); session.close(); }
    }

    public Set<Long> onlineUserIds() {
        Set<Long> online = new HashSet<>();
        users.forEach((id, connections) -> {
            if (connections.values().stream().anyMatch(session -> !session.isClosed() && session.tokenFingerprint() != null)) online.add(id);
        });
        return Set.copyOf(online);
    }
    public synchronized StudyResponses.PresenceSnapshot snapshot(long userId) throws SQLException {
        Set<Long> visible = new HashSet<>(peers.find(userId)); visible.add(userId); visible.retainAll(onlineUserIds());
        return new StudyResponses.PresenceSnapshot(visible.stream().sorted().toList());
    }
    public synchronized void refreshPresence(Set<Long> userIds) {
        for (long userId : userIds) {
            try { sendUsers(Set.of(userId), MessageType.PRESENCE_SNAPSHOT, snapshot(userId)); }
            catch (SQLException exception) { storageFailure(); }
        }
        // Membership changes must also remove stale typing immediately.
        for (var key : List.copyOf(typings.keySet())) {
            try { if (!members.find(key.groupId()).contains(key.userId())) stopTyping(key, typings.remove(key)); }
            catch (SQLException exception) { storageFailure(); }
        }
    }
    public void sendUsers(Set<Long> audience, MessageType type, Object payload) {
        Message event = new Message(type.name(), "event:" + UUID.randomUUID(), System.currentTimeMillis(), StudyJson.write(payload));
        for (long userId : audience) {
            var connections = users.get(userId);
            if (connections == null) continue;
            for (var session : connections.values()) {
                if (session.isClosed() || session.tokenFingerprint() == null || !Objects.equals(session.userId(), userId)) continue;
                try { session.send(event); }
                catch (IOException exception) { session.close(); }
            }
        }
    }
    private void sendOne(ClientSession session, MessageType type, Object payload) {
        try { session.send(new Message(type.name(), "event:" + UUID.randomUUID(), System.currentTimeMillis(), StudyJson.write(payload))); }
        catch (IOException exception) { session.close(); }
    }
    public synchronized void typing(long userId, String name, long groupId, Set<Long> audience, boolean active) {
        var key = new TypingKey(groupId, userId);
        long now = System.currentTimeMillis();
        Typing previous = typings.get(key);
        Set<Long> others = new HashSet<>(audience); others.remove(userId);
        if (!active) {
            if (typings.remove(key) != null) sendUsers(others, MessageType.TYPING_STOP, new StudyResponses.TypingEvent(groupId, userId, name, now));
            return;
        }
        // Bound fan-out to at most one signal per second for each user/group.
        if (previous != null && now - previous.lastSignal() < 1000) return;
        if (previous == null && typings.size() >= 10_000) return;
        typings.put(key, new Typing(name, now + 5000, now));
        sendUsers(others, MessageType.TYPING_START, new StudyResponses.TypingEvent(groupId, userId, name, now + 5000));
    }
    public synchronized void expireTyping() {
        long now = System.currentTimeMillis();
        for (var key : List.copyOf(typings.keySet())) {
            Typing value = typings.get(key);
            if (value.expiresAt() <= now) {
                typings.remove(key);
                try { stopTyping(key, value); } catch (SQLException exception) { storageFailure(); }
            }
        }
    }
    private void stopTyping(TypingKey key, Typing typing) throws SQLException {
        if (typing == null) return;
        Set<Long> others = new HashSet<>(members.find(key.groupId())); others.remove(key.userId());
        sendUsers(others, MessageType.TYPING_STOP, new StudyResponses.TypingEvent(key.groupId(), key.userId(), typing.name(), System.currentTimeMillis()));
    }
    public synchronized void clear() { users.clear(); bindings.clear(); typings.clear(); }
    private void storageFailure() { LoggerFactory.getLogger(RealtimeHub.class).warn("Presence storage lookup failed; no account or payload details logged"); }
}
