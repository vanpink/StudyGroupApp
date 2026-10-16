package vn.edu.studygroup.client;

import org.junit.jupiter.api.Test;
import vn.edu.studygroup.client.ui.workspace.*;
import vn.edu.studygroup.client.ui.view.*;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.common.dto.UserDto;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import java.awt.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class WorkspaceTest {
    @Test void registrySupportsNewTabAndLifecycleWithoutShellChanges() throws Exception {
        SwingUtilities.invokeAndWait(()->{WorkspaceTabs tabs=new WorkspaceTabs(new JPanel());AtomicInteger events=new AtomicInteger();WorkspaceTab extra=new WorkspaceTab(){public String id(){return "extension";}public String title(){return "Extension";}public String icon(){return "notes";}public JComponent createView(){return new JPanel();}public void onGroupChanged(Long id){events.incrementAndGet();}public void close(){events.incrementAndGet();}};
            tabs.register(extra);assertEquals(8,tabs.all().size());assertThrows(IllegalArgumentException.class,()->tabs.register(extra));tabs.groupChanged(12L);tabs.close();assertEquals(2,events.get());});
    }
    @Test void shellShortcutsAndComposerStayVisibleAtMinimumSize() throws Exception {
        SwingUtilities.invokeAndWait(()->{ThemeManager.install(false);MainPanel panel=new MainPanel(new UserDto(1,"student","s@example.edu","Sinh viên","1"));panel.setSize(984,600);layout(panel);
            panel.shell.selectTab("calendar");assertEquals("calendar",panel.shell.selectedTab());panel.shell.selectTab("chat");layout(panel);
            Rectangle send=SwingUtilities.convertRectangle(panel.send.getParent(),panel.send.getBounds(),panel);assertTrue(send.y>=0&&send.y+send.height<=panel.getHeight());assertTrue(send.width>=32);assertTrue(panel.search.getHeight()>=32);panel.shell.close();});
    }
    @Test void textTokensMeetContrastInBothThemes(){for(boolean dark:new boolean[]{false,true})for(String[] pair:new String[][]{{"text","surface"},{"muted","surface"},{"text","background"},{"muted","background"},{"onPrimary","primary"},{"onDanger","danger"},{"navText","nav"},{"success","surface"},{"warning","surface"}})assertTrue(contrast(AppTheme.color(pair[0],dark),AppTheme.color(pair[1],dark))>=4.5,pair[0]+"/"+pair[1]+" dark="+dark);}
    private static double contrast(Color a,Color b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    private static double luminance(Color c){double[] rgb={c.getRed()/255d,c.getGreen()/255d,c.getBlue()/255d};for(int i=0;i<3;i++)rgb[i]=rgb[i]<=.04045?rgb[i]/12.92:Math.pow((rgb[i]+.055)/1.055,2.4);return rgb[0]*.2126+rgb[1]*.7152+rgb[2]*.0722;}
    static void layout(Container c){c.doLayout();for(Component child:c.getComponents())if(child instanceof Container nested)layout(nested);}
}
