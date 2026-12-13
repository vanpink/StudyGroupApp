package vn.edu.studygroup.client;

import org.junit.jupiter.api.Test;
import vn.edu.studygroup.client.ui.view.LearningPanel;
import vn.edu.studygroup.client.ui.view.MainPanel;
import vn.edu.studygroup.common.dto.GroupDto;
import vn.edu.studygroup.common.dto.LearningData.*;
import vn.edu.studygroup.common.dto.UserDto;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class WorkspacePresentationTest {
    @Test void loadingAnotherPageKeepsTheSelectedResourceEvenWhenTheCalendarReorders() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var selected = new Schedule(1,1,1,"Chiều",2000,3000,"P201","",0);
            var earlier = new Schedule(2,1,1,"Sáng",1000,1500,"P101","",0);
            verifyAppend(LearningPanel.Kind.CALENDAR, selected, earlier);
            verifyAppend(LearningPanel.Kind.FILES,
                    new Document(1,1,"Bài tập.pdf",1,"An",100,"",0),
                    new Document(2,1,"Đáp án.pdf",1,"An",200,"",0));
            verifyAppend(LearningPanel.Kind.TASKS,
                    new Task(1,1,1,"Đọc chương 1","",null,null,2000,TaskStatus.TODO,0,0),
                    new Task(2,1,1,"Ôn tập","",null,null,3000,TaskStatus.DONE,0,0));
        });
    }

    private static void verifyAppend(LearningPanel.Kind kind, Object first, Object next) {
        var panel = new LearningPanel(kind);
        panel.showRows(List.of(first), false, true);
        panel.table.setRowSelectionInterval(0,0);
        panel.showRows(List.of(next), true, true);
        assertEquals(first, panel.selected(), kind.name());
        panel.showRows(List.of(next), false, true);
        assertNull(panel.selected());
        panel.enabled(true,false,false,false);
        assertFalse(panel.more.isVisible());
    }

    @Test void taskFiltersHaveARealResetAndDoNotKeepMembersFromThePreviousGroup() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var panel = new LearningPanel(LearningPanel.Kind.TASKS);
            var controller = new vn.edu.studygroup.client.ui.controller.LearningController(panel);
            try {
                controller.groupChanged(1L);
                panel.assignee.addItem(new LearningPanel.Person(9L,"Minh"));
                panel.assignee.setSelectedIndex(1);
                panel.state.setSelectedIndex(1);
                panel.showRows(List.of(),false,true);
                var reset = visibleControls(panel).filter(c -> c instanceof JButton b && "Xóa bộ lọc".equals(b.getText()))
                        .findFirst().orElseThrow();
                ((JButton)reset).doClick();
                assertEquals(0,panel.assignee.getSelectedIndex());
                assertEquals(0,panel.state.getSelectedIndex());
                panel.assignee.setSelectedIndex(1);
                controller.groupChanged(2L);
                assertEquals(1,panel.assignee.getItemCount());
                assertNull(((LearningPanel.Person)panel.assignee.getSelectedItem()).id());
                controller.groupChanged(null);
                assertTrue(panel.status.getText().isBlank());
            } finally {
                controller.close();
            }
        });
    }

    @Test void notesOpensChatAndAnExistingGroupDoesNotShowTheOnboardingAction() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var panel = new MainPanel(new UserDto(1,"student","s@example.edu","Sinh viên","1"));
            try {
                panel.setConversationEnabled(false);
                panel.groupModel.addElement(new GroupDto(1,"Nhóm A","","","ABCD2345",1,0,false,1,0));
                var tabs = panel.shell.workspaceTabs();
                var chat = tabs.get("chat").createView();
                assertFalse(visibleControls(chat).anyMatch(c -> c instanceof JButton b && "Tạo nhóm".equals(b.getText())));
                panel.shell.selectTab("notes");
                var notes = tabs.get("notes").createView();
                var back = visibleControls(notes).filter(c -> c instanceof JButton b && "Mở Chat".equals(b.getText())).findFirst().orElseThrow();
                ((JButton)back).doClick();
                assertEquals("chat", panel.shell.selectedTab());
            } finally {
                panel.shell.close();
            }
        });
    }

    private static Stream<Component> visibleControls(Component root) {
        if (!root.isVisible()) return Stream.empty();
        if (root instanceof Container container) {
            return Stream.concat(Stream.of(root), Stream.of(container.getComponents()).flatMap(WorkspacePresentationTest::visibleControls));
        }
        return Stream.of(root);
    }
}
