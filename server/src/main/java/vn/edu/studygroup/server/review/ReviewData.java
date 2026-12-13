package vn.edu.studygroup.server.review;

import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.StudyRequests.*;
import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.repository.impl.*;
import vn.edu.studygroup.server.service.*;
import vn.edu.studygroup.server.session.RealtimeHub;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;

/** Populates a new local workspace through the same services used by the TCP handlers. Single-threaded. */
final class ReviewData {
    private final Database database;
    private final ServerConfig config;
    private final LocalDate today;
    private final ZoneId zone = ZoneId.systemDefault();
    private final RealtimeHub hub = new RealtimeHub();
    private static final int STUDENTS = 96;
    private static final int MEMBERS = 18;

    ReviewData(Database database, ServerConfig config, LocalDate today) {
        this.database = database;
        this.config = config;
        this.today = today;
    }

    void populate(char[] password) throws Exception {
        List<UserDto> students = register(password);
        new JdbcDuelRepository(database).seedPublicBank();
        var topics = ReviewTopic.courses();
        for (int i = 0; i < topics.size() * 3; i++) {
            var members = members(students,i);
            var topic = topics.get(i % topics.size());
            // Each group has its own synthetic timeline, shared by all services for that group.
            var time = new ReviewClock(today.minusDays(21).atStartOfDay(zone).plusHours(8).toInstant(), zone);
            var chat = new CollaborationService(new JdbcCollaborationRepository(database),hub,
                    config.maxGroupsPerUser(),config.maxGroupMembers(),time);
            UserDto owner = members.get(i % 3 == 0 ? 0 : 2);
            int section = i / topics.size() + 1;
            var group = chat.create(owner.id(),new GroupCreate(topic.name() + " · N0" + section,
                    "Nhóm ôn " + topic.subject() + ", lớp N0" + section + ". Chữa bài và đối chiếu lời giải theo chuyên đề.",
                    "ON12-" + (i + 1)));
            for (var member : members) if (member.id() != owner.id()) chat.join(member.id(),new GroupJoin(group.inviteCode()));
            try (var learning = new LearningService(new JdbcLearningRepository(database),config.learning(),time)) {
                seedLearning(learning,group.id(),topic,members,time,i);
            }
            time.set(today.minusDays(6).atStartOfDay(zone).plusHours(i).toInstant());
            seedMatches(group.id(),owner,topic,members,time);
            time.set(today.minusDays(1).atStartOfDay(zone).plusHours(i%6).toInstant());
            seedChat(chat,group.id(),topic,members,time);
        }
    }

    private List<UserDto> register(char[] password) throws Exception {
        String[] family = {"Nguyễn","Trần","Lê","Phạm","Đỗ","Hoàng","Bùi","Võ"};
        String[] given = {"Minh Anh","Đức Huy","Khánh Linh","Nhật Minh","Thu Hà","Hải Đăng",
                "Thùy Dương","Quang Hưng","Thanh Trúc","Gia Bảo","Phương Thảo","Tuấn Kiệt"};
        var service = new AuthService(new JdbcAccountRepository(database),new PasswordHasher(),
                Clock.fixed(today.minusDays(28).atStartOfDay(zone).toInstant(),zone));
        var random = new SecureRandom();
        var result = new ArrayList<UserDto>();
        for (int i=0; i<STUDENTS; i++) {
            String username = i==0 ? "review_owner" : i==1 ? "review_member" : "sv_review_" + (i+1);
            byte[] entropy = new byte[24];
            random.nextBytes(entropy);
            char[] secret = i<2 ? password.clone() : ("S7" + Base64.getUrlEncoder().encodeToString(entropy)).toCharArray();
            try (var request = new RegisterRequest(username,username+"@review.invalid",
                    family[i/given.length]+" "+given[i%given.length],"RV"+(26001+i),secret)) {
                result.add(service.register(request));
            } finally {
                Arrays.fill(entropy,(byte)0);
            }
        }
        return List.copyOf(result);
    }

    private static List<UserDto> members(List<UserDto> students, int groupIndex) {
        List<UserDto> members = new ArrayList<>(students.subList(0,2));
        for (int i=0; i<MEMBERS-2; i++) members.add(students.get(2 + (groupIndex*13+i) % (STUDENTS-2)));
        return List.copyOf(members);
    }

