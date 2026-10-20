package vn.edu.studygroup.client;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.client.config.ClientConfig;
import vn.edu.studygroup.client.service.*;
import vn.edu.studygroup.client.ui.controller.*;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.*;
import vn.edu.studygroup.client.ui.workspace.*;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.protocol.message.MessageType;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.network.ChatServer;
import javax.swing.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

/** Production services/controllers with real TCP, also runnable with no display. */
class LearningClientTest {
    @TempDir Path directory;
    private ChatServer server;
    private ClientConfig config;
    private final List<AuthController> windows=new ArrayList<>();
    @BeforeEach void setup() throws Exception {
        server=new ChatServer();server.start(new ServerConfig("127.0.0.1",0,directory.resolve("server.db"),65536,32,5000,30000,500,5000,directory.resolve("logs"),1000,1000));
        config=new ClientConfig("127.0.0.1",server.getPort(),3000,8000,false);
        try(AccountService accounts=new AccountService(config)){accounts.connect();for(String name:List.of("learninga","learningb"))accounts.register(new RegisterRequest(name,name+"@example.edu","Sinh viên "+name,"S1","Study12345".toCharArray()));}
        edt(()->{ThemeManager.install(false);return null;});
    }
    @AfterEach void stop() throws Exception {
        edt(()->{windows.forEach(AuthController::shutdown);return null;});server.close();assertTrue(server.isTerminated());
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(System.nanoTime()<end&&Thread.getAllStackTraces().keySet().stream().anyMatch(t->t.isAlive()&&(t.getName().equals("studygroup-resources")||t.getName().equals("studygroup-inbox"))))Thread.sleep(25);
        assertFalse(Thread.getAllStackTraces().keySet().stream().anyMatch(t->t.isAlive()&&(t.getName().equals("studygroup-resources")||t.getName().equals("studygroup-inbox"))),"Resource workers must close");
    }
    private AccountService account(String user) throws Exception {AccountService a=new AccountService(config);a.connect();a.login(new LoginRequest(user,"Study12345".toCharArray()));return a;}
    @Test void streamingServiceProgressCancelHashAndNoOverwrite() throws Exception {
        try(AccountService a=account("learninga")){
            var groups=new CollaborationService(a);GroupDto group=groups.call(MessageType.GROUP_CREATE,new StudyRequests.GroupCreate("Nhóm tài liệu","",""),GroupDto.class);
            var resources=groups.resources();byte[] bytes=new byte[45000];new Random(9).nextBytes(bytes);Path input=directory.resolve("input.txt");Files.write(input,bytes);
            AtomicBoolean cancel=new AtomicBoolean();long[] progress={0};
            assertThrows(InterruptedIOException.class,()->resources.upload(group.id(),input,cancel,(done,total)->{if(done>0)cancel.set(true);}));
            assertTrue(resources.call(MessageType.DOCUMENT_LIST,new GroupPage(group.id(),0),Documents.class).items().isEmpty());
            Document doc=resources.upload(group.id(),input,new AtomicBoolean(),(done,total)->progress[0]=done);assertEquals(bytes.length,progress[0]);
            Path target=directory.resolve("copy.txt");resources.download(doc,target,new AtomicBoolean(),(done,total)->progress[0]=done);
            assertArrayEquals(bytes,Files.readAllBytes(target));
            AtomicBoolean stop=new AtomicBoolean();Path cancelledTarget=directory.resolve("cancelled.txt");
            assertThrows(InterruptedIOException.class,()->resources.download(doc,cancelledTarget,stop,(done,total)->stop.set(true)));
            assertFalse(Files.exists(cancelledTarget));
            assertThrows(IOException.class,()->resources.download(doc,target,new AtomicBoolean(),(done,total)->{}));
            assertArrayEquals(bytes,Files.readAllBytes(target));
            edt(()->{assertThrows(IllegalStateException.class,()->resources.call(MessageType.DOCUMENT_LIST,new GroupPage(group.id(),0),Documents.class));return null;});
        }
    }
    @Test void registeredTabsTransferAndAssignmentsUpdateInboxAcrossResume() throws Exception {
        AuthController first=login("learninga",false),second=login("learningb",true);
        MainController a=edt(first::main),b=edt(second::main);
        GroupDto group=edt(()->a.createGroup(new MainPanel.GroupForm("Nhóm GĐ5","",""))).get(10,TimeUnit.SECONDS);
        edt(()->b.joinGroup(group.inviteCode())).get(10,TimeUnit.SECONDS);
        LearningTab filesA=edt(()->tab(a,"files")),filesB=edt(()->tab(b,"files")),tasksA=edt(()->tab(a,"tasks"));
        await(()->filesA.view().create.isEnabled()&&filesB.view().create.isEnabled()&&tasksA.view().create.isEnabled());
        Path input=directory.resolve("lesson.txt");byte[] data="Tài liệu nhóm qua TCP".getBytes(java.nio.charset.StandardCharsets.UTF_8);Files.write(input,data);
        edt(()->{filesA.controller().upload(input);return null;});await(()->filesA.view().items().size()==1);
        edt(()->{filesB.view().refresh.doClick();return null;});await(()->filesB.view().items().size()==1);
        Document doc=edt(()->(Document)filesB.view().items().get(0));Path copy=directory.resolve("lesson-copy.txt");
        edt(()->{filesB.controller().download(doc,copy);return null;});await(()->filesB.view().status.getText().contains("Đã tải xuống tài liệu"));assertArrayEquals(data,Files.readAllBytes(copy));
        long bId=doc.uploaderId()+1; // Accounts are inserted in fixture order.
        long due=System.currentTimeMillis()+2*86400000L;
        edt(()->{tasksA.controller().mutate(MessageType.TASK_SAVE,new TaskSave(group.id(),0,"Bài tập TCP","",bId,due,TaskStatus.TODO),Task.class);return null;});
        await(()->b.notifications().view().model.size()==2);
        assertTrue(edt(()->Collections.list(b.notifications().view().model.elements()).stream().anyMatch(n->n.kind().equals("TASK_ASSIGNED"))));
        edt(()->{second.shutdown();return null;});
        LearningTab calendar=edt(()->tab(a,"calendar"));await(()->calendar.view().create.isEnabled());
        edt(()->{calendar.controller().mutate(MessageType.SCHEDULE_SAVE,new ScheduleSave(group.id(),0,"Ôn tập",due,due+3600000,"Phòng 302",""),Schedule.class);return null;});
        await(()->calendar.view().create.isEnabled());
        AuthController resumed=edt(()->{AuthController c=new AuthController(config,directory.resolve("learningb"),false);windows.add(c);return c;});
        await(()->resumed.main()!=null&&resumed.main().notifications().view().model.size()==3);
        edt(()->{var inbox=resumed.main().notifications().view();inbox.list.setSelectedIndex(0);inbox.read.doClick();return null;});
        await(()->resumed.main().notifications().view().model.get(0).readAt()!=null);
        // A switch to a direct conversation clears and disables every resource tab.
        edt(()->{a.selectDirect(bId,"Bạn B");return null;});assertFalse(edt(()->filesA.view().create.isEnabled()));
    }
    @Test void validatesServerRowsAndFormsWithoutChangingAuthViews() throws Exception {
        assertThrows(IllegalArgumentException.class,()->LearningService.validate(new Documents(null,0)));
        assertThrows(IllegalArgumentException.class,()->LearningService.validate(new FileChunk(0,"not base64",true,1,"0".repeat(64))));
        assertThrows(IllegalArgumentException.class,()->LearningService.validate(new Task(1,1,1,"Task","",2L,null,1,TaskStatus.TODO,1,1)));
        edt(()->{
            long now=System.currentTimeMillis();
            assertFalse(new LearningForms.ScheduleForm(new Schedule(1,1,1,"Study",now,now-1,"","",now)).valid());
            assertTrue(new LearningForms.ScheduleForm(new Schedule(1,1,1,"Study",now,now+3600000,"","",now)).valid());
            assertFalse(new LearningForms.TaskForm(null,List.of()).valid());
            var overnight=new Schedule(1,1,1,"<html><b>Tiêu đề thuần văn bản",now,now+86400000L,"","",now);
            assertTrue(LearningPanel.scheduleTime(overnight).endsWith(LearningPanel.format(overnight.endsAt())));
            var panel=new LearningPanel(LearningPanel.Kind.CALENDAR);panel.showRows(List.of(overnight),false,true);
            var label=(JLabel)panel.table.prepareRenderer(panel.table.getCellRenderer(0,0),0,0);
            assertNull(label.getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey));
            assertFalse(javax.swing.plaf.basic.BasicHTML.isHTMLString(label.getToolTipText()));
            var inbox=new NotificationsPanel();var notification=new Notification(1,1,"SCHEDULE_NEW",overnight.title(),1,now,null);
            var row=(JPanel)inbox.list.getCellRenderer().getListCellRendererComponent(inbox.list,notification,0,false,false);
            assertNull(((JLabel)row.getComponent(0)).getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey));
            WorkspaceTabs tabs=new WorkspaceTabs(new JPanel());
            try{assertInstanceOf(DocumentsTab.class,tabs.get("files"));assertInstanceOf(SchedulesTab.class,tabs.get("calendar"));assertInstanceOf(TasksTab.class,tabs.get("tasks"));assertFalse(tabs.get("notes") instanceof LearningTab);assertEquals(6,tabs.all().size());}finally{tabs.close();}
            return null;
        });
    }
    private LearningTab tab(MainController main,String id){return (LearningTab)main.view().shell.workspaceTabs().get(id);}
    private AuthController login(String name,boolean remember) throws Exception {
        AuthController client=edt(()->{var c=new AuthController(config,directory.resolve(name),false);windows.add(c);return c;});
        await(()->client.view().login.isEnabled());
        edt(()->{var v=client.view();v.loginFields.get("username").input.setText(name);v.loginFields.get("password").input.setText("Study12345");v.remember.setSelected(remember);v.login.doClick();return null;});
        await(()->client.main()!=null);return client;
    }
    private static <T>T edt(Callable<T> task)throws Exception{FutureTask<T> f=new FutureTask<>(task);SwingUtilities.invokeAndWait(f);return f.get();}
    private static void await(java.util.function.BooleanSupplier condition)throws Exception{long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);while(System.nanoTime()<end){if(edt(condition::getAsBoolean))return;Thread.sleep(30);}fail("UI condition timed out");}
}
