# Giao diện Swing

Dùng Swing tiêu chuẩn, nền sáng, header xanh đậm, nút nhấn indigo và các khối trắng có khoảng cách đều. Style.java chỉ đặt màu/font và tạo component thông thường; không có custom painting hay thư viện UI ngoài.

## Client

Bên trái: tên hiển thị, địa chỉ Server, cổng, nút kết nối/ngắt. Bên phải: tab trò chuyện và lịch sử; ô nhập tin ở cuối. Enter gửi tin. Phần cấu hình khóa khi đang kết nối, nút gửi chỉ bật sau khi Server xác nhận tên.

Lịch sử tải theo yêu cầu và hiển thị riêng; không trộn tin lịch sử vào đoạn trò chuyện hiện tại.

## Server

Bên trái: cổng TCP, tệp SQLite, nút khởi động/dừng. Bên phải: trạng thái, số Client online, số tin đã lưu và nhật ký. Khi chạy thì khóa ô cấu hình. Nhật ký hiển thị tối đa 200 dòng.

Đóng cửa sổ Server sẽ đóng các socket. Chạy với --headless thì không tạo cửa sổ Swing, phù hợp máy chủ không có màn hình.

Các thao tác mạng chạy trên Thread nền. Có nhãn gắn với ô nhập và trạng thái đi kèm chữ; cửa sổ có thể thay đổi kích thước.