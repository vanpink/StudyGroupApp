package vn.edu.studygroup.client.ui.controller;

import vn.edu.studygroup.client.service.AuthFailure;
import vn.edu.studygroup.client.ui.view.*;
import vn.edu.studygroup.client.ui.workspace.WorkspaceContext;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.protocol.message.MessageType;
import vn.edu.studygroup.common.ui.component.Dialogs;
import javax.swing.*;
import java.io.*;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Owns one tab's worker, selection epoch and cancellable transfer; view stays IO-free. */
public final class LearningController implements AutoCloseable {
    private final LearningPanel view;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->new Thread(r,"studygroup-resources"));
    private WorkspaceContext context;
    private Long group;
    private long epoch,cursor;
    private boolean closed,online=true,busy,transferring,suppress;
    private StudyResponses.GroupDetail detail;
    private AtomicBoolean cancelled=new AtomicBoolean();
    public LearningController(LearningPanel view){
        this.view=view;
        view.create.addActionListener(e->create());view.edit.addActionListener(e->edit());
        view.delete.addActionListener(e->delete());view.download.addActionListener(e->download());
        view.refresh.addActionListener(e->reload(false));view.more.addActionListener(e->reload(true));
        view.cancel.addActionListener(e->{cancelled.set(true);view.cancel.setEnabled(false);view.status.setText("Đang hủy truyền tệp…");});
        view.table.getSelectionModel().addListSelectionListener(e->controls());
        view.range.addActionListener(e->filter());view.date.addChangeListener(e->filter());
        view.state.addActionListener(e->filter());view.assignee.addActionListener(e->filter());
        view.resetFilters.addActionListener(event -> {
            suppress = true;
            view.state.setSelectedIndex(0);
            view.assignee.setSelectedIndex(0);
            suppress = false;
            reload(false);
        });
    }
    public void bind(WorkspaceContext context){this.context=context;}
    public void groupChanged(Long id){
        if (!Objects.equals(group,id) && view.kind == LearningPanel.Kind.TASKS) {
            suppress = true;
            view.assignee.removeAllItems();
            view.assignee.addItem(new LearningPanel.Person(null,"Tất cả thành viên"));
            suppress = false;
        }
        group=id;detail=null;epoch++;cursor=0;busy=false;cancelled.set(true);transferring=false;
        view.transfer(false);view.showRows(List.of(),false,id!=null);controls();reload(false);
        if (!online && id != null) view.showOffline();
    }
    public void connection(boolean value){
        online=value;
        if (!online) {
            epoch++;busy=false;transferring=false;cancelled.set(true);view.transfer(false);
            if (group != null) {
                view.showOffline();
                view.status.setText("Mất kết nối");
            }
        } else reload(false);
        controls();
    }
    private void filter(){if(!suppress)reload(false);}
    public void reload(boolean append){
        if(closed||context==null||group==null||!online||transferring)return;
        long requestedGroup=group,before=append?cursor:0;
        if(append&&before==0)return;
        long version=++epoch;
        Object query=query(requestedGroup,before);
        if (!append) { cursor=0; view.showRows(List.of(),false,true); }
        busy=true;view.showLoading();view.status.setText(append ? "Đang tải thêm…" : " ");controls();
        submit(()->{
            var members=context.collaboration().call(MessageType.GROUP_DETAIL,new StudyRequests.GroupId(requestedGroup),StudyResponses.GroupDetail.class);
            Object rows=switch(view.kind){
                case FILES->context.resources().call(MessageType.DOCUMENT_LIST,query,Documents.class);
                case CALENDAR->context.resources().call(MessageType.SCHEDULE_LIST,query,Schedules.class);
                case TASKS->context.resources().call(MessageType.TASK_LIST,query,Tasks.class);
            };
            return new Result(members,rows);
        },version,result->{
            detail=result.detail();fillMembers();Object rows=result.rows();
            if(rows instanceof Documents p){view.showRows(p.items(),append,true);cursor=p.nextCursor();}
            if(rows instanceof Schedules p){view.showRows(p.items(),append,true);cursor=p.nextCursor();}
            if(rows instanceof Tasks p){view.showRows(p.items(),append,true);cursor=p.nextCursor();}
            view.showCount(detail.group().archived());controls();
        }, () -> {
            view.showLoadFailure();
            view.status.setText(append ? "Không tải được trang tiếp theo. Bạn có thể chọn Xem thêm để thử lại." : "Chọn Thử lại để tải danh sách");
        });
    }
    private record Result(StudyResponses.GroupDetail detail,Object rows){}
    private Object query(long id,long before){
        if(view.kind==LearningPanel.Kind.FILES)return new GroupPage(id,before);
        if(view.kind==LearningPanel.Kind.TASKS)return new TaskQuery(id,view.state.getSelectedIndex()==0?null:TaskStatus.values()[view.state.getSelectedIndex()-1],
                ((LearningPanel.Person)view.assignee.getSelectedItem()).id(),before);
        LocalDate date=((Date)view.date.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        boolean week=view.range.getSelectedIndex()==0;if(week)date=date.with(java.time.DayOfWeek.MONDAY);
        return new ScheduleQuery(id,date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),date.plusDays(week?7:1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),before);
    }
    private void fillMembers(){
        if(view.kind!=LearningPanel.Kind.TASKS)return;
        var selected=(LearningPanel.Person)view.assignee.getSelectedItem();suppress=true;
        view.assignee.removeAllItems();view.assignee.addItem(new LearningPanel.Person(null,"Tất cả thành viên"));
        for(MemberDto member:detail.members()){var person=new LearningPanel.Person(member.userId(),member.fullName());view.assignee.addItem(person);if(selected!=null&&Objects.equals(selected.id(),person.id()))view.assignee.setSelectedItem(person);}
        suppress=false;
    }
    private void create(){
        if(!ready())return;
        if(view.kind==LearningPanel.Kind.FILES){JFileChooser chooser=new JFileChooser();if(chooser.showOpenDialog(view)==JFileChooser.APPROVE_OPTION)upload(chooser.getSelectedFile().toPath());}
        else form(null);
    }
    private void edit(){if(ready()&&view.selected()!=null)form(view.selected());}
    private void form(Object existing){
        if(group==null||detail==null)return;long id=existing instanceof Schedule s?s.id():existing instanceof Task t?t.id():0;long selectedGroup=group;
        if(view.kind==LearningPanel.Kind.CALENDAR){
            var form=new LearningForms.ScheduleForm((Schedule)existing);
            if(Dialogs.show(view,id==0?"Tạo buổi học":"Sửa buổi học",form,"Lưu buổi học",false,form::valid))
                mutate(MessageType.SCHEDULE_SAVE,form.value(selectedGroup,id),Schedule.class);
        }else{
            var form=new LearningForms.TaskForm((Task)existing,detail.members());
            if(Dialogs.show(view,id==0?"Tạo công việc":"Sửa công việc",form,"Lưu công việc",false,form::valid))
                mutate(MessageType.TASK_SAVE,form.value(selectedGroup,id),Task.class);
        }
    }
    public <T>void mutate(MessageType type,Object request,Class<T> result){
        if(!ready())return;busy=true;view.status.setText("Đang xử lý…");controls();long version=epoch;
        submit(()->context.resources().call(type,request,result),version,value->{view.status.setText("Đã lưu.");reload(false);});
    }
    private void delete(){
        Object row=view.selected();if(!ready()||row==null||group==null)return;
        long id=row instanceof Document d?d.id():row instanceof Schedule s?s.id():((Task)row).id();
        if(Dialogs.confirm(view,"Xóa mục này?","Mục đã xóa không thể khôi phục.","Xóa"))mutate(switch(view.kind){case FILES->MessageType.DOCUMENT_DELETE;case CALENDAR->MessageType.SCHEDULE_DELETE;case TASKS->MessageType.TASK_DELETE;},new ItemId(group,id),Done.class);
    }
    public void upload(Path path){
        if(!ready()||group==null)return;long id=group,version=epoch;startTransfer();
        AtomicBoolean token=cancelled;
        submit(()->context.resources().upload(id,path,token,(done,total)->progress(version,done,total)),version,result->{view.status.setText("Đã tải lên "+result.name());reload(false);});
    }
    private void download(){
        if(!ready()||!(view.selected() instanceof Document doc))return;
        JFileChooser chooser=new JFileChooser();chooser.setSelectedFile(new java.io.File(doc.name()));
        if(chooser.showSaveDialog(view)==JFileChooser.APPROVE_OPTION)download(doc,chooser.getSelectedFile().toPath());
    }
    public void download(Document doc,Path path){
        if(!ready())return;long version=epoch;startTransfer();AtomicBoolean token=cancelled;
        submit(()->context.resources().download(doc,path,token,(done,total)->progress(version,done,total)),version,result->view.status.setText("Đã tải xuống tài liệu."));
    }
    private void startTransfer(){busy=true;transferring=true;cancelled=new AtomicBoolean();view.transfer(true);controls();}
    private void progress(long version,long done,long total){SwingUtilities.invokeLater(()->{if(!closed&&epoch==version)view.progress(done,total);});}
    private <T>void submit(Callable<T> action,long version,java.util.function.Consumer<T> success){
        submit(action,version,success,()->{});
    }
    private <T>void submit(Callable<T> action,long version,java.util.function.Consumer<T> success,Runnable failed){
        worker.submit(()->{
            try{T value=action.call();SwingUtilities.invokeLater(()->{if(closed||version!=epoch)return;finish();success.accept(value);});}
            catch(Exception failure){SwingUtilities.invokeLater(()->{
                if(closed||version!=epoch)return;finish();view.status.setText(failure.getMessage()==null?"Không xử lý được yêu cầu. Hãy thử lại.":failure.getMessage());
                failed.run();
                if(failure instanceof AuthFailure auth&&auth.code()==vn.edu.studygroup.common.error.ErrorCode.NOT_MEMBER){
                    detail=null;view.showRows(List.of(),false,false);view.status.setText("Bạn không còn là thành viên của nhóm này");controls();
                }
                if(failure instanceof IOException&&!(failure instanceof AuthFailure)&&!(failure instanceof InterruptedIOException)&&!context.resources().isConnected())context.disconnected().accept(failure);
            });}
        });
    }
    private void finish(){busy=false;transferring=false;view.transfer(false);controls();}
    private boolean ready(){return !closed&&online&&context!=null&&group!=null&&!busy;}
    private void controls(){
        boolean usable=ready()&&detail!=null,write=usable&&!detail.group().archived();Object row=view.selected();
        long creator=row instanceof Document d?d.uploaderId():row instanceof Schedule s?s.creatorId():row instanceof Task t?t.creatorId():0;
        boolean delete=write&&row!=null&&(creator==context.userId()||detail.group().ownerId()==context.userId());
        view.enabled(write,usable&&row!=null&&(view.kind==LearningPanel.Kind.FILES||write),delete,usable&&cursor!=0);
        view.setRefreshEnabled(!closed&&online&&group!=null&&!busy);
    }
    @Override public void close(){closed=true;epoch++;cancelled.set(true);worker.shutdownNow();view.transfer(false);}
    public boolean isTerminated(){return worker.isTerminated();}
}
