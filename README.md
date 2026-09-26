# StudyGroupApp

Ứng dụng học nhóm Java dành cho môn lập trình mạng: giao diện Swing, TCP Socket và database SQLite. Code dùng các lớp thông thường, hàm ngắn, Thread, vòng lặp và JDBC; có chú thích tiếng Việt.

## Chạy nhanh

Cần **JDK 17+** và Maven. Trong thư mục gốc:

```powershell
mvn clean verify
java -jar server/target/server.jar
```

Ở terminal khác:

```powershell
java -jar client/target/client.jar
```

1. Trên Server, nhấn **Khởi động** (cổng mặc định 5050).
2. Trên Client, nhập tên, IP `127.0.0.1`, cổng 5050, nhấn **Kết nối**.
3. Mở thêm một Client với tên khác để thử trò chuyện.
4. Gõ tin và nhấn Enter hoặc **Gửi tin**.
5. Chọn tab **Lịch sử** → **Tải lịch sử** để xem 50 tin gần nhất.
6. Tắt rồi mở lại Server để kiểm tra dữ liệu vẫn còn.

Nếu Java trên PATH là Java 8, chọn JDK 17+ trong IntelliJ hoặc gọi đường dẫn đầy đủ đến `bin/java.exe`. Có thể chạy trực tiếp hai lớp `ClientApplication`, `ServerApplication` sau khi import POM gốc trong IntelliJ.

## Database và deploy

Database nằm **trên máy chạy Server**: mặc định `runtime/data/studygroup.db`, tính từ thư mục chạy. Đường dẫn tuyệt đối được in trong nhật ký. Bảng `messages` gồm `id`, `sender`, `content`, `created_at`; chương trình tự tạo bảng khi khởi động.

Mỗi tin được lưu thành công rồi mới gửi đến các client. SQLite được đóng gói cùng server, không cần cài dịch vụ database riêng. Các truy vấn dùng JDBC và `PreparedStatement`. Client chỉ gửi/nhận qua TCP.

Server không có giao diện, dùng cho máy chủ/VPS:

```sh
java -jar server/target/server.jar --headless 5050 runtime/data/studygroup.db
```

[Hướng dẫn deploy và dịch vụ Linux](docs/DEPLOY.md). Đã chuẩn bị JAR chạy được; chưa deploy lên Internet vì chưa có máy chủ đích. Khi chạy khác máy, Client nhập IP/tên miền Server và cổng được mở qua firewall.

## Đọc code theo thứ tự

| Lớp | Việc chính |
| --- | --- |
| `client/.../bootstrap/ClientApplication.java` | Mở giao diện Client |
| `client/.../ui/view/ClientFrame.java` | Nhận thao tác người dùng, hiển thị tin nhắn |
| `client/.../network/ChatClient.java` | Kết nối Socket, gửi và nhận dòng |
| `server/.../bootstrap/ServerApplication.java` | Chọn chạy giao diện hoặc dòng lệnh |
| `server/.../network/ChatServer.java` | Mở ServerSocket, accept, quản lý các client |
| `server/.../network/ClientHandler.java` | Một Thread xử lý một Client |
| `server/.../repository/Database.java` | Tạo bảng, INSERT, SELECT bằng JDBC |
| `server/.../ui/view/ServerFrame.java` | Khởi động/dừng, xem số kết nối và nhật ký |
| `common/.../protocol/Protocol.java` | Quy ước dòng văn bản và giới hạn dữ liệu |

Đường dẫn package bắt đầu bằng `src/main/java/vn/edu/studygroup/`. Mỗi phía có một tệp `ui/Style.java` chỉ đặt màu/font/khoảng cách bằng Swing có sẵn, không thêm thư viện giao diện.

## Phạm vi hiện tại

- Một phòng chung, nhiều Client, giới hạn 30 kết nối.
- Tên hiển thị là tên tự nhập, không phải tài khoản đăng nhập; có thể trùng tên.
- Tin nhắn một dòng, tối đa 2000 ký tự Java; hỗ trợ tiếng Việt, emoji và dấu `|` trong nội dung.
- Database giữ toàn bộ tin nhắn; mỗi lần tải lịch sử lấy 50 tin gần nhất.
- Có ngắt kết nối, kết nối lại, dừng server và thông báo lỗi.
- Bản demo chưa có tài khoản, nhóm riêng hay TLS. Dùng dữ liệu thử nghiệm khi triển khai.

## Kiểm tra

`mvn verify` chạy bài thử TCP thật trên cổng ngẫu nhiên với database tạm: nhiều client, UTF-8, lịch sử sau khởi động lại, dữ liệu sai, dòng chưa hoàn chỉnh và giới hạn lịch sử. Database đang dùng của ứng dụng không bị ảnh hưởng.

Xem [giao thức](docs/PROTOCOL.md), [kiến trúc](docs/ARCHITECTURE.md), [giao diện](docs/UI_DIRECTION.md) và [kịch bản thử](tests/integration/README.md).