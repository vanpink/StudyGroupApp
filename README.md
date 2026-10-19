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

### Chạy từ Terminal của IntelliJ

Mở tab **Terminal** trong IntelliJ tại thư mục chứa pom.xml gốc. Nếu terminal là PowerShell, chạy:

```powershell
.\run-server.cmd
```

Giữ terminal này mở, đợi dòng `Listening on ...:5050`. Mở terminal thứ hai trong cùng thư mục rồi chạy:

```powershell
.\run-client.cmd
```

Server qua script mặc định chỉ có console; dừng bằng Ctrl+C. Muốn dashboard, chạy class `vn.edu.studygroup.server.bootstrap.ServerApplication` bằng nút Run của IntelliJ (không truyền `--headless`), hoặc dùng lệnh `java -jar server/target/server.jar --gui` với Java 17+. Chạy một server cho cùng cổng; không bật đồng thời hai cách trên.

Mở file .cmd trong editor chỉ hiển thị nội dung, chưa thực thi. Các dòng “Typo: setlocal/errorlevel” là kiểm tra chính tả của IDE, không phải lỗi Windows batch; không cần cài plugin .cmd để chạy lệnh trong Terminal.

### IntelliJ báo không tìm thấy FlatLightLaf

Server khai báo trực tiếp `com.formdev:flatlaf:3.6.1` trong server/pom.xml vì ServerApplication dùng lớp này. Thư viện đã được dùng ở common/client; đây không phải dependency hoặc phiên bản mới.

1. Bấm biểu tượng **Maven (m)** bên phải, chọn **Reload All Maven Projects** hoặc **Sync Maven Changes** khi IDE báo thay đổi pom.xml; đợi tải và lập chỉ mục xong.
2. Project SDK và JRE của cấu hình Run chọn JDK 17+; Maven Runner cũng dùng JDK 17+. Classpath của cấu hình ServerApplication chọn module server (`studygroup-server`), working directory là thư mục dự án gốc.
3. Sau khi reload, thử Run ServerApplication. Nếu Maven build thành công nhưng editor vẫn đỏ, đóng/mở lại project từ pom.xml gốc rồi reload Maven; không thêm JAR thủ công và không xóa dữ liệu runtime.

Tham khảo: [JetBrains — import Maven dependencies](https://www.jetbrains.com/help/idea/work-with-maven-dependencies.html), [Maven Runner JRE](https://www.jetbrains.com/help/idea/maven-runner.html).

Script ưu tiên `%JAVA_HOME%\bin`. `java -version` trong terminal có thể vẫn trỏ Java 8 do PATH, dù Maven/JAVA_HOME đang dùng 17; kiểm tra `mvn -version` và cấu hình SDK khi chạy trực tiếp class hoặc JAR. Đóng ứng dụng trước khi `mvn clean package` để tránh khóa JAR trên Windows.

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

MainFrame có thanh tìm nhóm/thành viên (Ctrl+K), menu avatar (Sáng/Tối, Cài đặt, Đăng xuất), các tab mở rộng và cột thành viên tự thu gọn. Ctrl+1..6 chuyển mục; Enter gửi, Shift+Enter xuống dòng. Tệp/Lịch/Việc được đăng ký qua ServiceLoader; Ghi chú/Duel chỉ hiện thông báo trung tính, chưa có chức năng; tab Điểm yếu đã bị loại bỏ. Ctrl+1…6 lần lượt là Chat, Lịch, Việc, Tệp, Ghi chú, Duel. Thanh trạng thái chỉ hiển thị kết nối, không hiện protocol/độ trễ.

ServerApplication nhận --gui hoặc --headless; mặc định tự chọn theo môi trường có màn hình. Dashboard cập nhật mỗi giây, DB tổng hợp mỗi 5 giây, có ngắt kết nối, khóa/mở khóa và sao lưu. Đọc [DEPLOY.md](docs/DEPLOY.md) và [UI_REDESIGN_VERIFICATION.md](docs/UI_REDESIGN_VERIFICATION.md).

Lựa chọn theme của khung chính được lưu riêng tại thư mục người dùng .studygroup/client-theme.properties hoặc server-theme.properties; không sửa client.properties và không chứa mật khẩu/token.
