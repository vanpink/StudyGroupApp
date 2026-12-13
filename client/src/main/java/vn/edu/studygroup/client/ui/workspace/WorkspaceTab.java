package vn.edu.studygroup.client.ui.workspace;

import javax.swing.*;

/** Presentation extension; future tabs own their controller and release resources in close(). */
public interface WorkspaceTab extends AutoCloseable {
    String id();
    String title();
    String icon();
    default int navigationOrder(){return switch(id()){case "chat"->0;case "calendar"->1;case "tasks"->2;case "files"->3;case "notes"->4;case "duel"->5;default->6;};}
    JComponent createView();
    default void bind(WorkspaceContext context) { }
    default void onConnectionChanged(boolean connected) { }
    default void onGroupChanged(Long groupId) { }
    default void onEvent(String type, Object value) { }
    default void onThemeChanged() { }
    default void close() { }
}
