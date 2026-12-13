package vn.edu.studygroup.client.ui.controller;

import vn.edu.studygroup.client.config.ClientConfig;
import vn.edu.studygroup.client.service.*;
import vn.edu.studygroup.client.session.*;
import vn.edu.studygroup.client.ui.component.FormField;
import vn.edu.studygroup.client.ui.theme.ThemeManager;
import vn.edu.studygroup.client.ui.view.*;
import vn.edu.studygroup.common.dto.*;
import vn.edu.studygroup.common.protocol.message.Message;
import javax.swing.*;
import javax.swing.event.*;
import java.awt.event.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;

/** Owns account forms, background I/O, heartbeats, reconnection and application shutdown. */
public final class AuthController {
    private final AccountService accounts;
    private final CollaborationService collaboration;
    private final SessionStore store;
    private final CurrentSession session = new CurrentSession();
    private final ScheduledExecutorService worker = Executors.newScheduledThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "studygroup-client-worker"); thread.setDaemon(true); return thread;
    });
    private AuthFrame frame;
    private AuthPanel authView;
    private final boolean windows;
    private MainController main;
    private boolean connecting;
    private volatile boolean closed;
    private boolean remembered;
    private boolean loggingOut;
    private char[] sendingPassword;
    private int reconnectAttempts;
    private ScheduledFuture<?> reconnectTask;
    private volatile long lastPing;

    public AuthController(ClientConfig config) {
        this(config, Path.of(System.getProperty("user.home")), true);
    }
    /** Uses the production listeners and services with optional windowless Swing panels for tests. */
    public AuthController(ClientConfig config, Path userDirectory, boolean windows) {
        if (!SwingUtilities.isEventDispatchThread()) throw new IllegalStateException("Khởi tạo controller trên EDT.");
        this.windows = windows;
        accounts = new AccountService(config); collaboration = new CollaborationService(accounts);
        store = new SessionStore(userDirectory, config.host(), config.port());
        accounts.listeners(this::event, failure -> SwingUtilities.invokeLater(() -> disconnected(failure)));
        showAuth(); connect(true);
        worker.scheduleWithFixedDelay(() -> {
            if (closed) return;
            try {
                if (System.nanoTime() - lastPing >= TimeUnit.MILLISECONDS.toNanos(accounts.heartbeatMillis())) {
                    if (accounts.connection().isConnected()) { long start=System.nanoTime();accounts.ping();lastPing=System.nanoTime();long elapsed=TimeUnit.NANOSECONDS.toMillis(lastPing-start);SwingUtilities.invokeLater(()->{if(!closed&&main!=null)main.view().shell.latency(elapsed);}); }
                }
            } catch (IOException failure) { SwingUtilities.invokeLater(() -> disconnected(failure)); }
        }, 1, 1, TimeUnit.SECONDS);
    }
    public AuthPanel view() { return authView; }
    public MainController main() { return main; }
    public boolean isTerminated() { return worker.isTerminated(); }
    private void authVisible(boolean visible) { if (frame != null) frame.setVisible(visible); }
    private void showAuth() {
        frame = windows ? new AuthFrame() : null; authView = frame == null ? new AuthPanel() : frame.view(); AuthPanel view = authView;
        view.loginTab.addActionListener(event -> view.showForm(false)); view.registerTab.addActionListener(event -> view.showForm(true));
        view.toLogin.addActionListener(event -> view.showForm(false)); view.toRegister.addActionListener(event -> view.showForm(true));
        view.theme.addActionListener(event -> { ThemeManager.install(!ThemeManager.isDark()); view.refreshTheme(); });
        view.retry.addActionListener(event -> { reconnectAttempts = 0; connect(false); });
        view.login.addActionListener(event -> login()); view.register.addActionListener(event -> register());
        for (var entry : view.loginFields.entrySet()) entry.getValue().input.addActionListener(event -> { if (view.login.isEnabled()) login(); });
        for (var entry : view.registerFields.entrySet()) entry.getValue().input.addActionListener(event -> { if (view.register.isEnabled()) register(); });
        view.registerFields.get("password").input.getDocument().addDocumentListener(changes(this::strength));
        for (var fields : List.of(view.loginFields, view.registerFields)) fields.forEach((key, field) -> field.input.getDocument().addDocumentListener(changes(() -> field.error(null))));
        if (frame != null) frame.addWindowListener(new WindowAdapter() { @Override public void windowClosing(WindowEvent event) { shutdown(); } });
        authVisible(true); view.showForm(false);
    }
    private void connect(boolean loadSaved) {
        if (closed || connecting) return;
        if (reconnectTask != null) reconnectTask.cancel(false);
        connecting = true; authView.connection(false, true);
        String activeToken = session.get() == null ? null : session.get().token();
        worker.execute(() -> {
            try {
                accounts.connect(); String token = activeToken;
                if (loadSaved && token == null) token = store.load().orElse(null);
                AuthResult result = null; String notice = null;
                if (token != null) {
                    try { result = accounts.resume(token); }
                    catch (AuthFailure failure) {
                        if (!Set.of("SESSION_EXPIRED", "AUTH_REQUIRED", "AUTH_FAILED").contains(failure.code().name())) throw failure;
                        store.clear(); notice = "Phiên đã hết hạn. Vui lòng đăng nhập lại.";
                    }
                }
                AuthResult resumed = result; boolean loaded = loadSaved && token != null; String feedback = notice;
                SwingUtilities.invokeLater(() -> {
                    if (closed) return;
                    connecting = false; reconnectAttempts = 0; authView.connection(true, false); lastPing = System.nanoTime();
                    if (resumed != null) {
                        session.set(resumed); if (loaded) remembered = true;
                        if (main == null) openMain(); else main.reconnected();
                    } else if (feedback != null) {
                        session.clear(); remembered = false;
                        if (main != null) { main.dispose(); main = null; authVisible(true); }
                        authView.notice(feedback, false);
                    } else if (main != null) { main.dispose(); main = null; authVisible(true); }
                });
            } catch (IOException | RuntimeException failure) {
                SwingUtilities.invokeLater(() -> { connecting = false; if (!closed) disconnected(failure); });
            }
        });
    }
    private void disconnected(Exception failure) {
        if (closed || connecting) return;
        authView.connection(false, false);
        if (main != null) main.offline();
        if (reconnectTask != null && !reconnectTask.isDone()) return;
        int seconds = Math.min(30, 1 << Math.min(5, reconnectAttempts++));
        authView.notice("Mất kết nối. Tự thử lại sau " + seconds + " giây.", false);
        reconnectTask = worker.schedule(() -> SwingUtilities.invokeLater(() -> { reconnectTask = null; connect(session.get() == null); }), seconds, TimeUnit.SECONDS);
    }
    private void login() {
        AuthPanel view = authView; view.clearErrors(); view.notice(null, false);
        String username = view.loginFields.get("username").input.getText().strip();
        char[] password = ((JPasswordField) view.loginFields.get("password").input).getPassword();
        if (AccountValidation.username(username) != null || password.length == 0 || password.length > 128) {
            view.loginFields.get("username").error(AccountValidation.username(username));
            if (password.length == 0 || password.length > 128) view.loginFields.get("password").error("Nhập mật khẩu (tối đa 128 ký tự).");
            Arrays.fill(password, '\0'); return;
        }
        remembered = view.remember.isSelected(); view.busy(true); sendingPassword = password; LoginRequest request = new LoginRequest(username, password);
        worker.execute(() -> {
            try {
                AuthResult result = accounts.login(request); String warning = null;
                try { if (remembered) store.save(result.token()); else store.clear(); }
                catch (IOException failure) { warning = "Đã đăng nhập, nhưng không lưu được phiên trên máy này."; }
                String feedback = warning;
                SwingUtilities.invokeLater(() -> { if (closed) return; session.set(result); view.busy(false); view.clearPasswords(); openMain(); if (feedback != null) main.notice(feedback); });
            } catch (IOException | RuntimeException failure) { SwingUtilities.invokeLater(() -> authError(failure, view.loginFields)); }
            finally { request.close(); }
        });
    }
    private void register() {
        AuthPanel view = authView; view.clearErrors(); view.notice(null, false);
        var fields = view.registerFields;
        char[] password = ((JPasswordField) fields.get("password").input).getPassword();
        char[] confirmation = ((JPasswordField) fields.get("confirmPassword").input).getPassword();
        RegisterRequest request = new RegisterRequest(fields.get("username").input.getText().strip(), fields.get("email").input.getText().strip(),
                fields.get("fullName").input.getText().strip(), fields.get("studentId").input.getText().strip(), password);
        Map<String, String> errors = AccountValidation.registration(request);
        if (!Arrays.equals(password, confirmation)) errors.put("confirmPassword", "Mật khẩu nhập lại không khớp.");
        Arrays.fill(confirmation, '\0');
        if (!errors.isEmpty()) { errors.forEach((name, text) -> fields.get(name).error(text)); request.close(); return; }
        view.busy(true); sendingPassword = password;
        worker.execute(() -> {
            try {
                UserDto user = accounts.register(request);
                SwingUtilities.invokeLater(() -> { if (closed) return; view.busy(false); view.clearPasswords(); view.loginFields.get("username").input.setText(user.username()); view.showForm(false); view.notice("Tạo tài khoản thành công. Bạn có thể đăng nhập ngay.", true); });
            } catch (IOException | RuntimeException failure) { SwingUtilities.invokeLater(() -> authError(failure, fields)); }
            finally { request.close(); }
        });
    }
    private void authError(Exception failure, Map<String, FormField> fields) {
        if (closed) return; authView.busy(false); authView.clearPasswords();
        if (failure instanceof AuthFailure auth) {
            auth.fields().forEach((key, text) -> { if (fields.containsKey(key)) fields.get(key).error(text); });
            String field = switch (auth.code().name()) { case "USERNAME_TAKEN" -> "username"; case "EMAIL_TAKEN" -> "email"; case "WEAK_PASSWORD" -> "password"; default -> null; };
            if (field != null && fields.containsKey(field)) fields.get(field).error(auth.getMessage());
            authView.notice(auth.getMessage(), false);
        } else { authView.notice("Không thể kết nối server. Vui lòng thử lại.", false); disconnected(failure); }
    }
    private void strength() {
        AuthPanel view = authView; char[] chars = ((JPasswordField) view.registerFields.get("password").input).getPassword();
        boolean symbol = false; for (char c : chars) symbol |= !Character.isLetterOrDigit(c);
        int level = chars.length == 0 ? 0 : AccountValidation.password(chars) != null ? 1 : chars.length >= 12 && symbol ? 3 : 2;
        Arrays.fill(chars, '\0'); view.strength.setValue(level);
        view.strengthText.setText(switch (level) { case 1 -> "Yếu · Thêm chữ, số và ít nhất 8 ký tự"; case 2 -> "Trung bình · Dùng 12 ký tự và ký tự đặc biệt để mạnh hơn"; case 3 -> "Mạnh"; default -> "8 ký tự trở lên, có cả chữ và số"; });
    }
    private void openMain() {
        authVisible(false); authView.clearPasswords();
        main = new MainController(session.get().user(), collaboration, worker, this::logout, this::shutdown, this::disconnected, windows);
        main.view().shell.retry.addActionListener(event->{reconnectAttempts=0;connect(false);});
        main.show();
    }
    private void event(Message message) {
        if(message.type().equals("DUEL_EVENT")){
            var value=StudyJson.read(message.payload(),vn.edu.studygroup.common.dto.DuelData.DuelEvent.class);
            CollaborationService.validate(value);
            SwingUtilities.invokeLater(()->{if(!closed&&main!=null)main.event(message.type(),value);});return;
        }
        if(message.type().equals("NOTIFICATION_EVENT")){
            var value=StudyJson.read(message.payload(),vn.edu.studygroup.common.dto.LearningData.NotificationEvent.class);
            vn.edu.studygroup.client.service.LearningService.validate(value);
            SwingUtilities.invokeLater(()->{if(!closed&&main!=null)main.resourceEvent();});return;
        }
        Object validated = collaboration.event(message);
        SwingUtilities.invokeLater(() -> { if (!closed && main != null) main.event(message.type(), validated); });
    }
    private void logout() {
        if (main == null || loggingOut) return; loggingOut = true; main.offline(); main.view().logout.setEnabled(false);
        worker.execute(() -> {
            String issue = null;
            try { accounts.logout(); } catch (IOException failure) { issue = "Đã đăng xuất trên máy này; server chưa xác nhận thu hồi phiên."; }
            try { store.clear(); } catch (IOException failure) { issue = "Không xóa được file ghi nhớ. Hãy kiểm tra quyền thư mục người dùng."; }
            try { accounts.close(); } catch (IOException failure) { if (issue == null) issue = "Kết nối đã kết thúc."; }
            String warning = issue;
            SwingUtilities.invokeLater(() -> {
                if (closed) return; session.clear(); remembered = false; loggingOut = false;
                if (main != null) main.dispose(); main = null; authVisible(true); authView.showForm(false);
                authView.notice(warning, false); connect(false);
            });
        });
    }
    public void shutdown() {
        if (closed) return; closed = true;
        if (sendingPassword != null) Arrays.fill(sendingPassword, '\0');
        if (main != null) main.dispose(); if (frame != null) frame.dispose(); authView.clearPasswords(); worker.shutdownNow();
        Thread cleanup = new Thread(() -> { try { accounts.close(); } catch (IOException failure) { System.err.println("Không thể đóng socket client hoàn toàn."); } }, "studygroup-close"); cleanup.start();
    }
    public static DocumentListener changes(Runnable action) {
        return new DocumentListener() { public void insertUpdate(DocumentEvent event) { action.run(); } public void removeUpdate(DocumentEvent event) { action.run(); } public void changedUpdate(DocumentEvent event) { action.run(); } };
    }
}
