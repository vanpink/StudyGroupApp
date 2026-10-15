package vn.edu.studygroup.client.network;

import vn.edu.studygroup.common.protocol.codec.MessageCodec;

/** Application TCP v2 transport; one instance is owned by each account connection. */
public final class ChatClient extends ProtocolClient {
    public ChatClient() { super(MessageCodec.DEFAULT_MAX_BYTES); }
}
