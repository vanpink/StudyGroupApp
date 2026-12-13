package vn.edu.studygroup.server.ui.view;

import vn.edu.studygroup.common.ui.theme.AppTheme;
import vn.edu.studygroup.common.ui.component.PageDeck;
import javax.swing.*;

/** Desktop server window; lifecycle belongs to ServerController. */
public final class ServerFrame extends JFrame {
    private final ServerPanel view=new ServerPanel();
    public ServerFrame(){super("StudyGroup · Server");setContentPane(PageDeck.windowContent(view));setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);AppTheme.sizeWindow(this);}
    public ServerPanel view(){return view;}
}
