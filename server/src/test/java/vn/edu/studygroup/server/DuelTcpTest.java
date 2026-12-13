package vn.edu.studygroup.server;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.common.dto.DuelData.*;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static vn.edu.studygroup.server.Phase4Support.*;

/** Exercises quiz bank access and authoritative scoring over the real TCP protocol. */
class DuelTcpTest {
    @TempDir Path directory;
    @Test void groupBankIsMemberOnlyAndServerScoresAnswers(){
        assertDoesNotThrow(()->{
            try(var app=new Phase4Support(directory)){
                var owner=app.account("quizowner");var member=app.account("quizmember");var outsider=app.account("quizoutside");
                JsonNode group=owner.create("Nhóm trắc nghiệm");long groupId=group.path("id").asLong();member.join(group);
                QuizSave quiz=new QuizSave(0,groupId,"GROUP_BANK","Lập trình mạng","TCP cơ bản","Đề mẫu",questions());
                JsonNode saved=owner.ok("QUIZ_SAVE",JSON.valueToTree(quiz));long quizId=saved.path("id").asLong();assertEquals(11,saved.path("questionCount").asInt());
                JsonNode listed=member.ok("QUIZ_LIST",object("groupId",groupId,"scope","GROUP_BANK","subject",null,"keyword",null,"beforeId",0,"limit",50));assertEquals(quizId,listed.path("items").get(0).path("id").asLong());
                outsider.error("QUIZ_LIST",object("groupId",groupId,"scope","GROUP_BANK","subject",null,"keyword",null,"beforeId",0,"limit",50),"NOT_MEMBER");
                JsonNode room=owner.ok("DUEL_CREATE",object("groupId",groupId,"quizId",quizId,"questionSeconds",15));long roomId=room.path("id").asLong();member.requireEvent("DUEL_EVENT",event->event.path("roomId").asLong()==roomId&&event.path("action").asText().equals("ROOM_CREATED"));member.ok("DUEL_JOIN",object("groupId",groupId,"code",room.path("code").asText()));
                owner.ok("DUEL_START",object("roomId",roomId));JsonNode state=owner.ok("DUEL_STATE",object("roomId",roomId));assertEquals(0,state.path("questionIndex").asInt());assertFalse(state.path("question").has("correctOptions"));
                JsonNode ack=owner.ok("DUEL_ANSWER",object("roomId",roomId,"questionIndex",0,"selectedOptions",List.of("A","C")));assertTrue(ack.path("scoreAwarded").asInt()>=1000);member.requireEvent("DUEL_EVENT",event->event.path("roomId").asLong()==roomId&&event.path("action").asText().equals("ANSWER_RECORDED"));
                owner.error("DUEL_ANSWER",object("roomId",roomId,"questionIndex",0,"selectedOptions",List.of("A")),"VALIDATION_FAILED");
                owner.error("QUIZ_DETAIL",object("id",quizId,"groupId",null),"NOT_MEMBER");
            }
        });
    }
    private static List<QuestionInput> questions(){List<QuestionInput> result=new ArrayList<>();for(int i=0;i<11;i++)result.add(new QuestionInput("Câu "+(i+1),Map.of("A","Đáp án A","B","Đáp án B","C","Đáp án C","D","Đáp án D"),Set.of("A","C")));return result;}
}
