package vn.edu.studygroup.server.ui.view;

import vn.edu.studygroup.common.ui.component.*;
import vn.edu.studygroup.common.ui.theme.*;
import vn.edu.studygroup.server.service.AdminService;
import vn.edu.studygroup.server.session.SessionManager.ConnectionInfo;
import vn.edu.studygroup.server.repository.impl.JdbcAdminRepository;
import vn.edu.studygroup.server.ui.log.LogRing;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/** Administrative dashboard view. Receives immutable snapshots and emits button events only. */
public final class ServerPanel extends JPanel {
    public final JButton startStop=Ui.button("Chạy server","play","primary"),backup=Ui.button("Sao lưu ngay","backup","secondary"),disconnect=Ui.button("Ngắt kết nối","close","danger"),lock=Ui.button("Khóa / Mở khóa","lock","secondary"),openFolder=Ui.button("Mở thư mục cấu hình","folder","secondary"),theme=Ui.iconButton("theme","Sáng / Tối");
    public final JLabel feedback=Ui.label(" ",12,"muted"),status=Ui.label("Đã dừng",12,"muted");
    public final JTextField filter=new JTextField();
    public final JTable connections=table("Người dùng","Địa chỉ IP","Kết nối từ","Hoạt động gần nhất"),users=table("ID","Tên đăng nhập","Họ tên","Trạng thái"),groups=table("ID","Tên nhóm","Thành viên","Tin nhắn");
    private final JTable overview=table("Người dùng","Địa chỉ IP","Kết nối từ","Hoạt động gần nhất");
    private final MetricCard connectionMetric=new MetricCard("Kết nối đang mở"),userMetric=new MetricCard("Người dùng"),messageMetric=new MetricCard("Tin nhắn hôm nay"),databaseMetric=new MetricCard("Dung lượng DB");
    private final JPanel pages=Ui.panel(new CardLayout());
    private final JLabel pageTitle=Ui.label("Tổng quan",24,"text"),connectionEmpty=Ui.label("Chưa có client kết nối",12,"muted");
    private final LogPanel overviewLog=new LogPanel(),fullLog=new LogPanel();
    private final JTextArea config=new JTextArea();
    private final DefaultListModel<String> backupModel=new DefaultListModel<>();
    private final JPanel overviewConnections;
    private final TableRowSorter<TableModel> sorter;
    private JSplitPane overviewStack;
    private int previousHeight;
    private AdminService.Snapshot snapshot;
    private String page="Tổng quan";
    private final JLabel resourceCounts=Ui.label("Tài liệu: 0 · Công việc: 0",12,"muted");
    private final Map<String,JButton> navigation=new LinkedHashMap<>();
    public ServerPanel(){super(new BorderLayout());putClientProperty("app.background","background");
        JPanel nav=Ui.surface(new BorderLayout(0,24),"nav",16);nav.setPreferredSize(new Dimension(180,0));
        JPanel brand=Ui.panel(new BorderLayout(8,0));brand.add(Ui.logo(),BorderLayout.WEST);brand.add(Ui.label("Server",18,"navText"));nav.add(brand,BorderLayout.NORTH);
        JPanel links=Ui.panel(new GridLayout(0,1,0,8));String[] names={"Tổng quan","Kết nối","Người dùng","Nhóm","Nhật ký","Cấu hình","Sao lưu"},icons={"server","link","users","chat","log","settings","backup"};
        for(int i=0;i<names.length;i++){String name=names[i];JButton b=Ui.button(name,icons[i],"nav");b.setHorizontalAlignment(SwingConstants.LEFT);b.addActionListener(e->showPage(name));navigation.put(name,b);links.add(b);}JPanel linkWrap=Ui.panel(new BorderLayout());linkWrap.add(links,BorderLayout.NORTH);nav.add(linkWrap);
        JPanel navBottom=Ui.panel(new BorderLayout());navBottom.add(Ui.label("Giao thức v2",11,"navText"));navBottom.add(theme,BorderLayout.EAST);nav.add(navBottom,BorderLayout.SOUTH);add(nav,BorderLayout.WEST);
        JPanel body=Ui.surface(new BorderLayout(0,16),"background",24);JPanel heading=Ui.panel(new BorderLayout(12,0)),titles=Ui.panel(new GridLayout(2,1,0,8));titles.add(pageTitle);titles.add(status);heading.add(titles);
        JPanel actions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,8,0));actions.add(backup);actions.add(startStop);heading.add(actions,BorderLayout.EAST);body.add(heading,BorderLayout.NORTH);
        JPanel overviewPage=Ui.panel(new BorderLayout(0,16));JPanel metrics=Ui.panel(new GridLayout(1,4,12,0));for(MetricCard metric:List.of(connectionMetric,userMetric,messageMetric,databaseMetric))metrics.add(metric);overviewPage.add(metrics,BorderLayout.NORTH);
        overviewConnections=Ui.surface(new BorderLayout(0,8),"surface",12);JPanel caption=Ui.panel(new BorderLayout());caption.add(Ui.label("Kết nối đang mở",14,"text"));JButton all=Ui.button("Xem tất cả","link","ghost");all.addActionListener(e->showPage("Kết nối"));caption.add(all,BorderLayout.EAST);overviewConnections.add(caption,BorderLayout.NORTH);overviewConnections.add(Ui.scroll(overview));overviewConnections.add(connectionEmpty,BorderLayout.SOUTH);
        JSplitPane stack=new JSplitPane(JSplitPane.VERTICAL_SPLIT,overviewConnections,overviewLog);overviewStack=stack;stack.setBorder(null);stack.setDividerSize(8);stack.setResizeWeight(.5);overviewConnections.setMinimumSize(new Dimension(0,120));overviewLog.setMinimumSize(new Dimension(0,130));overviewPage.add(stack);pages.add(overviewPage,"Tổng quan");
        JPanel connectionsPage=Ui.surface(new BorderLayout(0,12),"surface",16),connectionBar=Ui.panel(new BorderLayout(12,0));Ui.input(filter,"Tìm người dùng hoặc IP…","search");connectionBar.add(filter);connectionBar.add(disconnect,BorderLayout.EAST);connectionsPage.add(connectionBar,BorderLayout.NORTH);connectionsPage.add(Ui.scroll(connections));pages.add(connectionsPage,"Kết nối");
        sorter=new TableRowSorter<>(connections.getModel());connections.setRowSorter(sorter);filter.getDocument().addDocumentListener(Ui.changes(()->sorter.setRowFilter(RowFilter.regexFilter("(?i)"+java.util.regex.Pattern.quote(filter.getText())))));
        JPanel userPage=Ui.surface(new BorderLayout(0,12),"surface",16);JPanel userActions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,0,0));userActions.add(lock);userPage.add(userActions,BorderLayout.NORTH);userPage.add(Ui.scroll(users));pages.add(userPage,"Người dùng");
        pages.add(Ui.scroll(groups),"Nhóm");pages.add(fullLog,"Nhật ký");
        JPanel configuration=Ui.surface(new BorderLayout(0,16),"surface",16);config.setEditable(false);config.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));configuration.add(Ui.scroll(config));configuration.add(openFolder,BorderLayout.SOUTH);pages.add(configuration,"Cấu hình");
        JPanel backups=Ui.surface(new BorderLayout(0,12),"surface",16);backups.add(Ui.label("Bản sao gần nhất · Dùng nút Sao lưu ngay ở phía trên",12,"muted"),BorderLayout.NORTH);backups.add(Ui.scroll(new JList<>(backupModel)));pages.add(backups,"Sao lưu");
        body.add(pages);JPanel footer=Ui.panel(new BorderLayout(12,0));footer.add(feedback);footer.add(resourceCounts,BorderLayout.EAST);body.add(footer,BorderLayout.SOUTH);add(body);refreshTheme();
    }
    public void configuration(String values){config.setText(values);}
    public void resourceTotals(JdbcAdminRepository.ResourceTotals value){resourceCounts.setText("Tài liệu: "+value.documents()+" · Công việc: "+value.tasks());}
    public void showPage(String name){page=name;pageTitle.setText(name);((CardLayout)pages.getLayout()).show(pages,name);navigation.forEach((label,button)->{button.setBackground(AppTheme.color(label.equals(name)?"primary":"nav"));button.setForeground(AppTheme.color(label.equals(name)?"onPrimary":"navText"));button.setIcon(Icons.get((String)button.getClientProperty("app.icon"),18,label.equals(name)?"onPrimary":"navText"));});}
    public void update(AdminService.Snapshot value,List<LogRing.Entry> logs){
        String selected=selectedConnection()==null?null:selectedConnection().id();Long selectedUser=selectedUser()==null?null:selectedUser().id();
        snapshot=value;var m=value.metrics();status.setText(m.running()?"Đang chạy · cổng "+m.port()+" · "+m.uptimeSeconds()/3600+" giờ "+m.uptimeSeconds()/60%60+" phút":"Đã dừng · Client sẽ tự kết nối lại khi server chạy");status.setIcon(Ui.dot(m.running()).getIcon());
        startStop.setText(m.running()?"Dừng server":"Chạy server");startStop.putClientProperty("app.button",m.running()?"danger":"primary");startStop.putClientProperty("app.icon",m.running()?"stop":"play");Ui.styleButton(startStop);
        connectionMetric.value(Integer.toString(m.connections()),m.samples());userMetric.value(Long.toString(m.users()),List.of());messageMetric.value(Long.toString(m.todayMessages()),List.of());databaseMetric.value(String.format(Locale.ROOT,"%.1f MB",m.databaseBytes()/1048576d),List.of());
        Map<Long,String> names=new HashMap<>();value.users().forEach(u->names.put(u.id(),u.username()));
        Object[][] rows=value.connections().stream().map(c->new Object[]{c.userId()==null?"Chưa đăng nhập":names.getOrDefault(c.userId(),"#"+c.userId()),c.ip(),time(c.connectedAt()),Math.max(0,(System.currentTimeMillis()-c.lastHeartbeat())/1000)+" giây"}).toArray(Object[][]::new);
        fill(connections,rows);fill(overview,rows);connectionEmpty.setVisible(rows.length==0);
        fill(users,value.users().stream().map(u->new Object[]{u.id(),u.username(),u.fullName(),u.lockedUntil()>System.currentTimeMillis()?"Đang khóa":"Hoạt động"}).toArray(Object[][]::new));
        fill(groups,value.groups().stream().map(g->new Object[]{g.id(),g.name(),g.members(),g.messages()}).toArray(Object[][]::new));
        for(int i=0;i<value.connections().size();i++)if(value.connections().get(i).id().equals(selected)){int row=connections.convertRowIndexToView(i);if(row>=0)connections.setRowSelectionInterval(row,row);}
        for(int i=0;i<value.users().size();i++)if(Objects.equals(value.users().get(i).id(),selectedUser))users.setRowSelectionInterval(i,i);
        backupModel.clear();value.backups().forEach(p->backupModel.addElement(p.getFileName().toString()));if(backupModel.isEmpty())backupModel.addElement("Chưa có bản sao lưu. Chọn Sao lưu ngay để tạo.");
        overviewLog.events(logs);fullLog.events(logs);
    }
    public AdminService.Snapshot snapshot(){return snapshot;}
    public ConnectionInfo selectedConnection(){int row=connections.getSelectedRow();if(snapshot==null||row<0)return null;row=connections.convertRowIndexToModel(row);return row<snapshot.connections().size()?snapshot.connections().get(row):null;}
    public JdbcAdminRepository.User selectedUser(){int row=users.getSelectedRow();return snapshot!=null&&row>=0&&row<snapshot.users().size()?snapshot.users().get(row):null;}
    public JPanel stopConfirmation(){long count=snapshot==null?0:snapshot.connections().stream().map(ConnectionInfo::userId).filter(Objects::nonNull).distinct().count();return Dialogs.content("Dừng server?",Ui.label(count+" người đang online sẽ mất kết nối. Dữ liệu đã lưu được giữ lại.",12,"text"),Ui.button("Hủy",null,"secondary"),Ui.button("Dừng server","stop","danger"));}
    public void busy(boolean value){for(JButton b:List.of(startStop,backup,disconnect,lock))b.setEnabled(!value);}
    public void refreshTheme(){Ui.refresh(this);for(JTable table:List.of(connections,overview,users,groups)){table.setBackground(AppTheme.color("surface"));table.setForeground(AppTheme.color("text"));table.setSelectionBackground(AppTheme.color("soft"));table.setSelectionForeground(AppTheme.color("text"));table.setGridColor(AppTheme.color("border"));table.getTableHeader().setBackground(AppTheme.color("alt"));table.getTableHeader().setForeground(AppTheme.color("muted"));}config.setBackground(AppTheme.color("surface"));config.setForeground(AppTheme.color("text"));showPage(page);repaint();}
    public void fitOverview(){if(overviewStack!=null&&overviewStack.getHeight()!=previousHeight){previousHeight=overviewStack.getHeight();overviewStack.setDividerLocation(.5);overviewStack.doLayout();}}
    @Override public void doLayout(){super.doLayout();SwingUtilities.invokeLater(this::fitOverview);}
    private static JTable table(String...columns){JTable t=new JTable(new DefaultTableModel(columns,0){public boolean isCellEditable(int r,int c){return false;}}){@Override protected void paintComponent(Graphics g){super.paintComponent(g);if(getRowCount()==0){g.setColor(AppTheme.color("muted"));g.setFont(AppTheme.font(12));g.drawString("Chưa có dữ liệu để hiển thị",16,36);}}};t.setDefaultRenderer(Object.class,new DefaultTableCellRenderer(){@Override public Component getTableCellRendererComponent(JTable table,Object value,boolean selected,boolean focus,int row,int column){putClientProperty("html.disable",true);return super.getTableCellRendererComponent(table,value,selected,focus,row,column);}});t.setFont(AppTheme.font(12));t.setRowHeight(36);t.setShowGrid(false);t.setIntercellSpacing(new Dimension(0,0));t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);t.getTableHeader().setReorderingAllowed(false);t.setFillsViewportHeight(true);return t;}
    private static void fill(JTable table,Object[][] rows){DefaultTableModel model=(DefaultTableModel)table.getModel();model.setRowCount(0);for(Object[] row:rows)model.addRow(row);}
    private static String time(long millis){return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"));}
}
