package vn.edu.studygroup.server.service;

import org.slf4j.LoggerFactory;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.network.ChatServer;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.repository.impl.JdbcAdminRepository;
import vn.edu.studygroup.server.session.SessionManager.ConnectionInfo;
import java.io.IOException;
import java.nio.file.*;
import java.sql.SQLException;
import java.util.*;

/** Local administration boundary; all calls run on a background worker, including close(). */
public final class AdminService implements AutoCloseable {
    public record Snapshot(ServerMetrics.Snapshot metrics,List<ConnectionInfo> connections,List<JdbcAdminRepository.User> users,List<JdbcAdminRepository.Group> groups,List<Path> backups) { }
    private final ServerConfig config;
    private final JdbcAdminRepository repository;
    private ChatServer server;
    private long lastDatabaseRead;
    private List<JdbcAdminRepository.User> users=List.of();
    private List<JdbcAdminRepository.Group> groups=List.of();
    private List<Path> backups=List.of();
    private ServerMetrics metrics=new ServerMetrics();
    private boolean closed;
    private JdbcAdminRepository.ResourceTotals resourceTotals=new JdbcAdminRepository.ResourceTotals(0,0);
    public synchronized JdbcAdminRepository.ResourceTotals resourceTotals(){background();return resourceTotals;}
    public AdminService(ServerConfig config) throws IOException,SQLException {background();this.config=config;repository=new JdbcAdminRepository(new Database(config.databasePath()));}
    public synchronized void start() throws IOException,SQLException {
        background();if(closed)throw new IOException("Bảng điều khiển đã đóng.");if(server!=null&&server.isRunning())return;
        ChatServer next=new ChatServer();next.start(config);server=next;metrics=next.metrics();lastDatabaseRead=0;audit("started",null);
    }
    public synchronized void stop(){background();if(server!=null)server.stop();audit("stopped",null);}
    public synchronized boolean disconnect(String sessionId){background();boolean result=server!=null&&server.disconnect(sessionId);if(result)audit("disconnected session",sessionId);return result;}
    public synchronized void lock(long userId,boolean locked) throws SQLException {
        background();String username=repository.username(userId);
        if(server!=null&&server.isRunning())server.adminAccountAction(username,()->{repository.lock(userId,locked);if(locked)server.disconnectUser(userId);});
        else repository.lock(userId,locked);
        lastDatabaseRead=0;audit(locked?"locked user":"unlocked user",Long.toString(userId));
    }
    public synchronized Path backup() throws IOException,SQLException {
        background();Path folder=backupDirectory();Files.createDirectories(folder);
        Path target=folder.resolve("studygroup-"+java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))+"-"+UUID.randomUUID().toString().substring(0,8)+".db");
        repository.backup(target);lastDatabaseRead=0;audit("backup completed",null);return target;
    }
    public Path backupDirectory(){return config.databasePath().getParent().resolve("backups");}
    public synchronized Snapshot snapshot() throws IOException,SQLException {
        background();long now=System.nanoTime();
        if(lastDatabaseRead==0||now-lastDatabaseRead>=java.util.concurrent.TimeUnit.SECONDS.toNanos(5)){
            var totals=repository.totals();users=repository.users();groups=repository.groups();
            resourceTotals=repository.resourceTotals();
            long bytes=Files.size(config.databasePath());Path wal=Path.of(config.databasePath()+"-wal");if(Files.exists(wal))bytes+=Files.size(wal);metrics.totals(totals,bytes);
            if(Files.isDirectory(backupDirectory()))try(var files=Files.list(backupDirectory())){backups=files.filter(p->p.getFileName().toString().endsWith(".db")).sorted(Comparator.reverseOrder()).limit(30).toList();}
            lastDatabaseRead=now;
        }
        List<ConnectionInfo> connections=server==null?List.of():server.connections();
        return new Snapshot(metrics.sample(server!=null&&server.isRunning(),server==null?config.port():server.getPort(),connections.size()),connections,users,groups,backups);
    }
    public ServerConfig config(){return config;}
    @Override public synchronized void close(){if(closed)return;stop();closed=true;}
    public synchronized boolean isTerminated(){return server==null||server.isTerminated();}
    private void audit(String action,String id){LoggerFactory.getLogger(AdminService.class).info("Admin {}{}",action,id==null?"":" "+id);}
    private static void background(){if(javax.swing.SwingUtilities.isEventDispatchThread())throw new IllegalStateException("Admin/DB không chạy trên EDT.");}
}
