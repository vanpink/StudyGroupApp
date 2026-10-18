package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.client.ui.workspace.*;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.ui.component.*;
import vn.edu.studygroup.common.ui.theme.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;

/** Responsive application shell. Owns layout and local presentation, never network calls. */
public final class AppShell extends JPanel implements AutoCloseable {
    public final JButton retry=Ui.button("Thử lại","retry","secondary");
    public final JButton toggleMembers=Ui.iconButton("users","Ẩn / hiện thành viên");
    private final MainPanel view;
    private final JPanel right, disconnected, cards=Ui.panel(new CardLayout());
    private final JPanel chatCards=Ui.panel(new CardLayout());
    private final WorkspaceTabs registry;
    private final JLabel connection=Ui.label("Đã kết nối · Đang đo độ trễ",11,"muted");
    private final JTextArea memberHint=new JTextArea("Chọn nhóm để xem thành viên",2,0);
    private final java.util.List<JButton> tabs=new ArrayList<>(),railButtons=new ArrayList<>();
    private final javax.swing.Timer toastTimer;
    private final JPanel rail=Ui.surface(new BorderLayout(),"nav",4);
    private String selected="chat";
    private boolean membersVisible=true;
    private final JPopupMenu searchResults=new JPopupMenu();
    private JProgressBar loadingProgress;
    private JButton notifications;
    private boolean directUnread;
    private long notificationCount;

