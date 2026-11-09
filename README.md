# StudyGroupApp

Ứng dụng học nhóm theo mô hình **TCP client–server**, viết bằng Java. Sinh viên dùng ứng dụng desktop Swing trên Windows; server lưu tài khoản, nhóm và dữ liệu học tập trong SQLite. Chỉ server truy cập cơ sở dữ liệu.

> Đây là đồ án đang phát triển. Các chức năng Ghi chú, Study Duel và Peer-Tutor chưa hoàn thành. Xem [tiến độ dự án](docs/PROGRESS.md) để biết trạng thái chi tiết.

## Chức năng hiện có

- Đăng ký, đăng nhập và tùy chọn ghi nhớ phiên đăng nhập.
- Tạo nhóm, tham gia bằng mã mời, quản lý thành viên và quyền chủ nhóm.
- Chat nhóm, tin nhắn riêng, trạng thái trực tuyến và thông báo.
- Tệp dùng chung trong nhóm.
- Lịch học và công việc/deadline.
- Dashboard quản trị cục bộ: theo dõi server, khóa/mở khóa tài khoản, ngắt phiên và sao lưu SQLite.
- Giao diện sáng/tối.

Ghi chú và Study Duel hiện chưa có nghiệp vụ; Peer-Tutor và trợ lý AI/gợi ý ghép nhóm cũng chưa được triển khai. Tab chưa hoàn thiện có thể chỉ hiển thị trạng thái rỗng. Ứng dụng hiện dùng TCP; chưa bật TLS. Không nên mở server trực tiếp ra Internet trước khi hoàn tất triển khai và bảo mật GĐ8.

## Yêu cầu

- Windows 10/11 để chạy client và các script `.cmd` trong hướng dẫn này.
- JDK 17 trở lên (JDK 17 hoặc 21 được khuyến nghị). Đặt `JAVA_HOME` trỏ tới thư mục JDK.
- Apache Maven 3.8 trở lên trong `PATH`.
- Git để clone mã nguồn.

Kiểm tra cài đặt trong PowerShell:

```powershell
java -version
mvn -version
git --version
```

