package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.client.network.ChatClient;
import vn.edu.studygroup.client.ui.Style;
import vn.edu.studygroup.common.protocol.Protocol;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;

public class ClientFrame extends JFrame {
    private final JTextField nameField = new JTextField("Sinh viên");
    private final JTextField hostField = new JTextField("127.0.0.1");
    private final JTextField portField = new JTextField("5050");
    private final JTextField messageField = new JTextField();
    private final JButton connectButton = Style.button("Kết nối", true);
    private final JButton disconnectButton = Style.button("Ngắt kết nối", false);
    private final JButton sendButton = Style.button("Gửi tin", true);
    private final JButton historyButton = Style.button("Tải lịch sử", false);
    private final JTextArea chatArea = Style.textArea();
    private final JTextArea historyArea = Style.textArea();
    private final JLabel statusLabel = Style.label("Chưa kết nối", 13, true);
    private final JTabbedPane tabs = new JTabbedPane();
    private ChatClient client;
    private boolean connected;
    private boolean sending;
    private boolean loadingHistory;

    public ClientFrame() {
        setTitle("StudyGroup · Không gian học tập");
        setSize(1080, 700);
        setMinimumSize(new Dimension(930, 610));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(0, 20));
        root.add(Style.header("StudyGroup / Cùng nhau học tốt hơn",
                "PHÒNG HỌC CHUNG    ·    Chia sẻ câu hỏi, trao đổi và cùng tiến bộ"), BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(20, 0));
        body.setBorder(BorderFactory.createEmptyBorder(0, 22, 0, 22));
        body.add(createConnectionPanel(), BorderLayout.WEST);
        body.add(createChatPanel(), BorderLayout.CENTER);
        root.add(body, BorderLayout.CENTER);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(0, 24, 16, 24));
        root.add(statusLabel, BorderLayout.SOUTH);
        setContentPane(root);
        updateControls();
        connectButton.addActionListener(event -> connect());
        disconnectButton.addActionListener(event -> disconnect());
        sendButton.addActionListener(event -> sendMessage());
        messageField.addActionListener(event -> sendMessage());
        historyButton.addActionListener(event -> loadHistory());
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) { disconnect(); }
        });
    }

    private JPanel createConnectionPanel() {
        JPanel card = Style.card("Vào phòng học");
        card.setPreferredSize(new Dimension(280, 0));
        JPanel form = new JPanel(new GridLayout(3, 1, 0, 10));
        form.setOpaque(false);
        form.add(Style.field("Tên hiển thị", nameField));
        form.add(Style.field("Địa chỉ server", hostField));
        form.add(Style.field("Cổng kết nối", portField));
        JPanel actions = new JPanel(new GridLayout(2, 1, 0, 10));
        actions.setOpaque(false);
        actions.add(connectButton);
        actions.add(disconnectButton);
        JPanel settings = new JPanel(new BorderLayout(0, 14));
        settings.setOpaque(false);
        settings.add(form, BorderLayout.NORTH);
        settings.add(actions, BorderLayout.CENTER);
        JLabel hint = Style.label("<html>Cùng máy: 127.0.0.1<br>Khác máy: IP của server.</html>", 12, false);
        hint.setForeground(Style.MUTED);
        settings.add(hint, BorderLayout.SOUTH);
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.add(settings, BorderLayout.NORTH);
        card.add(wrapper, BorderLayout.CENTER);
        return card;
    }

    private JPanel createChatPanel() {
        JPanel card = Style.card("Phòng học chung");
        tabs.addTab("Trò chuyện", new JScrollPane(chatArea));
        JPanel history = new JPanel(new BorderLayout(0, 10));
        history.setBackground(Color.WHITE);
        history.add(Style.label("50 tin nhắn gần nhất đã lưu trên server", 12, false), BorderLayout.NORTH);
        history.add(new JScrollPane(historyArea), BorderLayout.CENTER);
        history.add(historyButton, BorderLayout.SOUTH);
        tabs.addTab("Lịch sử", history);
        card.add(tabs, BorderLayout.CENTER);
        messageField.setMargin(new Insets(10, 10, 10, 10));
        messageField.setToolTipText("Nhập tin nhắn rồi nhấn Enter. Tối đa 2000 ký tự.");
        messageField.getAccessibleContext().setAccessibleName("Nội dung tin nhắn");
        JPanel composer = new JPanel(new BorderLayout(10, 0));
        composer.setOpaque(false);
        composer.add(messageField, BorderLayout.CENTER);
        composer.add(sendButton, BorderLayout.EAST);
        card.add(composer, BorderLayout.SOUTH);
        return card;
    }

    private void connect() {
        String name = nameField.getText().trim();
        String host = hostField.getText().trim();
        if (!Protocol.validName(name)) {
            statusLabel.setText("Tên cần 1–30 ký tự, không chứa dấu | hoặc xuống dòng.");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
            if (port < 1 || port > 65535 || host.isEmpty()) throw new IllegalArgumentException();
        } catch (IllegalArgumentException exception) {
            statusLabel.setText("Nhập địa chỉ server và cổng từ 1 đến 65535.");
            return;
        }
        ChatClient connection = new ChatClient();
        client = connection;
        statusLabel.setText("Đang kết nối đến " + host + ":" + port + "...");
        updateControls();
        // Chờ kết nối và nhận tin trên Thread riêng, để cửa sổ không bị treo.
        new Thread(() -> {
            try {
                connection.connect(host, port, name);
                SwingUtilities.invokeLater(() -> {
                    if (client != connection) return;
                    connected = true;
                    statusLabel.setText("Đã kết nối · " + host + ":" + port + " · " + name);
                    append(chatArea, "Đã vào phòng học với tên " + name + ".\n");
                    updateControls();
                    messageField.requestFocusInWindow();
                });
                String line;
                while ((line = connection.readLine()) != null) {
                    String received = line;
                    SwingUtilities.invokeLater(() -> {
                        if (client == connection) showMessage(received);
                    });
                }
            } catch (IOException exception) {
                SwingUtilities.invokeLater(() -> {
                    if (client == connection) append(chatArea, "Thông báo: " + exception.getMessage());
                });
            } finally {
                connection.close();
                SwingUtilities.invokeLater(() -> {
                    if (client != connection) return;
                    client = null;
                    connected = false;
                    sending = false;
                    loadingHistory = false;
                    statusLabel.setText("Đã ngắt kết nối. Bạn có thể kết nối lại.");
                    updateControls();
                });
            }
        }, "client-receive").start();
    }

    private void sendMessage() {
        String message = messageField.getText().trim();
        if (!connected || sending) return;
        if (!Protocol.validMessage(message)) {
            statusLabel.setText("Tin nhắn cần 1–2000 ký tự, không chứa xuống dòng.");
            return;
        }
        sending = true;
        updateControls();
        sendLine("MSG|" + message, true);
    }

    private void loadHistory() {
        if (!connected || loadingHistory) return;
        historyArea.setText("");
        loadingHistory = true;
        updateControls();
        sendLine("HISTORY", false);
    }

    private void sendLine(String line, boolean message) {
        ChatClient connection = client;
        new Thread(() -> {
            try {
                connection.send(line);
                SwingUtilities.invokeLater(() -> {
                    if (client != connection) return;
                    if (message) {
                        messageField.setText("");
                        sending = false;
                        statusLabel.setText("Đã gửi đến server.");
                    }
                    updateControls();
                    if (message) messageField.requestFocusInWindow();
                });
            } catch (IOException exception) {
                connection.close(); // Luồng nhận sẽ dọn trạng thái và cho phép kết nối lại.
            }
        }, "client-send").start();
    }

    private void showMessage(String line) {
        String[] parts = line.split("\\|", 4);
        if (parts.length == 4 && (parts[0].equals("MSG") || parts[0].equals("HISTORY"))) {
            JTextArea area = parts[0].equals("MSG") ? chatArea : historyArea;
            append(area, "[" + parts[1] + "] " + parts[2] + "\n" + parts[3] + "\n");
        } else if (line.equals("END")) {
            loadingHistory = false;
            if (historyArea.getText().isEmpty()) historyArea.setText("Chưa có tin nhắn được lưu.");
            updateControls();
        } else if (line.startsWith("ERROR|")) {
            statusLabel.setText(line.substring(6));
            append(chatArea, "Server: " + line.substring(6));
            if (loadingHistory) historyArea.setText(line.substring(6));
        }
    }

    private void disconnect() {
        ChatClient connection = client;
        client = null;
        connected = false;
        sending = false;
        loadingHistory = false;
        statusLabel.setText("Chưa kết nối");
        updateControls();
        if (connection != null) new Thread(connection::close, "client-close").start();
    }

    private void updateControls() {
        boolean idle = client == null;
        connectButton.setEnabled(idle);
        disconnectButton.setEnabled(!idle);
        nameField.setEnabled(idle);
        hostField.setEnabled(idle);
        portField.setEnabled(idle);
        messageField.setEnabled(connected && !sending);
        sendButton.setEnabled(connected && !sending);
        historyButton.setEnabled(connected && !loadingHistory);
        getRootPane().setDefaultButton(connected ? sendButton : connectButton);
    }

    private void append(JTextArea area, String text) {
        if (area.getDocument().getLength() > 100000) area.setText("");
        area.append(text + "\n");
        area.setCaretPosition(area.getDocument().getLength());
    }
}
