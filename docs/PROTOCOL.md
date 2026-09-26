# Giao thức văn bản qua TCP

Dùng `Socket` / `ServerSocket`, mã hóa UTF-8, mỗi thông điệp kết thúc bằng xuống dòng. Server lắng nghe cổng mặc định 5050.

## Client gửi

| Dòng | Ý nghĩa |
| --- | --- |
| `JOIN|Minh` | Gửi tên ngay sau khi kết nối |
| `MSG|Nội dung` | Gửi tin vào phòng chung |
| `HISTORY` | Xin 50 tin đã lưu gần nhất |
| `QUIT` | Kết thúc; đóng socket cũng kết thúc phiên |

Server chờ JOIN tối đa 10 giây. Tên dài 1–30 ký tự Java, không chứa dấu `|` hoặc ký tự điều khiển. Tên chỉ dùng để hiển thị, không xác thực danh tính và có thể trùng.

## Server trả

| Dòng | Ý nghĩa |
| --- | --- |
| `OK|Minh` | Đã chấp nhận tên, có thể gửi tin |
| `MSG|thời gian|tên|nội dung` | Tin mới, phát cho mọi client đã JOIN, gồm cả người gửi |
| `HISTORY|thời gian|tên|nội dung` | Một tin lịch sử, gửi riêng cho người yêu cầu |
| `END` | Đã gửi hết lịch sử |
| `ERROR|Mô tả` | Lỗi yêu cầu hoặc database |

Thời gian là giờ máy Server, định dạng `yyyy-MM-dd HH:mm:ss`. Lịch sử được sắp theo thứ tự ID lưu trong database, từ cũ đến mới trong 50 tin gần nhất. Tin trực tiếp có thể đến trong lúc tải lịch sử; Client hiển thị hai loại ở hai tab riêng.

Ví dụ:

```text
Client → JOIN|Minh
Server → OK|Minh
Client → MSG|Cùng ôn TCP nhé!
Server → MSG|2026-09-28 20:30:00|Minh|Cùng ôn TCP nhé!
```

## Cách xử lý

Gửi bằng `PrintWriter.println()`, bật autoFlush và kiểm tra `checkError()`. Nhận bằng `BufferedReader`; hàm `Protocol.readLine()` đọc đến xuống dòng và giới hạn 4096 ký tự để không tích lũy một dòng dài vô hạn. Chấp nhận LF và CRLF.

TCP truyền một luồng byte, không đảm bảo một lần đọc là một thông điệp. Vòng lặp nhận ghép dữ liệu đến dấu xuống dòng, kể cả ký tự UTF-8 đi qua nhiều lần nhận. Đóng kết nối trước xuống dòng thì bỏ dòng dở dang.

Tin nhắn dài 1–2000 ký tự, không chứa ký tự điều khiển/xuống dòng. Nội dung được phép chứa `|`; Client dùng `split("\\|", 4)` để giữ nguyên phần nội dung. Server dùng tên đã JOIN, không nhận tên người gửi tùy ý trong mỗi lệnh MSG.

Server lưu database trước khi phát tin. Lỗi SQL thì trả ERROR và không phát tin. Không tự gửi lại tin khi mất mạng vì có thể tin đã được lưu trước khi mất kết nối. Bản này chưa có xác nhận riêng hoặc mã chống gửi trùng.