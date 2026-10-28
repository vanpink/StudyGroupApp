# AGENTS.md - StudyGroupApp

Tệp này là quy tắc làm việc cố định cho AI lập trình (Codex). Đọc kỹ trước MỖI yêu cầu. Giữ tệp ngắn gọn: chi tiết kiểm chứng và nhật ký nằm trong `docs/`, không chép vào đây.

## 1. Tổng quan và mục tiêu
- Ứng dụng kết nối học nhóm và hỗ trợ học tập cho sinh viên, dùng TCP Socket theo mô hình Client-Server. Đồ án cơ sở 4, phát triển từ StudyGroupApp của học phần Lập trình mạng.
- Mục tiêu cuối: server deploy được lên VPS Linux và dùng thật (không chỉ demo); client phát cho sinh viên chạy trên Windows.
- Chức năng đã xong: tài khoản, nhóm, chat, tin nhắn riêng, tài liệu, lịch học, công việc/deadline, thông báo, dashboard quản trị.
- Chức năng còn lại: Ghi chú, Cuộc đua quiz (Study Duel), ghép gia sư đồng đẳng (Peer-Tutor).
- Chức năng "Điểm yếu" đã bị LOẠI BỎ (yêu cầu ngày 19/10/2026): không làm, không để lại tab, phím tắt, chuỗi giao diện hay mã liên quan.
- Đề cương nộp có thêm trợ lý AI (tóm tắt, sinh câu hỏi) và gợi ý ghép nhóm. Chưa có quyết định về thời điểm làm; không tự làm, hỏi người dùng.

## 2. Công nghệ
- Java 17+, Maven multi-module: `common` (giao thức, DTO, mã lỗi), `server` (TCP server, SQLite), `client` (Swing + FlatLaf). Package gốc `vn.edu.studygroup.*`, không đổi tên.
- CSDL SQLite (sqlite-jdbc), chỉ server truy cập. Bật `journal_mode=WAL`, `foreign_keys=ON`, `busy_timeout`.
- Cấu hình bằng `.properties`; không hard-code đường dẫn, cổng, mật khẩu, giới hạn kích thước.
- Phát triển trên Windows (`run-server.cmd`, `run-client.cmd`), deploy trên Linux (`deploy/studygroup.service`, Docker theo đề cương). Dùng `java.nio.file.Path`, không dùng đường dẫn kiểu `C:\...` trong mã.
- Không thêm thư viện mới nếu chưa thật cần; nếu thêm thì nêu lý do và hỏi trước.

## 3. Kiến trúc và quy ước
- Giao thức: khung length-prefixed (4 byte độ dài big-endian + JSON UTF-8). Message gồm type, requestId, timestamp, payload. Mọi message mới khai báo trong `common` và ghi vào `docs/PROTOCOL.md`. Chỉ THÊM, tương thích ngược; muốn sửa message cũ phải hỏi người dùng.
- Luồng server: `ClientHandler -> dispatcher -> handler -> service -> repository -> SQLite`.
    - handler: nhận/kiểm tra message, gọi service.
    - service: nghiệp vụ và kiểm tra quyền.
    - repository: nơi DUY NHẤT chứa SQL.
- Client: `ui/view` chỉ vẽ; `ui/controller` xử lý sự kiện; `service` gọi mạng; `session` giữ phiên. View không gọi mạng trực tiếp.
- Mỗi tab client là một `WorkspaceTab` đăng ký qua ServiceLoader; thanh điều hướng và tab dùng chung một registry.
- Thay đổi cấu trúc DB chỉ qua migration có số phiên bản, không sửa bảng cũ, không sửa tay file `.db`.

