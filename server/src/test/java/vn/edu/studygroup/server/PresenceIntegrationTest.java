package vn.edu.studygroup.server;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static vn.edu.studygroup.server.Phase4Support.*;

class PresenceIntegrationTest {
    @TempDir Path directory;

    @Test void twoDevicesOnlyBecomeOfflineAfterTheLastConnectionCloses() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var observer = app.account("observer1"); var first = app.account("twodevice");
            JsonNode group = observer.create("Hiện diện nhiều thiết bị"); first.join(group);
            var second = app.connect(); second.login("twodevice");
            assertTrue(ids(observer.ok("PRESENCE_SNAPSHOT", object()).path("userIds"), null).contains(first.userId));
            first.close();
            assertNull(observer.event("PRESENCE_UPDATE", p -> p.path("userId").asLong() == first.userId && !p.path("online").asBoolean(), 400));
            assertTrue(ids(observer.ok("PRESENCE_SNAPSHOT", object()).path("userIds"), null).contains(first.userId));
            second.close();
            observer.requireEvent("PRESENCE_UPDATE", p -> p.path("userId").asLong() == first.userId && !p.path("online").asBoolean());
            assertFalse(ids(observer.ok("PRESENCE_SNAPSHOT", object()).path("userIds"), null).contains(first.userId));
        }
    }

    @Test void loginSnapshotOnlyContainsOnlineUsersInSharedGroups() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var observer = app.account("observer2"); var member = app.account("member12"); var outside = app.account("outside12");
            JsonNode group = observer.create("Phạm vi hiện diện"); member.join(group);
            member.close();
            observer.requireEvent("PRESENCE_UPDATE", p -> p.path("userId").asLong() == member.userId && !p.path("online").asBoolean());
            var resumed = app.resume(member);
            JsonNode snapshot = resumed.requireEvent("PRESENCE_SNAPSHOT", p -> ids(p.path("userIds"), null).contains(observer.userId)).payload();
            Set<Long> online = ids(snapshot.path("userIds"), null);
            assertTrue(online.contains(observer.userId)); assertFalse(online.contains(outside.userId));
            observer.requireEvent("PRESENCE_UPDATE", p -> p.path("userId").asLong() == member.userId && p.path("online").asBoolean());
            assertNull(outside.event("PRESENCE_UPDATE", p -> p.path("userId").asLong() == member.userId, 250));
        }
    }

    @Test void heartbeatDeadlineRemovesDeadConnectionAndBroadcastsOffline() throws Exception {
        try (var app = new Phase4Support(directory, 20, 50, 1800)) {
            var observer = app.account("observer3"); var idle = app.account("idleuser3");
            JsonNode group = observer.create("Theo dõi heartbeat"); idle.join(group);
            ScheduledExecutorService keepalive = Executors.newSingleThreadScheduledExecutor();
            AtomicReference<Throwable> error = new AtomicReference<>();
            keepalive.scheduleAtFixedRate(() -> {
                try { observer.ok("PING", object(), "PONG"); } catch (Exception exception) { error.compareAndSet(null, exception); }
            }, 0, 250, TimeUnit.MILLISECONDS);
            try {
                observer.requireEvent("PRESENCE_UPDATE", p -> p.path("userId").asLong() == idle.userId && !p.path("online").asBoolean());
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
                while (app.server.getSessionCount() != 1 && System.nanoTime() < deadline) Thread.sleep(10);
                assertEquals(1, app.server.getSessionCount()); assertTrue(idle.disconnected());
                assertFalse(ids(observer.ok("PRESENCE_SNAPSHOT", object()).path("userIds"), null).contains(idle.userId));
                assertNull(error.get());
            } finally { keepalive.shutdownNow(); assertTrue(keepalive.awaitTermination(2, TimeUnit.SECONDS)); }
        }
    }

    @Test void typingIsTransientAuthorizedAndExpiresAfterFiveSeconds() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var author = app.account("typing001"); var observer = app.account("typing002"); var outside = app.account("typing003");
            JsonNode group = author.create("Trạng thái đang nhập"); long id = group.path("id").asLong(); observer.join(group);
            outside.error("TYPING_START", object("groupId", id), "NOT_MEMBER");
            author.ok("TYPING_START", object("groupId", id));
            var typing = observer.requireEvent("TYPING_START", p -> p.path("userId").asLong() == author.userId);
            assertEquals(id, typing.payload().path("groupId").asLong());
            assertTrue(typing.payload().path("expiresAt").asLong() > System.currentTimeMillis());
            assertNull(outside.event("TYPING_START", p -> true, 200));
            author.ok("TYPING_STOP", object("groupId", id));
            observer.requireEvent("TYPING_STOP", p -> p.path("userId").asLong() == author.userId);
            author.ok("TYPING_START", object("groupId", id));
            observer.requireEvent("TYPING_START", p -> p.path("userId").asLong() == author.userId);
            observer.requireEvent("TYPING_STOP", p -> p.path("userId").asLong() == author.userId);
            assertTrue(author.history(id, null, 50).path("messages").isEmpty());
        }
    }
}
