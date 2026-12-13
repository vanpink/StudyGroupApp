package vn.edu.studygroup.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.common.dto.DuelData.*;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static vn.edu.studygroup.server.Phase4Support.*;

class PracticeTcpTest {
    @TempDir Path directory;

    private QuizSave quiz(Long group) {
        var question = new QuestionInput("Chọn các số chẵn", Map.of("A","2","B","3","C","4","D","5"), Set.of("A","C"));
        return new QuizSave(0,group,group == null ? "PUBLIC_BANK" : "GROUP_BANK",
                "Toán","Luyện tập","Số chẵn và số lẻ",Collections.nCopies(11,question));
    }

    @Test void independentPracticeGradesExactSetsWithoutChangingGroupScores() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("practiceowner");
            var learner = app.account("independent");
            long group = owner.create("Nhóm ôn tập").get("id").asLong();
            long id = owner.ok("QUIZ_SAVE",JSON.valueToTree(quiz(null))).get("id").asLong();
            var detail = learner.ok("QUIZ_DETAIL",object("id",id,"groupId",null));
            assertTrue(detail.findValues("correctOptions").isEmpty());
            var answers = new ArrayList<PracticeAnswer>();
            for (var question : detail.get("questions"))
                answers.add(new PracticeAnswer(question.get("id").asLong(), List.of("C","A")));
            long first = answers.get(0).questionId();
            answers.set(0,new PracticeAnswer(first,List.of("A")));
            var submission = object("quizId",id,"answers",answers);
            var result = learner.ok("QUIZ_SUBMIT",submission);
            assertEquals(10,result.get("correct").asInt());
            assertEquals(11,result.get("total").asInt());
            assertEquals(3,result.size());
            assertEquals(result,learner.ok("QUIZ_SUBMIT",submission));
            assertTrue(owner.ok("DUEL_LEADERBOARD",object("groupId",group,"limit",10)).get("entries").isEmpty());

            learner.error("QUIZ_SUBMIT",object("quizId",id,"answers",answers.subList(1,11)),"VALIDATION_FAILED");
            for (var invalid : List.of(answers.get(1),new PracticeAnswer(first,List.of("E")),
                    new PracticeAnswer(first,List.of()),new PracticeAnswer(first,List.of("A","A")),
                    new PracticeAnswer(first+1000,List.of("A")))) {
                answers.set(0,invalid);
                learner.error("QUIZ_SUBMIT",object("quizId",id,"answers",answers),"VALIDATION_FAILED");
            }
            long privateId = owner.ok("QUIZ_SAVE",JSON.valueToTree(quiz(group))).get("id").asLong();
            owner.error("QUIZ_SUBMIT",object("quizId",privateId,"answers",answers),"VALIDATION_FAILED");
            long other = owner.create("Nhóm khác").get("id").asLong();
            owner.error("DUEL_CREATE",object("groupId",other,"quizId",privateId,"questionSeconds",30),"NOT_MEMBER");
        }
    }

    @Test void publicSetsCannotOpenRoomsEvenForGroupOwners() throws Exception {
        try (var app = new Phase4Support(directory)) {
            var owner = app.account("roomowner");
            long group = owner.create("Nhóm toán").get("id").asLong();
            long id = owner.ok("QUIZ_SAVE",JSON.valueToTree(quiz(null))).get("id").asLong();
            owner.error("DUEL_CREATE",object("groupId",group,"quizId",id,"questionSeconds",30),"VALIDATION_FAILED");
        }
    }
}
