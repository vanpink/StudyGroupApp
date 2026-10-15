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
