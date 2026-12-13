package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.common.ui.component.Ui;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Browse a completed answer sheet one question at a time. Confined to the EDT. */
public final class AnswerReviewPanel extends JPanel {
    public final JButton back=Ui.button("Quay lại",null,"secondary");
    public final JButton previous=Ui.button("Câu trước",null,"secondary");
    public final JButton next=Ui.button("Câu tiếp",null,"secondary");
    public final JLabel position=Ui.label("",AppTheme.BODY,"text");
    public final JTextArea page=new JTextArea();
    private QuizDetail quiz;
    private Map<Long,Mark> marks=Map.of();
    private int index;

    public AnswerReviewPanel() {
        super(new BorderLayout(AppTheme.M,AppTheme.M));
        setBorder(BorderFactory.createEmptyBorder(AppTheme.L,AppTheme.L,AppTheme.L,AppTheme.L));
        var header=Ui.panel(new BorderLayout(AppTheme.M,0));
        header.add(back,BorderLayout.WEST);
        header.add(position);
        add(header,BorderLayout.NORTH);
        page.setEditable(false);
        page.setLineWrap(true);
        page.setWrapStyleWord(true);
        page.setFont(AppTheme.font(AppTheme.BODY));
        page.setMargin(new Insets(AppTheme.L,AppTheme.L,AppTheme.L,AppTheme.L));
        add(Ui.scroll(page));
        var nav=Ui.panel(new BorderLayout());
        nav.add(previous,BorderLayout.WEST);
        nav.add(next,BorderLayout.EAST);
        add(nav,BorderLayout.SOUTH);
        previous.addActionListener(e -> displayQuestion(index-1));
        next.addActionListener(e -> displayQuestion(index+1));
    }

    public void display(QuizDetail detail,AnswerReview result) {
        var indexed=new HashMap<Long,Mark>();
        result.marks().forEach(m -> indexed.put(m.questionId(),m));
        if(detail.quiz().id()!=result.quizId() || indexed.size()!=detail.questions().size()
                || detail.questions().stream().anyMatch(q -> !indexed.containsKey(q.id())))
            throw new IllegalArgumentException("Nội dung đề và bài làm không khớp.");
        quiz=detail;
        marks=Map.copyOf(indexed);
        displayQuestion(0);
    }
    private void displayQuestion(int i) {
        index=i;
        QuizQuestion q=quiz.questions().get(i);
        Mark mark=marks.get(q.id());
        String verdict=mark.selected().isEmpty()?"Chưa trả lời":mark.matched()?"Đúng":"Sai";
        position.setText("Câu "+(i+1)+" / "+quiz.questions().size()+" · "+verdict);
        var body=new StringBuilder(q.prompt()).append("\n\n");
        for(String k:List.of("A","B","C","D"))
            body.append(k).append(". ").append(q.options().get(k)).append("\n\n");
        body.append("Bạn chọn   ").append(mark.selected().isEmpty()?"Chưa trả lời":keys(mark.selected()))
                .append("\nĐáp án đúng   ").append(keys(mark.key()));
        page.setText(body.toString());
        page.setCaretPosition(0);
        previous.setEnabled(i>0);
        next.setEnabled(i+1<quiz.questions().size());
    }
    private static String keys(Set<String> labels) { return String.join(", ",new TreeSet<>(labels)); }
}
