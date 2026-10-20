# Kiểm chứng chuẩn hóa UI/UX — 19/10/2026

Chốt báo cáo ngày 20/10/2026; các lượt build và ảnh dưới đây được thực hiện ngày 19/10/2026.

## Phạm vi và bằng chứng

Sửa hai lỗi đã báo, gỡ Điểm yếu, chuẩn hóa trình bày desktop và dọn UX client. Không triển khai Ghi chú, Duel, Peer-Tutor hay AI. Ghi chú/Duel **giữ tab**, chỉ có một câu trung tính. Không đổi DTO, codec/frame TCP, protocol v2, schema hoặc logic server.

AuthFrame, AuthPanel, ThemeManager giữ nguyên byte so với `0496d37`; ba helper authLabel/authButton/refresh trong Style giữ nguyên. Phần legacy của Style chỉ chuyển tham chiếu màu/font sang token desktop. Không áp dụng palette/font mới lên đăng nhập một cách gián tiếp.

Đây là bằng chứng từ unit/integration test và UiPreview render các view sản phẩm, **không phải nghiệm thu chuột/bàn phím/DPI Windows thật**.

## Trước và sau

| Vấn đề | Nguyên nhân | Bản sửa / bằng chứng |
|---|---|---|
| Gợi ý thành viên thành “Chọn nhóm để xem thàn…” | JLabel một dòng trong cột hẹp | JTextArea chỉ đọc, wrap theo từ, hai dòng; UiPolishTest.memberHintWrapsWithoutEllipsis và ảnh empty ở step1 |
| Thành viên/Cài đặt nhóm còn bấm khi chưa chọn nhóm hoặc mở DM | Toggle không theo selection; settings được bật chung với gửi tin | groupControls dùng trạng thái nhóm/online, tooltip khi disabled; test chuyển chưa chọn → nhóm → offline → chưa chọn, bật DM không bật settings |
| Tab Điểm yếu, icon chart và Ctrl+7 | Placeholder chỉ ở UI, không có DTO/bảng riêng | Xóa entry, nhánh thứ tự, asset SVG; không có migration hoặc thay protocol |
| Thứ tự hàng tab khác rail | Hai vòng gán phím tắt | Registry sắp theo navigationOrder; cả tab/rail/Ctrl+1…6 dùng cùng thứ tự Chat/Lịch/Việc/Tệp/Ghi chú/Duel |
| Màu, font, padding phân tán | Các view tự chọn literal | Hai theme properties và AppTheme; Ui primitives áp dụng token, tests giữ contrast 4.5:1 |
| Nội dung giống demo | Khẩu hiệu, Sắp tới, logo S/G, placeholder quảng bá | Chỉ tên StudyGroup; bỏ khối Sắp tới, khẩu hiệu trong chat/Tệp/Lịch/Việc, icon trang trí và nút đính kèm không hoạt động |
| Status chứa protocol/RTT | Chi tiết vận hành được đưa lên UI | Chỉ Đã kết nối / Đang kết nối lại / Mất kết nối; callback latency không ghi đè trạng thái offline |
| Nhập nhiều dòng khó nhận biết / Tab nhập ký tự tab | JTextArea mặc định không có viền và giữ Tab | Viền token, focus rõ, Tab/Shift+Tab chuyển điều khiển; Enter vẫn xuống dòng ở form, composer giữ xử lý Enter/Shift+Enter cũ |
| Mã mời mở hộp thoại chỉ để thông báo | JOptionPane dùng cho thông tin nhỏ | Hiện ở dòng thông báo; sửa tin/chọn thành viên dùng cùng Dialogs, xác nhận đổi quyền/kick nêu hậu quả |
| Người dùng không rõ lúc đang lưu | Mutation tài liệu/lịch/việc chỉ disable nút | Hiện Đang xử lý; truyền tệp giữ thanh tiến trình/hủy; tạo/tham gia/cập nhật nhóm có trạng thái chờ |

