package vn.edu.studygroup.server.handler;

import vn.edu.studygroup.common.protocol.message.Message;
import vn.edu.studygroup.server.service.RequestException;
import vn.edu.studygroup.server.session.ClientSession;

/** Handles one validated message type without reading or writing a socket. */
@FunctionalInterface
public interface MessageHandler {
    Message handle(Message request, ClientSession session) throws RequestException;
}
