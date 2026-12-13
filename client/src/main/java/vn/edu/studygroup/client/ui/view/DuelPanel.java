package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.common.ui.component.Ui;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import vn.edu.studygroup.client.service.QuizDescriptionParser;
import vn.edu.studygroup.common.ui.component.PageDeck;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

/** Teal/slate quiz bank, live group duel and group leaderboard views. */
public final class DuelPanel extends JPanel {
    public final JComboBox<String> scope=new JComboBox<>(new String[]{"Tất cả kho", "Kho riêng của nhóm", "Kho chung"});
    public final JComboBox<String> subject=new JComboBox<>(new String[]{"Tất cả môn", "Toán 12", "Sinh học 12", "Hóa học 12", "Lập trình mạng", "Cơ sở dữ liệu", "Java"});
    public final JTextField keyword=new JTextField();
    public final JButton search=Ui.button("Tìm đề","search","secondary"),refresh=Ui.iconButton("retry","Tải lại kho đề");
    public final JButton create=Ui.button("Soạn đề", "plus", "secondary"),importFile=Ui.button("Nhập tệp", "attach", "secondary");
    public final JButton practice = Ui.button("Làm bài", "play", "primary");
    public final PracticePanel practicePanel = new PracticePanel();
    private final JPanel gameActions = Ui.panel(new GridLayout(0,1,AppTheme.S,AppTheme.S));
    private final JPanel personalActions = Ui.panel(new GridLayout(1,0,AppTheme.S,0));
    private final JPanel actionCards = Ui.panel(new BorderLayout());
    private long viewerId;
    private Long currentGroup;
    private boolean online = true;
    private boolean loadingPractice;
    public final JButton createRoom=Ui.button("Tạo phòng Duel", "duel", "primary"),joinRoom=Ui.button("Vào phòng bằng mã", "join", "secondary");
    public final JButton deleteQuiz=Ui.button("Xóa đề", "close", "danger"),leaderboard=Ui.button("Bảng xếp hạng", "log", "secondary");
    public final JList<QuizSummary> quizzes=new JList<>(new DefaultListModel<>());
    public final JLabel detailsTitle=Ui.label("Chọn một bộ đề",AppTheme.SUBTITLE,"text"),detailsMeta=Ui.label(" ",AppTheme.CAPTION,"muted");
    public final JTextArea detailsDescription=wrappedText("Chọn đề trong kho để xem mô tả.",AppTheme.BODY);
    public final JLabel bankStatus=Ui.label(" ",AppTheme.CAPTION,"muted"),gameStatus=Ui.label(" ",AppTheme.CAPTION,"muted"),groupHint=Ui.label("Kho chung để luyện tập cá nhân. Kho nhóm để tạo phòng Duel.",AppTheme.CAPTION,"muted");
    public final JButton backBank=Ui.button("Quay lại kho đề", "down", "secondary"),start=Ui.button("Bắt đầu", "play", "primary"),submit=Ui.button("Gửi đáp án", "send", "primary"),openLeaderboard=Ui.button("Bảng xếp hạng", "log", "secondary");
    public final JButton reviewRoom = Ui.button("Xem lại bài", "log", "secondary");
    public final AnswerReviewPanel review = new AnswerReviewPanel();
    public final JButton backLeaderboard=Ui.button("Quay lại kho đề", "down", "secondary");
    public final JLabel roomTitle=Ui.label("Phòng Duel",AppTheme.TITLE,"text"),roomCode=Ui.label(" ",AppTheme.SUBTITLE,"primary"),timerText=Ui.label(" ",AppTheme.BODY,"muted");
    public final JTextArea questionText=wrappedText("",AppTheme.SUBTITLE);
    public final JProgressBar countdown=new JProgressBar(0,1000);
    public final JPanel answers=Ui.panel(new GridLayout(0,1,0,AppTheme.S));
    public final DefaultListModel<String> participantModel=new DefaultListModel<>();
    public final JList<String> participants=new JList<>(participantModel);
    public final JTable scores=new JTable(new DefaultTableModel(new Object[]{"#","Thành viên","Điểm","Đúng","Độ chính xác","Trận"},0){@Override public boolean isCellEditable(int r,int c){return false;}});
    private final PageDeck cards=new PageDeck();
    private final DefaultListModel<QuizSummary> quizModel=(DefaultListModel<QuizSummary>)quizzes.getModel();
    private final Map<String,AbstractButton> answerChecks=new LinkedHashMap<>();
    private javax.swing.Timer countdownTimer;
    private int countdownDurationMs=1;
    private long localDeadline;
    private long lastQuestion=-1;
    private int hoveredQuiz=-1;

