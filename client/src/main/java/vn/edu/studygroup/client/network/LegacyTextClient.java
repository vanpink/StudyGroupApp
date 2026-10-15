package vn.edu.studygroup.client.network;

import vn.edu.studygroup.common.protocol.Protocol;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Legacy text transport for the retained UI; not compatible with protocol v1. Use ProtocolClient. */
@Deprecated
public class LegacyTextClient {
    private final Socket socket = new Socket();
    private BufferedReader reader;
    private PrintWriter writer;

    public void connect(String host, int port, String name) throws IOException {
        if (!Protocol.validName(name)) throw new IOException("Tên cần 1–30 ký tự, không chứa dấu |.");
        try {
            socket.connect(new InetSocketAddress(host, port), 5000);
            socket.setSoTimeout(5000);
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            writer = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            send("JOIN|" + name);
            String reply = readLine();
            if (reply == null || !reply.startsWith("OK|")) {
                throw new IOException(reply == null ? "Server đã đóng kết nối." : reply.replaceFirst("^ERROR\\|", ""));
            }
            socket.setSoTimeout(0);
        } catch (IOException exception) {
            close();
            throw exception;
        }
    }

    public String readLine() throws IOException { return Protocol.readLine(reader); }

    public synchronized void send(String line) throws IOException {
        if (writer == null || socket.isClosed()) throw new IOException("Chưa kết nối server.");
        writer.println(line);
        if (writer.checkError()) throw new IOException("Không gửi được dữ liệu đến server.");
    }

    public void close() {
        try { socket.close(); } catch (IOException ignored) { }
    }
}
