package vn.edu.studygroup.server.network;

import vn.edu.studygroup.server.repository.Database;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Server TCP dùng được cả từ cửa sổ Swing lẫn dòng lệnh. */
public class ChatServer {
    private volatile ServerSocket serverSocket;
    private volatile Database database;
    private final List<ClientHandler> clients = new ArrayList<>();
    private final List<String> logs = new ArrayList<>();

    public synchronized void start(int port, Path databaseFile) throws IOException, SQLException {
        if (serverSocket != null) throw new IOException("Server này đã được khởi tạo.");
        ServerSocket listener = new ServerSocket(port);
        try {
            database = new Database(databaseFile);
        } catch (IOException | SQLException exception) {
            listener.close();
            throw exception;
        }
        serverSocket = listener;
        log("Đang lắng nghe cổng " + listener.getLocalPort());
        log("Database: " + database.getFile());
        new Thread(() -> acceptClients(listener), "server-accept").start();
    }

    private void acceptClients(ServerSocket listener) {
        try {
            while (!listener.isClosed()) {
                Socket socket = listener.accept();
                ClientHandler client = new ClientHandler(socket, this, database);
                synchronized (clients) {
                    if (listener.isClosed() || clients.size() >= 30) {
                        socket.close();
                        continue;
                    }
                    clients.add(client);
                }
                // Mỗi client có một luồng riêng để nhận tin nhắn.
                new Thread(client, "client-" + socket.getPort()).start();
            }
        } catch (IOException exception) {
            if (!listener.isClosed()) {
                log("Lỗi nhận kết nối: " + exception.getMessage());
                stop();
            }
        }
    }

    public void broadcast(String line) {
        List<ClientHandler> currentClients;
        synchronized (clients) {
            currentClients = new ArrayList<>(clients);
        }
        // Không giữ khóa danh sách khi gửi: stop() vẫn đóng được socket đang chờ ghi.
        for (ClientHandler client : currentClients) {
            if (client.isJoined()) client.send(line);
        }
    }

    public void removeClient(ClientHandler client) {
        synchronized (clients) { clients.remove(client); }
    }

    public synchronized void stop() {
        if (!isRunning()) return;
        try { serverSocket.close(); } catch (IOException ignored) { }
        synchronized (clients) {
            for (ClientHandler client : clients) client.close();
            clients.clear();
        }
        log("Server đã dừng. Dữ liệu vẫn được giữ trong database.");
    }

    public boolean isRunning() { return serverSocket != null && !serverSocket.isClosed(); }
    public int getPort() { return serverSocket == null ? 0 : serverSocket.getLocalPort(); }
    public int getMessageCount() { return database == null ? 0 : database.getMessageCount(); }

    public int getClientCount() {
        int count = 0;
        synchronized (clients) {
            for (ClientHandler client : clients) if (client.isJoined()) count++;
        }
        return count;
    }

    public void log(String message) {
        String line = LocalTime.now().withNano(0) + "  " + message;
        synchronized (logs) {
            if (logs.size() >= 200) logs.remove(0);
            logs.add(line);
        }
        System.out.println(line);
    }

    public String getLogText() {
        synchronized (logs) { return String.join("\n", logs); }
    }
}
