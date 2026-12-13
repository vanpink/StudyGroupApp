package vn.edu.studygroup.client;

import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.*;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.ui.component.*;
import vn.edu.studygroup.server.service.*;
import vn.edu.studygroup.server.repository.impl.JdbcAdminRepository;
import vn.edu.studygroup.server.session.SessionManager.ConnectionInfo;
import vn.edu.studygroup.server.ui.view.*;
import vn.edu.studygroup.server.ui.log.LogRing;
import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.List;

/** Reproducible visual matrix. Run in separate JVMs with sun.java2d.uiScale=1 or 1.5. */
public final class UiPreview {
    private static final UserDto USER=new UserDto(1,"hong_pv","hong@example.edu","Phạm Văn Hồng","S001");
    private static final long NOW=java.time.Instant.parse("2026-10-15T12:04:00Z").toEpochMilli();
    private static final GroupDto GROUP=new GroupDto(1,"Lập trình mạng – N01","Ôn tập TCP Socket","NET101","ABCD2345",1,NOW,false,4,0);
    public static void main(String[] args) throws Exception {
        if(args.length>2&&args[2].equals("polish")){PolishPreview.render(Path.of(args[0]),Double.parseDouble(args[1]),args.length>3?args[3]:"all");return;}
        if(args.length>2&&args[2].equals("phase5")){LearningPreview.render(Path.of(args[0]),Double.parseDouble(args[1]));return;}
        Path output=Path.of(args[0]);double dpi=Double.parseDouble(args[1]);Files.createDirectories(output);
        boolean frames=args.length>2 && args[2].equals("frames");
        for(boolean dark:new boolean[]{false,true})for(int[] size:new int[][]{{1000,640},{1280,720},{1600,900}}){
            SwingUtilities.invokeAndWait(()->ThemeManager.install(dark));
            if(frames) {
                for(String state:List.of("login","register")) SwingUtilities.invokeAndWait(()->{
                    AuthFrame frame=new AuthFrame();
                    try {
                        frame.view().connection(true,false);
                        frame.view().showForm(state.equals("register"));
                        capture(frame,null,size,dpi,output.resolve("auth-"+state+"-"+(dark?"dark":"light")+"-"+size[0]+"x"+size[1]+"-dpi"+dpi+".png"));
                    } finally {frame.dispose();}
                });
                var names=List.of("Tổng quan","Kết nối","Người dùng","Nhóm","Nhật ký","Cấu hình","Sao lưu");
                var ids=List.of("overview","connections","users","groups","logs","config","backup");
                SwingUtilities.invokeAndWait(()->{
                    var frame=new ServerFrame();
                    try {
                        frame.view().update(serverSnapshot(true,true),logs());
                        frame.view().configuration("port=5050");
                        for(int i=0;i<names.size();i++) {
                            frame.view().showPage(names.get(i));
                            capture(frame,null,size,dpi,output.resolve("server-"+ids.get(i)+"-"+(dark?"dark":"light")+"-"+size[0]+"x"+size[1]+"-dpi"+dpi+".png"));
                        }
                    } finally {frame.dispose();}
                });
                continue;
            }
            for(String state:List.of("populated","empty","offline","create","join","settings"))SwingUtilities.invokeAndWait(()->{
                MainFrame frame=new MainFrame(USER);try{MainPanel panel=frame.view();if(!state.equals("empty"))populate(panel);if(state.equals("offline")){panel.banner.setText("Mất kết nối · Đang tự kết nối lại…");panel.setConversationEnabled(false);}
                    JComponent dialog=switch(state){case "create"->Dialogs.content("Tạo nhóm học",new GroupDialogs.Form(null),Ui.button("Hủy",null,"secondary"),Ui.button("Tạo nhóm",null,"primary"));case "join"->Dialogs.content("Tham gia bằng mã",new GroupDialogs.Join(),Ui.button("Hủy",null,"secondary"),Ui.button("Tham gia",null,"primary"));case "settings"->Dialogs.content("Cài đặt nhóm",GroupDialogs.settings(GROUP.inviteCode(),true),Ui.button("Hủy",null,"secondary"),Ui.button("Xong",null,"primary"));default->null;};
                    capture(frame,dialog,size,dpi,output.resolve("client-"+state+"-"+(dark?"dark":"light")+"-"+size[0]+"x"+size[1]+"-dpi"+dpi+".png"));
                }finally{frame.view().shell.close();frame.dispose();}
            });
            for(String state:List.of("populated","empty","stopped","confirm"))SwingUtilities.invokeAndWait(()->{
                ServerFrame frame=new ServerFrame();try{frame.view().update(serverSnapshot(!state.equals("stopped"),!state.equals("empty")),logs());capture(frame,state.equals("confirm")?frame.view().stopConfirmation():null,size,dpi,output.resolve("server-"+state+"-"+(dark?"dark":"light")+"-"+size[0]+"x"+size[1]+"-dpi"+dpi+".png"));}finally{frame.dispose();}
            });
        }
        System.out.println("Rendered desktop previews for DPI "+dpi);
    }
    public static void populate(MainPanel p){
        p.groupModel.addElement(GROUP);p.groupModel.addElement(new GroupDto(2,"Cơ sở dữ liệu nâng cao","","DB201","EFGH2345",2,NOW,false,8,3));p.groupModel.addElement(new GroupDto(3,"Tiếng Anh IELTS","","ENG1","JKLM2345",3,NOW,false,5,0));p.groups.setSelectedIndex(0);
        p.title.setText(GROUP.name());p.memberModel.addElement(new MemberDto(1,"hong_pv","Hồng","OWNER",NOW,true));p.memberModel.addElement(new MemberDto(2,"lananh","Lan Anh","MEMBER",NOW,true));p.memberModel.addElement(new MemberDto(3,"minh_k","Minh","MEMBER",NOW,true));p.memberModel.addElement(new MemberDto(4,"ha","Hà","MEMBER",NOW,false));p.presence(java.util.Set.of(1L,2L,3L));
        p.conversationModel.addElement(new StudyResponses.Conversation(3,"minh_k","Minh",1,"",NOW,true));p.conversationModel.addElement(new StudyResponses.Conversation(4,"ha","Hà",2,"",NOW,false));
        p.messageModel.addElement(row(1,2,"Lan Anh","Mai mình ôn chương Socket nhé, ai rảnh 8h?",NOW-120000));p.messageModel.addElement(row(2,3,"Minh","Mình rảnh, cùng làm bài tập TCP nhé.",NOW-60000));p.messageModel.addElement(row(3,1,"Hồng","Ok, tối 8h mình cùng ôn phần kết nối TCP.",NOW));
        p.typing.setText("Lan Anh đang nhập…");p.setConversationEnabled(true);p.shell.latency(24);
    }
    private static MainPanel.MessageRow row(long id,long sender,String name,String text,long time){return new MainPanel.MessageRow(new ChatMessageDto(id,1L,sender,name,null,text,time,null,null,"preview-"+id),MainPanel.Delivery.SENT,null);}
    private static AdminService.Snapshot serverSnapshot(boolean running,boolean populated){
        List<ConnectionInfo> sessions=running&&populated?List.of(new ConnectionInfo("preview1",1L,"127.0.0.1",NOW-300000,System.currentTimeMillis()-2000),new ConnectionInfo("preview2",2L,"127.0.0.1",NOW-180000,System.currentTimeMillis()-4000)):List.of();
        List<JdbcAdminRepository.User> users=populated?List.of(new JdbcAdminRepository.User(1,"hong_pv","Phạm Văn Hồng",0),new JdbcAdminRepository.User(2,"lananh","Lan Anh",0)):List.of();
        return new AdminService.Snapshot(new ServerMetrics.Snapshot(running,5050,8040,sessions.size(),users.size(),populated?1:0,populated?3:0,245760,List.of(0,0,1,1,2,2,1,2)),sessions,users,List.of(),List.of());
    }
    private static List<LogRing.Entry> logs(){return List.of(new LogRing.Entry(1,NOW-120000,"INFO","Admin started"),new LogRing.Entry(2,NOW-60000,"INFO","Session preview1 connected from /127.0.0.1"),new LogRing.Entry(3,NOW,"WARN","Session preview2 expired (idle timeout)"));}
    static void capture(JFrame frame,JComponent dialog,int[] size,double dpi,Path path){
        frame.setSize(size[0],size[1]);frame.setVisible(true);frame.validate();
        // Windows can clamp a native window to the monitor at 150% DPI. Lay out the
        // production root offscreen at the requested size before rendering it.
        Insets insets=frame.getInsets();JRootPane root=frame.getRootPane();
        int width=size[0]-insets.left-insets.right,height=size[1]-insets.top-insets.bottom;
        root.setSize(width,height);WorkspaceTest.layout(root);
        if(frame instanceof ServerFrame server){server.view().fitOverview();WorkspaceTest.layout(server.getRootPane());}
        if(frame instanceof MainFrame client){client.view().reflowMessages();WorkspaceTest.layout(client.getRootPane());if(!client.view().messageModel.isEmpty())client.view().messages.ensureIndexIsVisible(client.view().messageModel.size()-1);}
        if(root.getWidth()!=width||root.getHeight()!=height)throw new IllegalStateException("Preview dimensions changed during layout");
        BufferedImage image=new BufferedImage((int)Math.ceil(width*dpi),(int)Math.ceil(height*dpi),BufferedImage.TYPE_INT_RGB);Graphics2D graphics=image.createGraphics();graphics.scale(dpi,dpi);root.printAll(graphics);
        if(dialog!=null){
            graphics.setColor(new Color(0,0,0,70));graphics.fillRect(0,0,root.getWidth(),root.getHeight());
            Dimension preferred=dialog.getPreferredSize();dialog.setSize(Math.min(root.getWidth()-48,preferred.width),Math.min(root.getHeight()-48,preferred.height));
            // Detached list renderers need a peer before offscreen layout, just like a packed dialog.
            dialog.addNotify();
            try{
                WorkspaceTest.layout(dialog);
                Graphics2D overlay=(Graphics2D)graphics.create((root.getWidth()-dialog.getWidth())/2,(root.getHeight()-dialog.getHeight())/2,dialog.getWidth(),dialog.getHeight());
                try{dialog.printAll(overlay);}finally{overlay.dispose();}
            }finally{dialog.removeNotify();}
        }
        graphics.dispose();try{ImageIO.write(image,"png",path.toFile());}catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
    }
}
