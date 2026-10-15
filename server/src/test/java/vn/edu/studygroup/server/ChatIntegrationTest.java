package vn.edu.studygroup.server;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static vn.edu.studygroup.server.Phase4Support.*;

class ChatIntegrationTest {
    @TempDir Path directory;

    @Test void persistsBeforeBroadcastSanitizesAndAcknowledgesDuplicatesOnlyOnce() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var sender = app.account("sender01"); var recipient = app.account("reader01");
            JsonNode group = sender.create("Nhóm chống trùng"); long id = group.path("id").asLong(); recipient.join(group);
            String clientId = UUID.randomUUID().toString();
            JsonNode first = sender.send(id, "  Chào\u0000 bạn <b>Java</b> 😀  ", clientId);
            assertEquals("Chào bạn <b>Java</b> 😀", first.path("content").asText());
            assertTrue(first.path("id").asLong() > 0); assertTrue(first.path("createdAt").asLong() > 0);
            var event = recipient.requireEvent("CHAT_EVENT", p -> p.path("action").asText().equals("NEW"));
            assertEquals(first.path("id").asLong(), event.payload().path("message").path("id").asLong());
            assertEquals(first.path("id").asLong(), recipient.history(id, null, 50).path("messages").get(0).path("id").asLong());
            JsonNode retry = sender.send(id, "  Chào\u0000 bạn <b>Java</b> 😀  ", clientId);
            assertEquals(first, retry);
            assertEquals(1, recipient.history(id, null, 50).path("messages").size());
            assertNull(recipient.event("CHAT_EVENT", p -> p.path("action").asText().equals("NEW"), 300));
        }
    }

    @Test void rejectsEmptyOversizedAndUnauthorizedChat() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("sender02"); var outsider = app.account("outside2");
            long group = owner.create("Nhóm kiểm tra").path("id").asLong();
            owner.error("CHAT_SEND", sendPayload(group, " \n\t "), "VALIDATION_FAILED");
            owner.error("CHAT_SEND", sendPayload(group, "x".repeat(2001)), "MESSAGE_TOO_LONG");
            outsider.error("CHAT_SEND", sendPayload(group, "Không được gửi"), "NOT_MEMBER");
            outsider.error("CHAT_HISTORY", object("groupId", group, "recipientId", null, "beforeId", null, "limit", 50), "NOT_MEMBER");
            try (var anonymous = app.connect()) { anonymous.error("CHAT_SEND", sendPayload(group, "Chưa đăng nhập"), "AUTH_REQUIRED"); }
        }
    }

    @Test void cursorPaginationIsAscendingWithoutGapsDuplicatesOrOffsetInstability() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var a = app.account("paging01"); var b = app.account("paging02"); var c = app.account("paging03");
            JsonNode group = a.create("Lịch sử nhiều trang"); long groupId = group.path("id").asLong(); b.join(group); c.join(group);
            List<Long> sent = new ArrayList<>();
            for (var peer : List.of(a, b, c)) for (int index = 0; index < 4; index++) sent.add(peer.send(groupId, "Nội dung " + index).path("id").asLong());
            JsonNode firstPage = a.history(groupId, null, 5);
            assertEquals(sent.subList(7, 12), pageIds(firstPage)); assertTrue(firstPage.path("hasMore").asBoolean());
            long newId = a.send(groupId, "Tin mới trong lúc tải trang cũ").path("id").asLong();
            JsonNode secondPage = a.history(groupId, firstPage.path("messages").get(0).path("id").asLong(), 5);
            assertEquals(sent.subList(2, 7), pageIds(secondPage)); assertTrue(secondPage.path("hasMore").asBoolean());
            JsonNode thirdPage = a.history(groupId, secondPage.path("messages").get(0).path("id").asLong(), 5);
            assertEquals(sent.subList(0, 2), pageIds(thirdPage)); assertFalse(thirdPage.path("hasMore").asBoolean());
            List<Long> recovered = new ArrayList<>(); recovered.addAll(pageIds(thirdPage)); recovered.addAll(pageIds(secondPage)); recovered.addAll(pageIds(firstPage));
            assertEquals(sent, recovered); assertEquals(sent.size(), new HashSet<>(recovered).size());
            assertEquals(newId, a.history(groupId, null, 1).path("messages").get(0).path("id").asLong());
        }
    }

    @Test void editsAndSoftDeletesEnforceOwnershipAndFifteenMinuteWindow() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("owner008"); var author = app.account("author08"); var other = app.account("other008");
            JsonNode group = owner.create("Sửa xóa tin nhắn"); long groupId = group.path("id").asLong(); author.join(group); other.join(group);
            long messageId = author.send(groupId, "Tin ban đầu").path("id").asLong();
            JsonNode edited = author.ok("CHAT_EDIT", object("messageId", messageId, "content", "Tin đã sửa"));
            assertEquals("Tin đã sửa", edited.path("content").asText()); assertTrue(edited.path("editedAt").asLong() > 0);
            owner.requireEvent("CHAT_EVENT", p -> p.path("action").asText().equals("EDIT") && p.path("message").path("id").asLong() == messageId);
            assertEquals("ERROR", other.request("CHAT_DELETE", object("messageId", messageId)).type());
            assertEquals("ERROR", owner.request("CHAT_EDIT", object("messageId", messageId, "content", "Không được sửa của thành viên")).type());
            JsonNode deleted = owner.ok("CHAT_DELETE", object("messageId", messageId));
            assertTrue(deleted.path("deletedAt").asLong() > 0); assertEquals("", deleted.path("content").asText());
            author.requireEvent("CHAT_EVENT", p -> p.path("action").asText().equals("DELETE") && p.path("message").path("id").asLong() == messageId);
            long oldId = author.send(groupId, "Tin quá hạn").path("id").asLong();
            try (var connection = java.sql.DriverManager.getConnection("jdbc:sqlite:" + app.database);
                 var statement = connection.prepareStatement("UPDATE messages SET created_at=? WHERE id=?")) {
                statement.setLong(1, System.currentTimeMillis() - Duration.ofMinutes(16).toMillis()); statement.setLong(2, oldId); assertEquals(1, statement.executeUpdate());
            }
            author.error("CHAT_EDIT", object("messageId", oldId, "content", "Đã quá 15 phút"), "EDIT_WINDOW_EXPIRED");
            author.error("CHAT_DELETE", object("messageId", oldId), "EDIT_WINDOW_EXPIRED");
        }
    }

    @Test void markingReadIsMonotonicAndKickedOrDepartedMembersCannotReadOrReceive() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("owner009"); var reader = app.account("reader09"); var departed = app.account("leave009");
            JsonNode group = owner.create("Nhóm tin chưa đọc"); long groupId = group.path("id").asLong(); reader.join(group); departed.join(group);
            long first = owner.send(groupId, "Tin một").path("id").asLong(); long second = owner.send(groupId, "Tin hai").path("id").asLong();
            assertEquals(2, reader.ok("GROUP_LIST", object()).path("groups").get(0).path("unreadCount").asLong());
            assertEquals(1, reader.ok("CHAT_MARK_READ", object("groupId", groupId, "lastReadMessageId", first)).path("unreadCount").asLong());
            reader.ok("CHAT_MARK_READ", object("groupId", groupId, "lastReadMessageId", second));
            assertEquals(second, reader.ok("CHAT_MARK_READ", object("groupId", groupId, "lastReadMessageId", first)).path("lastReadMessageId").asLong());
            owner.ok("GROUP_KICK", object("groupId", groupId, "userId", reader.userId));
            departed.ok("GROUP_LEAVE", object("groupId", groupId));
            long unseen = owner.send(groupId, "Không gửi cho người đã rời").path("id").asLong();
            for (var peer : List.of(reader, departed)) {
                peer.error("CHAT_HISTORY", object("groupId", groupId, "recipientId", null, "beforeId", null, "limit", 50), "NOT_MEMBER");
                assertNull(peer.event("CHAT_EVENT", p -> p.path("message").path("id").asLong() == unseen, 250));
            }
        }
    }

    @Test void privateMessagesRequireSharedGroupAndReachOnlyTheTwoParticipants() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var a = app.account("private1"); var b = app.account("private2"); var c = app.account("private3");
            a.error("CHAT_SEND", object("groupId", null, "recipientId", b.userId, "content", "Chưa chung nhóm", "clientMsgId", "dm-denied"), "DM_NOT_ALLOWED");
            JsonNode group = a.create("Nhóm để nhắn riêng"); b.join(group); c.join(group);
            JsonNode dm = a.ok("CHAT_SEND", object("groupId", null, "recipientId", b.userId, "content", "Tin riêng", "clientMsgId", "dm-success"));
            long id = dm.path("id").asLong(); assertTrue(dm.path("groupId").isNull());
            b.requireEvent("CHAT_EVENT", p -> p.path("message").path("id").asLong() == id);
            assertNull(c.event("CHAT_EVENT", p -> p.path("message").path("id").asLong() == id, 250));
            JsonNode history = b.ok("CHAT_HISTORY", object("groupId", null, "recipientId", a.userId, "beforeId", null, "limit", 50));
            assertEquals(List.of(id), pageIds(history));
            assertEquals(0, c.ok("CHAT_HISTORY", object("groupId", null, "recipientId", a.userId, "beforeId", null, "limit", 50)).path("messages").size());
            a.ok("GROUP_KICK", object("groupId", group.path("id").asLong(), "userId", b.userId));
            a.error("CHAT_SEND", object("groupId", null, "recipientId", b.userId, "content", "Đã hết chung nhóm", "clientMsgId", "dm-after-kick"), "DM_NOT_ALLOWED");
        }
    }

    @Test void chatRateLimitIsSharedByAllDevicesOfOneUser() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var author = app.account("ratetest1"); var secondDevice = app.resume(author);
            long groupId = author.create("Giới hạn tốc độ").path("id").asLong();
            for (int i = 0; i < 5; i++) author.send(groupId, "Tin " + i);
            secondDevice.error("CHAT_SEND", sendPayload(groupId, "Tin thứ sáu"), "RATE_LIMITED");
            assertEquals(5, author.history(groupId, null, 50).path("messages").size());
        }
    }

    private static com.fasterxml.jackson.databind.node.ObjectNode sendPayload(long groupId, String content) {
        return object("groupId", groupId, "recipientId", null, "content", content, "clientMsgId", UUID.randomUUID().toString());
    }
    private static List<Long> pageIds(JsonNode history) {
        List<Long> result = new ArrayList<>(); history.path("messages").forEach(message -> result.add(message.path("id").asLong())); return result;
    }
}
