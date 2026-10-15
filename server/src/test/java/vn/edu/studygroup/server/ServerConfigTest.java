package vn.edu.studygroup.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.server.config.ServerConfig;
import java.io.IOException;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class ServerConfigTest {
    @TempDir Path directory;
    @Test void loadsDefaultsAndResolvesOverridesBesideConfig() throws Exception {
        assertEquals(5050, ServerConfig.load(null).port());
        Path file = directory.resolve("server.properties");
        Files.writeString(file, "port=6001\ndb.path=data/test.db\nlog.directory=logs\nmax.message.bytes=2048\n");
        ServerConfig config = ServerConfig.load(file);
        assertEquals(6001, config.port());
        assertEquals(directory.resolve("data/test.db"), config.databasePath());
        assertEquals(directory.resolve("logs"), config.logDirectory());
        assertEquals(2048, config.maxMessageBytes());
    }
    @Test void rejectsInvalidAndUnknownProperties() throws Exception {
        Path file = directory.resolve("server.properties");
        for (String value : new String[]{"port=no", "port=65536", "db.path=", "worker.threads=0", "max.message.bytes=1",
                "session.timeout.ms=10000\nheartbeat.interval.ms=10000", "unknown.option=1"}) {
            Files.writeString(file, value);
            assertThrows(IllegalArgumentException.class, () -> ServerConfig.load(file), value);
        }
        assertThrows(IOException.class, () -> ServerConfig.load(directory.resolve("missing.properties")));
    }
}
