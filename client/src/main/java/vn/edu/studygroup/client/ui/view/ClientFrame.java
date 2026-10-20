package vn.edu.studygroup.client.ui.view;

import vn.edu.studygroup.client.network.LegacyTextClient;
import vn.edu.studygroup.client.ui.Style;
import vn.edu.studygroup.common.protocol.Protocol;
import vn.edu.studygroup.common.protocol.Course;
import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;

public class ClientFrame extends JFrame {
    private final JTextField nameField = new JTextField("Sinh viên");
    private final JTextField hostField = new JTextField("172.20.10.5");
    private final JTextField portField = new JTextField("5050");
    private final JTextField messageField = new JTextField();
    private final JButton connectButton = Style.button("Kết nối", true);
    private final JButton disconnectButton = Style.button("Ngắt kết nối", false);
    private final JButton sendButton = Style.button("Gửi", true);
    private final JButton historyButton = Style.button("Xem lịch sử", false);
    private final JTextArea chatArea = Style.textArea();
    private final JTextArea historyArea = Style.textArea();
    private final JLabel statusLabel = Style.label("Kết nối để chọn học phần và bắt đầu trao đổi.",AppTheme.CAPTION,false);
    private final JLabel connectionLabel = Style.label("Chưa kết nối",AppTheme.CAPTION,false);
    private final JTabbedPane tabs = Style.tabs();
    private final DefaultListModel<Course> courseModel = new DefaultListModel<>();
    private final JList<Course> courseList = new JList<>(courseModel);
    private final JButton createChannelButton = Style.button("+ Thêm học phần", true);
    private final JButton refreshChannelsButton = Style.button("Làm mới", false);
    private final JButton completeCourseButton = Style.button("Bổ sung thông tin", false);
    private final JLabel channelLabel = Style.label("Phòng chung",AppTheme.TITLE,true);
    private final JLabel courseHint = Style.label("Trao đổi chung với mọi người",AppTheme.CAPTION,false);
    private final JTextArea classLabel = detailValue();
    private final JTextArea lecturerLabel = detailValue();
    private final JTextArea schoolLabel = detailValue();
    private final JPanel detailsPanel = Style.panel(new GridLayout(1, 3,AppTheme.XL, 0));
    private final JLabel listHint = Style.label("Kết nối để tải danh sách",AppTheme.CAPTION,false);
    private final JComboBox<Integer> starsBox = new JComboBox<>(new Integer[]{1, 2, 3, 4, 5});
    private final JTextField reviewField = new JTextField();
    private final JButton rateButton = Style.button("Lưu đánh giá", true);
    private final JButton reviewsButton = Style.button("Làm mới", false);
    private final JTextArea reviewsArea = Style.textArea();
    private final JLabel reviewSummary = Style.label("Chưa tải đánh giá",AppTheme.TITLE,true);
    private Course currentCourse = Course.general();
    private String currentChannel = Protocol.DEFAULT_CHANNEL;
    private boolean courseBusy;
    private boolean loadingChannels;
    private LegacyTextClient client;
    private boolean connected;
    private boolean sending;
    private boolean loadingHistory;
    private boolean emptyChat = true;
    private boolean selectingCourse;
    private JDialog historyDialog;

