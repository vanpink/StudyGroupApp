package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.ui.theme.AppTheme;
import vn.edu.studygroup.common.ui.component.PageDeck;
import javax.swing.*;

/** Two-panel account window; contains no network calls. */
public final class AuthFrame extends JFrame {
    private final AuthPanel view = new AuthPanel();
    public AuthFrame() {
        super("StudyGroup · Tài khoản");
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setContentPane(PageDeck.windowContent(view)); AppTheme.sizeWindow(this);
        getRootPane().setDefaultButton(view.login);
    }
    public AuthPanel view() { return view; }
}
