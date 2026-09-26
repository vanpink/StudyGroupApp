package vn.edu.studygroup.server.network;

import vn.edu.studygroup.common.protocol.Protocol;
import vn.edu.studygroup.server.repository.Database;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

/** Một đối tượng xử lý một client: nhận dòng, lưu SQL, gửi trả qua socket. */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private final ChatServer server;
    private final Database database;
    private PrintWriter writer;
    private volatile boolean joined;
    private String name;

    public ClientHandler(Socket socket, ChatServer server, Database database) {
        this.socket = socket;
        this.server = server;
        this.database = database;
    }

    @Override
    public void run() {
        try (socket;
             BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            writer = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            socket.setSoTimeout(10000); // Client có 10 giây để gửi tên.
            String firstLine = Protocol.readLine(reader);
            if (firstLine == null || !firstLine.startsWith("JOIN|")) {
                send("ERROR|Cần gửi tên trước khi trò chuyện.");
                return;
            }
            String requestedName = firstLine.substring(5).trim();
            if (!Protocol.validName(requestedName)) {
                send("ERROR|Tên cần 1–30 ký tự, không chứa dấu | hoặc xuống dòng.");
                return;
            }
            name = requestedName;
            socket.setSoTimeout(0);
            // OK luôn được gửi trước mọi tin nhắn do client khác phát đến.
            synchronized (this) {
                joined = true;
                send("OK|" + name);
            }
            server.log(name + " đã kết nối.");

            String line;
            while ((line = Protocol.readLine(reader)) != null) {
                if (line.equals("QUIT")) break;
                if (line.equals("HISTORY")) {
                    sendHistory();
                } else if (line.startsWith("MSG|")) {
                    saveAndSend(line.substring(4).trim());
                } else {
                    send("ERROR|Lệnh không hợp lệ.");
                }
            }
        } catch (IOException exception) {
            if (server.isRunning()) server.log("Kết nối kết thúc: " + exception.getMessage());
        } finally {
            joined = false;
            server.removeClient(this);
            if (name != null) server.log(name + " đã ngắt kết nối.");
        }
    }

    private void saveAndSend(String message) {
        if (!Protocol.validMessage(message)) {
            send("ERROR|Tin nhắn cần 1–2000 ký tự và nằm trên một dòng.");
            return;
        }
        try {
            String time = database.saveMessage(name, message);
            // Chỉ phát tin sau khi lưu thành công.
            server.broadcast("MSG|" + time + "|" + name + "|" + message);
            server.log("Đã lưu tin nhắn của " + name + ".");
        } catch (SQLException exception) {
            server.log("Lỗi database: " + exception.getMessage());
            send("ERROR|Không lưu được tin nhắn. Hãy thử lại.");
        }
    }

    private void sendHistory() {
        try {
            for (String[] message : database.getHistory()) {
                send("HISTORY|" + message[0] + "|" + message[1] + "|" + message[2]);
            }
        } catch (SQLException exception) {
            server.log("Lỗi đọc lịch sử: " + exception.getMessage());
            send("ERROR|Không đọc được lịch sử.");
        }
        send("END");
    }

    // Nhiều client có thể cùng phát tin; mỗi lần ghi phải giữ nguyên một dòng.
    public synchronized void send(String line) {
        writer.println(line);
        if (writer.checkError()) close();
    }

    public boolean isJoined() { return joined; }

    public void close() {
        try { socket.close(); } catch (IOException ignored) { }
    }
}
