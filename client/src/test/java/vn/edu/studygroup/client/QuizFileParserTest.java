package vn.edu.studygroup.client;

import org.junit.jupiter.api.Test;
import vn.edu.studygroup.client.service.QuizFileParser;
import vn.edu.studygroup.client.service.DuelClientService;
import vn.edu.studygroup.client.service.CollaborationService;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class QuizFileParserTest {
    @Test void parsesElevenTxtQuestionsAndMultipleCorrectOptions(){
        List<?> questions=assertDoesNotThrow(()->QuizFileParser.parseText(sample()));
        assertEquals(11,questions.size());
        assertEquals(List.of("A","C"),new java.util.TreeSet<>(((vn.edu.studygroup.common.dto.DuelData.QuestionInput)questions.get(0)).correctOptions()).stream().toList());
    }
    @Test void reportsLineAndMinimumQuestionCount(){
        var format=assertThrows(QuizFileParser.QuizParseException.class,()->QuizFileParser.parseText("QUESTION: Demo\nA: one\nANS: Z"));
        assertTrue(format.getMessage().contains("Câu 1"));assertTrue(format.getMessage().contains("đáp án B"));assertTrue(format.getMessage().contains("ít nhất 11"));
        var small=assertThrows(QuizFileParser.QuizParseException.class,()->QuizFileParser.parseText(sample().lines().limit(6).reduce("",(a,b)->a+b+"\n")));
        assertTrue(small.getMessage().contains("ít nhất 11"));
    }
    @Test void parsesCsvAndJsonAndRejectsMalformedRows(){
        String csv="QUESTION,A,B,C,D,ANS\n"+String.join("\n",java.util.stream.IntStream.range(1,12).mapToObj(i->"Question "+i+",one,two,three,four,\""+(i==1?"A,C":"B")+"\"").toList());
        assertEquals(11,assertDoesNotThrow(()->QuizFileParser.parseCsv(csv)).size());
        String json="{\"questions\":["+java.util.stream.IntStream.range(1,12).mapToObj(i->"{\"question\":\"Q"+i+"\",\"A\":\"a\",\"B\":\"b\",\"C\":\"c\",\"D\":\"d\",\"answers\":[\"A\",\"C\"]}").collect(java.util.stream.Collectors.joining(","))+"]}";
        assertEquals(11,assertDoesNotThrow(()->QuizFileParser.parseJson(json)).size());
        var bad=assertThrows(QuizFileParser.QuizParseException.class,()->QuizFileParser.parseCsv("QUESTION,A,B,C,D,ANS\nq,a,b,c,d,Z"));assertTrue(bad.getMessage().contains("ANS chỉ nhận"));
    }
    @Test void duelResponsesPassSharedTransportValidationAndMalformedScopeIsRejected(){
        var summary=new vn.edu.studygroup.common.dto.DuelData.QuizSummary(1,2L,3,"Sinh viên","GROUP_BANK","Java","Đề mẫu","Mô tả",11,10);
        assertDoesNotThrow(()->CollaborationService.validate(summary));
        assertThrows(IllegalArgumentException.class,()->DuelClientService.validate(new vn.edu.studygroup.common.dto.DuelData.QuizSummary(1,null,3,"Sinh viên",null,"Java","Đề","",11,10)));
    }
    private static String sample(){StringBuilder out=new StringBuilder();for(int i=1;i<=11;i++)out.append("QUESTION: Câu hỏi ").append(i).append("\nA: Một\nB: Hai\nC: Ba\nD: Bốn\nANS: ").append(i==1?"A,C":"B").append("\n\n");return out.toString();}
}
