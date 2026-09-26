# Dự thảo giao thức ứng dụng trên TCP/IP

**Trạng thái:** tài liệu thiết kế; chưa có codec hoặc socket được hiện thực.

## Transport

- Client dùng `java.net.Socket`; Server lắng nghe bằng `java.net.ServerSocket`.
- Kết nối TCP hai chiều, giữ kết nối trong phiên làm việc.
- Cổng mặc định dự kiến: `5050`, thay được bằng cấu hình.
- Client mẫu kết nối `127.0.0.1`. Khi chạy hai máy, Client dùng IP/hostname thực của máy Server.
- Server mặc định bind `127.0.0.1` để phát triển trên một máy; khi thử LAN, đổi sang IP LAN của Server hoặc `0.0.0.0`. Không dùng `0.0.0.0` làm địa chỉ đích của Client.

TCP/IP là nền truyền tải. Các quy ước frame và bản tin dưới đây là giao thức tầng ứng dụng của StudyGroupApp, không phải thay đổi giao thức TCP/IP.

## Đóng khung bản tin

TCP truyền một luồng byte: một lần `read()` có thể nhận một phần bản tin hoặc nhiều bản tin cùng lúc. Vì vậy không dùng số lần đọc hay ký tự xuống dòng để suy đoán ranh giới bản tin.

Đề xuất frame:

```text
┌───────────────────────────────┬───────────────────────────────┐
│ 4 byte: độ dài N, big-endian   │ N byte: nội dung JSON UTF-8   │
└───────────────────────────────┴───────────────────────────────┘
```

- Độ dài chỉ tính payload, không tính 4 byte header; tính bằng số byte UTF-8, không phải số ký tự.
- Dùng số nguyên 32 bit, yêu cầu `1 ≤ N ≤ 1.048.576` (1 MiB).
- Bên gửi ghi độ dài rồi ghi đủ payload; không dùng Java object serialization qua mạng.
- Bên nhận đọc đủ 4 byte, kiểm tra giới hạn trước khi cấp phát bộ nhớ, rồi đọc chính xác N byte. Mẫu cài đặt có thể dùng `DataInputStream.readInt()` và `readFully()`.
- Khi sai độ dài, thiếu byte do kết nối bị đóng hoặc hết thời hạn nhận frame, đóng kết nối và dọn session. Cần thời hạn cho cả frame, không chỉ thời gian chờ giữa hai lần đọc.
- Giới hạn frame phải nhất quán ở hai phía. Chia sẻ file nếu được duyệt sẽ dùng nhiều bản tin chunk có giới hạn.

JSON giúp dễ đọc bản tin khi làm báo cáo và gỡ lỗi. Khi triển khai sẽ chọn một thư viện JSON nhỏ, xác thực cấu trúc dữ liệu và không tự viết parser JSON. Bộ khung hiện chưa thêm phụ thuộc này.

## Envelope dự kiến

```json
{
  "version": 1,
  "kind": "REQUEST",
  "type": "SYSTEM_PING",
  "requestId": "550e8400-e29b-41d4-a716-446655440000",
  "payload": {}
}
```

| Trường | Quy ước |
| --- | --- |
| `version` | Số phiên bản giao thức; bản đầu là `1` |
| `kind` | `REQUEST`, `RESPONSE` hoặc `EVENT` |
| `type` | Mã chức năng rõ nghĩa, ví dụ `SYSTEM_PING`; đây chưa phải tính năng đã triển khai |
| `requestId` | UUID do Client tạo; response giữ nguyên; event đặt `null` |
| `payload` | Object dữ liệu cụ thể; request/event không chứa trường kết quả |
| `success` | Boolean bắt buộc với response, bỏ qua ở request/event |
| `error` | `null` khi response thành công; khi thất bại là object chứa `code`, `message` |

Một response thành công:

```json
{
  "version": 1,
  "kind": "RESPONSE",
  "type": "SYSTEM_PING",
  "requestId": "550e8400-e29b-41d4-a716-446655440000",
  "payload": {},
  "success": true,
  "error": null
}
```

Khi đã xác thực envelope nhưng không hỗ trợ `type`, Server trả lỗi có cùng `requestId`; không làm dừng toàn bộ Server. Với JSON/envelope không hợp lệ hoặc phiên bản không tương thích, kết thúc kết nối bằng lỗi giao thức theo chính sách codec. Không gửi exception/stack trace nội bộ cho Client.

## Kết nối và đồng thời

- Nhiều request có thể đang chờ; ghép theo `requestId`, không dựa vào thứ tự response.
- Server có thể chủ động gửi event trên kết nối TCP sẵn có.
- Một bộ đọc và một luồng ghi tuần tự cho mỗi socket; mọi nguồn gửi đều đi qua cùng cơ chế ghi.
- Client có thời gian chờ kết nối và thời gian chờ response; mất kết nối phải hoàn tất các request đang chờ bằng lỗi.
- Không tự gửi lại thao tác thay đổi dữ liệu sau khi mất kết nối; cơ chế retry/idempotency cần được thiết kế khi thêm tính năng.
- Chính sách heartbeat và timeout cho phiên không hoạt động sẽ được quyết định ở bước triển khai.

## Kiểm thử cần có khi hiện thực

- Header/payload bị chia thành nhiều lần đọc; nhiều frame được nhận liền nhau.
- Tiếng Việt và emoji giữ nguyên sau mã hóa/giải mã UTF-8.
- Từ chối độ dài âm, bằng 0 hoặc vượt giới hạn trước khi cấp phát payload.
- Ngắt kết nối giữa frame; bản tin không hợp lệ; hết thời hạn nhận frame.
- Hai Client hoạt động độc lập; nhiều nguồn gửi không làm lẫn frame.
- Response đến khác thứ tự vẫn được ghép đúng request.
