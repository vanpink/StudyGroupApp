package vn.edu.studygroup.client.ui.view;

import javax.swing.*;
import java.awt.*;

/** Two-panel account window; contains no network calls. */
public final class AuthFrame extends JFrame {
    private final AuthPanel view = new AuthPanel();
    public AuthFrame() {
        super("StudyGroup · Tài khoản");
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setContentPane(view); setSize(1100, 820); setMinimumSize(new Dimension(1000, 740)); setLocationRelativeTo(null);
        getRootPane().setDefaultButton(view.login);
    }
    public AuthPanel view() { return view; }
}
