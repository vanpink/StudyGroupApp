package vn.edu.studygroup.client.session;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.util.*;

/** Remembers only the bearer token, in an endpoint-scoped file under the user directory. */
public final class SessionStore {
    private final Path file;
    public SessionStore(Path userDirectory, String host, int port) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest((host + ":" + port).getBytes(StandardCharsets.UTF_8));
            file = userDirectory.resolve(".studygroup").resolve("session-" + HexFormat.of().formatHex(digest).substring(0, 16) + ".properties");
        } catch (NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }
    public Optional<String> load() throws IOException {
        if (!Files.exists(file)) return Optional.empty();
        if (Files.size(file) > 1024) { clear(); return Optional.empty(); }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { properties.load(reader); }
        String token = properties.getProperty("token", "");
        if (properties.size() != 1 || !token.matches("[A-Za-z0-9_-]{43}")) { clear(); return Optional.empty(); }
        return Optional.of(token);
    }
    public void save(String token) throws IOException {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) throw new IOException("Token không hợp lệ.");
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "session-", ".tmp");
        try {
            if (Files.getFileStore(temp).supportsFileAttributeView("posix")) Files.setPosixFilePermissions(temp, PosixFilePermissions.fromString("rw-------"));
            Files.writeString(temp, "token=" + token + "\n", StandardCharsets.UTF_8);
            try { Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException exception) { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }
    public void clear() throws IOException { Files.deleteIfExists(file); }
    public Path file() { return file; }
}
