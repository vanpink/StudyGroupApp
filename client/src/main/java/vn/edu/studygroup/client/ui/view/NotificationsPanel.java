package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.dto.LearningData.Notification;
import vn.edu.studygroup.common.ui.component.Ui;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import java.awt.*;

/** Persisted inbox presentation; listeners are supplied by NotificationsController. */
public final class NotificationsPanel extends JPanel {
    public final DefaultListModel<Notification> model=new DefaultListModel<>();
    public final JList<Notification> list=new JList<>(model);
    public final JButton read=Ui.button("Đánh dấu đã đọc",null,"primary"),more=Ui.button("Xem thêm",null,"secondary");
    public final JLabel status=Ui.label("Đang tải thông báo…",AppTheme.CAPTION,"muted");
    public NotificationsPanel(){
        super(new BorderLayout(0,AppTheme.M));setOpaque(false);setPreferredSize(new Dimension(AppTheme.INBOX_WIDTH,AppTheme.INBOX_HEIGHT));
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);list.setFixedCellHeight(AppTheme.NOTIFICATION_ROW);
        list.setCellRenderer((items,value,index,selected,focus)->{
            JPanel row=Ui.surface(new BorderLayout(AppTheme.S,AppTheme.XS),selected?"soft":"surface",AppTheme.S);
            JLabel title=Ui.label("",AppTheme.CAPTION,value.readAt()==null?"text":"muted");title.setText(value.title());title.setToolTipText(" "+value.title());
            row.add(title);row.add(Ui.label(LearningPanel.format(value.createdAt())+(value.readAt()==null?" · Chưa đọc":" · Đã đọc"),AppTheme.CAPTION,"muted"),BorderLayout.SOUTH);return row;
        });
        add(status,BorderLayout.NORTH);add(Ui.scroll(list));JPanel actions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,AppTheme.S,0));actions.add(read);actions.add(more);add(actions,BorderLayout.SOUTH);
    }
}
