# Kiểm tra Client–Server

## Tự động

Chạy `mvn verify` từ thư mục gốc. Bài thử ở `server/src/test/java/vn/edu/studygroup/server/ChatServerTest.java`, dùng cổng TCP do hệ điều hành chọn và database tạm.

Bao gồm: hai client nhận cùng tin, tiếng Việt/emoji/dấu |/dấu nháy SQL, đọc lịch sử sau mở lại database, từ chối lệnh/tên/tin sai, giới hạn dòng, chờ dấu xuống dòng, bỏ dòng dở dang khi ngắt, chỉ trả 50 tin gần nhất.

## Thử bằng giao diện

1. Chạy server.jar, chọn cổng 5050 và đường dẫn database thử, nhấn Khởi động.
2. Mở hai client.jar với tên khác nhau, kết nối 127.0.0.1:5050.
3. Gửi tin từ cả hai phía, kiểm tra mỗi bên nhận đủ và Server tăng bộ đếm.
4. Mở Lịch sử → Tải lịch sử, kiểm tra tin đã lưu.
5. Dừng Server khi Client đang kết nối: Client phải cho phép kết nối lại.
6. Khởi động lại Server với cùng tệp .db, kết nối Client rồi tải lịch sử: tin cũ còn nguyên.
7. Thử sai cổng/IP, cổng Server bị chiếm và đường dẫn database không ghi được; cửa sổ phải vẫn phản hồi và hiển thị lỗi.
8. Đóng các cửa sổ: không còn luồng socket giữ ứng dụng chạy.

## Thử bản deploy

Chạy `java -jar server.jar --headless 5050 runtime/data/test.db` trên máy chủ có Java 17+. Dùng Client trên máy khác, nhập IP Server và cổng TCP đã mở. Kiểm tra ngắt/kết nối lại và dữ liệu sau restart dịch vụ.