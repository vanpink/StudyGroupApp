# Chạy trên máy chủ

Bản này dùng TCP socket, cần máy chủ chạy được Java 17+ và cho phép mở cổng TCP. Có thể dùng máy của trường hoặc VPS. Client Swing vẫn chạy trên máy sinh viên.

## 1. Build ở máy lập trình

```powershell
mvn clean verify
```

Hai tệp cần dùng:

- `server/target/server.jar`: đã chứa driver SQLite và mã dùng chung.
- `client/target/client.jar`: ứng dụng dành cho sinh viên.

Chỉ copy `server.jar` lên máy chủ. Client không cần biết đường dẫn hoặc cài driver database.

## 2. Chạy thử trên máy chủ

Kiểm tra `java -version` là 17 trở lên. Trong thư mục chứa JAR:

```sh
java -jar server.jar --headless 5050 runtime/data/studygroup.db
```

Server chạy không cần màn hình, lắng nghe trên các giao diện mạng. Database được tạo tại `runtime/data/studygroup.db`, tính từ thư mục chạy. Dùng đường dẫn tuyệt đối nếu muốn vị trí luôn cố định. Nhấn Ctrl+C để dừng và đóng các socket.

Cho phép kết nối vào cổng **TCP 5050** trong firewall máy chủ và cấu hình mạng của nhà cung cấp. Nếu dùng máy sau router, cần cấu hình chuyển tiếp cổng hoặc mạng riêng phù hợp. Không cần mở cổng database.

Trên máy sinh viên:

```sh
java -jar client.jar
```

Nhập IP/tên miền máy chủ và cổng `5050`, rồi kết nối. `127.0.0.1` chỉ dùng khi client và server chạy cùng máy.

## 3. Chạy lâu dài trên Linux có systemd (tùy chọn)

Ví dụ sau giả sử `server.jar` và `studygroup.service` đã được chép vào thư mục hiện tại trên VPS, và Java nằm tại `/usr/bin/java`:

```sh
sudo useradd --system --home-dir /opt/studygroup --shell /usr/sbin/nologin studygroup
sudo mkdir -p /opt/studygroup
sudo cp server.jar /opt/studygroup/server.jar
sudo cp studygroup.service /etc/systemd/system/studygroup.service
sudo systemctl daemon-reload
sudo systemctl enable --now studygroup
sudo systemctl status studygroup
```

Dùng mẫu `deploy/studygroup.service` trong dự án. Nếu tài khoản `studygroup` đã có, bỏ qua lệnh `useradd`. systemd tạo thư mục dữ liệu có quyền ghi cho tài khoản dịch vụ.

- Database của dịch vụ: `/var/lib/studygroup/studygroup.db`.
- Xem log: `sudo journalctl -u studygroup -f`.
- Dừng: `sudo systemctl stop studygroup`.
- Sau khi thay JAR: `sudo systemctl restart studygroup`.
- Sao lưu: dừng dịch vụ, copy tệp `.db` ra vị trí khác, rồi khởi động lại.

Không xóa database khi cập nhật JAR. Dùng ổ đĩa lưu trữ bền vững; nếu đặt `.db` trong vùng lưu trữ tạm của nền tảng hosting, dữ liệu có thể mất khi redeploy. Mỗi database chỉ nên dùng bởi một tiến trình server trong bản demo này.

## Phạm vi bản học tập

Một phòng chung, tối đa 30 kết nối, tên hiển thị tự nhập và lịch sử 50 tin gần nhất. Chưa có tài khoản, phân quyền hoặc TLS; dùng dữ liệu thử nghiệm khi demo qua Internet. Nền tảng chỉ phục vụ website HTTP sẽ cần hỗ trợ TCP riêng để chạy ứng dụng này.

Hiện mới chuẩn bị JAR và mẫu triển khai. Chưa có máy chủ đích được cung cấp nên chưa deploy thực tế lên Internet.

Tham khảo: [SQLite JDBC](https://github.com/xerial/sqlite-jdbc), [đóng gói JAR chạy được bằng Maven Shade](https://maven.apache.org/plugins/maven-shade-plugin/examples/executable-jar.html).