## 4. Tổ chức mã theo tính năng
- Mỗi tính năng nằm trong gói riêng theo tính năng (server: handler/service/repository của tính năng đó; client: tab + view + controller của tính năng đó). Tính năng mới KHÔNG được sửa mã của tính năng khác, trừ các điểm đăng ký chung (ServiceLoader, bảng định tuyến message, migration).
- Phần dùng chung chỉ nằm ở `common` và lớp hạ tầng đã có (phiên, kiểm tra quyền, token giao diện). Không sao chép mã giữa các tính năng.
- Không tách module Maven riêng cho từng tính năng.
- Quy tắc này áp dụng cho MÃ MỚI. Không di chuyển hàng loạt mã cũ giữa các đợt làm tính năng; việc dọn cấu trúc làm một lượt riêng khi người dùng yêu cầu (có 80+ test làm lưới an toàn).
- Tính năng mới (Ghi chú, Duel, Peer-Tutor...) viết thẳng vào gói `features/<tên>` (server: handler/service/repository; client: ui/controller, ui/view, ui/tab, service). Mã cũ giữ nguyên vị trí, không di chuyển hàng loạt.
- Không để mã chết, mã thử nghiệm, TODO bỏ lửng hay file tạm trong repo.

## 5. Bảo mật (bắt buộc)
- SQL luôn dùng PreparedStatement.
- Server không tin client: kiểm tra đăng nhập, quyền thành viên/OWNER/Admin và dữ liệu ở mọi handler.
- Mật khẩu chỉ lưu dạng băm (PBKDF2/BCrypt + salt). Không bao giờ log mật khẩu, token hay nội dung chat/tài liệu.
- Không gửi dữ liệu nhạy cảm xuống client (đáp án quiz chưa hết giờ, hash...).
- Tệp tải lên: làm sạch tên, chống path traversal, giới hạn kích thước và đuôi file theo cấu hình, lưu ngoài DB (chỉ metadata + hash trong DB).
- Rate limit cho thao tác dễ bị lạm dụng (đăng nhập, chat, tải lên...).
- Khóa tài khoản bởi quản trị: đóng phiên, thu hồi token; thông báo riêng "liên hệ quản trị", khác quy tắc khóa sai mật khẩu 5 phút.

## 6. Quy tắc code
- Mạng, DB và IO nặng tuyệt đối không chạy trên EDT; cập nhật UI bằng `SwingUtilities.invokeLater`.
- Đóng tài nguyên bằng try-with-resources. Cấu trúc dùng chung giữa luồng phải an toàn đa luồng.
- Không nuốt lỗi im lặng. Thông báo lỗi cho người dùng bằng tiếng Việt tự nhiên, nêu nguyên nhân và cách xử lý.
- Javadoc ngắn cho class chính, đặt tên rõ, hàm ngắn, không lặp code.

## 7. Giao diện và trải nghiệm (client + dashboard)
- Client dùng Swing + FlatLaf nên KHÔNG dùng CSS. "Style chuẩn" = tệp theme FlatLaf (sáng/tối) + lớp token đặt tên theo ngữ nghĩa (surface, onSurface, primary, danger, border; spacing 4/8/12/16/24; radius; thang chữ 12/13/14/16/20; một họ font).
- Không hard-code màu hoặc số kích thước trong mã view; mọi thứ qua token. Màu chữ/nền chính giữ tương phản 4.5:1 ở cả hai theme (có test).
- Lưới 8 px, căn lề thẳng hàng, một bộ icon SVG duy nhất cùng nét và cỡ.
- Mọi điều khiển có hover, pressed, focus rõ, disabled; thứ tự Tab hợp lý; hộp thoại: Enter xác nhận, Esc hủy, nút chính bên phải.
- Nút chỉ bấm được khi hợp lệ (ví dụ chưa chọn nhóm thì vô hiệu hóa Cài đặt nhóm/Thành viên, kèm tooltip). Chữ dài thì xuống dòng hoặc tooltip, không cắt khi còn chỗ.
- Thao tác chạy lâu có chỉ báo tiến trình; thao tác phá hủy có xác nhận nêu hậu quả; thông báo nhỏ không chặn thì không dùng hộp thoại.
- KHÔNG đưa vào giao diện người dùng: chỉ số kỹ thuật (phiên bản giao thức, độ trễ ms), khẩu hiệu quảng cáo, khối "tính năng sắp có", emoji trang trí. Trạng thái rỗng chỉ một dòng mô tả ngắn và đúng hành động tiếp theo. Status bar chỉ hiện Đã kết nối / Đang kết nối lại / Mất kết nối.
- Văn bản thống nhất thuật ngữ, viết hoa đầu câu, không dấu chấm than thừa.
- Tab chưa làm hiển thị trạng thái rỗng trung tính hoặc được ẩn; không hứa hẹn tính năng trên giao diện.
- AuthFrame, AuthPanel, Style/ThemeManager của màn đăng nhập: chỉ sửa khi người dùng yêu cầu rõ.

