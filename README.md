# StudyGroupApp — Giai đoạn 1–5

Ứng dụng Java TCP Client–Server: tài khoản, nhóm học, chat nhóm/tin nhắn riêng, presence, tài liệu, lịch học, công việc/deadline và thông báo. Maven gồm common, server và client (Swing + FlatLaf). SQLite chỉ được truy cập từ server.

## Chạy trên Windows

1. Cài JDK 17+ và Maven; đặt JAVA_HOME về thư mục JDK 17 trở lên. Kiểm tra `java -version` và `mvn -version` phải cùng dùng Java 17+.
2. Tại thư mục chứa pom.xml gốc, chạy `mvn clean package`.
3. Chạy `run-server.cmd` trước (console/headless). Đợi thông báo Listening. Muốn dashboard, dùng `java -jar server/target/server.jar --gui --config server.properties`.
4. Chạy `run-client.cmd`. Màn hình đăng nhập/đăng ký sẽ mở.
5. Để thử hai tài khoản, mở run-client.cmd hai lần; không chọn ghi nhớ ở cửa sổ thứ hai nếu dùng chung thư mục người dùng.

Script dùng JAR đã đóng gói; lần đầu thiếu JAR sẽ build cả dự án. Khi sửa mã nguồn, đóng ứng dụng rồi chạy lại `mvn clean package`. Cách này tránh ghi đè server.jar đang mở khi khởi động thêm client trên Windows.

```cmd
run-server.cmd --config server.properties
run-client.cmd --config client.properties
```

Trong IntelliJ, mở pom.xml gốc như Maven Project, Project SDK 17+. Chạy ServerApplication trước, ClientApplication sau; working directory là thư mục gốc dự án. Main class client: `vn.edu.studygroup.client.bootstrap.ClientApplication`.

## Cách dùng

Đăng ký → đăng nhập → Tạo nhóm → gửi mã mời cho tài khoản thứ hai → Tham gia bằng mã. Chọn nhóm để chat. Đúp chuột thành viên để nhắn riêng. Enter gửi, Shift+Enter xuống dòng; cuộn lên tải lịch sử. Chuột phải tin để sửa/xóa; bấm tin lỗi để gửi lại. Cài đặt nhóm quản lý tên/mô tả/mã mời, thành viên, chuyển chủ, lưu trữ, xóa hoặc rời nhóm theo quyền.

Chọn Ghi nhớ đăng nhập để lưu duy nhất token trên máy. Đóng/mở lại ứng dụng sẽ RESUME_SESSION; nút Đăng xuất thu hồi token. Mất kết nối hiện banner và tự thử lại. Hai tài khoản cần cùng nhóm để nhắn riêng.

Trong nhóm, mở **Tệp** để tải lên/tải xuống (có tiến trình và Hủy), **Lịch** để tạo buổi học và lọc ngày/tuần, **Việc** để giao việc, đặt hạn và đổi trạng thái qua Sửa. Chuông ở góc trên mở thông báo, có số chưa đọc và Đánh dấu đã đọc. Chỉ người tạo hoặc chủ nhóm được xóa tài nguyên; nhóm lưu trữ chỉ đọc. Bấm Làm mới để lấy thay đổi nội dung từ thành viên khác.

## Cấu hình và dữ liệu

- `client.properties`: server.host, server.port, connect.timeout.ms, request.timeout.ms, theme (light/dark).
- `server.properties`: địa chỉ/cổng, DB/log, timeout, giới hạn kết nối/rate limit/nhóm. Đường dẫn tương đối tính từ thư mục chứa config server.
- DB mặc định: `runtime/data/studygroup.db`; log: `runtime/logs`. Không commit dữ liệu runtime hoặc token.
- Tệp nhóm lưu ngoài DB, mặc định `runtime/data/documents`; `documents.max.bytes=10485760` (10 MiB), `documents.extensions=pdf,txt,doc,docx,ppt,pptx,xls,xlsx,png,jpg,jpeg,zip`, `deadline.scan.ms=60000`. Đổi thư mục bằng `documents.directory`. Các mặc định mới nằm trong JAR; không cần ghi đè file cấu hình đang dùng.
- Sao lưu ở dashboard hiện chỉ sao lưu SQLite. Để có bản sao đầy đủ cả tài liệu, dừng server và sao lưu thêm thư mục `documents.directory`; khi khôi phục phải dùng DB và thư mục tệp tương ứng.
- Token nhớ phiên: `${user.home}/.studygroup/session-<hash-endpoint>.properties`.
- Không có src/ ở gốc để chạy riêng; code nằm trong ba module.

Trên Linux: `java -jar server/target/server.jar --headless --config server.properties`; client dùng `java -jar client/target/client.jar --config client.properties` trên môi trường desktop. Hướng dẫn TLS/deploy hoàn chỉnh thuộc GĐ8, chưa thuộc phạm vi này.

## Tài liệu và kiểm thử

- [PROTOCOL.md](docs/PROTOCOL.md): đầy đủ message, mã lỗi và ví dụ v2.
- [ARCHITECTURE.md](docs/ARCHITECTURE.md): tầng, luồng đăng nhập/chat/presence/tài nguyên, ER schema 5.
- [PHASE3_4_VERIFICATION.md](docs/PHASE3_4_VERIFICATION.md): kết quả kiểm chứng, giới hạn và checklist chạy tay.
- [PHASE5_VERIFICATION.md](docs/PHASE5_VERIFICATION.md): test GĐ5, ảnh ba tab và checklist thử thủ công.
- [AGENTS.md](AGENTS.md): quy ước và tiến độ.

`mvn clean package` chạy bộ test với SQLite tạm và TCP localhost, không xóa runtime; cần quyền mở socket localhost. Khi không có display, DashboardFlowTest và LauncherSmokeTest được bỏ qua có chủ đích bằng JUnit assumption. Dùng `mvn -B -ntp clean package -Djava.awt.headless=true` để kiểm tra chế độ này. Muốn chạy cả hai test cửa sổ thật, dùng desktop hoặc display ảo và chạy `mvn -B -ntp clean package` không ép headless. Test server headless vẫn chạy trong JVM riêng; server triển khai không cần màn hình.

## Giao diện mới

MainFrame có thanh tìm nhóm/thành viên (Ctrl+K), menu avatar (Sáng/Tối, Cài đặt, Đăng xuất), các tab mở rộng và cột thành viên tự thu gọn. Ctrl+1..7 chuyển mục; Enter gửi, Shift+Enter xuống dòng. Tệp/Lịch/Việc được đăng ký qua ServiceLoader; Ghi chú/Duel/Điểm yếu vẫn là vùng giữ chỗ.

ServerApplication nhận --gui hoặc --headless; mặc định tự chọn theo môi trường có màn hình. Dashboard cập nhật mỗi giây, DB tổng hợp mỗi 5 giây, có ngắt kết nối, khóa/mở khóa và sao lưu. Đọc [DEPLOY.md](docs/DEPLOY.md) và [UI_REDESIGN_VERIFICATION.md](docs/UI_REDESIGN_VERIFICATION.md).

Lựa chọn theme của khung chính được lưu riêng tại thư mục người dùng .studygroup/client-theme.properties hoặc server-theme.properties; không sửa client.properties và không chứa mật khẩu/token.
