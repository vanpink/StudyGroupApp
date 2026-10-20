package vn.edu.studygroup.client;

import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.*;
import vn.edu.studygroup.client.ui.workspace.LearningTab;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.ui.component.*;
import javax.swing.*;
import java.nio.file.*;
import java.util.List;

/** UI-polish evidence using production components and fixed, non-sensitive fixtures. */
final class PolishPreview {
    static final UserDto USER=new UserDto(1,"hong_pv","hong@example.edu","Phạm Văn Hồng","S001");
    static final long NOW=1792303200000L;
    static void render(Path output,double dpi,String selection)throws Exception{
        Files.createDirectories(output);
        List<String> states=selection.equals("all")?List.of("empty","populated","offline","create","join","settings","files","files-empty","calendar","calendar-empty","tasks","tasks-empty","notes","duel","notifications","schedule-form","task-form"):List.of(selection.split(","));
        int[][] sizes=dpi==1?new int[][]{{1000,640},{1280,720}}:new int[][]{{1280,720}};
        for(boolean dark:new boolean[]{false,true})for(int[] size:sizes)for(String state:states){
            SwingUtilities.invokeAndWait(()->{
                ThemeManager.install(dark);MainFrame frame=new MainFrame(USER);
                try{
                    MainPanel p=frame.view();if(!state.equals("empty")){UiPreview.populate(p);p.shell.groupChanged(1L);}
                    if(state.equals("offline")){p.banner.setText("Mất kết nối · Đang tự kết nối lại…");p.setConversationEnabled(false);p.shell.connectionChanged(false);p.shell.groupControls(true,false);p.typing.setText(" ");}
                    String tab=state.replace("-empty","");
                    if(p.shell.workspaceTabs().get(tab) instanceof LearningTab learning){
                        var panel=learning.view();List<?> data=state.endsWith("-empty")?List.of():switch(tab){
                            case "files"->List.of(new Document(1,1,"Bài giảng TCP Socket.pdf",2,"Lan Anh",245760,"a".repeat(64),NOW));
                            case "calendar"->List.of(new Schedule(1,1,1,"Ôn tập lập trình mạng",NOW,NOW+5400000,"Phòng A.302","Chuẩn bị bài tập",NOW));
                            default->List.of(new Task(1,1,1,"Hoàn thành bài thực hành","",2L,"Lan Anh",NOW,TaskStatus.IN_PROGRESS,NOW,1));
                        };panel.date.setValue(new java.util.Date(NOW));panel.showRows(data,false,true);panel.enabled(true,!data.isEmpty(),!data.isEmpty(),false);panel.status.setText(data.size()+" mục");p.shell.selectTab(tab);
                    }else if(tab.equals("notes")||tab.equals("duel"))p.shell.selectTab(tab);
                    JComponent body=switch(state){
                        case "create"->new GroupDialogs.Form(null);
                        case "join"->new GroupDialogs.Join();
                        case "settings"->GroupDialogs.settings("ABCD2345",true);
                        case "schedule-form"->new LearningForms.ScheduleForm(new Schedule(1,1,1,"Ôn tập TCP",NOW,NOW+3600000,"Phòng A.302","",NOW));
                        case "task-form"->new LearningForms.TaskForm(new Task(1,1,1,"Hoàn thành bài tập","",2L,"Lan Anh",NOW,TaskStatus.TODO,NOW,1),List.of(new MemberDto(2,"lananh","Lan Anh","MEMBER",NOW,true)));
                        case "notifications"->inbox();
                        default->null;
                    };
                    String title=switch(state){case "create"->"Tạo nhóm";case "join"->"Tham gia bằng mã";case "settings"->"Cài đặt nhóm";case "schedule-form"->"Sửa buổi học";case "task-form"->"Sửa công việc";default->"Thông báo";};
                    String action=switch(state){case "create"->"Tạo nhóm";case "join"->"Tham gia";case "schedule-form"->"Lưu buổi học";case "task-form"->"Lưu công việc";case "notifications"->"Đóng";default->"Xong";};
                    JComponent dialog=body==null?null:Dialogs.content(title,body,Ui.button("Hủy",null,"secondary"),Ui.button(action,null,"primary"));
                    UiPreview.capture(frame,dialog,size,dpi,output.resolve(state+"-"+(dark?"dark":"light")+"-"+size[0]+"x"+size[1]+"-dpi"+dpi+".png"));
                }finally{frame.view().shell.close();frame.dispose();}
            });
        }
        System.out.println("Rendered "+states.size()*sizes.length*2+" UI polish images at scale "+dpi);
    }
    private static NotificationsPanel inbox(){NotificationsPanel p=new NotificationsPanel();p.status.setText("1 thông báo chưa đọc");p.model.addElement(new Notification(1,1,"TASK_ASSIGNED","Bạn được giao bài thực hành TCP",1,NOW,null));p.list.setSelectedIndex(0);p.more.setEnabled(false);return p;}
}
