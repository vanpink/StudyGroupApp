package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.client.service.QuizDescriptionParser;
import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.common.ui.component.Ui;
import vn.edu.studygroup.common.ui.theme.AppTheme;

import vn.edu.studygroup.common.ui.component.PageDeck;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static vn.edu.studygroup.common.ui.theme.AppTheme.*;

/** Individual practice and score views. All updates run on the Swing event thread. */
public final class PracticePanel extends JPanel {
    public final JButton back = Ui.button("Về kho đề", null, "secondary");
    public final JButton previous = Ui.button("Câu trước", null, "secondary");
    public final JButton next = Ui.button("Câu chưa làm", null, "primary");
    public final JButton seeAnswers = Ui.button("Xem lại từng câu", "log", "primary");
    public final JButton retry = Ui.button("Làm lại", "retry", "secondary");
    public final JLabel status = Ui.label(" ", CAPTION, "muted");
    private final JLabel title = Ui.label(" ", SUBTITLE, "text");
    private final JLabel count = Ui.label(" ", BODY, "text");
    private final JLabel progress = Ui.label(" ", BODY, "muted");
    private final JLabel grade = Ui.label(" ", TITLE, "text");
    private final JLabel summary = Ui.label(" ", BODY, "text");
    private final JTextArea prompt = text(SUBTITLE);
    private final Map<String,AbstractButton> boxes = new LinkedHashMap<>();
    private final Map<String,JTextArea> labels = new LinkedHashMap<>();
    private final PageDeck body = new PageDeck();
    private final JPanel controls = Ui.panel(new BorderLayout(S,0));
    private final JScrollPane scroll;
    private final JPanel sheet = new Sheet();
    private boolean multiple;
    private boolean rendering;
    private Runnable onSelection = () -> {};

    public PracticePanel() {
        super(new BorderLayout(0,M));
        setBorder(BorderFactory.createEmptyBorder(L,L,L,L));
        JPanel top = Ui.panel(new BorderLayout(M,0));
        top.add(back,BorderLayout.WEST);
        top.add(title);
        top.add(progress,BorderLayout.EAST);
        add(top,BorderLayout.NORTH);


        sheet.setLayout(new BoxLayout(sheet,BoxLayout.Y_AXIS));
        sheet.setBorder(BorderFactory.createEmptyBorder(S,M,S,M));
        sheet.putClientProperty("duel.surface","duelSurface");
        sheet.add(row(count, null));
        sheet.add(row(prompt, null));

        scroll = Ui.scroll(sheet);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        body.add(scroll,"questions");
        body.add(resultView(),"result");
        add(body);
        controls.add(previous,BorderLayout.WEST);
        controls.add(status);
        next.setText("Câu tiếp");
        controls.add(next,BorderLayout.EAST);
        add(controls,BorderLayout.SOUTH);
    }

    private JPanel resultView() {
        JPanel center = Ui.panel(new GridBagLayout());
        center.putClientProperty("duel.surface","duelSurface");
        JPanel stack = Ui.panel(new GridLayout(0,1,0,M));
        stack.putClientProperty("duel.surface","duelSurface");
        grade.setHorizontalAlignment(SwingConstants.CENTER);
        summary.setHorizontalAlignment(SwingConstants.CENTER);
        stack.add(grade);
        stack.add(summary);
        stack.add(Ui.label("Bài cá nhân không tính vào xếp hạng nhóm", BODY, "muted"));
        stack.add(seeAnswers);
        stack.add(retry);
        center.add(stack);
        return center;
    }

