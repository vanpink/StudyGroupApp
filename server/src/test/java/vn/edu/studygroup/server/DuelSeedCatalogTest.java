package vn.edu.studygroup.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.repository.impl.JdbcDuelRepository;

import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import static org.junit.jupiter.api.Assertions.*;

class DuelSeedCatalogTest {
    @TempDir Path directory;

    @Test void installsTenElevenQuestionPublicSetsForEachGradeTwelveSubjectExactlyOnce() throws Exception {
        Database database = new Database(directory.resolve("quiz-seeds.db"));
        JdbcDuelRepository repository = new JdbcDuelRepository(database);
        assertEquals(30, repository.seedPublicBank());
        assertEquals(0, repository.seedPublicBank());
        try (var connection = database.openConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT q.subject,COUNT(DISTINCT q.id) sets,MIN(x.question_count) min_questions " +
                             "FROM quiz_sets q JOIN (SELECT quiz_id,COUNT(*) question_count FROM quiz_questions GROUP BY quiz_id) x ON x.quiz_id=q.id " +
                             "WHERE q.scope='PUBLIC_BANK' AND q.owner_id=(SELECT id FROM users WHERE username='__studygroup_quiz_bank_seed__') GROUP BY q.subject");
             ResultSet rows = query.executeQuery()) {
            int subjects = 0;
            while (rows.next()) {
                subjects++;
                assertEquals(10, rows.getInt("sets"), rows.getString("subject"));
                assertTrue(rows.getInt("min_questions") >= 11, rows.getString("subject"));
            }
            assertEquals(3, subjects);
        }
    }
}
