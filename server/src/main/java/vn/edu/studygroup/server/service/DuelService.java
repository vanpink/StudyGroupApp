package vn.edu.studygroup.server.service;

import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.common.protocol.message.MessageType;
import vn.edu.studygroup.server.repository.impl.JdbcDuelRepository;
import vn.edu.studygroup.server.repository.impl.JdbcDuelRepository.Tx.GroupAccess;
import vn.edu.studygroup.server.session.RealtimeHub;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.Clock;
import java.util.*;

/** Validates bank access, runs server-timed group quizzes and publishes durable score results. */
public final class DuelService {
    private static final List<String> KEYS=List.of("A","B","C","D");
    private static final char[] CODE_CHARS="ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private final JdbcDuelRepository repository;
    private final RealtimeHub realtime;
    private final Clock clock;
    private final SecureRandom random=new SecureRandom();
    private final Object publicBankSeedLock=new Object();
    private volatile boolean publicBankSeeded;
    public DuelService(JdbcDuelRepository repository,RealtimeHub realtime,Clock clock){this.repository=repository;this.realtime=realtime;this.clock=clock;}

    public QuizPage list(long user,QuizQuery q)throws Exception{
        validateQuery(q);
        if(q.scope()==null||"PUBLIC_BANK".equals(q.scope()))ensurePublicBank();
        if(q.groupId()!=null)repository.transaction(tx->{member(tx,q.groupId(),user,false);return null;});
        if(q.groupId()==null&&"GROUP_BANK".equals(q.scope()))throw bad("Chọn một nhóm để xem kho đề riêng.");
        return repository.transaction(tx->{List<QuizSummary> found=tx.quizzes(q,user);boolean more=found.size()>q.limit();List<QuizSummary> page=more?found.subList(0,q.limit()):found;long cursor=more?page.get(page.size()-1).id():0;return new QuizPage(List.copyOf(page),cursor);});
    }
    private void ensurePublicBank()throws SQLException{
        if(publicBankSeeded)return;
        synchronized(publicBankSeedLock){if(!publicBankSeeded){repository.seedPublicBank();publicBankSeeded=true;}}
    }
    public QuizDetail detail(long user,QuizId q)throws Exception{
        if(q==null)throw bad("Bộ đề không hợp lệ.");id(q.id());QuizDetail value=repository.transaction(tx->{QuizSummary quiz=found(tx.quiz(q.id()));quizAccess(tx,quiz,q.groupId(),user);return tx.detail(q.id());});
        return value;
    }
    public QuizSheet open(long user, QuizId request) throws Exception {
        if (request == null) throw bad("Hãy chọn một bộ đề.");
        return repository.transaction(tx -> {
            var quiz = found(tx.quiz(request.id()));
            quizAccess(tx,quiz,request.groupId(),user);
            return new QuizSheet(tx.detail(quiz.id()),tx.multipleIds(quiz.id()));
        });
    }

    public PlayState playState(long user, RoomId request) throws Exception {
        var current = state(user,request);
        var question = current.question();
        boolean multiple = question != null && repository.transaction(tx -> tx.correctOptions(question.id()).size()>1);
        return new PlayState(current,multiple);
    }

    public AnswerReview roomReview(long user, RoomId request) throws Exception {
        if (request == null) throw bad("Hãy chọn phòng.");
        return repository.transaction(tx -> {
            var room = found(tx.room(request.roomId()));
            member(tx,room.groupId(),user,false);
            if (!tx.isParticipant(room.id(),user)) throw denied("Bạn chưa tham gia phòng này.");
            if (!"FINISHED".equals(room.status())) throw bad("Chỉ xem lại khi trận đã kết thúc.");
            var selected = tx.playerAnswers(room.id(),user);
            var marks = new ArrayList<Mark>();
            for (var question : tx.detail(room.quizId()).questions()) {
                marks.add(new Mark(question.id(),selected.getOrDefault(question.id(),Set.of()),tx.correctOptions(question.id())));
            }
            return new AnswerReview(room.quizId(),List.copyOf(marks));
        });
    }

    /** Read-only grading for authenticated practice. Never creates a room or updates standings. */
    public PracticeResult grade(PracticeSubmission submission) throws Exception {
        return gradeWithAnswers(submission).score();
    }

