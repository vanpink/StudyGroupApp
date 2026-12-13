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
    private final JPanel right, disconnected;
    private final PageDeck cards=new PageDeck(), chatCards=new PageDeck();
    private final WorkspaceTabs registry;
    private final JLabel connection=Ui.label("Đã kết nối",AppTheme.CAPTION,"muted");
    private final JTextArea memberHint=new JTextArea("Chọn nhóm để xem thành viên",2,0);
    private final java.util.List<JButton> tabs=new ArrayList<>(),railButtons=new ArrayList<>();
    private final javax.swing.Timer toastTimer;
    private final JPanel rail=Ui.surface(new BorderLayout(),"nav",AppTheme.XS);
    private String selected="chat";
    private boolean membersVisible=true;
    private final JPopupMenu searchResults=new JPopupMenu();
    private JProgressBar loadingProgress;
    private JButton notifications;
    private boolean directUnread;
    private boolean serverConnected=true;
    public enum ChatState { NO_CONVERSATION, LOADING, READY, FAILED }
    private ChatState chatState = ChatState.NO_CONVERSATION;
    private long notificationCount;

    public AppShell(MainPanel view,UserDto user) {
        super(new BorderLayout());this.view=view;putClientProperty("app.background","background");
        configureButtons();groupControls(false,true);connection.setName("connectionStatus");
        memberHint.setName("memberHint");memberHint.setEditable(false);memberHint.setFocusable(false);memberHint.setLineWrap(true);memberHint.setWrapStyleWord(true);memberHint.setOpaque(false);memberHint.setFont(AppTheme.font(AppTheme.CAPTION));memberHint.putClientProperty("app.foreground","muted");
        add(top(user),BorderLayout.NORTH);
        JPanel context=Ui.surface(new BorderLayout(0,AppTheme.S),"surface",AppTheme.S);context.setMinimumSize(new Dimension(AppTheme.CONTEXT_MIN_WIDTH,0));context.setPreferredSize(new Dimension(AppTheme.CONTEXT_WIDTH,AppTheme.CONTEXT_HEIGHT));
        JPanel groupHeading=Ui.panel(new BorderLayout());groupHeading.add(Ui.label("Nhóm học",AppTheme.BODY,"text"));groupHeading.add(view.create,BorderLayout.EAST);
        context.add(groupHeading,BorderLayout.NORTH);
        JPanel lists=Ui.panel(new GridLayout(2,1,0,AppTheme.L));lists.add(Ui.scroll(view.groups));
        JPanel direct=Ui.panel(new BorderLayout(0,AppTheme.S));direct.add(Ui.label("Tin nhắn riêng",AppTheme.CAPTION,"muted"),BorderLayout.NORTH);direct.add(Ui.scroll(view.conversations));lists.add(direct);
        context.add(lists);context.add(view.join,BorderLayout.SOUTH);
        JPanel workspace=Ui.surface(new BorderLayout(),"background",0);
        JPanel heading=Ui.surface(new BorderLayout(0,AppTheme.S),"surface",AppTheme.L);
        JPanel headingRow=Ui.panel(new BorderLayout(AppTheme.S,0)),names=Ui.panel(new GridLayout(2,1,0,AppTheme.XS));
        view.title.setFont(AppTheme.font(AppTheme.TITLE));view.subtitle.setFont(AppTheme.font(AppTheme.CAPTION));names.add(view.title);names.add(view.subtitle);headingRow.add(names);
        JPanel headingActions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,AppTheme.XS,0));headingActions.add(view.clearGroup);headingActions.add(view.settings);headingActions.add(toggleMembers);headingRow.add(headingActions,BorderLayout.EAST);heading.add(headingRow,BorderLayout.NORTH);
        disconnected=Ui.surface(new BorderLayout(AppTheme.S,0),"dangerSoft",AppTheme.S);disconnected.add(view.banner);disconnected.add(retry,BorderLayout.EAST);disconnected.setVisible(false);
        JPanel north=Ui.panel(new BorderLayout());north.add(disconnected,BorderLayout.NORTH);north.add(heading,BorderLayout.CENTER);workspace.add(north,BorderLayout.NORTH);
        registry=new WorkspaceTabs(chat(), () -> selectTab("chat"));JPanel tabRow=Ui.panel(new GridLayout(1,0,0,0));
        JPanel navigation=Ui.panel(new GridLayout(0,1,0,AppTheme.S));
        int index=0;
        for(WorkspaceTab tab:registry.all()) {
            cards.add(tab.createView(),tab.id());JButton button=Ui.button(tab.title(),null,"ghost");button.setFont(AppTheme.font(AppTheme.CAPTION));button.setMargin(new Insets(AppTheme.XS,AppTheme.FOCUS_WIDTH,AppTheme.XS,AppTheme.FOCUS_WIDTH));
            button.addActionListener(e->selectTab(tab.id()));tabs.add(button);tabRow.add(button);
            JButton nav=Ui.iconButton(tab.icon(),tab.title()+" · Ctrl+"+(++index));nav.putClientProperty("app.button","nav");Ui.styleButton(nav);nav.addActionListener(e->selectTab(tab.id()));railButtons.add(nav);navigation.add(nav);
            Ui.shortcut(this,"ctrl "+index,"tab"+index,()->selectTab(tab.id()));
        }
        heading.add(tabRow,BorderLayout.SOUTH);workspace.add(cards);
        rail.setPreferredSize(new Dimension(AppTheme.RAIL_WIDTH,0));rail.add(navigation,BorderLayout.NORTH);
        JButton railSettings=Ui.iconButton("settings","Cài đặt");railSettings.putClientProperty("app.button","nav");railSettings.addActionListener(e->preferences());rail.add(railSettings,BorderLayout.SOUTH);
        right=Ui.surface(new BorderLayout(0,AppTheme.M),"surface",AppTheme.M);right.setPreferredSize(new Dimension(AppTheme.MEMBERS_WIDTH,0));
        view.memberCaption.setText("Thành viên");view.memberCaption.setFont(AppTheme.font(AppTheme.CAPTION));right.add(view.memberCaption,BorderLayout.NORTH);
        JPanel memberBody=Ui.panel(new BorderLayout());memberBody.add(Ui.scroll(view.members));memberBody.add(memberHint,BorderLayout.SOUTH);right.add(memberBody);
        JPanel main=Ui.panel(new BorderLayout(AppTheme.HAIRLINE,0));main.add(workspace);main.add(right,BorderLayout.EAST);
        JSplitPane split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,context,main);split.setBorder(null);split.setDividerSize(AppTheme.XS);split.setDividerLocation(AppTheme.CONTEXT_WIDTH);split.setResizeWeight(0);main.setMinimumSize(new Dimension(AppTheme.WORKSPACE_MIN_WIDTH,0));
        JPanel body=Ui.panel(new BorderLayout(AppTheme.HAIRLINE,0));body.add(rail,BorderLayout.WEST);body.add(split);add(body);
        JPanel status=Ui.surface(new BorderLayout(AppTheme.M,0),"surface",AppTheme.XS);status.setPreferredSize(new Dimension(0,AppTheme.STATUS_HEIGHT));status.add(connection,BorderLayout.WEST);status.add(view.toast);add(status,BorderLayout.SOUTH);
        toggleMembers.addActionListener(e->{membersVisible=!membersVisible;responsive();});addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){responsive();}});
        Ui.shortcut(this,"ctrl K","search",()->{view.search.requestFocusInWindow();view.search.selectAll();});
        Ui.shortcut(this,"ESCAPE","escape",()->{MenuSelectionManager.defaultManager().clearSelectedPath();view.search.setText("");});
        view.banner.addPropertyChangeListener("text",e->{String text=String.valueOf(e.getNewValue());boolean offline=text.contains("Mất kết nối");disconnected.setVisible(offline);if(offline){connection.setText(text.contains("kết nối lại")?"Đang kết nối lại":"Mất kết nối");connection.setIcon(Icons.get("close",AppTheme.ICON_SIZE,"danger"));}else {connection.setText("Đã kết nối");connection.setIcon(Ui.dot(true).getIcon());}revalidate();});
        toastTimer=new javax.swing.Timer(6000,e->view.toast.setText(" "));toastTimer.setRepeats(false);view.toast.addPropertyChangeListener("text",e->{if(!String.valueOf(e.getNewValue()).isBlank())toastTimer.restart();});
        ListDataListener updates=new ListDataListener(){public void intervalAdded(ListDataEvent e){updateEmpty();}public void intervalRemoved(ListDataEvent e){updateEmpty();}public void contentsChanged(ListDataEvent e){updateEmpty();}};
        view.messageModel.addListDataListener(updates);view.memberModel.addListDataListener(updates);view.groupModel.addListDataListener(updates);
        view.conversationModel.addListDataListener(updates);
        view.send.addPropertyChangeListener("enabled",e->updateEmpty());selectTab("chat");updateEmpty();
    }
    private void configureButtons(){
        for(JButton b:java.util.List.of(view.create,view.join,view.settings,view.clearGroup,view.send,view.newMessages)) {b.putClientProperty("studygroup.role",null);b.putClientProperty("app.button",b==view.send?"primary":"secondary");b.setFont(AppTheme.font(AppTheme.CAPTION));b.setPreferredSize(new Dimension(b==view.join?AppTheme.CONTEXT_WIDTH-AppTheme.L:b==view.clearGroup?AppTheme.MESSAGE_MIN_WIDTH:b==view.newMessages?AppTheme.MESSAGE_MIN_WIDTH:AppTheme.CONTROL_HEIGHT,AppTheme.CONTROL_HEIGHT));b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));}
        view.create.setText("");view.create.putClientProperty("app.icon","plus");view.create.setToolTipText("Tạo nhóm");view.create.getAccessibleContext().setAccessibleName("Tạo nhóm");
        view.settings.setText("");view.settings.putClientProperty("app.icon","settings");view.settings.setToolTipText("Cài đặt nhóm");view.settings.getAccessibleContext().setAccessibleName("Cài đặt nhóm");
        view.send.setText("");view.send.putClientProperty("app.icon","send");view.send.setToolTipText("Gửi tin nhắn");view.send.getAccessibleContext().setAccessibleName("Gửi tin nhắn");view.join.setMargin(new Insets(AppTheme.XS,AppTheme.FOCUS_WIDTH,AppTheme.XS,AppTheme.FOCUS_WIDTH));
    }
    private JPanel top(UserDto user){
        JPanel top=Ui.surface(new BorderLayout(AppTheme.L,0),"surface",AppTheme.XS);top.setPreferredSize(new Dimension(0,AppTheme.HEADER_HEIGHT));
        JPanel brand=Ui.panel(new FlowLayout(FlowLayout.LEFT,AppTheme.S,0));brand.add(Ui.label("StudyGroup",AppTheme.TITLE,"text"));top.add(brand,BorderLayout.WEST);
        Ui.input(view.search,"Tìm nhóm, thành viên…   Ctrl+K","search");top.add(view.search);
        JPanel actions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,AppTheme.S,0));JButton bell=Ui.iconButton("bell","Thông báo tin nhắn");notifications=bell;
        bell.addActionListener(e->{view.newMessages.doClick();view.toast.setText("Tin chưa đọc được đánh dấu bên cạnh tên nhóm.");});actions.add(bell);
        view.newMessages.addPropertyChangeListener("visible",e->notification());
        JButton avatar=Ui.iconButton("users",user.fullName());avatar.putClientProperty("app.icon",null);avatar.setIcon(new Icon(){public int getIconWidth(){return AppTheme.AVATAR_SIZE;}public int getIconHeight(){return AppTheme.AVATAR_SIZE;}public void paintIcon(Component c,Graphics g,int x,int y){JLabel label=Ui.avatar(user.fullName(),true);label.setSize(AppTheme.AVATAR_SIZE,AppTheme.AVATAR_SIZE);Graphics copy=g.create(x,y,AppTheme.AVATAR_SIZE,AppTheme.AVATAR_SIZE);label.paint(copy);copy.dispose();}});avatar.getAccessibleContext().setAccessibleName("Menu tài khoản");
        avatar.addActionListener(e->{JPopupMenu menu=new JPopupMenu();menuItem(menu,"Sáng / Tối",()->view.theme.doClick());menuItem(menu,"Cài đặt",this::preferences);menu.addSeparator();menuItem(menu,"Đăng xuất",()->view.logout.doClick());menu.show(avatar,0,avatar.getHeight());});actions.add(avatar);top.add(actions,BorderLayout.EAST);return top;
    }
    private JPanel chat(){
        JPanel chat=Ui.surface(new BorderLayout(0,AppTheme.S),"background",AppTheme.L);chat.add(view.historyStatus,BorderLayout.NORTH);
        chatCards.add(view.chatScroll,"messages");JButton create=Ui.button("Tạo nhóm","plus","primary"),join=Ui.button("Tham gia bằng mã",null,"secondary");create.addActionListener(e->view.create.doClick());join.addActionListener(e->view.join.doClick());
        chatCards.add(Ui.empty("chat","Bắt đầu trò chuyện","Tạo nhóm hoặc tham gia bằng mã mời",create,join),"empty");
        chatCards.add(Ui.empty("chat","Chọn cuộc trò chuyện","Chọn nhóm hoặc tin nhắn riêng ở cột bên trái"),"choose");
        chatCards.add(Ui.empty("Chưa có tin nhắn trong cuộc trò chuyện này"),"readOnly");
        chatCards.add(Ui.empty("Lịch sử sẽ được tải lại khi kết nối được khôi phục"),"offline");
        chatCards.add(Ui.empty("Chọn lại cuộc trò chuyện để tải lịch sử"),"failed");
        view.create.addPropertyChangeListener("enabled", event -> create.setEnabled(view.create.isEnabled()));
        view.join.addPropertyChangeListener("enabled", event -> join.setEnabled(view.join.isEnabled()));
        chatCards.add(Ui.empty("Chưa có tin nhắn. Nhập nội dung bên dưới để bắt đầu"),"first");chat.add(chatCards);
        JPanel loading=Ui.panel(new GridBagLayout());JPanel progress=Ui.panel(new GridLayout(0,1,0,AppTheme.M));progress.add(Ui.label("Đang tải hội thoại…",AppTheme.BODY,"muted"));loadingProgress=Ui.skeleton();progress.add(loadingProgress);loading.add(progress);chatCards.add(loading,"loading");
        JPanel bottom=Ui.panel(new BorderLayout(0,AppTheme.S));JPanel hints=Ui.panel(new BorderLayout());hints.add(view.typing);view.newMessages.setVisible(false);hints.add(view.newMessages,BorderLayout.EAST);bottom.add(hints,BorderLayout.NORTH);
        JPanel compose=Ui.surface(new BorderLayout(AppTheme.S,0),"surface",AppTheme.S);Ui.textInput(view.composer);view.composer.setRows(1);view.composer.setLineWrap(true);view.composer.setWrapStyleWord(true);view.composer.setFont(AppTheme.font(AppTheme.BODY));view.composer.setBorder(new EmptyBorder(AppTheme.S,AppTheme.XS,AppTheme.XS,AppTheme.XS));
        JScrollPane scroll=Ui.scroll(view.composer);scroll.setPreferredSize(new Dimension(0,AppTheme.COMPOSER_MIN_HEIGHT));compose.add(scroll);compose.add(view.send,BorderLayout.EAST);
        view.composer.getDocument().addDocumentListener(Ui.changes(()->{int lines=1+view.composer.getText().length()/Math.max(AppTheme.TEXT_LINE_HEIGHT,view.composer.getWidth()/AppTheme.S)+(int)view.composer.getText().chars().filter(c->c=='\n').count();scroll.setPreferredSize(new Dimension(0,Math.min(AppTheme.COMPOSER_MAX_HEIGHT,Math.max(AppTheme.COMPOSER_MIN_HEIGHT,lines*AppTheme.TEXT_LINE_HEIGHT+AppTheme.M))));bottom.revalidate();}));
        bottom.add(compose);JLabel hint=Ui.label("Enter để gửi, Shift+Enter xuống dòng",AppTheme.CAPTION,"muted");hint.setName("composerHint");bottom.add(hint,BorderLayout.SOUTH);chat.add(bottom,BorderLayout.SOUTH);return chat;
    }
    private void preferences(){JPanel p=Ui.panel(new GridLayout(0,1,0,AppTheme.M));p.add(Ui.label("Giao diện sáng / tối",AppTheme.BODY,"text"));JButton change=Ui.button("Đổi giao diện","theme","secondary");change.addActionListener(e->view.theme.doClick());p.add(change);p.add(Ui.label("Địa chỉ server được đặt trong client.properties.",AppTheme.CAPTION,"muted"));Dialogs.show(this,"Cài đặt",p,"Xong",false,()->true);}
    private void menuItem(JPopupMenu menu,String text,Runnable action){JMenuItem item=new JMenuItem(text);item.addActionListener(e->action.run());menu.add(item);}
    public void selectTab(String id){selected=id;cards.open(id);int i=0;for(WorkspaceTab tab:registry.all()){boolean active=tab.id().equals(id);tabs.get(i).putClientProperty("app.activeTab",active); tabs.get(i).repaint();railButtons.get(i).setBackground(AppTheme.color(active?"primary":"nav"));railButtons.get(i).setIcon(Icons.get(tab.icon(),AppTheme.ICON_SIZE,active?"onPrimary":"navText"));i++;}}
    public String selectedTab(){return selected;}
    public WorkspaceTabs workspaceTabs(){return registry;}
    public void bind(WorkspaceContext context){registry.bind(context);}
    public void connectionChanged(boolean connected){serverConnected=connected;registry.connectionChanged(connected);connection.setText(connected?"Đã kết nối":"Đang kết nối lại");updateEmpty();}
    public void notificationAction(Runnable action){for(var listener:notifications.getActionListeners())notifications.removeActionListener(listener);notifications.addActionListener(e->action.run());notifications.setToolTipText("Thông báo");notifications.getAccessibleContext().setAccessibleName("Thông báo");}
    public void notificationCount(long count){notificationCount=count;notifications.setText(count==0?"":count>99?"99+":Long.toString(count));notifications.setPreferredSize(new Dimension(count==0?AppTheme.CONTROL_HEIGHT:AppTheme.BADGE_WIDTH,AppTheme.CONTROL_HEIGHT));notification();}
    public void searchMembers(String query,java.util.function.Consumer<MemberDto> selectedMember){
        searchResults.setVisible(false);searchResults.removeAll();if(query.length()<2||!view.search.isShowing())return;
        for(int i=0;i<view.memberModel.size();i++){MemberDto member=view.memberModel.get(i);if(member.fullName().toLowerCase(Locale.ROOT).contains(query)||member.username().toLowerCase(Locale.ROOT).contains(query)){JMenuItem item=new JMenuItem(member.fullName()+" · @"+member.username());item.putClientProperty("html.disable",true);item.addActionListener(e->selectedMember.accept(member));searchResults.add(item);}}
        if(searchResults.getComponentCount()>0){searchResults.setFocusable(false);searchResults.show(view.search,0,view.search.getHeight());view.search.requestFocusInWindow();}
    }
    public void groupChanged(Long id){registry.groupChanged(id);groupControls(id!=null,true);selectTab("chat");}
    /** Group actions depend on group selection, never on whether a direct chat can send. */
    public void groupControls(boolean selected,boolean connected){
        view.clearGroup.setVisible(selected);view.clearGroup.setEnabled(selected);
        view.clearGroup.setToolTipText(selected?"Bỏ chọn nhóm hiện tại":"Chưa chọn nhóm");
        view.settings.setEnabled(selected&&connected);toggleMembers.setEnabled(selected);
        view.settings.setToolTipText(!selected?"Chọn nhóm để mở cài đặt":!connected?"Kết nối lại để sửa cài đặt nhóm":"Cài đặt nhóm");
        toggleMembers.setToolTipText(selected?"Ẩn / hiện thành viên":"Chọn nhóm để xem thành viên");
        memberHint.setText(selected?"Đang tải thành viên…":"Chọn nhóm để xem thành viên");
    }
    private void responsive(){right.setVisible(membersVisible&&getWidth()>=AppTheme.MEMBER_BREAKPOINT);revalidate();}
    @Override public void doLayout(){if(right!=null)right.setVisible(membersVisible&&getWidth()>=AppTheme.MEMBER_BREAKPOINT);super.doLayout();}
    public void chatState(ChatState state) {
        chatState = state;
        updateEmpty();
    }
    private String chatCard() {
        if (!view.messageModel.isEmpty()) return "messages";
        if (!serverConnected) return "offline";
        return switch (chatState) {
            case LOADING -> "loading";
            case FAILED -> "failed";
            case READY -> view.send.isEnabled() ? "first" : "readOnly";
            case NO_CONVERSATION -> view.groupModel.isEmpty() && view.conversationModel.isEmpty()
                    && view.search.getText().isBlank() ? "empty" : "choose";
        };
    }
    private void updateEmpty() {
        chatCards.open(chatCard());
        memberHint.setVisible(view.memberModel.isEmpty());
        memberSummary();
        notification();
    }
    public void directUnread(boolean value){directUnread=value;notification();}
    private void notification(){if(notifications==null)return;boolean groupUnread=false;for(int i=0;i<view.groupModel.size();i++)groupUnread|=view.groupModel.get(i).unreadCount()>0;boolean unread=groupUnread||directUnread||view.newMessages.isVisible();Icon bell=Icons.get("bell",AppTheme.ICON_SIZE,"muted");notifications.setIcon(new Icon(){public int getIconWidth(){return AppTheme.NOTIFICATION_ICON_SIZE;}public int getIconHeight(){return AppTheme.NOTIFICATION_ICON_SIZE;}public void paintIcon(Component c,Graphics g,int x,int y){bell.paintIcon(c,g,x,y+AppTheme.FOCUS_WIDTH);if(unread){g.setColor(AppTheme.color("danger"));g.fillOval(x+AppTheme.NOTIFICATION_BADGE_OFFSET,y,AppTheme.NOTIFICATION_BADGE_DIAMETER,AppTheme.NOTIFICATION_BADGE_DIAMETER);}}});}
    public void memberSummary(){if(view.memberModel.isEmpty())return;int online=0;for(int i=0;i<view.memberModel.size();i++)if(view.online(view.memberModel.get(i).userId()))online++;view.subtitle.setText(view.memberModel.size()+" thành viên · "+online+" đang trực tuyến");view.memberCaption.setText("Thành viên · "+view.memberModel.size());}
    public void latency(long millis){if(serverConnected){connection.setText("Đã kết nối");connection.setIcon(Ui.dot(true).getIcon());}}
    public void refreshTheme(){Ui.refresh(this);registry.themeChanged();view.title.setForeground(AppTheme.color("text"));view.subtitle.setForeground(AppTheme.color("muted"));view.banner.setForeground(AppTheme.color("danger"));view.typing.setForeground(AppTheme.color("muted"));view.historyStatus.setForeground(AppTheme.color("muted"));view.memberCaption.setForeground(AppTheme.color("text"));view.toast.setForeground(AppTheme.color("muted"));selectTab(selected);notification();repaint();}
    @Override public void close(){searchResults.setVisible(false);loadingProgress.setIndeterminate(false);toastTimer.stop();registry.close();}
}
