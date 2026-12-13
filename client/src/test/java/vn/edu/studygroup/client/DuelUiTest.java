package vn.edu.studygroup.client;

import org.junit.jupiter.api.Test;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.DuelPanel;
import vn.edu.studygroup.client.service.QuizDescriptionParser;
import vn.edu.studygroup.common.dto.DuelData.QuizSummary;
import vn.edu.studygroup.common.ui.component.Ui;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import static org.junit.jupiter.api.Assertions.*;

class DuelUiTest {
    @Test void roomActionsRequireAGroupAndBecomeAvailableAfterSelection() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            DuelPanel panel=new DuelPanel();
            for(String subject:new String[]{"Toán 12","Sinh học 12","Hóa học 12"})
                assertTrue(java.util.stream.IntStream.range(0,panel.subject.getItemCount()).mapToObj(panel.subject::getItemAt).anyMatch(subject::equals),subject);
            assertFalse(panel.createRoom.isEnabled());assertFalse(panel.joinRoom.isEnabled());
            panel.groupChanged(9L);assertTrue(panel.joinRoom.isEnabled());assertFalse(panel.createRoom.isEnabled());
            panel.showQuiz(new QuizSummary(1,9L,2,"Người tạo","GROUP_BANK","Java","Đề","Mô tả",11,1));
            assertTrue(panel.createRoom.isEnabled());
            panel.removeNotify();
        });
    }
    @Test void duelSemanticColorsAvoidPureBlackAndWhiteInBothThemes(){
        for(boolean dark:new boolean[]{false,true})for(String token:new String[]{"duelBackground","duelSurface","duelCard","duelRaised","duelText","duelMuted","duelAccent","duelAccentBright","duelGold","duelInfo","duelBorder"}){
            Color color=AppTheme.color(token,dark);assertNotEquals(Color.BLACK,color,token+" black/dark="+dark);assertNotEquals(Color.WHITE,color,token+" white/dark="+dark);
        }
    }
    @Test void quizDescriptionsStripHtmlAndWrapInsideScrollableDetails() throws Exception {
        String source="<html><div style='width:280px'>Nội dung &amp; mô tả<br>tiếp theo</div></html>";
        assertEquals("Nội dung & mô tả\ntiếp theo",QuizDescriptionParser.plainText(source));
        SwingUtilities.invokeAndWait(()->{
            DuelPanel panel=new DuelPanel();
            panel.showQuiz(new QuizSummary(1,9L,2,"Người tạo","GROUP_BANK","Toán 12","Đề kiểm tra",source,11,1));
            assertEquals("Nội dung & mô tả\ntiếp theo",panel.detailsDescription.getText());
            assertTrue(panel.detailsDescription.getLineWrap());assertTrue(panel.detailsDescription.getWrapStyleWord());
            assertNotNull(SwingUtilities.getAncestorOfClass(JScrollPane.class,panel.detailsDescription));
            assertFalse(panel.detailsDescription.getText().contains("<html>"));panel.removeNotify();
        });
    }
    @Test void quizMetadataIsRenderedAsPlainTextInsteadOfSwingHtml() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            DuelPanel panel=new DuelPanel();
            QuizSummary quiz=new QuizSummary(1,9L,2,"<html><b>Người tạo</b></html>","GROUP_BANK","<html><i>Toán 12</i></html>","<html><b>Đề kiểm tra</b></html>","Mô tả",11,1);
            panel.showQuizzes(java.util.List.of(quiz),false);
            JPanel card=(JPanel)panel.quizzes.getCellRenderer().getListCellRendererComponent(panel.quizzes,quiz,0,false,false);
            assertEquals("Đề kiểm tra",((JLabel)card.getComponent(0)).getText());
            panel.showQuiz(quiz);
            assertEquals("Đề kiểm tra",panel.detailsTitle.getText());
            assertEquals("Toán 12 · 11 câu · Kho nhóm · Người tạo",panel.detailsMeta.getText());
            panel.removeNotify();
        });
    }
    @Test void showingTheAlreadyActiveBankDoesNotFadeItToBlank() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            ThemeManager.install(true);
            DuelPanel panel=new DuelPanel();panel.setSize(960,600);
            WorkspaceTest.layout(panel);panel.showCard("bank");WorkspaceTest.layout(panel);
            BufferedImage image=new BufferedImage(panel.getWidth(),panel.getHeight(),BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics=image.createGraphics();panel.paint(graphics);graphics.dispose();
            Color background=AppTheme.color("duelBackground");boolean contentPainted=false;
            for(int y=0;y<image.getHeight()&&!contentPainted;y+=4)for(int x=0;x<image.getWidth();x+=4)
                if(image.getRGB(x,y)!=(background.getRGB()|0xff000000)){contentPainted=true;break;}
            assertTrue(contentPainted,"Duel bank content should remain visible when the active card is selected again");
            panel.removeNotify();
        });
    }
    @Test void compactDuelLayoutKeepsAllRoomActionsAndGivesSearchAFullRow() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            DuelPanel panel=new DuelPanel();panel.setSize(733,500);WorkspaceTest.layout(panel);
            JPanel bank=find(panel,"duelBankView"),filters=find(panel,"duelFilters"),actions=find(panel,"duelGameActions");
            assertNotNull(bank);assertNotNull(filters);assertNotNull(actions);
            assertTrue(filters.getLayout() instanceof java.awt.GridLayout);
            assertEquals("Tạo",panel.createRoom.getText());assertEquals("Vào mã",panel.joinRoom.getText());assertEquals("Xóa",panel.deleteQuiz.getText());
            assertEquals(3,((java.awt.GridLayout)actions.getLayout()).getColumns());
            assertEquals(3,actions.getComponentCount());
            for(java.awt.Component component:actions.getComponents())assertTrue(component.getWidth()>0);
            JTextField subjectEditor=(JTextField)panel.subject.getEditor().getEditorComponent();
            assertEquals(0,subjectEditor.getBorder().getBorderInsets(subjectEditor).top+subjectEditor.getBorder().getBorderInsets(subjectEditor).bottom);
            assertTrue(panel.keyword.getWidth()>200);
            panel.removeNotify();
        });
    }
    private static JPanel find(java.awt.Container parent,String name){
        if(parent instanceof JPanel panel&&name.equals(panel.getName()))return panel;
        for(java.awt.Component component:parent.getComponents())if(component instanceof java.awt.Container nested){JPanel match=find(nested,name);if(match!=null)return match;}
        return null;
    }
    @Test void sharedFlatLafStylesUseSupportedKeysAndKeepRoundedUiDefaults(){
        ThemeManager.install(false);
        JButton button=Ui.button("Kiểm tra",null,"primary");
        JTextField field=new JTextField();Ui.input(field,"Nhập nội dung",null);
        assertFalse(((java.util.Map<?,?>)button.getClientProperty("FlatLaf.style")).containsKey("arc"));
        assertNull(field.getClientProperty("FlatLaf.style"));
        assertEquals(14,UIManager.getInt("Button.arc"));
        assertEquals(14,UIManager.getInt("TextComponent.arc"));
    }
}
