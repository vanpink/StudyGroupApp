package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.dto.UserDto;
import vn.edu.studygroup.common.ui.component.PageDeck;
import javax.swing.*;
import java.awt.*;

/** Group/chat window; its controller owns requests and lifecycle. */
public final class MainFrame extends JFrame {
    private final MainPanel view;
    public MainFrame(UserDto user) {
        super("StudyGroup · Nhóm học"); view = new MainPanel(user); setContentPane(PageDeck.windowContent(view));
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        vn.edu.studygroup.common.ui.theme.AppTheme.sizeWindow(this);
    }
    public MainPanel view() { return view; }
}
