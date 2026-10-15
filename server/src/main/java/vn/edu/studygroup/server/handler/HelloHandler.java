package vn.edu.studygroup.server.handler;

import vn.edu.studygroup.common.protocol.message.Message;
import vn.edu.studygroup.server.service.HandshakeService;
import vn.edu.studygroup.server.service.RequestException;
import vn.edu.studygroup.server.session.ClientSession;

/** Routes HELLO to version negotiation. */
public final class HelloHandler implements MessageHandler {
    private final HandshakeService service;
    public HelloHandler(HandshakeService service) { this.service = service; }
    @Override public Message handle(Message request, ClientSession session) throws RequestException {
        return service.hello(request, session);
    }
}
