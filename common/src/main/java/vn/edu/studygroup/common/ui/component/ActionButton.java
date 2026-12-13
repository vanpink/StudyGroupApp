package vn.edu.studygroup.common.ui.component;

import com.formdev.flatlaf.util.Animator;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import vn.edu.studygroup.common.ui.theme.DesktopStyles;

import javax.swing.JButton;
import java.awt.*;

/** Adds a short hover underline while FlatLaf keeps ownership of focus and pressed states. */
public class ActionButton extends JButton {
    private final Animator hover;
    private float from, level, target;

    public ActionButton(String label) {
        super(label);
        setRolloverEnabled(true);
        hover = new Animator(DesktopStyles.TRANSITION_MS, fraction -> {
            level = from + (target - from) * fraction;
            repaint();
        });
        getModel().addChangeListener(event -> updateHover());
    }

    private void updateHover() {
        float next = isEnabled() && getModel().isRollover() ? 1f : 0f;
        if (next == target) return;
        hover.cancel();
        target = next;
        if (isShowing() && isEnabled() && Animator.useAnimation()) {
            from = level;
            hover.start();
        } else {
            level = target;
            repaint();
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (level <= 0f || !isEnabled() || Boolean.TRUE.equals(getClientProperty("app.activeTab"))) return;
        var g = (Graphics2D)graphics.create();
        try {
            int width = Math.round(Math.min(getWidth() - AppTheme.S, AppTheme.XL) * level);
            g.setColor(getForeground());
            g.setComposite(AlphaComposite.SrcOver.derive(level * 0.7f));
            g.fillRoundRect((getWidth()-width)/2, getHeight()-AppTheme.XS, width,
                    AppTheme.FOCUS_WIDTH, AppTheme.FOCUS_WIDTH, AppTheme.FOCUS_WIDTH);
        } finally {
            g.dispose();
        }
    }

    @Override public void removeNotify() {
        hover.cancel();
        level = target = 0f;
        super.removeNotify();
    }
}
