package vn.edu.studygroup.server.bootstrap;

import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.network.ChatServer;
import org.slf4j.LoggerFactory;
import java.nio.file.Files;
import java.nio.file.Path;

/** Command-line server entry point; loads configuration before initializing logging. */
public final class ServerApplication {
    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("--help")) {
            System.out.println("Usage: java -jar server.jar [--config server.properties]");
            return;
        }
        ChatServer server = null;
        try {
            if (args.length != 0 && (args.length != 2 || !args[0].equals("--config"))) {
                throw new IllegalArgumentException("Usage: java -jar server.jar [--config server.properties]");
            }
            Path file = args.length == 2 ? Path.of(args[1]) : Files.exists(Path.of("server.properties")) ? Path.of("server.properties") : null;
            ServerConfig config = ServerConfig.load(file);
            Files.createDirectories(config.logDirectory());
            System.setProperty("studygroup.logDir", config.logDirectory().toString());
            server = new ChatServer();
            ChatServer runningServer = server;
            Runtime.getRuntime().addShutdownHook(new Thread(runningServer::stop, "studygroup-shutdown"));
            server.start(config);
        } catch (Exception exception) {
            if (server != null) server.stop();
            System.err.println("Cannot start server: " + exception.getMessage());
            LoggerFactory.getLogger(ServerApplication.class).error("Startup failed", exception);
            System.exit(1);
        }
    }
}