    private void seedLearning(LearningService service, long group, ReviewTopic course, List<UserDto> members,
                              ReviewClock time, int groupIndex) throws Exception {
        LocalDate monday = today.with(java.time.DayOfWeek.MONDAY);
        String[] places = {"Phòng tự học A203","Thư viện · bàn số 4","Phòng thảo luận B105"};
        for (int i=0; i<24; i++) {
            var card = course.cards().get(i % course.cards().size());
            long author = members.get((i+2)%MEMBERS).id();
            var start = monday.plusDays(i-7).atTime(17+groupIndex%3,30).atZone(zone);
            String topic = card.topic()+" · buổi "+(i/course.cards().size()+1);
            String notes = "Chuẩn bị trước buổi học\n"+card.question()+"\n\nGợi ý thảo luận\n"+card.reasoning();
            service.saveSchedule(author,new ScheduleSave(group,0,topic,start.toInstant().toEpochMilli(),
                    start.plusMinutes(75).toInstant().toEpochMilli(),places[i%places.length],notes));
            service.saveTask(author,new TaskSave(group,0,taskName(i)+" · "+card.topic(),card.question()+"\n"+card.reasoning(),
                    members.get(i%MEMBERS).id(),today.plusDays(i-6).atTime(21,0).atZone(zone).toInstant().toEpochMilli(),
                    TaskStatus.values()[i%TaskStatus.values().length]));
            upload(service,author,group,course,card,i);
            time.advance(Duration.ofHours(2));
        }
    }

    private static String taskName(int i) {
        return List.of("Lập dàn ý","Giải bài tập","Soát lời giải","Viết câu hỏi ôn","Chuẩn bị ví dụ","Tổng kết buổi học").get(i/4);
    }

    private void upload(LearningService service, long user, long group, ReviewTopic course, ReviewTopic.Card card, int i) throws Exception {
        String type = List.of("Ghi chú","Phiếu bài tập","Lời giải","Biên bản ôn tập","Thẻ tự kiểm tra","Đề cương").get(i/4);
        String name = type+" - "+card.topic()+".txt";
        String body = switch (i/4) {
            case 0 -> "Ý cần nhớ\n"+card.answer()+"\n\nLập luận\n"+card.reasoning();
            case 1 -> "Bài tập\n"+card.question()+"\n\nYêu cầu: viết lời giải, nêu giả thiết và kiểm tra kết quả.";
            case 2 -> card.question()+"\n\nLời giải\n"+card.answer()+" "+card.reasoning();
            case 3 -> "Nội dung đã thảo luận\n"+card.question()+"\n\nKết luận của nhóm\n"+card.answer()+"\nBuổi sau: đối chiếu hai cách giải.";
            case 4 -> "Mặt trước\n"+card.question()+"\n\nMặt sau\n"+card.answer();
            default -> "Trọng tâm\n"+card.topic()+"\n\nCâu hỏi ôn\n"+card.question()+"\nLập luận cần nắm\n"+card.reasoning();
        };
        byte[] bytes = (course.name()+"\n"+type+" · "+card.topic()+"\n\n"+body+"\n").getBytes(StandardCharsets.UTF_8);
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        String session = "review-"+user;
        var ready = service.begin(user,session,new UploadBegin(group,name,bytes.length,hash),config.maxMessageBytes());
        for (int pos=0;pos<bytes.length;pos+=ready.chunkBytes()) {
            byte[] chunk = Arrays.copyOfRange(bytes,pos,Math.min(bytes.length,pos+ready.chunkBytes()));
            service.chunk(user,session,new UploadChunk(ready.uploadId(),pos,Base64.getEncoder().encodeToString(chunk)));
        }
        service.commit(user,session,new UploadId(ready.uploadId()));
    }

