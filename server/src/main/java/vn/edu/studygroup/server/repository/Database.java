package vn.edu.studygroup.server.repository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Chỉ lớp này làm việc với SQLite bằng JDBC. */
public class Database {
    private final String url;
    private final Path file;
    private volatile int messageCount;

    public Database(Path file) throws IOException, SQLException {
        this.file = file.toAbsolutePath().normalize();
        Files.createDirectories(this.file.getParent());
        url = "jdbc:sqlite:" + this.file;
        try (Connection connection = DriverManager.getConnection(url);
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS messages ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "sender TEXT NOT NULL, content TEXT NOT NULL, created_at TEXT NOT NULL)");
            try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM messages")) {
                result.next();
                messageCount = result.getInt(1);
            }
        }
    }

    // synchronized: các client lần lượt ghi, tránh tranh nhau một tệp database.
    public synchronized String saveMessage(String sender, String content) throws SQLException {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String sql = "INSERT INTO messages(sender, content, created_at) VALUES (?, ?, ?)";
        try (Connection connection = DriverManager.getConnection(url);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            // Truyền dữ liệu bằng dấu ? để nội dung tin nhắn không trở thành lệnh SQL.
            statement.setString(1, sender);
            statement.setString(2, content);
            statement.setString(3, time);
            statement.executeUpdate();
        }
        messageCount++;
        return time;
    }

    public synchronized List<String[]> getHistory() throws SQLException {
        List<String[]> messages = new ArrayList<>();
        String sql = "SELECT created_at, sender, content FROM messages ORDER BY id DESC LIMIT 50";
        try (Connection connection = DriverManager.getConnection(url);
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                messages.add(new String[]{result.getString(1), result.getString(2), result.getString(3)});
            }
        }
        Collections.reverse(messages);
        return messages;
    }

    public int getMessageCount() { return messageCount; }
    public Path getFile() { return file; }
}
