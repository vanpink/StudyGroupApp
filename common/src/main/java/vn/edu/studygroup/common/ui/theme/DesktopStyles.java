package vn.edu.studygroup.common.ui.theme;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatPropertiesLaf;
import com.formdev.flatlaf.extras.FlatAnimatedLafChange;
import com.formdev.flatlaf.util.Animator;
import java.awt.Window;
import java.io.IOException;
import java.util.Arrays;
import java.util.Properties;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;

/** Installs desktop presentation defaults. Only GUI entry points call this class. */
public final class DesktopStyles {
    public static final int TRANSITION_MS = 180;
    private static final Properties BASE = read("StudyGroupControls");
    private static final Properties LIGHT = read("StudyGroupLight");
    private static final Properties DARK = read("StudyGroupDark");
    private DesktopStyles() {}

    private static Properties read(String name) {
        var props = new Properties();
        try (var in = DesktopStyles.class.getResourceAsStream("/theme/" + name + ".properties")) {
            if (in == null) throw new IllegalStateException("Missing desktop theme " + name);
            props.load(in);
            return props;
        } catch (IOException failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }

    public static void install(boolean dark) {
        var defaults = new Properties();
        defaults.putAll(BASE);
        defaults.putAll(dark ? DARK : LIGHT);
        boolean animate = Animator.useAnimation() && FlatLaf.isLafDark() != dark
                && Arrays.stream(Window.getWindows()).anyMatch(Window::isShowing);
        if (animate) FlatAnimatedLafChange.showSnapshot();
        try {
            if (!FlatLaf.setup(new FlatPropertiesLaf("StudyGroup " + (dark ? "Dark" : "Light"), defaults)))
                throw new IllegalStateException("Cannot install StudyGroup theme");
            UIManager.put("defaultFont", new FontUIResource(AppTheme.font(AppTheme.BODY)));
            FlatLaf.updateUI();
        } finally {
            if (animate) FlatAnimatedLafChange.hideSnapshotWithAnimation();
        }
    }
}
