package vn.edu.studygroup.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.common.dto.DuelData.*;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static vn.edu.studygroup.server.Phase4Support.*;

class AnswerModesTest {
    @TempDir Path dir;

    private QuizSave quiz(Long group) {
        var options = Map.of("A","1","B","2","C","3","D","4");
        var rows = new ArrayList<QuestionInput>();
        for (int i=0;i<11;i++) rows.add(new QuestionInput(i==1?"Chọn các số chẵn":"Số nhỏ nhất?",
                options,i==1?Set.of("B","D"):Set.of("A")));
        return new QuizSave(0,group,group==null?"PUBLIC_BANK":"GROUP_BANK","Toán","Số học","Ôn tập",rows);
    }

    @Test void cannotSubmitSeveralChoicesForSingleAnswer() throws Exception {
        try (var app = new Phase4Support(dir)) {
            var user = app.account("singlechoice");
            long id = user.ok("QUIZ_SAVE",JSON.valueToTree(quiz(null))).get("id").asLong();
            var detail = user.ok("QUIZ_DETAIL",object("id",id,"groupId",null));
            var answers = new ArrayList<PracticeAnswer>();
            for (var row : detail.get("questions"))
                answers.add(new PracticeAnswer(row.get("id").asLong(),List.of("B","D")));
            var sheet=user.ok("QUIZ_OPEN",object("id",id,"groupId",null));
            assertEquals(1,sheet.get("multipleIds").size());
            assertTrue(sheet.findValues("key").isEmpty());
            user.error("QUIZ_SUBMIT",object("quizId",id,"answers",answers),"VALIDATION_FAILED");
            for (int i=0;i<answers.size();i++)
                answers.set(i,new PracticeAnswer(answers.get(i).questionId(),i==1?List.of("B","D"):List.of("B")));
            var result=user.ok("QUIZ_GRADE",object("quizId",id,"answers",answers));
            assertEquals("A",result.get("marks").get(0).get("key").get(0).asText());
            assertEquals("B",result.get("marks").get(0).get("selected").get(0).asText());
            assertEquals(2,result.get("marks").get(1).get("key").size());

            var group=user.create("Nhóm ôn tập");
            long gid=group.get("id").asLong();
            long privateId=user.ok("QUIZ_SAVE",JSON.valueToTree(quiz(gid))).get("id").asLong();
            var room=user.ok("DUEL_CREATE",object("groupId",gid,"quizId",privateId,"questionSeconds",15));
            user.error("DUEL_REVIEW",object("roomId",room.get("id").asLong()),"VALIDATION_FAILED");
            var outsider=app.account("otherlearner");
            outsider.error("DUEL_REVIEW",object("roomId",room.get("id").asLong()),"NOT_MEMBER");
            long rid=room.get("id").asLong();
            var peer=app.account("roompartner");
            peer.join(group);
            peer.ok("DUEL_JOIN",object("groupId",gid,"code",room.get("code").asText()));
            user.ok("DUEL_START",object("roomId",rid));
            assertFalse(user.ok("DUEL_PLAY_STATE",object("roomId",rid)).get("multiple").asBoolean());
            user.error("DUEL_ANSWER",object("roomId",rid,"questionIndex",0,"selectedOptions",List.of("A","B")),"VALIDATION_FAILED");
            user.ok("DUEL_ANSWER",object("roomId",rid,"questionIndex",0,"selectedOptions",List.of("A")));
            user.error("DUEL_REVIEW",object("roomId",rid),"VALIDATION_FAILED");
            // Advance only this temporary fixture to the terminal state without waiting for eleven real deadlines.
            var repo=new vn.edu.studygroup.server.repository.impl.JdbcDuelRepository(
                    new vn.edu.studygroup.server.repository.Database(app.database));
            repo.transaction(tx->{tx.finishRoom(rid,System.currentTimeMillis());return null;});
            var mine=user.ok("DUEL_REVIEW",object("roomId",rid)).get("marks");
            assertEquals(11,mine.size());
            assertEquals("A",mine.get(0).get("selected").get(0).asText());
            assertTrue(peer.ok("DUEL_REVIEW",object("roomId",rid)).get("marks").get(0).get("selected").isEmpty());
        }
    }
}