## 8. Nhẹ khi chạy trên VPS
- Chỉ server chạy trên VPS, chế độ headless (`--headless`), phải chạy ổn định trên VPS khoảng 1 GB RAM.
- Mọi giới hạn cấu hình được: bộ nhớ JVM khuyến nghị (-Xms/-Xmx đặt trong service/Docker), kích thước tệp tải lên, số kết nối, số dòng log, số bản sao lưu.
- Log có xoay vòng; không để vòng lặp quét/đồng bộ nền gây tải khi rảnh.
- Sao lưu SQLite bằng VACUUM INTO; ghi rõ trong tài liệu phần tệp tải lên (blob) có được sao lưu không.
- Ở GĐ8: đo RAM, CPU và dung lượng thực tế trên VPS để đưa vào báo cáo.

## 9. Quy trình cho mỗi yêu cầu
1. Đọc lại AGENTS.md, cấu trúc dự án và các tệp docs liên quan trước khi sửa.
2. Chỉ làm ĐÚNG phạm vi yêu cầu; không tự thêm tính năng của giai đoạn sau, không tự tái cấu trúc.
3. Tự kiểm tra bằng cách chạy lệnh, không chỉ đọc mã:
    - `mvn -B -ntp clean package` phải thành công (JDK 17).
    - Viết và chạy test cho nghiệp vụ mới, gồm trường hợp lỗi, phân quyền (người ngoài nhóm bị từ chối) và đồng thời (nhiều client).
    - Lặp "chạy -> đọc lỗi -> sửa -> chạy lại" đến khi xanh. Không xóa hay làm yếu test để cho qua.
    - Test GUI dùng `assumeFalse(GraphicsEnvironment.isHeadless())`: bỏ qua có chủ đích khi headless, nhưng phải chạy thật khi có display. Báo cáo cả số đạt lẫn số bỏ qua ở hai chế độ.
    - Ảnh giao diện: dùng UiPreview, mở xem từng ảnh trước khi báo cáo.
4. Cập nhật `docs/PROTOCOL.md`, `docs/ARCHITECTURE.md`, `docs/PROGRESS.md` và mục Tiến độ bên dưới.
5. Mỗi nhóm việc một commit nhỏ, thông điệp nêu đúng nội dung. Cuối cùng chạy `git status` và `git log --oneline`, xác nhận không còn thay đổi chưa commit.
6. Báo cáo cuối gồm: đã làm gì, lỗi đã tìm thấy và đã sửa, kết quả test, việc chưa làm hoặc rủi ro còn lại, cách test thủ công.
7. Dừng để người dùng kiểm tra, không tự chuyển sang giai đoạn kế tiếp.

## 10. Báo cáo trung thực
- Phân biệt rõ: bằng chứng từ test tự động và ảnh UiPreview KHÁC với thao tác chuột/bàn phím thật trên máy người dùng. Mục chưa kiểm chứng (DPI Windows thật, 125%/150%, đa màn hình, taskbar cạnh khác, Linux/systemd, Caps Lock...) giữ nguyên trạng thái "chưa kiểm chứng".
- Chỉ đánh dấu mục thủ công là đạt khi người dùng đã báo kết quả. Không tự điền hộ.
- Nói thật nếu có phần chưa chạy được hoặc chưa kiểm tra.