Lỗi phát hiện trong vòng kiểm chứng: ảnh inbox ban đầu trống vì component danh sách của dialog chưa có peer khi render ngoài màn hình; UiPreview khởi tạo/giải phóng peer trước/sau chụp và giữ fixture nút giống controller. Đây là sửa harness, không thay nghiệp vụ thông báo. Ngoài ra, test TCP trong sandbox bị `Permission denied: connect`; chạy lại với quyền localhost, không sửa assertion. Một lượt build bị lệch thời điểm biên dịch common/client khi bổ sung token, đã chạy lại reactor sạch trên nguồn chốt. Không có sửa nghiệp vụ server hoặc dữ liệu runtime.

## Token và rà soát mã

- Màu desktop: `common/src/main/resources/theme/StudyGroupLight.properties` và `StudyGroupDark.properties`. Các tệp tương thích FlatPropertiesLaf; test nạp và so màu với token sản phẩm.
- AppTheme là lớp duy nhất định nghĩa kích thước desktop, spacing 4/8/12/16/24, radius và thang chữ 12/13/14/16/20. Font Segoe UI; test canDisplayUpTo với tiếng Việt có dấu ở đủ năm cỡ.
- Các cặp chữ/nền chính sáng/tối giữ test contrast >= 4.5:1 trong WorkspaceTest, không đổi test này.
- Các view client ngoài Auth không còn `new Color(...)` hoặc `new Font(...)`; nhóm màu có tên surface/onSurface/primary/danger/border, hover/pressed/disabled. Kích thước cửa sổ, danh sách, bảng, icon, padding đi qua token. Số hàng/cột mô hình, chỉ số, phần trăm tiến trình và giới hạn nghiệp vụ không phải token thiết kế.
- Ngoại lệ được bảo vệ: AuthFrame/AuthPanel/ThemeManager, BrandPanel/FormField/LineIcon và helper auth của Style giữ diện mạo cũ. Không tuyên bố đã chuẩn hóa màn đăng nhập.
- Kiểm kê bằng `rg` và đối chiếu với `0496d37`: **439 tham chiếu AppTheme thêm** tại các view/helper dưới đây (cả thay literal và cấu hình trạng thái mới, không phải 439 token khác nhau). Không tính số dòng diff là số token.

| Tệp | Tham chiếu token thêm |
|---|---:|
| AccountFrame.java | 21 |
| AppShell.java | 108 |
| ClientFrame.java | 72 |
| GroupDialogs.java | 17 |
| LearningForms.java | 9 |
| LearningPanel.java | 30 |
| MainPanel.java | 58 |
| NotificationsPanel.java | 11 |
| Ui.java | 108 |
| Dialogs.java | 5 |


## Test

Đã chạy reactor sạch bằng JDK **17.0.15**, đọc log và tổng hợp XML Surefire trước khi lượt kế tiếp ghi đè báo cáo:

| Chế độ | common đạt | server đạt | client đạt | Bỏ qua | Lỗi/thất bại |
|---|---:|---:|---:|---:|---:|
| Có display | 8 | 57 | 23 | 0 | 0 |
| Headless | 8 | 57 | 21 | 2 | 0 |

- `mvn -B -ntp clean package`: **BUILD SUCCESS**, 88 đạt, kết thúc **21:27:05 ngày 19/10/2026** (UTC+7).
- `mvn -B -ntp clean package '-Djava.awt.headless=true'`: **BUILD SUCCESS**, 86 đạt/2 bỏ qua, kết thúc **21:24:03 ngày 19/10/2026** (UTC+7).
- Hai test bỏ qua đúng là DashboardFlowTest và LauncherSmokeTest, qua assumption headless sẵn có. Trên display cả hai chạy thật và đạt, không skip.
- Tổng 88 test gồm 81 test có sẵn và 7 test mới. Các test TCP/controller về chat, nối lại, tài liệu và thông báo vẫn chạy trong toàn bộ suite.
- Log cục bộ: `ui-polish-display-build.log`, `ui-polish-headless-build.log`; tổng XML headless lưu trước lượt display trong `ui-polish-headless-counts.log`. Các log/target được gitignore; không commit dữ liệu runtime.

