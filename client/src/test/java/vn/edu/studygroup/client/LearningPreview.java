package vn.edu.studygroup.client;

import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.*;
import vn.edu.studygroup.client.ui.workspace.LearningTab;
import vn.edu.studygroup.common.dto.UserDto;
import vn.edu.studygroup.common.dto.LearningData.*;
import javax.swing.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/** Phase-5 mode of UiPreview: actual ServiceLoader views with deterministic sample data. */
final class LearningPreview {
    static void render(Path output,double dpi)throws Exception{
        Files.createDirectories(output);
        long day=LocalDate.of(2026,10,18).atTime(9,0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        for(boolean dark:new boolean[]{false,true})for(String tab:List.of("files","calendar","tasks"))for(boolean empty:new boolean[]{false,true}){
            SwingUtilities.invokeAndWait(()->{
                ThemeManager.install(dark);MainFrame frame=new MainFrame(new UserDto(1,"hong_pv","hong@example.edu","Phạm Văn Hồng","S001"));
                try{
                    UiPreview.populate(frame.view());frame.view().shell.groupChanged(1L);
                    LearningPanel panel=((LearningTab)frame.view().shell.workspaceTabs().get(tab)).view();
                    java.util.List<?> rows=empty?List.of():switch(tab){
                        case "files"->List.of(new Document(3,1,"Bài giảng TCP Socket.pdf",2,"Lan Anh",245760,"a".repeat(64),day),new Document(2,1,"Bài tập tuần 5.docx",1,"Hồng",32768,"b".repeat(64),day-86400000),new Document(1,1,"Sơ đồ kết nối.png",3,"Minh",1048576,"c".repeat(64),day-86400000));
                        case "calendar"->List.of(new Schedule(2,1,1,"Ôn tập TCP Socket",day,day+5400000,"Phòng A.302","Chuẩn bị bài tập",day),new Schedule(3,1,2,"Thảo luận bài thực hành",day+18000000,day+21600000,"meet.example.edu/study","",day));
                        default->List.of(new Task(3,1,1,"Hoàn thành phần truyền tệp","",2L,"Lan Anh",day+86400000,TaskStatus.IN_PROGRESS,day,1),new Task(2,1,2,"Đọc lại chương Socket","",3L,"Minh",day-86400000,TaskStatus.TODO,day,1),new Task(1,1,1,"Chuẩn bị câu hỏi ôn tập","",1L,"Hồng",day,TaskStatus.DONE,day,1));
                    };
                    panel.date.setValue(new Date(day));panel.showRows(rows,false,true);panel.enabled(true,false,false,false);panel.refresh.setEnabled(true);panel.status.setText(rows.size()+" mục");
                    if(tab.equals("tasks"))panel.assignee.addItem(new LearningPanel.Person(2L,"Lan Anh"));
                    frame.view().shell.notificationCount(3);frame.view().shell.selectTab(tab);
                    UiPreview.capture(frame,null,new int[]{1280,720},dpi,output.resolve(tab+"-"+(empty?"empty":"populated")+"-"+(dark?"dark":"light")+"-1280x720-dpi"+dpi+".png"));
                }finally{frame.view().shell.close();frame.dispose();}
            });
        }
        System.out.println("Rendered 12 phase-5 images at DPI "+dpi);
    }
}
