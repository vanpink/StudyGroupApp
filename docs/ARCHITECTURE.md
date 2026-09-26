# Cấu trúc Java nhập môn

```text
ClientFrame → ChatClient → TCP → ClientHandler → Database (SQLite)
                                    ↑
                               ChatServer.accept()
```

- `ClientApplication` mở `ClientFrame`.
- `ChatClient` chứa Socket, BufferedReader, PrintWriter và các hàm connect/send/readLine/close.
- `ServerApplication` mở `ServerFrame`, hoặc chạy `ChatServer` khi có tham số `--headless`.
- `ChatServer` mở ServerSocket, nhận kết nối rồi tạo một Thread và ClientHandler cho mỗi Client.
- `ClientHandler` đọc từng dòng, kiểm tra lệnh, lưu tin rồi phát đến các client.
- `Database` tạo bảng và chạy SQL. Mỗi thao tác mở/đóng Connection bằng try-with-resources.
- `Protocol` trong common chứa quy ước dòng và kiểm tra tên/tin nhắn.
- `Style` chỉ là các hàm tạo panel, nút, nhãn với màu và font đồng nhất.

Không có framework web, JSON, ORM hoặc lớp controller/service riêng. Client không phụ thuộc code Server và không truy cập SQLite.

## Luồng xử lý

Thao tác connect/read/write và SQL chạy trên Thread nền. Cập nhật Client Swing dùng SwingUtilities.invokeLater. Server Swing dùng Timer đọc số liệu/nhật ký trong bộ nhớ; Timer không truy vấn database.

Danh sách Client và việc ghi cùng một PrintWriter dùng synchronized. Các lệnh SQL trên một đối tượng Database thực hiện lần lượt. Đóng socket giải phóng vòng đọc đang chờ; dừng Server đóng listener và các socket Client.

## Lưu trữ

Database mặc định: runtime/data/studygroup.db, nằm trên máy Server. Tệp này không nằm trong JAR và được Git bỏ qua. Tin cũ được giữ khi khởi động lại với cùng đường dẫn. Lịch sử chỉ trả 50 tin gần nhất; không xóa tin cũ.

Trong bản demo, chạy một tiến trình Server cho một tệp database. Tên hiển thị tự nhập; mọi client đã JOIN cùng dùng một phòng chung.