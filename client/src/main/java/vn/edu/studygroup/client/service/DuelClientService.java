package vn.edu.studygroup.client.service;

import vn.edu.studygroup.client.service.CollaborationService;
import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.common.protocol.message.MessageType;
import javax.swing.SwingUtilities;
import java.io.IOException;
import java.util.*;

/** Typed Duel calls over the existing authenticated length-prefixed TCP connection. */
public final class DuelClientService {
    private final CollaborationService transport;
    public DuelClientService(CollaborationService transport){this.transport=Objects.requireNonNull(transport);}
    public QuizPage list(QuizQuery q)throws IOException{return call(MessageType.QUIZ_LIST,q,QuizPage.class);}
    public QuizDetail detail(QuizId q)throws IOException{return call(MessageType.QUIZ_DETAIL,q,QuizDetail.class);}
    public QuizSheet open(QuizId request) throws IOException {
        var sheet = call(MessageType.QUIZ_OPEN,request,QuizSheet.class);
        if (sheet.detail().quiz().id()!=request.id()) throw new IOException("Bộ đề đã thay đổi. Hãy tải lại.");
        return sheet;
    }
    public PlayState playState(RoomId request) throws IOException {
        return call(MessageType.DUEL_PLAY_STATE,request,PlayState.class);
    }
    public AnswerReview reviewRoom(RoomId request) throws IOException {
        return call(MessageType.DUEL_REVIEW,request,AnswerReview.class);
    }
    public AnswerReview gradeWithAnswers(PracticeSubmission request) throws IOException {
        var review=call(MessageType.QUIZ_GRADE,request,AnswerReview.class);
        if (request.quizId()!=review.quizId() || request.answers().size()!=review.marks().size())
            throw new IOException("Kết quả không khớp với bài làm.");
        return review;
    }
    public PracticeResult grade(PracticeSubmission submission) throws IOException {
        PracticeResult result = call(MessageType.QUIZ_SUBMIT, submission, PracticeResult.class);
        if (result.quizId() != submission.quizId() || result.total() != submission.answers().size())
            throw new IOException("Kết quả không khớp với bài làm. Hãy thử lại.");
        return result;
    }
    public QuizSummary save(QuizSave q)throws IOException{return call(MessageType.QUIZ_SAVE,q,QuizSummary.class);}
    public Done delete(QuizId q)throws IOException{return call(MessageType.QUIZ_DELETE,q,Done.class);}
    public DuelRoom create(RoomCreate q)throws IOException{return call(MessageType.DUEL_CREATE,q,DuelRoom.class);}
    public DuelRoom join(RoomJoin q)throws IOException{return call(MessageType.DUEL_JOIN,q,DuelRoom.class);}
    public DuelRoom start(RoomId q)throws IOException{return call(MessageType.DUEL_START,q,DuelRoom.class);}
    public DuelState state(RoomId q)throws IOException{return call(MessageType.DUEL_STATE,q,DuelState.class);}
    public AnswerAck answer(AnswerSubmit q)throws IOException{return call(MessageType.DUEL_ANSWER,q,AnswerAck.class);}
    public Leaderboard leaderboard(LeaderboardQuery q)throws IOException{return call(MessageType.DUEL_LEADERBOARD,q,Leaderboard.class);}
    private <T>T call(MessageType type,Object payload,Class<T> result)throws IOException{
        if(SwingUtilities.isEventDispatchThread())throw new IllegalStateException("Yêu cầu Duel phải chạy ở luồng nền.");
        T value=transport.call(type,payload,result);validate(value);return value;
    }
    public static void validate(Object value){
        if(value instanceof QuizSummary q){positive(q.id());if(q.groupId()!=null)positive(q.groupId());positive(q.ownerId());text(q.ownerName(),100);if(q.scope()==null||!Set.of("GROUP_BANK","PUBLIC_BANK").contains(q.scope()))bad();text(q.subject(),80);text(q.title(),120);text(q.description(),1000,true);if(q.questionCount()<11||q.questionCount()>100||q.createdAt()<0)bad();}
        else if(value instanceof QuizPage p){if(p.items()==null||p.items().size()>50||p.nextCursor()<0)bad();long previous=Long.MAX_VALUE;for(QuizSummary q:p.items()){validate(q);if(q.id()>=previous)bad();previous=q.id();}}
        else if(value instanceof PracticeResult r){positive(r.quizId());if(r.total()<11||r.total()>100||r.correct()<0||r.correct()>r.total())bad();}
        else if(value instanceof QuizDetail d){validate(d.quiz());if(d.questions()==null||d.questions().size()!=d.quiz().questionCount())bad();for(int i=0;i<d.questions().size();i++){QuizQuestion q=d.questions().get(i);positive(q.id());if(q.index()!=i)bad();text(q.prompt(),1000);options(q.options());}}
        else if(value instanceof DuelRoom r){positive(r.id());positive(r.groupId());positive(r.quizId());text(r.code(),6);text(r.quizTitle(),120);if(!Set.of("WAITING","RUNNING","FINISHED").contains(r.status())||r.questionSeconds()<15||r.questionSeconds()>120||r.questionCount()<11||r.questionCount()>100||r.participants()==null||r.participants().size()>50)bad();positive(r.creatorId());if(r.createdAt()<0||(r.startedAt()!=null&&r.startedAt()<0))bad();for(DuelParticipant p:r.participants()){positive(p.userId());text(p.name(),100);if(p.score()<0||p.correct()<0||p.answered()<p.correct()||p.answered()>r.questionCount()||(p.finishedAt()!=null&&p.finishedAt()<0))bad();}}
        else if(value instanceof DuelState s){validate(s.room());if(s.questionIndex()<0||s.questionIndex()>s.room().questionCount()||s.serverNow()<0||s.questionDeadline()<0)bad();if(s.question()!=null){if(s.question().index()!=s.questionIndex())bad();positive(s.question().id());text(s.question().prompt(),1000);options(s.question().options());}}
        else if(value instanceof AnswerAck a){if(a.questionIndex()<0||a.scoreAwarded()<0||a.room()==null)bad();validate(a.room());}
        else if(value instanceof Leaderboard l){positive(l.groupId());if(l.entries()==null||l.entries().size()>100)bad();int rank=1;for(LeaderboardEntry e:l.entries()){if(e.rank()!=rank++)bad();positive(e.userId());text(e.name(),100);if(e.score()<0||e.correct()<0||e.answered()<e.correct()||e.matches()<1||e.wins()<0||e.wins()>e.matches()||e.accuracyPercent()<0||e.accuracyPercent()>100)bad();}}
        else if(value instanceof QuizSheet sheet) {
            validate(sheet.detail());
            var ids = new HashSet<Long>();
            for (var q:sheet.detail().questions()) ids.add(q.id());
            if (sheet.multipleIds()==null || !ids.containsAll(sheet.multipleIds())) bad();
        } else if (value instanceof PlayState state) {
            validate(state.state());
        } else if (value instanceof AnswerReview review) {
            positive(review.quizId());
            if(review.marks()==null || review.marks().size()<11 || review.marks().size()>100) bad();
            Set<Long> ids=new HashSet<>();
            var keys=Set.of("A","B","C","D");
            for (var row:review.marks()) {
                if(row==null || row.questionId()<=0 || !ids.add(row.questionId()) || row.key()==null
                        || row.key().isEmpty() || row.selected()==null || row.key().stream().anyMatch(k->k==null || !keys.contains(k))
                        || row.selected().stream().anyMatch(k->k==null || !keys.contains(k))) bad();
            }
        }
        else if(value instanceof Done d){if(!d.ok())bad();}
        else bad();
    }
    private static void options(Map<String,String> map){if(map==null||!map.keySet().equals(Set.of("A","B","C","D")))bad();for(String v:map.values())text(v,500);}
    private static void positive(long id){if(id<=0)bad();}
    private static void text(String value,int max){text(value,max,false);}
    private static void text(String value,int max,boolean empty){if(value==null||(!empty&&value.isBlank())||value.length()>max)bad();}
    private static void bad(){throw new IllegalArgumentException("Invalid Duel response");}
}