    public AppShell(MainPanel view,UserDto user) {
        super(new BorderLayout());this.view=view;putClientProperty("app.background","background");
        configureButtons();groupControls(false,true);
        memberHint.setName("memberHint");memberHint.setEditable(false);memberHint.setFocusable(false);memberHint.setLineWrap(true);memberHint.setWrapStyleWord(true);memberHint.setOpaque(false);memberHint.setFont(AppTheme.font(12));memberHint.putClientProperty("app.foreground","muted");
        add(top(user),BorderLayout.NORTH);
        JPanel context=Ui.surface(new BorderLayout(0,8),"surface",8);context.setMinimumSize(new Dimension(140,0));context.setPreferredSize(new Dimension(172,400));
        JPanel groupHeading=Ui.panel(new BorderLayout());groupHeading.add(Ui.label("Nhóm học",14,"text"));groupHeading.add(view.create,BorderLayout.EAST);
        context.add(groupHeading,BorderLayout.NORTH);
        JPanel lists=Ui.panel(new GridLayout(2,1,0,16));lists.add(Ui.scroll(view.groups));
        JPanel direct=Ui.panel(new BorderLayout(0,8));direct.add(Ui.label("Tin nhắn riêng",12,"muted"),BorderLayout.NORTH);direct.add(Ui.scroll(view.conversations));lists.add(direct);
        context.add(lists);context.add(view.join,BorderLayout.SOUTH);
        JPanel workspace=Ui.surface(new BorderLayout(),"background",0);
        JPanel heading=Ui.surface(new BorderLayout(0,8),"surface",12);
        JPanel headingRow=Ui.panel(new BorderLayout(8,0)),names=Ui.panel(new GridLayout(2,1,0,4));
        view.title.setFont(AppTheme.font(18));view.subtitle.setFont(AppTheme.font(12));names.add(view.title);names.add(view.subtitle);headingRow.add(names);
        JPanel headingActions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,4,0));headingActions.add(view.settings);headingActions.add(toggleMembers);headingRow.add(headingActions,BorderLayout.EAST);heading.add(headingRow,BorderLayout.NORTH);
        disconnected=Ui.surface(new BorderLayout(8,0),"dangerSoft",8);disconnected.add(view.banner);disconnected.add(retry,BorderLayout.EAST);disconnected.setVisible(false);
        JPanel north=Ui.panel(new BorderLayout());north.add(disconnected,BorderLayout.NORTH);north.add(heading,BorderLayout.CENTER);workspace.add(north,BorderLayout.NORTH);
        registry=new WorkspaceTabs(chat());JPanel tabRow=Ui.panel(new GridLayout(1,0,0,0));
        JPanel navigation=Ui.panel(new GridLayout(0,1,0,8));
        int index=0;
        for(WorkspaceTab tab:registry.all()) {
            cards.add(tab.createView(),tab.id());JButton button=Ui.button(tab.title(),null,"ghost");button.setFont(AppTheme.font(12));button.setMargin(new Insets(4,2,4,2));
            button.addActionListener(e->selectTab(tab.id()));tabs.add(button);tabRow.add(button);
            JButton nav=Ui.iconButton(tab.icon(),tab.title()+" · Ctrl+"+(++index));nav.putClientProperty("app.button","nav");Ui.styleButton(nav);nav.addActionListener(e->selectTab(tab.id()));railButtons.add(nav);navigation.add(nav);
            Ui.shortcut(this,"ctrl "+index,"tab"+index,()->selectTab(tab.id()));
        }
        navigation.removeAll();int navIndex=0;
        for(WorkspaceTab tab:registry.all().stream().sorted(Comparator.comparingInt(WorkspaceTab::navigationOrder)).toList()){
            JButton nav=railButtons.get(registry.all().indexOf(tab));navigation.add(nav);nav.setToolTipText(tab.title()+" · Ctrl+"+(++navIndex));
            Ui.shortcut(this,"ctrl "+navIndex,"tab"+navIndex,()->selectTab(tab.id()));
        }
        heading.add(tabRow,BorderLayout.SOUTH);workspace.add(cards);
        rail.setPreferredSize(new Dimension(44,0));rail.add(navigation,BorderLayout.NORTH);
        JButton railSettings=Ui.iconButton("settings","Cài đặt");railSettings.putClientProperty("app.button","nav");railSettings.addActionListener(e->preferences());rail.add(railSettings,BorderLayout.SOUTH);
        right=Ui.surface(new BorderLayout(0,12),"surface",12);right.setPreferredSize(new Dimension(164,0));
        view.memberCaption.setText("Thành viên");view.memberCaption.setFont(AppTheme.font(12));right.add(view.memberCaption,BorderLayout.NORTH);
        JPanel memberBody=Ui.panel(new BorderLayout());memberBody.add(Ui.scroll(view.members));memberBody.add(memberHint,BorderLayout.SOUTH);right.add(memberBody);
        JPanel upcoming=Ui.surface(new GridLayout(0,1,0,8),"soft",12);upcoming.add(Ui.label("Sắp tới",12,"warning"));upcoming.add(Ui.label("Cuộc đua quiz",12,"text"));upcoming.add(Ui.label("Tính năng sắp có",11,"muted"));right.add(upcoming,BorderLayout.SOUTH);
        JPanel main=Ui.panel(new BorderLayout(1,0));main.add(workspace);main.add(right,BorderLayout.EAST);
        JSplitPane split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,context,main);split.setBorder(null);split.setDividerSize(4);split.setDividerLocation(172);split.setResizeWeight(0);main.setMinimumSize(new Dimension(550,0));
        JPanel body=Ui.panel(new BorderLayout(1,0));body.add(rail,BorderLayout.WEST);body.add(split);add(body);
        JPanel status=Ui.surface(new BorderLayout(12,0),"surface",4);status.setPreferredSize(new Dimension(0,24));status.add(connection,BorderLayout.WEST);status.add(view.toast);status.add(Ui.label("Giao thức v2",11,"muted"),BorderLayout.EAST);add(status,BorderLayout.SOUTH);
        toggleMembers.addActionListener(e->{membersVisible=!membersVisible;responsive();});addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){responsive();}});
        Ui.shortcut(this,"ctrl K","search",()->{view.search.requestFocusInWindow();view.search.selectAll();});
        Ui.shortcut(this,"ESCAPE","escape",()->{MenuSelectionManager.defaultManager().clearSelectedPath();view.search.setText("");});
        view.banner.addPropertyChangeListener("text",e->{String text=String.valueOf(e.getNewValue());boolean offline=text.contains("Mất kết nối");disconnected.setVisible(offline);if(offline){connection.setText("Mất kết nối");connection.setIcon(Icons.get("close",16,"danger"));}else connection.setIcon(Ui.dot(true).getIcon());revalidate();});
        toastTimer=new javax.swing.Timer(6000,e->view.toast.setText(" "));toastTimer.setRepeats(false);view.toast.addPropertyChangeListener("text",e->{if(!String.valueOf(e.getNewValue()).isBlank())toastTimer.restart();});
        ListDataListener updates=new ListDataListener(){public void intervalAdded(ListDataEvent e){updateEmpty();}public void intervalRemoved(ListDataEvent e){updateEmpty();}public void contentsChanged(ListDataEvent e){updateEmpty();}};
        view.messageModel.addListDataListener(updates);view.memberModel.addListDataListener(updates);view.groupModel.addListDataListener(updates);
        view.send.addPropertyChangeListener("enabled",e->updateEmpty());selectTab("chat");updateEmpty();
    }
    private void configureButtons(){
        for(JButton b:java.util.List.of(view.create,view.join,view.settings,view.send,view.newMessages)) {b.putClientProperty("studygroup.role",null);b.putClientProperty("app.button",b==view.send?"primary":"secondary");b.setFont(AppTheme.font(12));b.setPreferredSize(new Dimension(b==view.join?156:b==view.newMessages?130:32,32));b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));}
        view.create.setText("");view.create.putClientProperty("app.icon","plus");view.create.setToolTipText("Tạo nhóm");view.create.getAccessibleContext().setAccessibleName("Tạo nhóm");
        view.settings.setText("");view.settings.putClientProperty("app.icon","settings");view.settings.setToolTipText("Cài đặt nhóm");view.settings.getAccessibleContext().setAccessibleName("Cài đặt nhóm");
        view.send.setText("");view.send.putClientProperty("app.icon","send");view.send.setToolTipText("Gửi tin nhắn");view.send.getAccessibleContext().setAccessibleName("Gửi tin nhắn");view.join.setMargin(new Insets(4,2,4,2));
    }
    private JPanel top(UserDto user){
        JPanel top=Ui.surface(new BorderLayout(16,0),"surface",4);top.setPreferredSize(new Dimension(0,42));
        JPanel brand=Ui.panel(new FlowLayout(FlowLayout.LEFT,8,0));brand.add(Ui.logo());brand.add(Ui.label("StudyGroup",18,"text"));top.add(brand,BorderLayout.WEST);
        Ui.input(view.search,"Tìm nhóm, thành viên…   Ctrl+K","search");top.add(view.search);
        JPanel actions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,8,0));JButton bell=Ui.iconButton("bell","Thông báo tin nhắn");notifications=bell;
        bell.addActionListener(e->{view.newMessages.doClick();view.toast.setText("Tin chưa đọc được đánh dấu bên cạnh tên nhóm.");});actions.add(bell);
        view.newMessages.addPropertyChangeListener("visible",e->notification());
        JButton avatar=Ui.iconButton("users",user.fullName());avatar.putClientProperty("app.icon",null);avatar.setIcon(new Icon(){public int getIconWidth(){return 24;}public int getIconHeight(){return 24;}public void paintIcon(Component c,Graphics g,int x,int y){JLabel label=Ui.avatar(user.fullName(),true);label.setSize(24,24);Graphics copy=g.create(x,y,24,24);label.paint(copy);copy.dispose();}});avatar.getAccessibleContext().setAccessibleName("Menu tài khoản");
        avatar.addActionListener(e->{JPopupMenu menu=new JPopupMenu();menuItem(menu,"Sáng / Tối",()->view.theme.doClick());menuItem(menu,"Cài đặt",this::preferences);menu.addSeparator();menuItem(menu,"Đăng xuất",()->view.logout.doClick());menu.show(avatar,0,avatar.getHeight());});actions.add(avatar);top.add(actions,BorderLayout.EAST);return top;
    }
    private JPanel chat(){
        JPanel chat=Ui.surface(new BorderLayout(0,4),"background",12);chat.add(view.historyStatus,BorderLayout.NORTH);
        chatCards.add(view.chatScroll,"messages");JButton create=Ui.button("Tạo nhóm","plus","primary"),join=Ui.button("Tham gia bằng mã",null,"secondary");create.addActionListener(e->view.create.doClick());join.addActionListener(e->view.join.doClick());
        chatCards.add(Ui.empty("chat","Cùng học, cùng tiến bộ","Tạo nhóm hoặc dùng mã mời để bắt đầu.",create,join),"empty");
        chatCards.add(Ui.empty("chat","Bắt đầu cuộc trò chuyện","Gửi lời chào đầu tiên đến mọi người."),"first");chat.add(chatCards);
        JPanel loading=Ui.panel(new GridBagLayout());JPanel progress=Ui.panel(new GridLayout(0,1,0,12));progress.add(Ui.label("Đang tải hội thoại…",14,"muted"));loadingProgress=Ui.skeleton();progress.add(loadingProgress);loading.add(progress);chatCards.add(loading,"loading");view.historyStatus.addPropertyChangeListener("text",e->updateEmpty());
        JPanel bottom=Ui.panel(new BorderLayout(0,8));JPanel hints=Ui.panel(new BorderLayout());hints.add(view.typing);view.newMessages.setVisible(false);hints.add(view.newMessages,BorderLayout.EAST);bottom.add(hints,BorderLayout.NORTH);
        JPanel compose=Ui.surface(new BorderLayout(8,0),"surface",8);view.composer.setRows(1);view.composer.setLineWrap(true);view.composer.setWrapStyleWord(true);view.composer.setFont(AppTheme.font(14));view.composer.setBorder(new EmptyBorder(6,4,4,4));
        JScrollPane scroll=Ui.scroll(view.composer);scroll.setPreferredSize(new Dimension(0,36));compose.add(scroll);JButton attach=Ui.iconButton("attach","Sắp có: gửi tài liệu");attach.setEnabled(false);compose.add(attach,BorderLayout.WEST);compose.add(view.send,BorderLayout.EAST);
        view.composer.getDocument().addDocumentListener(Ui.changes(()->{int lines=1+view.composer.getText().length()/Math.max(20,view.composer.getWidth()/8)+(int)view.composer.getText().chars().filter(c->c=='\n').count();scroll.setPreferredSize(new Dimension(0,Math.min(112,Math.max(36,lines*20+12))));bottom.revalidate();}));
        bottom.add(compose);JLabel hint=Ui.label("Enter để gửi, Shift+Enter xuống dòng",11,"muted");hint.setName("composerHint");bottom.add(hint,BorderLayout.SOUTH);chat.add(bottom,BorderLayout.SOUTH);return chat;
    }
    private void preferences(){JPanel p=Ui.panel(new GridLayout(0,1,0,12));p.add(Ui.label("Giao diện sáng / tối",14,"text"));JButton change=Ui.button("Đổi giao diện","theme","secondary");change.addActionListener(e->view.theme.doClick());p.add(change);p.add(Ui.label("Địa chỉ server được đặt trong client.properties.",12,"muted"));Dialogs.show(this,"Cài đặt",p,"Xong",false,()->true);}
    private void menuItem(JPopupMenu menu,String text,Runnable action){JMenuItem item=new JMenuItem(text);item.addActionListener(e->action.run());menu.add(item);}
    public void selectTab(String id){selected=id;((CardLayout)cards.getLayout()).show(cards,id);int i=0;for(WorkspaceTab tab:registry.all()){boolean active=tab.id().equals(id);tabs.get(i).putClientProperty("app.activeTab",active); tabs.get(i).repaint();railButtons.get(i).setBackground(AppTheme.color(active?"primary":"nav"));railButtons.get(i).setIcon(Icons.get(tab.icon(),18,active?"onPrimary":tab.id().equals("duel")?"warning":"navText"));i++;}}
    public String selectedTab(){return selected;}
    public WorkspaceTabs workspaceTabs(){return registry;}
    public void bind(WorkspaceContext context){registry.bind(context);}
    public void connectionChanged(boolean connected){registry.connectionChanged(connected);}
    public void notificationAction(Runnable action){for(var listener:notifications.getActionListeners())notifications.removeActionListener(listener);notifications.addActionListener(e->action.run());notifications.setToolTipText("Thông báo");notifications.getAccessibleContext().setAccessibleName("Thông báo");}
    public void notificationCount(long count){notificationCount=count;notifications.setText(count==0?"":count>99?"99+":Long.toString(count));notifications.setPreferredSize(new Dimension(count==0?32:64,32));notification();}
    public void searchMembers(String query,java.util.function.Consumer<MemberDto> selectedMember){
        searchResults.setVisible(false);searchResults.removeAll();if(query.length()<2||!view.search.isShowing())return;
        for(int i=0;i<view.memberModel.size();i++){MemberDto member=view.memberModel.get(i);if(member.fullName().toLowerCase(Locale.ROOT).contains(query)||member.username().toLowerCase(Locale.ROOT).contains(query)){JMenuItem item=new JMenuItem(member.fullName()+" · @"+member.username());item.putClientProperty("html.disable",true);item.addActionListener(e->selectedMember.accept(member));searchResults.add(item);}}
        if(searchResults.getComponentCount()>0){searchResults.setFocusable(false);searchResults.show(view.search,0,view.search.getHeight());view.search.requestFocusInWindow();}
    }
    public void groupChanged(Long id){registry.groupChanged(id);groupControls(id!=null,true);selectTab("chat");}
    /** Group actions depend on group selection, never on whether a direct chat can send. */
    public void groupControls(boolean selected,boolean connected){
        view.settings.setEnabled(selected&&connected);toggleMembers.setEnabled(selected);
        view.settings.setToolTipText(!selected?"Chọn nhóm để mở cài đặt":!connected?"Kết nối lại để sửa cài đặt nhóm":"Cài đặt nhóm");
        toggleMembers.setToolTipText(selected?"Ẩn / hiện thành viên":"Chọn nhóm để xem thành viên");
        memberHint.setText(selected?"Đang tải thành viên…":"Chọn nhóm để xem thành viên");
    }
    private void responsive(){right.setVisible(membersVisible&&getWidth()>=1100);revalidate();}
    @Override public void doLayout(){if(right!=null)right.setVisible(membersVisible&&getWidth()>=1100);super.doLayout();}
    private void updateEmpty(){((CardLayout)chatCards.getLayout()).show(chatCards,view.messageModel.isEmpty()?view.historyStatus.getText().startsWith("Đang tải")?"loading":view.send.isEnabled()?"first":"empty":"messages");memberHint.setVisible(view.memberModel.isEmpty());memberSummary();notification();}
    public void directUnread(boolean value){directUnread=value;notification();}
    private void notification(){if(notifications==null)return;boolean groupUnread=false;for(int i=0;i<view.groupModel.size();i++)groupUnread|=view.groupModel.get(i).unreadCount()>0;boolean unread=groupUnread||directUnread||view.newMessages.isVisible();Icon bell=Icons.get("bell",18,"muted");notifications.setIcon(new Icon(){public int getIconWidth(){return 22;}public int getIconHeight(){return 22;}public void paintIcon(Component c,Graphics g,int x,int y){bell.paintIcon(c,g,x,y+2);if(unread){g.setColor(AppTheme.color("danger"));g.fillOval(x+15,y,6,6);}}});}
    public void memberSummary(){if(view.memberModel.isEmpty())return;int online=0;for(int i=0;i<view.memberModel.size();i++)if(view.online(view.memberModel.get(i).userId()))online++;view.subtitle.setText(view.memberModel.size()+" thành viên · "+online+" đang online");view.memberCaption.setText("Thành viên · "+view.memberModel.size());}
    public void latency(long millis){connection.setText("Đã kết nối · "+millis+" ms");connection.setIcon(Ui.dot(true).getIcon());}
    public void refreshTheme(){Ui.refresh(this);view.title.setForeground(AppTheme.color("text"));view.subtitle.setForeground(AppTheme.color("muted"));view.banner.setForeground(AppTheme.color("danger"));view.typing.setForeground(AppTheme.color("muted"));view.historyStatus.setForeground(AppTheme.color("muted"));view.memberCaption.setForeground(AppTheme.color("text"));view.toast.setForeground(AppTheme.color("muted"));selectTab(selected);notification();repaint();}
    @Override public void close(){searchResults.setVisible(false);loadingProgress.setIndeterminate(false);toastTimer.stop();registry.close();}
}
