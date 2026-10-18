package vn.edu.studygroup.client.ui.controller;

import vn.edu.studygroup.client.service.*;
import vn.edu.studygroup.client.ui.view.*;
import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.protocol.message.MessageType;
import vn.edu.studygroup.common.ui.component.Dialogs;
import javax.swing.*;
import java.io.IOException;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Coalesces realtime hints, restores the durable inbox and owns its background worker. */
public final class NotificationsController implements AutoCloseable {
    private final LearningService service;
    private final AppShell shell;
    private final Consumer<Exception> disconnected;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->new Thread(r,"studygroup-inbox"));
    private final javax.swing.Timer poll;
    private final NotificationsPanel view=new NotificationsPanel();
    private long cursor,epoch;
    private boolean busy,pending,closed,online=true;
    public NotificationsController(LearningService service,AppShell shell,Consumer<Exception> disconnected){
        this.service=service;this.shell=shell;this.disconnected=disconnected;
        shell.notificationAction(()->{refresh();Dialogs.show(shell,"Thông báo",view,"Đóng",false,()->true);});
        view.more.addActionListener(e->load(true));view.read.addActionListener(e->read());
        view.list.addListSelectionListener(e->controls());
        poll=new javax.swing.Timer(30000,e->refresh());poll.start();
    }
    public void refresh(){if(busy){pending=true;return;}load(false);}
    private void load(boolean append){
        if(closed||!online||busy)return;long before=append?cursor:0,version=epoch;if(append&&before==0)return;
        busy=true;controls();
        worker.submit(()->{
            try{Notifications result=service.call(MessageType.NOTIFICATION_LIST,new NotificationQuery(before),Notifications.class);
                SwingUtilities.invokeLater(()->{if(closed||epoch!=version)return;if(!append)view.model.clear();result.items().forEach(view.model::addElement);cursor=result.nextCursor();shell.notificationCount(result.unreadCount());view.status.setText(result.unreadCount()==0?"Bạn đã đọc hết thông báo.":result.unreadCount()+" thông báo chưa đọc");finished();});
            }catch(Exception error){SwingUtilities.invokeLater(()->failure(version,error));}
        });
    }
    private void read(){
        Notification selected=view.list.getSelectedValue();if(busy||selected==null||!online)return;
        busy=true;controls();long version=epoch;
        worker.submit(()->{try{service.call(MessageType.NOTIFICATION_READ,new NotificationRead(selected.id()),Done.class);SwingUtilities.invokeLater(()->{if(closed||epoch!=version)return;busy=false;refresh();});}
            catch(Exception error){SwingUtilities.invokeLater(()->failure(version,error));}});
    }
    private void failure(long version,Exception error){
        if(closed||version!=epoch)return;busy=false;pending=false;controls();view.status.setText(error.getMessage()==null?"Không tải được thông báo.":error.getMessage());
        if(error instanceof IOException&&!(error instanceof AuthFailure))disconnected.accept(error);
    }
    private void finished(){busy=false;controls();if(pending){pending=false;refresh();}}
    private void controls(){view.more.setEnabled(!busy&&online&&cursor!=0);view.read.setEnabled(!busy&&online&&view.list.getSelectedValue()!=null);}
    public void connection(boolean value){online=value;epoch++;busy=false;pending=false;if(value)refresh();else{view.status.setText("Mất kết nối. Thông báo sẽ được đồng bộ lại.");controls();}}
    public NotificationsPanel view(){return view;}
    public boolean isTerminated(){return worker.isTerminated();}
    @Override public void close(){closed=true;epoch++;poll.stop();worker.shutdownNow();}
}
