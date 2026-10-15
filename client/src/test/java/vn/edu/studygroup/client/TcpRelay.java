package vn.edu.studygroup.client;

import java.io.*;
import java.net.*;
import java.util.Set;
import java.util.concurrent.*;

/** Test-only cable fault: drops existing sockets and rejects reconnects until restored. */
final class TcpRelay implements AutoCloseable {
    private final ServerSocket listener = new ServerSocket(0, 10, InetAddress.getLoopbackAddress());
    private final int destination;
    private final ExecutorService threads = Executors.newCachedThreadPool();
    private final Set<Socket> sockets = ConcurrentHashMap.newKeySet();
    private volatile boolean down, closed;
    TcpRelay(int destination) throws IOException { this.destination = destination; threads.execute(this::accept); }
    int port() { return listener.getLocalPort(); }
    void disconnect() throws IOException { down = true; for (Socket socket : sockets) socket.close(); }
    void restore() { down = false; }
    private void accept() {
        while (!closed) try {
            Socket incoming = listener.accept();
            if (down) { incoming.close(); continue; }
            Socket outgoing = new Socket(InetAddress.getLoopbackAddress(), destination);
            sockets.add(incoming); sockets.add(outgoing);
            threads.execute(() -> copy(incoming, outgoing)); threads.execute(() -> copy(outgoing, incoming));
        } catch (IOException failure) { if (!closed) throw new UncheckedIOException(failure); }
    }
    private void copy(Socket source, Socket target) {
        try (source; target) { source.getInputStream().transferTo(target.getOutputStream()); }
        catch (IOException expectedWhenCableDropped) { /* Fault injection closes both directions. */ }
        finally { sockets.remove(source); sockets.remove(target); }
    }
    @Override public void close() throws Exception {
        closed = true; listener.close(); disconnect(); threads.shutdownNow();
        if (!threads.awaitTermination(5, TimeUnit.SECONDS)) throw new IllegalStateException("Relay threads leaked");
    }
}
