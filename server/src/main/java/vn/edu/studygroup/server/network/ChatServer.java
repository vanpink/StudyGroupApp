package vn.edu.studygroup.server.network;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.studygroup.common.protocol.codec.MessageCodec;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.dispatcher.MessageDispatcher;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.repository.StudyRepository;
import vn.edu.studygroup.server.repository.impl.JdbcStudyRepository;
import vn.edu.studygroup.server.repository.impl.JdbcAccountRepository;
import vn.edu.studygroup.server.service.AuthService;
import vn.edu.studygroup.server.service.PasswordHasher;
import vn.edu.studygroup.server.service.CollaborationService;
import vn.edu.studygroup.server.repository.impl.JdbcCollaborationRepository;
import vn.edu.studygroup.server.session.RealtimeHub;
import vn.edu.studygroup.server.session.ClientSession;
import vn.edu.studygroup.server.session.SessionManager;
import java.io.IOException;
import java.net.*;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Bounded Java 17 worker pool, deadline cleanup and graceful TCP shutdown. */
public final class ChatServer implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(ChatServer.class);
    private final Object lifecycle = new Object();
    private final SessionManager sessions = new SessionManager();
    private final RealtimeHub realtime = new RealtimeHub();
    private final List<String> logs = new ArrayList<>();
    private volatile boolean running;
    private boolean started;
    private ServerConfig config;
    private ServerSocket listener;
    private ThreadPoolExecutor workers;
    private ScheduledExecutorService heartbeat;
    private Thread acceptThread;
    private StudyRepository repository;
    private AuthService authentication;
    private vn.edu.studygroup.server.service.LearningService learning;
    private vn.edu.studygroup.server.service.DuelService duel;
    private final vn.edu.studygroup.server.service.ServerMetrics metrics=new vn.edu.studygroup.server.service.ServerMetrics();
    public vn.edu.studygroup.server.service.ServerMetrics metrics(){return metrics;}
    public java.util.List<SessionManager.ConnectionInfo> connections(){return sessions.snapshot();}
    public boolean disconnect(String id){return sessions.disconnect(id);}
    public void disconnectUser(long id){sessions.disconnectUser(id);}
    public void adminAccountAction(String username,AuthService.AccountAction action) throws SQLException {authentication.adminAccountAction(username,action);}

    public void start(ServerConfig configuration) throws IOException, SQLException {
        synchronized (lifecycle) {
            if (started) throw new IOException("Create a new ChatServer instance to restart");
            ServerSocket socket = new ServerSocket();
            AuthService auth;
            CollaborationService collaboration;
            try {
                socket.setReuseAddress(true);
                socket.bind(new InetSocketAddress(configuration.bindAddress(), configuration.port()));
                Database database = new Database(configuration.databasePath());
                repository = new JdbcStudyRepository(database);
                auth = new AuthService(new JdbcAccountRepository(database), new PasswordHasher(), java.time.Clock.systemUTC());
                authentication=auth;
                metrics.started(new vn.edu.studygroup.server.repository.impl.JdbcAdminRepository(database).messagesSince(metrics.dayStart()));
                var collaborationRepository = new JdbcCollaborationRepository(database);
                collaborationRepository.onMessageCommitted(metrics::messageCommitted);
                realtime.setAudience(collaborationRepository::peerIds, collaborationRepository::memberIds);
                sessions.onDisconnect(realtime::disconnect);
                collaboration = new CollaborationService(collaborationRepository, realtime, configuration.maxGroupsPerUser(),
                        configuration.maxGroupMembers(), java.time.Clock.systemUTC());
                learning = new vn.edu.studygroup.server.service.LearningService(
                        new vn.edu.studygroup.server.repository.impl.JdbcLearningRepository(database), configuration.learning(), java.time.Clock.systemUTC());
                duel = new vn.edu.studygroup.server.service.DuelService(
                        new vn.edu.studygroup.server.repository.impl.JdbcDuelRepository(database), realtime, java.time.Clock.systemUTC());
                sessions.onDisconnect(session -> { realtime.disconnect(session); learning.disconnect(session); });
            } catch (IOException | SQLException | RuntimeException exception) {
                try { socket.close(); } catch (IOException closeFailure) { exception.addSuppressed(closeFailure); }
                throw exception;
            }
            config = configuration;
            listener = socket;
            AtomicInteger number = new AtomicInteger();
            workers = new ThreadPoolExecutor(config.workerThreads(), config.workerThreads(), 0, TimeUnit.MILLISECONDS,
                    new SynchronousQueue<>(), task -> new Thread(task, "studygroup-client-" + number.incrementAndGet()),
                    new ThreadPoolExecutor.AbortPolicy());
            heartbeat = Executors.newSingleThreadScheduledExecutor(task -> new Thread(task, "studygroup-heartbeat"));
            MessageCodec codec = new MessageCodec(config.maxMessageBytes());
            MessageDispatcher dispatcher = new MessageDispatcher(config, auth, collaboration, learning, duel);
            running = true;
            started = true;
            learning.start();
            int sweepMillis = Math.max(10, Math.min(1000, Math.min(config.handshakeTimeoutMillis(), config.sessionTimeoutMillis()) / 4));
            heartbeat.scheduleAtFixedRate(() -> { sessions.expire(config); realtime.expireTyping(); }, sweepMillis, sweepMillis, TimeUnit.MILLISECONDS);
            acceptThread = new Thread(() -> acceptClients(codec, dispatcher), "studygroup-accept");
            acceptThread.start();
            log("Listening on " + config.bindAddress() + ":" + listener.getLocalPort());
            log("Database: " + config.databasePath());
        }
    }

    /** Compatibility entry point for the retained server window; uses the new protocol. */
    public void start(int port, Path databaseFile) throws IOException, SQLException {
        start(ServerConfig.load(null).withEndpoint(port, databaseFile));
    }

    private void acceptClients(MessageCodec codec, MessageDispatcher dispatcher) {
        while (running) {
            Socket socket = null;
            try {
                socket = listener.accept();
                socket.setTcpNoDelay(true);
                socket.setSoTimeout(config.handshakeTimeoutMillis());
                synchronized (lifecycle) {
                    if (!running) { socket.close(); continue; }
                    ClientSession session = new ClientSession(socket, codec);
                    sessions.add(session);
                    try {
                        workers.execute(new ClientHandler(session, sessions, codec, dispatcher, config, realtime));
                    } catch (RejectedExecutionException exception) {
                        sessions.remove(session);
                        session.close();
                        LOG.warn("Connection rejected: worker capacity reached");
                    }
                }
            } catch (IOException exception) {
                if (socket != null) try { socket.close(); } catch (IOException closeFailure) { exception.addSuppressed(closeFailure); }
                if (running) {
                    LOG.error("Accept loop failed", exception);
                    stop();
                }
                return;
            }
        }
    }

    public void stop() {
        synchronized (lifecycle) {
            if (!running) return;
            running = false;
            try { listener.close(); } catch (IOException exception) { LOG.warn("Listener close failed", exception); }
            sessions.closeAll();
            realtime.clear();
            heartbeat.shutdownNow();
            workers.shutdown();
        }
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(config.shutdownTimeoutMillis());
        try {
            if (!workers.awaitTermination(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS)) {
                workers.shutdownNow();
                LOG.warn("Worker shutdown deadline exceeded");
            }
            heartbeat.awaitTermination(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
            long remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
            if (Thread.currentThread() != acceptThread && remaining > 0) acceptThread.join(remaining);
        } catch (InterruptedException exception) {
            workers.shutdownNow();
            Thread.currentThread().interrupt();
            LOG.warn("Shutdown interrupted");
        }
        learning.close();
        log("Server stopped");
    }

    @Override public void close() { stop(); }
    public boolean isRunning() { return running; }
    public int getPort() { return listener == null ? 0 : listener.getLocalPort(); }
    public int getClientCount() { return sessions.activeCount(); }
    public int getSessionCount() { return sessions.size(); }
    public int getMessageCount() { return repository == null ? 0 : repository.getMessageCount(); }
    public boolean isTerminated() {
        return !running && (workers == null || workers.isTerminated()) && (heartbeat == null || heartbeat.isTerminated())
                && (acceptThread == null || !acceptThread.isAlive()) && (learning == null || learning.isTerminated());
    }
    public void log(String message) {
        LOG.info(message);
        synchronized (logs) {
            if (logs.size() >= 200) logs.remove(0);
            logs.add(LocalTime.now().withNano(0) + "  " + message);
        }
    }
    public String getLogText() { synchronized (logs) { return String.join("\n", logs); } }
}