    private void seedChat(CollaborationService chat,long group,ReviewTopic course,List<UserDto> members,ReviewClock time) throws Exception {
        for (int i=0;i<64;i++) {
            int thread = i/4;
            var card = course.cards().get(thread % course.cards().size());
            String message = switch (thread/4) {
                case 0 -> List.of(card.question(),card.answer(),card.reasoning(),"Mình đã ghi lại phần này trong tệp Ghi chú - "+card.topic()+".txt.").get(i%4);
                case 1 -> List.of("Buổi chữa bài "+card.topic()+" mình cần chuẩn bị gì?", "Thử tự trả lời câu này trước nhé: "+card.question(),
                        "Tớ sẽ trình bày bước đầu.", "Mình phụ trách phần đối chiếu: "+card.answer()).get(i%4);
                case 2 -> List.of("Mình đang soát lại phiếu "+card.topic()+".",card.reasoning(),
                        "Ý này có cần ghi trong phần lập luận không?", "Có, ghi trước kết luận sẽ dễ theo dõi hơn.").get(i%4);
                default -> List.of("Nhóm chốt phần "+card.topic()+" nhé.", "Đáp án tụi mình thống nhất: "+card.answer(),
                        "Tớ đã bổ sung ví dụ vào dàn ý.", "Hẹn mọi người ở buổi ôn tiếp theo.").get(i%4);
            };
            chat.send(members.get(i%MEMBERS).id(),new ChatSend(group,null,message,"review-"+group+"-"+i));
            time.advance(Duration.ofMinutes(14));
        }
        for (int i=1;i<=4;i++) {
            long owner=members.get(0).id(), peer=members.get(i).id();
            chat.send(peer,new ChatSend(null,owner,"Bạn xem giúp mình phần "+course.name()+" trước buổi tới nhé?","dm-"+group+"-"+i));
            time.advance(Duration.ofMinutes(4));
            chat.send(owner,new ChatSend(null,peer,"Được nhé. Mình sẽ mang phiếu bài tập để cùng đối chiếu.","reply-"+group+"-"+i));
            time.advance(Duration.ofMinutes(5));
        }
    }

    private void seedMatches(long group, UserDto owner, ReviewTopic course, List<UserDto> members, ReviewClock time) throws Exception {
        var repository = new JdbcDuelRepository(database);
        var service = new DuelService(repository,hub,time);
        QuizSummary template = repository.transaction(tx -> tx.quizzes(new QuizQuery(group,"PUBLIC_BANK",course.subject(),
                course.quizTitle(),0,10),owner.id())).stream().findFirst().orElseThrow();
        // Review fixtures use a private copy. The shared catalog stays available for individual practice.
        List<QuestionInput> inputs = repository.transaction(tx -> {
            List<QuestionInput> copy = new ArrayList<>();
            for (var q : tx.detail(template.id()).questions())
                copy.add(new QuestionInput(q.prompt(), q.options(), tx.correctOptions(q.id())));
            return List.copyOf(copy);
        });
        QuizSummary quiz = service.save(owner.id(), new QuizSave(0, group, "GROUP_BANK",
                template.subject(), template.title(), template.description(), inputs));
        var questions = repository.transaction(tx -> tx.detail(quiz.id())).questions();
        for (int round=0;round<3;round++) {
            var players = new LinkedHashSet<Long>();
            players.add(owner.id()); players.add(members.get(0).id()); players.add(members.get(1).id());
            for(int i=0;i<5;i++) players.add(members.get(2+(round*5+i)%(MEMBERS-2)).id());
            var room=service.create(owner.id(),new RoomCreate(group,quiz.id(),20));
            for(long player:players) if(player!=owner.id()) service.join(player,new RoomJoin(group,room.code()));
            service.start(owner.id(),new RoomId(room.id()));
            Instant started=time.instant();
            for (var question:questions) {
                var correct=repository.transaction(tx -> tx.correctOptions(question.id()));
                Set<String> wrong=correct.equals(Set.of("A")) ? Set.of("B") : Set.of("A");
                int idx=0;
                for(long player:players) {
                    time.set(started.plusSeconds(question.index()*20L+2+idx++));
                    var picks=(player+question.index()+round)%5==0 ? wrong : correct;
                    service.answer(player,new AnswerSubmit(room.id(),question.index(),picks));
                }
            }
            time.advance(Duration.ofHours(8));
        }
    }

    private static final class ReviewClock extends Clock {
        private Instant current;
        private final ZoneId zone;
        ReviewClock(Instant current, ZoneId zone) { this.current=current; this.zone=zone; }
        public ZoneId getZone(){return zone;}
        public Clock withZone(ZoneId zone){return Clock.fixed(current,zone);}
        public Instant instant(){return current;}
        void advance(Duration duration){current=current.plus(duration);}
        void set(Instant value){current=value;}
    }
}
