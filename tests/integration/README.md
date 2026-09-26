# Kiểm thử tích hợp Client–Server

Thư mục dành cho kịch bản nhiều tiến trình hoặc nhiều Client cùng kết nối Server sau khi có chương trình chạy được. Hiện chưa có bài kiểm thử tích hợp.

Kiểm thử đơn vị đặt tại `src/test/java` của mỗi module. Thư mục này chưa được đăng ký thành module Maven; khi có kiểm thử thực tế, bổ sung runner/module phù hợp thay vì mặc định coi `mvn test` đã chạy các kịch bản ở đây.

Các kịch bản đầu tiên dự kiến:

1. Server khởi động, hai Client kết nối và nhận response đúng request.
2. Event đến đúng các Client thuộc nhóm.
3. Một Client ngắt đột ngột; Server dọn session và tiếp tục phục vụ Client khác.
4. Frame sai hoặc vượt giới hạn không làm dừng Server.
