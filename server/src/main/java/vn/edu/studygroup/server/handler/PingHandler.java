package vn.edu.studygroup.server.handler;

import vn.edu.studygroup.common.protocol.message.Message;
import vn.edu.studygroup.server.service.HeartbeatService;
import vn.edu.studygroup.server.service.RequestException;
import vn.edu.studygroup.server.session.ClientSession;

/** Routes PING to the heartbeat service. */
public final class PingHandler implements MessageHandler {
    private final HeartbeatService service;
    public PingHandler(HeartbeatService service) { this.service = service; }
    @Override public Message handle(Message request, ClientSession session) throws RequestException { return service.ping(request); }
}
