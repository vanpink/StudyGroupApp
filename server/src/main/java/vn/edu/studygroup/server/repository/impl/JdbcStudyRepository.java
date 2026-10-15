package vn.edu.studygroup.server.repository.impl;

import vn.edu.studygroup.common.protocol.Protocol;
import vn.edu.studygroup.common.protocol.Course;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.repository.StudyRepository;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** JDBC access to existing study data; not exposed as protocol v1 handlers yet. */
public final class JdbcStudyRepository implements StudyRepository {
    private final Database database;
    private volatile int messageCount;

    public JdbcStudyRepository(Database database) throws SQLException {
        this.database = database;
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM legacy_messages");
             ResultSet result = statement.executeQuery()) {
            result.next();
            messageCount = result.getInt(1);
        }
    }
    // synchronized: các client lần lượt ghi, tránh tranh nhau một tệp database.
    public synchronized String saveMessage(String sender, String content) throws SQLException {
        return saveMessage(Protocol.DEFAULT_CHANNEL, sender, content);
    }

    public synchronized String saveMessage(String channel, String sender, String content) throws SQLException {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String sql = "INSERT INTO legacy_messages(sender, content, created_at, channel) VALUES (?, ?, ?, ?)";
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            // Truyền dữ liệu bằng dấu ? để nội dung tin nhắn không trở thành lệnh SQL.
            statement.setString(1, sender);
            statement.setString(2, content);
            statement.setString(3, time);
            statement.setString(4, channel);
            statement.executeUpdate();
        }
        messageCount++;
        return time;
    }

    public synchronized List<String[]> getHistory() throws SQLException {
        return getHistory(Protocol.DEFAULT_CHANNEL);
    }

    public synchronized List<String[]> getHistory(String channel) throws SQLException {
        List<String[]> messages = new ArrayList<>();
        String sql = "SELECT created_at, sender, content FROM legacy_messages WHERE channel = ? ORDER BY id DESC LIMIT 50";
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, channel);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    messages.add(new String[]{result.getString(1), result.getString(2), result.getString(3)});
                }
            }
        }
        Collections.reverse(messages);
        return messages;
    }

    public synchronized void createChannel(String channel) throws SQLException {
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT OR IGNORE INTO channels(name, course_name) VALUES (?, ?)")) {
            statement.setString(1, channel);
            statement.setString(2, channel);
            statement.executeUpdate();
        }
    }

    public synchronized boolean hasChannel(String channel) throws SQLException {
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM channels WHERE name = ?")) {
            statement.setString(1, channel);
            try (ResultSet result = statement.executeQuery()) { return result.next(); }
        }
    }

    public synchronized List<String> getChannels() throws SQLException {
        List<String> channels = new ArrayList<>();
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT name FROM channels ORDER BY name");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) channels.add(result.getString(1));
        }
        return channels;
    }

    public synchronized List<Course> getCourses() throws SQLException {
        List<Course> courses = new ArrayList<>();
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT name, course_name, class_name, lecturer, school FROM channels ORDER BY course_name, class_name, school, lecturer");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) courses.add(readCourse(result));
        }
        return courses;
    }

    public synchronized Course getCourse(String id) throws SQLException {
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT name, course_name, class_name, lecturer, school FROM channels WHERE name = ?")) {
            statement.setString(1, id);
            try (ResultSet result = statement.executeQuery()) { return result.next() ? readCourse(result) : null; }
        }
    }

    private Course readCourse(ResultSet result) throws SQLException {
        return new Course(result.getString(1), result.getString(2), result.getString(3), result.getString(4), result.getString(5));
    }

    public synchronized Course createCourse(String subject, String className, String lecturer, String school) throws SQLException {
        // Khác lớp/giảng viên/trường là học phần khác, dù trùng tên môn.
        try (Connection connection = database.openConnection();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT OR IGNORE INTO channels(name, course_name, class_name, lecturer, school) VALUES (?, ?, ?, ?, ?)");
             PreparedStatement select = connection.prepareStatement(
                     "SELECT name, course_name, class_name, lecturer, school FROM channels WHERE course_name=? AND class_name=? AND lecturer=? AND school=?")) {
            insert.setString(1, java.util.UUID.randomUUID().toString());
            String[] fields = {subject, className, lecturer, school};
            for (int i = 0; i < fields.length; i++) {
                insert.setString(i + 2, fields[i]);
                select.setString(i + 1, fields[i]);
            }
            insert.executeUpdate();
            try (ResultSet result = select.executeQuery()) {
                if (!result.next()) throw new SQLException("Không tạo được học phần.");
                return readCourse(result);
            }
        }
    }

    public synchronized boolean completeCourse(Course course) throws SQLException {
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE channels SET course_name=?, class_name=?, lecturer=?, school=? WHERE name=? AND class_name='' AND lecturer='' AND school='' AND name<>'Chung'")) {
            statement.setString(1, course.subject);
            statement.setString(2, course.className);
            statement.setString(3, course.lecturer);
            statement.setString(4, course.school);
            statement.setString(5, course.id);
            return statement.executeUpdate() == 1;
        }
    }

    // Mỗi tên hiển thị có một đánh giá trong mỗi kênh; gửi lại sẽ cập nhật.
    public synchronized void saveReview(String channel, String reviewer, int stars, String comment) throws SQLException {
        String sql = "INSERT INTO reviews(channel, reviewer, stars, comment, created_at) VALUES (?, ?, ?, ?, ?) "
                + "ON CONFLICT(channel, reviewer) DO UPDATE SET stars=excluded.stars, comment=excluded.comment, created_at=excluded.created_at";
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, channel);
            statement.setString(2, reviewer);
            statement.setInt(3, stars);
            statement.setString(4, comment);
            statement.setString(5, LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            statement.executeUpdate();
        }
    }

    public synchronized List<String[]> getReviews(String channel) throws SQLException {
        List<String[]> reviews = new ArrayList<>();
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT created_at, reviewer, stars, comment FROM reviews WHERE channel = ? ORDER BY created_at DESC, reviewer LIMIT 50")) {
            statement.setString(1, channel);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) reviews.add(new String[]{result.getString(1), result.getString(2), result.getString(3), result.getString(4)});
            }
        }
        return reviews;
    }

    public synchronized String[] getReviewSummary(String channel) throws SQLException {
        try (Connection connection = database.openConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*), COALESCE(AVG(stars), 0) FROM reviews WHERE channel = ?")) {
            statement.setString(1, channel);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return new String[]{result.getString(1), String.format(java.util.Locale.ROOT, "%.1f", result.getDouble(2))};
            }
        }
    }

    public int getMessageCount() { return messageCount; }
    public Path getFile() { return database.getFile(); }
}

