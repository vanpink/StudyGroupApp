package vn.edu.studygroup.client;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.client.bootstrap.ClientApplication;
import vn.edu.studygroup.client.ui.view.AuthFrame;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.network.ChatServer;
import java.awt.*;
import java.awt.event.WindowEvent;
import java.nio.file.*;
import java.util.concurrent.*;
import javax.swing.*;
import static org.junit.jupiter.api.Assertions.*;

class LauncherSmokeTest {
    @TempDir Path directory;
    @Test void applicationLoadsPropertiesAndShowsConnectedAuthWindow() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Requires a desktop; controller flows are tested separately");
        try (ChatServer server = new ChatServer()) {
            server.start(new ServerConfig("127.0.0.1", 0, directory.resolve("launch.db"), 65536, 4,
                    5000, 30000, 1000, 5000, directory.resolve("logs")));
            Path config = directory.resolve("client.properties");
            Files.writeString(config, "server.host=127.0.0.1\nserver.port=" + server.getPort() + "\ntheme=dark\n");
            ClientApplication.main(new String[]{"--config", config.toString()});
            try {
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10); boolean connected = false;
                while (System.nanoTime() < deadline && !connected) {
                    FutureTask<Boolean> check = new FutureTask<>(() -> java.util.Arrays.stream(Window.getWindows())
                            .anyMatch(window -> window instanceof AuthFrame frame && frame.isShowing() && frame.view().login.isEnabled()));
                    SwingUtilities.invokeAndWait(check); connected = check.get(); if (!connected) Thread.sleep(25);
                }
                assertTrue(connected, "Entry point must show the real connected AuthFrame");
            } finally {
                SwingUtilities.invokeAndWait(() -> { for (Window window : Window.getWindows()) if (window instanceof AuthFrame && window.isDisplayable()) window.dispatchEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSING)); });
            }
        }
    }
}
