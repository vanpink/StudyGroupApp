# Giao thức TCP v2 — Giai đoạn 1–4

Nguồn chuẩn: `Message`, `MessageType`, `StudyRequests`, `StudyResponses`, `AuthJson` và dispatcher trong mã nguồn. Client và server phải cùng `protocolVersion = 2`.

## Khung và envelope

```text
4 byte signed int32 big-endian N | N byte JSON UTF-8 (không BOM)
```

N là số byte JSON, không gồm header; `0 < N <= max.message.bytes` (mặc định 65536). Codec kiểm tra cả đọc và ghi, từ chối độ dài quá lớn trước khi cấp bộ đệm. TCP có thể chia/gộp frame: phải đọc đủ header và payload. EOF trước header là đóng bình thường; EOF giữa frame là dữ liệu cắt ngang.

```json
{"type":"HELLO","requestId":"req-1","timestamp":1791990000000,"payload":{"protocolVersion":2}}
```

Envelope có đúng bốn trường: `type` theo `[A-Z][A-Z0-9_]{0,63}`, `requestId` không rỗng/không ký tự điều khiển/tối đa 128 ký tự, `timestamp` nguyên 64 bit không âm (Unix milliseconds), `payload` object. Từ chối JSON/UTF-8 hỏng, khóa trùng, trường thiếu/thừa, kiểu sai, JSON thứ hai nối sau object; độ lồng tối đa 64.

Phản hồi giữ `requestId`; push có ID `event:<UUID>`. Client dùng duy nhất một reader, đối chiếu requestId để tách phản hồi khỏi push. Không giả định frame tiếp theo là phản hồi của yêu cầu vừa gửi. ACK chat dùng chính type `CHAT_SEND`, không có type `CHAT_ACK`.

## Bắt tay, xác thực và heartbeat

HELLO phải đến trước mọi yêu cầu trong `handshake.timeout.ms`. Sai version nhận PROTOCOL_MISMATCH và đóng. HELLO lần hai nhận BAD_REQUEST. Sau HELLO_OK, client chủ động PING theo heartbeatIntervalMillis; PONG không có payload nghiệp vụ. HELLO không phải đăng nhập.

```json
{"type":"HELLO_OK","requestId":"req-1","timestamp":1791990000001,"payload":{"protocolVersion":2,"sessionId":"connection-uuid","maxMessageBytes":65536,"sessionTimeoutMillis":30000,"heartbeatIntervalMillis":10000}}
```

Chỉ HELLO, PING, REGISTER, LOGIN, RESUME_SESSION không cần đăng nhập. Tất cả type khác qua kiểm tra phiên trong dispatcher. Phiên TCP nhàn rỗi bị đóng theo đồng hồ đơn điệu; hạn token dùng Unix milliseconds trong SQLite. Yêu cầu bị từ chối không gia hạn idle deadline.

## Danh sách message

### Kết nối và tài khoản

| Yêu cầu | Payload | Phản hồi thành công |
| --- | --- | --- |
| HELLO | `protocolVersion` (2) | HELLO_OK: version, sessionId, maxMessageBytes, sessionTimeoutMillis, heartbeatIntervalMillis |
| PING | `{}` | PONG: `{}` |
| REGISTER | username, email, fullName, studentId, password | REGISTER_OK: User |
| LOGIN | username, password | LOGIN_OK: token, expiresAt, user |
| RESUME_SESSION | token | LOGIN_OK: token, expiresAt, user |
| LOGOUT | `{}` | LOGOUT_OK: `{}` |

`User = {id, username, email, fullName, studentId}`. Username 4–20 ký tự `[a-zA-Z0-9_]`; email tối đa 254; họ tên 1–100; MSSV tối đa 32 (được rỗng); mật khẩu 8–128 ký tự có chữ và số. Server chuẩn hóa email về chữ thường. Mật khẩu lưu bằng PBKDF2WithHmacSHA256, 210000 vòng, salt 16 byte. Sai 5 lần khóa 5 phút; mật khẩu sai luôn nhận thông báo chung, kể cả tài khoản không tồn tại/đang khóa. ACCOUNT_LOCKED chỉ trả khi mật khẩu đúng nhưng tài khoản còn khóa.

Token ngẫu nhiên 32 byte, base64url không padding (43 ký tự), hạn 7 ngày. Cột sessions.token lưu fingerprint SHA-256; client chỉ lưu bearer token ở thư mục người dùng nếu chọn ghi nhớ. RESUME không gia hạn/đổi token. Đăng xuất thu hồi token, các kết nối dùng cùng token mất phiên.

