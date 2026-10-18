package vn.edu.studygroup.client.service;

import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.dto.StudyJson;
import vn.edu.studygroup.common.protocol.message.MessageType;
import javax.swing.SwingUtilities;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

/** Typed phase-5 API and streaming file IO; every public operation runs off the EDT. */
public final class LearningService {
    private final AccountService accounts;
    public LearningService(AccountService accounts){this.accounts=accounts;}
    public boolean isConnected(){try{return accounts.connection().isConnected();}catch(IOException e){return false;}}
    public <T>T call(MessageType type,Object data,Class<T> result)throws IOException{
        background();
        var reply=accounts.connection().request(type,StudyJson.write(data),type);
        try{T value=StudyJson.read(reply.payload(),result);validate(value);return value;}
        catch(IllegalArgumentException e){throw new IOException("Dữ liệu tài nguyên từ server không hợp lệ.",e);}
    }
    public Document upload(long group,Path file,AtomicBoolean cancel,BiConsumer<Long,Long> progress)throws IOException{
        background();
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))throw new IOException("Hãy chọn một tệp thông thường.");
        long size=Files.size(file);MessageDigest digest=sha256();
        try(InputStream in=Files.newInputStream(file)){
            byte[] buffer=new byte[16384];int read;
            while((read=in.read(buffer))!=-1){cancelled(cancel);digest.update(buffer,0,read);}
        }
        cancelled(cancel);progress.accept(0L,size);
        String expectedHash=HexFormat.of().formatHex(digest.digest());
        UploadReady ready=call(MessageType.DOCUMENT_UPLOAD_BEGIN,new UploadBegin(group,file.getFileName().toString(),size,expectedHash),UploadReady.class);
        try{
            long offset=0;
            try(InputStream in=Files.newInputStream(file)){
                byte[] bytes;
                while((bytes=in.readNBytes(ready.chunkBytes())).length>0){
                    cancelled(cancel);
                    UploadProgress ack=call(MessageType.DOCUMENT_UPLOAD_CHUNK,new UploadChunk(ready.uploadId(),offset,Base64.getEncoder().encodeToString(bytes)),UploadProgress.class);
                    offset+=bytes.length;if(ack.received()!=offset)throw new IOException("Server xác nhận sai số byte.");
                    progress.accept(offset,size);
                }
            }
            cancelled(cancel);
            Document result=call(MessageType.DOCUMENT_UPLOAD_COMMIT,new UploadId(ready.uploadId()),Document.class);
            if(result.groupId()!=group||result.size()!=size||!result.sha256().equals(expectedHash))throw new IOException("Metadata tệp tải lên không nhất quán.");
            progress.accept(size,size);return result;
        }catch(IOException|RuntimeException e){
            try{call(MessageType.DOCUMENT_UPLOAD_CANCEL,new UploadId(ready.uploadId()),Done.class);}catch(IOException cleanup){e.addSuppressed(cleanup);}
            throw e;
        }
    }
    public Path download(Document doc,Path target,AtomicBoolean cancel,BiConsumer<Long,Long> progress)throws IOException{
        background();validate(doc);Path absolute=target.toAbsolutePath().normalize();
        if(Files.exists(absolute,LinkOption.NOFOLLOW_LINKS))throw new IOException("Tệp đích đã tồn tại. Hãy chọn tên khác.");
        Path temporary=Files.createTempFile(absolute.getParent(),".studygroup-",".part");
        try{
            MessageDigest digest=sha256();long offset=0;
            try(OutputStream out=Files.newOutputStream(temporary)){
                while(true){
                    cancelled(cancel);
                    FileChunk chunk=call(MessageType.DOCUMENT_DOWNLOAD,new Download(doc.groupId(),doc.id(),offset),FileChunk.class);
                    byte[] bytes=Base64.getDecoder().decode(chunk.data());
                    if(chunk.offset()!=offset||chunk.size()!=doc.size()||!chunk.sha256().equals(doc.sha256())
                            ||bytes.length>doc.size()-offset||(!chunk.last()&&bytes.length==0))throw new IOException("Khối tải xuống không nhất quán.");
                    out.write(bytes);digest.update(bytes);offset+=bytes.length;progress.accept(offset,doc.size());
                    if(chunk.last())break;
                }
            }
            cancelled(cancel);
            if(offset!=doc.size()||!HexFormat.of().formatHex(digest.digest()).equals(doc.sha256()))throw new IOException("Tệp tải xuống thiếu dữ liệu hoặc sai SHA-256.");
            Files.move(temporary,absolute);return absolute;
        }finally{Files.deleteIfExists(temporary);}
    }
    private static void cancelled(AtomicBoolean cancel)throws InterruptedIOException{
        if(cancel.get()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Đã hủy truyền tệp.");
    }
    private static MessageDigest sha256(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    private static void background(){if(SwingUtilities.isEventDispatchThread())throw new IllegalStateException("Mạng và tệp phải chạy ở luồng nền.");}
    public static void validate(Object value){
        if(value==null)bad();
        if(value instanceof Document d){id(d.id());id(d.groupId());id(d.uploaderId());text(d.name(),160,false);text(d.uploaderName(),100,false);size(d.size());hash(d.sha256());time(d.createdAt());}
        else if(value instanceof Schedule s){id(s.id());id(s.groupId());id(s.creatorId());text(s.title(),120,false);text(s.location(),300,true);text(s.notes(),1000,true);time(s.startsAt());time(s.endsAt());if(s.endsAt()<=s.startsAt())bad();}
        else if(value instanceof Task t){id(t.id());id(t.groupId());id(t.creatorId());text(t.title(),120,false);text(t.description(),1000,true);time(t.dueAt());if(t.status()==null||t.revision()<1)bad();if(t.assigneeId()!=null){id(t.assigneeId());text(t.assigneeName(),100,false);}}
        else if(value instanceof Notification n){id(n.id());id(n.groupId());id(n.entityId());text(n.kind(),40,false);text(n.title(),250,false);time(n.createdAt());if(n.readAt()!=null)time(n.readAt());}
        else if(value instanceof Documents p){page(p.items(),p.nextCursor());}
        else if(value instanceof Schedules p){page(p.items(),p.nextCursor());}
        else if(value instanceof Tasks p){page(p.items(),p.nextCursor());}
        else if(value instanceof Notifications p){page(p.items(),p.nextCursor());if(p.unreadCount()<0)bad();}
        else if(value instanceof UploadReady r){if(r.uploadId()==null||!r.uploadId().matches("[a-f0-9-]{36}")||r.chunkBytes()<1||r.chunkBytes()>16384)bad();}
        else if(value instanceof UploadProgress p){size(p.received());}
        else if(value instanceof FileChunk c){size(c.offset());size(c.size());hash(c.sha256());if(c.data()==null||c.data().length()>21848)bad();try{if(Base64.getDecoder().decode(c.data()).length>16384)bad();}catch(IllegalArgumentException e){bad();}}
        else if(value instanceof Done d){if(!d.ok())bad();}
        else if(value instanceof NotificationEvent e){if(!e.changed())bad();}
        else bad();
    }
    private static void page(List<?> list,long cursor){if(list==null||list.size()>20||cursor<0)bad();list.forEach(LearningService::validate);}
    private static void id(long id){if(id<=0)bad();}
    private static void size(long value){if(value<0||value>1024L*1024*1024)bad();}
    private static void time(long value){if(value<=0||value>4102444800000L)bad();}
    private static void hash(String value){if(value==null||!value.matches("[a-f0-9]{64}"))bad();}
    private static void text(String value,int length,boolean empty){if(value==null||value.length()>length||(!empty&&value.isBlank())||value.indexOf(0)>=0)bad();}
    private static void bad(){throw new IllegalArgumentException("Invalid resource payload");}
}
