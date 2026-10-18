package vn.edu.studygroup.client;

import org.junit.jupiter.api.Test;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.MainPanel;
import javax.swing.*;
import java.awt.*;
import static org.junit.jupiter.api.Assertions.*;

/** Regression coverage for selection-dependent controls and readable member guidance. */
class UiPolishTest {
    @Test void groupActionsDoNotFollowDirectConversationState()throws Exception{
        SwingUtilities.invokeAndWait(()->{
            ThemeManager.install(false);MainPanel p=new MainPanel(PolishPreview.USER);
            try{
                assertFalse(p.settings.isEnabled());assertFalse(p.shell.toggleMembers.isEnabled());
                assertTrue(p.settings.getToolTipText().contains("Chọn nhóm"));
                p.setConversationEnabled(true);assertFalse(p.settings.isEnabled());
                p.shell.groupChanged(1L);assertTrue(p.settings.isEnabled());assertTrue(p.shell.toggleMembers.isEnabled());
                p.shell.groupControls(true,false);assertFalse(p.settings.isEnabled());
                p.shell.groupChanged(null);assertFalse(p.settings.isEnabled());assertFalse(p.shell.toggleMembers.isEnabled());
            }finally{p.shell.close();}
        });
    }
    @Test void memberHintWrapsWithoutEllipsis()throws Exception{
        SwingUtilities.invokeAndWait(()->{
            ThemeManager.install(false);MainPanel p=new MainPanel(PolishPreview.USER);
            try{
                p.setSize(1280,680);WorkspaceTest.layout(p);
                JTextArea hint=(JTextArea)find(p,"memberHint");assertNotNull(hint);
                assertTrue(hint.getLineWrap());assertTrue(hint.getWrapStyleWord());assertFalse(hint.isEditable());
                assertEquals("Chọn nhóm để xem thành viên",hint.getText());
                assertTrue(hint.getHeight()>=hint.getFontMetrics(hint.getFont()).getHeight()*2);
                assertTrue(hint.getWidth()>0);
            }finally{p.shell.close();}
        });
    }
    static Component find(Container root,String name){for(Component c:root.getComponents()){if(name.equals(c.getName()))return c;if(c instanceof Container nested){Component found=find(nested,name);if(found!=null)return found;}}return null;}
}