Ví dụ (toàn bộ thông tin minh họa, không phải tài khoản/token thật):

```json
{"type":"REGISTER","requestId":"reg-1","timestamp":1791990000100,"payload":{"username":"sinhvien_demo","email":"demo@example.edu","fullName":"Sinh viên Demo","studentId":"SV001","password":"DemoOnly123!"}}
{"type":"LOGIN","requestId":"login-1","timestamp":1791990000200,"payload":{"username":"sinhvien_demo","password":"DemoOnly123!"}}
{"type":"LOGIN_OK","requestId":"login-1","timestamp":1791990000201,"payload":{"token":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA","expiresAt":1792594800201,"user":{"id":1,"username":"sinhvien_demo","email":"demo@example.edu","fullName":"Sinh viên Demo","studentId":"SV001"}}}
{"type":"RESUME_SESSION","requestId":"resume-1","timestamp":1791990000300,"payload":{"token":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"}}
```

### Nhóm học

Các yêu cầu nhóm trả về cùng type với request. `Group = {id, name, description, courseCode, inviteCode, ownerId, createdAt, archived, memberCount, unreadCount}`. `Member = {userId, username, fullName, role, joinedAt, online}`; role OWNER hoặc MEMBER.

| Type | Payload yêu cầu | Payload phản hồi |
| --- | --- | --- |
| GROUP_CREATE | name, description, courseCode (có thể null) | Group |
| GROUP_JOIN | inviteCode | Group |
| GROUP_LIST | `{}` | `{groups:[Group]}` |
| GROUP_DETAIL | groupId | `{group:Group,members:[Member]}` |
| GROUP_LEAVE | groupId | `{groupId}` |
| GROUP_UPDATE | groupId, name, description, courseCode | Group |
| GROUP_REGEN_INVITE | groupId | Group |
| GROUP_KICK | groupId, userId | `{groupId}` |
| GROUP_TRANSFER_OWNER | groupId, userId | `{groupId}` |
| GROUP_DELETE | groupId, archive (boolean) | `{groupId}` |

Tên nhóm 3–50 ký tự, mô tả tối đa 300, mã học phần tối đa 40. Mã mời 8 ký tự; client chuyển thành chữ hoa. Mặc định tối đa 20 nhóm/người, 50 thành viên/nhóm, cấu hình trên server. Các thao tác cập nhật, đổi mã, kick, chuyển quyền, xóa/lưu trữ chỉ OWNER được dùng. Chủ nhóm phải chuyển quyền trước khi rời. Nhóm lưu trữ chỉ đọc lịch sử; `archive=false` xóa nhóm và lịch sử nhóm qua foreign key cascade.

```json
{"type":"GROUP_CREATE","requestId":"group-1","timestamp":1791990000400,"payload":{"name":"Ôn lập trình mạng","description":"Cùng luyện TCP Socket","courseCode":"NET101"}}
{"type":"GROUP_JOIN","requestId":"join-1","timestamp":1791990000500,"payload":{"inviteCode":"ABCD2345"}}
{"type":"GROUP_EVENT","requestId":"event:example","timestamp":1791990000501,"payload":{"groupId":1,"action":"JOINED","userId":2}}
```

GROUP_EVENT gửi tới đối tượng liên quan, payload `{groupId,action,userId}`. Action: CREATED, JOINED, LEFT, UPDATED, KICKED, OWNER_CHANGED, ARCHIVED, DELETED. Client nạp lại danh sách/thành viên; người rời/bị kick không được tiếp tục đọc hoặc nhận tin mới của nhóm.

### Chat nhóm và tin nhắn riêng

Mọi yêu cầu bên dưới cần phiên hợp lệ. Đích chat phải có đúng một trong groupId hoặc recipientId khác null. Tin riêng chỉ hợp lệ khi hai người có ít nhất một nhóm chung, áp dụng cả truy cập lịch sử.

| Type | Payload yêu cầu | Payload phản hồi |
| --- | --- | --- |
| CHAT_SEND | groupId, recipientId, content, clientMsgId | ChatMessage (ACK chứa id và createdAt) |
| CHAT_HISTORY | groupId, recipientId, beforeId (null ở trang mới nhất), limit (1–50) | `{messages:[ChatMessage],hasMore:boolean}` |
| CHAT_EDIT | messageId, content | ChatMessage |
| CHAT_DELETE | messageId | ChatMessage (deletedAt có giá trị) |
| CHAT_MARK_READ | groupId, lastReadMessageId | `{groupId,lastReadMessageId,unreadCount}` |
| CHAT_CONVERSATIONS | `{}` | `{conversations:[Conversation]}` |

