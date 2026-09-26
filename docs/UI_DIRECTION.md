# Định hướng giao diện Swing — dự kiến

Mục tiêu là hai ứng dụng desktop gọn, dễ dùng và có phong cách nhất quán. Chưa có màn hình được triển khai ở bước dựng thư mục.

## Phong cách chung

- Nền sáng, thanh điều hướng xanh đậm, màu nhấn indigo; dùng màu trạng thái kèm chữ/icon để dễ nhận biết.
- Font hệ thống có hỗ trợ tiếng Việt; khoảng cách theo các mức 8/16/24 px và kích thước chữ có phân cấp.
- Các khối nội dung, nút và ô nhập dùng style nhất quán; bảng có khoảng đệm và hàng được chọn rõ ràng.
- Dùng Swing layout manager thay vì tọa độ cố định để hỗ trợ thay đổi kích thước cửa sổ.
- Có trạng thái đang tải, chưa có dữ liệu, lỗi và mất kết nối. Không khóa cửa sổ khi chờ mạng.
- Hỗ trợ thứ tự Tab, phím Enter, trạng thái focus và độ tương phản dễ đọc.

## Client

Dự kiến thanh điều hướng bên trái, danh sách nhóm/kênh ở giữa, vùng làm việc chính bên phải. Hiển thị rõ trạng thái kết nối và nhóm hiện tại. Các màn hình cụ thể chỉ được tạo sau khi chức năng được duyệt.

## Server

Dự kiến dashboard hiển thị trạng thái listener, địa chỉ/cổng đang lắng nghe và số kết nối. Có bảng phiên Client cùng khu vực nhật ký. Thao tác khởi động/dừng đi qua controller và service quản trị, không thao tác socket trực tiếp trong view.

## Cài đặt nhẹ

Ưu tiên Swing/AWT có sẵn trong JDK, `UIManager` và các component được định kiểu trong `ui/theme`. Đặt icon trong resources của từng module. Không cần web server để hiển thị giao diện. Nếu sau này muốn bổ sung một thư viện Look and Feel nhỏ, có thể thay ở lớp theme mà không sửa nghiệp vụ hay giao thức.
