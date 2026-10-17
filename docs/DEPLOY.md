# Chạy desktop và server headless

Cần JDK 17+; build tại thư mục gốc bằng `mvn clean package`. Client Swing dùng giao thức TCP JSON v2, tài khoản, nhóm và chat hiện có. Chỉ server truy cập SQLite.

## Windows

- `run-server.cmd --config server.properties`: console/headless; đợi dòng Listening rồi mở client.
- `java -jar server/target/server.jar --gui --config server.properties`: dashboard quản trị.
- `run-client.cmd --config client.properties`: đăng nhập và mở không gian học tập.
- Khi chạy ServerApplication từ IDE không truyền chế độ: mở GUI nếu môi trường có màn hình, còn không thì headless.

Đóng ứng dụng trước khi build lại JAR. Dashboard có thể dừng/chạy lại server; đóng dashboard sẽ xác nhận rồi dừng server. Ctrl+C ở chế độ console dùng shutdown hook để đóng socket và pool.

## Linux / VPS

```sh
java -jar server.jar --headless --config /etc/studygroup/server.properties
```

Trong config, đặt `bind.address`, `port`, `db.path`, `log.directory`. Đường dẫn tương đối được tính từ thư mục chứa config. Ví dụ với systemd: `db.path=/var/lib/studygroup/studygroup.db`, `log.directory=/var/lib/studygroup/logs`. Tài khoản dịch vụ cần quyền ghi các thư mục này.

Mẫu `deploy/studygroup.service` dùng `--headless`, JAR ở `/opt/studygroup/server.jar`, config ở `/etc/studygroup/server.properties`. Đã kiểm tra tiến trình JVM với `java.awt.headless=true` trên Windows; chưa chạy systemd/Linux/VPS thật. Không có thay đổi TLS/firewall hoặc triển khai ra Internet trong đợt UI này.

## Sao lưu từ dashboard

Sao lưu ngay đi qua AdminService và SQLite `VACUUM INTO` với tham số PreparedStatement, tạo snapshot nhất quán gồm dữ liệu WAL. File nằm trong thư mục `backups` cạnh DB, tên có thời điểm và phần ngẫu nhiên để tránh ghi đè. Dashboard liệt kê tối đa 30 bản gần nhất; không có khôi phục hay tự xóa bản cũ. DB chính và WAL vẫn nguyên vẹn.

Khóa tài khoản thu hồi token, đóng các phiên đang dùng tài khoản và ngăn đăng nhập cho tới khi quản trị mở khóa. Ngắt kết nối đơn lẻ không thu hồi token; client có thể tự nối lại. Dashboard là quản trị cục bộ của người có quyền chạy tiến trình server, không có API quản trị từ xa.
