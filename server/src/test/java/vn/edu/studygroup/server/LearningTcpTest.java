package vn.edu.studygroup.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.server.service.FileTransfers;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static vn.edu.studygroup.server.Phase4Support.*;

/** Real sockets: transfer, permissions, opt-in realtime and durable offline delivery. */
class LearningTcpTest {
    @TempDir Path directory;
    @Test void transferHashAssignmentPushAndOfflineLoginResume() throws Exception {
        try(var app=new Phase4Support(directory)){
            var a=app.account("resourcea");var b=app.account("resourceb");
            var group=a.create("Nhóm tài liệu");long gid=group.path("id").asLong();b.join(group);
            b.ok("NOTIFICATION_LIST",object("beforeId",0));
            byte[] data=new byte[45000];new Random(17).nextBytes(data);
            String hash=HexFormat.of().formatHex(FileTransfers.sha256().digest(data));
            var ready=a.ok("DOCUMENT_UPLOAD_BEGIN",object("groupId",gid,"name","tài liệu.txt","size",data.length,"sha256",hash));
            String upload=ready.path("uploadId").asText();int size=ready.path("chunkBytes").asInt();
            for(int offset=0;offset<data.length;offset+=size){
                byte[] part=Arrays.copyOfRange(data,offset,Math.min(data.length,offset+size));
                a.ok("DOCUMENT_UPLOAD_CHUNK",object("uploadId",upload,"offset",offset,"data",Base64.getEncoder().encodeToString(part)));
            }
            long id=a.ok("DOCUMENT_UPLOAD_COMMIT",object("uploadId",upload)).path("id").asLong();
            b.requireEvent("NOTIFICATION_EVENT",p->p.path("changed").asBoolean());
            var out=new java.io.ByteArrayOutputStream();long offset=0;
            while(true){
                var part=b.ok("DOCUMENT_DOWNLOAD",object("groupId",gid,"id",id,"offset",offset));
                byte[] bytes=Base64.getDecoder().decode(part.path("data").asText());out.write(bytes);offset+=bytes.length;
                if(part.path("last").asBoolean())break;
            }
            assertArrayEquals(data,out.toByteArray());
            assertEquals(hash,HexFormat.of().formatHex(FileTransfers.sha256().digest(out.toByteArray())));
            long due=System.currentTimeMillis()+2*86400000L;
            a.ok("TASK_SAVE",object("groupId",gid,"id",0,"title","Ôn TCP","description","","assigneeId",b.userId,"dueAt",due,"status","TODO"));
            b.requireEvent("NOTIFICATION_EVENT",p->true);
            var before=b.ok("NOTIFICATION_LIST",object("beforeId",0));assertEquals(2,before.path("unreadCount").asInt());
            b.close();
            a.ok("SCHEDULE_SAVE",object("groupId",gid,"id",0,"title","Học nhóm","startsAt",due,"endsAt",due+3600000,"location","Phòng 1","notes",""));
            var login=app.connect();login.login("resourceb");
            assertEquals(3,login.ok("NOTIFICATION_LIST",object("beforeId",0)).path("unreadCount").asInt());login.close();
            var resumed=app.resume(b);var notices=resumed.ok("NOTIFICATION_LIST",object("beforeId",0));
            assertEquals(3,notices.path("items").size());
            long notice=notices.path("items").get(0).path("id").asLong();
            resumed.ok("NOTIFICATION_READ",object("id",notice));
            assertEquals(2,resumed.ok("NOTIFICATION_LIST",object("beforeId",0)).path("unreadCount").asInt());
        }
    }
    @Test void legacyClientsDoNotReceiveNewEventTypesAndOutsidersAreDenied() throws Exception {
        try(var app=new Phase4Support(directory)){
            var a=app.account("compat_a");var b=app.account("compat_b");var outside=app.account("outside5");
            var group=a.create("Nhóm tương thích");long gid=group.path("id").asLong();b.join(group);
            long due=System.currentTimeMillis()+86400000L;
            a.ok("TASK_SAVE",object("groupId",gid,"id",0,"title","Bài tập","description","","assigneeId",b.userId,"dueAt",due,"status","TODO"));
            assertNull(b.event("NOTIFICATION_EVENT",p->true,200));
            outside.error("DOCUMENT_LIST",object("groupId",gid,"beforeId",0),"NOT_MEMBER");
            outside.error("SCHEDULE_LIST",object("groupId",gid,"from",due-1000,"to",due+1000,"beforeId",0),"NOT_MEMBER");
            outside.error("TASK_LIST",object("groupId",gid,"status",null,"assigneeId",null,"beforeId",0),"NOT_MEMBER");
            var anonymous=app.connect();anonymous.error("NOTIFICATION_LIST",object("beforeId",0),"AUTH_REQUIRED");
            assertEquals(1,b.ok("NOTIFICATION_LIST",object("beforeId",0)).path("unreadCount").asInt());
        }
    }
}

