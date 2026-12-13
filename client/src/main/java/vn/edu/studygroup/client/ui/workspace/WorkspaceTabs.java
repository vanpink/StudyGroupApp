package vn.edu.studygroup.client.ui.workspace;

import vn.edu.studygroup.common.ui.component.Ui;
import javax.swing.*;
import java.util.*;

/** Ordered registry. ServiceLoader providers can replace a placeholder without changing the shell. */
public final class WorkspaceTabs implements AutoCloseable {
    private final Map<String,WorkspaceTab> tabs=new LinkedHashMap<>();
    public WorkspaceTabs(JComponent chat) {
        this(chat, null);
    }
    public WorkspaceTabs(JComponent chat, Runnable openChat) {
        register(new Entry("chat","Chat","chat",chat));
        placeholder("files","Tệp","files","Tài liệu học tập của nhóm sẽ ở đây.");
        placeholder("calendar","Lịch","calendar","Cùng sắp xếp những buổi học tiếp theo.");
        placeholder("tasks","Việc","tasks","Theo dõi công việc của nhóm tại một nơi.");
        placeholder("duel","Duel","duel","Chưa có chức năng Duel");
        ServiceLoader.load(WorkspaceTab.class).forEach(tab->tabs.put(tab.id(),tab));
        if (openChat!=null && tabs.get("notes") instanceof StudyNotesTab notes) {
            notes.onOpenChat(openChat);
        }
    }
    public void register(WorkspaceTab tab) {
        if(tab==null||tab.id()==null||tab.id().isBlank()||tabs.putIfAbsent(tab.id(),tab)!=null)
            throw new IllegalArgumentException("Tab phải có id riêng.");
    }
    private void placeholder(String id,String title,String icon,String detail){register(new Entry(id,title,icon,Ui.empty(detail)));}
    public List<WorkspaceTab> all(){return tabs.values().stream().sorted(Comparator.comparingInt(WorkspaceTab::navigationOrder)).toList();}
    public void groupChanged(Long id){tabs.values().forEach(tab->tab.onGroupChanged(id));}
    public void bind(WorkspaceContext context){tabs.values().forEach(tab->tab.bind(context));}
    public void connectionChanged(boolean connected){tabs.values().forEach(tab->tab.onConnectionChanged(connected));}
    public void event(String type,Object value){tabs.values().forEach(tab->tab.onEvent(type,value));}
    public void themeChanged(){tabs.values().forEach(WorkspaceTab::onThemeChanged);}
    public WorkspaceTab get(String id){return tabs.get(id);}
    @Override public void close(){tabs.values().forEach(WorkspaceTab::close);}
    private record Entry(String id,String title,String icon,JComponent view) implements WorkspaceTab {public JComponent createView(){return view;}}
}