Test cũ được đổi có giới hạn:
- `WorkspaceTest.registrySupportsNewTabAndLifecycleWithoutShellChanges`: số tab sau thêm extension **8 → 7**, vì bỏ Điểm yếu; assertion chống trùng và lifecycle giữ nguyên.
- `LearningClientTest.validatesServerRowsAndFormsWithoutChangingAuthViews`: số tab sản phẩm **7 → 6**, cùng lý do; kiểm tra provider, dữ liệu và Auth giữ nguyên.
- `LearningClientTest.registeredTabsTransferAndAssignmentsUpdateInboxAcrossResume`: người dùng đã cho phép đổi duy nhất chuỗi chờ thông báo **SHA-256 → Đã tải xuống tài liệu** theo câu UI mới. So sánh toàn bộ byte tệp bằng `assertArrayEquals` và các assertion còn lại giữ nguyên.
- Không sửa DashboardFlowTest hoặc LauncherSmokeTest; cả hai giữ assumption headless.

Hai assertion cũ về số tab và câu thông báo đã được phát hiện khi chạy toàn bộ suite; cập nhật kỳ vọng theo phạm vi được cho phép, không bỏ kiểm tra truyền tệp hay nghiệp vụ.

Test mới:
- UiPolishTest (4): điều khiển theo nhóm/DM/offline, gợi ý wrap, đủ sáu shortcut và không còn Ctrl+7/chart, status không có RTT/protocol và Tab của composer.
- DesktopThemeTest (3): tệp theme hợp lệ với FlatLaf, đủ glyph tiếng Việt trên thang chữ, cấu hình hover/pressed/focus/disabled và focusable cho các loại nút.
- UiPreview/PolishPreview là tiện ích chụp, không tính vào số test.

## Ảnh UiPreview

[Thư mục bằng chứng](ui-reference/polish/): before (trước đợt), step1/step2/step3 (từng commit), after (bản cuối). Ảnh rỗng/có dữ liệu của chat, Tệp/Lịch/Việc; offline; tạo/tham gia/cài đặt nhóm; Ghi chú/Duel; inbox và form lịch/công việc. Dữ liệu cố định để đánh giá trình bày, không phải dữ liệu người dùng.

Đã chụp và mở xem từng ảnh trong **102 ảnh cuối**: 17 trạng thái × sáng/tối × 1000×640 ở 100%, 1280×720 ở 100% và 150%. [Chỉ mục đủ 102 ảnh](ui-reference/polish/README.md) có liên kết theo màn hình/theme/kích thước. 42 ảnh dialog/offline được mở xem lại sau sửa harness. DPI là `sun.java2d.uiScale` của JVM; không đồng nghĩa đã thao tác ở Windows Display Scale thật. Root được layout ngoài màn hình để tránh Windows ép kích thước cửa sổ ở DPI cao; PNG không gồm toàn bộ viền native.

Ma trận tập trung MainFrame và các tab/dialog client đang sửa; không chụp lại Auth được bảo vệ hoặc dashboard không sửa view. Dashboard vẫn chạy test GUI thực khi có display. Ô mô tả/ghi chú trong form lịch/việc có vùng nhìn thấp ở khung nhỏ và cần cuộn khi nhập nhiều dòng; giữ trong checklist thử thủ công.

```powershell
java '-Dsun.java2d.uiScale=1' -cp 'client/target/test-classes;client/target/client.jar;server/target/server.jar' vn.edu.studygroup.client.UiPreview docs/ui-reference/polish/after 1.0 polish all
java '-Dsun.java2d.uiScale=1.5' -cp 'client/target/test-classes;client/target/client.jar;server/target/server.jar' vn.edu.studygroup.client.UiPreview docs/ui-reference/polish/after 1.5 polish all
```

