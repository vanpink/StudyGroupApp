package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.dto.LearningData.Notification;
import vn.edu.studygroup.common.ui.component.Ui;
import javax.swing.*;
import java.awt.*;

/** Persisted inbox presentation; listeners are supplied by NotificationsController. */
public final class NotificationsPanel extends JPanel {
    public final DefaultListModel<Notification> model=new DefaultListModel<>();
    public final JList<Notification> list=new JList<>(model);
    public final JButton read=Ui.button("Đánh dấu đã đọc",null,"primary"),more=Ui.button("Xem thêm",null,"secondary");
    public final JLabel status=Ui.label("Đang tải thông báo…",12,"muted");
    public NotificationsPanel(){
        super(new BorderLayout(0,12));setOpaque(false);setPreferredSize(new Dimension(500,340));
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);list.setFixedCellHeight(64);
        list.setCellRenderer((items,value,index,selected,focus)->{
            JPanel row=Ui.surface(new BorderLayout(8,4),selected?"soft":"surface",8);
            JLabel title=Ui.label("",12,value.readAt()==null?"text":"muted");title.setText(value.title());title.setToolTipText(" "+value.title());
            row.add(title);row.add(Ui.label(LearningPanel.format(value.createdAt())+(value.readAt()==null?" · Chưa đọc":" · Đã đọc"),11,"muted"),BorderLayout.SOUTH);return row;
        });
        add(status,BorderLayout.NORTH);add(Ui.scroll(list));JPanel actions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,8,0));actions.add(read);actions.add(more);add(actions,BorderLayout.SOUTH);
    }
}
