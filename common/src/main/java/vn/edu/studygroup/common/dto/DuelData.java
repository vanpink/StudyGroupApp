package vn.edu.studygroup.common.dto;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Typed requests and responses for the shared quiz bank and group duels. */
public final class DuelData {
    private DuelData() { }

    public record QuizQuery(Long groupId, String scope, String subject, String keyword, long beforeId, int limit) { }
    public record QuizSave(long id, Long groupId, String scope, String subject, String title,
                           String description, List<QuestionInput> questions) { }
    public record QuestionInput(String prompt, Map<String, String> options, Set<String> correctOptions) { }
    public record QuizId(long id, Long groupId) { }
    public record Done(boolean ok) { }
    public record QuizSummary(long id, Long groupId, long ownerId, String ownerName, String scope,
                              String subject, String title, String description, int questionCount, long createdAt) { }
    public record QuizPage(List<QuizSummary> items, long nextCursor) { }
    public record QuizQuestion(long id, int index, String prompt, Map<String, String> options) { }
    public record QuizDetail(QuizSummary quiz, List<QuizQuestion> questions) { }
    public record PracticeAnswer(long questionId, List<String> selectedOptions) { }
    public record PracticeSubmission(long quizId, List<PracticeAnswer> answers) { }
    public record PracticeResult(long quizId, int correct, int total) { }

    public record RoomCreate(long groupId, long quizId, int questionSeconds) { }
    public record RoomJoin(long groupId, String code) { }
    public record RoomId(long roomId) { }
    public record AnswerSubmit(long roomId, int questionIndex, Set<String> selectedOptions) { }
    public record DuelRoom(long id, String code, long groupId, long quizId, String quizTitle, String status,
                           long creatorId, int questionSeconds, int questionCount, long createdAt,
                           Long startedAt, List<DuelParticipant> participants) { }
    public record DuelParticipant(long userId, String name, int score, int correct, int answered, Long finishedAt) { }
    public record DuelState(DuelRoom room, int questionIndex, QuizQuestion question,
                            long questionDeadline, long serverNow, boolean answered) { }
    public record AnswerAck(int questionIndex, int scoreAwarded, boolean participantFinished, DuelRoom room) { }
    public record LeaderboardQuery(long groupId, int limit) { }
    public record Leaderboard(long groupId, List<LeaderboardEntry> entries) { }
    public record LeaderboardEntry(int rank, long userId, String name, int score, int correct,
                                   int answered, int matches, int wins, int accuracyPercent) { }
    public record DuelEvent(long groupId, long roomId, String action) { }
    public record QuizSheet(QuizDetail detail, Set<Long> multipleIds) { }
    public record PlayState(DuelState state, boolean multiple) { }
    public record Mark(long questionId, Set<String> selected, Set<String> key) {
        public boolean matched() { return key.equals(selected); }
    }
    public record AnswerReview(long quizId, List<Mark> marks) {
        public PracticeResult score() {
            return new PracticeResult(quizId, (int) marks.stream().filter(Mark::matched).count(), marks.size());
        }
    }
}
