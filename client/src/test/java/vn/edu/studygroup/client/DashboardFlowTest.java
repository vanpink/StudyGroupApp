package vn.edu.studygroup.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.client.config.ClientConfig;
import vn.edu.studygroup.client.service.AccountService;
import vn.edu.studygroup.client.ui.controller.AuthController;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.common.dto.RegisterRequest;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.service.AdminService;
import vn.edu.studygroup.server.ui.controller.ServerController;
import vn.edu.studygroup.server.ui.log.DashboardAppender;
import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/** Real server dashboard and two visible production clients; buttons invoked on EDT, not OS input. */
class DashboardFlowTest {
    @TempDir Path directory;
    @Test void dashboardDisconnectShowsBannerReconnectAndLiveCounts() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(),"This verification requires a display");
        AdminService admin=new AdminService(new ServerConfig("127.0.0.1",0,directory.resolve("gui.db"),65536,16,5000,30000,500,5000,directory.resolve("logs"),1000,1000));
        AuthController[] clients=new AuthController[2];ServerController[] dashboard=new ServerController[1];
        try{admin.start();int port=admin.snapshot().metrics().port();ClientConfig config=new ClientConfig("127.0.0.1",port,3000,5000,false);
            try(AccountService setup=new AccountService(config)){setup.connect();for(String username:new String[]{"guiuser1","guiuser2"})try(RegisterRequest request=new RegisterRequest(username,username+"@example.edu","Sinh viên "+username,"S1","Study12345".toCharArray())){setup.register(request);}}
            edt(()->{ThemeManager.install(false);dashboard[0]=new ServerController(admin,null);dashboard[0].show();for(int i=0;i<2;i++)clients[i]=new AuthController(config,directory.resolve("home"+i),true);return null;});
            await(()->clients[0].view().login.isEnabled()&&clients[1].view().login.isEnabled());
            edt(()->{for(int i=0;i<2;i++){var view=clients[i].view();view.loginFields.get("username").input.setText("guiuser"+(i+1));view.loginFields.get("password").input.setText("Study12345");view.login.doClick();}return null;});
            await(()->clients[0].main()!=null&&clients[1].main()!=null&&dashboard[0].view().snapshot()!=null&&dashboard[0].view().snapshot().metrics().connections()==2);
            AtomicBoolean sawOffline=new AtomicBoolean();edt(()->{clients[0].main().view().banner.addPropertyChangeListener("text",e->{if(String.valueOf(e.getNewValue()).contains("Mất kết nối"))sawOffline.set(true);});return null;});
            String old=admin.snapshot().connections().stream().filter(c->c.userId()!=null&&c.userId()==1L).findFirst().orElseThrow().id();
            edt(()->{var view=dashboard[0].view();view.showPage("Kết nối");int row=0;for(int i=0;i<view.snapshot().connections().size();i++)if(view.snapshot().connections().get(i).id().equals(old))row=i;view.connections.setRowSelectionInterval(row,row);
                javax.swing.Timer confirm=new javax.swing.Timer(100,e->{for(Window w:Window.getWindows())if(w instanceof JDialog dialog&&dialog.isVisible()&&dialog.getTitle().equals("Ngắt kết nối?")){((javax.swing.Timer)e.getSource()).stop();dialog.getRootPane().getDefaultButton().doClick();}});confirm.setRepeats(true);confirm.start();try{view.disconnect.doClick();}finally{confirm.stop();}return null;});
            await(sawOffline::get);long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);boolean reconnected=false;
            while(System.nanoTime()<deadline){var current=admin.snapshot();if(current.connections().stream().anyMatch(c->c.userId()!=null&&c.userId()==1L&&!c.id().equals(old))){reconnected=true;break;}Thread.sleep(50);}assertTrue(reconnected);
            await(()->dashboard[0].view().snapshot().metrics().connections()==2);
            assertTrue(DashboardAppender.EVENTS.snapshot().stream().anyMatch(e->e.text().contains("Admin disconnected session")));
            edt(()->{clients[1].shutdown();return null;});await(()->dashboard[0].view().snapshot().metrics().connections()==1);
        }finally{edt(()->{for(AuthController c:clients)if(c!=null)c.shutdown();if(dashboard[0]!=null)dashboard[0].close();return null;});if(dashboard[0]==null)admin.close();long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);while(System.nanoTime()<end&&(dashboard[0]!=null&&!dashboard[0].isTerminated()))Thread.sleep(25);assertTrue(admin.isTerminated());}
    }
    private static <T>T edt(Callable<T> task)throws Exception{FutureTask<T> job=new FutureTask<>(task);SwingUtilities.invokeAndWait(job);return job.get();}
    private static void await(java.util.function.BooleanSupplier condition)throws Exception{long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);while(System.nanoTime()<end){if(edt(condition::getAsBoolean))return;Thread.sleep(30);}fail("UI condition timed out");}
}