## Kết quả thủ công và checklist

Đã được người dùng báo đạt: bố cục chính 1920×1080, taskbar đáy; ô nhập và dòng gợi ý không bị che; thanh tìm kiếm; menu avatar; trạng thái kết nối. Chưa xác định DPI của máy kiểm tra. Không đánh dấu các kết quả này là thử lại bản polish mới.

- [ ] Mở client nhưng chưa chọn nhóm: gợi ý đầy đủ xuống dòng; Cài đặt nhóm/Thành viên disabled và tooltip rõ.
- [ ] Chọn nhóm: hai nút hoạt động; chuyển DM hoặc rời nhóm: không mở cài đặt nhóm cũ. Offline không sửa nhóm được.
- [ ] Ctrl+1…6 lần lượt Chat/Lịch/Việc/Tệp/Ghi chú/Duel; Ctrl+7 không làm gì. Không còn tab/icon Điểm yếu.
- [ ] Chat hai chiều, Enter gửi/Shift+Enter xuống dòng, Tab/Shift+Tab, sửa/xóa/gửi lại tin; Ctrl+K và tìm thành viên.
- [ ] Tạo/tham gia/cài đặt nhóm; kiểm tra focus ban đầu, Enter/Esc, dữ liệu sai; xác nhận xóa/rời/chuyển chủ/kick nêu hậu quả.
- [ ] Tệp: tải lên/xuống, tiến trình/hủy, xóa; Lịch: tạo/sửa/xóa và ngày kết thúc sai; Việc: giao/lọc/trạng thái/quá hạn; inbox đánh dấu đọc.
- [ ] Đổi theme, hover/pressed/focus/disabled, mở lại giữ lựa chọn; kiểm tra dấu tiếng Việt và chữ dài có tooltip.
- [ ] Ngắt/nối lại: banner và status đúng, nhận tin bị lỡ; stale ping không đổi offline thành online.
- [ ] 1000×640, 1280×720, 1920×1080; Windows 125%/150%, đa màn hình, taskbar cạnh khác.
- [ ] Dashboard trên máy thật; headless/Ctrl+C; Linux/systemd trên VPS.

## Giới hạn

- Chưa kiểm chứng chuột/bàn phím vật lý, toàn bộ thứ tự focus trong môi trường người dùng, DPI Windows thật 125%/150%, đổi DPI lúc chạy, đa màn hình/taskbar khác hoặc Linux/systemd. Test/ảnh không thay thế các mục này.
- Auth và các view legacy không được nghiệm thu lại như tính năng mới. ClientFrame/AccountFrame cũ chưa xóa hoặc di chuyển; ghi ở PROGRESS.
- Ghi chú/Duel chưa có nghiệp vụ; không có chức năng Điểm yếu. Không sang GĐ6.
- Không thêm dependency; không đổi cấu hình, SQL/schema, protocol, mật khẩu hoặc dữ liệu runtime.

## Commit

| Commit | Nội dung |
|---|---|
| `6d48f06` | Gợi ý thành viên xuống dòng, điều khiển theo nhóm được chọn |
| `9b00357` | Gỡ Điểm yếu và đánh số lại điều hướng |
| `2a497a0` | Theme properties, token màu/kích thước/font và test |
| `e13f096` | Dọn nội dung, status, hộp thoại và UX |
| `1b031ae` | Chốt regression, assertion được cho phép, tiện ích chụp và ma trận ảnh |

Commit tài liệu cuối lấy bằng `git log -1 --oneline -- docs/UI_POLISH_VERIFICATION.md` (tránh tự ghi hash của chính commit). Không còn phần triển khai dang dở trong phạm vi đợt này; nghiệm thu thủ công vẫn chờ người dùng. Giữ ô tiến độ nghiệm thu UI polish chưa tick trong AGENTS.
