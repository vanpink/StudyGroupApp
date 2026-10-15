package vn.edu.studygroup.server;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;
import static vn.edu.studygroup.server.Phase4Support.*;

class GroupIntegrationTest {
    @TempDir Path directory;

    @Test void createsJoinsListsAndDetailsGroupWithRandomInvitation() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("owner001"); var member = app.account("member01");
            JsonNode group = owner.create("Lập trình Java"); long id = group.path("id").asLong();
            assertTrue(id > 0); assertEquals(owner.userId, group.path("ownerId").asLong());
            assertEquals(1, group.path("memberCount").asInt());
            assertTrue(group.path("inviteCode").asText().matches("[A-HJ-NP-Z2-9]{8}"));
            member.join(group);
            JsonNode detail = member.ok("GROUP_DETAIL", object("groupId", id));
            assertEquals(SetOf(owner.userId, member.userId), ids(detail.path("members"), "userId"));
            assertEquals(2, detail.path("group").path("memberCount").asInt());
            assertEquals("OWNER", role(detail.path("members"), owner.userId));
            assertEquals("MEMBER", role(detail.path("members"), member.userId));
            assertEquals(SetOf(id), ids(member.ok("GROUP_LIST", object()).path("groups"), "id"));
        }
    }

    @Test void rejectsBadInviteDuplicateJoinAndInvalidGroupFields() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("owner002"); var member = app.account("member02");
            JsonNode group = owner.create("Nhóm học");
            member.error("GROUP_JOIN", object("inviteCode", "ZZZZZZZZ"), "INVALID_INVITE_CODE");
            member.join(group);
            member.error("GROUP_JOIN", object("inviteCode", group.path("inviteCode").asText()), "ALREADY_MEMBER");
            for (String name : new String[]{" ", "ab", "x".repeat(51)})
                owner.error("GROUP_CREATE", object("name", name, "description", "", "courseCode", null), "VALIDATION_FAILED");
            owner.error("GROUP_CREATE", object("name", "Valid group", "description", "x".repeat(301), "courseCode", null), "VALIDATION_FAILED");
        }
    }

    @Test void enforcesConfiguredGroupAndMembershipLimits() throws Exception {
        try (var app = new Phase4Support(directory, 2, 2, 60000)) {
            var owner = app.account("owner003"); var member = app.account("member03"); var third = app.account("third003");
            JsonNode first = owner.create("Nhóm thứ nhất");
            owner.create("Nhóm thứ hai");
            owner.error("GROUP_CREATE", object("name", "Nhóm thứ ba", "description", "", "courseCode", null), "LIMIT_REACHED");
            member.join(first);
            third.error("GROUP_JOIN", object("inviteCode", first.path("inviteCode").asText()), "GROUP_FULL");
            JsonNode other = third.create("Nhóm bên ngoài");
            owner.error("GROUP_JOIN", object("inviteCode", other.path("inviteCode").asText()), "LIMIT_REACHED");
        }
    }

    @Test void outsiderAndOrdinaryMemberCannotPerformOwnerOperations() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("owner004"); var member = app.account("member04"); var outsider = app.account("outside4");
            JsonNode group = owner.create("Phân quyền nhóm"); long id = group.path("id").asLong(); member.join(group);
            outsider.error("GROUP_DETAIL", object("groupId", id), "NOT_MEMBER");
            outsider.error("GROUP_LEAVE", object("groupId", id), "NOT_MEMBER");
            member.error("GROUP_UPDATE", object("groupId", id, "name", "Bị sửa trái phép", "description", "", "courseCode", null), "NOT_OWNER");
            member.error("GROUP_REGEN_INVITE", object("groupId", id), "NOT_OWNER");
            member.error("GROUP_KICK", object("groupId", id, "userId", owner.userId), "NOT_OWNER");
            member.error("GROUP_TRANSFER_OWNER", object("groupId", id, "userId", member.userId), "NOT_OWNER");
            member.error("GROUP_DELETE", object("groupId", id, "archive", false), "NOT_OWNER");
            try (var anonymous = app.connect()) {
                anonymous.error("GROUP_LIST", object(), "AUTH_REQUIRED");
                anonymous.error("GROUP_CREATE", object("name", "Anonymous", "description", "", "courseCode", null), "AUTH_REQUIRED");
            }
        }
    }

    @Test void ownerMustTransferBeforeLeavingAndNewOwnerCanKick() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("owner005"); var next = app.account("member05"); var kicked = app.account("kicked05");
            JsonNode group = owner.create("Chuyển trưởng nhóm"); long id = group.path("id").asLong(); next.join(group); kicked.join(group);
            assertEquals("ERROR", owner.request("GROUP_LEAVE", object("groupId", id)).type());
            owner.ok("GROUP_TRANSFER_OWNER", object("groupId", id, "userId", next.userId));
            JsonNode detail = next.ok("GROUP_DETAIL", object("groupId", id));
            assertEquals(next.userId, detail.path("group").path("ownerId").asLong());
            assertEquals("OWNER", role(detail.path("members"), next.userId));
            assertEquals("MEMBER", role(detail.path("members"), owner.userId));
            owner.ok("GROUP_LEAVE", object("groupId", id));
            next.ok("GROUP_KICK", object("groupId", id, "userId", kicked.userId));
            kicked.error("GROUP_DETAIL", object("groupId", id), "NOT_MEMBER");
            assertEquals(SetOf(next.userId), ids(next.ok("GROUP_DETAIL", object("groupId", id)).path("members"), "userId"));
        }
    }

    @Test void updatesMetadataAndRegeneratesInvitationWithoutAcceptingOldCode() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("owner006"); var newcomer = app.account("newcomer6");
            JsonNode group = owner.create("Nhóm ban đầu"); long id = group.path("id").asLong();
            JsonNode updated = owner.ok("GROUP_UPDATE", object("groupId", id, "name", "Nhóm Java nâng cao", "description", "Ôn tập cùng nhau", "courseCode", "INT123"));
            assertEquals("Nhóm Java nâng cao", updated.path("name").asText());
            assertEquals("INT123", updated.path("courseCode").asText());
            JsonNode regenerated = owner.ok("GROUP_REGEN_INVITE", object("groupId", id));
            assertNotEquals(group.path("inviteCode").asText(), regenerated.path("inviteCode").asText());
            newcomer.error("GROUP_JOIN", object("inviteCode", group.path("inviteCode").asText()), "INVALID_INVITE_CODE");
            newcomer.join(regenerated);
        }
    }

    @Test void archivesWithoutLosingHistoryAndDeletesRelatedRowsConsistently() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("owner007"); var member = app.account("member07");
            JsonNode archived = owner.create("Nhóm lưu trữ"); long archivedId = archived.path("id").asLong(); member.join(archived);
            owner.send(archivedId, "Lưu tin này");
            owner.ok("GROUP_DELETE", object("groupId", archivedId, "archive", true));
            assertTrue(owner.ok("GROUP_DETAIL", object("groupId", archivedId)).path("group").path("archived").asBoolean());
            assertEquals(1, member.history(archivedId, null, 50).path("messages").size());
            assertEquals("ERROR", member.request("CHAT_SEND", object("groupId", archivedId, "recipientId", null, "content", "Không được gửi", "clientMsgId", "archive-send")).type());
            JsonNode removed = owner.create("Nhóm sẽ xóa"); long removedId = removed.path("id").asLong(); member.join(removed);
            owner.send(removedId, "Tin sẽ bị xóa cùng nhóm");
            owner.ok("GROUP_DELETE", object("groupId", removedId, "archive", false));
            member.error("GROUP_DETAIL", object("groupId", removedId), "GROUP_NOT_FOUND");
            try (var connection = java.sql.DriverManager.getConnection("jdbc:sqlite:" + app.database);
                 var statement = connection.prepareStatement("SELECT (SELECT COUNT(*) FROM group_members WHERE group_id=?) + (SELECT COUNT(*) FROM messages WHERE group_id=?)")) {
                statement.setLong(1, removedId); statement.setLong(2, removedId);
                try (var rows = statement.executeQuery()) { assertTrue(rows.next()); assertEquals(0, rows.getLong(1)); }
            }
        }
    }

    private static java.util.Set<Long> SetOf(Long... values) { return java.util.Set.of(values); }
    private static String role(JsonNode members, long userId) {
        for (JsonNode member : members) if (member.path("userId").asLong() == userId) return member.path("role").asText();
        fail("Member missing: " + userId); return "";
    }
}
