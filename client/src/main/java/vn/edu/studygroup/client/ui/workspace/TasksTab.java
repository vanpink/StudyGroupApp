package vn.edu.studygroup.client.ui.workspace;
import vn.edu.studygroup.client.ui.view.LearningPanel;
/** ServiceLoader provider for assignments and deadlines. */
public final class TasksTab extends LearningTab {
    public TasksTab(){super(LearningPanel.Kind.TASKS);}
    public String id(){return "tasks";}public String title(){return "Việc";}public String icon(){return "tasks";}
}
