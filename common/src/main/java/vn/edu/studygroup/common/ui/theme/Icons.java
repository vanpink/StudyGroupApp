package vn.edu.studygroup.common.ui.theme;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import javax.swing.*;

/** One local SVG set, recolored with semantic tokens in either theme. */
public final class Icons {
    private Icons() { }
    public static Icon get(String name, int size, String color) {
        FlatSVGIcon icon = new FlatSVGIcon("icons/"+name+".svg", size, size, Icons.class.getClassLoader());
        icon.setColorFilter(new FlatSVGIcon.ColorFilter(original -> AppTheme.color(color)));
        return icon;
    }
}
