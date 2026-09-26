package vn.edu.studygroup.server.ui.view;

import vn.edu.studygroup.server.network.ChatServer;
import vn.edu.studygroup.server.ui.Style;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;

public class ServerFrame extends JFrame {
    private final JTextField portField = new JTextField("5050");
    private final JTextField databaseField = new JTextField("runtime/data/studygroup.db");
    private final JButton startButton = Style.button("Khởi động", true);
    private final JButton stopButton = Style.button("Dừng server", false);
    private final JLabel stateValue = Style.label("Đã dừng", 23, true);
    private final JLabel clientsValue = Style.label("0", 23, true);
    private final JLabel messagesValue = Style.label("0", 23, true);
    private final JLabel statusLabel = Style.label("Sẵn sàng khởi động server.", 13, false);
    private final JTextArea logArea = Style.textArea();
    private ChatServer server;
    private boolean busy;
    private boolean closing;
    private final Timer timer;

    public ServerFrame() {
        setTitle("StudyGroup · Quản lý server");
        setSize(1080, 700);
        setMinimumSize(new Dimension(930, 610));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(0, 20));
        root.add(Style.header("StudyGroup / Quản lý máy chủ",
                "SERVER    ·    Theo dõi kết nối và lưu trữ tin nhắn"), BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(20, 0));
        body.setBorder(BorderFactory.createEmptyBorder(0, 22, 0, 22));
        body.add(createSettingsPanel(), BorderLayout.WEST);
        JPanel dashboard = new JPanel(new BorderLayout(0, 18));
        JPanel stats = new JPanel(new GridLayout(1, 3, 12, 0));
        stats.add(stat("Trạng thái", stateValue));
        stats.add(stat("Client online", clientsValue));
        stats.add(stat("Tin đã lưu", messagesValue));
        dashboard.add(stats, BorderLayout.NORTH);
        JPanel logCard = Style.card("Nhật ký hoạt động");
        logCard.add(new JScrollPane(logArea), BorderLayout.CENTER);
        dashboard.add(logCard, BorderLayout.CENTER);
        body.add(dashboard, BorderLayout.CENTER);
        root.add(body, BorderLayout.CENTER);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(0, 24, 16, 24));
        root.add(statusLabel, BorderLayout.SOUTH);
        setContentPane(root);
        startButton.addActionListener(event -> startServer());
        stopButton.addActionListener(event -> stopServer());
        portField.addActionListener(event -> startServer());
        getRootPane().setDefaultButton(startButton);
        // Timer chỉ đọc trạng thái trong bộ nhớ; không truy vấn SQL trên luồng Swing.
        timer = new Timer(500, event -> refresh());
        timer.start();
        refresh();
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) {
                closing = true;
                timer.stop();
                if (server != null) {
                    ChatServer current = server;
                    new Thread(current::stop, "server-close").start();
                }
            }
        });
    }

    private JPanel createSettingsPanel() {
        JPanel card = Style.card("Thiết lập server");
        card.setPreferredSize(new Dimension(300, 0));
        JPanel fields = new JPanel(new GridLayout(2, 1, 0, 10));
        fields.setOpaque(false);
        fields.add(Style.field("Cổng TCP", portField));
        fields.add(Style.field("Tệp database SQLite", databaseField));
        databaseField.setToolTipText("Đường dẫn trên máy chạy server. Dữ liệu được giữ sau khi tắt ứng dụng.");
        JPanel actions = new JPanel(new GridLayout(2, 1, 0, 10));
        actions.setOpaque(false);
        actions.add(startButton);
        actions.add(stopButton);
        JPanel form = new JPanel(new BorderLayout(0, 14));
        form.setOpaque(false);
        form.add(fields, BorderLayout.NORTH);
        form.add(actions, BorderLayout.CENTER);
        JLabel hint = Style.label("<html>Database nằm trên máy server.<br>Client dùng cùng cổng TCP.</html>", 12, false);
        hint.setForeground(Style.MUTED);
        form.add(hint, BorderLayout.SOUTH);
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.add(form, BorderLayout.NORTH);
        card.add(wrapper, BorderLayout.CENTER);
        return card;
    }

    private JPanel stat(String title, JLabel value) {
        JPanel card = Style.card(title);
        card.add(value, BorderLayout.CENTER);
        return card;
    }

    private void startServer() {
        if (busy || (server != null && server.isRunning())) return;
        int port;
        Path file;
        try {
            port = Integer.parseInt(portField.getText().trim());
            if (port < 1 || port > 65535 || databaseField.getText().isBlank()) throw new IllegalArgumentException();
            file = Path.of(databaseField.getText().trim());
        } catch (IllegalArgumentException exception) {
            statusLabel.setText("Nhập cổng từ 1–65535 và đường dẫn database hợp lệ.");
            return;
        }
        ChatServer next = new ChatServer();
        server = next;
        busy = true;
        statusLabel.setText("Đang mở server...");
        refresh();
        new Thread(() -> {
            String result;
            try {
                next.start(port, file);
                result = "Đang lắng nghe cổng " + port + " · Database: " + file.toAbsolutePath();
            } catch (Exception exception) {
                result = "Không khởi động được: " + exception.getMessage();
            }
            String message = result;
            SwingUtilities.invokeLater(() -> {
                if (closing) {
                    // Cửa sổ có thể đã đóng trong lúc đang mở database.
                    new Thread(next::stop, "server-cancel-start").start();
                    return;
                }
                busy = false;
                statusLabel.setText(message);
                statusLabel.setToolTipText(message);
                refresh();
            });
        }, "server-start").start();
    }

    private void stopServer() {
        if (server == null || busy) return;
        ChatServer current = server;
        busy = true;
        refresh();
        new Thread(() -> {
            current.stop();
            SwingUtilities.invokeLater(() -> {
                if (closing) return;
                busy = false;
                statusLabel.setText("Server đã dừng. Tin nhắn vẫn được lưu trong database.");
                refresh();
            });
        }, "server-stop").start();
    }

    private void refresh() {
        boolean running = server != null && server.isRunning();
        stateValue.setText(busy ? "Đang xử lý" : running ? "Đang chạy" : "Đã dừng");
        stateValue.setForeground(running ? new Color(0x24734E) : Style.MUTED);
        startButton.setEnabled(!running && !busy);
        stopButton.setEnabled(running && !busy);
        portField.setEnabled(!running && !busy);
        databaseField.setEnabled(!running && !busy);
        if (server == null) return;
        clientsValue.setText(String.valueOf(server.getClientCount()));
        messagesValue.setText(String.valueOf(server.getMessageCount()));
        String log = server.getLogText();
        if (!logArea.getText().equals(log)) {
            logArea.setText(log);
            logArea.setCaretPosition(logArea.getDocument().getLength());
        }
    }
}
