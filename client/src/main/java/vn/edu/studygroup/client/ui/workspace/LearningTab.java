package vn.edu.studygroup.client.ui.workspace;

import vn.edu.studygroup.client.ui.controller.LearningController;
import vn.edu.studygroup.client.ui.view.LearningPanel;
import javax.swing.JComponent;

/** Shared lifecycle for independently discovered resource tabs. */
public abstract class LearningTab implements WorkspaceTab {
    private final LearningPanel view;
    private final LearningController controller;
    protected LearningTab(LearningPanel.Kind kind){view=new LearningPanel(kind);controller=new LearningController(view);}
    public final JComponent createView(){return view;}
    public final LearningPanel view(){return view;}
    public final LearningController controller(){return controller;}
    public final void bind(WorkspaceContext context){controller.bind(context);}
    public final void onGroupChanged(Long id){controller.groupChanged(id);}
    public final void onConnectionChanged(boolean connected){controller.connection(connected);}
    public final void close(){controller.close();}
}
