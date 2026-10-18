# AGENTS.md - StudyGroupApp

## Tổng quan dự án
Ứng dụng kết nối học nhóm và hỗ trợ học tập cho sinh viên, dùng TCP Socket theo mô hình Client-Server.
Mục tiêu: sản phẩm deploy được lên VPS Linux và dùng thật (không chỉ demo).
Tính năng nổi bật (giai đoạn 6): "Cuộc đua quiz" (Study Duel) và ghép gia sư đồng đẳng (Peer-Tutor); chức năng Điểm yếu đã bị loại khỏi phạm vi theo yêu cầu ngày 19/10/2026.

## Công nghệ
- Java 17+ (Maven multi-module): `common` (giao thức, DTO, mã lỗi), `server` (TCP server, SQLite), `client` (Swing + FlatLaf).
- Package gốc: `vn.edu.studygroup.*`. Không đổi tên package.
- CSDL: SQLite (sqlite-jdbc), chỉ server truy cập. Bật `journal_mode=WAL`, `foreign_keys=ON`, `busy_timeout`.
- Cấu hình bằng file `.properties`, không hard-code đường dẫn, cổng hay mật khẩu.
- Phát triển trên Windows (run-server.cmd, run-client.cmd); deploy trên Linux (deploy/studygroup.service). Code phải chạy được cả hai nền tảng, dùng `java.nio.file.Path`, không dùng đường dẫn kiểu `C:\...` trong code.

## Kiến trúc và quy ước
- Giao thức: khung length-prefixed (4 byte độ dài big-endian + JSON UTF-8). Message gồm type, requestId, timestamp, payload. Mọi message mới phải khai báo trong `common` và ghi vào `docs/PROTOCOL.md`.
- Luồng server: `ClientHandler -> dispatcher -> handler -> service -> repository -> SQLite`.
  - handler: nhận/kiểm tra message, gọi service.
  - service: nghiệp vụ và kiểm tra quyền.
  - repository: nơi DUY NHẤT chứa SQL.
- Client: `ui/view` chỉ vẽ giao diện; `ui/controller` xử lý sự kiện; `service` gọi mạng; `session` giữ phiên hiện tại. View không gọi mạng trực tiếp.
- Thay đổi cấu trúc DB phải qua migration có version, không sửa tay file .db.

## Quy tắc bảo mật (bắt buộc)
- SQL luôn dùng PreparedStatement, không nối chuỗi.
- Server không tin client: kiểm tra đăng nhập, quyền thành viên/OWNER và kiểm tra dữ liệu ở mọi handler.
- Mật khẩu chỉ lưu dạng băm (PBKDF2/BCrypt + salt). Không bao giờ log mật khẩu, token hay nội dung tin nhắn.
- Không gửi dữ liệu nhạy cảm (đáp án quiz chưa hết giờ, hash mật khẩu...) xuống client.
- Có rate limit cho các thao tác dễ bị lạm dụng (đăng nhập, chat...).

## Quy tắc code
- Mạng và DB tuyệt đối không chạy trên EDT; cập nhật UI bằng `SwingUtilities.invokeLater`.
- Đóng tài nguyên bằng try-with-resources (socket, statement, connection, stream).
- Cấu trúc dùng chung giữa các luồng phải an toàn đa luồng.
- Xử lý ngoại lệ rõ ràng, không nuốt lỗi im lặng. Thông báo lỗi cho người dùng bằng tiếng Việt dễ hiểu.
- Có Javadoc ngắn cho class chính. Đặt tên rõ ràng, hàm ngắn, không lặp code.
- Không thêm thư viện mới nếu chưa cần; nếu thêm thì nêu lý do trong báo cáo.

## Quy trình làm việc cho mỗi giai đoạn
1. Trước mỗi yêu cầu mới, đọc lại AGENTS.md; đọc cấu trúc dự án và các file docs liên quan trước khi sửa.
2. Chỉ làm ĐÚNG phạm vi trong prompt, không tự thêm tính năng của giai đoạn sau.
3. Tự kiểm tra thật sự bằng cách chạy lệnh (không chỉ đọc code):
   - `mvn clean package` phải thành công.
   - Viết và chạy test cho nghiệp vụ mới, kể cả trường hợp lỗi và đồng thời (nhiều client).
   - Lặp "chạy -> đọc lỗi -> sửa -> chạy lại" đến khi xanh.
   - Không xóa hay làm yếu test để cho qua.
4. Cập nhật `docs/PROTOCOL.md`, `docs/ARCHITECTURE.md` và mục "Tiến độ" bên dưới.
5. Mỗi nhóm việc một commit rõ ràng, thông điệp commit nêu đúng nội dung.
6. Báo cáo cuối gồm: đã làm gì, lỗi đã tìm thấy và đã sửa, kết quả test, việc chưa làm hoặc rủi ro còn lại, cách test thủ công. Nói thật nếu có phần chưa chạy được.
7. Dừng lại để người dùng kiểm tra, không tự chuyển sang giai đoạn kế tiếp.

