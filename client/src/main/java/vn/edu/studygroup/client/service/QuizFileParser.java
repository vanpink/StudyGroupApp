package vn.edu.studygroup.client.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import vn.edu.studygroup.common.dto.DuelData.QuestionInput;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/** Strict UTF-8 parser for the documented TXT, CSV and JSON question formats. */
public final class QuizFileParser {
    private static final Set<String> KEYS=Set.of("A","B","C","D");
    private static final List<String> FIELD_ORDER=List.of("QUESTION","A","B","C","D","ANS");
    private static final ObjectMapper JSON=new ObjectMapper();
    private static final Pattern FIELD=Pattern.compile("^(QUESTION|A|B|C|D|ANS):\\s*(.*)$",Pattern.CASE_INSENSITIVE);
    private QuizFileParser() { }
    public static List<QuestionInput> parse(Path path)throws IOException{
        if(path==null||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw new IOException("Hãy chọn tệp đề trắc nghiệm thông thường.");
        long size=Files.size(path);if(size>2_000_000)throw new IOException("Tệp đề không được vượt quá 2 MB.");
        byte[] bytes=Files.readAllBytes(path);String text;
        try{text=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();}
        catch(CharacterCodingException invalid){throw new IOException("Tệp phải được mã hóa UTF-8.",invalid);}
        String name=path.getFileName().toString().toLowerCase(Locale.ROOT);
        if(name.endsWith(".txt"))return parseText(text);if(name.endsWith(".csv"))return parseCsv(text);if(name.endsWith(".json"))return parseJson(text);
        throw new IOException("Chỉ hỗ trợ tệp .txt, .csv hoặc .json.");
    }
    public static List<QuestionInput> parseText(String text)throws QuizParseException{
        List<String> errors=new ArrayList<>();List<QuestionInput> out=new ArrayList<>();Map<String,String> current=null;int start=0;
        String[] lines=(text==null?"":text).split("\\R",-1);
        for(int i=0;i<lines.length;i++){
            String raw=lines[i].strip();if(raw.isEmpty()||raw.startsWith("#"))continue;var matcher=FIELD.matcher(raw);
            if(!matcher.matches()){errors.add("Dòng "+(i+1)+": dùng QUESTION:, A:, B:, C:, D: hoặc ANS:.");continue;}
            String key=matcher.group(1).toUpperCase(Locale.ROOT),value=matcher.group(2).strip();
            if(key.equals("QUESTION")){if(current!=null)appendQuestion(current,start,out,errors);current=new LinkedHashMap<>();start=i+1;}
            if(current==null){errors.add("Dòng "+(i+1)+": câu hỏi phải bắt đầu bằng QUESTION:.");continue;}
            int expected=current.size();if(expected<FIELD_ORDER.size()&&!FIELD_ORDER.get(expected).equals(key))errors.add("Dòng "+(i+1)+": sau "+(expected==0?"đầu câu":FIELD_ORDER.get(expected-1))+" cần trường "+FIELD_ORDER.get(expected)+".");
            if(current.putIfAbsent(key,value)!=null)errors.add("Dòng "+(i+1)+": trường "+key+" bị lặp.");
        }
        if(current!=null)appendQuestion(current,start,out,errors);return finish(out,errors);
    }
    public static List<QuestionInput> parseCsv(String text)throws QuizParseException{
        List<String> errors=new ArrayList<>();List<QuestionInput> out=new ArrayList<>();String[] lines=(text==null?"":text).split("\\R",-1);int first=-1;
        for(int i=0;i<lines.length;i++)if(!lines[i].isBlank()){first=i;break;}
        if(first<0)throw new QuizParseException(List.of("CSV đang trống."));
        List<String> header=parseCsvLine(lines[first],first+1,errors);
        if(header==null||!header.stream().map(s->s.strip().toUpperCase(Locale.ROOT)).toList().equals(List.of("QUESTION","A","B","C","D","ANS")))errors.add("Dòng "+(first+1)+": tiêu đề phải đúng thứ tự QUESTION,A,B,C,D,ANS.");
        for(int i=first+1;i<lines.length;i++){
            if(lines[i].isBlank())continue;List<String> values=parseCsvLine(lines[i],i+1,errors);if(values==null)continue;
            if(values.size()!=6){errors.add("Dòng "+(i+1)+": cần đúng 6 cột QUESTION,A,B,C,D,ANS.");continue;}
            Map<String,String> row=new LinkedHashMap<>();row.put("QUESTION",values.get(0));for(int j=0;j<4;j++)row.put(KEYS.stream().sorted().toList().get(j),values.get(j+1));row.put("ANS",values.get(5));appendQuestion(row,i+1,out,errors);
        }
        return finish(out,errors);
    }
    public static List<QuestionInput> parseJson(String text)throws QuizParseException{
        List<String> errors=new ArrayList<>();List<QuestionInput> out=new ArrayList<>();JsonNode root;
        try{root=JSON.readTree(text==null?"":text);}catch(IOException invalid){throw new QuizParseException(List.of("JSON sai cú pháp: "+invalid.getMessage()));}
        JsonNode questions=root==null?null:root.get("questions");if(root==null||!root.isObject()||questions==null||!questions.isArray()){throw new QuizParseException(List.of("JSON cần một mảng questions."));}
        int index=0;for(JsonNode q:questions){index++;String place="Câu "+index+": ";if(!q.isObject()){errors.add(place+"phải là object.");continue;}
            q.fieldNames().forEachRemaining(key->{if(!Set.of("question","A","B","C","D","answers","ans").contains(key))errors.add(place+"trường không được hỗ trợ: "+key+".");});
            Map<String,String> fields=new LinkedHashMap<>();fields.put("QUESTION",text(q.get("question")));
            for(String key:List.of("A","B","C","D"))fields.put(key,text(q.get(key)));
            JsonNode ans=q.get("answers");if(ans==null)ans=q.get("ans");if(ans!=null&&ans.isArray()){List<String> choices=new ArrayList<>();ans.forEach(v->choices.add(v.asText()));fields.put("ANS",String.join(",",choices));}else fields.put("ANS",text(ans));
            int before=errors.size();QuestionInput parsed=question(fields,index,errors);if(parsed!=null)out.add(parsed);if(errors.size()>before)continue;
        }
        return finish(out,errors);
    }
    private static List<String> parseCsvLine(String line,int number,List<String> errors){
        List<String> values=new ArrayList<>();StringBuilder field=new StringBuilder();boolean quoted=false,closedQuote=false;
        for(int i=0;i<line.length();i++){char c=line.charAt(i);if(quoted){if(c=='"'&&i+1<line.length()&&line.charAt(i+1)=='"'){field.append('"');i++;}else if(c=='"'){quoted=false;closedQuote=true;}else field.append(c);}else if(c==',' ){values.add(field.toString().strip());field.setLength(0);closedQuote=false;}else if(c=='"'&&field.toString().isBlank()&&!closedQuote){field.setLength(0);quoted=true;}else if(closedQuote&&Character.isWhitespace(c)){}else if(closedQuote||c=='"'){errors.add("Dòng "+number+": dấu ngoặc kép đặt sai vị trí.");return null;}else field.append(c);}
        if(quoted){errors.add("Dòng "+number+": dấu ngoặc kép chưa đóng.");return null;}values.add(field.toString().strip());return values;
    }
    private static void appendQuestion(Map<String,String> fields,int line,List<QuestionInput> out,List<String> errors){QuestionInput parsed=question(fields,line,errors);if(parsed!=null)out.add(parsed);}
    private static QuestionInput question(Map<String,String> fields,int line,List<String> errors){
        String prefix=(line>0?"Câu "+line+": ":"");String prompt=fields.getOrDefault("QUESTION","");if(prompt.isBlank())errors.add(prefix+"thiếu nội dung QUESTION.");
        Map<String,String> options=new LinkedHashMap<>();for(String key:List.of("A","B","C","D")){String value=fields.getOrDefault(key,"");if(value.isBlank())errors.add(prefix+"thiếu hoặc rỗng đáp án "+key+".");else options.put(key,value);}
        String answer=fields.getOrDefault("ANS","");Set<String> correct=new TreeSet<>();for(String token:answer.split(",",-1)){String key=token.strip().toUpperCase(Locale.ROOT);if(key.isEmpty())continue;if(!KEYS.contains(key))errors.add(prefix+"ANS chỉ nhận A, B, C, D; gặp '"+key+"'.");else if(!correct.add(key))errors.add(prefix+"ANS bị lặp đáp án "+key+".");}
        if(correct.isEmpty())errors.add(prefix+"ANS cần ít nhất một đáp án đúng, ví dụ ANS: A,C.");
        if(prompt.length()>1000)errors.add(prefix+"nội dung câu hỏi vượt quá 1000 ký tự.");for(var item:options.entrySet())if(item.getValue().length()>500)errors.add(prefix+"đáp án "+item.getKey()+" vượt quá 500 ký tự.");
        return !prompt.isBlank()&&options.size()==4&&!correct.isEmpty()&&prompt.length()<=1000&&options.values().stream().allMatch(v->v.length()<=500)?new QuestionInput(prompt,Map.copyOf(options),Set.copyOf(correct)):null;
    }
    private static List<QuestionInput> finish(List<QuestionInput> questions,List<String> errors)throws QuizParseException{
        if(questions.size()<11)errors.add("Đề phải có ít nhất 11 câu hỏi; hiện có "+questions.size()+" câu hợp lệ.");if(questions.size()>100)errors.add("Đề không được vượt quá 100 câu hỏi.");
        if(!errors.isEmpty())throw new QuizParseException(errors);return List.copyOf(questions);
    }
    private static String text(JsonNode node){return node==null||node.isNull()?"":node.isTextual()?node.asText():"";}
    public static final class QuizParseException extends IOException{
        private final List<String> errors;public QuizParseException(List<String> errors){super(String.join("\n",errors));this.errors=List.copyOf(errors);}public List<String> errors(){return errors;}
    }
}
