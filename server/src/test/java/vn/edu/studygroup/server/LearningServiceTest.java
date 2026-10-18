package vn.edu.studygroup.server;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.server.config.*;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.repository.impl.*;
import vn.edu.studygroup.server.service.*;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class LearningServiceTest {
    @TempDir Path directory;
    Database database;
    JdbcLearningRepository repository;
    LearningConfig config;
    LearningService service;
    MutableClock clock=new MutableClock();
    long group;
    @BeforeEach void setup() throws Exception {
        database=new Database(directory.resolve("test.db"));repository=new JdbcLearningRepository(database);
        try(var c=database.openConnection();var s=c.prepareStatement("INSERT INTO users(id,username,email,full_name,password_hash,created_at) VALUES(?,?,?,?,?,?)")){
            for(long id=1;id<=3;id++){s.setLong(1,id);s.setString(2,"user"+id);s.setString(3,"user"+id+"@example.edu");s.setString(4,"Sinh viên "+id);s.setString(5,"test-fixture-only");s.setLong(6,clock.millis());s.executeUpdate();}
        }
        var groups=new JdbcCollaborationRepository(database);
        group=groups.createGroup(1,"Học nhóm","",null,"ABCD2345",clock.millis()).id();groups.join(group,2,clock.millis());
        config=new LearningConfig(directory.resolve("files"),1024,Set.of("txt","pdf"),1000);
        service=new LearningService(repository,config,clock);
    }
    @AfterEach void close(){service.close();}
    UploadBegin begin(byte[] data,String name){return new UploadBegin(group,name,data.length,hash(data));}
    static String hash(byte[] data){return HexFormat.of().formatHex(FileTransfers.sha256().digest(data));}
    Document upload(long user,byte[] data) throws Exception {
        var ready=service.begin(user,"session"+user,begin(data,"Ôn tập.txt"),1024);
        for(int offset=0;offset<data.length;offset+=ready.chunkBytes()){
            byte[] part=Arrays.copyOfRange(data,offset,Math.min(data.length,offset+ready.chunkBytes()));
            service.chunk(user,"session"+user,new UploadChunk(ready.uploadId(),offset,Base64.getEncoder().encodeToString(part)));
        }
        return service.commit(user,"session"+user,new UploadId(ready.uploadId()));
    }
    @Test void migrationAddsOnlyNewTablesAndSurvivesReopen() throws Exception {
        new Database(database.getFile());
        try(var c=database.openConnection();var s=c.prepareStatement("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN ('documents','schedules','tasks','notifications')");var rows=s.executeQuery()){
            assertTrue(rows.next());assertEquals(4,rows.getInt(1));
        }
        long documents=repository.transaction(tx->tx.documentCount());assertEquals(0L,documents);
        assertNotNull(new JdbcCollaborationRepository(database).membership(group,1));
        Path configFile=directory.resolve("server.properties");
        Files.writeString(configFile,"documents.max.bytes=900\ndocuments.extensions=txt,pdf\ndocuments.directory=uploads\ndeadline.scan.ms=200\n");
        var loaded=ServerConfig.load(configFile);
        assertEquals(900,loaded.learning().maxFileBytes());assertEquals(directory.resolve("uploads"),loaded.learning().directory());
    }
    @Test void fileRoundTripPermissionDeletionAndNotification() throws Exception {
        byte[] data=new byte[1000];new Random(7).nextBytes(data);
        Document doc=upload(1,data);assertEquals(hash(data),doc.sha256());
        var output=new java.io.ByteArrayOutputStream();long offset=0;
        while(true){var part=service.download(2,new Download(group,doc.id(),offset),1024);byte[] chunk=Base64.getDecoder().decode(part.data());output.write(chunk);offset+=chunk.length;if(part.last())break;}
        assertArrayEquals(data,output.toByteArray());
        assertEquals(1,service.notifications(2,new NotificationQuery(0)).unreadCount());
        assertEquals(ErrorCode.NOT_MEMBER,assertThrows(RequestException.class,()->service.download(3,new Download(group,doc.id(),0),1024)).code());
        assertEquals(ErrorCode.NOT_OWNER,assertThrows(RequestException.class,()->service.deleteDocument(2,new ItemId(group,doc.id()))).code());
        service.deleteDocument(1,new ItemId(group,doc.id()));
        assertTrue(service.documents(2,new GroupPage(group,0)).items().isEmpty());
        try(var files=Files.list(config.directory())){assertEquals(0,files.count());}
    }
    @Test void rejectsMissingOutOfOrderOversizedCorruptChunksAndWrongSession() throws Exception {
        byte[] data="hello".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var ready=service.begin(1,"one",begin(data,"test.txt"),1024);
        assertThrows(RequestException.class,()->service.commit(1,"one",new UploadId(ready.uploadId())));
        assertThrows(RequestException.class,()->service.chunk(1,"two",new UploadChunk(ready.uploadId(),0,"aGVsbG8=")));
        assertThrows(RequestException.class,()->service.chunk(1,"one",new UploadChunk(ready.uploadId(),1,"aGVsbG8=")));
        assertThrows(RequestException.class,()->service.chunk(1,"one",new UploadChunk(ready.uploadId(),0,Base64.getEncoder().encodeToString(new byte[1000]))));
        service.chunk(1,"one",new UploadChunk(ready.uploadId(),0,Base64.getEncoder().encodeToString("world".getBytes())));
        assertThrows(RequestException.class,()->service.commit(1,"one",new UploadId(ready.uploadId())));
        assertTrue(service.documents(1,new GroupPage(group,0)).items().isEmpty());
    }
    @Test void sanitizesNamesRejectsTraversalLimitAndCancelsWithoutMetadata() throws Exception {
        for(String name:List.of("../file.txt","..\\file.txt","/tmp/a.txt","C:\\file.txt","CON.txt","x.exe","a".repeat(161),"\uFDFA".repeat(20)+".txt"))
            assertThrows(RequestException.class,()->service.begin(1,"s",begin(new byte[0],name),1024),name);
        assertThrows(RequestException.class,()->service.begin(1,"s",new UploadBegin(group,"a.txt",1025,hash(new byte[0])),1024));
        assertThrows(RequestException.class,()->service.begin(3,"s",begin(new byte[0],"a.txt"),1024));
        var ready=service.begin(1,"s",begin(new byte[0],"a<b.txt"),1024);
        service.cancel(1,"s",new UploadId(ready.uploadId()));
        var again=service.begin(1,"s",begin(new byte[0],"a<b.txt"),1024);
        assertEquals("a_b.txt",service.commit(1,"s",new UploadId(again.uploadId())).name());
    }
    @Test void schedulesValidateRangeAllowMemberEditButRestrictDelete() throws Exception {
        long now=clock.millis();
        assertThrows(RequestException.class,()->service.saveSchedule(1,new ScheduleSave(group,0,"Học",now,now-1,"","")));
        Schedule row=service.saveSchedule(1,new ScheduleSave(group,0,"Ôn Java",now,now+3600000,"Phòng 301","PreparedStatement"));
        row=service.saveSchedule(2,new ScheduleSave(group,row.id(),"Ôn TCP",now,now+7200000,"https://example.edu",""));
        long id=row.id();
        assertEquals("Ôn TCP",service.schedules(2,new ScheduleQuery(group,now-1,now+86400000,0)).items().get(0).title());
        assertEquals(ErrorCode.NOT_MEMBER,assertThrows(RequestException.class,()->service.schedules(3,new ScheduleQuery(group,now-1,now+86400000,0))).code());
        assertEquals(ErrorCode.NOT_OWNER,assertThrows(RequestException.class,()->service.deleteSchedule(2,new ItemId(group,id))).code());
        service.deleteSchedule(1,new ItemId(group,id));assertTrue(service.schedules(2,new ScheduleQuery(group,now-1,now+86400000,0)).items().isEmpty());
    }
    @Test void taskAssignmentFilterPermissionAndPersistedReadState() throws Exception {
        assertThrows(RequestException.class,()->service.saveTask(1,new TaskSave(group,0,"Bài tập","",3L,clock.millis()+86400000,TaskStatus.TODO)));
        Task task=service.saveTask(1,new TaskSave(group,0,"Bài tập","Socket",2L,clock.millis()+86400000,TaskStatus.TODO));
        assertEquals(1,service.tasks(2,new TaskQuery(group,TaskStatus.TODO,2L,0)).items().size());
        assertTrue(service.tasks(2,new TaskQuery(group,TaskStatus.DONE,2L,0)).items().isEmpty());
        assertThrows(RequestException.class,()->service.saveTask(3,new TaskSave(group,task.id(),"Sửa lén","",2L,task.dueAt(),TaskStatus.DONE)));
        assertThrows(RequestException.class,()->service.deleteTask(2,new ItemId(group,task.id())));
        service.saveTask(2,new TaskSave(group,task.id(),task.title(),"Đã xong",2L,task.dueAt(),TaskStatus.DONE));
        var notice=service.notifications(2,new NotificationQuery(0)).items().get(0);
        service.read(1,new NotificationRead(notice.id()));assertEquals(1,service.notifications(2,new NotificationQuery(0)).unreadCount());
        service.read(2,new NotificationRead(notice.id()));
        try(var reopened=new LearningService(new JdbcLearningRepository(new Database(database.getFile())),config,clock)){
            assertEquals(0,reopened.notifications(2,new NotificationQuery(0)).unreadCount());
        }
    }
    @Test void deadlineScanIsIdempotentAcrossRestartAndConcurrentScanners() throws Exception {
        service.saveTask(1,new TaskSave(group,0,"Bài tập","",2L,clock.millis()+2*3600000,TaskStatus.TODO));
        try(var second=new LearningService(new JdbcLearningRepository(new Database(database.getFile())),config,clock)){
            ExecutorService pool=Executors.newFixedThreadPool(2);
            try{var one=pool.submit(service::scanDeadlines);var two=pool.submit(second::scanDeadlines);assertEquals(1,one.get(10,TimeUnit.SECONDS)+two.get(10,TimeUnit.SECONDS));}
            finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
            assertEquals(0,second.scanDeadlines());
            clock.now+=3600001;assertEquals(1,second.scanDeadlines());assertEquals(0,service.scanDeadlines());
            assertEquals(3,service.notifications(2,new NotificationQuery(0)).items().size());
        }
    }
    @Test void formerMemberCannotReadPersistedNotificationsOrFinishUpload() throws Exception {
        service.saveTask(1,new TaskSave(group,0,"Bài tập","",2L,clock.millis()+3600000,TaskStatus.TODO));
        var ready=service.begin(2,"s",begin(new byte[0],"a.txt"),1024);
        new JdbcCollaborationRepository(database).leave(group,2);
        assertTrue(service.notifications(2,new NotificationQuery(0)).items().isEmpty());
        assertEquals(ErrorCode.NOT_MEMBER,assertThrows(RequestException.class,()->service.commit(2,"s",new UploadId(ready.uploadId()))).code());
        assertEquals(0,service.scanDeadlines());
    }
    @Test void orphanCleanupPreservesReferencedBlobsAndUnrelatedFiles() throws Exception {
        upload(1,new byte[0]);Path blob;
        try(var files=Files.list(config.directory())){blob=files.filter(p->p.toString().endsWith(".blob")).findFirst().orElseThrow();}
        Files.setLastModifiedTime(blob,java.nio.file.attribute.FileTime.fromMillis(clock.millis()-700000));
        Path unrelated=config.directory().resolve("keep.txt");Files.writeString(unrelated,"Do not remove");
        assertEquals(0,service.cleanupFiles());assertTrue(Files.exists(blob));
        new JdbcCollaborationRepository(database).deleteGroup(group);
        assertEquals(1,service.cleanupFiles());assertFalse(Files.exists(blob));assertTrue(Files.exists(unrelated));
    }
    static class MutableClock extends Clock {
        long now=Instant.parse("2026-10-18T00:00:00Z").toEpochMilli();
        public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId zone){return this;}
        public Instant instant(){return Instant.ofEpochMilli(now);}
    }
}

