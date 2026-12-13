package vn.edu.studygroup.common.ui.theme;

import com.formdev.flatlaf.FlatLaf;
import java.awt.*;

/** Desktop-only design tokens. Does not change the approved authentication theme. */
public final class AppTheme {
    private AppTheme() { }
    public static final int XS=4, S=8, M=12, L=16, XL=24, XXL=32;
    public static final int CONTROL_RADIUS=8, CARD_RADIUS=12;
    public static boolean dark() { return FlatLaf.isLafDark(); }
    public static Color color(String token) { return color(token, dark()); }
    private static final java.util.Properties LIGHT=load("StudyGroupLight.properties"), DARK=load("StudyGroupDark.properties");
    private static java.util.Properties load(String file){
        java.util.Properties p=new java.util.Properties();
        try(var input=AppTheme.class.getResourceAsStream("/theme/"+file)){
            if(input==null)throw new IllegalStateException("Missing desktop theme: "+file);
            p.load(input);return p;
        }catch(java.io.IOException failure){throw new ExceptionInInitializerError(failure);}
    }
    public static Color color(String token, boolean dark) {
        String key=switch(token){case "text"->"onSurface";case "alt"->"background";case "other"->"surface";case "mine"->"primary";default->token;};
        String value=(dark?DARK:LIGHT).getProperty("StudyGroup."+key);
        if(value==null)throw new IllegalArgumentException("Unknown theme token: "+token);
        return Color.decode(value);
    }
    public static final String FONT_FAMILY="Segoe UI";
    public static final int CAPTION=12, SMALL=13, BODY=14, SUBTITLE=16, TITLE=20;
    public static final int HAIRLINE=1, FOCUS_WIDTH=2, CONTROL_HEIGHT=32, ICON_SIZE=16, AVATAR_SIZE=24;
    public static final int NOTIFICATION_ICON_SIZE=22, NOTIFICATION_BADGE_OFFSET=15, NOTIFICATION_BADGE_DIAMETER=6;
    public static final int DUEL_COMPACT_BREAKPOINT=760, DUEL_FILTER_COMPACT_WIDTH=112;
    public static final int GROUP_ROW=56, CONVERSATION_ROW=48, MEMBER_ROW=48, RESOURCE_ROW=56, NOTIFICATION_ROW=64;
    public static final int RAIL_WIDTH=48, CONTEXT_WIDTH=176, CONTEXT_MIN_WIDTH=144, MEMBERS_WIDTH=176;
    public static final int WORKSPACE_MIN_WIDTH=552, MEMBER_BREAKPOINT=1100, HEADER_HEIGHT=48, STATUS_HEIGHT=24;
    public static final int FIELD_WIDTH=144, FORM_WIDTH=440, FORM_HEIGHT=450, GROUP_FORM_WIDTH=384, GROUP_FORM_HEIGHT=280;
    public static final int INBOX_WIDTH=500, INBOX_HEIGHT=340, TABLE_NAME_WIDTH=232;
    public static final int COMPOSER_MIN_HEIGHT=40, COMPOSER_MAX_HEIGHT=112, TEXT_LINE_HEIGHT=20;
    public static final int MESSAGE_MIN_WIDTH=136, MESSAGE_MAX_WIDTH=440, MESSAGE_LIST_MIN_WIDTH=200, MESSAGE_GUTTER=88;
    public static final int LIST_SCROLL_STEP=24, BOTTOM_TOLERANCE=35, CONTEXT_HEIGHT=400, BADGE_WIDTH=64;
    public static final int LEGACY_WINDOW_WIDTH=960, LEGACY_WINDOW_HEIGHT=704, LEGACY_SIDEBAR_WIDTH=264, LEGACY_COURSE_ROW=96;
    public static final int ACCOUNT_WIDTH=760, ACCOUNT_HEIGHT=464, ACCOUNT_MIN_WIDTH=704, ACCOUNT_MIN_HEIGHT=432;
    public static final int LEGACY_INITIAL_WIDTH=1120, LEGACY_INITIAL_HEIGHT=760, HISTORY_WIDTH=640;
    public static final int LEGACY_ACTION_WIDTH=80, LEGACY_FORM_HEIGHT=224, LEGACY_DETAIL_HEIGHT=304;
    public static Font font(int requestedSize) {
        int size=requestedSize<=CAPTION?CAPTION:requestedSize==SMALL?SMALL:requestedSize<=BODY?BODY:requestedSize<=SUBTITLE?SUBTITLE:TITLE;
        return new Font(FONT_FAMILY,Font.PLAIN,size);
    }
    /** Fits the usable monitor area, including Windows taskbar and display scaling. */
    public static void sizeWindow(Window window) {
        Rectangle bounds = window.getGraphicsConfiguration().getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(window.getGraphicsConfiguration());
        int width = bounds.width-insets.left-insets.right, height=bounds.height-insets.top-insets.bottom;
        window.setMinimumSize(new Dimension(Math.min(1000,width), Math.min(640,height)));
        window.setSize(Math.min(1280,width), Math.min(800,height));
        window.setLocation(bounds.x+insets.left+(width-window.getWidth())/2, bounds.y+insets.top+(height-window.getHeight())/2);
    }
}