    public ClientFrame() {
        setTitle("StudyGroup · Học phần của bạn");
        setSize(AppTheme.LEGACY_INITIAL_WIDTH,AppTheme.LEGACY_INITIAL_HEIGHT);
        setMinimumSize(new Dimension(AppTheme.LEGACY_WINDOW_WIDTH,AppTheme.LEGACY_WINDOW_HEIGHT));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(0,AppTheme.L));
        root.setBorder(new EmptyBorder(0, 0,AppTheme.S, 0));
        root.add(createTopBar(), BorderLayout.NORTH);
        JPanel body = Style.panel(new BorderLayout(AppTheme.XL, 0));
        body.setBorder(new EmptyBorder(0,AppTheme.XL, 0,AppTheme.XL));
        body.add(createCourseSidebar(), BorderLayout.WEST);
        body.add(createChatPanel(), BorderLayout.CENTER);
        root.add(body, BorderLayout.CENTER);
        statusLabel.setBorder(new EmptyBorder(0,AppTheme.XL,AppTheme.XS,AppTheme.XL));
        statusLabel.setForeground(Style.MUTED);
        root.add(statusLabel, BorderLayout.SOUTH);
        setContentPane(root);
        starsBox.setSelectedItem(5);
        connectButton.addActionListener(event -> showConnectionDialog());
        disconnectButton.addActionListener(event -> disconnect());
        sendButton.addActionListener(event -> sendMessage());
        messageField.addActionListener(event -> sendMessage());
        historyButton.addActionListener(event -> showHistory());
        createChannelButton.addActionListener(event -> showCourseDialog(false));
        completeCourseButton.addActionListener(event -> showCourseDialog(true));
        refreshChannelsButton.addActionListener(event -> loadChannels());
        rateButton.addActionListener(event -> rateCourse());
        reviewsButton.addActionListener(event -> loadReviews());
        courseList.addListSelectionListener(event -> {
            if (event.getValueIsAdjusting() || selectingCourse || !ready()) return;
            Course selected = courseList.getSelectedValue();
            if (selected != null && !selected.id.equals(currentChannel)) {
                courseBusy = true;
                updateControls();
                sendLine("ENTER_COURSE|" + selected.id, false);
            }
        });
        tabs.addChangeListener(event -> {
            updateControls();
            if (tabs.getSelectedIndex() == 1 && ready()) loadReviews();
        });
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) { disconnect(); }
        });
        resetChannelView();
        updateControls();
    }

    private JPanel createTopBar() {
        JPanel bar = Style.surface(new BorderLayout());
        bar.setBorder(new EmptyBorder(AppTheme.L,AppTheme.XL,AppTheme.L,AppTheme.XL));
        JPanel brand = Style.panel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        brand.add(Style.label("StudyGroup",AppTheme.TITLE,true));
        JLabel subtitle = Style.label("   /   Góc học tập",AppTheme.SMALL,false);
        subtitle.setForeground(Style.MUTED);
        brand.add(subtitle);
        bar.add(brand, BorderLayout.WEST);
        JPanel actions = Style.panel(new FlowLayout(FlowLayout.RIGHT,AppTheme.S, 0));
        actions.add(connectionLabel);
        actions.add(connectButton);
        actions.add(disconnectButton);
        bar.add(actions, BorderLayout.EAST);
        return bar;
    }

    private JPanel createCourseSidebar() {
        JPanel sidebar = Style.surface(new BorderLayout(0,AppTheme.L));
        sidebar.setPreferredSize(new Dimension(AppTheme.LEGACY_SIDEBAR_WIDTH,0));
        JPanel heading = Style.panel(new BorderLayout(0,AppTheme.S));
        JPanel row = Style.panel(new BorderLayout());
        row.add(Style.label("Học phần",AppTheme.TITLE,true), BorderLayout.WEST);
        row.add(refreshChannelsButton, BorderLayout.EAST);
        heading.add(row, BorderLayout.NORTH);
        listHint.setForeground(Style.MUTED);
        heading.add(listHint, BorderLayout.SOUTH);
        sidebar.add(heading, BorderLayout.NORTH);
        courseList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        courseList.setFixedCellHeight(AppTheme.LEGACY_COURSE_ROW);
        courseList.setFixedCellWidth(208);
        courseList.setBackground(AppTheme.color("surface"));
        courseList.setCellRenderer((list, course, index, selected, focus) -> {
            JPanel rowPanel = new JPanel(new GridLayout(3, 1, 0,AppTheme.XS));
            rowPanel.setBackground(selected ? Style.SOFT : AppTheme.color("surface"));
            rowPanel.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, selected ? 3 : 0, 1, 0, selected ? Style.BLUE : Style.LINE),
                    new EmptyBorder(AppTheme.M,AppTheme.M,AppTheme.M,AppTheme.S)));
            JLabel subject = Style.label(course.id.equals(Protocol.DEFAULT_CHANNEL) ? "Phòng chung" : course.subject,AppTheme.BODY,true);
            JLabel className = Style.label(course.className.isEmpty() ? "Trao đổi chung" : "Lớp " + course.className,AppTheme.CAPTION,false);
            JLabel school = Style.label(course.school.isEmpty() ? "" : course.school,AppTheme.CAPTION,false);
            className.setForeground(Style.MUTED); school.setForeground(Style.MUTED);
            rowPanel.add(subject); rowPanel.add(className); rowPanel.add(school);
            rowPanel.setToolTipText(course.subject + " · " + course.className + " · " + course.lecturer + " · " + course.school);
            return rowPanel;
        });
        JScrollPane scroll = Style.scroll(courseList);
        scroll.setBorder(null);
        sidebar.add(scroll, BorderLayout.CENTER);
        sidebar.add(createChannelButton, BorderLayout.SOUTH);
        return sidebar;
    }

    private JPanel createChatPanel() {
        JPanel main = Style.panel(new BorderLayout(0,AppTheme.L));
        JPanel heading = Style.surface(new BorderLayout(0,AppTheme.L));
        JPanel title = Style.panel(new BorderLayout(AppTheme.M,AppTheme.S));
        title.add(channelLabel, BorderLayout.CENTER);
        title.add(completeCourseButton, BorderLayout.EAST);
        courseHint.setForeground(Style.MUTED);
        title.add(courseHint, BorderLayout.SOUTH);
        heading.add(title, BorderLayout.NORTH);
        detailsPanel.add(detail("LỚP HỌC PHẦN", classLabel));
        detailsPanel.add(detail("GIẢNG VIÊN", lecturerLabel));
        detailsPanel.add(detail("TRƯỜNG", schoolLabel));
        heading.add(detailsPanel, BorderLayout.CENTER);
        main.add(heading, BorderLayout.NORTH);
        JPanel comments = Style.surface(new BorderLayout(0,AppTheme.M));
        JPanel commentsHeading = Style.panel(new BorderLayout());
        JLabel commentHint = Style.label("Trao đổi, đặt câu hỏi và chia sẻ tài liệu.",AppTheme.CAPTION,false);
        commentHint.setForeground(Style.MUTED);
        commentsHeading.add(commentHint, BorderLayout.CENTER);
        commentsHeading.add(historyButton, BorderLayout.EAST);
        comments.add(commentsHeading, BorderLayout.NORTH);
        JScrollPane messages = Style.scroll(chatArea);
        messages.setBorder(null);
        comments.add(messages, BorderLayout.CENTER);
        Style.input(messageField);
        messageField.setToolTipText("Viết bình luận, nhấn Enter để gửi (tối đa 2000 ký tự)");
        messageField.getAccessibleContext().setAccessibleName("Bình luận");
        JPanel composer = Style.panel(new BorderLayout(AppTheme.S, 0));
        composer.add(messageField, BorderLayout.CENTER);
        composer.add(sendButton, BorderLayout.EAST);
        comments.add(composer, BorderLayout.SOUTH);
        tabs.addTab("Thảo luận", comments);
        tabs.addTab("Đánh giá", createReviewsPanel());
        tabs.setFocusable(false);
        main.add(tabs, BorderLayout.CENTER);
        return main;
    }

    private static JTextArea detailValue() {
        JTextArea value = Style.textArea();
        value.setMargin(new Insets(0, 0, 0, 0));
        value.setRows(2);
        return value;
    }

    private JPanel detail(String title, JTextArea value) {
        JPanel panel = Style.panel(new BorderLayout(0,AppTheme.S));
        JLabel caption = Style.label(title,AppTheme.CAPTION,true);
        caption.setForeground(Style.MUTED);
        panel.add(caption, BorderLayout.NORTH);
        JScrollPane scroll = Style.scroll(value);
        scroll.setBorder(null);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createReviewsPanel() {
        JPanel panel = Style.surface(new BorderLayout(0,AppTheme.S));
        JPanel heading = Style.panel(new BorderLayout(AppTheme.M,AppTheme.XS));
        heading.add(reviewSummary, BorderLayout.CENTER);
        heading.add(reviewsButton, BorderLayout.EAST);
        JLabel note = Style.label("Cảm nhận từ những người đã học môn này",AppTheme.CAPTION,false);
        note.setForeground(Style.MUTED);
        heading.add(note, BorderLayout.SOUTH);
        panel.add(heading, BorderLayout.NORTH);
        JScrollPane reviews = Style.scroll(reviewsArea);
        reviews.setBorder(null);
        panel.add(reviews, BorderLayout.CENTER);
        JPanel form = Style.panel(new BorderLayout(0,AppTheme.S));
        form.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Style.LINE));
        JLabel caption = Style.label("Nhận xét của bạn",AppTheme.CAPTION,true);
        caption.setBorder(new EmptyBorder(AppTheme.M, 0, 0, 0));
        caption.setLabelFor(reviewField);
        form.add(caption, BorderLayout.NORTH);
        JPanel row = Style.panel(new BorderLayout(AppTheme.S, 0));
        Style.input(reviewField);
        row.add(reviewField, BorderLayout.CENTER);
        JPanel actions = Style.panel(new BorderLayout(AppTheme.S, 0));
        starsBox.setPreferredSize(new Dimension(AppTheme.LEGACY_ACTION_WIDTH,AppTheme.COMPOSER_MIN_HEIGHT));
        starsBox.setToolTipText("Chọn số sao từ 1 đến 5");
        starsBox.setRenderer((list, value, index, selected, focus) -> {
            JLabel label = Style.label("  " + value + " sao",AppTheme.SMALL,false);
            label.setOpaque(true);
            label.setBackground(selected ? Style.SOFT : AppTheme.color("surface"));
            return label;
        });
        starsBox.getAccessibleContext().setAccessibleName("Số sao đánh giá");
        actions.add(starsBox, BorderLayout.WEST);
        actions.add(rateButton, BorderLayout.EAST);
        row.add(actions, BorderLayout.EAST);
        form.add(row, BorderLayout.CENTER);
        JLabel hint = Style.label("Gửi lại để cập nhật đánh giá của bạn.",AppTheme.CAPTION,false);
        hint.setForeground(Style.MUTED);
        form.add(hint, BorderLayout.SOUTH);
        panel.add(form, BorderLayout.SOUTH);
        return panel;
    }

    private void showConnectionDialog() {
        JPanel form = Style.panel(new GridLayout(3, 1, 0,AppTheme.L));
        form.setPreferredSize(new Dimension(AppTheme.GROUP_FORM_WIDTH,AppTheme.LEGACY_FORM_HEIGHT));
        form.add(Style.field("Tên của bạn", nameField));
        form.add(Style.field("Địa chỉ máy chủ", hostField));
        form.add(Style.field("Cổng", portField));
        int result = JOptionPane.showConfirmDialog(this, form, "Kết nối StudyGroup", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result == JOptionPane.OK_OPTION && client == null) connect();
    }

    private void showCourseDialog(boolean complete) {
        if (!ready()) return;
        JTextField subject = new JTextField(complete ? currentCourse.subject : "");
        JTextField className = new JTextField();
        JTextField lecturer = new JTextField();
        JTextField school = new JTextField();
        subject.setName("courseSubject"); className.setName("courseClass");
        lecturer.setName("courseLecturer"); school.setName("courseSchool");
        JPanel form = Style.panel(new GridLayout(4, 1, 0,AppTheme.L));
        form.setPreferredSize(new Dimension(AppTheme.FORM_WIDTH,AppTheme.LEGACY_DETAIL_HEIGHT));
        form.add(Style.field("Tên môn học", subject));
        form.add(Style.field("Lớp học phần", className));
        form.add(Style.field("Giảng viên", lecturer));
        form.add(Style.field("Trường", school));
        while (ready()) {
            int result = JOptionPane.showConfirmDialog(this, form, complete ? "Bổ sung thông tin học phần" : "Thêm học phần", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (result != JOptionPane.OK_OPTION || !ready()) return;
            String[] fields = {subject.getText().trim(), className.getText().trim(), lecturer.getText().trim(), school.getText().trim()};
            if (!Course.validDetails(fields[0], fields[1], fields[2], fields[3])) {
                JOptionPane.showMessageDialog(this, "Điền đủ 4 mục. Mỗi mục tối đa 160 ký tự, không chứa dấu | hoặc xuống dòng.", "Kiểm tra thông tin", JOptionPane.INFORMATION_MESSAGE);
                continue;
            }
            courseBusy = true;
            updateControls();
            sendLine((complete ? "COMPLETE_COURSE|" + currentChannel + "|" : "CREATE_COURSE|") + String.join("|", fields), false);
            return;
        }
    }

    private void showHistory() {
        if (!ready()) return;
        loadHistory();
        if (historyDialog != null) historyDialog.dispose();
        historyDialog = new JDialog(this, "Lịch sử · " + currentCourse.subject, false);
        historyDialog.setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        historyDialog.add(Style.scroll(historyArea));
        historyDialog.setSize(AppTheme.HISTORY_WIDTH,AppTheme.ACCOUNT_HEIGHT);
        historyDialog.setLocationRelativeTo(this);
        historyDialog.setVisible(true);
    }
    private void connect() {
        String name = nameField.getText().trim();
        String host = hostField.getText().trim();
        if (!Protocol.validName(name)) {
            statusLabel.setText("Tên cần 1–30 ký tự, không chứa dấu | hoặc xuống dòng.");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
            if (port < 1 || port > 65535 || host.isEmpty()) throw new IllegalArgumentException();
        } catch (IllegalArgumentException exception) {
            statusLabel.setText("Nhập địa chỉ server và cổng từ 1 đến 65535.");
            return;
        }
        LegacyTextClient connection = new LegacyTextClient();
        client = connection;
        statusLabel.setText("Đang kết nối đến " + host + ":" + port + "...");
        updateControls();
        // Chờ kết nối và nhận tin trên Thread riêng, để cửa sổ không bị treo.
        new Thread(() -> {
            try {
                connection.connect(host, port, name);
                SwingUtilities.invokeLater(() -> {
                    if (client != connection) return;
                    connected = true;
                    currentChannel = Protocol.DEFAULT_CHANNEL;
                    currentCourse = Course.general();
                    resetChannelView();
                    statusLabel.setText("Đã kết nối · " + host + ":" + port + " · " + name);
                    updateControls();
                    loadChannels();
                    messageField.requestFocusInWindow();
                });
                String line;
                while ((line = connection.readLine()) != null) {
                    String received = line;
                    SwingUtilities.invokeLater(() -> {
                        if (client == connection) showMessage(received);
                    });
                }
            } catch (IOException exception) {
                SwingUtilities.invokeLater(() -> {
                        if (client == connection) statusLabel.setText("Không thể kết nối: " + exception.getMessage());
                });
            } finally {
                connection.close();
                SwingUtilities.invokeLater(() -> {
                    if (client != connection) return;
                    if (connected) statusLabel.setText("Đã ngắt kết nối. Bạn có thể kết nối lại.");
                    client = null;
                    connected = false;
                    sending = false;
                    loadingHistory = false;
                    courseBusy = false;
                    loadingChannels = false;
                    updateControls();
                });
            }
        }, "client-receive").start();
    }

    private void sendMessage() {
        String message = messageField.getText().trim();
        if (!ready()) return;
        if (!Protocol.validMessage(message)) {
            statusLabel.setText("Tin nhắn cần 1–2000 ký tự, không chứa xuống dòng.");
            return;
        }
        sending = true;
        updateControls();
        sendLine("MSG|" + message, true);
    }

    private void loadHistory() {
        if (!ready()) return;
        historyArea.setText("");
        loadingHistory = true;
        updateControls();
        sendLine("HISTORY", false);
    }

    private boolean ready() {
        return connected && !sending && !loadingHistory && !courseBusy && !loadingChannels;
    }

    private void loadChannels() {
        if (!ready()) return;
        loadingChannels = true;
        selectingCourse = true;
        courseModel.clear();
        selectingCourse = false;
        updateControls();
        sendLine("COURSES", false);
    }

    private void selectCurrentCourse() {
        selectingCourse = true;
        for (int index = 0; index < courseModel.size(); index++) {
            if (courseModel.get(index).id.equals(currentChannel)) {
                courseList.setSelectedIndex(index);
                courseList.ensureIndexIsVisible(index);
                break;
            }
        }
        selectingCourse = false;
    }

    private void rateCourse() {
        if (!ready() || !currentCourse.isComplete()) return;
        String comment = reviewField.getText().trim();
        if (!Protocol.validMessage(comment)) {
            statusLabel.setText("Nhận xét cần 1–2000 ký tự trên một dòng.");
            return;
        }
        courseBusy = true;
        updateControls();
        sendLine("RATE|" + starsBox.getSelectedItem() + "|" + comment, false);
    }

    private void loadReviews() {
        if (!ready()) return;
        courseBusy = true;
        reviewsArea.setText("");
        reviewSummary.setText("Đang tải đánh giá...");
        updateControls();
        sendLine("REVIEWS", false);
    }

    private void resetChannelView() {
        updateCourseHeading();
        emptyChat = true;
        chatArea.setForeground(Style.MUTED);
        chatArea.setText("Chưa có bình luận mới.\n\nBạn có thể bắt đầu bằng một câu hỏi hoặc xem lại lịch sử trao đổi.");
        historyArea.setText("");
        reviewsArea.setText("");
        messageField.setText("");
        reviewField.setText("");
        reviewSummary.setText(currentChannel.equals(Protocol.DEFAULT_CHANNEL) ? "Chọn một học phần để đánh giá" : "Chưa tải đánh giá");
        if (historyDialog != null) historyDialog.dispose();
    }

    private void updateCourseHeading() {
        boolean general = currentChannel.equals(Protocol.DEFAULT_CHANNEL);
        channelLabel.setText(general ? "Phòng chung" : currentCourse.subject);
        channelLabel.setToolTipText(currentCourse.subject);
        courseHint.setText(general ? "Một nơi để trao đổi cùng mọi người."
                : currentCourse.isComplete() ? "Thông tin học phần" : "Kênh cũ · Bổ sung thông tin để mọi người nhận đúng lớp.");
        detailsPanel.setVisible(!general);
        classLabel.setText(currentCourse.className.isEmpty() ? "Chưa bổ sung" : currentCourse.className);
        lecturerLabel.setText(currentCourse.lecturer.isEmpty() ? "Chưa bổ sung" : currentCourse.lecturer);
        schoolLabel.setText(currentCourse.school.isEmpty() ? "Chưa bổ sung" : currentCourse.school);
        for (JTextArea value : new JTextArea[]{classLabel, lecturerLabel, schoolLabel}) {
            value.setCaretPosition(0);
            value.setToolTipText(value.getText());
        }
        completeCourseButton.setVisible(!general && !currentCourse.isComplete());
    }

    private void sendLine(String line, boolean message) {
        LegacyTextClient connection = client;
        new Thread(() -> {
            try {
                connection.send(line);
                SwingUtilities.invokeLater(() -> {
                    if (client != connection) return;
                    if (message) {
                        messageField.setText("");
                        sending = false;
                        statusLabel.setText("Đã gửi đến server.");
                    }
                    updateControls();
                    if (message) messageField.requestFocusInWindow();
                });
            } catch (IOException exception) {
                connection.close(); // Luồng nhận sẽ dọn trạng thái và cho phép kết nối lại.
            }
        }, "client-send").start();
    }

    private void showMessage(String line) {
        String[] parts = line.split("\\|", 4);
        if (parts.length == 4 && (parts[0].equals("MSG") || parts[0].equals("HISTORY"))) {
            JTextArea area = parts[0].equals("MSG") ? chatArea : historyArea;
            if (area == chatArea && emptyChat) {
                chatArea.setText(""); chatArea.setForeground(Style.TEXT); emptyChat = false;
            }
            append(area, parts[2] + "   ·   " + parts[1] + "\n" + parts[3] + "\n");
        } else if (line.equals("END")) {
            loadingHistory = false;
            if (historyArea.getText().isEmpty()) historyArea.setText("Chưa có tin nhắn được lưu.");
            updateControls();
        } else if (line.startsWith("COURSE|")) {
            courseModel.addElement(Course.fromWire(line.substring(7)));
        } else if (line.equals("END_COURSES")) {
            loadingChannels = false;
            selectCurrentCourse();
            if (courseList.getSelectedValue() != null) {
                currentCourse = courseList.getSelectedValue();
                updateCourseHeading();
            }
            listHint.setText("Chọn học phần để mở thảo luận");
            updateControls();
            if (tabs.getSelectedIndex() == 1 && ready()) loadReviews();
        } else if (line.startsWith("COURSE_OK|")) {
            currentCourse = Course.fromWire(line.substring(10));
            currentChannel = currentCourse.id;
            courseBusy = false;
            resetChannelView();
            statusLabel.setText("Đã mở " + currentCourse.subject + ".");
            updateControls();
            loadChannels();
        } else if (line.equals("RATED")) {
            courseBusy = false;
            statusLabel.setText("Đã lưu đánh giá của bạn.");
            loadReviews();
        } else if (line.startsWith("SUMMARY|")) {
            String[] summary = line.split("\\|", 3);
            if (summary.length == 3) reviewSummary.setText(summary[2] + " / 5    ·    " + summary[1] + " đánh giá");
        } else if (line.startsWith("REVIEW|")) {
            String[] review = line.split("\\|", 5);
            if (review.length == 5) append(reviewsArea, review[2] + "   ·   " + review[3] + "/5 sao   ·   " + review[1] + "\n" + review[4] + "\n");
        } else if (line.equals("END_REVIEWS")) {
            courseBusy = false;
            if (reviewsArea.getText().isEmpty()) reviewsArea.setText("Chưa có nhận xét. Hãy chia sẻ trải nghiệm học của bạn.");
            reviewsArea.setCaretPosition(0);
            updateControls();
        } else if (line.startsWith("ERROR|")) {
            courseBusy = false;
            statusLabel.setText(line.substring(6));
            selectCurrentCourse();
            if (loadingHistory) historyArea.setText(line.substring(6));
            updateControls();
        }
    }

    private void disconnect() {
        LegacyTextClient connection = client;
        client = null;
        connected = false;
        sending = false;
        loadingHistory = false;
        courseBusy = false;
        loadingChannels = false;
        if (historyDialog != null) historyDialog.dispose();
        statusLabel.setText("Chưa kết nối");
        updateControls();
        if (connection != null) new Thread(connection::close, "client-close").start();
    }

    private void updateControls() {
        boolean idle = client == null;
        connectButton.setEnabled(idle);
        connectButton.setVisible(idle);
        disconnectButton.setEnabled(!idle);
        disconnectButton.setVisible(!idle);
        connectionLabel.setText(connected ? "●  " + nameField.getText().trim() : idle ? "Chưa kết nối" : "Đang kết nối...");
        connectionLabel.setForeground(connected ? Style.BLUE : Style.MUTED);
        nameField.setEnabled(idle);
        hostField.setEnabled(idle);
        portField.setEnabled(idle);
        messageField.setEnabled(ready());
        sendButton.setEnabled(ready());
        historyButton.setEnabled(ready());
        courseList.setEnabled(ready());
        createChannelButton.setEnabled(ready());
        completeCourseButton.setEnabled(ready());
        refreshChannelsButton.setEnabled(ready());
        starsBox.setEnabled(ready() && currentCourse.isComplete());
        reviewField.setEnabled(ready() && currentCourse.isComplete());
        rateButton.setEnabled(ready() && currentCourse.isComplete());
        reviewsButton.setEnabled(ready());
        JButton tabAction = tabs.getSelectedIndex() == 1 ? rateButton : sendButton;
        getRootPane().setDefaultButton(connected ? tabAction : connectButton);
    }

    private void append(JTextArea area, String text) {
        if (area.getDocument().getLength() > 100000) area.setText("");
        area.append(text + "\n");
        area.setCaretPosition(area.getDocument().getLength());
    }
}
