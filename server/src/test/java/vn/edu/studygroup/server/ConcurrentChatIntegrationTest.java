package vn.edu.studygroup.server;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static vn.edu.studygroup.server.Phase4Support.*;

class ConcurrentChatIntegrationTest {
    @TempDir Path directory;

    @Test @Timeout(90) void twentyRealTcpClientsSendConcurrentlyWithoutLossDuplicationOrOrderDisagreement() throws Exception {
        try (var app = new Phase4Support(directory)) {
            List<Peer> clients = new ArrayList<>();
            for (int index = 0; index < 20; index++) clients.add(app.account("loaduser" + index));
            JsonNode group = clients.get(0).create("Hai mươi người cùng gửi"); long groupId = group.path("id").asLong();
            for (int index = 1; index < clients.size(); index++) clients.get(index).join(group);
            ExecutorService executor = Executors.newFixedThreadPool(20);
            CountDownLatch ready = new CountDownLatch(20), start = new CountDownLatch(1);
            List<Future<List<Long>>> jobs = new ArrayList<>();
            try {
                for (int index = 0; index < clients.size(); index++) {
                    Peer peer = clients.get(index); int number = index;
                    jobs.add(executor.submit(() -> {
                        ready.countDown(); assertTrue(start.await(10, TimeUnit.SECONDS));
                        List<Long> ids = new ArrayList<>();
                        for (int message = 0; message < 2; message++) ids.add(peer.send(groupId, "Người " + number + " gửi " + message,
                                "parallel-" + number + "-" + message).path("id").asLong());
                        return ids;
                    }));
                }
                assertTrue(ready.await(10, TimeUnit.SECONDS)); start.countDown();
                Set<Long> acknowledged = new TreeSet<>();
                for (var job : jobs) for (long id : job.get(30, TimeUnit.SECONDS)) assertTrue(acknowledged.add(id), "Server reused message id");
                assertEquals(40, acknowledged.size());
                List<Long> order = new ArrayList<>(acknowledged);
                for (Peer peer : clients) {
                    List<Long> received = new ArrayList<>();
                    for (int message = 0; message < 40; message++) received.add(peer.requireEvent("CHAT_EVENT",
                            payload -> payload.path("action").asText().equals("NEW") && payload.path("message").path("groupId").asLong() == groupId)
                            .payload().path("message").path("id").asLong());
                    assertEquals(order, received, "Every connected client must observe the same persisted order");
                    assertEquals(acknowledged, ids(peer.history(groupId, null, 50).path("messages"), "id"));
                    assertEquals("PONG", peer.request("PING", object()).type());
                }
                try (var connection = java.sql.DriverManager.getConnection("jdbc:sqlite:" + app.database);
                     var statement = connection.prepareStatement("SELECT COUNT(*), COUNT(DISTINCT id), COUNT(DISTINCT sender_id || ':' || client_msg_id) FROM messages WHERE group_id=?")) {
                    statement.setLong(1, groupId);
                    try (var rows = statement.executeQuery()) {
                        assertTrue(rows.next()); assertEquals(40, rows.getInt(1)); assertEquals(40, rows.getInt(2)); assertEquals(40, rows.getInt(3));
                    }
                }
            } finally { start.countDown(); executor.shutdownNow(); assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS)); }
        }
    }

    @Test void threeClientEndToEndRegistrationReconnectAndMissedHistory() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("endtoend1"); var second = app.account("endtoend2"); var third = app.account("endtoend3");
            JsonNode group = owner.create("Luồng học nhóm thực tế"); long id = group.path("id").asLong(); second.join(group); third.join(group);
            long first = owner.send(id, "Chào hai bạn").path("id").asLong();
            third.requireEvent("CHAT_EVENT", p -> p.path("message").path("id").asLong() == first);
            third.ok("CHAT_MARK_READ", object("groupId", id, "lastReadMessageId", first));
            third.close();
            second.requireEvent("PRESENCE_UPDATE", p -> p.path("userId").asLong() == third.userId && !p.path("online").asBoolean());
            long missedA = owner.send(id, "Tin khi bạn mất mạng").path("id").asLong();
            long missedB = second.send(id, "Câu trả lời lúc bạn offline").path("id").asLong();
            var reconnected = app.resume(third);
            reconnected.requireEvent("PRESENCE_SNAPSHOT", p -> ids(p.path("userIds"), null).containsAll(Set.of(owner.userId, second.userId)));
            assertEquals(2, reconnected.ok("GROUP_LIST", object()).path("groups").get(0).path("unreadCount").asLong());
            assertEquals(Set.of(first, missedA, missedB), ids(reconnected.history(id, null, 50).path("messages"), "id"));
            long back = reconnected.send(id, "Mình đã trở lại").path("id").asLong();
            owner.requireEvent("CHAT_EVENT", p -> p.path("message").path("id").asLong() == back);
            second.requireEvent("CHAT_EVENT", p -> p.path("message").path("id").asLong() == back);
        }
    }
}
