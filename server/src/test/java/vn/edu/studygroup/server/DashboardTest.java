package vn.edu.studygroup.server;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.service.*;
import vn.edu.studygroup.server.ui.log.*;
import vn.edu.studygroup.server.bootstrap.ServerApplication;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.repository.impl.JdbcAdminRepository;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static vn.edu.studygroup.server.Phase4Support.object;

class DashboardTest {
    @TempDir Path directory;
    private ServerConfig config(){return new ServerConfig("127.0.0.1",0,directory.resolve("admin.db"),65536,16,5000,30000,500,5000,directory.resolve("logs"),1000,1000);}
    @Test void metricsAreBoundedAndResetAtMidnight() {
        class Time extends Clock {Instant time=Instant.parse("2026-10-15T23:59:59Z");public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId zone){return this;}public Instant instant(){return time;}}
        Time time=new Time();ServerMetrics metrics=new ServerMetrics(time);metrics.started(4);metrics.messageCommitted(time.millis());
        for(int i=0;i<100;i++)metrics.sample(true,1234,i);
        var before=metrics.sample(true,1234,3);assertEquals(60,before.samples().size());assertEquals(5,before.todayMessages());
        time.time=time.time.plusSeconds(2);var after=metrics.sample(true,1234,0);assertEquals(0,after.todayMessages());assertEquals(2,after.uptimeSeconds());
    }
    @Test void logRingBoundsConcurrentWritersAndAppenderRejectsPayloadLogs() throws Exception {
        LogRing ring=new LogRing(2000);ExecutorService threads=Executors.newFixedThreadPool(4);
        try{List<Future<?>> jobs=new ArrayList<>();for(int i=0;i<4;i++)jobs.add(threads.submit(()->{for(int n=0;n<1000;n++)ring.add(n,"INFO","connection\nclosed");}));for(var job:jobs)job.get();}finally{threads.shutdownNow();assertTrue(threads.awaitTermination(5,TimeUnit.SECONDS));}
        var rows=ring.snapshot();assertEquals(2000,rows.size());assertEquals(4000,rows.get(1999).sequence());assertFalse(rows.get(0).text().contains("\n"));
        DashboardAppender appender=new DashboardAppender();appender.start();int count=DashboardAppender.EVENTS.snapshot().size();
        var event=new ch.qos.logback.classic.spi.LoggingEvent();event.setLoggerName("untrusted");event.setLevel(ch.qos.logback.classic.Level.INFO);event.setMessage("private payload must never reach dashboard");appender.doAppend(event);assertEquals(count,DashboardAppender.EVENTS.snapshot().size());appender.stop();
    }
    @Test void adminDisconnectLockRevokesSessionsBackupAndRestart() throws Exception {
        AdminService admin=new AdminService(config());
        try{admin.start();int port=admin.snapshot().metrics().port();
            try(var peer=new Phase4Support.Peer(port)){
                peer.ok("HELLO",object("protocolVersion",2),"HELLO_OK");peer.ok("REGISTER",object("username","dashboard","email","dash@example.edu","fullName","Dash User","studentId","1","password","Study12345"),"REGISTER_OK");peer.login("dashboard");
                long group=peer.ok("GROUP_CREATE",object("name","Nhóm kiểm tra","description","","courseCode","NET"),"GROUP_CREATE").path("id").asLong();
                var message=object("groupId",group,"content","Metric test fixture","clientMsgId","metric-once");
                peer.ok("CHAT_SEND",message,"CHAT_SEND");peer.ok("CHAT_SEND",message,"CHAT_SEND");
                assertEquals(1,admin.snapshot().metrics().todayMessages(),"Deduplicated send must not increment live metric");
                long user=peer.userId;String token=peer.token;var session=admin.snapshot().connections().stream().filter(c->Objects.equals(c.userId(),user)).findFirst().orElseThrow();
                assertTrue(admin.disconnect(session.id()));assertFalse(admin.disconnect("missing"));
                try(var resumed=new Phase4Support.Peer(port)){resumed.ok("HELLO",object("protocolVersion",2),"HELLO_OK");resumed.ok("RESUME_SESSION",object("token",token),"LOGIN_OK");admin.lock(user,true);}
                try(var blocked=new Phase4Support.Peer(port)){blocked.ok("HELLO",object("protocolVersion",2),"HELLO_OK");assertEquals("SESSION_EXPIRED",blocked.request("RESUME_SESSION",object("token",token)).payload().path("code").asText());assertEquals("ACCOUNT_LOCKED",blocked.request("LOGIN",object("username","dashboard","password","Study12345")).payload().path("code").asText());admin.lock(user,false);blocked.login("dashboard");}
                Path backup=admin.backup();assertEquals(1,new JdbcAdminRepository(new Database(backup)).totals().users());
            }
            admin.stop();assertTrue(admin.isTerminated());admin.start();assertTrue(admin.snapshot().metrics().running());assertEquals(1,admin.snapshot().metrics().todayMessages(),"Restart restores today's count from SQLite");
            javax.swing.SwingUtilities.invokeAndWait(()->assertThrows(IllegalStateException.class,admin::snapshot));
        }finally{admin.close();assertTrue(admin.isTerminated());}
    }
    @Test void actualHeadlessProcessAcceptsHelloPingWithoutDesktop() throws Exception {
        Path config=directory.resolve("server.properties"),output=directory.resolve("headless.log");
        Files.writeString(config,"bind.address=127.0.0.1\nport=0\ndb.path=headless.db\nlog.directory=logs\n");
        String executable=Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").startsWith("Windows")?"java.exe":"java").toString();
        Process process=new ProcessBuilder(executable,"-Djava.awt.headless=true","-cp",System.getProperty("java.class.path"),ServerApplication.class.getName(),"--headless","--config",config.toString()).redirectErrorStream(true).start();
        CompletableFuture<Integer> listening=new CompletableFuture<>();ExecutorService drain=Executors.newSingleThreadExecutor();
        drain.execute(()->{try(var reader=new java.io.BufferedReader(new java.io.InputStreamReader(process.getInputStream()))){String line;while((line=reader.readLine())!=null){var match=java.util.regex.Pattern.compile("Listening on 127\\.0\\.0\\.1:(\\d+)").matcher(line);if(match.find())listening.complete(Integer.parseInt(match.group(1)));}}catch(java.io.IOException failure){if(process.isAlive())listening.completeExceptionally(failure);}finally{listening.completeExceptionally(new java.io.IOException("Headless process ended"));}});
        try{int port=listening.get(25,TimeUnit.SECONDS);assertTrue(port>0,"Headless startup failed");try(var peer=new Phase4Support.Peer(port)){peer.ok("HELLO",object("protocolVersion",2),"HELLO_OK");peer.ok("PING",object(),"PONG");}}
        finally{process.destroy();if(!process.waitFor(10,TimeUnit.SECONDS)){process.destroyForcibly();assertTrue(process.waitFor(5,TimeUnit.SECONDS));}process.getInputStream().close();process.getOutputStream().close();drain.shutdown();assertTrue(drain.awaitTermination(5,TimeUnit.SECONDS));}
    }
}
