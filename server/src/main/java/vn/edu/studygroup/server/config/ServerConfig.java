package vn.edu.studygroup.server.config;

import vn.edu.studygroup.common.protocol.codec.MessageCodec;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Properties;
import java.util.Set;

/** Validated server.properties; relative paths resolve beside the external config file. */
public record ServerConfig(String bindAddress, int port, Path databasePath, int maxMessageBytes,
                           int workerThreads, int handshakeTimeoutMillis, int sessionTimeoutMillis,
                           int heartbeatIntervalMillis, int shutdownTimeoutMillis, Path logDirectory,
                           int loginLimitPerMinute, int registerLimitPerMinute,
                           int maxGroupsPerUser, int maxGroupMembers, LearningConfig learning) {
    private static final Set<String> KEYS = Set.of("bind.address", "port", "db.path", "max.message.bytes",
            "worker.threads", "handshake.timeout.ms", "session.timeout.ms", "heartbeat.interval.ms",
            "shutdown.timeout.ms", "log.directory", "login.limit.per.minute", "register.limit.per.minute",
            "groups.max.per.user", "groups.max.members", "documents.directory", "documents.max.bytes",
            "documents.extensions", "deadline.scan.ms");

    public ServerConfig(String bindAddress, int port, Path databasePath, int maxMessageBytes,
                        int workerThreads, int handshakeTimeoutMillis, int sessionTimeoutMillis,
                        int heartbeatIntervalMillis, int shutdownTimeoutMillis, Path logDirectory,
                        int loginLimitPerMinute, int registerLimitPerMinute, int maxGroupsPerUser, int maxGroupMembers) {
        this(bindAddress, port, databasePath, maxMessageBytes, workerThreads, handshakeTimeoutMillis,
                sessionTimeoutMillis, heartbeatIntervalMillis, shutdownTimeoutMillis, logDirectory,
                loginLimitPerMinute, registerLimitPerMinute, maxGroupsPerUser, maxGroupMembers,
                LearningConfig.defaults(databasePath));
    }

    public ServerConfig(String bindAddress, int port, Path databasePath, int maxMessageBytes,
                        int workerThreads, int handshakeTimeoutMillis, int sessionTimeoutMillis,
                        int heartbeatIntervalMillis, int shutdownTimeoutMillis, Path logDirectory,
                        int loginLimitPerMinute, int registerLimitPerMinute) {
        this(bindAddress, port, databasePath, maxMessageBytes, workerThreads, handshakeTimeoutMillis,
                sessionTimeoutMillis, heartbeatIntervalMillis, shutdownTimeoutMillis, logDirectory,
                loginLimitPerMinute, registerLimitPerMinute, 20, 50);
    }

    public ServerConfig(String bindAddress, int port, Path databasePath, int maxMessageBytes,
                        int workerThreads, int handshakeTimeoutMillis, int sessionTimeoutMillis,
                        int heartbeatIntervalMillis, int shutdownTimeoutMillis, Path logDirectory) {
        this(bindAddress, port, databasePath, maxMessageBytes, workerThreads, handshakeTimeoutMillis,
                sessionTimeoutMillis, heartbeatIntervalMillis, shutdownTimeoutMillis, logDirectory, 20, 5);
    }

    public ServerConfig {
        if (learning == null) throw new IllegalArgumentException("Learning configuration is required");
        if (maxGroupsPerUser < 1 || maxGroupsPerUser > 1000 || maxGroupMembers < 2 || maxGroupMembers > 1000)
            throw new IllegalArgumentException("Group limits out of range");
        if (loginLimitPerMinute < 1 || loginLimitPerMinute > 10000 || registerLimitPerMinute < 1 || registerLimitPerMinute > 10000)
            throw new IllegalArgumentException("Auth rate limits must be 1..10000 per minute");
        if (bindAddress == null || bindAddress.isBlank() || port < 0 || port > 65535) throw new IllegalArgumentException("Invalid bind.address or port");
        if (databasePath == null || logDirectory == null) throw new IllegalArgumentException("Paths are required");
        if (maxMessageBytes < 1024 || maxMessageBytes > MessageCodec.HARD_MAX_BYTES) throw new IllegalArgumentException("max.message.bytes must be 1024..16777216");
        if (workerThreads < 1 || workerThreads > 1024) throw new IllegalArgumentException("worker.threads must be 1..1024");
        if (handshakeTimeoutMillis <= 0 || sessionTimeoutMillis <= 0 || heartbeatIntervalMillis <= 0
                || heartbeatIntervalMillis >= sessionTimeoutMillis || shutdownTimeoutMillis <= 0) throw new IllegalArgumentException("Timeouts must be positive; heartbeat interval must be smaller than session timeout");
        databasePath = databasePath.toAbsolutePath().normalize();
        logDirectory = logDirectory.toAbsolutePath().normalize();
    }

    public static ServerConfig load(Path externalFile) throws IOException {
        Properties properties = new Properties();
        try (InputStream input = ServerConfig.class.getResourceAsStream("/server.properties")) {
            if (input == null) throw new IOException("Bundled server.properties is missing");
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        Path base = Path.of("").toAbsolutePath();
        if (externalFile != null) {
            Path file = externalFile.toAbsolutePath().normalize();
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { properties.load(reader); }
            base = file.getParent();
        }
        for (String key : properties.stringPropertyNames()) {
            if (!KEYS.contains(key)) throw new IllegalArgumentException("Unknown server property: " + key);
        }
        return new ServerConfig(value(properties, "bind.address"), number(properties, "port"), base.resolve(value(properties, "db.path")),
                number(properties, "max.message.bytes"), number(properties, "worker.threads"), number(properties, "handshake.timeout.ms"),
                number(properties, "session.timeout.ms"), number(properties, "heartbeat.interval.ms"),
                number(properties, "shutdown.timeout.ms"), base.resolve(value(properties, "log.directory")),
                number(properties, "login.limit.per.minute"), number(properties, "register.limit.per.minute"),
                number(properties, "groups.max.per.user"), number(properties, "groups.max.members"),
                new LearningConfig(base.resolve(value(properties, "documents.directory")), number(properties, "documents.max.bytes"),
                        new java.util.HashSet<>(java.util.Arrays.asList(value(properties, "documents.extensions").toLowerCase(java.util.Locale.ROOT).split("\\s*,\\s*"))),
                        number(properties, "deadline.scan.ms")));
    }

    public ServerConfig withEndpoint(int newPort, Path file) {
        return new ServerConfig(bindAddress, newPort, file, maxMessageBytes, workerThreads, handshakeTimeoutMillis,
                sessionTimeoutMillis, heartbeatIntervalMillis, shutdownTimeoutMillis, logDirectory, loginLimitPerMinute, registerLimitPerMinute,
                maxGroupsPerUser, maxGroupMembers, learning);
    }

    private static String value(Properties properties, String key) {
        String value = properties.getProperty(key, "").trim();
        if (value.isEmpty()) throw new IllegalArgumentException("Missing property: " + key);
        return value;
    }

    private static int number(Properties properties, String key) {
        try { return Integer.parseInt(value(properties, key)); }
        catch (NumberFormatException exception) { throw new IllegalArgumentException("Invalid integer property: " + key, exception); }
    }
}
