package vn.edu.studygroup.server.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.StudyRequests.*;
import vn.edu.studygroup.common.dto.StudyResponses.History;
import vn.edu.studygroup.common.error.*;
import vn.edu.studygroup.common.protocol.codec.MessageCodec;
import vn.edu.studygroup.common.protocol.message.*;
import vn.edu.studygroup.server.service.*;
import vn.edu.studygroup.server.session.ClientSession;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

/** Strict payload decoding and safe error mapping; business permissions stay in the service. */
public final class CollaborationHandler implements MessageHandler {
    private static final Logger LOG = LoggerFactory.getLogger(CollaborationHandler.class);
    private final CollaborationService service;
    public CollaborationHandler(CollaborationService service) { this.service = service; }

    @Override public Message handle(Message request, ClientSession session) throws RequestException {
        Long user = session.userId();
        if (user==null) throw new RequestException(ErrorCode.AUTH_FAILED, "Vui lòng đăng nhập để tiếp tục.", false);
        try {
            Object response = switch (request.type()) {
                case "GROUP_CREATE" -> service.create(user, StudyJson.read(request.payload(), GroupCreate.class));
                case "GROUP_JOIN" -> service.join(user, StudyJson.read(request.payload(), GroupJoin.class));
                case "GROUP_LEAVE" -> service.leave(user, StudyJson.read(request.payload(), GroupId.class));
                case "GROUP_LIST" -> { StudyJson.empty(request.payload()); yield service.list(user); }
                case "GROUP_DETAIL" -> service.detail(user, StudyJson.read(request.payload(), GroupId.class));
                case "GROUP_UPDATE" -> service.update(user, StudyJson.read(request.payload(), GroupUpdate.class));
                case "GROUP_KICK" -> service.kick(user, StudyJson.read(request.payload(), GroupMember.class));
                case "GROUP_TRANSFER_OWNER" -> service.transfer(user, StudyJson.read(request.payload(), GroupMember.class));
                case "GROUP_DELETE" -> service.delete(user, StudyJson.read(request.payload(), GroupDelete.class));
                case "GROUP_REGEN_INVITE" -> service.regenerate(user, StudyJson.read(request.payload(), GroupId.class));
                case "CHAT_SEND" -> service.send(user, StudyJson.read(request.payload(), ChatSend.class));
                case "CHAT_HISTORY" -> service.history(user, StudyJson.read(request.payload(), ChatHistory.class));
                case "CHAT_EDIT" -> service.edit(user, StudyJson.read(request.payload(), ChatEdit.class));
                case "CHAT_DELETE" -> service.deleteMessage(user, StudyJson.read(request.payload(), MessageId.class));
                case "CHAT_MARK_READ" -> service.markRead(user, StudyJson.read(request.payload(), MarkRead.class));
                case "CHAT_CONVERSATIONS" -> { StudyJson.empty(request.payload()); yield service.conversations(user); }
                case "PRESENCE_SNAPSHOT" -> { StudyJson.empty(request.payload()); yield service.snapshot(user); }
                case "TYPING_START", "TYPING_STOP" -> service.typing(user, StudyJson.read(request.payload(), GroupId.class), request.type().equals("TYPING_START"));
                default -> throw new RequestException(ErrorCode.UNSUPPORTED_TYPE, "Loại yêu cầu không được hỗ trợ.", false);
            };
            if (response instanceof History history) return historyReply(request, session.maxMessageBytes(), history);
            return request.reply(MessageType.valueOf(request.type()), StudyJson.write(response));
        } catch (IllegalArgumentException exception) {
            throw new RequestException(ErrorCode.VALIDATION_FAILED, "Dữ liệu yêu cầu không hợp lệ.", false);
        } catch (SQLException exception) {
            // Engine diagnostics may contain submitted values: never log the SQL message or payload.
            LOG.error("Collaboration storage failure (SQL code {})", exception.getErrorCode());
            throw new RequestException(ErrorCode.INTERNAL_ERROR, "Không thể xử lý dữ liệu lúc này. Vui lòng thử lại.", false);
        }
    }

    private Message historyReply(Message request, int maxBytes, History history) throws RequestException {
        MessageCodec codec = new MessageCodec(maxBytes);
        History page = history;
        while (true) {
            Message response = request.reply(MessageType.CHAT_HISTORY, StudyJson.write(page));
            try { codec.encode(response); return response; }
            catch (ProtocolException tooLarge) {
                if (tooLarge.getCode()!=ErrorCode.MESSAGE_TOO_LARGE || page.messages().size()<=1)
                    throw new RequestException(ErrorCode.MESSAGE_TOO_LARGE, "Giới hạn khung không đủ chứa tin nhắn. Vui lòng tăng max.message.bytes trên server.", false);
                page = new History(List.copyOf(page.messages().subList(1,page.messages().size())), true);
            } catch (IOException exception) {
                throw new RequestException(ErrorCode.INTERNAL_ERROR, "Không thể mã hóa lịch sử tin nhắn.", false);
            }
        }
    }
}
