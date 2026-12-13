package vn.edu.studygroup.client;

import org.junit.jupiter.api.Test;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.AuthPanel;
import vn.edu.studygroup.common.ui.component.PageDeck;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assertions.*;

class DesktopMotionTest {
    @Test void compactAccountFormsKeepPrimaryActionOutsideTheScrollPane() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var view = new AuthPanel();
            view.setSize(980, 600);
            for (boolean registering : new boolean[]{false, true}) {
                view.showForm(registering);
                WorkspaceTest.layout(view);
                JButton action = registering ? view.register : view.login;
                assertNull(SwingUtilities.getAncestorOfClass(JViewport.class, action));
                Rectangle bounds = SwingUtilities.convertRectangle(action.getParent(), action.getBounds(), view);
                assertTrue(bounds.y > 0 && bounds.y + bounds.height <= view.getHeight());
                assertTrue(bounds.height >= AppTheme.CONTROL_HEIGHT);
            }
        });
    }

    @Test void bothPalettesReachNativeSwingControlsAndMenus() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            boolean original = ThemeManager.isDark();
            try {
                for (boolean dark : new boolean[]{true, false}) {
                    ThemeManager.install(dark);
                    assertEquals(AppTheme.color("onSurface",dark),new JTextField().getForeground());
                    assertEquals(AppTheme.color("soft",dark),new JTable().getSelectionBackground());
                    assertEquals(AppTheme.color("surface",dark),new JPopupMenu().getBackground());
                    assertEquals(AppTheme.color("primary",dark),new JProgressBar().getForeground());
                    assertEquals(AppTheme.color("onSurface",dark),ThemeManager.palette().text());
                }
            } finally { ThemeManager.install(original); }
        });
    }

    @Test void visiblePagesAnimateWithoutDelayingInputAndFinishOnHide() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        assumeFalse(!com.formdev.flatlaf.util.Animator.useAnimation());
        SwingUtilities.invokeAndWait(() -> {
            var window=new JFrame();
            var deck=new PageDeck();
            var page=new JPanel();
            page.setBackground(Color.BLUE);
            var action=new JButton("Chọn");
            var clicks=new java.util.concurrent.atomic.AtomicInteger();
            action.addActionListener(event -> clicks.incrementAndGet());
            page.add(action);
            deck.add(new JPanel(),"start");
            deck.add(page,"target");
            try {
                window.setContentPane(deck);
                window.setSize(160,120);
                window.setVisible(true);
                deck.open("target");
                action.doClick(0);
                assertEquals(1,clicks.get());
                assertNotEquals(Color.BLUE.getRGB(),pixel(deck));
                window.setVisible(false);
                assertEquals(Color.BLUE.getRGB(),pixel(deck));
            } finally { window.dispose(); }
        });
    }

    private static int pixel(PageDeck deck) {
        var image=new BufferedImage(deck.getWidth(),deck.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();
        try { deck.paint(g); } finally { g.dispose(); }
        return image.getRGB(image.getWidth()/2,image.getHeight()-5);
    }

    @Test void rapidNavigationActivatesOnlyLastPageAndPreservesItsContent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PageDeck deck=new PageDeck();
            JButton first=new JButton("Một");
            JTextField second=new JTextField("Nội dung chưa gửi");
            deck.add(first,"first");
            deck.add(second,"second");
            deck.open("second");
            deck.open("first");
            deck.open("second");
            deck.open("second");
            assertTrue(second.isVisible());
            assertFalse(first.isVisible());
            assertEquals("Nội dung chưa gửi",second.getText());
        });
    }
}