## 11. Tài liệu và tệp trong repo
- Giữ các tệp docs: ARCHITECTURE, PROTOCOL, DEPLOY, PROGRESS, UI_DIRECTION và các tệp `*_VERIFICATION` (làm bối cảnh cho các lượt sau và bằng chứng cho báo cáo). Không xóa; khi cần dọn thì chuyển vào `docs/archive/` và báo người dùng.
- `target/`, `out/`, `runtime/`, tệp `.db` và `.db-wal/.db-shm` nằm trong `.gitignore`, không commit. `runtime/` chứa dữ liệu thật: không xóa, không ghi đè cấu hình của người dùng.
- Không mở hay sửa tệp `.db` bằng trình soạn thảo văn bản; xem bằng công cụ SQLite (DB Browser, DBeaver, `sqlite3`). Không copy riêng tệp `.db` khi server đang chạy; dùng chức năng sao lưu.
- Không dùng thư mục `src/` ở gốc, không tạo mã ngoài các module.

## 12. Không được làm
- Không commit `.db`, keystore, mật khẩu, token thật.
- Không đổi protocol/schema theo cách làm hỏng tương thích mà không có migration, nâng version và cập nhật docs.
- Không sửa hay xóa test cũ để cho qua (chỉ sửa test thuộc tính năng đã bị loại bỏ, và phải nêu rõ trong báo cáo).
- Không làm việc ngoài phạm vi, không dùng thao tác phá hủy (xóa runtime, reset DB, push --force) nếu chưa được yêu cầu rõ.

## 13. Xử lý yêu cầu phát sinh
- Yêu cầu mới mâu thuẫn với quy tắc trong tệp này hoặc với tài liệu giao thức/schema: dừng, nêu mâu thuẫn và hỏi người dùng, không tự chọn.
- Yêu cầu mơ hồ: nêu giả định ngắn gọn rồi làm phần chắc chắn; chỉ hỏi khi giả định sai có thể gây mất dữ liệu hoặc làm lại lớn.
- Khi người dùng đặt một quy tắc lâu dài ("từ nay...", "luôn..."), thêm vào đúng mục của tệp này (giữ ngắn gọn) và báo đã thêm; quy tắc chỉ cho một lượt thì không thêm.
- Khi người dùng đổi ý (loại bỏ hay thêm chức năng), cập nhật mục 1 và Tiến độ, đồng thời gỡ sạch mọi dấu vết của phần bị loại.
- Việc ngoài phạm vi phát hiện được (lỗi, nợ kỹ thuật): ghi vào `docs/PROGRESS.md` mục "Việc tồn đọng", không tự sửa.

## 14. Tiến độ (tóm tắt; chi tiết ở docs/PROGRESS.md và các tệp *_VERIFICATION)
- [x] GĐ1-2: giao thức length-prefixed, server lõi, SQLite
- [x] GĐ3: tài khoản (đăng ký, đăng nhập, ghi nhớ phiên)
- [x] GĐ4: nhóm học, chat realtime, presence, tin nhắn riêng
- [x] Đợt tái thiết kế MainFrame/AppShell và ServerFrame (dashboard, khóa/ngắt, sao lưu, headless)
- [x] GĐ5: tài liệu theo chunk, lịch học, công việc/deadline, thông báo (88 test có display; headless bỏ qua 2 test GUI)
- [ ] Đợt chuẩn hóa UI/UX và gỡ "Điểm yếu": triển khai/test/ảnh xong (88 đạt có display; 86 đạt/2 bỏ qua headless); chờ người dùng nghiệm thu, xem UI_POLISH_VERIFICATION.
- [ ] GĐ6: Ghi chú, Cuộc đua quiz (Study Duel), ghép gia sư đồng đẳng (Peer-Tutor)
- [ ] GĐ7: hoàn thiện giao diện client, nghiệm thu thủ công trên máy người dùng
- [ ] GĐ8: TLS, bảo mật, sao lưu (gồm tệp tải lên), Docker/deploy lên VPS, đo tài nguyên
- Chưa quyết định: trợ lý AI và gợi ý ghép nhóm (có trong đề cương).
- Việc nghiệm thu thủ công trên máy người dùng chưa được xác nhận đầy đủ; xem checklist trong các tệp `*_VERIFICATION`.
