package vn.edu.studygroup.client.ui.workspace;
import vn.edu.studygroup.client.ui.view.LearningPanel;
/** ServiceLoader provider for day/week study sessions. */
public final class SchedulesTab extends LearningTab {
    public SchedulesTab(){super(LearningPanel.Kind.CALENDAR);}
    public String id(){return "calendar";}public String title(){return "Lịch";}public String icon(){return "calendar";}
}
