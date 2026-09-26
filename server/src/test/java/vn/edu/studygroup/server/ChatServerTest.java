package vn.edu.studygroup.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.common.protocol.Protocol;
import vn.edu.studygroup.server.network.ChatServer;
import vn.edu.studygroup.server.repository.Database;
import java.io.*;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class ChatServerTest {
    @TempDir Path directory;

    @Test
    void broadcastsVietnameseAndKeepsHistoryAfterRestart() throws Exception {
        Path file = directory.resolve("chat.db");
        ChatServer server = new ChatServer();
        server.start(0, file);
        try (Peer an = new Peer(server.getPort(), "An"); Peer binh = new Peer(server.getPort(), "Bình")) {
            String content = "Học SQL | tiếng Việt 😀 '); DROP TABLE messages;--";
            an.send("MSG|" + content);
            String reply = an.read();
            assertEquals(reply, binh.read());
            assertTrue(reply.startsWith("MSG|"));
            assertEquals(content, reply.split("\\|", 4)[3]);
            assertEquals(1, server.getMessageCount());
            binh.send("MSG|   ");
            assertTrue(binh.read().startsWith("ERROR|"));
            assertEquals(1, server.getMessageCount());
            an.send("HISTORY");
            assertEquals("HISTORY" + reply.substring(3), an.read());
            assertEquals("END", an.read());
            server.stop();
            assertNull(an.read());
            assertNull(binh.read());
        } finally {
            server.stop();
        }
        ChatServer restarted = new ChatServer();
        restarted.start(0, file);
        try (Peer peer = new Peer(restarted.getPort(), "Lan")) {
            assertEquals(1, restarted.getMessageCount());
            peer.send("HISTORY");
            assertTrue(peer.read().contains("Học SQL | tiếng Việt"));
            assertEquals("END", peer.read());
        } finally {
            restarted.stop();
        }
        assertEquals(1, new Database(file).getHistory().size());
    }

    @Test
    void requiresJoinAndRejectsOversizedFrames() throws Exception {
        ChatServer server = new ChatServer();
        server.start(0, directory.resolve("limits.db"));
        try {
            try (Peer peer = new Peer(server.getPort(), null)) {
                peer.send("MSG|chưa có tên");
                assertTrue(peer.read().startsWith("ERROR|"));
                assertNull(peer.read());
            }
            try (Peer peer = new Peer(server.getPort(), null)) {
                peer.send("JOIN|a|b");
                assertTrue(peer.read().startsWith("ERROR|"));
                assertNull(peer.read());
            }
            try (Peer peer = new Peer(server.getPort(), "An")) {
                peer.send("NOT_A_COMMAND");
                assertTrue(peer.read().startsWith("ERROR|"));
                peer.send("MSG|" + "x".repeat(2001));
                assertTrue(peer.read().startsWith("ERROR|"));
                peer.send("x".repeat(Protocol.MAX_LINE + 1));
                assertNull(peer.read());
            }
            assertEquals(0, server.getMessageCount());
        } finally {
            server.stop();
        }
    }

    @Test
    void waitsForNewlineAndDropsUnfinishedMessage() throws Exception {
        ChatServer server = new ChatServer();
        server.start(0, directory.resolve("lines.db"));
        try {
            try (Peer peer = new Peer(server.getPort(), "An")) {
                peer.socket.getOutputStream().write("MSG|Đã nhận".getBytes(StandardCharsets.UTF_8));
                peer.socket.getOutputStream().flush();
                peer.socket.setSoTimeout(200);
                assertThrows(SocketTimeoutException.class, peer::read);
                assertEquals(0, server.getMessageCount());
                peer.socket.setSoTimeout(3000);
                peer.socket.getOutputStream().write('\n');
                peer.socket.getOutputStream().flush();
                assertTrue(peer.read().endsWith("|Đã nhận"));
                peer.socket.getOutputStream().write("MSG|Chưa hết dòng".getBytes(StandardCharsets.UTF_8));
                peer.socket.shutdownOutput();
                assertNull(peer.read());
            }
            assertEquals(1, server.getMessageCount());
        } finally {
            server.stop();
        }
    }

    @Test
    void historyReturnsOnlyLatestFiftyInOrder() throws Exception {
        Database database = new Database(directory.resolve("history.db"));
        for (int index = 1; index <= 55; index++) database.saveMessage("An", "Tin " + index);
        assertEquals(55, database.getMessageCount());
        assertEquals(50, database.getHistory().size());
        assertEquals("Tin 6", database.getHistory().get(0)[2]);
        assertEquals("Tin 55", database.getHistory().get(49)[2]);
    }

    private static class Peer implements AutoCloseable {
        final Socket socket;
        final BufferedReader reader;
        final PrintWriter writer;

        Peer(int port, String name) throws IOException {
            socket = new Socket("127.0.0.1", port);
            socket.setSoTimeout(3000);
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            writer = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            if (name != null) {
                send("JOIN|" + name);
                assertEquals("OK|" + name, read());
            }
        }

        void send(String line) { writer.println(line); }
        String read() throws IOException { return Protocol.readLine(reader); }
        @Override public void close() throws IOException { socket.close(); }
    }
}
