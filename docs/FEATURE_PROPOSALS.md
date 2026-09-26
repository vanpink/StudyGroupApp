# Chức năng đề xuất — chờ duyệt

Đã có TCP cho nhiều Client trong một phòng chung, lưu tin vào SQLite, tải lịch sử và Server chạy dòng lệnh để chuẩn bị deploy. Chưa có tài khoản hay nhóm riêng. Các ý tưởng bên dưới chỉ để tham khảo cho những bước tiếp theo.

## Nền tảng đề xuất

| Chức năng | Giá trị | Mức độ |
| --- | --- | --- |
| Đăng ký, đăng nhập, hồ sơ sinh viên | Xác định người dùng và môn học quan tâm | Vừa |
| Tạo, tìm kiếm, tham gia nhóm theo môn | Giải quyết nhu cầu tìm nhóm học | Vừa |
| Chat nhóm, trạng thái thành viên | Minh họa nhiều Client và event từ Server theo thời gian thực | Vừa |
| Lịch học nhóm và danh sách việc cần làm | Tổ chức các buổi học và theo dõi công việc | Vừa |
| Dashboard Server | Bật/tắt listener, xem kết nối, nhóm và nhật ký hoạt động | Vừa |

## Chức năng tạo điểm nhấn

| Mã | Chức năng | Cách hoạt động | Mức độ |
| --- | --- | --- | --- |
| A | **Phòng Pomodoro đồng bộ** | Server giữ thời điểm bắt đầu/kết thúc, Client cùng thấy phiên học và nghỉ; người vào muộn nhận trạng thái hiện tại | Vừa |
| B | **Quiz nhanh trong nhóm** | Một người tạo câu hỏi; Server mở lượt, nhận đáp án, chấm điểm và gửi bảng kết quả | Khá |
| C | **Ghép bạn học theo môn và giờ rảnh** | Xếp hạng theo môn chung và khoảng thời gian trùng nhau bằng luật đơn giản, chưa cần AI | Vừa |
| D | **Thẻ “Cần giúp”** | Sinh viên gửi chủ đề đang vướng; thành viên nhận hỗ trợ, đánh dấu đã giải quyết | Vừa |
| E | **Kho tài liệu nhóm** | Upload/download qua các chunk TCP, có tiến độ, kiểm tra quyền và giới hạn dung lượng | Khá |

**Đề xuất bản đầu:** nền tảng tài khoản + nhóm + chat + dashboard Server, kết hợp **A — Pomodoro đồng bộ** làm điểm nhấn. Chức năng này gắn trực tiếp với học nhóm và thể hiện rõ vai trò Server đồng bộ nhiều Client. Lịch học, quiz, ghép bạn và tài liệu có thể thêm ở các đợt tiếp theo.

Bạn có thể duyệt toàn bộ bản đầu, chọn lại các mục nền tảng hoặc chọn A/B/C/D/E. Sau khi duyệt mới tạo package nghiệp vụ và triển khai màn hình tương ứng.
