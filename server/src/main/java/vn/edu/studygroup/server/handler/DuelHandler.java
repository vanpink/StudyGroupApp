package vn.edu.studygroup.server.handler;

import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.common.dto.StudyJson;
import vn.edu.studygroup.common.error.*;
import vn.edu.studygroup.common.protocol.codec.MessageCodec;
import vn.edu.studygroup.common.protocol.message.*;
import vn.edu.studygroup.server.service.*;
import vn.edu.studygroup.server.session.ClientSession;
import java.time.Clock;
import java.util.Set;

/** Authenticated TCP routes for the quiz banks and group duels. */
public final class DuelHandler implements MessageHandler {
    public static final Set<String> TYPES=Set.of("QUIZ_LIST","QUIZ_DETAIL","QUIZ_SUBMIT","QUIZ_SAVE","QUIZ_DELETE",
            "QUIZ_OPEN","QUIZ_GRADE","DUEL_PLAY_STATE","DUEL_REVIEW","DUEL_CREATE","DUEL_JOIN","DUEL_START","DUEL_STATE","DUEL_ANSWER","DUEL_LEADERBOARD");
    private final DuelService service;
    private final IpRateLimiter writes=new IpRateLimiter(60,Clock.systemUTC());
    public DuelHandler(DuelService service){this.service=service;}

    @Override public Message handle(Message request,ClientSession session)throws RequestException{
        if(session.userId()==null)throw new RequestException(ErrorCode.AUTH_REQUIRED,"Vui lòng đăng nhập.",false);
        if(!Set.of("QUIZ_LIST","QUIZ_DETAIL","DUEL_STATE","DUEL_PLAY_STATE","DUEL_LEADERBOARD").contains(request.type())&&!writes.allow(Long.toString(session.userId())))
            throw new RequestException(ErrorCode.RATE_LIMITED,"Bạn thao tác quá nhanh. Hãy chờ rồi thử lại.",false);
        try{
            long user=session.userId();Object response=switch(request.type()){
                case "QUIZ_LIST"->service.list(user,StudyJson.read(request.payload(),QuizQuery.class));
                case "QUIZ_DETAIL"->service.detail(user,StudyJson.read(request.payload(),QuizId.class));
                case "QUIZ_OPEN"->service.open(user,StudyJson.read(request.payload(),QuizId.class));
                case "QUIZ_GRADE"->service.gradeWithAnswers(StudyJson.read(request.payload(),PracticeSubmission.class));
                case "DUEL_PLAY_STATE"->service.playState(user,StudyJson.read(request.payload(),RoomId.class));
                case "DUEL_REVIEW"->service.roomReview(user,StudyJson.read(request.payload(),RoomId.class));
                case "QUIZ_SUBMIT"->service.grade(StudyJson.read(request.payload(),PracticeSubmission.class));
                case "QUIZ_SAVE"->service.save(user,StudyJson.read(request.payload(),QuizSave.class));
                case "QUIZ_DELETE"->new Done(service.delete(user,StudyJson.read(request.payload(),QuizId.class)));
                case "DUEL_CREATE"->service.create(user,StudyJson.read(request.payload(),RoomCreate.class));
                case "DUEL_JOIN"->service.join(user,StudyJson.read(request.payload(),RoomJoin.class));
                case "DUEL_START"->service.start(user,StudyJson.read(request.payload(),RoomId.class));
                case "DUEL_STATE"->service.state(user,StudyJson.read(request.payload(),RoomId.class));
                case "DUEL_ANSWER"->service.answer(user,StudyJson.read(request.payload(),AnswerSubmit.class));
                case "DUEL_LEADERBOARD"->service.leaderboard(user,StudyJson.read(request.payload(),LeaderboardQuery.class));
                default->throw new RequestException(ErrorCode.UNSUPPORTED_TYPE,"Unsupported Duel request",false);
            };
            Message reply=request.reply(MessageType.valueOf(request.type()),StudyJson.write(response));
            try{new MessageCodec(session.maxMessageBytes()).encode(reply);return reply;}
            catch(ProtocolException tooLarge){throw new RequestException(ErrorCode.MESSAGE_TOO_LARGE,"Phản hồi quá lớn. Hãy giới hạn bộ đề hoặc bảng xếp hạng.",false);}
        }catch(RequestException failure){throw failure;}
        catch(IllegalArgumentException failure){throw new RequestException(ErrorCode.VALIDATION_FAILED,"Dữ liệu Duel không hợp lệ.",false);}
        catch(Exception failure){org.slf4j.LoggerFactory.getLogger(DuelHandler.class).warn("Duel request failed; payload omitted",failure);throw new RequestException(ErrorCode.INTERNAL_ERROR,"Không thể xử lý yêu cầu Duel. Vui lòng thử lại.",false);}
    }
}
