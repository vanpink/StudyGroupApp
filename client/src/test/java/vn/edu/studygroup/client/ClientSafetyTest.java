package vn.edu.studygroup.client;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.client.network.ChatClient;
import vn.edu.studygroup.client.service.CollaborationService;
import vn.edu.studygroup.client.session.SessionStore;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.StudyResponses.*;
import javax.swing.*;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ClientSafetyTest {
    @TempDir Path directory;
    @Test void tokenStoreIsEndpointScopedAndRejectsMalformedFiles() throws Exception {
        SessionStore store = new SessionStore(directory, "localhost", 5050);
        String token = "A".repeat(43); store.save(token); assertEquals(token, store.load().orElseThrow());
        assertEquals("token=" + token + "\n", Files.readString(store.file()));
        assertTrue(new SessionStore(directory, "localhost", 5051).load().isEmpty());
        Files.writeString(store.file(), "token=invalid\npassword=must-not-be-read");
        assertTrue(store.load().isEmpty()); assertFalse(Files.exists(store.file()));
        store.save(token); store.clear(); assertTrue(store.load().isEmpty());
    }
    @Test void invalidServerDataIsRejectedBeforeRendering() {
        assertThrows(IllegalArgumentException.class, () -> CollaborationService.validate(new MemberDto(1, "name", "Name", null, 1, true)));
        assertThrows(IllegalArgumentException.class, () -> CollaborationService.validate(new PresenceSnapshot(Arrays.asList(1L, null))));
        assertThrows(IllegalArgumentException.class, () -> CollaborationService.validate(new History(null, false)));
        assertThrows(IllegalArgumentException.class, () -> CollaborationService.validate(message(1, "x".repeat(2001))));
        assertThrows(IllegalArgumentException.class, () -> CollaborationService.validate(new History(List.of(message(2, "ok"), message(1, "ok")), false)));
        assertDoesNotThrow(() -> CollaborationService.validate(message(1, "<html>Văn bản thuần</html>")));
    }
    @Test void socketOperationsCannotRunOnEdt() throws Exception {
        try (ChatClient client = new ChatClient()) {
            SwingUtilities.invokeAndWait(() -> assertThrows(IllegalStateException.class, () -> client.connect("localhost", 5050, 100)));
        }
    }
    private ChatMessageDto message(long id, String content) { return new ChatMessageDto(id, 1L, 1, "Name", null, content, 1, null, null, "msg-" + id); }
}
