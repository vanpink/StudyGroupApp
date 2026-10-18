package vn.edu.studygroup.server.ui.controller;

import com.formdev.flatlaf.*;
import vn.edu.studygroup.common.ui.component.Dialogs;
import vn.edu.studygroup.server.service.AdminService;
import vn.edu.studygroup.server.ui.log.DashboardAppender;
import vn.edu.studygroup.server.ui.view.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;
import java.util.concurrent.*;

/** One background scheduler owns admin/DB work; immutable snapshots cross onto the EDT. */
public final class ServerController implements AutoCloseable {
    private final AdminService admin;
    private final ServerFrame frame;
    private final ServerPanel view;
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(r->new Thread(r,"studygroup-admin"));
    private volatile boolean closed;
    public ServerController(AdminService admin,Path configFile){
        if(!SwingUtilities.isEventDispatchThread())throw new IllegalStateException("Create controller on EDT");
        this.admin=admin;frame=new ServerFrame();view=frame.view();
        view.startStop.addActionListener(e->{var snapshot=view.snapshot();if(snapshot!=null&&snapshot.metrics().running()){
            long count=snapshot.connections().stream().map(c->c.userId()).filter(java.util.Objects::nonNull).distinct().count();
            if(Dialogs.confirm(view,"Dừng server?",count+" người đang online sẽ mất kết nối. Dữ liệu đã lưu được giữ lại.","Dừng server"))run(admin::stop,"Đã dừng server.");
        }else run(admin::start,"Server đã chạy.");});
        view.backup.addActionListener(e->run(()->admin.backup(),"Đã tạo bản sao lưu nhất quán của SQLite."));
        view.disconnect.addActionListener(e->{var selected=view.selectedConnection();if(selected==null){view.feedback.setText("Chọn một kết nối trong bảng.");return;}if(Dialogs.confirm(view,"Ngắt kết nối?","Client này sẽ mất kết nối và có thể tự kết nối lại.","Ngắt kết nối"))run(()->admin.disconnect(selected.id()),"Đã ngắt kết nối.");});
        view.lock.addActionListener(e->{var selected=view.selectedUser();if(selected==null){view.feedback.setText("Chọn một người dùng trong bảng.");return;}boolean locked=selected.lockedUntil()>System.currentTimeMillis();
            if(Dialogs.confirm(view,locked?"Mở khóa tài khoản?":"Khóa tài khoản?",locked?"Tài khoản có thể đăng nhập trở lại.":"Thu hồi phiên và ngắt mọi kết nối của tài khoản đến khi được mở khóa.",locked?"Mở khóa":"Khóa tài khoản"))run(()->admin.lock(selected.id(),!locked),"Đã cập nhật tài khoản.");});
        view.openFolder.addActionListener(e->run(()->{Path folder=configFile==null?Path.of("").toAbsolutePath():configFile.toAbsolutePath().getParent();if(!Desktop.isDesktopSupported())throw new UnsupportedOperationException();Desktop.getDesktop().open(folder.toFile());},"Đã mở thư mục cấu hình."));
        view.theme.addActionListener(e->{if(FlatLaf.isLafDark())FlatLightLaf.setup();else FlatDarkLaf.setup();FlatLaf.updateUI();view.refreshTheme();boolean dark=FlatLaf.isLafDark();worker.execute(()->{try{vn.edu.studygroup.common.ui.theme.ThemePreference.save("server",dark);}catch(java.io.IOException failure){SwingUtilities.invokeLater(()->{if(!closed)view.feedback.setText("Không lưu được lựa chọn giao diện.");});}});});
        worker.execute(()->{StringBuilder values=new StringBuilder();for(var field:admin.config().getClass().getRecordComponents())try{values.append(field.getName()).append(" = ").append(field.getAccessor().invoke(admin.config())).append('\n');}catch(ReflectiveOperationException failure){values.append("Không đọc được trường cấu hình.\n");}SwingUtilities.invokeLater(()->{if(!closed)view.configuration(values.toString());});});
        worker.execute(()->{try{boolean dark=vn.edu.studygroup.common.ui.theme.ThemePreference.load("server",FlatLaf.isLafDark());SwingUtilities.invokeLater(()->{if(!closed&&dark!=FlatLaf.isLafDark()){if(dark)FlatDarkLaf.setup();else FlatLightLaf.setup();FlatLaf.updateUI();view.refreshTheme();}});}catch(java.io.IOException failure){SwingUtilities.invokeLater(()->{if(!closed)view.feedback.setText("Không đọc được lựa chọn giao diện đã lưu.");});}});
        worker.scheduleWithFixedDelay(this::sample,0,1,TimeUnit.SECONDS);
        frame.addWindowListener(new WindowAdapter(){@Override public void windowClosing(WindowEvent e){if(Dialogs.confirm(view,"Đóng bảng điều khiển?","Server cũng sẽ dừng và các client mất kết nối.","Dừng và đóng"))close();}});
    }
    public ServerPanel view(){return view;}
    public void show(){frame.setVisible(true);}
    private void sample(){if(closed)return;try{var snapshot=admin.snapshot();var resources=admin.resourceTotals();var logs=DashboardAppender.EVENTS.snapshot();SwingUtilities.invokeLater(()->{if(!closed){view.update(snapshot,logs);view.resourceTotals(resources);}});}catch(Exception failure){SwingUtilities.invokeLater(()->{if(!closed)view.feedback.setText("Không đọc được số liệu. Sẽ tự thử lại sau 1 giây.");});}}
    @FunctionalInterface private interface Task {void run() throws Exception;}
    private void run(Task task,String success){if(closed)return;view.busy(true);worker.execute(()->{String result=success;try{task.run();}catch(Exception failure){org.slf4j.LoggerFactory.getLogger(AdminService.class).warn("Admin action failed ({})",failure.getClass().getSimpleName());result="Thao tác chưa thành công. Kiểm tra cấu hình, quyền truy cập rồi thử lại.";}String notice=result;sample();SwingUtilities.invokeLater(()->{if(!closed){view.busy(false);view.feedback.setText(notice);}});});}
    public boolean isTerminated(){return worker.isTerminated()&&admin.isTerminated();}
    @Override public void close(){if(closed)return;closed=true;frame.dispose();worker.execute(admin::close);worker.shutdown();}
}
