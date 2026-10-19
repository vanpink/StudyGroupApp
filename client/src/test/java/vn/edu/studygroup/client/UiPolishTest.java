package vn.edu.studygroup.client;

import org.junit.jupiter.api.Test;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.MainPanel;
import javax.swing.*;
import java.awt.*;
import static org.junit.jupiter.api.Assertions.*;

/** Regression coverage for selection-dependent controls and readable member guidance. */
class UiPolishTest {
    @Test void sixShortcutsMatchNavigationAndNoWeaknessTabRemains()throws Exception{
        SwingUtilities.invokeAndWait(()->{
            MainPanel p=new MainPanel(PolishPreview.USER);
            try{
                assertNull(p.shell.workspaceTabs().get("chart"));assertEquals(6,p.shell.workspaceTabs().all().size());
                String[] ids={"chat","calendar","tasks","files","notes","duel"};
                for(int i=0;i<ids.length;i++){
                    Object action=p.shell.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke("ctrl "+(i+1)));
                    assertNotNull(action);p.shell.getActionMap().get(action).actionPerformed(null);assertEquals(ids[i],p.shell.selectedTab());
                }
                assertNull(p.shell.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke("ctrl 7")));
            }finally{p.shell.close();}
        });
    }
    @Test void statusContainsNoProtocolOrLatencyAndOfflinePingCannotOverrideIt()throws Exception{
        SwingUtilities.invokeAndWait(()->{
            MainPanel p=new MainPanel(PolishPreview.USER);
            try{
                JLabel status=(JLabel)find(p,"connectionStatus");assertNotNull(status);
                p.shell.latency(1);assertEquals("Đã kết nối",status.getText());
                p.shell.connectionChanged(false);p.shell.latency(1);assertEquals("Đang kết nối lại",status.getText());
                p.shell.connectionChanged(true);assertEquals("Đã kết nối",status.getText());
                assertTrue(p.composer.getFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS).contains(KeyStroke.getKeyStroke("TAB")));
            }finally{p.shell.close();}
        });
    }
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