## Không được làm
- Không commit file `.db`, file keystore, mật khẩu, token thật.
- Không xóa dữ liệu trong `runtime/` hoặc ghi đè file cấu hình của người dùng.
- Không đổi giao thức theo cách làm hỏng tương thích mà không cập nhật version giao thức và docs.
- Không dùng thư mục `src/` ở gốc (đã bỏ) và không tạo code ngoài các module.

## Tiến độ
- [x] Giai đoạn 1-2: giao thức length-prefixed + server lõi + SQLite
- [x] Giai đoạn 3: tài khoản (đăng ký, đăng nhập, ẩn/hiện mật khẩu, ghi nhớ phiên)
- [x] Giai đoạn 4: nhóm học, chat realtime, presence, tin nhắn riêng
- [x] Giai đoạn 5 (phạm vi 18/10/2026): tài liệu theo chunk, lịch học, công việc/deadline, thông báo; Ghi chú vẫn là placeholder theo yêu cầu
- [ ] Giai đoạn 6: Cuộc đua quiz (Study Duel) + ghép gia sư đồng đẳng
- [ ] Giai đoạn 7: hoàn thiện giao diện client
- [ ] Giai đoạn 8: TLS, bảo mật, sao lưu, deploy lên VPS

Kiểm chứng GĐ3–4 ngày 15/10/2026: `mvn clean package` đạt 59/59 test (0 lỗi, 0 bỏ qua); đã chạy luồng hai tài khoản với AuthFrame/MainFrame mở thật, thử ngắt/nối lại và nhận tin bị lỡ. Giới hạn kiểm chứng và checklist thủ công ở `docs/PHASE3_4_VERIFICATION.md`; tiến độ tiếp tục ở `docs/PROGRESS.md`.

Kiểm chứng đợt tái thiết kế MainFrame/AppShell và ServerFrame ngày 17/10/2026: `mvn clean package` đạt 67/67 test (59 cũ + 8 mới, 0 lỗi/bỏ qua); đã mở server GUI + 2 client trong test TCP/controller, kiểm tra ngắt/nối lại, count và audit log; đã xem 120 ảnh sáng/tối, 3 khung, DPI 100%/150%. AuthFrame và protocol giữ nguyên. Chi tiết giới hạn tương tác thật và checklist ở `docs/UI_REDESIGN_VERIFICATION.md`. Chưa tick toàn bộ GĐ7: các tab GĐ5–6 vẫn là placeholder và chưa nghiệm thu thủ công trên máy người dùng; chưa triển khai GĐ8.

Chốt kiểm chứng ngày 17/10/2026: DashboardFlowTest dùng assumption khi headless. `mvn -B -ntp clean package -Djava.awt.headless=true` đạt 65 test, bỏ qua có chủ đích 2 test GUI (DashboardFlowTest và LauncherSmokeTest), 0 lỗi; lệnh không ép headless trên máy có display đạt 67/67, 0 bỏ qua/lỗi. Không sửa mã sản phẩm hoặc test khác. Mẫu nghiệm thu thủ công chưa được điền kết quả cụ thể, nên các mục chưa xác nhận trong báo cáo vẫn giữ nguyên. Dừng chờ người dùng xác nhận, chưa bắt đầu GĐ5.

Kiểm chứng GĐ5 ngày 18/10/2026 theo yêu cầu tiếp theo: migration 5 thêm bốn bảng, protocol v2 thêm 16 type (tổng 50), ba tab ServiceLoader và inbox/deadline bền vững. `mvn -B -ntp clean package` có display đạt 81/81 (67 cũ + 14 mới), 0 lỗi/bỏ qua; headless đạt 79, bỏ qua đúng 2 test GUI, 0 lỗi. Đã chạy hai client TCP/controller: file đúng SHA-256, thông báo realtime/offline và resume; quét deadline đồng thời/restart không trùng. Đã mở xem đủ 24 ảnh tab mới sáng/tối, rỗng/có dữ liệu, 1280×720 ở JVM scale 100%/150%. AuthFrame/AuthPanel, DTO/codec và test cũ giữ nguyên. Chi tiết giới hạn (chưa thao tác chuột/bàn phím/DPI Windows thật, backup DB chưa gồm blob), commit và checklist ở `docs/PHASE5_VERIFICATION.md`, `docs/PROGRESS.md`. Ghi chú/Duel/Điểm yếu vẫn là placeholder. Dừng chờ người dùng kiểm tra, không chuyển GĐ6.

Bảo trì cách chạy ngày 18–19/10/2026: khai báo FlatLaf 3.6.1 trực tiếp ở server/pom.xml và bổ sung hướng dẫn Terminal/Run/reload Maven trong README. Build sau sửa POM đạt 81/81, 0 lỗi/bỏ qua; hai script server/client chạy `--help` trả mã 0, server.jar chứa FlatLightLaf. Chưa xác nhận dấu đỏ trong IntelliJ đã hết sau reload trên máy người dùng. Không sửa mã Java, test, protocol hoặc schema; chi tiết ở docs/PROGRESS.md. Dừng, không sang GĐ6.