`ChatMessage = {id,groupId,senderId,senderName,recipientId,content,createdAt,editedAt,deletedAt,clientMsgId}`. Các timestamp chỉnh sửa/xóa chưa có là null. `Conversation = {userId,username,fullName,lastMessageId,preview,updatedAt,online}`. Không trả password_hash, fingerprint token hoặc request_hash xuống client.

Content được chuẩn hóa xuống dòng, bỏ ký tự điều khiển/format (giữ newline), trim, dài 1–2000 ký tự. Nội dung là văn bản thuần: Swing dùng JTextArea, không render HTML. clientMsgId theo `[A-Za-z0-9_-]{1,128}`; UNIQUE(sender_id,client_msg_id). Gửi lại cùng ID/đích/nội dung trả bản ghi cũ, không broadcast lần nữa; đổi nội dung với ID cũ nhận BAD_REQUEST. Server ghi DB trước push/ACK; push có thể đến trước ACK. Giới hạn gửi tin mới 5 tin/3 giây/người, dùng chung các kết nối của người đó.

History dùng `id < beforeId`, không OFFSET; mỗi trang trả thứ tự ID tăng dần. Lấy trang cũ bằng ID đầu trang hiện tại. Server có thể giảm số tin/trang để vừa max.message.bytes. Client giữ tối đa 500 tin đang hiển thị; sau nối lại tải trang mới nhất, các trang cũ vẫn xem được khi cuộn lên. Người gửi sửa/xóa tin của mình trong 15 phút; OWNER có thể xóa tin của thành viên khác trong nhóm. Xóa tin là soft delete.

```json
{"type":"CHAT_SEND","requestId":"send-1","timestamp":1791990000600,"payload":{"groupId":1,"recipientId":null,"content":"Cùng ôn bài nhé!","clientMsgId":"client-generated-uuid"}}
{"type":"CHAT_SEND","requestId":"send-1","timestamp":1791990000601,"payload":{"id":42,"groupId":1,"senderId":1,"senderName":"Sinh viên Demo","recipientId":null,"content":"Cùng ôn bài nhé!","createdAt":1791990000601,"editedAt":null,"deletedAt":null,"clientMsgId":"client-generated-uuid"}}
{"type":"CHAT_EVENT","requestId":"event:example-chat","timestamp":1791990000601,"payload":{"action":"NEW","message":{"id":42,"groupId":1,"senderId":1,"senderName":"Sinh viên Demo","recipientId":null,"content":"Cùng ôn bài nhé!","createdAt":1791990000601,"editedAt":null,"deletedAt":null,"clientMsgId":"client-generated-uuid"}}}
{"type":"CHAT_HISTORY","requestId":"history-1","timestamp":1791990000700,"payload":{"groupId":1,"recipientId":null,"beforeId":42,"limit":50}}
{"type":"CHAT_SEND","requestId":"dm-1","timestamp":1791990000800,"payload":{"groupId":null,"recipientId":2,"content":"Bạn học đến đâu rồi?","clientMsgId":"another-client-uuid"}}
```

CHAT_EVENT có action NEW/EDIT/DELETE và message. Người gửi cũng nhận event. Server lưu mốc đã đọc cho nhóm; huy hiệu DM ở client đếm push trong phiên chạy, API v2 chưa có mốc đọc DM bền vững.

### Presence và typing

| Type | Chiều | Payload |
| --- | --- | --- |
| PRESENCE_SNAPSHOT | request client → server | `{}` |
| PRESENCE_SNAPSHOT | response hoặc push server → client | `{userIds:[id...]}` các user online nhìn thấy được |
| PRESENCE_UPDATE | push server → client | `{userId,online}` |
| TYPING_START / TYPING_STOP | request client → server | `{groupId}` |
| TYPING_START / TYPING_STOP | response server → client | `{groupId}` |
| TYPING_START / TYPING_STOP | push server → client | `{groupId,userId,fullName,expiresAt}` |

Một user có nhiều kết nối: chỉ offline khi kết nối cuối cùng kết thúc. Snapshot gồm chính mình và người chung nhóm đang online. Typing chỉ trong nhóm; TTL 5 giây, server giới hạn push 1 lần/giây/user/nhóm; client cập nhật khoảng 2,5 giây khi gõ và STOP sau 2 giây không gõ. Timeout, logout, rời nhóm dọn presence/typing.

