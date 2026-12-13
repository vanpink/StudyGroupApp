package vn.edu.studygroup.client.ui.workspace;

import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.protocol.message.MessageType;
import vn.edu.studygroup.common.ui.component.Ui;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import java.awt.*;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.io.IOException;

/** Shows the group's saved meeting notes for the selected month. State belongs to the EDT. */
public final class StudyNotesTab implements WorkspaceTab {
    private final JPanel view = Ui.panel(new BorderLayout(AppTheme.M,AppTheme.M));
    private final JButton earlier=Ui.button("Tháng trước",null,"secondary"),
            later=Ui.button("Tháng sau",null,"secondary"), refresh=Ui.button("Tải lại","retry","secondary");
    private final JPanel head=Ui.panel(new FlowLayout(FlowLayout.LEADING,AppTheme.S,0));
    public void onOpenChat(Runnable action) {
        var chat=Ui.button("Mở Chat","chat","secondary");
        chat.addActionListener(e->action.run());
        head.add(chat);
    }
    private final JLabel month=Ui.label("",AppTheme.BODY,"text"), status=Ui.label("",AppTheme.CAPTION,"muted");
    private final DefaultListModel<Schedule> model=new DefaultListModel<>();
    private final JList<Schedule> list=new JList<>(model);
    private final JTextArea detail=new JTextArea();
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r -> {
        var t=new Thread(r,"studygroup-meeting-notes");t.setDaemon(true);return t;
    });
    private WorkspaceContext context;
    private Long group;
    private YearMonth selected=YearMonth.now();
    private boolean online=true;
    private long version;
    private Future<?> pending;

    public StudyNotesTab() {
        view.setBorder(BorderFactory.createEmptyBorder(AppTheme.M,AppTheme.M,AppTheme.M,AppTheme.M));
        head.add(earlier);head.add(month);head.add(later);head.add(refresh);
        view.add(head,BorderLayout.NORTH);
        var content=Ui.panel(new GridLayout(1,2,AppTheme.M,0));
        list.setCellRenderer(new DefaultListCellRenderer(){
            public Component getListCellRendererComponent(JList<?> l,Object v,int i,boolean sel,boolean focus) {
                super.getListCellRendererComponent(l,v,i,sel,focus);
                putClientProperty("html.disable",true);
                var row=(Schedule)v;
                setText(Instant.ofEpochMilli(row.startsAt()).atZone(ZoneId.systemDefault()).getDayOfMonth()+" · "+row.title());
                setToolTipText(getText());
                return this;
            }
        });
        detail.setLineWrap(true);detail.setWrapStyleWord(true);detail.setEditable(false);
        detail.setFont(AppTheme.font(AppTheme.BODY));
        content.add(Ui.scroll(list));content.add(Ui.scroll(detail));view.add(content);
        view.add(status,BorderLayout.SOUTH);
        list.addListSelectionListener(e->{var row=list.getSelectedValue();detail.setText(row==null?"":row.notes());detail.setCaretPosition(0);});
        earlier.addActionListener(e->{selected=selected.minusMonths(1);load();});
        later.addActionListener(e->{selected=selected.plusMonths(1);load();});
        refresh.addActionListener(e->load());
        load();
    }
    public String id(){return "notes";}
    public String title(){return "Ghi chú";}
    public String icon(){return "notes";}
    public JComponent createView(){return view;}
    public void bind(WorkspaceContext value){context=value;load();}
    public void onGroupChanged(Long id){group=id;load();}
    public void onConnectionChanged(boolean value){online=value;load();}
    public void onEvent(String type,Object event){if("NOTIFICATION_EVENT".equals(type)&&view.isShowing())load();}
    public void close(){version++;worker.shutdownNow();}

    public void display(List<Schedule> rows) {
        model.clear();
        rows.forEach(model::addElement);
        if(!model.isEmpty())list.setSelectedIndex(0);
        status.setText(rows.isEmpty()?"Chưa có ghi chú trong tháng. Thêm ghi chú khi sửa buổi học ở tab Lịch.":rows.size()+" ghi chú buổi học");
    }
    private void load() {
        long request=++version;
        if (pending!=null) pending.cancel(false);
        model.clear();detail.setText("");
        month.setText("Tháng "+selected.getMonthValue()+" / "+selected.getYear());
        if(group==null || !online || context==null) {
            status.setText(group==null?"Chọn nhóm để đọc ghi chú buổi học.":"Chờ kết nối để tải ghi chú.");
            return;
        }
        long id=group;
        long from=selected.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long to=selected.plusMonths(1).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        var service=context.resources();
        status.setText("Đang tải ghi chú…");
        pending=worker.submit(()->{
            try {
                List<Schedule> rows=new ArrayList<>();
                long cursor=0;
                do {
                    var page=service.call(MessageType.SCHEDULE_LIST,new ScheduleQuery(id,from,to,cursor),Schedules.class);
                    page.items().stream().filter(row->row.groupId()==id && !row.notes().isBlank()).forEach(rows::add);
                    if (page.nextCursor()!=0 && page.nextCursor()==cursor) throw new IOException("Trang ghi chú bị lặp.");
                    cursor=page.nextCursor();
                } while(cursor!=0 && !Thread.currentThread().isInterrupted());
                SwingUtilities.invokeLater(()->{
                    if(request!=version)return;
                    display(rows);
                });
            } catch(IOException failure) {
                SwingUtilities.invokeLater(()->{if(request==version)status.setText("Chưa tải được ghi chú. Kiểm tra kết nối rồi bấm Tải lại.");});
            }
        });
    }
}
