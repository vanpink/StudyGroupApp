package vn.edu.studygroup.client.ui.workspace;

import vn.edu.studygroup.client.service.DuelClientService;
import vn.edu.studygroup.client.ui.controller.PracticeSession;
import vn.edu.studygroup.client.ui.view.DuelPanel;
import vn.edu.studygroup.client.ui.view.QuizBuilderDialog;
import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.common.ui.component.Dialogs;
import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** ServiceLoader entry for the shared quiz bank, group duel and leaderboard. */
public final class DuelTab implements WorkspaceTab {
    private final DuelPanel view = new DuelPanel();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> { Thread t=new Thread(r,"studygroup-duel");t.setDaemon(true);return t; });
    private final AtomicBoolean polling = new AtomicBoolean();
    private WorkspaceContext context;
    private DuelClientService service;
    private Long groupId;
    private long roomId;
    private PracticeSession draft;
    private Set<Long> multipleIds=Set.of();
    private AnswerReview completed;
    private long roomQuiz;
    private boolean reviewingRoom;
    private boolean graded, submitting;
    private long groupVersion;
    private long opening;
    private boolean connected=true, closed;
    private final javax.swing.Timer poll = new javax.swing.Timer(800,e->pollState());

    @Override public String id(){return "duel";}
    @Override public String title(){return "Duel";}
    @Override public String icon(){return "duel";}
    @Override public JComponent createView(){return view;}
    @Override public void bind(WorkspaceContext value){context=value;view.viewer(value.userId());service=new DuelClientService(value.collaboration());wire();load(false);}
    @Override public void onGroupChanged(Long id) {
        groupVersion++;
        opening++;
        groupId = id;
        roomId = 0;
        poll.stop();
        view.quizzes.clearSelection();
        view.showQuizzes(List.of(), false);
        view.loadingPractice(false);
        view.groupChanged(id);
        if (id == null && view.scope.getSelectedIndex() == 1) view.scope.setSelectedIndex(0);
        if (draft == null) view.showCard("bank");
        load(false);
    }
    @Override public void onConnectionChanged(boolean value) {
        connected = value;
        view.setOnline(value);
        if (value) {
            load(false);
            if (roomId > 0) poll.start();
        } else {
            poll.stop();
            view.bankStatus.setText("Mất kết nối. Đang chờ kết nối lại.");
        }
        if (draft != null && !graded && !submitting) updateProgress();
    }
    @Override public void onEvent(String type,Object event){if(!"DUEL_EVENT".equals(type)||!(event instanceof vn.edu.studygroup.common.dto.DuelData.DuelEvent duel)||!java.util.Objects.equals(groupId,duel.groupId()))return;if(duel.roomId()>0&&duel.roomId()==roomId)pollState();else load(false);}
    @Override public void onThemeChanged(){view.refreshTheme();}

    private void wire(){
        view.search.addActionListener(e->load(false));view.refresh.addActionListener(e->load(false));
        view.keyword.addActionListener(e->load(false));view.scope.addActionListener(e->load(false));view.subject.addActionListener(e->load(false));
        view.quizzes.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                opening++;
                view.loadingPractice(false);
            }
        });
        view.practice.addActionListener(e -> openPractice());
        var panel = view.practicePanel;
        panel.onSelection(() -> {
            if (draft == null || graded || submitting) return;
            draft.select(panel.selected());
            updateProgress();
        });
        panel.previous.addActionListener(e -> showQuestion(draft.index()-1));
        panel.next.addActionListener(e -> advancePractice());
        panel.seeAnswers.addActionListener(e -> {
            if (completed != null && draft != null) showReview(draft.detail(),completed,false);
        });
        view.review.back.addActionListener(e -> view.showCard(reviewingRoom ? "game" : "practice"));
        view.reviewRoom.addActionListener(e -> openRoomReview());
        panel.retry.addActionListener(e -> beginPractice(draft.detail()));
        panel.back.addActionListener(e -> leavePractice());
        view.create.addActionListener(e->builder(List.of()));view.importFile.addActionListener(e->importFile());
        view.deleteQuiz.addActionListener(e->deleteSelected());view.createRoom.addActionListener(e->createRoom());view.joinRoom.addActionListener(e->joinRoom());
        view.start.addActionListener(e->startRoom());view.submit.addActionListener(e->submit());view.backBank.addActionListener(e->{poll.stop();roomId=0;view.showCard("bank");});
        view.leaderboard.addActionListener(e->leaderboard());view.openLeaderboard.addActionListener(e->leaderboard());view.backLeaderboard.addActionListener(e->view.showCard("bank"));
    }
    private void openPractice() {
        QuizSummary quiz = view.selectedQuiz();
        if (!ready() || quiz == null || !"PUBLIC_BANK".equals(quiz.scope())) return;
        long request = ++opening;
        view.loadingPractice(true);
        async(() -> service.open(new QuizId(quiz.id(), null)), sheet -> {
            if (request != opening) return;
            view.loadingPractice(false);
            var detail=sheet.detail();
            if (detail.quiz().id() != quiz.id() || !"PUBLIC_BANK".equals(detail.quiz().scope())) {
                view.bankStatus.setText("Đề đã thay đổi. Hãy tải lại kho đề.");
                return;
            }
            multipleIds=sheet.multipleIds();
            beginPractice(detail);
        }, failure -> {
            if (request != opening) return;
            view.loadingPractice(false);
            view.bankStatus.setText(message(failure));
        });
    }

    private void beginPractice(QuizDetail detail) {
        completed=null;
        draft = new PracticeSession(detail);
        graded = false;
        submitting = false;
        showQuestion(0);
        view.showCard("practice");
    }

    private void showQuestion(int index) {
        draft.move(index);
        view.practicePanel.question(draft.detail().quiz(), draft.question(), draft.choices(), draft.answered(),multipleIds.contains(draft.question().id()));
        updateProgress();
    }

    private void updateProgress() {
        var panel = view.practicePanel;
        panel.progress(draft.answered(), draft.detail().questions().size(), draft.index());
        panel.next.setEnabled(connected || draft.firstBlank() >= 0 || draft.index()+1 < draft.detail().questions().size());
        if (!connected) panel.status.setText("Đáp án được giữ lại. Chờ kết nối để nộp bài.");
    }

    private void advancePractice() {
        if (draft == null || submitting || graded) return;
        if (draft.index()+1 < draft.detail().questions().size() || draft.firstBlank() >= 0) {
            int next = draft.index()+1;
            if (next == draft.detail().questions().size() && draft.firstBlank() == draft.index()) {
                view.practicePanel.status.setText("Chọn ít nhất một đáp án cho câu này để nộp bài.");
                return;
            }
            showQuestion(next < draft.detail().questions().size() ? next : draft.firstBlank());
            return;
        }
        if (!ready()) return;
        var attempt = draft;
        var submission = attempt.submission();
        submitting = true;
        view.practicePanel.busy(true,attempt.index());
        async(attempt, () -> service.gradeWithAnswers(submission), review -> {
            if (draft != attempt) return;
            submitting = false;
            graded = true;
            completed=review;
            view.practicePanel.result(review.score());
        }, failure -> {
            if (draft != attempt) return;
            submitting = false;
            view.practicePanel.busy(false,attempt.index());
            updateProgress();
            view.practicePanel.status.setText(message(failure));
        });
    }

    private void leavePractice() {
        if (draft != null && !graded && draft.answered() > 0 &&
                !Dialogs.confirm(view,"Thoát bài làm?", "Các đáp án của lượt này sẽ mất khi về kho đề.", "Thoát")) return;
        draft = null;
        submitting = false;
        view.showCard("bank");
    }

    private void load(boolean append){if(!ready())return;String scope=switch(view.scope.getSelectedIndex()){case 1->"GROUP_BANK";case 2->"PUBLIC_BANK";default->null;};String subject=view.subject.getSelectedItem()==null?"":view.subject.getSelectedItem().toString().strip();String keyword=view.keyword.getText().strip();long before=append?nextCursor:0;Long selectedGroup=groupId;view.bankStatus.setText("Đang tải kho đề…");
        async(()->service.list(new QuizQuery(selectedGroup,scope,subject.startsWith("Tất cả")||subject.isBlank()?null:subject,keyword.isBlank()?null:keyword,before,50)),page->{view.showQuizzes(page.items(),append);nextCursor=page.nextCursor();view.bankStatus.setText(page.items().isEmpty()?"Chưa có đề phù hợp với bộ lọc.":"Đã tải "+page.items().size()+" bộ đề.");},failure->view.bankStatus.setText(message(failure)));}
    private long nextCursor;
    private void builder(List<QuestionInput> initial){if(!ready())return;QuizSave save=QuizBuilderDialog.show(view,groupId,initial);if(save==null)return;view.bankStatus.setText("Đang lưu bộ đề…");async(()->service.save(save),value->{view.bankStatus.setText("Đã lưu bộ đề.");load(false);},failure->view.bankStatus.setText(message(failure)));}
    private void importFile(){if(!ready())return;JFileChooser chooser=new JFileChooser();chooser.setDialogTitle("Chọn đề trắc nghiệm .txt, .csv hoặc .json");if(chooser.showOpenDialog(view)!=JFileChooser.APPROVE_OPTION)return;Path path=chooser.getSelectedFile().toPath();view.bankStatus.setText("Đang đọc và kiểm tra tệp…");worker.submit(()->{try{List<QuestionInput> questions=vn.edu.studygroup.client.service.QuizFileParser.parse(path);SwingUtilities.invokeLater(()->{if(!closed)builder(questions);});}catch(Exception failure){SwingUtilities.invokeLater(()->{if(!closed)view.bankStatus.setText(message(failure));});}});}
    private void deleteSelected(){QuizSummary quiz=view.selectedQuiz();if(quiz==null||!ready())return;if(!Dialogs.confirm(view,"Xóa bộ đề?","Bộ đề và các câu hỏi trong đó sẽ bị xóa.","Xóa"))return;Long selectedGroup=groupId;async(()->service.delete(new QuizId(quiz.id(),selectedGroup)),value->{view.bankStatus.setText("Đã xóa bộ đề.");load(false);},failure->view.bankStatus.setText(message(failure)));}
    private void createRoom(){QuizSummary quiz=view.selectedQuiz();if(!ready()||groupId==null||quiz==null||!"GROUP_BANK".equals(quiz.scope())||!groupId.equals(quiz.groupId()))return;JSpinner seconds=new JSpinner(new SpinnerNumberModel(30,15,120,5));if(JOptionPane.showConfirmDialog(view,seconds,"Thời gian mỗi câu (15–120 giây)",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;int duration=(Integer)seconds.getValue();long selectedGroup=groupId;async(()->service.create(new RoomCreate(selectedGroup,quiz.id(),duration)),room->{showRoom(room.id());},failure->view.bankStatus.setText(message(failure)));}
    private void joinRoom(){if(!ready()||groupId==null)return;String code=JOptionPane.showInputDialog(view,"Nhập mã phòng 6 ký tự:","Vào phòng Duel",JOptionPane.QUESTION_MESSAGE);if(code==null||code.isBlank())return;long selectedGroup=groupId;async(()->service.join(new RoomJoin(selectedGroup,code.strip().toUpperCase(java.util.Locale.ROOT))),room->showRoom(room.id()),failure->view.bankStatus.setText(message(failure)));}
    private void showRoom(long id){roomId=id;poll.start();view.showCard("game");pollState();}
    private void startRoom(){if(roomId<=0||!ready())return;async(()->service.start(new RoomId(roomId)),room->pollState(),failure->view.gameStatus.setText(message(failure)));}
    private void submit(){if(roomId<=0||!ready())return;Set<String> selected=view.selectedAnswers();if(selected.isEmpty()){view.gameStatus.setText("Chọn ít nhất một đáp án.");return;}view.submit.setEnabled(false);async(()->service.answer(new AnswerSubmit(roomId,currentQuestion,selected)),ack->{view.gameStatus.setText("Đã gửi đáp án. Điểm nhận được: "+ack.scoreAwarded()+".");pollState();},failure->{view.submit.setEnabled(true);view.gameStatus.setText(message(failure));});}
    private int currentQuestion;
    private void pollState(){if(roomId<=0||!ready()||!polling.compareAndSet(false,true))return;long id=roomId;worker.submit(()->{try{PlayState play=service.playState(new RoomId(id));DuelState state=play.state();SwingUtilities.invokeLater(()->{if(closed||id!=roomId)return;currentQuestion=state.questionIndex();roomQuiz=state.room().quizId();view.showGame(state,context.userId(),play.multiple());if("FINISHED".equals(state.room().status()))poll.stop();});}catch(Exception failure){SwingUtilities.invokeLater(()->{if(!closed)view.gameStatus.setText(message(failure));});}finally{polling.set(false);}});}
    private void openRoomReview() {
        if (!ready() || roomId<=0 || groupId==null) return;
        long room=roomId, quiz=roomQuiz, group=groupId;
        view.gameStatus.setText("Đang tải bài làm…");
        record Reviewed(QuizDetail detail,AnswerReview answers) {}
        async(() -> new Reviewed(service.detail(new QuizId(quiz,group)),service.reviewRoom(new RoomId(room))),
                result -> { if(roomId==room) {view.gameStatus.setText(" ");showReview(result.detail(),result.answers(),true);} },
                failure -> view.gameStatus.setText(message(failure)));
    }
    private void showReview(QuizDetail detail, AnswerReview answers, boolean room) {
        try {
            view.review.display(detail,answers);
            reviewingRoom=room;
            view.showCard("review");
        } catch(IllegalArgumentException mismatch) {
            if(room) view.gameStatus.setText(message(mismatch));
            else view.bankStatus.setText(message(mismatch));
        }
    }
    private void leaderboard(){if(!ready()||groupId==null)return;long selectedGroup=groupId;async(()->service.leaderboard(new LeaderboardQuery(selectedGroup,100)),board->{if(draft==null)view.showLeaderboard(board);},failure->view.bankStatus.setText(message(failure)));}
    private boolean ready(){if(closed||!connected||service==null){view.bankStatus.setText("Chưa kết nối tới máy chủ.");return false;}return true;}
    private <T> void async(Callable<T> task, java.util.function.Consumer<T> success,
                           java.util.function.Consumer<Exception> error) {
        async(null, task, success, error);
    }

    private <T> void async(PracticeSession activePractice, Callable<T> task,
                           java.util.function.Consumer<T> success, java.util.function.Consumer<Exception> error) {
        long version = groupVersion;
        java.util.function.BooleanSupplier valid = () -> !closed &&
                (activePractice == null ? version == groupVersion : draft == activePractice);
        worker.submit(() -> {
            try {
                T value = task.call();
                SwingUtilities.invokeLater(() -> {
                    if (valid.getAsBoolean())
                        success.accept(value);
                });
            } catch (Exception failure) {
                if (context != null && failure instanceof IOException
                        && !(failure instanceof vn.edu.studygroup.client.service.AuthFailure))
                    context.disconnected().accept(failure);
                SwingUtilities.invokeLater(() -> {
                    if (valid.getAsBoolean())
                        error.accept(failure);
                });
            }
        });
    }
    private static String message(Exception failure){String text=failure.getMessage();return text==null||text.isBlank()?"Không thể hoàn tất thao tác Duel. Hãy thử lại.":text;}
    @Override public void close(){closed=true;poll.stop();worker.shutdownNow();}
}
