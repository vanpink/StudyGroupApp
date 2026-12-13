package vn.edu.studygroup.client;

import vn.edu.studygroup.client.config.ClientConfig;
import vn.edu.studygroup.client.service.*;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.dto.StudyRequests.*;
import vn.edu.studygroup.common.dto.StudyResponses.*;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.network.ChatServer;

import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static vn.edu.studygroup.common.protocol.message.MessageType.*;

/** Opt-in acceptance check against a freshly generated review directory, using production TCP clients. */
public final class ReviewDataCheck {
    private ReviewDataCheck() {}

    public static void main(String[] args) throws Exception {
        if(args.length!=1) throw new IllegalArgumentException("Cần thư mục dữ liệu review.");
        String password = Objects.requireNonNull(System.getenv("STUDYGROUP_REVIEW_PASSWORD"),"Thiếu mật khẩu review");
        Path directory = Path.of(args[0]);
        ServerConfig config = ServerConfig.load(directory.resolve("server.properties"));
        check(config.bindAddress().equals("127.0.0.1"),"Địa chỉ cục bộ");
        System.setProperty("studygroup.logDir",config.logDirectory().toString());
        try (var server = new ChatServer()) {
            server.start(config.withEndpoint(0,config.databasePath()));
            ClientConfig client = new ClientConfig("127.0.0.1",server.getPort(),5000,10000,false);
            try (var owner=new AccountService(client); var member=new AccountService(client)) {
                owner.connect();
                owner.login(new LoginRequest("review_owner",password.toCharArray()));
                verifyGroups(owner);
                owner.logout();
                member.connect();
                member.login(new LoginRequest("review_member",password.toCharArray()));
                var other = new CollaborationService(member);
                check(other.call(GROUP_LIST,null,GroupList.class).groups().size()==18,"Nhóm của thành viên");
                member.logout();
            }
        }
    }

    private static void verifyGroups(AccountService owner) throws Exception {
        var chat=new CollaborationService(owner);
        var learning=chat.resources();
        var duel=new DuelClientService(chat);
        var groups=chat.call(GROUP_LIST,null,GroupList.class).groups();
        check(groups.size()==18,"Danh sách nhóm");
        check(duel.list(new QuizQuery(null,"PUBLIC_BANK",null,null,0,50)).items().size()==30,"Kho đề chung");
        Set<Long> students=new HashSet<>();
        Set<Long> noteFiles=new HashSet<>();
        int messages=0,schedules=0,tasks=0,documents=0,leaderboards=0;
        for(var group:groups) {
            long id=group.id();
            var detail=chat.call(GROUP_DETAIL,new GroupId(id),GroupDetail.class);
            check(detail.members().size()==18,"Thành viên nhóm");
            detail.members().forEach(m->students.add(m.userId()));
            var history=chat.call(CHAT_HISTORY,new ChatHistory(id,null,null,50),History.class);
            check(history.messages().size()==50 && history.hasMore(),"Trang đầu Chat");
            var older=chat.call(CHAT_HISTORY,new ChatHistory(id,null,history.messages().get(0).id(),50),History.class);
            messages+=history.messages().size()+older.messages().size();
            var docs=learning.call(DOCUMENT_LIST,new GroupPage(id,0),Documents.class);
            var next=learning.call(DOCUMENT_LIST,new GroupPage(id,docs.nextCursor()),Documents.class);
            check(docs.nextCursor()>0 && next.nextCursor()==0,"Phân trang tệp");
            documents+=docs.items().size()+next.items().size();
            var notes=next.items().stream().filter(d->d.name().startsWith("Ghi chú - ")).toList();
            check(notes.size()==4,"Tệp ghi chú");
            notes.forEach(d->noteFiles.add(d.id()));
            verifyDownload(learning,notes.get(0));
            long cursor=0;
            do {
                var page=learning.call(SCHEDULE_LIST,new ScheduleQuery(id,
                        group.createdAt(),group.createdAt()+Duration.ofDays(70).toMillis(),cursor),Schedules.class);
                check(page.items().stream().allMatch(s->!s.notes().isBlank() && s.startsAt()<s.endsAt()),"Ghi chú buổi học");
                schedules+=page.items().size(); cursor=page.nextCursor();
            } while(cursor!=0);
            do {
                var page=learning.call(TASK_LIST,new TaskQuery(id,null,null,cursor),Tasks.class);
                tasks+=page.items().size(); cursor=page.nextCursor();
            } while(cursor!=0);
            var ranking=duel.leaderboard(new LeaderboardQuery(id,50)).entries();
            check(ranking.size()>=3 && ranking.get(0).score()>0 && ranking.stream().anyMatch(e->e.matches()==3)
                    && ranking.stream().anyMatch(e->e.wins()>0),"Bảng xếp hạng Duel");
            leaderboards++;
        }
        check(students.size()==96 && messages==1152 && documents==432 && schedules==432
                && tasks==432 && noteFiles.size()==72,"Quy mô dữ liệu");
        var inbox=learning.call(NOTIFICATION_LIST,new NotificationQuery(0),Notifications.class);
        var peers=chat.call(CHAT_CONVERSATIONS,null,Conversations.class);
        check(inbox.unreadCount()>0 && !peers.conversations().isEmpty(),"Thông báo và tin nhắn riêng");
        int privateMessages=0;
        for(var peer:peers.conversations()) {
            var thread=chat.call(CHAT_HISTORY,new ChatHistory(null,peer.userId(),null,50),History.class);
            check(!thread.hasMore(),"Phân trang tin riêng của bộ dữ liệu mẫu");
            privateMessages+=thread.messages().size();
        }
        check(privateMessages==144,"Số tin nhắn riêng");
        System.out.printf("TCP OK: students=%d groups=%d messages=%d schedules=%d tasks=%d documents=%d noteFiles=%d leaderboards=%d unread=%d privateMessages=%d%n",
                students.size(),groups.size(),messages,schedules,tasks,documents,noteFiles.size(),leaderboards,
                inbox.unreadCount(),privateMessages);
    }

    private static void verifyDownload(LearningService learning, Document note) throws Exception {
        Path directory=Files.createTempDirectory("studygroup-review-check-");
        Path target=directory.resolve("note.txt");
        try {
            learning.download(note,target,new AtomicBoolean(),(done,total)->{});
            check(Files.readString(target).contains("Ý cần nhớ"),"Nội dung tệp ghi chú");
        } finally {
            Files.deleteIfExists(target);
            Files.delete(directory);
        }
    }
    private static void check(boolean ok,String label) {
        if (!ok) throw new IllegalStateException("Kiểm tra thất bại: "+label);
    }
}
