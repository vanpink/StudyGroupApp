package vn.edu.studygroup.server.repository.impl;

import vn.edu.studygroup.server.service.PasswordHasher;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Idempotently installs the bundled grade-12 public quiz catalog on first use. */
public final class DuelSeedMigration {
    private static final String RESOURCE = "/quiz-seeds/grade12.txt";
    private static final String OWNER = "__studygroup_quiz_bank_seed__";
    private static final SecureRandom RANDOM = new SecureRandom();

    private DuelSeedMigration() { }

    public static int apply(Connection connection) throws SQLException {
        List<SeedQuiz> quizzes;
        try { quizzes = readCatalog(); }
        catch (IOException failure) { throw new SQLException("Could not read bundled grade-12 quiz catalog", failure); }
        long ownerId = ensureCatalogOwner(connection);
        int inserted = 0;
        for (SeedQuiz quiz : quizzes) {
            if (exists(connection, ownerId, quiz.subject(), quiz.title())) continue;
            insert(connection, ownerId, quiz);
            inserted++;
        }
        return inserted;
    }

    private static long ensureCatalogOwner(Connection connection) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("SELECT id FROM users WHERE username=?")) {
            query.setString(1, OWNER);
            try (ResultSet rows = query.executeQuery()) { if (rows.next()) return rows.getLong(1); }
        }
        byte[] randomSecret = new byte[48];
        RANDOM.nextBytes(randomSecret);
        char[] secret = Base64.getEncoder().encodeToString(randomSecret).toCharArray();
        Arrays.fill(randomSecret, (byte) 0);
        String passwordHash;
        try { passwordHash = new PasswordHasher().hash(secret); }
        finally { Arrays.fill(secret, '\0'); }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO users(username,email,full_name,student_id,password_hash,created_at) VALUES(?,?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            insert.setString(1, OWNER);
            insert.setString(2, "quiz-bank@studygroup.invalid");
            insert.setString(3, "Ngân hàng đề StudyGroup");
            insert.setString(4, "");
            insert.setString(5, passwordHash);
            insert.setLong(6, System.currentTimeMillis());
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }
        }
        try (PreparedStatement query = connection.prepareStatement("SELECT id FROM users WHERE username=?")) {
            query.setString(1, OWNER);
            try (ResultSet rows = query.executeQuery()) {
                if (rows.next()) return rows.getLong(1);
            }
        }
        throw new SQLException("Could not create the public quiz catalog owner");
    }

    private static boolean exists(Connection connection, long owner, String subject, String title) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT 1 FROM quiz_sets WHERE owner_id=? AND scope='PUBLIC_BANK' AND subject=? AND title=?")) {
            query.setLong(1, owner); query.setString(2, subject); query.setString(3, title);
            try (ResultSet rows = query.executeQuery()) { return rows.next(); }
        }
    }

    private static void insert(Connection connection, long owner, SeedQuiz quiz) throws SQLException {
        long quizId;
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO quiz_sets(owner_id,group_id,scope,subject,title,description,created_at) VALUES(?,NULL,'PUBLIC_BANK',?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            insert.setLong(1, owner); insert.setString(2, quiz.subject()); insert.setString(3, quiz.title());
            insert.setString(4, quiz.description()); insert.setLong(5, System.currentTimeMillis()); insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Quiz catalog insert returned no ID");
                quizId = keys.getLong(1);
            }
        }
        for (int i = 0; i < quiz.questions().size(); i++) {
            SeedQuestion question = quiz.questions().get(i);
            long questionId;
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO quiz_questions(quiz_id,position,prompt) VALUES(?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                insert.setLong(1, quizId); insert.setInt(2, i); insert.setString(3, question.prompt()); insert.executeUpdate();
                try (ResultSet keys = insert.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Seed question insert returned no ID");
                    questionId = keys.getLong(1);
                }
            }
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO quiz_options(question_id,option_key,option_text,is_correct) VALUES(?,?,?,?)")) {
                for (String key : List.of("A", "B", "C", "D")) {
                    insert.setLong(1, questionId); insert.setString(2, key); insert.setString(3, question.options().get(key));
                    insert.setInt(4, question.answers().contains(key) ? 1 : 0); insert.addBatch();
                }
                insert.executeBatch();
            }
        }
    }

    private static List<SeedQuiz> readCatalog() throws IOException {
        InputStream stream = DuelSeedMigration.class.getResourceAsStream(RESOURCE);
        if (stream == null) throw new IOException("Missing resource " + RESOURCE);
        List<SeedQuiz> quizzes = new ArrayList<>();
        String subject = null, title = null, description = null;
        List<RawQuestion> questions = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line; int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] fields = line.split("\\|", -1);
                if ("SET".equals(fields[0])) {
                    if (subject != null) quizzes.add(finish(subject, title, description, questions, lineNumber));
                    if (fields.length != 4) throw format(lineNumber, "SET cần môn, tên và mô tả");
                    subject = fields[1]; title = fields[2]; description = fields[3]; questions = new ArrayList<>();
                } else if ("Q".equals(fields[0]) && subject != null) {
                    if (fields.length != 3) throw format(lineNumber, "Q cần nội dung câu hỏi và đáp án đúng");
                    if (fields[1].isBlank() || fields[2].isBlank()) throw format(lineNumber, "câu hỏi và đáp án không được để trống");
                    questions.add(new RawQuestion(fields[1], fields[2]));
                } else throw format(lineNumber, "dòng không đúng cấu trúc");
            }
        }
        if (subject != null) quizzes.add(finish(subject, title, description, questions, 0));
        long expectedPerSubject = 10;
        for (String value : List.of("Toán 12", "Sinh học 12", "Hóa học 12"))
            if (quizzes.stream().filter(q -> q.subject().equals(value)).count() != expectedPerSubject)
                throw new IOException("Catalog must contain exactly 10 quizzes for " + value);
        if (quizzes.stream().anyMatch(q -> q.questions().size() < 11)) throw new IOException("Each seeded quiz must contain at least 11 questions");
        return List.copyOf(quizzes);
    }

    private static SeedQuiz finish(String subject, String title, String description, List<RawQuestion> rawQuestions, int line) throws IOException {
        if (subject == null || subject.isBlank() || title == null || title.isBlank() || description == null || description.isBlank())
            throw format(line, "metadata bộ đề không được để trống");
        if (rawQuestions.size() < 11) throw format(line, "mỗi bộ đề cần ít nhất 11 câu, hiện có " + rawQuestions.size());
        List<String> answers = rawQuestions.stream().map(RawQuestion::answer).toList();
        if (answers.stream().distinct().count() < 4) throw format(line, "cần ít nhất bốn đáp án khác nhau để tạo lựa chọn nhiễu");
        List<SeedQuestion> questions = new ArrayList<>();
        for (int i = 0; i < rawQuestions.size(); i++) {
            RawQuestion q = rawQuestions.get(i);
            String[] options = new String[4];
            int correct = i % 4;
            options[correct] = q.answer();
            int other = 0;
            for (int offset = 1; other < 3; offset++) {
                String distractor = answers.get((i + offset) % answers.size());
                if (distractor.equals(q.answer()) || Arrays.asList(options).contains(distractor)) continue;
                for (int slot = 0; slot < options.length; slot++) if (options[slot] == null) { options[slot] = distractor; break; }
                other++;
            }
            Map<String, String> choices = Map.of("A", options[0], "B", options[1], "C", options[2], "D", options[3]);
            questions.add(new SeedQuestion(q.prompt(), choices, Set.of(List.of("A", "B", "C", "D").get(correct))));
        }
        return new SeedQuiz(subject, title, description, List.copyOf(questions));
    }

    private static IOException format(int line, String message) { return new IOException("Quiz seed line " + line + ": " + message); }
    private record SeedQuiz(String subject, String title, String description, List<SeedQuestion> questions) { }
    private record RawQuestion(String prompt, String answer) { }
    private record SeedQuestion(String prompt, Map<String, String> options, Set<String> answers) { }
}
