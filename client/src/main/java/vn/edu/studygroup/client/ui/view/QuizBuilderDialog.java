package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

/** Modal metadata and question editor; imported questions can be reviewed and edited before saving. */
public final class QuizBuilderDialog extends JPanel {
    private final Long groupId;
    private final JComboBox<String> scope;
    private final JTextField subject=new JTextField(),title=new JTextField();
    private final JTextArea description=new JTextArea(3,28),prompt=new JTextArea(3,28);
    private final JTextField[] optionFields={new JTextField(),new JTextField(),new JTextField(),new JTextField()};
    private final JCheckBox[] correct={new JCheckBox("A"),new JCheckBox("B"),new JCheckBox("C"),new JCheckBox("D")};
    private final DefaultListModel<String> model=new DefaultListModel<>();
    private final JList<String> questions=new JList<>(model);
    private final List<QuestionInput> values=new ArrayList<>();
    private final JLabel validation=new JLabel("Tối thiểu 11 câu. Có thể chọn nhiều đáp án đúng.");
    private int editing=-1;
    private QuizSave result;

    private QuizBuilderDialog(Long groupId,List<QuestionInput> initial){
        super(new BorderLayout(AppTheme.M,AppTheme.M));this.groupId=groupId;scope=new JComboBox<>(groupId==null?new String[]{"Kho chung"}:new String[]{"Kho riêng của nhóm","Kho chung"});
        setBackground(AppTheme.color("duelBackground"));setBorder(new EmptyBorder(AppTheme.L,AppTheme.L,AppTheme.L,AppTheme.L));
        buildForm();if(initial!=null)initial.forEach(this::addInitial);refreshTheme();
    }
    public static QuizSave show(Component owner,Long groupId,List<QuestionInput> initial){
        QuizBuilderDialog form=new QuizBuilderDialog(groupId,initial);JDialog dialog=new JDialog(SwingUtilities.getWindowAncestor(owner),"Soạn bộ đề trắc nghiệm",Dialog.ModalityType.APPLICATION_MODAL);dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JButton cancel=button("Hủy","duelRaised"),save=button("Lưu vào kho","duelAccent");JPanel footer=new JPanel(new FlowLayout(FlowLayout.RIGHT,AppTheme.S,0));footer.setOpaque(false);footer.add(cancel);footer.add(save);
        JPanel root=new JPanel(new BorderLayout(AppTheme.M,AppTheme.M));root.setBackground(AppTheme.color("duelBackground"));root.setBorder(new EmptyBorder(AppTheme.XL,AppTheme.XL,AppTheme.XL,AppTheme.XL));JLabel header=label("Bộ đề mới · từ 11 đến 100 câu",AppTheme.TITLE,"duelText");root.add(header,BorderLayout.NORTH);root.add(form,BorderLayout.CENTER);root.add(footer,BorderLayout.SOUTH);dialog.setContentPane(root);dialog.getRootPane().setDefaultButton(save);
        cancel.addActionListener(e->dialog.dispose());save.addActionListener(e->{form.finish();if(form.result!=null)dialog.dispose();});dialog.getRootPane().registerKeyboardAction(e->dialog.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setMinimumSize(new Dimension(960,690));dialog.setSize(1080,740);dialog.setLocationRelativeTo(owner);SwingUtilities.invokeLater(form.title::requestFocusInWindow);dialog.setVisible(true);return form.result;
    }
    private void buildForm(){
        JPanel meta=grid(2);field(meta,"Phạm vi kho",scope);field(meta,"Môn học / phân loại",subject);field(meta,"Tên đề tài",title);field(meta,"Mô tả",new JScrollPane(description));
        subject.setToolTipText("Ví dụ: Lập trình mạng, Cơ sở dữ liệu, Java");description.setLineWrap(true);description.setWrapStyleWord(true);
        JPanel editor=new JPanel(new BorderLayout(AppTheme.S,AppTheme.S));editor.setOpaque(false);editor.add(label("Câu hỏi",AppTheme.BODY,"duelText"),BorderLayout.NORTH);prompt.setLineWrap(true);prompt.setWrapStyleWord(true);editor.add(new JScrollPane(prompt),BorderLayout.CENTER);
        JPanel answers=new JPanel(new GridLayout(4,1,0,AppTheme.S));answers.setOpaque(false);String[] labels={"A","B","C","D"};for(int i=0;i<4;i++){JPanel row=new JPanel(new BorderLayout(AppTheme.S,0));row.setOpaque(false);row.add(correct[i],BorderLayout.WEST);row.add(optionFields[i]);answers.add(row);}editor.add(answers,BorderLayout.SOUTH);
        JButton add=button("Thêm / cập nhật câu","duelRaised"),remove=button("Xóa câu","duelRaised");JPanel editActions=new JPanel(new FlowLayout(FlowLayout.LEFT,AppTheme.S,0));editActions.setOpaque(false);editActions.add(add);editActions.add(remove);JPanel questionEditor=new JPanel(new BorderLayout(AppTheme.S,AppTheme.S));questionEditor.setOpaque(false);questionEditor.add(editor);questionEditor.add(editActions,BorderLayout.SOUTH);
        questions.setCellRenderer(new QuestionRenderer());JScrollPane questionList=new JScrollPane(questions);questionList.setPreferredSize(new Dimension(280,350));JPanel listPane=new JPanel(new BorderLayout(AppTheme.S,AppTheme.S));listPane.setOpaque(false);listPane.add(label("Danh sách câu · 0",AppTheme.BODY,"duelText"),BorderLayout.NORTH);listPane.add(questionList);JLabel count=(JLabel)listPane.getComponent(0);
        JPanel west=new JPanel(new BorderLayout(AppTheme.S,AppTheme.S));west.setOpaque(false);west.add(listPane);west.add(label("TXT: QUESTION:, A:, B:, C:, D:, ANS: A,C",AppTheme.CAPTION,"duelMuted"),BorderLayout.SOUTH);
        JSplitPane split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,west,questionEditor);split.setResizeWeight(.34);split.setBorder(null);
        JPanel content=new JPanel(new BorderLayout(AppTheme.M,AppTheme.M));content.setOpaque(false);content.add(meta,BorderLayout.NORTH);content.add(split,BorderLayout.CENTER);content.add(validation,BorderLayout.SOUTH);validation.putClientProperty("duel.validation",true);add(content,BorderLayout.CENTER);
        add.addActionListener(e->{if(saveQuestion()){count.setText("Danh sách câu · "+values.size());}});remove.addActionListener(e->{int index=questions.getSelectedIndex();if(index>=0){values.remove(index);model.remove(index);editing=-1;clearQuestion();count.setText("Danh sách câu · "+values.size());}});
        questions.addListSelectionListener(e->{if(!e.getValueIsAdjusting()&&questions.getSelectedIndex()>=0)loadQuestion(questions.getSelectedIndex());});
    }
    private void field(JPanel parent,String title,Component input){JLabel label=label(title,AppTheme.CAPTION,"duelMuted");JPanel cell=new JPanel(new BorderLayout(0,AppTheme.XS));cell.setOpaque(false);cell.add(label,BorderLayout.NORTH);cell.add(input);parent.add(cell);}
    private JPanel grid(int columns){JPanel panel=new JPanel(new GridLayout(1,columns,AppTheme.M,AppTheme.S));panel.setOpaque(false);return panel;}
    private boolean saveQuestion(){
        String q=prompt.getText().strip();Map<String,String> options=new LinkedHashMap<>();Set<String> keys=new TreeSet<>();String[] labels={"A","B","C","D"};
        if(q.isEmpty()){validation.setText("Nhập nội dung câu hỏi trước khi thêm.");return false;}for(int i=0;i<4;i++){String text=optionFields[i].getText().strip();if(text.isEmpty()){validation.setText("Câu hỏi phải có đủ nội dung cho A, B, C và D.");return false;}options.put(labels[i],text);if(correct[i].isSelected())keys.add(labels[i]);}
        if(keys.isEmpty()){validation.setText("Chọn ít nhất một đáp án đúng.");return false;}QuestionInput value=new QuestionInput(q,Map.copyOf(options),Set.copyOf(keys));
        if(editing>=0){values.set(editing,value);model.set(editing,caption(value,editing));}else{editing=values.size();values.add(value);model.addElement(caption(value,editing));questions.setSelectedIndex(editing);}validation.setText("Đã có "+values.size()+" câu.");return true;
    }
    private void addInitial(QuestionInput question){values.add(question);model.addElement(caption(question,values.size()-1));}
    private static String caption(QuestionInput q,int index){return "Câu "+(index+1)+" · "+q.prompt();}
    private void loadQuestion(int index){editing=index;QuestionInput q=values.get(index);prompt.setText(q.prompt());String[] keys={"A","B","C","D"};for(int i=0;i<4;i++){optionFields[i].setText(q.options().get(keys[i]));correct[i].setSelected(q.correctOptions().contains(keys[i]));}validation.setText("Đang sửa câu "+(index+1)+".");}
    private void clearQuestion(){prompt.setText("");for(int i=0;i<4;i++){optionFields[i].setText("");correct[i].setSelected(false);}validation.setText("Tối thiểu 11 câu. Có thể chọn nhiều đáp án đúng.");}
    private void finish(){
        String subjectText=subject.getText().strip(),titleText=title.getText().strip(),descriptionText=description.getText().strip();
        if(subjectText.isEmpty()||subjectText.length()>80){validation.setText("Nhập phân loại môn học, tối đa 80 ký tự.");return;}if(titleText.isEmpty()||titleText.length()>120){validation.setText("Nhập tên đề, tối đa 120 ký tự.");return;}if(descriptionText.isEmpty()||descriptionText.length()>1000){validation.setText("Nhập mô tả, tối đa 1000 ký tự.");return;}if(values.size()<11||values.size()>100){validation.setText("Cần ít nhất 11 và nhiều nhất 100 câu; hiện có "+values.size()+".");return;}if(!prompt.getText().isBlank()){validation.setText("Câu đang sửa chưa được thêm/cập nhật vào danh sách.");return;}
        String selected=scope.getSelectedIndex()==0&&groupId!=null?"GROUP_BANK":"PUBLIC_BANK";result=new QuizSave(0,"GROUP_BANK".equals(selected)?groupId:null,selected,subjectText,titleText,descriptionText,List.copyOf(values));
    }
    private void refreshTheme(){for(Component c:allComponents(this)){if(c instanceof JTextField f){f.setBackground(AppTheme.color("duelSurface"));f.setForeground(AppTheme.color("duelText"));f.setCaretColor(AppTheme.color("duelAccentBright"));f.setBorder(new CompoundBorder(new LineBorder(AppTheme.color("duelBorder"),1,true),new EmptyBorder(AppTheme.S,AppTheme.M,AppTheme.S,AppTheme.M)));}else if(c instanceof JTextArea a){a.setBackground(AppTheme.color("duelSurface"));a.setForeground(AppTheme.color("duelText"));a.setCaretColor(AppTheme.color("duelAccentBright"));}else if(c instanceof JComboBox<?> box){box.setBackground(AppTheme.color("duelSurface"));box.setForeground(AppTheme.color("duelText"));}else if(c instanceof JCheckBox check){check.setBackground(AppTheme.color("duelCard"));check.setForeground(AppTheme.color("duelText"));}else if(c instanceof JLabel label){label.setForeground(AppTheme.color(Boolean.TRUE.equals(label.getClientProperty("duel.validation"))?"duelMuted":"duelText"));}else if(c instanceof JPanel p){p.setBackground(AppTheme.color("duelBackground"));}else if(c instanceof JViewport viewport){viewport.setBackground(AppTheme.color("duelSurface"));}else if(c instanceof JScrollPane scroll){scroll.setBackground(AppTheme.color("duelSurface"));scroll.setBorder(new LineBorder(AppTheme.color("duelBorder"),1,true));}else if(c instanceof JList<?> list){list.setBackground(AppTheme.color("duelSurface"));list.setForeground(AppTheme.color("duelText"));}} }
    private static List<Component> allComponents(Container root){List<Component> list=new ArrayList<>();for(Component c:root.getComponents()){list.add(c);if(c instanceof Container nested)list.addAll(allComponents(nested));}return list;}
    private static JButton button(String text,String token){JButton b=new JButton(text);b.setBackground(AppTheme.color(token));b.setForeground(AppTheme.color("duelText"));b.setFocusPainted(true);b.setOpaque(true);b.setBorder(new CompoundBorder(new LineBorder(AppTheme.color("duelBorder"),1,true),new EmptyBorder(AppTheme.S,AppTheme.M,AppTheme.S,AppTheme.M)));return b;}
    private static JLabel label(String text,int size,String token){JLabel l=new JLabel(text);l.setFont(AppTheme.font(size));l.setForeground(AppTheme.color(token));return l;}
    private final class QuestionRenderer extends DefaultListCellRenderer{@Override public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus){JLabel c=(JLabel)super.getListCellRendererComponent(list,value,index,selected,focus);c.setOpaque(true);c.setBackground(AppTheme.color(selected?"duelRaised":"duelSurface"));c.setForeground(AppTheme.color("duelText"));c.setBorder(new EmptyBorder(AppTheme.S,AppTheme.S,AppTheme.S,AppTheme.S));return c;}}
}
