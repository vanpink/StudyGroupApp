package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.common.dto.UserDto;
import javax.swing.*;
import java.awt.*;

/** Group/chat window; its controller owns requests and lifecycle. */
public final class MainFrame extends JFrame {
    private final MainPanel view;
    public MainFrame(UserDto user) {
        super("StudyGroup · Nhóm học"); view = new MainPanel(user); setContentPane(view);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setSize(1320, 820); setMinimumSize(new Dimension(1100, 680)); setLocationRelativeTo(null);
    }
    public MainPanel view() { return view; }
}
