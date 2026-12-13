package vn.edu.studygroup.client.ui.controller;

import vn.edu.studygroup.common.dto.DuelData.*;
import java.util.*;

/** One private draft, confined to the Swing event thread. No room or group identity. */
public final class PracticeSession {
    private final QuizDetail detail;
    private final List<List<String>> answers;
    private int index;

    public PracticeSession(QuizDetail detail) {
        this.detail = detail;
        if (!"PUBLIC_BANK".equals(detail.quiz().scope()) || detail.questions().isEmpty())
            throw new IllegalArgumentException("Hãy chọn một đề trong kho chung.");
        answers = new ArrayList<>(Collections.nCopies(detail.questions().size(), List.of()));
    }

    public QuizDetail detail() { return detail; }
    public int index() { return index; }
    public QuizQuestion question() { return detail.questions().get(index); }
    public List<String> choices() { return answers.get(index); }
    public int answered() { return (int) answers.stream().filter(a -> !a.isEmpty()).count(); }
    public void select(List<String> keys) { answers.set(index, List.copyOf(keys)); }
    public void move(int position) { index = Objects.checkIndex(position, answers.size()); }
    public int firstBlank() { return answers.indexOf(List.of()); }

    public PracticeSubmission submission() {
        if (firstBlank() >= 0) throw new IllegalStateException("Bạn chưa trả lời hết các câu hỏi.");
        List<PracticeAnswer> rows = new ArrayList<>();
        for (int i = 0; i < answers.size(); i++)
            rows.add(new PracticeAnswer(detail.questions().get(i).id(), answers.get(i)));
        return new PracticeSubmission(detail.quiz().id(), List.copyOf(rows));
    }
}
