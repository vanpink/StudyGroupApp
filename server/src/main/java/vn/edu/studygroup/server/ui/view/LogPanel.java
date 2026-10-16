package vn.edu.studygroup.server.ui.view;

import vn.edu.studygroup.common.ui.component.Ui;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import vn.edu.studygroup.server.ui.log.LogRing;
import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Filtered log viewer; keeps at most the ring's 2000 operational events. */
public final class LogPanel extends JPanel {
    public final JComboBox<String> level=new JComboBox<>(new String[]{"Tất cả","INFO","WARN","ERROR"});
    public final JToggleButton pause=new JToggleButton("Dừng cuộn");
    private final JTextPane text=new JTextPane();
    private final JScrollPane scroll=Ui.scroll(text);
    private List<LogRing.Entry> events=List.of();
    private long clearThrough;
    public LogPanel(){super(new BorderLayout(0,8));putClientProperty("app.background","log");setBackground(AppTheme.color("log"));setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        JPanel bar=Ui.panel(new BorderLayout(8,0));bar.add(Ui.label("Nhật ký trực tiếp",12,"logText"),BorderLayout.WEST);
        JPanel actions=Ui.panel(new FlowLayout(FlowLayout.RIGHT,4,0));actions.add(level);pause.setFont(AppTheme.font(11));actions.add(pause);
        JButton copy=Ui.iconButton("copy","Sao chép nhật ký đang hiển thị"),clear=Ui.iconButton("close","Xóa màn hình (giữ file log)");actions.add(copy);actions.add(clear);bar.add(actions);add(bar,BorderLayout.NORTH);
        text.setEditable(false);text.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));text.setBackground(AppTheme.color("log"));text.setForeground(AppTheme.color("logText"));add(scroll);
        level.addActionListener(e->render());clear.addActionListener(e->{if(!events.isEmpty())clearThrough=events.get(events.size()-1).sequence();render();});
        copy.addActionListener(e->{try{Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text.getText()),null);}catch(IllegalStateException ex){copy.setToolTipText("Clipboard đang bận. Hãy thử lại.");}});
    }
    public void events(List<LogRing.Entry> values){if(events.equals(values))return;events=values;render();}
    private void render(){int old=scroll.getVerticalScrollBar().getValue();StyledDocument doc=text.getStyledDocument();try{doc.remove(0,doc.getLength());
        for(var event:events){if(event.sequence()<=clearThrough||level.getSelectedIndex()!=0&&!event.level().equals(level.getSelectedItem()))continue;
            SimpleAttributeSet attributes=new SimpleAttributeSet();StyleConstants.setForeground(attributes,AppTheme.color(switch(event.level()){case "WARN"->"logWarn";case "ERROR"->"logError";default->"logText";}));
            doc.insertString(doc.getLength(),Instant.ofEpochMilli(event.timestamp()).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))+"  "+event.level()+"  "+event.text()+"\n",attributes);
        }
    }catch(BadLocationException impossible){throw new IllegalStateException(impossible);}
        if(!pause.isSelected())text.setCaretPosition(doc.getLength());else SwingUtilities.invokeLater(()->scroll.getVerticalScrollBar().setValue(old));
    }
}