    private static final class ResponsivePanel extends JPanel {
        private Runnable responsiveLayout=()->{};
        ResponsivePanel(LayoutManager layout){super(layout);}
        void responsiveLayout(Runnable action){responsiveLayout=action;}
        @Override public void doLayout(){responsiveLayout.run();super.doLayout();}
    }

    public DuelPanel(){
        super(new BorderLayout());setName("duelWorkspace");putClientProperty("studygroup.role","surface");
        cards.add(bankView(),"bank");cards.add(gameView(),"game");cards.add(leaderboardView(),"leaderboard");cards.add(practicePanel,"practice");cards.add(review,"review");add(cards,BorderLayout.CENTER);
        quizzes.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);quizzes.setCellRenderer(new QuizRenderer());quizzes.setFixedCellHeight(90);
        quizzes.addMouseMotionListener(new MouseMotionAdapter(){@Override public void mouseMoved(MouseEvent event){int index=quizzes.locationToIndex(event.getPoint());if(index>=0&&!Objects.equals(quizzes.getCellBounds(index,index),null)&&quizzes.getCellBounds(index,index).contains(event.getPoint())&&hoveredQuiz!=index){hoveredQuiz=index;quizzes.repaint();}}});
        quizzes.addMouseListener(new MouseAdapter(){@Override public void mouseExited(MouseEvent event){if(hoveredQuiz!=-1){hoveredQuiz=-1;quizzes.repaint();}}});
        scope.setName("duelScope");subject.setEditable(true);subject.setName("duelSubject");keyword.setName("duelKeyword");quizzes.setName("duelQuizList");
        keyword.setToolTipText("Tìm trong tên đề và mô tả");keyword.putClientProperty("JTextField.placeholderText","Tìm tên đề hoặc mô tả");
        scores.setRowHeight(38);scores.setFillsViewportHeight(true);scores.setShowGrid(false);scores.setIntercellSpacing(new Dimension(0,0));scores.getTableHeader().setReorderingAllowed(false);
        createRoom.setEnabled(false);joinRoom.setEnabled(false);createRoom.setToolTipText("Chọn một nhóm trước.");joinRoom.setToolTipText("Chọn một nhóm trước.");
        practice.setEnabled(false);
        deleteQuiz.setEnabled(false);
        leaderboard.setEnabled(false);
        openLeaderboard.setVisible(false);reviewRoom.setVisible(false);
        participants.setCellRenderer(new ParticipantRenderer());
        countdownTimer=new javax.swing.Timer(100,e->updateCountdown());
        addComponentListener(new ComponentAdapter(){@Override public void componentResized(ComponentEvent event){
            int filterWidth=getWidth()<AppTheme.DUEL_COMPACT_BREAKPOINT?AppTheme.DUEL_FILTER_COMPACT_WIDTH:AppTheme.FIELD_WIDTH;
            Dimension preferred=new Dimension(filterWidth,AppTheme.CONTROL_HEIGHT);
            if(!preferred.equals(scope.getPreferredSize())){scope.setPreferredSize(preferred);subject.setPreferredSize(preferred);revalidate();}
        }});
        // CardLayout already shows its first child. Keep the initial bank fully painted;
        // animations are only for later user-driven transitions.
        refreshTheme();
    }
    private JPanel bankView(){
        ResponsivePanel root=new ResponsivePanel(new BorderLayout(AppTheme.L,AppTheme.M));root.setName("duelBankView");root.putClientProperty("duel.surface","duelBackground");root.setOpaque(true);root.setBackground(AppTheme.color("duelBackground"));root.setBorder(new EmptyBorder(AppTheme.L,AppTheme.L,AppTheme.L,AppTheme.L));
        JPanel header=Ui.panel(new BorderLayout(AppTheme.M,AppTheme.S));JPanel titleBlock=Ui.panel(new GridLayout(0,1,0,AppTheme.XS));titleBlock.add(Ui.label("Duel",AppTheme.TITLE,"text"));titleBlock.add(Ui.label("Làm bài cá nhân hoặc đấu trong nhóm",AppTheme.CAPTION,"muted"));header.add(titleBlock,BorderLayout.WEST);
        JPanel actions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,AppTheme.S,0));actions.add(create);actions.add(importFile);actions.add(leaderboard);header.add(actions,BorderLayout.EAST);
        JPanel filters=Ui.panel(new BorderLayout(AppTheme.M,0));filters.setName("duelFilters");JPanel choices=Ui.panel(new FlowLayout(FlowLayout.LEFT,AppTheme.S,0));choices.add(label("Phạm vi",AppTheme.CAPTION));choices.add(scope);choices.add(label("Môn học",AppTheme.CAPTION));choices.add(subject);
        int controlHeight=AppTheme.CONTROL_HEIGHT;scope.setPreferredSize(new Dimension(AppTheme.FIELD_WIDTH,controlHeight));subject.setPreferredSize(new Dimension(AppTheme.FIELD_WIDTH,controlHeight));
        JPanel searchRow=Ui.panel(new BorderLayout(AppTheme.S,0));keyword.setPreferredSize(new Dimension(AppTheme.FIELD_WIDTH,controlHeight));keyword.setMinimumSize(new Dimension(0,controlHeight));search.setPreferredSize(new Dimension(Math.max(AppTheme.CONTROL_HEIGHT,search.getPreferredSize().width),controlHeight));refresh.setPreferredSize(new Dimension(controlHeight,controlHeight));searchRow.add(keyword,BorderLayout.CENTER);JPanel searchActions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,AppTheme.XS,0));searchActions.add(search);searchActions.add(refresh);searchRow.add(searchActions,BorderLayout.EAST);filters.add(choices,BorderLayout.WEST);filters.add(searchRow,BorderLayout.CENTER);
        JPanel north=Ui.panel(new BorderLayout(0,AppTheme.M));north.add(header,BorderLayout.NORTH);north.add(filters,BorderLayout.CENTER);north.add(groupHint,BorderLayout.SOUTH);root.add(north,BorderLayout.NORTH);
        Runnable fitFilters=()->{boolean compact=root.getWidth()<AppTheme.DUEL_COMPACT_BREAKPOINT;boolean stacked=filters.getLayout() instanceof GridLayout;if(compact!=stacked){filters.removeAll();if(compact){filters.setLayout(new GridLayout(0,1,0,AppTheme.S));filters.add(choices);filters.add(searchRow);}else{filters.setLayout(new BorderLayout(AppTheme.M,0));filters.add(choices,BorderLayout.WEST);filters.add(searchRow,BorderLayout.CENTER);}groupHint.setVisible(!compact);root.setBorder(new EmptyBorder(compact?AppTheme.S:AppTheme.L,compact?AppTheme.S:AppTheme.L,compact?AppTheme.S:AppTheme.L,compact?AppTheme.S:AppTheme.L));((BorderLayout)root.getLayout()).setVgap(compact?AppTheme.S:AppTheme.M);filters.revalidate();filters.repaint();}}
        ;root.addComponentListener(new ComponentAdapter(){@Override public void componentResized(ComponentEvent event){fitFilters.run();}});
        JPanel bankList=surface(new BorderLayout(AppTheme.S,AppTheme.S),"duelSurface",AppTheme.S);bankList.setBorder(new CompoundBorder(new LineBorder(AppTheme.color("duelBorder"),1,true),new EmptyBorder(AppTheme.S,AppTheme.S,AppTheme.S,AppTheme.S)));bankList.add(new JScrollPane(quizzes));
        JPanel detail=surface(new BorderLayout(0,AppTheme.M),"duelCard",AppTheme.L);JPanel info=Ui.panel(new GridLayout(0,1,0,AppTheme.M));info.add(detailsTitle);info.add(detailsMeta);detail.add(info,BorderLayout.NORTH);
        detailsDescription.setName("duelDescription");JScrollPane descriptionScroll=new JScrollPane(detailsDescription);descriptionScroll.setName("duelDescriptionScroll");descriptionScroll.setBorder(new LineBorder(AppTheme.color("duelBorder"),1,true));descriptionScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);descriptionScroll.getVerticalScrollBar().setUnitIncrement(AppTheme.LIST_SCROLL_STEP);detail.add(descriptionScroll,BorderLayout.CENTER);
        gameActions.setName("duelGameActions");gameActions.add(createRoom);gameActions.add(joinRoom);gameActions.add(deleteQuiz);actionCards.add(gameActions);
        personalActions.setName("practiceActions");
        personalActions.add(practice);
        personalActions.setVisible(false);
        detail.add(actionCards,BorderLayout.SOUTH);
        Runnable fitActions=()->{boolean compact=root.getWidth()<AppTheme.DUEL_COMPACT_BREAKPOINT;createRoom.setText(compact?"Tạo":"Tạo phòng Duel");joinRoom.setText(compact?"Vào mã":"Vào phòng bằng mã");deleteQuiz.setText(compact?"Xóa":"Xóa đề");int columns=compact?3:1;GridLayout layout=(GridLayout)gameActions.getLayout();if(layout.getColumns()!=columns){layout.setColumns(columns);gameActions.revalidate();}};
        root.responsiveLayout(()->{fitFilters.run();fitActions.run();});
        root.addComponentListener(new ComponentAdapter(){@Override public void componentResized(ComponentEvent event){fitActions.run();}});
        detail.addComponentListener(new ComponentAdapter(){@Override public void componentResized(ComponentEvent event){fitActions.run();}});
        JSplitPane split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,bankList,detail);split.setResizeWeight(.62);split.setBorder(null);split.setContinuousLayout(true);split.addComponentListener(new ComponentAdapter(){@Override public void componentResized(ComponentEvent event){fitActions.run();}});root.add(split,BorderLayout.CENTER);root.add(bankStatus,BorderLayout.SOUTH);return root;
    }
    private JPanel gameView(){
        JPanel root=surface(new BorderLayout(AppTheme.L,AppTheme.L),"duelBackground",AppTheme.L);
        JPanel top=Ui.panel(new BorderLayout());top.add(backBank,BorderLayout.WEST);JPanel roomInfo=Ui.panel(new GridLayout(0,1,0,AppTheme.S));roomInfo.add(roomTitle);roomInfo.add(roomCode);top.add(roomInfo,BorderLayout.CENTER);top.add(start,BorderLayout.EAST);root.add(top,BorderLayout.NORTH);
        JPanel content=Ui.panel(new BorderLayout(AppTheme.L,AppTheme.L));JPanel question=surface(new BorderLayout(0,AppTheme.M),"duelSurface",AppTheme.L);question.setBorder(new CompoundBorder(new LineBorder(AppTheme.color("duelBorder"),1,true),new EmptyBorder(AppTheme.L,AppTheme.L,AppTheme.L,AppTheme.L)));
        JPanel time=Ui.panel(new BorderLayout(AppTheme.S,0));time.add(timerText,BorderLayout.WEST);time.add(countdown,BorderLayout.CENTER);question.add(time,BorderLayout.NORTH);
        var body=new PracticePanel.Sheet();
        body.putClientProperty("duel.surface","duelSurface");
        body.setLayout(new BorderLayout(0,AppTheme.M));
        body.add(questionText,BorderLayout.NORTH);
        body.add(answers,BorderLayout.CENTER);
        var scroll=Ui.scroll(body);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        question.add(scroll,BorderLayout.CENTER);
        content.add(question,BorderLayout.CENTER);
        JPanel score=surface(new BorderLayout(0,AppTheme.S),"duelCard",AppTheme.M);score.add(label("Người chơi",AppTheme.SUBTITLE),BorderLayout.NORTH);score.add(new JScrollPane(participants));content.add(score,BorderLayout.EAST);JPanel bottom=Ui.panel(new BorderLayout(AppTheme.M,0));bottom.add(submit,BorderLayout.WEST);bottom.add(reviewRoom,BorderLayout.CENTER);bottom.add(openLeaderboard,BorderLayout.EAST);content.add(bottom,BorderLayout.SOUTH);root.add(content,BorderLayout.CENTER);root.add(gameStatus,BorderLayout.SOUTH);return root;
    }
    private JPanel leaderboardView(){JPanel root=surface(new BorderLayout(AppTheme.L,AppTheme.L),"duelBackground",AppTheme.L);JPanel top=Ui.panel(new BorderLayout());top.add(backLeaderboard,BorderLayout.WEST);top.add(Ui.label("Bảng xếp hạng nhóm",AppTheme.TITLE,"text"),BorderLayout.CENTER);root.add(top,BorderLayout.NORTH);JScrollPane scroll=new JScrollPane(scores);scroll.setBorder(new LineBorder(AppTheme.color("duelBorder"),1,true));root.add(scroll,BorderLayout.CENTER);return root;}
    public void showCard(String card){cards.open(card);}
    public QuizSummary selectedQuiz(){return quizzes.getSelectedValue();}
    public void showQuizzes(List<QuizSummary> rows,boolean append){if(!append)quizModel.clear();rows.forEach(quizModel::addElement);}
    public void viewer(long id) { viewerId = id; }

    public void showQuiz(QuizSummary q) {
        boolean shared = q != null && "PUBLIC_BANK".equals(q.scope());
        boolean ownGroup = q != null && "GROUP_BANK".equals(q.scope())
                && currentGroup != null && currentGroup.equals(q.groupId());
        createRoom.setEnabled(online && ownGroup);
        practice.setEnabled(online && shared && !loadingPractice);
        practice.setText(loadingPractice ? "Đang mở đề…" : "Làm bài");
        joinRoom.setEnabled(online && currentGroup != null && !shared);
        practice.setToolTipText("Luyện tập cá nhân, không tính điểm xếp hạng.");
        leaderboard.setEnabled(online && currentGroup != null);
        JPanel target = shared ? personalActions : gameActions;
        boolean allowDelete = !shared || q.ownerId() == viewerId;
        if (target.getParent() != actionCards) {
            gameActions.setVisible(!shared);
            personalActions.setVisible(shared);
            actionCards.removeAll();
            actionCards.add(target);
        }
        if (allowDelete && deleteQuiz.getParent() != target) {
            target.add(deleteQuiz);
            actionCards.revalidate();
        }
        if (!allowDelete && deleteQuiz.getParent() == personalActions) personalActions.remove(deleteQuiz);
        deleteQuiz.setEnabled(online && allowDelete && (shared || ownGroup));
        actionCards.revalidate();
        actionCards.repaint();
        if (q == null) {
            detailsTitle.setText("Chọn một bộ đề");
            detailsTitle.setToolTipText(null);
            detailsMeta.setText(" ");
            detailsDescription.setText("Chọn đề trong kho để xem mô tả.");
            return;
        }
        String title = plainText(q.title());
        detailsTitle.setText(title);
        detailsTitle.setToolTipText(title);
        detailsMeta.setText(plainText(q.subject())+" · "+q.questionCount()+" câu · "
                +(shared ? "Kho chung" : "Kho nhóm")+" · "+plainText(q.ownerName()));
        detailsDescription.setText(plainText(q.description()));
        detailsDescription.setCaretPosition(0);
    }

    public void setOnline(boolean value) {
        online = value;
        showQuiz(selectedQuiz());
    }

    public void loadingPractice(boolean value) {
        loadingPractice = value;
        showQuiz(selectedQuiz());
    }
    public void groupChanged(Long groupId) {
        currentGroup = groupId;
        groupHint.setText("Kho chung để luyện tập cá nhân. Kho nhóm để tạo phòng Duel.");
        createRoom.setToolTipText("Chọn một đề trong kho của nhóm hiện tại.");
        joinRoom.setToolTipText(groupId == null ? "Chọn một nhóm trước." : "Vào phòng Duel trong nhóm hiện tại.");
        showQuiz(selectedQuiz());
    }
    public void showGame(DuelState state,long userId,boolean multiple){
        DuelRoom room=state.room();roomTitle.setText(room.quizTitle()+" · "+switch(room.status()){case "WAITING"->"Chờ bắt đầu";case "RUNNING"->"Đang đấu";case "FINISHED"->"Đã kết thúc";default->"Đang cập nhật";});roomCode.setText("Mã phòng: "+room.code());start.setVisible("WAITING".equals(room.status()));start.setEnabled("WAITING".equals(room.status())&&room.participants().size()>=2);
        participantModel.clear();int rank=1;for(DuelParticipant p:room.participants())participantModel.addElement(rank+++". "+p.name()+"  ·  "+p.score()+" điểm"+(p.userId()==userId?"  (Bạn)":""));
        boolean active="RUNNING".equals(room.status())&&state.question()!=null;
        if(!active)lastQuestion=-1;
        if(active){QuizQuestion q=state.question();if(lastQuestion!=q.id()){lastQuestion=q.id();questionText.setText("Câu "+(q.index()+1)+" / "+room.questionCount()+(multiple?" · Có nhiều đáp án đúng":" · Chọn một đáp án")+"\n\n"+QuizDescriptionParser.plainText(q.prompt()));drawAnswers(q,multiple);questionText.setCaretPosition(0);questionText.scrollRectToVisible(new Rectangle());}
            long remaining=Math.max(0,localDeadline-System.currentTimeMillis());if(localDeadline==0||lastDeadline!=state.questionDeadline()){localDeadline=System.currentTimeMillis()+Math.max(0,state.questionDeadline()-state.serverNow());lastDeadline=state.questionDeadline();remaining=Math.max(0,localDeadline-System.currentTimeMillis());}
            countdownDurationMs=room.questionSeconds()*1000;updateCountdown();countdownTimer.start();submit.setVisible(true);submit.setEnabled(!state.answered());
        }else{countdownTimer.stop();questionText.setText(switch(room.status()){case "WAITING"->"Chờ người chơi tham gia. Chia sẻ mã phòng để bắt đầu.";case "FINISHED"->"Trận đấu đã kết thúc. Điểm được máy chủ tính và lưu.";default->state.questionIndex()>=room.questionCount()?"Bạn đã hoàn thành. Chờ các thành viên khác.":"Đang tải câu hỏi…";});answers.removeAll();submit.setVisible(false);timerText.setText(" ");countdown.setValue(0);}
        reviewRoom.setVisible("FINISHED".equals(room.status()));if("FINISHED".equals(room.status()))openLeaderboard.setVisible(true);else openLeaderboard.setVisible(false);revalidate();repaint();
    }
    private long lastDeadline;
    private void updateCountdown(){if(localDeadline<=0)return;long remaining=Math.max(0,localDeadline-System.currentTimeMillis());timerText.setText("Còn "+((remaining+999)/1000)+" giây");countdown.setValue((int)Math.min(1000,remaining*1000/countdownDurationMs));}
    private void drawAnswers(QuizQuestion question,boolean multiple){ButtonGroup group=multiple?null:new ButtonGroup();answers.removeAll();answerChecks.clear();for(String key:List.of("A","B","C","D")){String label=key+"  "+question.options().get(key);AbstractButton choice=multiple?new JCheckBox(label):new JRadioButton(label);if(group!=null)group.add(choice);choice.setOpaque(true);choice.setBorder(new CompoundBorder(new LineBorder(AppTheme.color("duelBorder"),1,true),new EmptyBorder(AppTheme.S,AppTheme.M,AppTheme.S,AppTheme.M)));choice.setBackground(AppTheme.color("duelCard"));choice.setForeground(AppTheme.color("duelText"));choice.setFocusPainted(true);choice.putClientProperty("duel.choice",true);choice.addItemListener(e->{choice.setBackground(choice.isSelected()?AppTheme.color("duelRaised"):AppTheme.color("duelCard"));choice.setBorder(new CompoundBorder(new LineBorder(AppTheme.color(choice.isSelected()?"duelAccentBright":"duelBorder"),choice.isSelected()?2:1,true),new EmptyBorder(AppTheme.S,AppTheme.M,AppTheme.S,AppTheme.M)));});answers.add(choice);answerChecks.put(key,choice);}revalidate();repaint();}
    public Set<String> selectedAnswers(){Set<String> values=new TreeSet<>();answerChecks.forEach((key,check)->{if(check.isSelected())values.add(key);});return Set.copyOf(values);}
    public void showLeaderboard(Leaderboard board){DefaultTableModel model=(DefaultTableModel)scores.getModel();model.setRowCount(0);for(LeaderboardEntry row:board.entries())model.addRow(new Object[]{row.rank(),row.name(),row.score(),row.correct()+" / "+row.answered(),row.accuracyPercent()+"%",row.matches()});scores.setDefaultRenderer(Object.class,new RankRenderer());showCard("leaderboard");}
    public void refreshTheme(){setBackground(AppTheme.color("duelBackground"));colorTree(this);if(personalActions.getParent()==null)colorTree(personalActions);if(gameActions.getParent()==null)colorTree(gameActions);cards.repaint();quizzes.repaint();scores.repaint();participants.repaint();}
    private void colorTree(Container parent){for(Component c:parent.getComponents()){if(c instanceof JComponent jc&&Boolean.TRUE.equals(jc.getClientProperty("duel.choice"))){AbstractButton check=(AbstractButton)jc;check.setForeground(AppTheme.color("duelText"));check.setBackground(check.isSelected()?AppTheme.color("duelRaised"):AppTheme.color("duelCard"));}
            else if(c instanceof JTextField field){field.setBackground(AppTheme.color("duelSurface"));field.setForeground(AppTheme.color("duelText"));field.setCaretColor(AppTheme.color("duelAccentBright"));field.setBorder(isComboEditor(field)?new EmptyBorder(0,AppTheme.S,0,AppTheme.XS):new CompoundBorder(new LineBorder(AppTheme.color("duelBorder"),1,true),new EmptyBorder(AppTheme.S,AppTheme.M,AppTheme.S,AppTheme.M)));}
            else if(c instanceof JTextArea area){area.setForeground(AppTheme.color("duelText"));area.setCaretColor(AppTheme.color("duelAccentBright"));area.setBackground(AppTheme.color("duelCard"));}
            else if(c instanceof JComboBox<?> combo){combo.setBackground(AppTheme.color("duelSurface"));combo.setForeground(AppTheme.color("duelText"));}
            else if(c instanceof JProgressBar bar){bar.setBackground(AppTheme.color("duelRaised"));bar.setForeground(AppTheme.color("duelAccentBright"));}
            else if(c instanceof JList<?> list){list.setBackground(AppTheme.color("duelSurface"));list.setForeground(AppTheme.color("duelText"));}
            else if(c instanceof JTable table){table.setBackground(AppTheme.color("duelSurface"));table.setForeground(AppTheme.color("duelText"));table.getTableHeader().setBackground(AppTheme.color("duelRaised"));table.getTableHeader().setForeground(AppTheme.color("duelText"));}
            else if(c instanceof JLabel label){label.setForeground(AppTheme.color("duelText"));}
            else if(c instanceof JButton button && button.getClientProperty("app.button") != null) Ui.styleButton(button);
            else if(c instanceof AbstractButton button){String token=button==create||button==createRoom||button==start||button==submit?"duelAccent":"duelRaised";button.setBackground(AppTheme.color(token));button.setForeground(AppTheme.color("duelText"));button.setFocusPainted(true);button.setBorder(new CompoundBorder(new LineBorder(AppTheme.color("duelBorder"),1,true),new EmptyBorder(AppTheme.XS,AppTheme.S,AppTheme.XS,AppTheme.S)));button.setOpaque(true);}
            if(c instanceof JPanel panel){panel.setBackground(AppTheme.color(String.valueOf(panel.getClientProperty("duel.surface")!=null?panel.getClientProperty("duel.surface"):"duelBackground")));panel.setOpaque(true);}
            if(c instanceof JScrollPane scroll){scroll.setBackground(AppTheme.color("duelSurface"));scroll.getViewport().setBackground(AppTheme.color("duelSurface"));}
            if(c instanceof Container nested)colorTree(nested);
        }}
    private JPanel surface(LayoutManager layout,String token,int padding){JPanel p=new JPanel(layout);p.putClientProperty("duel.surface",token);p.setOpaque(true);p.setBackground(AppTheme.color(token));p.setBorder(new EmptyBorder(padding,padding,padding,padding));return p;}
    private static boolean isComboEditor(JTextField field){for(Container parent=field.getParent();parent!=null;parent=parent.getParent())if(parent instanceof JComboBox<?>)return true;return false;}
    private JLabel label(String text,int size){JLabel label=Ui.label(text,size,"muted");label.setForeground(AppTheme.color("duelMuted"));return label;}
    private static String plainText(String value){return QuizDescriptionParser.plainText(value);}
    private static JTextArea wrappedText(String value,int size){JTextArea area=new JTextArea(value);area.setLineWrap(true);area.setWrapStyleWord(true);area.setEditable(false);area.setFocusable(false);area.setOpaque(false);area.setFont(AppTheme.font(size));area.setBorder(new EmptyBorder(AppTheme.XS,AppTheme.XS,AppTheme.XS,AppTheme.XS));return area;}
    @Override public void removeNotify(){if(countdownTimer!=null)countdownTimer.stop();super.removeNotify();}
    private final class QuizRenderer implements ListCellRenderer<QuizSummary>{public Component getListCellRendererComponent(JList<? extends QuizSummary> list,QuizSummary q,int index,boolean selected,boolean focus){boolean active=selected||hoveredQuiz==index;JPanel row=new JPanel(new BorderLayout(0,AppTheme.XS));row.setOpaque(true);row.setBackground(AppTheme.color(active?"duelRaised":"duelSurface"));row.setBorder(new CompoundBorder(new LineBorder(AppTheme.color(active?"duelAccent":"duelBorder"),active?2:1,true),new EmptyBorder(AppTheme.S,AppTheme.M,AppTheme.S,AppTheme.M)));JLabel title=label(plainText(q.title()),AppTheme.BODY);title.setToolTipText(plainText(q.title()));JLabel badge=label(q.scope().equals("PUBLIC_BANK")?"Kho chung":"Kho nhóm",AppTheme.CAPTION);badge.setForeground(AppTheme.color(q.scope().equals("PUBLIC_BANK")?"duelInfo":"duelAccentBright"));String subject=plainText(q.subject());JLabel meta=label(subject+" · "+q.questionCount()+" câu",AppTheme.CAPTION);JPanel metaRow=Ui.panel(new BorderLayout(AppTheme.S,0));metaRow.setOpaque(false);metaRow.add(badge,BorderLayout.WEST);metaRow.add(meta,BorderLayout.CENTER);JLabel desc=label(plainText(q.description()).replace('\n',' '),AppTheme.CAPTION);row.setToolTipText(plainText(q.ownerName()));row.add(title,BorderLayout.NORTH);row.add(metaRow,BorderLayout.CENTER);row.add(desc,BorderLayout.SOUTH);return row;}}
    private final class ParticipantRenderer extends DefaultListCellRenderer{@Override public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus){JLabel label=(JLabel)super.getListCellRendererComponent(list,value,index,selected,focus);label.setOpaque(true);label.setBackground(AppTheme.color(index==0?"duelRaised":"duelCard"));label.setForeground(AppTheme.color(index==0?"duelGold":"duelText"));label.setBorder(new EmptyBorder(AppTheme.S,AppTheme.S,AppTheme.S,AppTheme.S));return label;}}
    private final class RankRenderer extends DefaultTableCellRenderer{@Override public Component getTableCellRendererComponent(JTable table,Object value,boolean selected,boolean focus,int row,int column){JLabel c=(JLabel)super.getTableCellRendererComponent(table,value,selected,focus,row,column);c.setOpaque(true);c.setBackground(AppTheme.color(row<3?"duelRaised":"duelSurface"));c.setForeground(AppTheme.color(row==0?"duelGold":row==1?"duelAccentBright":row==2?"duelInfo":"duelText"));c.setBorder(new EmptyBorder(AppTheme.S,AppTheme.M,AppTheme.S,AppTheme.M));return c;}}
}