    public AnswerReview gradeWithAnswers(PracticeSubmission submission) throws Exception {
        if (submission == null) throw bad("Chưa có bài làm để chấm.");
        id(submission.quizId());
        return repository.transaction(tx -> {
            QuizSummary quiz = found(tx.quiz(submission.quizId()));
            if (!"PUBLIC_BANK".equals(quiz.scope())) throw bad("Đề nhóm chỉ dùng trong phòng Duel.");
            List<PracticeAnswer> answers = submission.answers();
            if (answers == null || answers.size() != quiz.questionCount() || answers.size() < 11 || answers.size() > 100)
                throw bad("Hãy trả lời đủ các câu hỏi trước khi nộp bài.");
            Map<Long, Set<String>> picks = new HashMap<>();
            for (PracticeAnswer answer : answers) {
                if (answer == null || answer.questionId() <= 0) throw bad("Câu hỏi không hợp lệ.");
                List<String> keys = answer.selectedOptions();
                if (keys == null || keys.isEmpty() || keys.size() > KEYS.size()
                        || keys.stream().anyMatch(k -> k == null || !KEYS.contains(k))
                        || new HashSet<>(keys).size() != keys.size())
                    throw bad("Mỗi câu cần ít nhất một lựa chọn từ A đến D, không lặp lại.");
                if (picks.put(answer.questionId(), Set.copyOf(keys)) != null)
                    throw bad("Có câu trả lời bị lặp. Hãy mở lại đề.");
            }
            var marks = new ArrayList<Mark>();
            for (QuizQuestion question : tx.detail(quiz.id()).questions()) {
                Set<String> selected = picks.get(question.id());
                if (selected == null) throw bad("Bài làm không khớp với đề hiện tại. Hãy mở lại đề.");
                var key = tx.correctOptions(question.id());
                checkChoiceCount(key, selected);
                marks.add(new Mark(question.id(), selected, key));
            }
            return new AnswerReview(quiz.id(), List.copyOf(marks));
        });
    }

    public QuizSummary save(long user,QuizSave q)throws Exception{
        validateQuiz(q);
        if("GROUP_BANK".equals(q.scope()))repository.transaction(tx->{member(tx,q.groupId(),user,true);return null;});
        else if(q.groupId()!=null)throw bad("Đề kho chung không thuộc một nhóm.");
        QuizSummary saved=repository.transaction(tx->{
            if(q.id()>0){QuizSummary old=found(tx.quiz(q.id()));if(old.ownerId()!=user)throw denied("Chỉ người tạo đề được sửa.");if(old.groupId()!=null)member(tx,old.groupId(),user,true);if(tx.quizUsed(q.id()))throw bad("Không thể sửa bộ đề sau khi đã dùng trong trận đấu.");}
            return tx.saveQuiz(user,q,clock.millis());
        });
        if(saved.groupId()!=null)push(saved.groupId(),0,"QUIZ_CHANGED");return saved;
    }
    public boolean delete(long user,QuizId q)throws Exception{
        if(q==null)throw bad("Bộ đề không hợp lệ.");id(q.id());boolean deleted=repository.transaction(tx->{QuizSummary quiz=found(tx.quiz(q.id()));quizAccess(tx,quiz,q.groupId(),user);GroupAccess access=quiz.groupId()==null?null:member(tx,quiz.groupId(),user,true);
            if(tx.quizUsed(q.id()))throw bad("Không thể xóa bộ đề đã dùng trong trận đấu để bảo toàn lịch sử.");
            if(quiz.ownerId()!=user&&(access==null||!"OWNER".equals(access.role())))throw denied("Chỉ người tạo đề hoặc chủ nhóm được xóa.");return tx.deleteQuiz(q.id(),quiz.ownerId());});
        return deleted;
    }
    private static void requireGroupQuiz(QuizSummary quiz, long group) throws RequestException {
        if (!"GROUP_BANK".equals(quiz.scope()))
            throw bad("Đề kho chung dùng để làm bài cá nhân. Hãy chọn đề kho nhóm để tạo phòng Duel.");
        if (!Objects.equals(quiz.groupId(), group))
            throw new RequestException(ErrorCode.NOT_MEMBER,"Đề này không thuộc nhóm đã chọn.",false);
    }

