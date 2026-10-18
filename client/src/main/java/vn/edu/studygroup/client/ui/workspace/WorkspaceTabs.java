package vn.edu.studygroup.client.ui.workspace;

import vn.edu.studygroup.common.ui.component.Ui;
import javax.swing.*;
import java.util.*;

/** Ordered registry. ServiceLoader providers can replace a placeholder without changing the shell. */
public final class WorkspaceTabs implements AutoCloseable {
    private final Map<String,WorkspaceTab> tabs=new LinkedHashMap<>();
    public WorkspaceTabs(JComponent chat) {
        register(new Entry("chat","Chat","chat",chat));
        placeholder("files","Tệp","files","Tài liệu học tập của nhóm sẽ ở đây.");
        placeholder("calendar","Lịch","calendar","Cùng sắp xếp những buổi học tiếp theo.");
        placeholder("tasks","Việc","tasks","Theo dõi công việc của nhóm tại một nơi.");
        placeholder("notes","Ghi chú","notes","Lưu lại những ý chính sau mỗi buổi học.");
        placeholder("duel","Duel","duel","Ôn tập cùng nhau qua những cuộc đua quiz.");
        placeholder("chart","Điểm yếu","chart","Hiểu phần kiến thức cần luyện tập thêm.");
        ServiceLoader.load(WorkspaceTab.class).forEach(tab->tabs.put(tab.id(),tab));
    }
    public void register(WorkspaceTab tab) {
        if(tab==null||tab.id()==null||tab.id().isBlank()||tabs.putIfAbsent(tab.id(),tab)!=null)
            throw new IllegalArgumentException("Tab phải có id riêng.");
    }
    private void placeholder(String id,String title,String icon,String detail){register(new Entry(id,title,icon,Ui.empty(icon,"Tính năng sắp có",detail)));}
    public List<WorkspaceTab> all(){return List.copyOf(tabs.values());}
    public void groupChanged(Long id){tabs.values().forEach(tab->tab.onGroupChanged(id));}
    public void bind(WorkspaceContext context){tabs.values().forEach(tab->tab.bind(context));}
    public void connectionChanged(boolean connected){tabs.values().forEach(tab->tab.onConnectionChanged(connected));}
    public WorkspaceTab get(String id){return tabs.get(id);}
    @Override public void close(){tabs.values().forEach(WorkspaceTab::close);}
    private record Entry(String id,String title,String icon,JComponent view) implements WorkspaceTab {public JComponent createView(){return view;}}
}
