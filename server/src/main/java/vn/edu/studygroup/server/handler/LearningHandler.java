package vn.edu.studygroup.server.handler;

import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.dto.StudyJson;
import vn.edu.studygroup.common.error.*;
import vn.edu.studygroup.common.protocol.codec.MessageCodec;
import vn.edu.studygroup.common.protocol.message.*;
import vn.edu.studygroup.server.service.*;
import vn.edu.studygroup.server.session.ClientSession;
import java.util.*;

/** New v2 routes only; checks authentication, decodes strict payloads and bounds replies. */
public final class LearningHandler implements MessageHandler {
    public static final Set<String> TYPES=Set.of("DOCUMENT_UPLOAD_BEGIN","DOCUMENT_UPLOAD_CHUNK","DOCUMENT_UPLOAD_COMMIT",
            "DOCUMENT_UPLOAD_CANCEL","DOCUMENT_LIST","DOCUMENT_DOWNLOAD","DOCUMENT_DELETE","SCHEDULE_LIST","SCHEDULE_SAVE",
            "SCHEDULE_DELETE","TASK_LIST","TASK_SAVE","TASK_DELETE","NOTIFICATION_LIST","NOTIFICATION_READ");
    private final LearningService service;
    private final IpRateLimiter writes=new IpRateLimiter(120,java.time.Clock.systemUTC());
    public LearningHandler(LearningService service){this.service=service;}
    @Override public Message handle(Message request,ClientSession session)throws RequestException{
        Long user=session.userId();
        if(user==null)throw new RequestException(ErrorCode.AUTH_REQUIRED,"Vui lòng đăng nhập.",false);
        if(Set.of("DOCUMENT_UPLOAD_BEGIN","SCHEDULE_SAVE","TASK_SAVE","DOCUMENT_DELETE","SCHEDULE_DELETE","TASK_DELETE").contains(request.type())
                &&!writes.allow(Long.toString(user)))throw new RequestException(ErrorCode.RATE_LIMITED,"Bạn thao tác quá nhanh, hãy thử lại sau.",false);
        try{
            Object result=switch(request.type()){
                case "DOCUMENT_UPLOAD_BEGIN"->service.begin(user,session.id(),StudyJson.read(request.payload(),UploadBegin.class),session.maxMessageBytes());
                case "DOCUMENT_UPLOAD_CHUNK"->service.chunk(user,session.id(),StudyJson.read(request.payload(),UploadChunk.class));
                case "DOCUMENT_UPLOAD_COMMIT"->service.commit(user,session.id(),StudyJson.read(request.payload(),UploadId.class));
                case "DOCUMENT_UPLOAD_CANCEL"->service.cancel(user,session.id(),StudyJson.read(request.payload(),UploadId.class));
                case "DOCUMENT_LIST"->service.documents(user,StudyJson.read(request.payload(),GroupPage.class));
                case "DOCUMENT_DOWNLOAD"->service.download(user,StudyJson.read(request.payload(),Download.class),session.maxMessageBytes());
                case "DOCUMENT_DELETE"->service.deleteDocument(user,StudyJson.read(request.payload(),ItemId.class));
                case "SCHEDULE_LIST"->service.schedules(user,StudyJson.read(request.payload(),ScheduleQuery.class));
                case "SCHEDULE_SAVE"->service.saveSchedule(user,StudyJson.read(request.payload(),ScheduleSave.class));
                case "SCHEDULE_DELETE"->service.deleteSchedule(user,StudyJson.read(request.payload(),ItemId.class));
                case "TASK_LIST"->service.tasks(user,StudyJson.read(request.payload(),TaskQuery.class));
                case "TASK_SAVE"->service.saveTask(user,StudyJson.read(request.payload(),TaskSave.class));
                case "TASK_DELETE"->service.deleteTask(user,StudyJson.read(request.payload(),ItemId.class));
                case "NOTIFICATION_LIST"->{service.subscribe(user,session);yield service.notifications(user,StudyJson.read(request.payload(),NotificationQuery.class));}
                case "NOTIFICATION_READ"->service.read(user,StudyJson.read(request.payload(),NotificationRead.class));
                default->throw new IllegalArgumentException("Unknown resource route");
            };
            return reply(request,result,session.maxMessageBytes());
        }catch(RequestException e){throw e;}
        catch(IllegalArgumentException e){throw new RequestException(ErrorCode.VALIDATION_FAILED,"Dữ liệu yêu cầu không hợp lệ.",false);}
        catch(Exception e){
            org.slf4j.LoggerFactory.getLogger(LearningHandler.class).warn("Group resource request failed; no payload logged");
            throw new RequestException(ErrorCode.INTERNAL_ERROR,"Không xử lý được dữ liệu hoặc tệp. Vui lòng thử lại.",false);
        }
    }
    private Message reply(Message request,Object result,int max)throws Exception{
        MessageCodec codec=new MessageCodec(max);
        while(true){
            Message response=request.reply(MessageType.valueOf(request.type()),StudyJson.write(result));
            try{codec.encode(response);return response;}
            catch(ProtocolException e){
                if(e.getCode()!=ErrorCode.MESSAGE_TOO_LARGE)throw e;
                if(result instanceof Documents p&&p.items().size()>1){var rows=p.items().subList(0,p.items().size()-1);result=new Documents(rows,rows.get(rows.size()-1).id());}
                else if(result instanceof Schedules p&&p.items().size()>1){var rows=p.items().subList(0,p.items().size()-1);result=new Schedules(rows,rows.get(rows.size()-1).id());}
                else if(result instanceof Tasks p&&p.items().size()>1){var rows=p.items().subList(0,p.items().size()-1);result=new Tasks(rows,rows.get(rows.size()-1).id());}
                else if(result instanceof Notifications p&&p.items().size()>1){var rows=p.items().subList(0,p.items().size()-1);result=new Notifications(rows,rows.get(rows.size()-1).id(),p.unreadCount());}
                else throw new RequestException(ErrorCode.MESSAGE_TOO_LARGE,"Giới hạn khung server quá nhỏ cho mục này.",false);
            }
        }
    }
}

