package vn.edu.studygroup.client.config;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Client endpoint/theme settings; never stores account credentials. */
public record ClientConfig(String host, int port, int connectTimeoutMillis, int requestTimeoutMillis, boolean dark) {
    public ClientConfig {
        if (host == null || host.isBlank() || port < 1 || port > 65535 || connectTimeoutMillis < 100
                || requestTimeoutMillis < 100) throw new IllegalArgumentException("Địa chỉ, cổng hoặc timeout không hợp lệ.");
    }
    public static ClientConfig load(Path file) throws IOException {
        Properties properties = new Properties();
        try (var stream = ClientConfig.class.getResourceAsStream("/client.properties")) {
            if (stream == null) throw new IOException("Thiếu client.properties trong JAR.");
            properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        }
        if (file != null) try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { properties.load(reader); }
        var keys = Set.of("server.host", "server.port", "connect.timeout.ms", "request.timeout.ms", "theme");
        for (String key : properties.stringPropertyNames()) if (!keys.contains(key)) throw new IllegalArgumentException("Cấu hình không hỗ trợ: " + key);
        String theme = properties.getProperty("theme").trim();
        if (!Set.of("light", "dark").contains(theme)) throw new IllegalArgumentException("theme phải là light hoặc dark.");
        return new ClientConfig(properties.getProperty("server.host").trim(), integer(properties, "server.port"),
                integer(properties, "connect.timeout.ms"), integer(properties, "request.timeout.ms"), theme.equals("dark"));
    }
    private static int integer(Properties properties, String key) { return Integer.parseInt(properties.getProperty(key).trim()); }
}