    public DuelRoom create(long user,RoomCreate q)throws Exception{
        if(q==null||q.questionSeconds()<15||q.questionSeconds()>120)throw bad("Thời gian mỗi câu phải từ 15 đến 120 giây.");
        DuelRoom room=repository.transaction(tx->{member(tx,q.groupId(),user,true);QuizSummary quiz=found(tx.quiz(q.quizId()));requireGroupQuiz(quiz,q.groupId());
            if(quiz.questionCount()<11)throw bad("Đề phải có ít nhất 11 câu hỏi.");String code;
            long id=0;for(int attempt=0;attempt<8;attempt++){code=newCode();try{id=tx.createRoom(code,q,user,clock.millis());break;}catch(java.sql.SQLIntegrityConstraintViolationException collision){if(attempt==7)throw collision;}}
            return found(tx.room(id));});push(q.groupId(),room.id(),"ROOM_CREATED");return room;
    }
    public DuelRoom join(long user,RoomJoin q)throws Exception{
        if(q==null||q.code()==null||!q.code().strip().matches("[A-Z2-9]{6}"))throw bad("Mã phòng gồm 6 ký tự A–Z hoặc 2–9.");
        DuelRoom room=repository.transaction(tx->{member(tx,q.groupId(),user,true);DuelRoom found=tx.roomByCode(q.code().strip().toUpperCase(Locale.ROOT),q.groupId());if(found==null)throw new RequestException(ErrorCode.GROUP_NOT_FOUND,"Không tìm thấy phòng Duel trong nhóm này.",false);
            if(!"WAITING".equals(found.status()))throw bad("Phòng đã bắt đầu hoặc đã kết thúc.");if(found.participants().size()>=50)throw bad("Phòng đã đủ 50 người.");
            QuizSummary quiz=found(tx.quiz(found.quizId()));requireGroupQuiz(quiz,q.groupId());tx.join(found.id(),user,clock.millis());return found(tx.room(found.id()));});push(room.groupId(),room.id(),"ROOM_JOINED");return room;
    }
    public DuelRoom start(long user,RoomId q)throws Exception{
        if(q==null||q.roomId()<=0)throw bad("Phòng Duel không hợp lệ.");DuelRoom room=repository.transaction(tx->{DuelRoom current=found(tx.room(q.roomId()));GroupAccess access=member(tx,current.groupId(),user,true);if(!tx.isParticipant(current.id(),user))throw denied("Bạn chưa tham gia phòng này.");
            requireGroupQuiz(found(tx.quiz(current.quizId())), current.groupId());
            if(user!=current.creatorId()&&!"OWNER".equals(access.role()))throw denied("Chỉ người tạo phòng hoặc chủ nhóm được bắt đầu.");if(!"WAITING".equals(current.status()))throw bad("Phòng không còn ở trạng thái chờ.");if(current.participants().size()<2)throw bad("Cần ít nhất hai người chơi để bắt đầu.");tx.startRoom(current.id(),clock.millis());return found(tx.room(current.id()));});push(room.groupId(),room.id(),"ROOM_STARTED");return room;
    }
    public DuelState state(long user,RoomId q)throws Exception{
        long now=clock.millis();return repository.transaction(tx->{DuelRoom room=found(tx.room(q.roomId()));member(tx,room.groupId(),user,false);if(!tx.isParticipant(room.id(),user))throw denied("Bạn chưa tham gia phòng này.");
            if("RUNNING".equals(room.status())&&now-room.startedAt()>=room.questionSeconds()*1000L*room.questionCount()){tx.finishRoom(room.id(),now);room=found(tx.room(room.id()));}
            if(!"RUNNING".equals(room.status()))return new DuelState(room,0,null,0,now,false);
            DuelParticipant self=room.participants().stream().filter(p->p.userId()==user).findFirst().orElseThrow();if(self.finishedAt()!=null)return new DuelState(room,room.questionCount(),null,0,now,true);
            long elapsed=Math.max(0,now-room.startedAt());int index=(int)(elapsed/(room.questionSeconds()*1000L));if(index>=room.questionCount()){tx.finishRoom(room.id(),now);return new DuelState(found(tx.room(room.id())),room.questionCount(),null,0,now,false);}
            long deadline=room.startedAt()+(index+1L)*room.questionSeconds()*1000L;QuizQuestion question=tx.question(room.quizId(),index);return new DuelState(room,index,question,deadline,now,question!=null&&tx.hasAnswer(room.id(),user,question.id()));
        });
    }
    public AnswerAck answer(long user,AnswerSubmit q)throws Exception{
        validateAnswer(q);long now=clock.millis();AnswerAck ack=repository.transaction(tx->{DuelRoom room=found(tx.room(q.roomId()));member(tx,room.groupId(),user,false);if(!tx.isParticipant(room.id(),user))throw denied("Bạn chưa tham gia phòng này.");if(!"RUNNING".equals(room.status()))throw bad("Phòng chưa bắt đầu hoặc đã kết thúc.");
            long elapsed=now-room.startedAt();int current=(int)(elapsed/(room.questionSeconds()*1000L));if(q.questionIndex()!=current||current>=room.questionCount())throw bad("Câu hỏi này đã hết giờ. Hãy tải trạng thái mới nhất.");
            QuizQuestion question=tx.question(room.quizId(),current);if(question==null)throw bad("Không tìm thấy câu hỏi hiện tại.");if(tx.hasAnswer(room.id(),user,question.id()))throw bad("Bạn đã gửi đáp án cho câu này.");
            Set<String> correct=tx.correctOptions(question.id());checkChoiceCount(correct,q.selectedOptions());boolean isCorrect=new TreeSet<>(correct).equals(new TreeSet<>(q.selectedOptions()));long inQuestion=elapsed%(room.questionSeconds()*1000L);int points=isCorrect?1000+(int)Math.max(0,(room.questionSeconds()*1000L-inQuestion)/2):0;
            tx.saveAnswer(room.id(),user,question.id(),q.selectedOptions(),isCorrect,inQuestion,points);boolean finished=current==room.questionCount()-1;if(finished)tx.finishParticipant(room.id(),user,now);if(tx.allFinished(room.id()))tx.finishRoom(room.id(),now);
            return new AnswerAck(current,points,finished,found(tx.room(room.id())));
        });push(ack.room().groupId(),ack.room().id(),"ANSWER_RECORDED");if("FINISHED".equals(ack.room().status()))push(ack.room().groupId(),ack.room().id(),"ROOM_FINISHED");return ack;
    }
    public Leaderboard leaderboard(long user,LeaderboardQuery q)throws Exception{
        if(q==null||q.groupId()<=0||q.limit()<1||q.limit()>100)throw bad("Bảng xếp hạng không hợp lệ.");
        return repository.transaction(tx->{member(tx,q.groupId(),user,false);return tx.leaderboard(q.groupId(),q.limit());});
    }

