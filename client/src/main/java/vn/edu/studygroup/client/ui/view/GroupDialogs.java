package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.dto.GroupDto;
import vn.edu.studygroup.common.ui.component.*;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import java.awt.*;

/** Production group forms, also rendered by the visual review harness. */
public final class GroupDialogs {
    private GroupDialogs() { }
    public static String editMessage(Component owner,String current){
        JTextArea input=new JTextArea(current,4,30);Ui.textInput(input);
        return Dialogs.show(owner,"Sửa tin nhắn",Ui.scroll(input),"Lưu",false,()->!input.getText().isBlank())?input.getText():null;
    }
    public static String pickMember(Component owner,String[] choices){
        JComboBox<String> select=new JComboBox<>(choices);
        return Dialogs.show(owner,"Chọn thành viên",select,"Tiếp tục",false,()->select.getSelectedItem()!=null)?(String)select.getSelectedItem():null;
    }
    public static final class Form extends JPanel {
        public final JTextField name=new JTextField(),code=new JTextField();
        public final JTextArea description=new JTextArea(3,25);
        private final JLabel error=Ui.label(" ",AppTheme.CAPTION,"danger");
        public Form(GroupDto group){super(new BorderLayout(0,AppTheme.M));setOpaque(false);JPanel fields=Ui.panel(new GridLayout(0,1,0,AppTheme.S));
            Ui.input(name,"Ví dụ: Lập trình mạng – N01","users");Ui.input(code,"Mã học phần (không bắt buộc)",null);
            fields.add(Ui.label("Tên nhóm · 3–50 ký tự",AppTheme.CAPTION,"text"));fields.add(name);fields.add(Ui.label("Mã học phần",AppTheme.CAPTION,"text"));fields.add(code);fields.add(Ui.label("Mô tả · tối đa 300 ký tự",AppTheme.CAPTION,"text"));add(fields,BorderLayout.NORTH);
            Ui.textInput(description);description.setLineWrap(true);description.setWrapStyleWord(true);add(new JScrollPane(description));add(error,BorderLayout.SOUTH);setPreferredSize(new Dimension(AppTheme.GROUP_FORM_WIDTH,AppTheme.GROUP_FORM_HEIGHT));
            if(group!=null){name.setText(group.name());code.setText(group.courseCode());description.setText(group.description());}
        }
        public boolean valid(){boolean valid=name.getText().strip().length()>=3&&name.getText().strip().length()<=50&&code.getText().strip().length()<=40&&description.getText().strip().length()<=300;error.setText(valid?" ":"Kiểm tra độ dài tên, mã học phần và mô tả.");return valid;}
        public MainPanel.GroupForm value(){return new MainPanel.GroupForm(name.getText().strip(),description.getText().strip(),code.getText().isBlank()?null:code.getText().strip());}
    }
    public static final class Join extends JPanel {
        public final JTextField code=new JTextField();private final JLabel error=Ui.label(" ",AppTheme.CAPTION,"danger");
        public Join(){super(new GridLayout(0,1,0,AppTheme.M));setOpaque(false);add(Ui.label("Nhập mã mời gồm 8 ký tự do chủ nhóm chia sẻ.",AppTheme.CAPTION,"muted"));Ui.input(code,"Mã mời","join");add(code);add(error);}
        public boolean valid(){boolean valid=code.getText().strip().toUpperCase(java.util.Locale.ROOT).matches("[A-HJ-NP-Z2-9]{8}");error.setText(valid?" ":"Mã mời cần đủ 8 ký tự hợp lệ.");return valid;}
    }
    public static MainPanel.GroupForm group(Component owner,GroupDto group){Form form=new Form(group);SwingUtilities.invokeLater(form.name::requestFocusInWindow);return Dialogs.show(owner,group==null?"Tạo nhóm":"Chỉnh sửa nhóm",form,group==null?"Tạo nhóm":"Lưu thay đổi",false,form::valid)?form.value():null;}
    public static String join(Component owner){Join form=new Join();SwingUtilities.invokeLater(form.code::requestFocusInWindow);return Dialogs.show(owner,"Tham gia bằng mã",form,"Tham gia",false,form::valid)?form.code.getText():null;}
    public static JPanel settings(String invite,boolean owner){return settings(invite,owner,null);}
    public static JPanel settings(String invite,boolean owner,JPopupMenu menu){
        JPanel body=Ui.panel(new BorderLayout(0,AppTheme.L)),info=Ui.panel(new GridLayout(0,1,0,AppTheme.M));info.add(Ui.label("Mã mời: "+invite,AppTheme.TITLE,"text"));info.add(Ui.label(owner?"Bạn là chủ nhóm · Quản lý thành viên và mã mời.":"Dùng mã này để mời thành viên tham gia nhóm",AppTheme.CAPTION,"muted"));body.add(info,BorderLayout.NORTH);
        JPanel actions=Ui.panel(new GridLayout(0,2,AppTheme.S,AppTheme.S));
        if(menu==null){menu=new JPopupMenu();for(String label:owner?new String[]{"Xem mã mời","Đổi tên / mô tả","Tạo mã mời mới","Chuyển quyền chủ nhóm","Mời thành viên rời nhóm","Lưu trữ nhóm","Xóa nhóm","Rời nhóm"}:new String[]{"Xem mã mời","Rời nhóm"})menu.add(new JMenuItem(label));}
        for(Component c:menu.getComponents())if(c instanceof JMenuItem item){boolean danger=item.getText().equals("Xóa nhóm")||item.getText().equals("Rời nhóm");JButton button=Ui.button(item.getText(),null,danger?"danger":"secondary");button.addActionListener(e->{Window window=SwingUtilities.getWindowAncestor(body);if(window instanceof JDialog)window.dispose();item.doClick();});actions.add(button);}body.add(actions);return body;
    }
    public static void showSettings(Component owner,GroupDto group,boolean isOwner,JPopupMenu menu){Dialogs.show(owner,"Cài đặt nhóm",settings(group.inviteCode(),isOwner,menu),"Xong",false,()->true);}
}
