package vn.edu.studygroup.server.service;

import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.dto.StudyJson;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.common.protocol.message.*;
import vn.edu.studygroup.server.config.LearningConfig;
import vn.edu.studygroup.server.repository.impl.JdbcLearningRepository;
import vn.edu.studygroup.server.repository.impl.JdbcLearningRepository.Tx;
import vn.edu.studygroup.server.session.ClientSession;
import java.io.*;
import java.nio.file.*;
import java.sql.SQLException;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.*;

/** Group-resource permissions, persisted notifications and a separately owned deadline worker. */
public final class LearningService implements AutoCloseable {
    private final JdbcLearningRepository repository;
    private final FileTransfers transfers;
    private final Clock clock;
    private final LearningConfig config;
    private final Map<String,Subscription> subscribers=new ConcurrentHashMap<>();
    private ScheduledExecutorService scanner;
    private record Subscription(long user,ClientSession session) { }
    public LearningService(JdbcLearningRepository repository,LearningConfig config,Clock clock) throws IOException {
        this.repository=repository;this.config=config;this.clock=clock;transfers=new FileTransfers(config,clock);
    }
    public void start() {
        scanner=Executors.newSingleThreadScheduledExecutor(r->new Thread(r,"studygroup-deadlines"));
        scanner.scheduleWithFixedDelay(()->{
            try{scanDeadlines();cleanupFiles();}
            catch(SQLException|RequestException|IOException|RuntimeException e){
                org.slf4j.LoggerFactory.getLogger(LearningService.class).warn("Resource maintenance failed; retry on next scan");
            }
        },0,config.scanMillis(),TimeUnit.MILLISECONDS);
    }
    private static JdbcLearningRepository.Access member(Tx tx,long user,long group,boolean write) throws SQLException,RequestException {
        if(group<=0)throw bad("Nhóm không hợp lệ.");
        var access=tx.access(group,user);
        if(access==null)throw new RequestException(ErrorCode.NOT_MEMBER,"Bạn không còn là thành viên nhóm.",false);
        if(write&&access.archived())throw bad("Nhóm đã lưu trữ, không thể thay đổi.");
        return access;
    }
    private static void canDelete(Tx tx,long user,long group,long creator) throws SQLException,RequestException {
        var access=member(tx,user,group,true);
        if(user!=creator&&access.ownerId()!=user)throw new RequestException(ErrorCode.NOT_OWNER,"Chỉ người tạo hoặc chủ nhóm được xóa.",false);
    }
    private void access(long user,long group,boolean write) throws SQLException,RequestException {
        repository.transaction(tx->{member(tx,user,group,write);return null;});
    }
    public UploadReady begin(long user,String session,UploadBegin q,int maxFrame) throws Exception {
        access(user,q.groupId(),true);return transfers.begin(user,session,q,maxFrame);
    }
    public UploadProgress chunk(long user,String session,UploadChunk q) throws Exception {
        access(user,transfers.group(user,session,q.uploadId()),true);return transfers.chunk(user,session,q);
    }
    public Document commit(long user,String session,UploadId q) throws Exception {
        long group=transfers.group(user,session,q.uploadId());access(user,group,true);
        FileTransfers.Completed file=transfers.complete(user,session,q.uploadId());
        Set<Long> recipients=new HashSet<>();
        Document result;
        try{
            result=repository.transaction(tx->{
                member(tx,user,group,true);
                Document doc=tx.addDocument(group,user,file.name(),file.size(),file.hash(),file.key(),clock.millis());
                notifyGroup(tx,group,user,"DOCUMENT_NEW","Tài liệu mới: "+doc.name(),doc.id(),"document:"+doc.id(),recipients);
                return doc;
            });
        }catch(Exception e){
            try{Files.deleteIfExists(transfers.path(file.key()));}catch(IOException cleanup){e.addSuppressed(cleanup);}
            throw e;
        }
        push(recipients);return result;
    }
    public Done cancel(long user,String session,UploadId q) throws IOException,RequestException {
        transfers.cancel(user,session,q.uploadId());return new Done(true);
    }
    public Documents documents(long user,GroupPage q) throws SQLException,RequestException {
        cursor(q.beforeId());
        return repository.transaction(tx->{member(tx,user,q.groupId(),false);var rows=tx.documents(q.groupId(),q.beforeId());return new Documents(page(rows),next(rows,Document::id));});
    }
    public FileChunk download(long user,Download q,int frameBytes) throws Exception {
        var stored=repository.transaction(tx->{member(tx,user,q.groupId(),false);return found(tx.document(q.groupId(),q.id()));});
        Document doc=stored.document();
        if(q.offset()<0||q.offset()>doc.size())throw bad("Vị trí tải xuống không hợp lệ.");
        byte[] bytes;
        try(var input=Files.newInputStream(transfers.path(stored.storageKey()),LinkOption.NOFOLLOW_LINKS)){
            input.skipNBytes(q.offset());bytes=input.readNBytes((int)Math.min(FileTransfers.chunkBytes(frameBytes),doc.size()-q.offset()));
        }
        if(bytes.length!=Math.min(FileTransfers.chunkBytes(frameBytes),doc.size()-q.offset()))throw new IOException("Stored document is incomplete");
        return new FileChunk(q.offset(),Base64.getEncoder().encodeToString(bytes),q.offset()+bytes.length==doc.size(),doc.size(),doc.sha256());
    }
    public Done deleteDocument(long user,ItemId q) throws Exception {
        var deleted=repository.transaction(tx->{
            member(tx,user,q.groupId(),true);var stored=found(tx.document(q.groupId(),q.id()));
            canDelete(tx,user,q.groupId(),stored.document().uploaderId());tx.deleteDocument(q.groupId(),q.id());return stored;
        });
        Files.deleteIfExists(transfers.path(deleted.storageKey()));return new Done(true);
    }
    public Schedules schedules(long user,ScheduleQuery q) throws SQLException,RequestException {
        cursor(q.beforeId());
        if(q.from()<0||q.to()<=q.from()||q.to()-q.from()>366L*86400000)throw bad("Khoảng lịch phải từ 1 ngày đến 1 năm.");
        return repository.transaction(tx->{member(tx,user,q.groupId(),false);var rows=tx.schedules(q);return new Schedules(page(rows),next(rows,Schedule::id));});
    }
    public Schedule saveSchedule(long user,ScheduleSave q) throws SQLException,RequestException {
        text(q.title(),120,false);text(q.location(),300,true);text(q.notes(),1000,true);cursor(q.id());
        time(q.startsAt());time(q.endsAt());if(q.endsAt()<=q.startsAt())throw bad("Kết thúc phải sau thời gian bắt đầu.");
        Set<Long> recipients=new HashSet<>();
        Schedule result=repository.transaction(tx->{
            member(tx,user,q.groupId(),true);if(q.id()!=0)found(tx.schedule(q.groupId(),q.id()));
            Schedule row=tx.saveSchedule(user,q,clock.millis());
            if(q.id()==0)notifyGroup(tx,q.groupId(),user,"SCHEDULE_NEW","Buổi học mới: "+q.title(),row.id(),"schedule:"+row.id(),recipients);
            return row;
        });
        push(recipients);return result;
    }
    public Done deleteSchedule(long user,ItemId q) throws SQLException,RequestException {
        return repository.transaction(tx->{member(tx,user,q.groupId(),true);Schedule row=found(tx.schedule(q.groupId(),q.id()));canDelete(tx,user,q.groupId(),row.creatorId());tx.deleteSchedule(q.groupId(),q.id());return new Done(true);});
    }
    public Tasks tasks(long user,TaskQuery q) throws SQLException,RequestException {
        cursor(q.beforeId());if(q.assigneeId()!=null&&q.assigneeId()<=0)throw bad("Thành viên không hợp lệ.");
        return repository.transaction(tx->{member(tx,user,q.groupId(),false);var rows=tx.tasks(q);return new Tasks(page(rows),next(rows,Task::id));});
    }
    public Task saveTask(long user,TaskSave q) throws SQLException,RequestException {
        text(q.title(),120,false);text(q.description(),1000,true);time(q.dueAt());cursor(q.id());
        if(q.status()==null)throw bad("Chọn trạng thái công việc.");
        Set<Long> recipients=new HashSet<>();
        Task result=repository.transaction(tx->{
            member(tx,user,q.groupId(),true);
            Task old=q.id()==0?null:found(tx.task(q.groupId(),q.id()));
            if(q.assigneeId()!=null)member(tx,q.assigneeId(),q.groupId(),false);
            Task row=tx.saveTask(user,q,clock.millis());
            if(q.assigneeId()!=null&&(old==null||!Objects.equals(old.assigneeId(),q.assigneeId()))){
                if(tx.notify(q.groupId(),q.assigneeId(),"TASK_ASSIGNED","Bạn được giao: "+q.title(),row.id(),"assignment:"+row.id()+":"+row.revision(),clock.millis()))recipients.add(q.assigneeId());
            }
            return row;
        });
        push(recipients);return result;
    }
    public Done deleteTask(long user,ItemId q) throws SQLException,RequestException {
        return repository.transaction(tx->{member(tx,user,q.groupId(),true);Task row=found(tx.task(q.groupId(),q.id()));canDelete(tx,user,q.groupId(),row.creatorId());tx.deleteTask(q.groupId(),q.id());return new Done(true);});
    }
    private void notifyGroup(Tx tx,long group,long author,String kind,String title,long entity,String key,Set<Long> recipients) throws SQLException {
        for(long user:tx.members(group))if(user!=author&&tx.notify(group,user,kind,title,entity,key,clock.millis()))recipients.add(user);
    }
    public Notifications notifications(long user,NotificationQuery q) throws SQLException,RequestException {
        cursor(q.beforeId());
        return repository.transaction(tx->{var rows=tx.notifications(user,q.beforeId());return new Notifications(page(rows),next(rows,Notification::id),tx.unread(user));});
    }
    public Done read(long user,NotificationRead q) throws SQLException,RequestException {
        if(q.id()<=0)throw bad("Thông báo không hợp lệ.");
        repository.transaction(tx->{tx.readNotification(user,q.id(),clock.millis());return null;});
        push(Set.of(user));return new Done(true);
    }
    public void subscribe(long user,ClientSession session) { subscribers.put(session.id(),new Subscription(user,session)); }
    public void disconnect(ClientSession session) { subscribers.remove(session.id());transfers.disconnect(session.id()); }
    private void push(Set<Long> recipients) {
        for(var entry:List.copyOf(subscribers.entrySet())){
            var sub=entry.getValue();ClientSession session=sub.session();
            if(session.isClosed()||session.tokenFingerprint()==null||!Objects.equals(session.userId(),sub.user())){subscribers.remove(entry.getKey(),sub);continue;}
            if(recipients.contains(sub.user()))try{
                session.send(new Message(MessageType.NOTIFICATION_EVENT.name(),"event:"+UUID.randomUUID(),clock.millis(),StudyJson.write(new NotificationEvent(true))));
            }catch(IOException e){session.close();}
        }
    }
    /** Unique recipient/key constraints make a repeat scan or a restart idempotent. */
    public int scanDeadlines() throws SQLException,RequestException {
        Set<Long> recipients=new HashSet<>();
        int count=repository.transaction(tx->{
            int inserted=0;long now=clock.millis();
            for(Task row:tx.due(now)){
                String bucket=row.dueAt()-now<=3600000?"1h":"24h";
                String key="due:"+row.id()+":"+row.dueAt()+":"+row.assigneeId()+":"+bucket;
                if(tx.notify(row.groupId(),row.assigneeId(),"TASK_DUE","Sắp đến hạn ("+bucket+"): "+row.title(),row.id(),key,now)){
                    inserted++;recipients.add(row.assigneeId());
                }
            }
            return inserted;
        });
        push(recipients);return count;
    }
    public int cleanupFiles() throws IOException,SQLException,RequestException {
        transfers.expire();return transfers.pruneOrphans(key->repository.transaction(tx->tx.storageExists(key)));
    }
    private static <T> List<T> page(List<T> rows){return List.copyOf(rows.subList(0,Math.min(20,rows.size())));}
    private static <T> long next(List<T> rows,java.util.function.ToLongFunction<T> id){return rows.size()>20?id.applyAsLong(rows.get(19)):0;}
    private static <T> T found(T row)throws RequestException{if(row==null)throw bad("Mục này không còn tồn tại.");return row;}
    private static void cursor(long id)throws RequestException{if(id<0)throw bad("Mã phân trang không hợp lệ.");}
    private static void time(long value)throws RequestException{if(value<=0||value>4102444800000L)throw bad("Thời gian không hợp lệ (trước năm 2100).");}
    private static void text(String value,int max,boolean empty)throws RequestException{
        if(value==null||value.length()>max||(!empty&&value.isBlank())||value.indexOf(0)>=0)throw bad("Nội dung trống hoặc quá dài.");
    }
    private static RequestException bad(String text){return new RequestException(ErrorCode.VALIDATION_FAILED,text,false);}
    public boolean isTerminated(){return scanner==null||scanner.isTerminated();}
    @Override public void close(){
        if(scanner!=null){scanner.shutdownNow();try{scanner.awaitTermination(5,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
        transfers.close();subscribers.clear();
    }
}