`mvn -version` cần báo Java 17 trở lên. IntelliJ IDEA Community Edition có thể dùng thay cho các lệnh chạy trực tiếp, xem mục [Chạy từ IntelliJ](#chạy-từ-intellij-idea).

## Cài đặt từ đầu trên Windows

### 1. Lấy mã nguồn

Cài Git, mở PowerShell tại thư mục muốn đặt dự án, rồi chạy:

```powershell
git clone <URL-repository>
cd StudyGroupApp
```

Thay `<URL-repository>` bằng URL GitHub của repository sau khi bạn đẩy dự án lên.

### 2. Build ứng dụng

Tại thư mục gốc (nơi có `pom.xml`), chạy:

```powershell
mvn -B -ntp clean package
```

Lần đầu Maven cần tải các thư viện từ Maven Central, vì vậy cần kết nối Internet. Build tạo:

- `server/target/server.jar`
- `client/target/client.jar`

Các JAR này đã đóng gói dependency cần thiết. Không cần tự thêm JAR vào classpath khi chạy bằng script.

### 3. Khởi động server

Mở cửa sổ PowerShell thứ nhất tại thư mục dự án:

```powershell
.\run-server.cmd
```

Chờ server báo đang lắng nghe cổng `5050`. Giữ cửa sổ này mở trong khi sử dụng. Dừng server bằng `Ctrl+C`.

Server mặc định dùng cấu hình `server.properties`, lưu dữ liệu ở `runtime/data/studygroup.db` và log ở `runtime/logs`. Các thư mục runtime được tạo khi chạy và không nên đưa lên GitHub.

### 4. Khởi động client

Mở cửa sổ PowerShell thứ hai, cũng tại thư mục dự án:

```powershell
.\run-client.cmd
```

Màn hình đăng nhập sẽ kết nối tới `127.0.0.1:5050` theo `client.properties`. Để dùng nhiều client trên cùng máy, chạy lệnh này trong các cửa sổ terminal riêng.

### 5. Tạo tài khoản và nhóm đầu tiên

1. Ở màn hình đăng nhập, chọn đăng ký và tạo tài khoản.
2. Đăng nhập bằng tài khoản vừa tạo.
3. Tạo một nhóm học. Tài khoản tạo nhóm là chủ nhóm.
4. Mở cài đặt nhóm để lấy mã mời, gửi mã cho người học khác.
5. Tài khoản thứ hai đăng ký/đăng nhập, chọn tham gia nhóm bằng mã mời.
6. Chọn nhóm để chat, xem thành viên và dùng các mục học tập.

Không có tài khoản quản trị mặc định hoặc mật khẩu mặc định. Dashboard quản trị được mở bởi người vận hành server trên máy server; dashboard không cung cấp quản trị từ xa.

## Dùng ứng dụng

### Nhóm và chat

- Tạo nhóm hoặc tham gia bằng mã mời từ màn hình chính.
- Chọn một nhóm để xem cuộc trò chuyện và danh sách thành viên.
- Nhập tin nhắn rồi nhấn `Enter` để gửi; `Shift+Enter` để xuống dòng.
- Chọn thành viên để bắt đầu tin nhắn riêng. Hai tài khoản cần có quan hệ thành viên phù hợp trong nhóm.
- Chủ nhóm có thể quản lý thành viên, mã mời, chuyển quyền chủ nhóm, lưu trữ, rời hoặc xóa nhóm theo quyền được cấp.
- Tìm nhóm/thành viên bằng ô tìm kiếm; `Ctrl+K` mở tìm kiếm, `Ctrl+1` đến `Ctrl+6` chuyển các mục điều hướng hiện có.

### Tệp, lịch và công việc

Chọn nhóm trước, sau đó mở mục **Tệp**, **Lịch** hoặc **Việc**. Tệp được lưu ngoài SQLite trong thư mục tài liệu cấu hình trên server. Quyền sửa/xóa tùy thuộc vai trò nhóm và người tạo tài nguyên. Nhóm đã lưu trữ ở chế độ chỉ đọc.

### Thông báo và giao diện

Mở biểu tượng chuông để xem thông báo và đánh dấu đã đọc. Có thể đổi giao diện sáng/tối trong menu tài khoản hoặc cài đặt. Tùy chọn **Ghi nhớ đăng nhập** lưu token phiên trong thư mục người dùng hiện tại; đăng xuất sẽ thu hồi phiên đó.

## Chạy từ IntelliJ IDEA

1. Chọn **File → Open** và mở `pom.xml` ở thư mục gốc repository dưới dạng Maven project.
2. Chọn Project SDK là JDK 17 trở lên.
3. Mở cửa sổ Maven và bấm **Reload All Maven Projects**; đợi import hoàn tất.
4. Tạo cấu hình **Application** cho server hoặc client:
   - Server main class: `vn.edu.studygroup.server.bootstrap.ServerApplication`
   - Client main class: `vn.edu.studygroup.client.bootstrap.ClientApplication`
   - **Use classpath of module**: `studygroup-server` hoặc `studygroup-client` tương ứng.
   - Working directory: thư mục gốc repository.
5. Chạy server trước, rồi chạy client.

Client dùng `FlatSVGIcon` từ dependency `flatlaf-extras`. Dependency này được khai báo trực tiếp trong `client/pom.xml`. Nếu chạy trực tiếp class từ IntelliJ mà báo `NoClassDefFoundError: com/formdev/flatlaf/extras/FlatSVGIcon`, hãy reload Maven, xác nhận cấu hình client dùng classpath module `studygroup-client`, rồi kiểm tra classpath có `flatlaf-extras-3.6.1.jar`. Cách chạy bằng `run-client.cmd`/JAR đóng gói không phụ thuộc classpath của cấu hình IDE.

Để chạy dashboard server từ IntelliJ, không truyền `--headless`. Với JAR đã build, dùng lệnh ở dưới.

## Dashboard quản trị server

Dashboard chỉ dành cho người có quyền truy cập máy chạy server. Từ thư mục gốc:

```powershell
java -jar server/target/server.jar --gui --config server.properties
```

Không chạy đồng thời một server khác trên cùng cổng. Dashboard cho phép theo dõi hoạt động, khóa/mở khóa tài khoản, ngắt phiên và tạo bản sao lưu SQLite. Khóa tài khoản sẽ thu hồi token và đóng các phiên hiện tại. Sao lưu từ dashboard chỉ bao gồm SQLite, không bao gồm các tệp tải lên.

## Cấu hình

Các file cấu hình ở thư mục gốc là cấu hình chạy cục bộ mẫu:

- [`client.properties`](client.properties): `server.host`, `server.port`, timeout và theme.
- [`server.properties`](server.properties): cổng, đường dẫn database, log và giới hạn đăng nhập/đăng ký.

Ví dụ đổi endpoint client:

```properties
server.host=127.0.0.1
server.port=5050
connect.timeout.ms=5000
request.timeout.ms=10000
theme=light
```

Ví dụ các thiết lập server thường dùng:

```properties
port=5050
db.path=runtime/data/studygroup.db
log.directory=runtime/logs
```

Đường dẫn tương đối của server được tính từ thư mục chứa file cấu hình. Server và client ở hai máy khác nhau thì đặt `server.host` thành địa chỉ mạng có thể truy cập của server và cấu hình firewall cho cổng TCP tương ứng. Chỉ làm trong mạng tin cậy cho mục đích thử nghiệm: kết nối hiện chưa có TLS.

Giới hạn kích thước và phần mở rộng tệp có mặc định trong ứng dụng; xem `docs/ARCHITECTURE.md` và `docs/DEPLOY.md` trước khi vận hành. Không chỉnh sửa trực tiếp file SQLite khi server đang chạy.

## Dữ liệu, sao lưu và khôi phục

- Database mặc định: `runtime/data/studygroup.db`.
- Log mặc định: `runtime/logs`.
- Tệp tải lên nằm ở thư mục cấu hình `documents.directory` (mặc định trong khu vực dữ liệu runtime).
- Token ghi nhớ đăng nhập nằm trong `${user.home}/.studygroup/` trên máy client.

Để có bản sao đầy đủ, tạo backup SQLite từ dashboard, sau đó dừng server và sao chép thêm thư mục chứa tệp tải lên. Cần giữ bản database và thư mục tệp tương ứng với nhau. Không xóa `runtime/` để xử lý lỗi nếu chưa có bản sao lưu.

## Kiểm thử và kiểm tra build

Chạy toàn bộ build/test từ thư mục gốc:

```powershell
mvn -B -ntp clean package
```

Trong môi trường không có màn hình, có thể chạy rõ chế độ headless:

```powershell
mvn -B -ntp clean package -Djava.awt.headless=true
```

Một số kiểm thử GUI được bỏ qua có chủ đích nếu không có display. Xem log Maven và các tài liệu verification để biết chi tiết kết quả đã được ghi nhận. Kiểm thử TCP localhost cần môi trường cho phép mở socket.

## Chạy server trên Linux

Có thể chạy server headless bằng JAR đã build:

```sh
java -jar server/target/server.jar --headless --config /etc/studygroup/server.properties
```

Tệp mẫu systemd là [`deploy/studygroup.service`](deploy/studygroup.service). Việc triển khai Linux/VPS, TLS, firewall, sao lưu tự động và đo tài nguyên chưa được xác nhận trên VPS thật; xem [DEPLOY.md](docs/DEPLOY.md). Client Swing dành cho máy desktop, không chạy trên server headless.

## Xử lý lỗi thường gặp

### `FlatSVGIcon` / `NoClassDefFoundError`

Nếu chạy class trực tiếp trong IntelliJ, reload Maven và chọn module `studygroup-client` trong cấu hình Run. Xác nhận `flatlaf-extras-3.6.1.jar` có trong classpath. Hoặc build rồi chạy `run-client.cmd`.

### Client không kết nối được server

- Đảm bảo server đã khởi động và báo lắng nghe đúng cổng.
- Kiểm tra `server.port` ở `client.properties` khớp `port` trong `server.properties`.
- Nếu chạy hai máy, kiểm tra `server.host`, mạng/firewall và địa chỉ bind của server.

### Maven không tìm thấy dependency hoặc build lỗi

- Xác nhận `mvn -version` dùng JDK 17+.
- Mở repository từ `pom.xml` gốc và reload Maven trong IntelliJ.
- Build cần tải thư viện từ Maven Central; kiểm tra kết nối mạng/proxy.
- Trên Windows, dừng ứng dụng đang chạy trước khi `clean package` để tránh khóa JAR.

### Cổng đã được sử dụng

Chỉ chạy một server cho mỗi cổng. Dừng tiến trình server cũ hoặc đổi `port` trong cấu hình server đồng thời cập nhật `server.port` ở client.

## Tài liệu dự án

- [Kiến trúc](docs/ARCHITECTURE.md)
- [Đặc tả giao thức](docs/PROTOCOL.md)
- [Hướng dẫn triển khai](docs/DEPLOY.md)
- [Tiến độ và việc tồn đọng](docs/PROGRESS.md)
- [Định hướng giao diện](docs/UI_DIRECTION.md)
- Các báo cáo kiểm chứng: `docs/*_VERIFICATION.md`

## Đóng góp

Mở issue để trao đổi thay đổi lớn trước khi bắt đầu. Pull request nên mô tả mục đích, phạm vi, cách chạy/kiểm chứng và giới hạn còn lại. Không đưa lên GitHub database, log, token, mật khẩu, keystore hoặc dữ liệu runtime thật.

## Giấy phép

Chưa thấy tệp LICENSE trong repository. Hãy bổ sung giấy phép phù hợp trước khi cho phép người khác sử dụng, sửa đổi hoặc phân phối lại dự án.
