package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.dto.MemberDto;
import vn.edu.studygroup.common.ui.component.Ui;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Resource form fields and local feedback, with network submission left to the controller. */
public final class LearningForms {
    private LearningForms(){}
    public static final class ScheduleForm extends JPanel {
        final JTextField title=new JTextField(),location=new JTextField();
        final JTextArea notes=new JTextArea(3,30);
        final JSpinner start=time(),end=time();
        final JLabel error=Ui.label(" ",AppTheme.CAPTION,"danger");
        public ScheduleForm(Schedule value){
            super(new GridLayout(0,1,0,AppTheme.S));Ui.textInput(notes);Ui.input(title,"Ví dụ: Ôn tập chương TCP","calendar");Ui.input(location,"Phòng học hoặc đường dẫn buổi học","link");
            field(this,"Tên buổi học",title);field(this,"Bắt đầu",start);field(this,"Kết thúc",end);field(this,"Địa điểm / liên kết",location);field(this,"Ghi chú",Ui.scroll(notes));add(error);
            if(value!=null){title.setText(value.title());location.setText(value.location());notes.setText(value.notes());start.setValue(new Date(value.startsAt()));end.setValue(new Date(value.endsAt()));}
            else end.setValue(new Date(System.currentTimeMillis()+3600000));
            setPreferredSize(new Dimension(AppTheme.FORM_WIDTH,AppTheme.FORM_HEIGHT));
        }
        public ScheduleSave value(long group,long id){return new ScheduleSave(group,id,title.getText().strip(),millis(start),millis(end),location.getText().strip(),notes.getText().strip());}
        public boolean valid(){try{start.commitEdit();end.commitEdit();}catch(java.text.ParseException e){error.setText("Ngày giờ không hợp lệ.");return false;}
            String issue=title.getText().isBlank()||title.getText().length()>120?"Tên buổi học cần 1–120 ký tự.":millis(end)<=millis(start)?"Kết thúc phải sau bắt đầu.":location.getText().length()>300||notes.getText().length()>1000?"Địa điểm hoặc ghi chú quá dài.":null;error.setText(issue==null?" ":issue);return issue==null;}
    }
    public static final class TaskForm extends JPanel {
        final JTextField title=new JTextField();
        final JTextArea description=new JTextArea(3,30);
        final JSpinner due=time();
        final JComboBox<LearningPanel.Person> person=new JComboBox<>();
        final JComboBox<String> state=new JComboBox<>(new String[]{"Cần làm","Đang làm","Xong"});
        final JLabel error=Ui.label(" ",AppTheme.CAPTION,"danger");
        public TaskForm(Task value,List<MemberDto> members){
            super(new GridLayout(0,1,0,AppTheme.S));Ui.textInput(description);Ui.input(title,"Ví dụ: Hoàn thành bài thực hành","tasks");
            person.addItem(new LearningPanel.Person(null,"Chưa giao"));members.forEach(m->person.addItem(new LearningPanel.Person(m.userId(),m.fullName())));
            field(this,"Công việc",title);field(this,"Mô tả",Ui.scroll(description));field(this,"Giao cho",person);field(this,"Hạn nộp",due);field(this,"Trạng thái",state);add(error);
            if(value!=null){title.setText(value.title());description.setText(value.description());due.setValue(new Date(value.dueAt()));state.setSelectedIndex(value.status().ordinal());for(int i=0;i<person.getItemCount();i++)if(Objects.equals(person.getItemAt(i).id(),value.assigneeId()))person.setSelectedIndex(i);}
            else due.setValue(new Date(System.currentTimeMillis()+86400000));setPreferredSize(new Dimension(AppTheme.FORM_WIDTH,AppTheme.FORM_HEIGHT));
        }
        public TaskSave value(long group,long id){return new TaskSave(group,id,title.getText().strip(),description.getText().strip(),((LearningPanel.Person)person.getSelectedItem()).id(),millis(due),TaskStatus.values()[state.getSelectedIndex()]);}
        public boolean valid(){try{due.commitEdit();}catch(java.text.ParseException e){error.setText("Hạn nộp không hợp lệ.");return false;}
            String issue=title.getText().isBlank()||title.getText().length()>120?"Tên công việc cần 1–120 ký tự.":description.getText().length()>1000?"Mô tả tối đa 1000 ký tự.":null;error.setText(issue==null?" ":issue);return issue==null;}
    }
    private static void field(JPanel panel,String label,JComponent value){JLabel caption=Ui.label(label,AppTheme.CAPTION,"muted");caption.setLabelFor(value);panel.add(caption);panel.add(value);}
    private static JSpinner time(){JSpinner s=new JSpinner(new SpinnerDateModel());s.setEditor(new JSpinner.DateEditor(s,"dd/MM/yyyy HH:mm"));return s;}
    private static long millis(JSpinner s){return ((Date)s.getValue()).getTime();}
}
