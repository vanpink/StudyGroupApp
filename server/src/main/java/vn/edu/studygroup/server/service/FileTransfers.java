package vn.edu.studygroup.server.service;

import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.server.config.LearningConfig;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.text.Normalizer;
import java.time.Clock;
import java.util.*;

/** Bounded, session-owned sequential uploads. Client names never determine storage paths. */
public final class FileTransfers implements AutoCloseable {
    private static final long TTL = 300000;
    private final LearningConfig config;
    private final Clock clock;
    private final Path root;
    private final Map<String, Upload> uploads = new HashMap<>();
    private static final class Upload {
        final String id, session, name, hash;
        final long user, group, size;
        final int chunkBytes;
        final Path file;
        final MessageDigest digest;
        long received, touched;
        Upload(String id, String session, long user, UploadBegin q, String name, int chunkBytes, Path file, long now) {
            this.id=id;this.session=session;this.user=user;group=q.groupId();size=q.size();hash=q.sha256();
            this.name=name;this.chunkBytes=chunkBytes;this.file=file;touched=now;digest=sha256();
        }
    }
    public record Completed(long group, long user, String name, long size, String hash, String key) { }
    public FileTransfers(LearningConfig config, Clock clock) throws IOException {
        this.config=config;this.clock=clock;
        Files.createDirectories(config.directory());root=config.directory().toRealPath();
    }
    public synchronized UploadReady begin(long user, String session, UploadBegin q, int frameBytes) throws IOException, RequestException {
        expire();
        String name=safeName(q.name());
        if(q.size()<0||q.size()>config.maxFileBytes())throw bad("Tệp vượt giới hạn cho phép.");
        if(q.sha256()==null||!q.sha256().matches("[a-f0-9]{64}"))throw bad("Mã SHA-256 không hợp lệ.");
        if(uploads.size()>=32||uploads.values().stream().filter(u->u.user==user).count()>=2)
            throw new RequestException(ErrorCode.RATE_LIMITED,"Chờ tệp đang tải hoàn tất rồi thử lại.",false);
        String id=UUID.randomUUID().toString();
        int chunk=chunkBytes(frameBytes);
        Path file=Files.createFile(root.resolve(id+".part"));
        uploads.put(id,new Upload(id,session,user,q,name,chunk,file,clock.millis()));
        return new UploadReady(id,chunk);
    }
    public synchronized UploadProgress chunk(long user,String session,UploadChunk q) throws IOException,RequestException {
        Upload u=owned(user,session,q.uploadId());
        if(q.data()==null||q.data().length()>((u.chunkBytes+2)/3)*4)throw bad("Khối dữ liệu quá lớn.");
        byte[] bytes;
        try{bytes=Base64.getDecoder().decode(q.data());}catch(IllegalArgumentException e){throw bad("Khối dữ liệu không hợp lệ.");}
        if(q.offset()!=u.received||bytes.length==0||bytes.length>u.chunkBytes||bytes.length>u.size-u.received)
            throw bad("Sai thứ tự hoặc kích thước khối dữ liệu.");
        try(OutputStream out=Files.newOutputStream(u.file,StandardOpenOption.APPEND)){out.write(bytes);}
        u.digest.update(bytes);u.received+=bytes.length;u.touched=clock.millis();
        return new UploadProgress(u.received);
    }
    public synchronized long group(long user,String session,String id) throws RequestException { return owned(user,session,id).group; }
    public synchronized Completed complete(long user,String session,String id) throws IOException,RequestException {
        Upload u=owned(user,session,id);
        if(u.received!=u.size)throw bad("Tệp chưa đủ khối dữ liệu.");
        String hash=HexFormat.of().formatHex(u.digest.digest());
        if(!hash.equals(u.hash)){remove(u);throw bad("SHA-256 không khớp. Hãy tải lại tệp.");}
        String key=u.id+".blob";
        Files.move(u.file,path(key),StandardCopyOption.ATOMIC_MOVE);
        uploads.remove(id);
        return new Completed(u.group,u.user,u.name,u.size,hash,key);
    }
    public synchronized void cancel(long user,String session,String id) throws IOException,RequestException {
        if(!uploads.containsKey(id))return;
        remove(owned(user,session,id));
    }
    private Upload owned(long user,String session,String id) throws RequestException {
        Upload u=uploads.get(id);
        if(u==null||u.user!=user||!u.session.equals(session)||clock.millis()-u.touched>TTL)
            throw bad("Phiên tải lên không hợp lệ hoặc đã hết hạn.");
        return u;
    }
    private void remove(Upload u) throws IOException { Files.deleteIfExists(u.file);uploads.remove(u.id); }
    public synchronized void disconnect(String session) {
        for(Upload u:List.copyOf(uploads.values()))if(u.session.equals(session))try{remove(u);}catch(IOException e){cleanupFailure();}
    }
    public synchronized void expire() throws IOException {
        for(Upload u:List.copyOf(uploads.values()))if(clock.millis()-u.touched>TTL)remove(u);
        // Only server-generated abandoned parts; never delete arbitrary user paths.
        try(var files=Files.newDirectoryStream(root,"*.part")){
            for(Path p:files)if(p.getFileName().toString().matches("[a-f0-9-]{36}\\.part")
                    &&!uploads.containsKey(p.getFileName().toString().substring(0,36))
                    &&clock.millis()-Files.getLastModifiedTime(p,LinkOption.NOFOLLOW_LINKS).toMillis()>TTL)Files.deleteIfExists(p);
        }
    }
    @FunctionalInterface public interface StorageLookup {
        boolean contains(String key) throws java.sql.SQLException,RequestException;
    }
    /** Removes only old generated blobs whose metadata was deleted or never committed. */
    public synchronized int pruneOrphans(StorageLookup lookup) throws IOException,java.sql.SQLException,RequestException {
        int removed=0;
        try(var files=Files.newDirectoryStream(root,"*.blob")){
            for(Path file:files){
                String key=file.getFileName().toString();
                if(key.matches("[a-f0-9-]{36}\\.blob")&&!Files.isSymbolicLink(file)
                        &&clock.millis()-Files.getLastModifiedTime(file,LinkOption.NOFOLLOW_LINKS).toMillis()>2*TTL
                        &&!lookup.contains(key)&&Files.deleteIfExists(file))removed++;
            }
        }
        return removed;
    }
    public Path path(String key) throws IOException {
        if(key==null||!key.matches("[a-f0-9-]{36}\\.blob"))throw new IOException("Invalid storage key");
        Path p=root.resolve(key).normalize();
        if(!p.getParent().equals(root)||Files.isSymbolicLink(p))throw new IOException("Unsafe storage path");
        return p;
    }
    public String safeName(String raw) throws RequestException {
        if(raw==null||raw.isBlank()||raw.length()>160)throw bad("Tên tệp phải dài từ 1 đến 160 ký tự.");
        String name=Normalizer.normalize(raw,Normalizer.Form.NFKC);
        if(name.length()>160)throw bad("Tên tệp sau chuẩn hóa không được quá 160 ký tự.");
        if(name.contains("/")||name.contains("\\")||name.contains(".."))throw bad("Tên tệp không được chứa đường dẫn.");
        name=name.replaceAll("[\\p{Cntrl}<>:\"|?*]","_").strip();
        int dot=name.lastIndexOf('.');
        if(dot<1||dot==name.length()-1||!config.extensions().contains(name.substring(dot+1).toLowerCase(Locale.ROOT)))
            throw bad("Đuôi tệp không được phép.");
        if(name.substring(0,dot).matches("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])"))throw bad("Tên tệp không hợp lệ.");
        return name;
    }
    public static int chunkBytes(int frameBytes) { return Math.min(16384,Math.max(128,(frameBytes-512)*3/4)); }
    public static MessageDigest sha256() {
        try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static RequestException bad(String text){return new RequestException(ErrorCode.VALIDATION_FAILED,text,false);}
    private static void cleanupFailure(){org.slf4j.LoggerFactory.getLogger(FileTransfers.class).warn("Temporary upload cleanup failed");}
    @Override public synchronized void close(){for(Upload u:List.copyOf(uploads.values()))try{remove(u);}catch(IOException e){cleanupFailure();}}
}

