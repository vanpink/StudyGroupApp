package vn.edu.studygroup.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.client.config.ClientConfig;
import vn.edu.studygroup.client.service.*;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.DuelPanel;
import vn.edu.studygroup.client.ui.workspace.*;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.dto.DuelData.QuizSummary;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.network.ChatServer;
import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;

class PracticeFlowTest {
    @TempDir Path directory;

    @Test void bankActionsFollowScopeEvenWhenAGroupIsSelected() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ThemeManager.install(true);
            DuelPanel view = new DuelPanel();
            try {
                view.viewer(1);
                var shared = new QuizSummary(1,null,2,"Lan","PUBLIC_BANK","Toán","Đề chung","Ôn tập",11,1);
                var local = new QuizSummary(2,9L,2,"Lan","GROUP_BANK","Toán","Đề nhóm","Ôn tập",11,1);
                view.groupChanged(9L);
                view.showQuiz(shared);
                assertTrue(view.practice.isEnabled());
                assertFalse(view.createRoom.isEnabled());
                assertFalse(view.createRoom.getParent().isVisible());
                assertFalse(view.deleteQuiz.isEnabled());
                view.viewer(2);
                view.showQuiz(shared);
                assertTrue(view.deleteQuiz.isEnabled());
                assertSame(view.practice.getParent(),view.deleteQuiz.getParent());
                view.showQuiz(local);
                assertTrue(view.createRoom.isEnabled());
                assertFalse(view.practice.getParent().isVisible());
                view.groupChanged(10L);
                view.showQuiz(local);
                assertFalse(view.createRoom.isEnabled());
            } finally { view.removeNotify(); }
        });
    }

    @Test void ungroupedClientCanPracticeSubmitAndRetryWithRealServer() throws Exception {
        var server = new ChatServer();
        server.start(new ServerConfig("127.0.0.1",0,directory.resolve("practice.db"),65536,32,
                5000,30000,500,5000,directory.resolve("logs"),1000,1000,20,50));
        try (var accounts = new AccountService(new ClientConfig("127.0.0.1",server.getPort(),5000,5000,false))) {
            accounts.connect();
            String password = java.util.UUID.randomUUID() + "7a";
            accounts.register(new RegisterRequest("practice","practice@example.org","Lan","SV01",password.toCharArray()));
            var user = accounts.login(new LoginRequest("practice",password.toCharArray())).user();
            var chat = new CollaborationService(accounts);
            var tab = new FutureTask<>(() -> {
                ThemeManager.install(false);
                DuelTab duel = new DuelTab();
                duel.bind(new WorkspaceContext(user.id(),chat.resources(),chat,e -> fail(e)));
                return duel;
            });
            SwingUtilities.invokeAndWait(tab);
            DuelTab duel = tab.get();
            var view = (DuelPanel)duel.createView();
            var panel = view.practicePanel;
            try {
                await(() -> view.quizzes.getModel().getSize() > 0);
                SwingUtilities.invokeAndWait(() -> {
                    view.quizzes.setSelectedIndex(0);
                    assertTrue(view.practice.isEnabled());
                    assertFalse(view.createRoom.isEnabled());
                    view.practice.doClick(0);
                });
                await(panel::isVisible);
                SwingUtilities.invokeAndWait(() -> {
                    var first = check(panel,"practiceChoiceA");
                    assertInstanceOf(JRadioButton.class,first);
                    var third = check(panel,"practiceChoiceC");
                    first.doClick(0);
                    third.doClick(0);
                    panel.next.doClick(0);
                    assertTrue(panel.selected().isEmpty());
                    panel.previous.doClick(0);
                    assertEquals(java.util.List.of("C"),panel.selected());
                    for (int i=1; i<view.selectedQuiz().questionCount(); i++) {
                        panel.next.doClick(0);
                        if (i+1<view.selectedQuiz().questionCount()) check(panel,"practiceChoiceA").doClick(0);
                    }
                    assertEquals("Câu chưa làm",panel.next.getText());
                    panel.next.doClick(0);
                    assertTrue(panel.selected().isEmpty());
                    check(panel,"practiceChoiceA").doClick(0);
                    assertEquals("Nộp bài",panel.next.getText());
                    duel.onConnectionChanged(false);
                    assertFalse(panel.next.isEnabled());
                    duel.onConnectionChanged(true);
                    panel.next.doClick(0);
                    assertFalse(panel.next.isEnabled());
                });
                await(() -> !panel.next.getParent().isVisible());
                SwingUtilities.invokeAndWait(() -> {
                    panel.seeAnswers.doClick(0);
                    assertTrue(view.review.page.getText().contains("Đáp án đúng"));
                    view.review.next.doClick(0);
                    assertTrue(view.review.position.getText().startsWith("Câu 2"));
                    view.review.back.doClick(0);
                    panel.retry.doClick(0);
                    assertTrue(panel.selected().isEmpty());
                    assertFalse(panel.previous.isEnabled());
                    panel.back.doClick(0);
                    assertFalse(panel.isVisible());
                });
            } finally { SwingUtilities.invokeAndWait(() -> { duel.close(); view.removeNotify(); }); }
        } finally { server.close(); }
    }

    private static AbstractButton check(Container p, String name) {
        for (Component c : p.getComponents()) {
            if (name.equals(c.getName())) return (AbstractButton)c;
            if (c instanceof Container nested) {
                var result = check(nested,name);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long limit = System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        do {
            var read = new FutureTask<>(condition::getAsBoolean);
            SwingUtilities.invokeAndWait(read);
            if (read.get()) return;
            java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(15));
        } while (System.nanoTime() < limit);
        fail("Timed out waiting for Duel");
    }

    @Test void aMultipleAnswerQuestionKeepsBothChecks() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var panel=new vn.edu.studygroup.client.ui.view.PracticePanel();
            var quiz=new QuizSummary(1,null,1,"Lan","PUBLIC_BANK","Toán","Bội số","Luyện tập",11,1);
            var q=new vn.edu.studygroup.common.dto.DuelData.QuizQuestion(27,0,"Chọn các số chẵn",
                    java.util.Map.of("A","2","B","3","C","4","D","5"));
            panel.question(quiz,q,java.util.List.of(),0,true);
            assertInstanceOf(JCheckBox.class,check(panel,"practiceChoiceA"));
            check(panel,"practiceChoiceA").doClick(0);
            check(panel,"practiceChoiceC").doClick(0);
            assertEquals(java.util.List.of("A","C"),panel.selected());
        });
    }
}
