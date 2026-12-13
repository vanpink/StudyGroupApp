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
        int[][] sizes=new int[][]{{1000,640},{1280,720},{1600,900}};
        for(boolean dark:new boolean[]{false,true})for(int[] size:sizes)for(String state:states){
            SwingUtilities.invokeAndWait(()->{
                ThemeManager.install(dark);MainFrame frame=new MainFrame(USER);
                try{
                    MainPanel p=frame.view();
                    if (state.equals("choose-chat")) {
                        p.groupModel.addElement(new GroupDto(1,"Lập trình mạng – N01","","NET101","ABCD2345",1,NOW,false,4,0));
                    } else if (!state.equals("empty")) {
                        UiPreview.populate(p);p.shell.groupChanged(1L);
                    }
                    if(state.equals("offline")){p.banner.setText("Mất kết nối · Đang tự kết nối lại…");p.setConversationEnabled(false);p.shell.connectionChanged(false);p.shell.groupControls(true,false);p.typing.setText(" ");}
                    String tab=state.replace("-empty","");
                    if (state.equals("public-bank") || state.startsWith("practice") || state.startsWith("round-")) tab = "duel";
                    if(p.shell.workspaceTabs().get(tab) instanceof LearningTab learning){
                        var panel=learning.view();List<?> data=state.endsWith("-empty")?List.of():switch(tab){
                            case "files"->List.of(new Document(1,1,"Bài giảng TCP Socket.pdf",2,"Lan Anh",245760,"a".repeat(64),NOW));
                            case "calendar"->List.of(new Schedule(1,1,1,"Ôn tập lập trình mạng",NOW,NOW+5400000,"Phòng A.302","Chuẩn bị bài tập",NOW));
                            default->List.of(new Task(1,1,1,"Hoàn thành bài thực hành","",2L,"Lan Anh",NOW,TaskStatus.IN_PROGRESS,NOW,1));
                        };
                        panel.date.setValue(new java.util.Date(NOW));
                        panel.showRows(data,false,true);
                        panel.enabled(true,false,false,false);
                        panel.showCount(false);
                        p.shell.selectTab(tab);
                    }else if(tab.equals("duel")){
                        var duel=(vn.edu.studygroup.client.ui.view.DuelPanel)p.shell.workspaceTabs().get("duel").createView();
                        var quiz=new vn.edu.studygroup.common.dto.DuelData.QuizSummary(1,1L,2,"Lan Anh","GROUP_BANK","Toán 12","Đề ôn tập chương hàm số", "<html><div>Mười một câu hỏi mẫu để xem bố cục thẻ đề và phần mô tả dài trong khung chi tiết.</div></html>",11,NOW);
                        duel.showQuizzes(List.of(quiz,new vn.edu.studygroup.common.dto.DuelData.QuizSummary(2,null,2,"Minh","PUBLIC_BANK","Sinh học 12","Ôn tập di truyền học","Đề mẫu trong kho chung.",15,NOW-86400000)),false);
                        boolean shared = !state.equals("duel");
                        duel.quizzes.setSelectedIndex(shared ? 1 : 0);
                        duel.showQuiz(duel.selectedQuiz());
                        duel.bankStatus.setText("Đã tải 2 bộ đề.");
                        p.shell.selectTab(tab);
                        if (state.startsWith("round-")) {
                            var room=new DuelData.DuelRoom(1,"ABC234",1,1,"Số học","RUNNING",1,30,11,NOW,NOW,
                                    List.of(new DuelData.DuelParticipant(1,"Lan",0,0,0,null)));
                            boolean multi=state.equals("round-multiple");
                            var q=new DuelData.QuizQuestion(4,0,multi?"Chọn các số chẵn.":"Số nào sau đây là số lẻ?",
                                    java.util.Map.of("A","2","B","3","C","4","D","6"));
                            duel.showGame(new DuelData.DuelState(room,0,q,NOW+30000,NOW,false),1,multi);
                            duel.showCard("game");
                        }
                        if (state.startsWith("practice")) {
                            var question = new DuelData.QuizQuestion(1, 2, "Chọn các số chia hết cho 3.",
                                    java.util.Map.of("A","12","B","25","C","36","D","44"));
                            var sample = new DuelData.QuizSummary(3,null,2,"Minh","PUBLIC_BANK","Toán 12",
                                    "Ôn tập số học","Bài tập tự luyện",15,NOW);
                            boolean multi=!state.equals("practice-single");
                            if(!multi)question=new DuelData.QuizQuestion(1,2,"Số nào sau đây chia hết cho 5?",question.options());
                            duel.practicePanel.question(sample,question,multi?List.of("A","C"):List.of("B"),3,multi);
                            if (state.equals("practice-result")) duel.practicePanel.result(new DuelData.PracticeResult(3,12,15));
                            if(state.equals("practice-review")) {
                                duel.review.display(new DuelData.QuizDetail(sample,List.of(question)),
                                    new DuelData.AnswerReview(3,List.of(new DuelData.Mark(1,java.util.Set.of("A"),java.util.Set.of("A","C")))));
                                duel.showCard("review");
                            } else duel.showCard("practice");
                        }
                    }else if(tab.equals("notes")){
                        var notes=(vn.edu.studygroup.client.ui.workspace.StudyNotesTab)p.shell.workspaceTabs().get("notes");
                        notes.display(List.of(new Schedule(1,1,1,"Chữa bài xác suất",NOW,NOW+5400000,"Phòng 201",
                                "Gieo hai xúc xắc cân đối. Có bao nhiêu cặp kết quả?\n\nCó 36 cặp có thứ tự. Mỗi kết quả của xúc xắc thứ nhất đi cùng sáu kết quả của xúc xắc thứ hai.",NOW)));
                        p.shell.selectTab(tab);
                    }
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
