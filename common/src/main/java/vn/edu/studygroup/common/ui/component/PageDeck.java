package vn.edu.studygroup.common.ui.component;

import com.formdev.flatlaf.util.Animator;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import vn.edu.studygroup.common.ui.theme.DesktopStyles;

import javax.swing.JPanel;
import java.awt.*;
import java.awt.event.HierarchyEvent;

/** Switches the live card immediately and animates its paint only. Confined to the EDT. */
public final class PageDeck extends JPanel {
    private final CardLayout cards;
    private float progress = 1f;
    private final Animator entrance;

    public PageDeck() { this(false); }

    /** Animate an entire window or dialog once it becomes visible. */
    public static JPanel windowContent(Component content) {
        var deck = new PageDeck(true);
        deck.setOpaque(true);
        deck.add(content, "content");
        return deck;
    }

    private PageDeck(boolean animateOpening) {
        super(new CardLayout());
        cards = (CardLayout)getLayout();
        setOpaque(false);
        entrance = new Animator(DesktopStyles.TRANSITION_MS, fraction -> {
            progress = 1f - (1f - fraction) * (1f - fraction);
            repaint();
        });
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
            if (!isShowing()) finishTransition();
            else if (animateOpening) startTransition();
        });
    }

    public void open(String name) {
        Component previous = visibleCard();
        cards.show(this, name);
        if (previous == visibleCard()) return;
        finishTransition();
        if (previous != null && isShowing()) startTransition();
    }

    private void startTransition() {
        if (!Animator.useAnimation()) return;
        progress = 0f;
        entrance.restart();
    }

    private Component visibleCard() {
        for (Component child : getComponents()) if (child.isVisible()) return child;
        return null;
    }

    private void finishTransition() {
        entrance.cancel();
        progress = 1f;
        repaint();
    }

    @Override protected void paintChildren(Graphics graphics) {
        if (progress >= 1f || isPaintingForPrint()) {
            super.paintChildren(graphics);
            return;
        }
        var g = (Graphics2D)graphics.create();
        try {
            g.setComposite(AlphaComposite.SrcOver.derive(0.72f + 0.28f * progress));
            g.translate(0, Math.round((1f - progress) * AppTheme.XS));
            super.paintChildren(g);
        } finally {
            g.dispose();
        }
    }
}
