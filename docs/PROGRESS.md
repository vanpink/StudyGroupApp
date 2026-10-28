# Bước B — gỡ mã chết đã duyệt (28/10/2026)

Nhánh `refactor` được tạo từ `before-refactor` tại `b9d3ab3`. Đợt này chỉ thực hiện R1, R2 và R4 đã duyệt; không đổi hành vi, protocol, schema, DTO, codec, SPI/ServiceLoader, POM, script hay test.

- `b9d3ab3`: commit riêng cập nhật số test GĐ5 trong AGENTS.md từ 81 lên 88 (thay đổi có sẵn trước đợt).
- `1e542d2`: xóa `client/.../ClientFrame.java` (590 dòng), `AccountFrame.java` (41 dòng), `LegacyTextClient.java` (46 dòng), sau khi tìm tham chiếu xác nhận không có người gọi ngoài cụm legacy.
- `715295b`: xóa `server/.../ui/Style.java` (152 dòng), sau khi rg toàn repo không tìm thấy tham chiếu hoặc cấu hình dùng lớp này.
- Tổng: 4 tệp, 829 dòng mã. Không sửa import/test. `ClientFrame`, `AccountFrame`, `LegacyTextClient` và server `Style` không còn trong luồng chạy; AuthFrame/AuthPanel/client Style/ThemeManager và các thành phần được bảo vệ giữ nguyên.
- Mốc trước khi xóa, sau R1, sau R2 và build cuối sau tài liệu: có display **88 đạt, 0 bỏ qua, 0 lỗi**; headless **86 đạt, 2 bỏ qua, 0 lỗi**. Hai test bỏ qua headless là `DashboardFlowTest` và `LauncherSmokeTest`.
- UiPreview trước/sau: chat có dữ liệu, Tệp và Thông báo, sáng/tối, cửa sổ 1280×720 ở scale JVM 100%. Đã mở xem từng ảnh; sáu cặp có SHA-256 giống nhau. Đây là bằng chứng render, không thay thế thao tác GUI thủ công. Ảnh: [refactor UI previews](ui-reference/refactor/).
- Không tick nghiệm thu UI polish; người dùng chưa xác nhận nghiệm thu thủ công.

## Việc tồn đọng (cố ý hoãn ngoài danh sách được duyệt)

- R3 (chuyển UI inbox và helper định dạng thời gian): hoãn vì không nằm trong danh sách được duyệt; có thể ảnh hưởng luồng thông báo và người dùng trực tiếp.
- Các helper trình bày client Style (install/header/card/label/tabs/surface/input/field/button/textArea/scroll và hằng số liên quan): sau khi bỏ ClientFrame, không còn người gọi theo rà soát tham chiếu; vẫn hoãn vì client Style bị loại khỏi phạm vi bảo vệ và các helper dùng chung auth phải giữ nguyên.
- `RequestException` đang ở tầng service dù repository sử dụng: hoãn vì chuyển loại ngoại lệ có thể đổi ranh giới lỗi/API giữa tầng.
- `ProtocolClient` dùng `AuthFailure` cho lỗi chung: hoãn vì thay loại lỗi có thể đổi xử lý lỗi và tương thích nội bộ.
- `ServerPanel` nhận trực tiếp record từ `JdbcAdminRepository`: hoãn vì đòi hỏi thay hợp đồng dashboard/repository.
- Binding event trong `AuthController`: hoãn vì thay đổi vòng đời UI có thể làm đổi hành vi đăng nhập.
- `WorkspaceContext` giữ cả hai service: hoãn vì đây là thay đổi cấu trúc/phạm vi phụ thuộc chưa được duyệt.

## Cách gộp sau khi người dùng duyệt

Nhánh hiện tại chưa được gộp. Khi xác nhận, từ `master` có thể dùng `git merge --ff-only refactor` nếu nhánh master chưa tiến thêm.

---

# Chuẩn hóa UI/UX — chốt kiểm chứng 20/10/2026

