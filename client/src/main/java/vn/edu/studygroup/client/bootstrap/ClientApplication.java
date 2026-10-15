package vn.edu.studygroup.client.bootstrap;

import vn.edu.studygroup.client.config.ClientConfig;
import vn.edu.studygroup.client.ui.controller.AuthController;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import javax.swing.*;
import java.awt.GraphicsEnvironment;
import java.nio.file.*;

/** Loads configuration before the EDT and starts the account/workspace application. */
public final class ClientApplication {
    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("--help")) {
            System.out.println("StudyGroup client: java -jar client.jar [--config client.properties]");
            return;
        }
        try {
            if (args.length != 0 && (args.length != 2 || !args[0].equals("--config")))
                throw new IllegalArgumentException("Cách chạy: run-client.cmd [--config client.properties]");
            Path path = args.length == 2 ? Path.of(args[1]) : Files.exists(Path.of("client.properties")) ? Path.of("client.properties") : null;
            ClientConfig config = ClientConfig.load(path);
            if (GraphicsEnvironment.isHeadless()) throw new IllegalStateException("Máy không có môi trường đồ họa để mở Swing. Chạy test controller bằng Maven.");
            SwingUtilities.invokeLater(() -> { ThemeManager.install(config.dark()); new AuthController(config); });
        } catch (Exception exception) {
            System.err.println("Không khởi động được client: " + exception.getMessage());
            if (!GraphicsEnvironment.isHeadless()) SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Không khởi động được client. Kiểm tra client.properties và Java 17 trở lên.", "StudyGroup", JOptionPane.ERROR_MESSAGE));
        }
    }
}
