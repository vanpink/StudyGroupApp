package vn.edu.studygroup.client;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.studygroup.client.config.ClientConfig;
import vn.edu.studygroup.client.service.*;
import vn.edu.studygroup.client.session.SessionStore;
import vn.edu.studygroup.client.ui.controller.*;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.*;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.server.config.ServerConfig;
import vn.edu.studygroup.server.network.ChatServer;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.repository.impl.JdbcCollaborationRepository;
import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;

/** Real server + production Swing listeners/controllers/services; no mocked business responses. */
class ClientFlowTest {
    @TempDir Path directory;
    private ChatServer server;
    private final List<AuthController> clients = new ArrayList<>();
    @BeforeEach void start() throws Exception {
        server = new ChatServer(); server.start(new ServerConfig("127.0.0.1", 0, directory.resolve("test.db"), 65536, 32,
                5000, 30000, 500, 5000, directory.resolve("logs"), 1000, 1000, 20, 50));
        edt(() -> { ThemeManager.install(false); return null; });
    }
    @AfterEach void stop() throws Exception {
        edt(() -> { clients.forEach(AuthController::shutdown); return null; });
        server.close(); assertTrue(server.isTerminated());
        await(() -> clients.stream().allMatch(AuthController::isTerminated));
        await(() -> Thread.getAllStackTraces().keySet().stream().noneMatch(thread -> thread.isAlive() && thread.getName().equals("studygroup-reader")));
    }
    @Test void formsValidateRevealIndependentlyAndMapServerErrors() throws Exception {
        AuthController client = client(server.getPort(), "forms");
        edt(() -> {
            AuthPanel view = client.view(); view.registerTab.doClick();
            fillRegistration(view, "a", "bad-mail", "", "weak", "different"); view.register.doClick();
            for (String field : List.of("username", "email", "fullName", "password", "confirmPassword")) assertFalse(view.registerFields.get(field).error.getText().isBlank());
            var password = view.registerFields.get("password"); var confirmation = view.registerFields.get("confirmPassword");
            password.reveal.doClick(); assertEquals(0, ((JPasswordField) password.input).getEchoChar());
            assertNotEquals(0, ((JPasswordField) confirmation.input).getEchoChar());
            confirmation.reveal.doClick(); password.reveal.doClick();
            assertNotEquals(0, ((JPasswordField) password.input).getEchoChar()); assertEquals(0, ((JPasswordField) confirmation.input).getEchoChar());
            password.input.setText("StrongPassword123!"); assertEquals(3, view.strength.getValue());
            return null;
        });
        register(client, "formuser");
        edt(() -> { var view = client.view(); view.registerTab.doClick(); fillRegistration(view, "formuser", "other@example.edu", "Sinh viên", "Study12345", "Study12345"); view.register.doClick(); return null; });
        await(() -> !client.view().registerFields.get("username").error.getText().isBlank());
        edt(() -> { var view = client.view(); view.loginTab.doClick(); view.loginFields.get("username").input.setText("formuser"); view.loginFields.get("password").input.setText("Incorrect123"); view.login.doClick(); return null; });
        await(() -> client.view().notice.getText().contains("Tên đăng nhập hoặc mật khẩu không đúng"));
        edt(() -> { assertEquals(0, ((JPasswordField) client.view().loginFields.get("password").input).getPassword().length); capture(client.view(), "auth-light.png", 1100, 820); ThemeManager.install(true); client.view().refreshTheme(); capture(client.view(), "auth-dark.png", 1100, 820); return null; });
    }
    @Test void twoUiControllersChatResumeAndRecoverMissedMessages() throws Exception {
        try (TcpRelay relay = new TcpRelay(server.getPort())) {
            AuthController first = client(relay.port(), "first"); AuthController second = client(server.getPort(), "second");
            register(first, "studentone"); register(second, "studenttwo"); login(first, "studentone", true); login(second, "studenttwo", false);
            MainController one = edt(first::main), two = edt(second::main);
            GroupDto group = edt(() -> one.createGroup(new MainPanel.GroupForm("Nhóm Lập trình mạng", "Cùng ôn tập TCP Socket", "NET101"))).get(8, TimeUnit.SECONDS);
            edt(() -> two.joinGroup(group.inviteCode())).get(8, TimeUnit.SECONDS);
            await(() -> one.view().send.isEnabled() && two.view().send.isEnabled() && one.view().memberModel.size() == 2);
            await(() -> one.view().online(two.view().memberModel.get(1).userId()) || one.view().online(two.view().memberModel.get(0).userId()));
            send(one, "Chào bạn, cùng ôn TCP nhé!"); await(() -> contains(two, "Chào bạn, cùng ôn TCP nhé!"));
            edt(() -> { two.view().composer.setText("Đang soạn"); return null; }); await(() -> !one.view().typing.getText().isBlank());
            send(two, "Mình đã sẵn sàng."); await(() -> contains(one, "Mình đã sẵn sàng."));
            long own = edt(() -> one.view().messageModel.get(0).message().id());
            edt(() -> one.editMessage(own, "Chào bạn, cùng ôn TCP và UDP nhé!")).get(8, TimeUnit.SECONDS);
            await(() -> contains(two, "Chào bạn, cùng ôn TCP và UDP nhé!"));
            long otherId = edt(() -> Collections.list(one.view().memberModel.elements()).stream().filter(member -> member.username().equals("studenttwo")).findFirst().orElseThrow().userId());
            long firstId = edt(() -> Collections.list(one.view().memberModel.elements()).stream().filter(member -> member.username().equals("studentone")).findFirst().orElseThrow().userId());
            edt(() -> { one.selectDirect(otherId, "Sinh viên studenttwo"); two.selectDirect(firstId, "Sinh viên studentone"); return null; });
            await(() -> one.view().send.isEnabled() && two.view().send.isEnabled()); send(one, "Tin riêng"); await(() -> contains(two, "Tin riêng"));
            edt(() -> { one.selectGroup(group.id()); two.selectGroup(group.id()); return null; }); await(() -> contains(one, "Mình đã sẵn sàng."));
            edt(() -> { capture(one.view(), "workspace-light.png", 1320, 820); ThemeManager.install(true); one.view().refreshTheme(); capture(one.view(), "workspace-dark.png", 1320, 820); first.shutdown(); return null; });
            await(first::isTerminated);
            AuthController restored = client(relay.port(), "first"); await(() -> restored.main() != null);
            MainController recovered = edt(restored::main); edt(() -> { recovered.selectGroup(group.id()); return null; }); await(() -> contains(recovered, "Mình đã sẵn sàng."));
            relay.disconnect(); await(() -> !recovered.view().send.isEnabled());
            send(two, "Tin khi bạn mất kết nối"); await(() -> contains(two, "Tin khi bạn mất kết nối"));
            relay.restore(); await(() -> recovered.view().send.isEnabled() && contains(recovered, "Tin khi bạn mất kết nối"));
            assertEquals(1, edt(() -> count(recovered, "Tin khi bạn mất kết nối")));
            edt(() -> recovered.deleteMessage(own)).get(8, TimeUnit.SECONDS); await(() -> two.view().messageModel.get(0).message().deletedAt() != null);
            edt(() -> { recovered.view().logout.doClick(); return null; }); await(() -> restored.main() == null && restored.view().login.isEnabled());
            assertTrue(new SessionStore(directory.resolve("first"), "127.0.0.1", relay.port()).load().isEmpty());
        }
    }
    @Test void accountServiceWipesPasswordBuffersOnSuccessAndFailure() throws Exception {
        try (AccountService service = new AccountService(config(server.getPort()))) {
            service.connect(); char[] password = "Study12345".toCharArray();
            service.register(new RegisterRequest("buffers", "buffers@example.edu", "Sinh viên", "", password)); assertArrayEquals(new char[password.length], password);
            char[] incorrect = "Wrong12345".toCharArray(); assertThrows(AuthFailure.class, () -> service.login(new LoginRequest("buffers", incorrect))); assertArrayEquals(new char[incorrect.length], incorrect);
            char[] correct = "Study12345".toCharArray(); var result = service.login(new LoginRequest("buffers", correct)); assertArrayEquals(new char[correct.length], correct);
            assertNotNull(result.user()); service.logout(); assertThrows(AuthFailure.class, () -> service.resume(result.token()));
        }
    }
    @Test void failedMessageRetriesWithTheSameIdAndDoesNotDuplicate() throws Exception {
        AuthController client = client(server.getPort(), "retry"); register(client, "retryuser"); login(client, "retryuser", false);
        MainController main = edt(client::main);
        edt(() -> main.createGroup(new MainPanel.GroupForm("Thử gửi lại", "", null))).get(8, TimeUnit.SECONDS);
        await(() -> main.view().send.isEnabled());
        for (int i = 0; i < 6; i++) send(main, "Tin thử " + i);
        await(() -> Collections.list(main.view().messageModel.elements()).stream().anyMatch(row -> row.delivery() == MainPanel.Delivery.ERROR));
        String key = edt(() -> Collections.list(main.view().messageModel.elements()).stream().filter(row -> row.delivery() == MainPanel.Delivery.ERROR).findFirst().orElseThrow().message().clientMsgId());
        Thread.sleep(3100); // Exercise the real server's 5 messages / 3 seconds limit.
        edt(() -> { main.retry(key); return null; });
        await(() -> main.view().messageModel.size() == 6 && Collections.list(main.view().messageModel.elements()).stream().allMatch(row -> row.delivery() == MainPanel.Delivery.SENT));
        assertEquals(6, edt(() -> Collections.list(main.view().messageModel.elements()).stream().map(row -> row.message().id()).distinct().count()).intValue());
        edt(() -> { main.retry(key); return null; }); assertEquals(6, edt(() -> main.view().messageModel.size()));
    }
    @Test void selectingGroupDoesNotBlockWorkspaceNavigationAndCanBeCleared() throws Exception {
        AuthController client=client(server.getPort(),"navigation"),second=client(server.getPort(),"navigation-peer");register(client,"navstudent");register(second,"navpeer");login(client,"navstudent",false);login(second,"navpeer",false);
        MainController main=edt(client::main);GroupDto group=edt(()->main.createGroup(new MainPanel.GroupForm("Điều hướng", "", null))).get(8,TimeUnit.SECONDS);
        edt(()->second.main().joinGroup(group.inviteCode())).get(8,TimeUnit.SECONDS);await(()->second.main().view().memberModel.size()==2);
        await(()->main.view().groupModel.size()==1);edt(()->{main.selectGroup(group.id());return null;});
        await(()->main.view().send.isEnabled()&&main.view().title.getText().equals(group.name()));
        edt(()->{assertEquals(0,main.view().groups.getSelectedIndex());main.view().shell.selectTab("duel");assertEquals("duel",main.view().shell.selectedTab());main.view().clearGroup.doClick();return null;});
        await(()->main.view().groups.getSelectedIndex()==-1&&main.view().title.getText().equals("Không gian học tập"));
        long peerId=edt(()->Collections.list(second.main().view().memberModel.elements()).stream().filter(member->member.username().equals("navpeer")).findFirst().orElseThrow().userId());
        edt(()->{assertFalse(main.view().send.isEnabled());assertFalse(main.view().clearGroup.isVisible());main.selectDirect(peerId,"Sinh viên navpeer");assertEquals("Sinh viên navpeer",main.view().title.getText());assertEquals(-1,main.view().groups.getSelectedIndex());return null;});
        await(()->main.view().send.isEnabled()&&main.view().memberCaption.getText().equals("Tin nhắn riêng"));
    }
    @Test void historyPaginatesAndBoundsTheRenderedWindow() throws Exception {
        AuthController client = client(server.getPort(), "history"); register(client, "historyuser"); login(client, "historyuser", false);
        MainController main = edt(client::main);
        GroupDto group = edt(() -> main.createGroup(new MainPanel.GroupForm("Lịch sử nhiều trang", "", null))).get(8, TimeUnit.SECONDS);
        // Fixture data uses the existing repository; requests under test still travel over TCP.
        var repository = new JdbcCollaborationRepository(new Database(directory.resolve("test.db")));
        for (int i = 1; i <= 510; i++) repository.insertMessage(group.id(), group.ownerId(), null, "Lịch sử " + i, "seed-" + i, "fixture", System.currentTimeMillis());
        edt(() -> { main.selectGroup(group.id()); return null; }); await(() -> main.view().messageModel.size() >= 50);
        for (int page = 0; page < 10; page++) {
            long previous = edt(() -> main.view().messageModel.get(0).message().id());
            edt(() -> { main.loadOlder(); return null; });
            await(() -> main.view().messageModel.get(0).message().id() < previous);
        }
        assertEquals(500, edt(() -> main.view().messageModel.size()));
        assertEquals("Lịch sử 1", edt(() -> main.view().messageModel.get(0).message().content()));
    }
    private AuthController client(int port, String home) throws Exception {
        AuthController client = edt(() -> new AuthController(config(port), directory.resolve(home), Boolean.getBoolean("studygroup.test.windows")));
        clients.add(client); await(() -> client.view().login.isEnabled() || client.main() != null); return client;
    }
    private ClientConfig config(int port) { return new ClientConfig("127.0.0.1", port, 3000, 5000, false); }
    private void register(AuthController client, String username) throws Exception {
        edt(() -> { AuthPanel view = client.view(); view.registerTab.doClick(); fillRegistration(view, username, username + "@example.edu", "Sinh viên " + username, "Study12345", "Study12345"); view.register.doClick(); return null; });
        await(() -> !client.view().registering() && client.view().notice.getText().contains("thành công"));
        assertEquals(username, edt(() -> client.view().loginFields.get("username").input.getText()));
    }
    private void fillRegistration(AuthPanel view, String username, String email, String name, String password, String confirm) {
        view.registerFields.get("username").input.setText(username); view.registerFields.get("email").input.setText(email);
        view.registerFields.get("fullName").input.setText(name); view.registerFields.get("studentId").input.setText("SV001");
        view.registerFields.get("password").input.setText(password); view.registerFields.get("confirmPassword").input.setText(confirm);
    }
    private void login(AuthController client, String username, boolean remember) throws Exception {
        edt(() -> { AuthPanel view = client.view(); view.loginTab.doClick(); view.loginFields.get("username").input.setText(username); view.loginFields.get("password").input.setText("Study12345"); view.remember.setSelected(remember); view.login.doClick(); return null; });
        await(() -> client.main() != null);
    }
    private void send(MainController controller, String text) throws Exception {
        edt(() -> { assertTrue(controller.view().send.isEnabled()); controller.view().composer.setText(text); controller.view().send.doClick(); return null; });
    }
    private boolean contains(MainController controller, String text) { return count(controller, text) > 0; }
    private int count(MainController controller, String text) { return (int) Collections.list(controller.view().messageModel.elements()).stream().filter(row -> row.message().content().equals(text) && row.delivery() == MainPanel.Delivery.SENT).count(); }
    private void await(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < deadline) { if (edt(condition::getAsBoolean)) return; Thread.sleep(30); }
        fail("UI condition did not become true within 15 seconds");
    }
    private static <T> T edt(Callable<T> task) throws Exception {
        FutureTask<T> future = new FutureTask<>(task); SwingUtilities.invokeAndWait(future); return future.get();
    }
    private void capture(JComponent component, String name, int width, int height) throws Exception {
        component.setSize(width, height);
        for (int pass = 0; pass < 4; pass++) layout(component);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics(); component.printAll(graphics); graphics.dispose();
        Path output = Path.of("target", "ui-preview"); Files.createDirectories(output); ImageIO.write(image, "png", output.resolve(name).toFile());
        StringBuilder bounds = new StringBuilder(); geometry(component, bounds); Files.writeString(output.resolve(name + ".layout.txt"), bounds);
    }
    private void geometry(Container container, StringBuilder text) {
        if (container instanceof JList<?> list) text.append("list ").append(container.getName()).append(" rows=").append(list.getModel().getSize()).append(" ").append(container.getBounds()).append('\n');
        if (container instanceof JViewport) text.append("viewport ").append(container.getBounds()).append('\n');
        for (Component child : container.getComponents()) if (child instanceof Container nested) geometry(nested, text);
    }
    private void layout(Container container) {
        container.doLayout();
        if (container instanceof JViewport viewport && viewport.getView() != null) {
            Dimension preferred = viewport.getView().getPreferredSize();
            viewport.setViewSize(new Dimension(Math.max(viewport.getWidth(), preferred.width), Math.max(viewport.getHeight(), preferred.height)));
        }
        for (Component child : container.getComponents()) if (child instanceof Container nested) layout(nested);
    }
}
