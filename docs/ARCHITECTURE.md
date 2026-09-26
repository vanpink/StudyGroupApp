# Kiến trúc Client–Server

Tài liệu này mô tả thiết kế dự kiến. Bộ khung hiện chỉ có cấu trúc thư mục và cấu hình build.

## Ranh giới ba module

| Module | Trách nhiệm | Phụ thuộc |
| --- | --- | --- |
| `common` | Giao thức, codec, DTO truyền qua mạng, mã lỗi | Java chuẩn |
| `server` | TCP listener, phiên, nghiệp vụ, dữ liệu, giao diện quản trị | `common` |
| `client` | Giao diện sinh viên, kết nối TCP và trạng thái phiên cục bộ | `common` |

Mỗi Client kết nối đến địa chỉ IP/hostname và cổng của Server. Server xử lý nhiều kết nối. Client và Server là hai tiến trình riêng, có thể chạy trên hai máy trong cùng mạng hoặc cùng một máy để phát triển.

## Luồng xử lý

```text
Client UI → UI controller → Client service → Client network
                                              ⇅ TCP Socket
Server UI → UI controller → Server service ← handler ← dispatcher ← Server network
                                ↓
                           repository
                                ↓
                         bộ lưu trữ dữ liệu
```

Response và event đi ngược qua lớp network tới Client. Server UI gọi service quản trị nội bộ; service và network không tham chiếu lớp Swing. Cách tách này cho phép bổ sung chế độ Server không giao diện sau này.

`domain` chứa mô hình nội bộ của Server. `dto` trong common chỉ chứa dữ liệu cần trao đổi. `repository` khai báo hợp đồng lưu trữ; `repository/impl` chứa cài đặt cụ thể khi chọn lưu file hoặc cơ sở dữ liệu.

## Luồng mạng và giao diện

- Mọi thao tác TCP và lưu trữ chạy ngoài Swing Event Dispatch Thread (EDT).
- Cập nhật thành phần Swing trên EDT, ví dụ bằng `SwingUtilities.invokeLater`.
- Mỗi kết nối có một bộ đọc frame. Việc ghi lên cùng một socket phải được tuần tự hóa để các bản tin không trộn byte.
- Server dùng executor với giới hạn kết nối/công việc. Cấu hình giới hạn và chính sách quá tải sẽ được hiện thực ở bước socket.
- `requestId` ghép response với request đang chờ. Event từ Server được định tuyến riêng.
- Server kiểm tra quyền trong service theo phiên kết nối; không tin ID người dùng do Client tự gửi.
- Ngắt kết nối phải đóng socket, hủy yêu cầu đang chờ và dọn session.

## Thêm một chức năng mới

Ví dụ **nhóm học** sau khi được duyệt:

1. Thêm kiểu bản tin trong `common/protocol/message`, DTO dưới `common/dto/group`, và mô tả trong `docs/PROTOCOL.md`.
2. Thêm nghiệp vụ dưới `server/service/group`; thêm entity và repository nếu cần lưu trữ.
3. Thêm `server/handler/group` và đăng ký handler vào dispatcher ở bootstrap.
4. Thêm `client/service/group`; thêm view và controller tương ứng trong `client/ui`.
5. Bổ sung kiểm thử cho nghiệp vụ và kịch bản Client–Server.

Chỉ tạo package theo chức năng khi thực sự triển khai. Không dồn mọi chức năng vào một `ClientHandler`, một cửa sổ chính hoặc một lớp utility chung. Việc thêm chức năng thông thường không cần thay vòng lặp đọc TCP hay thuật toán tách frame.

## Cấu hình và dữ liệu

Hai module có tệp `.properties` riêng trong resources. Dữ liệu phát sinh sau này đặt ở `runtime/data`, nhật ký ở `runtime/logs` tương đối với thư mục chạy; không ghi dữ liệu vào resources trong JAR. Thư mục `runtime/` đã được bỏ qua trong Git và chưa được tạo ở bước này.

## Triển khai theo bước

1. Duyệt danh sách chức năng và phong cách giao diện.
2. Hiện thực codec và một kết nối TCP tối thiểu: Server lắng nghe, nhiều Client kết nối, request/response và thông báo ngắt kết nối.
3. Dựng hai giao diện Swing theo cấu trúc đã thống nhất.
4. Thêm từng chức năng đã duyệt, cùng lưu trữ và kiểm thử phù hợp.
