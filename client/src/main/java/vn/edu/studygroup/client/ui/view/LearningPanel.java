package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.ui.component.Ui;
import vn.edu.studygroup.common.ui.theme.*;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/** Shared presentation for the three resource tabs; contains no network or filesystem operations. */
public final class LearningPanel extends JPanel {
    public enum Kind { FILES, CALENDAR, TASKS }
    public final Kind kind;
    public final JButton create, edit=Ui.button("Sửa",null,"secondary"), delete=Ui.button("Xóa",null,"danger");
    public final JButton download=Ui.button("Tải xuống","down","secondary"),refresh=Ui.iconButton("retry","Làm mới");
    public final JButton more=Ui.button("Xem thêm",null,"secondary"),cancel=Ui.button("Hủy truyền",null,"secondary");
    public final JLabel status=Ui.label("Chọn một nhóm học để bắt đầu.",AppTheme.CAPTION,"muted");
    public final JProgressBar progress=new JProgressBar(0,100);
    public final JComboBox<String> range=new JComboBox<>(new String[]{"Tuần","Ngày"});
    public final JSpinner date=new JSpinner(new SpinnerDateModel());
    public final JComboBox<String> state=new JComboBox<>(new String[]{"Tất cả trạng thái","Cần làm","Đang làm","Xong"});
    public final JComboBox<Person> assignee=new JComboBox<>();
    public final JTable table;
    private final DefaultTableModel model;
    private final JPanel cards=Ui.panel(new CardLayout()),transfer=Ui.panel(new BorderLayout(AppTheme.S,0));
    private final List<Object> items=new ArrayList<>();
    public record Person(Long id,String name){@Override public String toString(){return name;}}
    public LearningPanel(Kind kind){
        super(new BorderLayout(0,AppTheme.L));this.kind=kind;setBorder(BorderFactory.createEmptyBorder(AppTheme.L,AppTheme.L,AppTheme.L,AppTheme.L));putClientProperty("app.background","background");setBackground(AppTheme.color("background"));
        String title=switch(kind){case FILES->"Tài liệu nhóm";case CALENDAR->"Lịch học";case TASKS->"Công việc & deadline";};
        String detail=switch(kind){case FILES->"Chia sẻ tài liệu, cùng nhau học tốt hơn.";case CALENDAR->"Dành thời gian cho những buổi học cùng nhau.";case TASKS->"Mỗi người một phần, cả nhóm cùng tiến bộ.";};
        create=Ui.button(switch(kind){case FILES->"Tải lên";case CALENDAR->"Tạo buổi học";case TASKS->"Tạo công việc";},"plus","primary");
        JPanel heading=Ui.panel(new BorderLayout(AppTheme.S,0)),labels=Ui.panel(new GridLayout(0,1,0,AppTheme.S));labels.add(Ui.label(title,AppTheme.TITLE,"text"));labels.add(Ui.label(detail,AppTheme.CAPTION,"muted"));heading.add(labels);
        JPanel actions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,AppTheme.S,0));actions.add(refresh);actions.add(create);heading.add(actions,BorderLayout.EAST);
        JPanel filters=Ui.panel(new FlowLayout(FlowLayout.LEFT,AppTheme.S,0));date.setEditor(new JSpinner.DateEditor(date,"dd/MM/yyyy"));date.setPreferredSize(new Dimension(AppTheme.FIELD_WIDTH,AppTheme.CONTROL_HEIGHT));
        if(kind==Kind.CALENDAR){filters.add(range);filters.add(date);filters.add(Ui.label("Theo ngày bắt đầu",AppTheme.CAPTION,"muted"));}
        if(kind==Kind.TASKS){filters.add(state);assignee.addItem(new Person(null,"Tất cả thành viên"));filters.add(assignee);}
        JPanel north=Ui.panel(new BorderLayout(0,AppTheme.M));north.add(heading,BorderLayout.NORTH);north.add(filters);add(north,BorderLayout.NORTH);
        String[] columns=switch(kind){case FILES->new String[]{"Tên tài liệu","Người tải","Kích thước","Ngày tải"};case CALENDAR->new String[]{"Buổi học","Bắt đầu – kết thúc","Địa điểm / link"};case TASKS->new String[]{"Công việc","Người phụ trách","Hạn nộp","Trạng thái"};};
        model=new DefaultTableModel(columns,0){@Override public boolean isCellEditable(int r,int c){return false;}};
        table=new JTable(model);table.setRowHeight(AppTheme.RESOURCE_ROW);table.setShowGrid(false);table.setIntercellSpacing(new Dimension(0,0));table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);table.setFillsViewportHeight(true);
        table.putClientProperty("app.background","surface");table.putClientProperty("app.foreground","text");
        table.getTableHeader().putClientProperty("app.background","surface");table.getTableHeader().putClientProperty("app.foreground","muted");
        Ui.refresh(table);Ui.refresh(table.getTableHeader());
        table.setDefaultRenderer(Object.class,new DefaultTableCellRenderer(){
            {putClientProperty("html.disable",true);}
            @Override public Component getTableCellRendererComponent(JTable t,Object value,boolean selected,boolean focus,int row,int col){
                super.getTableCellRendererComponent(t,value,selected,focus,row,col);putClientProperty("html.disable",true);setBorder(BorderFactory.createEmptyBorder(AppTheme.S,AppTheme.S,AppTheme.S,AppTheme.S));setFont(AppTheme.font(AppTheme.CAPTION));
                setForeground(selected?t.getSelectionForeground():AppTheme.color("text"));
                if(!selected&&row<items.size()&&items.get(row) instanceof Task task&&task.status()!=TaskStatus.DONE&&task.dueAt()<System.currentTimeMillis())setForeground(AppTheme.color("danger"));
                setToolTipText(" "+value);return this;
            }
        });
        table.getColumnModel().getColumn(0).setPreferredWidth(AppTheme.TABLE_NAME_WIDTH);
        cards.add(Ui.scroll(table),"rows");
        cards.add(Ui.empty(switch(kind){case FILES->"files";case CALENDAR->"calendar";case TASKS->"tasks";},"Chưa có nội dung","Tạo mục đầu tiên để cả nhóm cùng theo dõi."),"empty");
        cards.add(Ui.empty("users","Chọn nhóm học","Nội dung ở đây chỉ dành cho thành viên của nhóm."),"choose");add(cards);
        JPanel bottom=Ui.panel(new BorderLayout(0,AppTheme.S)),buttons=Ui.panel(new FlowLayout(FlowLayout.RIGHT,AppTheme.S,0));
        if(kind==Kind.FILES)buttons.add(download);else buttons.add(edit);buttons.add(delete);buttons.add(more);
        progress.setStringPainted(true);progress.setString("Đang chuẩn bị…");transfer.add(progress);transfer.add(cancel,BorderLayout.EAST);transfer.setVisible(false);
        JPanel feedback=Ui.panel(new BorderLayout(0,AppTheme.S));feedback.add(status,BorderLayout.NORTH);feedback.add(transfer);
        bottom.add(feedback);bottom.add(buttons,BorderLayout.SOUTH);add(bottom,BorderLayout.SOUTH);
        showRows(List.of(),false,false);enabled(false,false,false,false);
    }
    public Object selected(){int row=table.getSelectedRow();return row<0||row>=items.size()?null:items.get(row);}
    public List<Object> items(){return List.copyOf(items);}
    public void showRows(List<?> rows,boolean append,boolean groupSelected){
        if(!append){items.clear();model.setRowCount(0);}items.addAll(rows);
        if(kind==Kind.CALENDAR)items.sort(Comparator.comparingLong(x->((Schedule)x).startsAt()));
        model.setRowCount(0);
        for(Object value:items){
            if(value instanceof Document d)model.addRow(new Object[]{d.name(),d.uploaderName(),bytes(d.size()),format(d.createdAt())});
            if(value instanceof Schedule s)model.addRow(new Object[]{s.title(),scheduleTime(s),s.location()});
            if(value instanceof Task t)model.addRow(new Object[]{t.title(),t.assigneeName()==null?"Chưa giao":t.assigneeName(),format(t.dueAt())+(t.status()!=TaskStatus.DONE&&t.dueAt()<System.currentTimeMillis()?" · Quá hạn":""),status(t.status())});
        }
        ((CardLayout)cards.getLayout()).show(cards,!groupSelected?"choose":items.isEmpty()?"empty":"rows");
    }
    public void enabled(boolean canCreate,boolean canEdit,boolean canDelete,boolean canMore){create.setEnabled(canCreate);edit.setEnabled(canEdit);download.setEnabled(canEdit);delete.setEnabled(canDelete);more.setEnabled(canMore);}
    public void transfer(boolean active){transfer.setVisible(active);cancel.setEnabled(active);if(active){progress.setIndeterminate(true);progress.setString("Đang chuẩn bị…");}revalidate();}
    public void progress(long done,long total){progress.setIndeterminate(false);progress.setValue(total==0?100:(int)Math.min(100,done*100/total));progress.setString(bytes(done)+" / "+bytes(total));}
    public static String status(TaskStatus value){return switch(value){case TODO->"Cần làm";case IN_PROGRESS->"Đang làm";case DONE->"Xong";};}
    public static String format(long value){return DateTimeFormatter.ofPattern("dd/MM HH:mm").format(Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault()));}
    public static String scheduleTime(Schedule value){
        var start=Instant.ofEpochMilli(value.startsAt()).atZone(ZoneId.systemDefault());var end=Instant.ofEpochMilli(value.endsAt()).atZone(ZoneId.systemDefault());
        return format(value.startsAt())+" – "+(start.toLocalDate().equals(end.toLocalDate())?DateTimeFormatter.ofPattern("HH:mm").format(end):format(value.endsAt()));
    }
    public static String bytes(long value){return value<1024?value+" B":value<1048576?String.format(Locale.ROOT,"%.1f KB",value/1024.0):String.format(Locale.ROOT,"%.1f MB",value/1048576.0);}
}
