package vn.edu.studygroup.client.ui.workspace;

import vn.edu.studygroup.client.service.CollaborationService;
import vn.edu.studygroup.client.service.LearningService;
import java.util.function.Consumer;

/** Session-bound dependencies supplied after ServiceLoader creates a tab. */
public record WorkspaceContext(long userId, LearningService resources, CollaborationService collaboration,
                               Consumer<Exception> disconnected) { }
