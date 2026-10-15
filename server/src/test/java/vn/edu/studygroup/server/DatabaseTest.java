package vn.edu.studygroup.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.common.protocol.Course;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.repository.impl.JdbcStudyRepository;
import java.nio.file.Path;
import java.sql.*;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseTest {
    @TempDir Path directory;
    private Connection raw(Path file) throws SQLException { return DriverManager.getConnection("jdbc:sqlite:" + file); }

    @Test void freshDatabaseAndReopenApplyEachMigrationOnce() throws Exception {
        Path file = directory.resolve("fresh.db");
        new Database(file);
        Database database = new Database(file);
        try (var connection = database.openConnection(); var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT COUNT(*), MAX(version) FROM schema_version")) {
            assertTrue(rows.next());
            assertEquals(Database.SCHEMA_VERSION, rows.getInt(1));
            assertEquals(Database.SCHEMA_VERSION, rows.getInt(2));
        }
    }

    @Test void upgradesLegacySchemaWithoutLosingData() throws Exception {
        Path file = directory.resolve("legacy.db");
        try (var connection = raw(file); var statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE messages(id INTEGER PRIMARY KEY, sender TEXT NOT NULL, content TEXT NOT NULL, created_at TEXT NOT NULL)");
            statement.executeUpdate("INSERT INTO messages VALUES(1, 'An', 'Tin cũ', '2026-09-29')");
            statement.executeUpdate("CREATE TABLE channels(name TEXT PRIMARY KEY)");
            statement.executeUpdate("INSERT INTO channels VALUES('Java cũ')");
        }
        var repository = new JdbcStudyRepository(new Database(file));
        assertEquals("Tin cũ", repository.getHistory("Chung").get(0)[2]);
        assertFalse(repository.getCourse("Java cũ").isComplete());
        repository.saveMessage("Java cũ", "An", "Bình luận cũ");
        repository.saveReview("Java cũ", "An", 5, "Nhận xét cũ");
        assertTrue(repository.completeCourse(new Course("Java cũ", "Java", "D22", "Nguyễn An", "Đại học A")));
        assertFalse(repository.completeCourse(new Course("Java cũ", "Khác", "D23", "Khác", "Khác")));
        var reopened = new JdbcStudyRepository(new Database(file));
        assertEquals("Nguyễn An", reopened.getCourse("Java cũ").lecturer);
        assertEquals("Bình luận cũ", reopened.getHistory("Java cũ").get(0)[2]);
        assertEquals("Nhận xét cũ", reopened.getReviews("Java cũ").get(0)[3]);
        assertEquals(2, reopened.getMessageCount());
    }

    @Test void jdbcPreservesUnicodeAndTreatsSqlAsData() throws Exception {
        Path file = directory.resolve("data.db");
        var repository = new JdbcStudyRepository(new Database(file));
        String subject = "Java '); DROP TABLE messages;-- 😀";
        Course course = repository.createCourse(subject, "CNTT01", "Nguyễn An", "Đại học A");
        assertEquals(course.id, repository.createCourse(subject, "CNTT01", "Nguyễn An", "Đại học A").id);
        assertNotEquals(course.id, repository.createCourse(subject, "CNTT02", "Nguyễn An", "Đại học A").id);
        for (int i = 1; i <= 55; i++) repository.saveMessage(course.id, "An", "Tin " + i);
        assertEquals(50, repository.getHistory(course.id).size());
        assertEquals("Tin 6", repository.getHistory(course.id).get(0)[2]);
        assertEquals("Tin 55", repository.getHistory(course.id).get(49)[2]);
        assertTrue(repository.getHistory("Chung").isEmpty());
        repository.saveReview(course.id, "An", 5, subject);
        repository.saveReview(course.id, "Bình", 3, "Tốt");
        assertArrayEquals(new String[]{"2", "4.0"}, repository.getReviewSummary(course.id));
        repository.saveReview(course.id, "An", 1, "Cập nhật");
        assertArrayEquals(new String[]{"2", "2.0"}, repository.getReviewSummary(course.id));
        assertThrows(SQLException.class, () -> repository.saveReview(course.id, "An", 6, "Sai"));
        var reopened = new JdbcStudyRepository(new Database(file));
        assertEquals(subject, reopened.getCourse(course.id).subject);
        assertEquals(55, reopened.getMessageCount());
        assertEquals(2, reopened.getReviews(course.id).size());
    }

    @Test void rejectsNewerSchema() throws Exception {
        Path file = directory.resolve("future.db");
        new Database(file);
        try (var connection = raw(file); var statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO schema_version VALUES(" + (Database.SCHEMA_VERSION + 1) + ", 'future')");
        }
        assertThrows(SQLException.class, () -> new Database(file));
    }

    @Test void failedMigrationRollsBackAllSchemaChanges() throws Exception {
        Path file = directory.resolve("broken.db");
        try (var connection = raw(file); var statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE channels(wrong_column TEXT)");
        }
        assertThrows(SQLException.class, () -> new Database(file));
        try (var connection = raw(file); var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT COUNT(*) FROM sqlite_master WHERE name IN ('messages','schema_version')")) {
            assertTrue(rows.next());
            assertEquals(0, rows.getInt(1));
        }
    }
}
