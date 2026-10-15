package vn.edu.studygroup.server.repository;

import vn.edu.studygroup.common.protocol.Course;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

/** Persistence contract for existing study data, independent of TCP. */
public interface StudyRepository {
    String saveMessage(String sender, String content) throws SQLException;
    String saveMessage(String channel, String sender, String content) throws SQLException;
    List<String[]> getHistory() throws SQLException;
    List<String[]> getHistory(String channel) throws SQLException;
    void createChannel(String channel) throws SQLException;
    boolean hasChannel(String channel) throws SQLException;
    List<String> getChannels() throws SQLException;
    List<Course> getCourses() throws SQLException;
    Course getCourse(String id) throws SQLException;
    Course createCourse(String subject, String className, String lecturer, String school) throws SQLException;
    boolean completeCourse(Course course) throws SQLException;
    void saveReview(String channel, String reviewer, int stars, String comment) throws SQLException;
    List<String[]> getReviews(String channel) throws SQLException;
    String[] getReviewSummary(String channel) throws SQLException;
    int getMessageCount();
    Path getFile();
}

