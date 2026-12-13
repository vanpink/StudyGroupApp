# StudyGroupApp

Ứng dụng học nhóm viết bằng Java 17, dùng Swing và FlatLaf trên máy khách. Máy chủ xử lý giao tiếp TCP, lưu dữ liệu trong SQLite và quản lý tài liệu nhóm.

Các chức năng gồm trò chuyện nhóm và tin nhắn riêng, lịch học, công việc, tài liệu, ghi chú, thông báo và Duel. Đề kho chung dùng để luyện tập cá nhân. Đề nhóm dùng để mở phòng thi đấu.

## Chạy trên Windows

Cài JDK 17 trở lên và Maven. Đặt `JAVA_HOME` trỏ tới thư mục JDK. Với IntelliJ IDEA, mở `pom.xml` ở thư mục gốc và đồng bộ Maven để nhận đủ ba mô-đun.

1. Mở PowerShell ở thư mục chứa `pom.xml` và chạy `mvn -B -ntp clean package`.
2. Khởi động máy chủ bằng `.\run-server.cmd`. Để dùng bảng quản trị, chọn lệnh `& "$env:JAVA_HOME\bin\java.exe" -jar .\server\target\server.jar --gui` thay cho tập lệnh trên. Chỉ chạy một máy chủ trên cùng cổng.
3. Mở cửa sổ PowerShell thứ hai, chạy `.\run-client.cmd` và đăng ký tài khoản mới.

Để dùng dữ liệu mô phỏng, xem [hướng dẫn chạy riêng](docs/REVIEW_DATA.md). Lần đầu chạy, bạn sẽ tự đặt mật khẩu cho các tài khoản mẫu.

## Cấu trúc

| Mô-đun | Vai trò |
| --- | --- |
| `common` | Kiểu thông điệp, dữ liệu và các thành phần dùng chung |
| `server` | Máy chủ, dịch vụ, quản trị và lưu trữ |
| `client` | Ứng dụng Swing, kết nối và các màn hình người dùng |

Cấu hình chạy cục bộ nằm trong `client.properties` và `server.properties`. Máy khách kết nối tới `127.0.0.1:5050`. Cơ sở dữ liệu được tạo khi chạy máy chủ lần đầu. Không đưa thư mục `runtime/`, thông tin xác thực hoặc bản sao lưu vào Git. Kết nối TCP hiện chưa có TLS, nên chỉ thử nghiệm trong môi trường tin cậy.

## Tài liệu

- [Kiến trúc](docs/ARCHITECTURE.md)
- [Giao thức](docs/PROTOCOL.md)
- [Duel và định dạng đề](docs/DUEL.md)
- [Triển khai](docs/DEPLOY.md)
