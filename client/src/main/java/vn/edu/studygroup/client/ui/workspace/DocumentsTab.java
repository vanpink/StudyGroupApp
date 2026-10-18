package vn.edu.studygroup.client.ui.workspace;
import vn.edu.studygroup.client.ui.view.LearningPanel;
/** ServiceLoader provider for group documents. */
public final class DocumentsTab extends LearningTab {
    public DocumentsTab(){super(LearningPanel.Kind.FILES);}
    public String id(){return "files";}public String title(){return "Tệp";}public String icon(){return "files";}
}
