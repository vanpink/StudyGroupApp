package vn.edu.studygroup.client.bootstrap;

import vn.edu.studygroup.client.ui.view.ClientFrame;
import vn.edu.studygroup.client.ui.Style;
import javax.swing.SwingUtilities;

public class ClientApplication {
    public static void main(String[] args) {
        // Tạo giao diện trên luồng xử lý sự kiện của Swing.
        SwingUtilities.invokeLater(() -> {
            Style.install();
            new ClientFrame().setVisible(true);
        });
    }
}
