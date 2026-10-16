package vn.edu.studygroup.server.ui.view;

import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;

/** Desktop server window; lifecycle belongs to ServerController. */
public final class ServerFrame extends JFrame {
    private final ServerPanel view=new ServerPanel();
    public ServerFrame(){super("StudyGroup · Server");setContentPane(view);setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);AppTheme.sizeWindow(this);}
    public ServerPanel view(){return view;}
}
