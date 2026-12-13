package vn.edu.studygroup.common.protocol.codec;

import org.junit.jupiter.api.Test;
import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.common.dto.StudyJson;
import vn.edu.studygroup.common.protocol.message.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PracticeCodecTest {
    @Test void answerModesAndReviewFramesRoundTrip() throws Exception {
        var options=java.util.Map.of("A","1","B","2","C","3","D","4");
        var quiz=new QuizSummary(1,null,2,"Lan","PUBLIC_BANK","Toán","Số học","Ôn tập",11,1);
        var sheet=new QuizSheet(new QuizDetail(quiz,List.of(new QuizQuestion(9,0,"Chọn số chẵn",options))),java.util.Set.of(9L));
        var review=new AnswerReview(1,List.of(new Mark(9,java.util.Set.of("B"),java.util.Set.of("B","D"))));
        var codec=new MessageCodec(4096);
        for (var type:List.of(MessageType.QUIZ_OPEN,MessageType.DUEL_PLAY_STATE,MessageType.QUIZ_GRADE,MessageType.DUEL_REVIEW)) {
            Object value=switch(type) {
                case QUIZ_OPEN -> sheet;
                case DUEL_PLAY_STATE -> new PlayState(new DuelState(null,0,sheet.detail().questions().get(0),1,1,false),true);
                default -> review;
            };
            var msg=new Message(type.name(),"r",1L,StudyJson.write(value));
            assertEquals(value,StudyJson.read(codec.decode(codec.encode(msg)).payload(),value.getClass()));
        }
    }
    @Test void sharedPracticeRequestAndResultKeepRequestId() throws Exception {
        var codec = new MessageCodec(4096);
        var answers = new PracticeSubmission(12,List.of(new PracticeAnswer(35,List.of("A","C"))));
        var request = new Message(MessageType.QUIZ_SUBMIT.name(),"practice-1",123L,StudyJson.write(answers));
        var decoded = codec.decode(codec.encode(request));
        assertEquals(answers,StudyJson.read(decoded.payload(),PracticeSubmission.class));
        var result = new PracticeResult(12,9,11);
        var reply = codec.decode(codec.encode(decoded.reply(MessageType.QUIZ_SUBMIT,StudyJson.write(result))));
        assertEquals(request.requestId(),reply.requestId());
        assertEquals(result,StudyJson.read(reply.payload(),PracticeResult.class));
    }
}
