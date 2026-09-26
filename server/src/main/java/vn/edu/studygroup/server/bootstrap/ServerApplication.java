package vn.edu.studygroup.server.bootstrap;

import vn.edu.studygroup.server.ui.view.ServerFrame;
import vn.edu.studygroup.server.ui.Style;
import vn.edu.studygroup.server.network.ChatServer;
import javax.swing.SwingUtilities;
import java.nio.file.Path;

public class ServerApplication {
    public static void main(String[] args) {
        // Không truyền tham số: mở giao diện. --headless: chạy trên máy chủ/VPS.
        if (args.length == 0) {
            SwingUtilities.invokeLater(() -> {
                Style.install();
                new ServerFrame().setVisible(true);
            });
            return;
        }
        if (!args[0].equals("--headless") || args.length > 3) {
            System.err.println("Cách chạy: java -jar server.jar --headless [port] [database-file]");
            System.exit(1);
        }
        try {
            int port = args.length > 1 ? Integer.parseInt(args[1]) : 5050;
            if (port < 1 || port > 65535) throw new IllegalArgumentException("Cổng cần nằm trong 1–65535.");
            Path file = Path.of(args.length > 2 ? args[2] : "runtime/data/studygroup.db");
            ChatServer server = new ChatServer();
            Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
            server.start(port, file);
        } catch (Exception exception) {
            System.err.println("Không khởi động được server: " + exception.getMessage());
            System.exit(1);
        }
    }
}