Đã commit theo thứ tự:
- `6d48f06`: gợi ý thành viên xuống dòng; điều khiển nhóm theo lựa chọn, không theo DM; thêm test và ảnh trước/sau.
- `9b00357`: gỡ placeholder Điểm yếu, icon chart, Ctrl+7; cập nhật test registry 8 → 7 (6 tab + extension).
- `2a497a0`: theme properties sáng/tối, AppTheme semantic tokens và thang font; test font tiếng Việt, trạng thái control, tương phản cũ giữ nguyên.
- `e13f096`: bỏ khẩu hiệu/khối sắp tới/protocol/RTT; Ghi chú/Duel trung tính; thống nhất tab/rail/phím tắt, dialog và Tab.
- `1b031ae`: hoàn tất regression và assertion tải xuống theo chấp thuận của người dùng; sửa harness chụp inbox và chốt 102 ảnh sáng/tối.

Đã hoàn tất phần triển khai và kiểm chứng tự động:
- JDK 17.0.15, `mvn -B -ntp clean package`: BUILD SUCCESS lúc 21:27:05 ngày 19/10, **88 đạt / 0 bỏ qua / 0 lỗi** (common 8, server 57, client 23).
- Headless: BUILD SUCCESS lúc 21:24:03 ngày 19/10, **86 đạt / 2 bỏ qua / 0 lỗi**. DashboardFlowTest/LauncherSmokeTest bỏ qua theo assumption; cả hai chạy thật và đạt khi có display.
- Đã mở xem đủ 102 ảnh cuối: 17 trạng thái × sáng/tối × 1000×640/100%, 1280×720/100% và 150%. Tỉ lệ JVM không thay thế thử DPI Windows thật.
- Chi tiết nguyên nhân/sửa, 439 tham chiếu token, giới hạn và checklist ở [UI_POLISH_VERIFICATION.md](UI_POLISH_VERIFICATION.md); [chỉ mục ảnh](ui-reference/polish/README.md).
- Test TCP trong sandbox từng bị Permission denied: connect; đã chạy lại với quyền localhost. Một assertion câu UI tải xuống được đổi theo chấp thuận rõ của người dùng, giữ nguyên so sánh byte tệp. Hai assertion số tab đổi do loại Điểm yếu. Không xóa/làm yếu các test khác.
- Không đổi AuthFrame/AuthPanel, các helper auth của Style, ThemeManager, DTO/protocol/schema hoặc mã server. Không thêm thư viện hay tính năng GĐ6. Không còn phần code đang dở; dừng để người dùng kiểm tra bản mới.

Kết quả thủ công người dùng xác nhận: bố cục chính 1920×1080, taskbar đáy, composer/gợi ý không bị che, thanh tìm kiếm, menu avatar, trạng thái kết nối. DPI máy kiểm tra chưa biết; 125%/150%, đa màn hình, taskbar cạnh khác, Linux/systemd và các thao tác khác chưa kiểm chứng. Không tự đánh dấu lỗi đã được người dùng thử lại.

## Việc tồn đọng ngoài phạm vi
- `ClientFrame`, `AccountFrame`, `LegacyTextClient` và server `ui/Style.java` đã được xóa trong đợt refactor ngày 28/10/2026 theo danh sách đã duyệt; chi tiết và kiểm chứng nằm ở phần đầu tệp này.
- AuthFrame/AuthPanel/ThemeManager và helper auth trong Style được bảo vệ; thang font/palette đăng nhập chưa đổi theo đợt desktop này.
- Các giới hạn backup blob, VPS/TLS và kiểm tra DPI/chuột/bàn phím thật giữ nguyên ở báo cáo trước.

---
# Hỗ trợ chạy IntelliJ và FlatLaf — 19/10/2026