## Mã lỗi

ERROR có `{code,message}` và có thể thêm `fields` (map tên ô → thông báo). Client hiện thông báo tiếng Việt và ánh xạ lỗi username/email/password vào ô tương ứng.

```json
{"type":"ERROR","requestId":"reg-1","timestamp":1791990000900,"payload":{"code":"USERNAME_TAKEN","message":"Tên đăng nhập đã được sử dụng.","fields":{"username":"Tên đăng nhập đã được sử dụng."}}}
```

| Mã | Ý nghĩa |
| --- | --- |
| HANDSHAKE_REQUIRED | Chưa gửi HELLO; đóng socket |
| PROTOCOL_MISMATCH | Sai version; đóng socket |
| MESSAGE_TOO_LARGE | Frame quá lớn; lỗi đọc frame đóng socket; lỗi tạo history có thể trả ERROR và giữ kết nối |
| BAD_REQUEST | Sai frame/JSON/envelope (đóng); sai payload/thao tác (thường giữ kết nối) |
| UNSUPPORTED_TYPE | Không có handler cho type |
| INTERNAL_ERROR | Lỗi nội bộ; không lộ SQL/stacktrace; lỗi handler dự kiến giữ kết nối, runtime bất ngờ đóng |
| AUTH_REQUIRED | Chưa đăng nhập/không còn danh tính kết nối |
| AUTH_FAILED | Yêu cầu nghiệp vụ không có danh tính hợp lệ |
| SESSION_EXPIRED | Token hết hạn/đã bị thu hồi/không hợp lệ |
| USERNAME_TAKEN / EMAIL_TAKEN | Tên đăng nhập/email trùng |
| INVALID_CREDENTIALS | Tên đăng nhập hoặc mật khẩu không đúng |
| ACCOUNT_LOCKED | Mật khẩu đúng nhưng tài khoản đang tạm khóa |
| WEAK_PASSWORD / VALIDATION_FAILED | Mật khẩu yếu/dữ liệu không hợp lệ |
| RATE_LIMITED | Giới hạn LOGIN/REGISTER theo IP hoặc chat theo user |
| GROUP_NOT_FOUND / INVALID_INVITE_CODE | Không có nhóm/mã mời không hợp lệ |
| ALREADY_MEMBER / NOT_MEMBER | Đã tham gia/chưa hoặc không còn là thành viên |
| NOT_OWNER | Thiếu quyền chủ nhóm/chủ tin nhắn |
| GROUP_FULL / LIMIT_REACHED | Nhóm đầy/đạt số nhóm tối đa |
| MESSAGE_TOO_LONG / MESSAGE_NOT_FOUND | Tin quá dài/tin không truy cập được |
| EDIT_WINDOW_EXPIRED | Quá 15 phút sửa/xóa tin của mình |
| DM_NOT_ALLOWED | Không được nhắn riêng hoặc truy cập lịch sử này |
| TIMEOUT / SERVER_BUSY | Enum dự trữ; hiện timeout/pool đầy đóng socket trực tiếp |

Lỗi frame chưa biết requestId dùng `unavailable` nếu còn gửi được ERROR. Không log password, bearer token hoặc nội dung chat. LOGIN mặc định 20/phút/IP, REGISTER 5/phút/IP, cấu hình được.

## Tương thích và giới hạn phạm vi

v2 không chấp nhận HELLO v1 hoặc giao thức dòng JOIN/MSG cũ. Dữ liệu cũ vẫn được migration giữ lại; mã UI/transport legacy chỉ để tham khảo và không được entry point gọi. GĐ3–4 dùng TCP hiện tại, chưa TLS; TLS/deploy/hardening thuộc GĐ8. Không có file, lịch học, quiz hoặc tính năng GĐ5+ trong danh sách này.

## Đợt tái thiết kế giao diện

Đợt chốt UI ngày 17/10/2026 chỉ sửa điều kiện chạy test GUI và tài liệu; giao thức v2 và schema giữ nguyên.

Giữ nguyên v2, 34 loại message và 29 mã lỗi. Không thêm message cho tab giữ chỗ hoặc dashboard. Dashboard quản trị là chức năng cục bộ của tiến trình server qua AdminService, không có giao thức quản trị từ xa. Ngắt phiên làm đóng TCP như mất kết nối thông thường; client tiếp tục HELLO / RESUME_SESSION và tải lại lịch sử. Khóa tài khoản thu hồi các token hiện có; RESUME_SESSION tiếp theo trả SESSION_EXPIRED theo quy tắc hiện hành.
