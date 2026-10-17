# Tiến độ đợt tái thiết kế giao diện

Cập nhật 17/10/2026 (Asia/Saigon). Hoàn tất phạm vi MainFrame/AppShell và ServerFrame; dừng để người dùng kiểm tra. Giữ nguyên AuthFrame, protocol và test cũ; các tab GĐ5–6 chỉ là placeholder.

## Đợt chốt sau thiết kế — 17/10/2026

- Đã sửa DashboardFlowTest: dùng `assumeFalse(GraphicsEnvironment.isHeadless())` trước khi tạo server/cửa sổ; giữ nguyên kiểm tra nghiệp vụ và toàn bộ test khác. Không đổi mã sản phẩm.
- `mvn -B -ntp clean package -Djava.awt.headless=true`: BUILD SUCCESS lúc 12:00:22, 65 đạt / 2 bỏ qua / 0 thất bại hoặc lỗi. Bỏ qua DashboardFlowTest và LauncherSmokeTest (test thứ hai đã có assumption từ trước).
- `mvn -B -ntp clean package` với display: BUILD SUCCESS lúc 12:02:41, 67 đạt / 0 bỏ qua / 0 thất bại hoặc lỗi. Đã đọc báo cáo JUnit từng module; log cục bộ ui-headless-build.log và ui-display-build.log.
- `3248164`: lưu hai tài liệu GĐ1–2 tồn từ trước, giữ nội dung và thêm chú thích lịch sử để không nhầm với hiện trạng. `007a577`: sửa assumption test. Báo cáo, hướng dẫn headless và tiến độ nằm trong commit tài liệu chốt tiếp theo.
- Chưa có lỗi UI cụ thể hoặc kết quả thủ công đã điền: người dùng gửi lại mẫu còn `?`, `___`, `...`. Không suy ra các mục đã đạt hoặc không có lỗi; bảng trạng thái chi tiết trong UI_REDESIGN_VERIFICATION giữ các mục là chưa xác nhận.
- Dừng tại đây để người dùng cung cấp kết quả và xác nhận; chưa bắt đầu GĐ5, chưa tick GĐ7/GĐ8. Không có phần sửa code đang dở trong lượt chốt này.

## Đã làm và kiểm chứng

- Bộ token sáng/tối, component và SVG dùng chung ở common/ui; menu avatar, tìm kiếm, cột co giãn, tabs/ServiceLoader, banner, RTT, composer ghim đáy, dialog và menu theo quyền.
- Server dashboard, AdminService, metrics 60 mẫu, log ring 2.000 dòng, snapshot nền 1 giây/DB 5 giây, ngắt/khóa/mở khóa, backup SQLite nhất quán, GUI/headless.
- mvn clean package trên JDK 17: 67/67 đạt (common 8 + server 46 + client 13), không hỏng/lỗi/bỏ qua. 59 test cũ giữ nguyên; 8 test mới kiểm tra metrics/admin/log/headless/tab/layout/contrast và cửa sổ thật.
- DashboardFlowTest mở server GUI + 2 client: count tăng/giảm, ngắt qua nút dashboard và modal, banner mất kết nối, resume, audit log, đóng sạch. Thao tác listener trên EDT, không phải chuột/bàn phím vật lý.
- Xem đủ 120 ảnh cuối (2 theme × 3 khung × 2 DPI × 10 trạng thái). Đã sửa padding nút, cache renderer, cuộn ngang, bảng/log, cột phải và giới hạn kích thước preview của Windows ở DPI 150%.
- Build cuối hoàn tất 11:50 ngày 17/10/2026, 2 phút 05 giây. Hai script --help thành công; run-server.cmd với cấu hình/DB riêng trong target nhận HELLO_OK/PONG, Ctrl+C chạy shutdown hook và giải phóng server.
- Cập nhật UI_DIRECTION, README, DEPLOY, PROTOCOL, ARCHITECTURE, AGENTS và báo cáo UI_REDESIGN_VERIFICATION; danh mục ảnh trong docs/ui-reference/after/README.md.
- Log máy và báo cáo JUnit nằm ngoài commit. Không xóa runtime hoặc ghi đè cấu hình người dùng; không commit DB/token/log.

## Commit theo nhóm

- a112cce — shared desktop tokens, components, SVG.
- c08af10 — server dashboard, admin/metrics, GUI/headless và test.
- ab29eb2 — AppShell client, controller, tab registry và kiểm chứng GUI.
- 2cec4bb — sửa kích thước tiện ích preview và --help khi script thêm --headless.
- Commit tài liệu/120 ảnh: xem git log --oneline -- docs/PROGRESS.md; file này nằm cùng báo cáo và ảnh cuối.

## Phần chưa kiểm chứng / bước tiếp theo của người dùng