    private static void checkChoiceCount(Set<String> key, Set<String> selected) throws RequestException {
        if (key.size()==1 && selected.size()!=1) throw bad("Câu hỏi này chỉ được chọn một đáp án.");
    }

    private void push(long groupId,long roomId,String action){try{Set<Long> recipients=repository.transaction(tx->tx.memberIds(groupId));realtime.sendUsers(recipients,MessageType.DUEL_EVENT,new DuelEvent(groupId,roomId,action));}catch(Exception failure){org.slf4j.LoggerFactory.getLogger(DuelService.class).warn("Duel event audience lookup failed; event will be visible on refresh");}}
    private static GroupAccess member(JdbcDuelRepository.Tx tx,Long group, long user,boolean write)throws Exception{
        if(group==null||group<=0)throw bad("Hãy chọn nhóm học.");GroupAccess access=tx.group(group,user);if(access==null)throw new RequestException(ErrorCode.NOT_MEMBER,"Chỉ thành viên nhóm mới được dùng tính năng này.",false);if(write&&access.archived())throw bad("Nhóm đã lưu trữ, không thể thay đổi.");return access;
    }
    private static void quizAccess(JdbcDuelRepository.Tx tx,QuizSummary quiz,Long group,long user)throws Exception{
        if("PUBLIC_BANK".equals(quiz.scope()))return;if(group==null||!Objects.equals(group,quiz.groupId()))throw new RequestException(ErrorCode.NOT_MEMBER,"Đề này chỉ dành cho thành viên của nhóm đã chọn.",false);member(tx,group,user,false);
    }
    private static QuizSummary found(QuizSummary value)throws RequestException{if(value==null)throw new RequestException(ErrorCode.GROUP_NOT_FOUND,"Không tìm thấy bộ đề.",false);return value;}
    private static DuelRoom found(DuelRoom value)throws RequestException{if(value==null)throw new RequestException(ErrorCode.GROUP_NOT_FOUND,"Không tìm thấy phòng Duel.",false);return value;}
    private static RequestException bad(String message){return new RequestException(ErrorCode.VALIDATION_FAILED,message,false);}
    private static RequestException denied(String message){return new RequestException(ErrorCode.NOT_OWNER,message,false);}
    private String newCode(){char[] code=new char[6];for(int i=0;i<code.length;i++)code[i]=CODE_CHARS[random.nextInt(CODE_CHARS.length)];return new String(code);}
    private static void validateQuery(QuizQuery q)throws RequestException{if(q==null||q.beforeId()<0||q.limit()<1||q.limit()>50)throw bad("Bộ lọc kho đề không hợp lệ.");if(q.scope()!=null&&!Set.of("GROUP_BANK","PUBLIC_BANK").contains(q.scope()))throw bad("Phạm vi kho đề không hợp lệ.");if(q.subject()!=null&&q.subject().length()>80)throw bad("Phân loại môn học quá dài.");if(q.keyword()!=null&&q.keyword().length()>100)throw bad("Từ khóa tìm kiếm quá dài.");if(q.groupId()!=null&&q.groupId()<=0)throw bad("Nhóm không hợp lệ.");}
    private static void validateQuiz(QuizSave q)throws RequestException{
        if(q==null||q.id()<0||q.scope()==null||!Set.of("GROUP_BANK","PUBLIC_BANK").contains(q.scope()))throw bad("Thông tin bộ đề không hợp lệ.");
        text(q.subject(),80,"Môn học");text(q.title(),120,"Tên đề");text(q.description(),1000,"Mô tả");if("GROUP_BANK".equals(q.scope())&&(q.groupId()==null||q.groupId()<=0))throw bad("Đề riêng phải gắn với một nhóm.");if("PUBLIC_BANK".equals(q.scope())&&q.groupId()!=null)throw bad("Đề chung không gắn với nhóm.");
        if(q.questions()==null||q.questions().size()<11||q.questions().size()>100)throw bad("Bộ đề phải có từ 11 đến 100 câu hỏi.");for(int i=0;i<q.questions().size();i++){QuestionInput x=q.questions().get(i);if(x==null)throw bad("Câu "+(i+1)+" không hợp lệ.");text(x.prompt(),1000,"Nội dung câu "+(i+1));if(x.options()==null||!x.options().keySet().equals(Set.copyOf(KEYS)))throw bad("Câu "+(i+1)+" phải có đủ đáp án A, B, C, D.");for(String key:KEYS)text(x.options().get(key),500,"Đáp án "+key+" của câu "+(i+1));if(x.correctOptions()==null||x.correctOptions().isEmpty()||x.correctOptions().stream().anyMatch(key->!KEYS.contains(key)))throw bad("Câu "+(i+1)+" cần ít nhất một đáp án đúng A–D.");}
    }
    private static void validateAnswer(AnswerSubmit q)throws RequestException{if(q==null||q.roomId()<=0||q.questionIndex()<0||q.selectedOptions()==null||q.selectedOptions().isEmpty()||q.selectedOptions().size()>4||q.selectedOptions().stream().anyMatch(key->!KEYS.contains(key)))throw bad("Chọn ít nhất một đáp án hợp lệ A–D.");}
    private static void text(String value,int max,String label)throws RequestException{if(value==null||value.isBlank()||value.strip().length()>max)throw bad(label+" không được để trống và tối đa "+max+" ký tự.");}
    private static void id(long value)throws RequestException{if(value<=0)throw bad("Mã dữ liệu không hợp lệ.");}
}