- ServerApplication dùng FlatLightLaf trực tiếp nhưng server/pom.xml trước đây nhận thư viện gián tiếp qua common. Đã khai báo dependency trực tiếp cùng phiên bản 3.6.1 đang có; không thay mã Java hoặc test.
- Ảnh lỗi của IntelliJ chưa đủ để xác định nguyên nhân mô hình dependency trong IDE bị thiếu/cũ. Đã xác nhận lớp FlatLightLaf tồn tại trong JAR đóng gói; cần người dùng reload Maven rồi kiểm tra dấu đỏ và cấu hình Run trong IntelliJ. Chưa thao tác IDE để xác nhận hết dấu đỏ.
- Build kiểm chứng sau sửa POM: `mvn -B -ntp clean package`, kết thúc 11:26:39 ngày 18/10 theo log `launch-flatlaf-build.log`: **81 đạt / 0 bỏ qua / 0 lỗi** (common 8, server 57, client 16), gồm DashboardFlowTest và LauncherSmokeTest có display.
- Kiểm tra tiếp hai lệnh `.\run-server.cmd --help` và `.\run-client.cmd --help`: đều thoát với mã 0. Đây là kiểm tra khởi chạy script; các luồng GUI/TCP được kiểm chứng bằng bộ test phía trên, chưa xác nhận nút Run trong IntelliJ của người dùng.
- README bổ sung cách chạy server console rồi client bằng hai terminal, chạy dashboard qua ServerApplication, chọn JDK 17+ và reload Maven. Cảnh báo Typo trong file .cmd chỉ là kiểm tra chính tả, không phải lỗi thực thi.
- Đã cập nhật ARCHITECTURE, PROTOCOL và AGENTS; không đổi protocol/schema, cấu hình người dùng hoặc dữ liệu runtime. Không còn phần sửa đang dở của yêu cầu này; dừng để người dùng reload Maven và chạy thử, không sang GĐ6.

---
# Giai đoạn 5 — hoàn tất phần triển khai và kiểm chứng tự động

Cập nhật 18/10/2026 (Asia/Saigon). Chỉ làm tài liệu, lịch học, công việc/deadline và thông báo; Ghi chú, Duel, Điểm yếu vẫn là placeholder.

- `db31ed5`: thêm payload/message v2, cấu hình và migration 5 (bốn bảng mới, không sửa bảng cũ).
- `9ea392f`: repository/service/TCP, truyền file chia khối, quyền nhóm, thông báo bền vững và bộ quét chống trùng; 10 test mới server ban đầu.
- `3de9c91`: orphan cleanup, thứ tự shutdown, số liệu dashboard, thêm test GC.
- `b658260`: chặn tên Unicode vượt giới hạn sau NFKC và bổ sung test.
- `5a83f1b`: ba provider ServiceLoader, client controller/service, tiến trình/hủy file và inbox; ba test client TCP/controller.
- `29dd3fc`: UiPreview GĐ5 và 24 ảnh cuối đã mở xem từng ảnh.
- `6e0053e`: dọn dòng trắng thừa cuối sáu file mới, không thay logic/assertion.
- Commit tài liệu chốt chứa PROTOCOL/ARCHITECTURE, PHASE5_VERIFICATION, README, AGENTS và mục tiến độ này; lấy hash bằng git log.

Đã kiểm chứng:
- `mvn -B -ntp clean package` có display kết thúc 11:06:41 ngày 18/10: **81 đạt / 0 bỏ qua / 0 lỗi** (common 8, server 57, client 16).
- Lệnh thêm `-Djava.awt.headless=true` kết thúc 11:10:19: **79 đạt / 2 bỏ qua / 0 lỗi**; đúng DashboardFlowTest và LauncherSmokeTest. Đã đọc log và XML Surefire; 67 test cũ giữ nguyên.
- TCP thật và controller: file/chunk/hash/progress/cancel, hai tài khoản giao việc và nhận thông báo realtime, offline/login/resume; scanner đồng thời/restart không trùng; kiểm tra quyền người ngoài nhóm. 14 test mới.
- 24 ảnh production view, đủ Tệp/Lịch/Việc × rỗng/có dữ liệu × sáng/tối × 100%/150%, khung 1280×720; header/bộ lọc/bảng/nút cuối khung và trạng thái quá hạn đọc được.
- Đối chiếu 42 file được bảo vệ với e27be8a không có thay đổi. AuthFrame/AuthPanel, DTO cũ, codec/frame và test cũ giữ nguyên; UiPreview chỉ thêm chế độ GĐ5. Không thêm dependency, không ghi đè cấu hình hoặc xóa runtime.

Không còn phần code đang làm dở trong phạm vi được giao. Chờ người dùng chạy checklist ở [PHASE5_VERIFICATION.md](PHASE5_VERIFICATION.md). Chưa nghiệm thu bằng chuột/bàn phím/file chooser/DPI Windows thật, đa màn hình hoặc Linux/VPS. Upload chưa resume, backup dashboard chỉ gồm DB (phải sao lưu thêm blob), nội dung tab dùng Làm mới; các giới hạn khác ghi rõ trong báo cáo. Không triển khai Ghi chú/Duel/Điểm yếu hoặc sang GĐ6.

---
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
