package vn.edu.studygroup.server.network;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.studygroup.common.error.ErrorCode;
import vn.edu.studygroup.common.error.ProtocolException;
import vn.edu.studygroup.common.protocol.codec.MessageCodec;
import vn.edu.studygroup.common.protocol.message.Message;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.dispatcher.MessageDispatcher;
import vn.edu.studygroup.server.service.RequestException;
import vn.edu.studygroup.server.session.ClientSession;
import vn.edu.studygroup.server.session.SessionManager;
import vn.edu.studygroup.server.session.RealtimeHub;
import java.io.*;
import java.net.SocketTimeoutException;

/** Reads complete frames for one connection and delegates requests to the dispatcher. */
public final class ClientHandler implements Runnable {
    private static final Logger LOG = LoggerFactory.getLogger(ClientHandler.class);
    private final ClientSession session;
    private final SessionManager sessions;
    private final MessageCodec codec;
    private final MessageDispatcher dispatcher;
    private final ServerConfig config;
    private final RealtimeHub realtime;

    public ClientHandler(ClientSession session, SessionManager sessions, MessageCodec codec,
                         MessageDispatcher dispatcher, ServerConfig config, RealtimeHub realtime) {
        this.session = session; this.sessions = sessions; this.codec = codec;
        this.dispatcher = dispatcher; this.config = config;
        this.realtime = realtime;
    }

    @Override public void run() {
        LOG.info("Session {} connected from {}", session.id(), session.socket().getRemoteSocketAddress());
        String requestId = "unavailable";
        try {
            session.startWriter();
            InputStream input = session.socket().getInputStream();
            while (!session.isClosed()) {
                requestId = "unavailable";
                Message request = codec.read(input);
                if (request == null) break;
                requestId = request.requestId();
                try {
                    String tokenBefore = session.tokenFingerprint();
                    Message response = dispatcher.dispatch(request, session);
                    session.touch();
                    session.send(response);
                    realtime.authenticationChanged(session);
                    if (request.type().equals("LOGOUT")) realtime.revokeToken(tokenBefore);
                    if (session.handshakeComplete()) session.socket().setSoTimeout(config.sessionTimeoutMillis());
                } catch (RequestException exception) {
                    Message error = Message.error(requestId, exception.code(), exception.getMessage());
                    if (!exception.fields().isEmpty()) {
                        var fields = ((com.fasterxml.jackson.databind.node.ObjectNode) error.payload()).putObject("fields");
                        exception.fields().forEach(fields::put);
                    }
                    if (exception.closeConnection()) session.sendAndWait(error); else session.send(error);
                    realtime.authenticationChanged(session);
                    if (exception.closeConnection()) break;
                } finally {
                    if (request.payload() instanceof com.fasterxml.jackson.databind.node.ObjectNode object) object.removeAll();
                }
            }
        } catch (ProtocolException exception) {
            LOG.warn("Session {} rejected frame: {}", session.id(), exception.getCode());
            sendError(requestId, exception.getCode(), exception.getMessage());
        } catch (EOFException exception) {
            LOG.info("Session {} sent a truncated frame", session.id());
        } catch (SocketTimeoutException exception) {
            LOG.info("Session {} read timeout", session.id());
        } catch (IOException exception) {
            if (!session.isClosed()) LOG.info("Session {} connection ended: {}", session.id(), exception.toString());
        } catch (RuntimeException exception) {
            // Exception messages can include JSON values; never log payload-bearing causes.
            LOG.error("Session {} request failed ({})", session.id(), exception.getClass().getSimpleName());
            sendError(requestId, ErrorCode.INTERNAL_ERROR, "Request could not be processed");
        } finally {
            session.close();
            sessions.remove(session);
            session.awaitWriter();
            LOG.info("Session {} closed", session.id());
        }
    }

    private void sendError(String requestId, ErrorCode code, String detail) {
        try { session.sendAndWait(Message.error(requestId, code, detail)); }
        catch (IOException exception) { LOG.debug("Cannot send error to session {}", session.id(), exception); }
    }
}