    private JPanel choice(String key, ButtonGroup group) {
        AbstractButton box = group == null ? new JCheckBox(key) : new JRadioButton(key);
        if (group != null) group.add(box);
        box.setFont(AppTheme.font(BODY));
        box.putClientProperty("duel.choice",true);
        box.setForeground(color("duelText"));
        box.setName("practiceChoice" + key);
        JTextArea label = text(BODY);
        JPanel row = row(label,box);
        label.setForeground(color("duelText"));
        highlight(row,box);
        box.addItemListener(e -> {
            highlight(row,box);
            if (!rendering) onSelection.run();
        });
        label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        label.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (box.isEnabled() && SwingUtilities.isLeftMouseButton(e)) box.doClick(0);
            }
        });
        boxes.put(key,box);
        labels.put(key,label);
        return row;
    }

    private static void highlight(JPanel row,AbstractButton box) {
        String token = box.isSelected() ? "duelRaised" : "duelCard";
        row.putClientProperty("duel.surface",token);
        row.setBackground(color(token));
        box.setBackground(color(token));
        row.repaint();
    }

    private static JPanel row(JComponent content, AbstractButton box) {
        JPanel row = Ui.panel(new BorderLayout(M,0));
        row.setOpaque(true);
        row.setBorder(BorderFactory.createEmptyBorder(S,S,S,S));
        row.putClientProperty("duel.surface",box == null ? "duelSurface" : "duelCard");
        if (box != null) row.add(box,BorderLayout.WEST);
        row.add(content);
        return row;
    }

    private static JTextArea text(int size) {
        JTextArea area = new JTextArea();
        area.setFont(AppTheme.font(size));
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        return area;
    }

    public void onSelection(Runnable action) { onSelection = action; }
    public List<String> selected() {
        return boxes.entrySet().stream().filter(e -> e.getValue().isSelected()).map(Map.Entry::getKey).toList();
    }

    public void question(QuizSummary quiz, QuizQuestion question, List<String> selected, int answered, boolean allowMultiple) {
        rendering = true;
        multiple = allowMultiple;
        boxes.clear();
        labels.clear();
        while (sheet.getComponentCount()>2) sheet.remove(2);
        ButtonGroup group = multiple ? null : new ButtonGroup();
        for (String key:List.of("A","B","C","D")) sheet.add(choice(key,group));
        title.setText(QuizDescriptionParser.plainText(quiz.title()));
        count.setText("Câu " + (question.index()+1) + " / " + quiz.questionCount());
        prompt.setText(question.prompt());
        boxes.forEach((key,box) -> {
            String value = question.options().get(key);
            labels.get(key).setText(value);
            box.getAccessibleContext().setAccessibleName(key + ". " + value);
            box.setSelected(selected.contains(key));
        });
        rendering = false;
        controls.setVisible(true);
        body.open("questions");
        busy(false,question.index());
        progress(answered,quiz.questionCount(),question.index());
        scroll.getViewport().setViewPosition(new Point());
        revalidate();
        repaint();
    }

    public void progress(int answered,int total,int index) {
        progress.setText("Đã trả lời " + answered + " / " + total);
        next.setText(index+1 < total ? "Câu tiếp" : answered == total ? "Nộp bài" : "Câu chưa làm");
        status.setText(multiple ? "Có nhiều đáp án đúng" : "Chọn một đáp án");
    }

    public void busy(boolean sending,int index) {
        boxes.values().forEach(box -> box.setEnabled(!sending));
        previous.setEnabled(!sending && index > 0);
        next.setEnabled(!sending);
        if (sending) status.setText("Đang chấm bài…");
    }

    public void result(PracticeResult score) {
        progress.setText("Kết quả cá nhân");
        grade.setText(String.format(java.util.Locale.forLanguageTag("vi"),"%.1f / 10 điểm",10.0*score.correct()/score.total()));
        summary.setText("Đúng " + score.correct() + " / " + score.total() + " câu");
        controls.setVisible(false);
        body.open("result");
    }

    /** Wrap long questions and options to the viewport, keeping navigation outside the scroll area. */
    static final class Sheet extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r,int o,int d) { return LIST_SCROLL_STEP; }
        @Override public int getScrollableBlockIncrement(Rectangle r,int o,int d) { return Math.max(LIST_SCROLL_STEP,r.height-LIST_SCROLL_STEP); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
