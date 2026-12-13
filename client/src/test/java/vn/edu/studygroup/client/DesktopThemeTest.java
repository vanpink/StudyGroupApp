package vn.edu.studygroup.client;

import com.formdev.flatlaf.FlatPropertiesLaf;
import org.junit.jupiter.api.Test;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import vn.edu.studygroup.common.ui.component.Ui;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import javax.swing.*;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

/** Token files stay valid FlatLaf themes; typography includes Vietnamese glyphs. */
class DesktopThemeTest {
    @Test void propertyFilesAreFlatLafCompatible()throws Exception{
        for(String theme:new String[]{"Light","Dark"})try(var input=AppTheme.class.getResourceAsStream("/theme/StudyGroup"+theme+".properties")){
            assertNotNull(input);var defaults=new FlatPropertiesLaf("StudyGroup "+theme,input).getDefaults();
            assertEquals(AppTheme.color("onSurface",theme.equals("Dark")),defaults.getColor("StudyGroup.onSurface"));
        }
    }
    @Test void fixedTypeScaleSupportsVietnamese(){
        String sample="Tiếng Việt: Nguyễn, Trường, Đăng nhập, Lịch học, Công việc, Ắ ằ ễ ộ ự Đ đ";
        for(int size:new int[]{12,13,14,16,20}){
            var font=AppTheme.font(size);assertEquals(size,font.getSize());assertEquals(AppTheme.FONT_FAMILY,font.getName());
            assertEquals(-1,font.canDisplayUpTo(sample),"Missing Vietnamese glyph at "+size);
        }
    }
    @Test void controlsDefineFocusHoverPressedAndDisabledStates()throws Exception{
        SwingUtilities.invokeAndWait(()->{ThemeManager.install(false);for(String variant:new String[]{"primary","secondary","danger","ghost","nav"}){
            JButton button=Ui.button("Kiểm tra",null,variant);
            Map<?,?> style=(Map<?,?>)button.getClientProperty("FlatLaf.style");
            for(String key:new String[]{"hoverBackground","pressedBackground","disabledBackground","disabledText"})assertNotNull(style.get(key));
            assertEquals(1,UIManager.getInt("Component.focusWidth"));assertNotNull(UIManager.getColor("Component.focusColor"));assertTrue(button.isFocusable());
        }});
    }
}