- Chưa thử chuột/bàn phím vật lý, toàn bộ Tab/focus/hover, DPI Windows 125%, đổi DPI khi đang chạy, đa màn hình/taskbar khác vị trí hoặc Linux/systemd/VPS thật.
- Dashboard danh sách users/groups tối đa 1.000 dòng; backup 30 bản hiển thị; chưa phân trang quản trị hay khôi phục. Tìm thành viên giới hạn nhóm đang mở. Các giới hạn GĐ4 trước đây vẫn còn.
- Chạy checklist trong docs/UI_REDESIGN_VERIFICATION.md và xem ảnh trước/sau. Chưa tick toàn bộ GĐ7/GĐ8 và không tự làm tiếp GĐ5+.
- Hai thay đổi có trước ở tests/integration/README.md và docs/PROJECT_TREE.txt đã được lưu trong commit 3248164 của đợt chốt, kèm ghi chú lịch sử; không xóa nội dung cũ.

---
# Tiến độ tiếp tục Giai đoạn 3–4

Cập nhật: 15/10/2026 (Asia/Saigon). Trạng thái: **hoàn tất đợt sửa client + tài liệu GĐ3–4, dừng để người dùng kiểm tra**. Không triển khai GĐ5+.

## Đã xong

- Đọc AGENTS.md; kiểm tra git status, git log --oneline -10, git diff --stat trước khi sửa. Git lúc tiếp tục chỉ có aff378f, toàn bộ phần triển khai trước còn chưa commit.
- Giữ nguyên code đã chạy tốt: MainController, AuthController, ClientApplication Swing, ChatClient v2, giao diện tài khoản/nhóm/chat, reconnect và token.
- mvn clean package ngày 15/10/2026: common 8 + server 42 + client 9 = **59 test đạt; 0 hỏng, 0 lỗi, 0 bỏ qua**. Log: resume-build.log (không commit log).
- Test đầu-cuối qua controller thật/TCP thật: đăng ký, đăng nhập, tạo nhóm, tham gia mã, chat hai chiều/DM, sửa/xóa, token, relay ngắt mạng và nhận tin bị lỡ.
- Test gửi lại sau rate limit, lịch sử 510 tin/giới hạn hiển thị 500, validate form/response, xóa char[] mật khẩu, dọn worker/reader.
- Chạy lại riêng E2E với AuthFrame/MainFrame mở thật: **1/1 đạt**, không cộng lặp vào 59 test. Log: resume-window-test.log; đã xem ảnh render client/target/ui-preview/workspace-dark.png.
- run-server.cmd chạy thật với DB/cấu hình riêng dưới server/target/script-smoke, nhận HELLO_OK/PONG; Ctrl+C chạy shutdown hook và Server stopped.
- run-client.cmd --help thành công; LauncherSmokeTest gọi entry point thật, mở AuthFrame và kết nối server.
- PROTOCOL.md v2 và ARCHITECTURE.md có tầng/luồng/ER; đối chiếu đủ 34 MessageType và 29 ErrorCode.
- Hoàn tất PHASE3_4_VERIFICATION.md, README và AGENTS.md (GĐ3–4 đã kiểm chứng; đọc AGENTS trước mỗi yêu cầu).
- So sánh SHA-256: **66 file common/server không đổi, không xóa file nào** trong lần tiếp tục. Không sửa logic server, không xóa/làm yếu test cũ.

## Commit theo nhóm

- `672c20a` — ghi nhận nguyên trạng common/server và Maven nền đã kiểm chứng từ các giai đoạn trước (vốn chưa commit).
- `0a17ae7` — hoàn tất client tài khoản/nhóm/chat/presence, entry point và script chạy; ghi nhận bỏ src/Main.java thừa đã được xóa trước đó.
- `c3c019c` — test client/controller, TCP relay, bảo vệ EDT/token/payload và cửa sổ thật.
- Commit tài liệu hoàn tất: xem `git log --oneline -- docs/PROGRESS.md` (file này nằm cùng commit với báo cáo, giao thức, kiến trúc và AGENTS.md).

Không commit DB/runtime, token thật, log hay ảnh trong target. Không push remote.

## Đang dở

Không còn hạng mục lập trình/tài liệu bắt buộc trong đợt này. Những mục chưa kiểm chứng bằng thao tác vật lý được ghi rõ trong báo cáo; không tự chuyển sang giai đoạn sau.

## Việc kế tiếp dành cho người kiểm tra

Làm checklist ở PHASE3_4_VERIFICATION.md: Tab/Enter và Caps Lock thực, các menu/hộp thoại quản lý nhóm, nhiều mức DPI; dùng hai client và thử dừng/chạy lại server. Chỉ tiếp tục sửa nếu có yêu cầu mới.

## Giới hạn và thay đổi ngoài phạm vi còn giữ nguyên

- Unread nhóm bền vững trên server; unread DM đếm push trong phiên client vì API v2 chưa có mốc đọc DM bền vững.
- Reconnect tải trang mới nhất; tin cũ hơn xem bằng cuộn lên. Outbox chỉ ở RAM; một token ghi nhớ cho mỗi endpoint/thư mục người dùng.
- Chưa kiểm chứng Linux/VPS hay mọi DPI. TLS/deploy thuộc GĐ8.
- Những thay đổi cũ ở deploy/studygroup.service, docs/DEPLOY.md, docs/UI_DIRECTION.md, tests/integration/README.md và docs/PROJECT_TREE.txt được giữ nguyên ngoài các commit hoàn tất này; không phải lỗi build hoặc phần code client chưa lưu.
