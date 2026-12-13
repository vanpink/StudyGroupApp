# Giao thức TCP v2 — Giai đoạn 1–6

Nguồn chuẩn: `Message`, `MessageType`, DTO và dispatcher trong mã nguồn. Client và server phải cùng `protocolVersion = 2`. GĐ5 thêm message tài nguyên; Duel thêm 16 loại thông điệp (tổng 66). Không đổi envelope TCP v2 hay message/DTO cũ. Database schema version hiện tại là 6.

Đợt chuẩn hóa UI 19/10/2026 không thay DTO, codec/frame, MessageType, version giao thức hoặc schema; Điểm yếu chỉ là placeholder UI nên việc gỡ không cần migration.
Đợt hỗ trợ chạy IntelliJ ngày 18–19/10/2026 chỉ khai báo FlatLaf trực tiếp ở server và bổ sung hướng dẫn chạy; không đổi giao thức, message hoặc schema.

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
| RATE_LIMITED | Giới hạn LOGIN/REGISTER theo IP, chat/tài nguyên theo user hoặc số upload đang mở |
| GROUP_NOT_FOUND / INVALID_INVITE_CODE | Không có nhóm/mã mời không hợp lệ |
| ALREADY_MEMBER / NOT_MEMBER | Đã tham gia/chưa hoặc không còn là thành viên |
| NOT_OWNER | Thiếu quyền chủ nhóm/người tạo tài nguyên hoặc chủ tin nhắn |
| GROUP_FULL / LIMIT_REACHED | Nhóm đầy/đạt số nhóm tối đa |
| MESSAGE_TOO_LONG / MESSAGE_NOT_FOUND | Tin quá dài/tin không truy cập được |
| EDIT_WINDOW_EXPIRED | Quá 15 phút sửa/xóa tin của mình |
| DM_NOT_ALLOWED | Không được nhắn riêng hoặc truy cập lịch sử này |
| TIMEOUT / SERVER_BUSY | Enum dự trữ; hiện timeout/pool đầy đóng socket trực tiếp |

Lỗi frame chưa biết requestId dùng `unavailable` nếu còn gửi được ERROR. Không log password, bearer token hoặc nội dung chat. LOGIN mặc định 20/phút/IP, REGISTER 5/phút/IP, cấu hình được.

## Tương thích và giới hạn phạm vi

v2 không chấp nhận HELLO v1 hoặc giao thức dòng JOIN/MSG cũ. Dữ liệu cũ vẫn được migration giữ lại; mã UI/transport legacy chỉ để tham khảo và không được entry point gọi. GĐ5 chỉ bổ sung các type/payload mới ở phần dưới, giữ envelope, framing và DTO cũ. Chưa có quiz, ghi chú hay TLS; TLS/deploy/hardening thuộc GĐ8.

## Đợt tái thiết kế giao diện

Đợt chốt UI ngày 17/10/2026 chỉ sửa điều kiện chạy test GUI và tài liệu; giao thức v2 và schema giữ nguyên ở thời điểm đó.

Tại thời điểm chốt UI, giữ nguyên v2, 34 loại message và 29 mã lỗi; GĐ5 sau đó thêm 16 type (tổng 50), không thêm mã lỗi. Dashboard quản trị là chức năng cục bộ của tiến trình server qua AdminService, không có giao thức quản trị từ xa. Ngắt phiên làm đóng TCP như mất kết nối thông thường; client tiếp tục HELLO / RESUME_SESSION và tải lại lịch sử. Khóa tài khoản thu hồi các token hiện có; RESUME_SESSION tiếp theo trả SESSION_EXPIRED theo quy tắc hiện hành.

## Tài nguyên nhóm và thông báo — GĐ5

Các yêu cầu bên dưới đều cần đăng nhập, trả cùng type/requestId. Timestamp dùng epoch milliseconds UTC; client hiển thị múi giờ máy. Group ID trỏ tới study_groups hiện có. Chỉ thành viên được xem/sửa; nhóm lưu trữ chỉ đọc; xóa cần người tạo/người tải hoặc OWNER. Mọi kiểm tra ở server, trong transaction SQLite cùng thao tác metadata.

| Type | Payload yêu cầu | Payload phản hồi |
|---|---|---|
| DOCUMENT_UPLOAD_BEGIN | groupId, name, size, sha256 | uploadId, chunkBytes |
| DOCUMENT_UPLOAD_CHUNK | uploadId, offset, data (base64) | received |
| DOCUMENT_UPLOAD_COMMIT | uploadId | Document |
| DOCUMENT_UPLOAD_CANCEL | uploadId | ok |
| DOCUMENT_LIST | groupId, beforeId | items: Document[], nextCursor |
| DOCUMENT_DOWNLOAD | groupId, id, offset | offset, data (base64), last, size, sha256 |
| DOCUMENT_DELETE | groupId, id | ok |
| SCHEDULE_SAVE | groupId, id, title, startsAt, endsAt, location, notes | Schedule |
| SCHEDULE_LIST | groupId, from, to, beforeId | items: Schedule[], nextCursor |
| SCHEDULE_DELETE | groupId, id | ok |
| TASK_SAVE | groupId, id, title, description, assigneeId (nullable), dueAt, status | Task |
| TASK_LIST | groupId, status (nullable), assigneeId (nullable), beforeId | items: Task[], nextCursor |
| TASK_DELETE | groupId, id | ok |
| NOTIFICATION_LIST | beforeId | items: Notification[], nextCursor, unreadCount |
| NOTIFICATION_READ | id | ok |
| NOTIFICATION_EVENT (push) | — | changed: true |

- Document: id, groupId, name, uploaderId, uploaderName, size, sha256, createdAt. Không có đường dẫn lưu trữ server.
- Schedule: id, groupId, creatorId, title, startsAt, endsAt, location, notes, createdAt.
- Task: id, groupId, creatorId, title, description, assigneeId, assigneeName (nullable), dueAt, status, createdAt, revision.
- Notification: id, groupId, kind, title, entityId, createdAt, readAt (nullable). kind: DOCUMENT_NEW, SCHEDULE_NEW, TASK_ASSIGNED, TASK_DUE.
- SAVE: id=0 tạo mới, id>0 sửa. Tiêu đề 1–120 ký tự; notes/description tối đa 1.000; location tối đa 300. endsAt phải lớn hơn startsAt. Thời gian dương và không quá 01/01/2100 UTC. TaskStatus: TODO / IN_PROGRESS / DONE. Người được giao phải thuộc nhóm.
- beforeId=0 lấy trang đầu; trang sau gửi nextCursor. Tối đa 20 mục, ID giảm dần; nextCursor=0 là hết. Với khung nhỏ, server giảm trang cho vừa max.message.bytes. Lịch lọc startsAt trong [from,to), khoảng truy vấn tối đa 366 ngày; client sắp xếp trang đã tải theo thời gian. Badge unreadCount đếm toàn bộ thông báo chưa đọc còn quyền truy cập, không chỉ trang hiện tại.
- NOTIFICATION_READ chỉ đổi thông báo của chính người gọi còn là thành viên nhóm. Không tìm thấy thì trả ok để thao tác lặp an toàn.

### Truyền tệp

Mặc định 10 MiB/tệp; cấu hình documents.max.bytes, documents.directory, documents.extensions trong server.properties. Defaults nằm trong resource của server, file cấu hình bên ngoài chỉ cần khai báo phần muốn ghi đè. Đuôi mặc định: pdf, txt, doc, docx, ppt, pptx, xls, xlsx, png, jpg, jpeg, zip.

1. Client tính SHA-256 bằng luồng nền; BEGIN gửi số byte thật và hash 64 ký tự hex chữ thường.
2. Server trả uploadId UUID và chunkBytes (tối đa 16.384 byte, giảm theo kích thước frame).
3. CHUNK gửi base64 của byte gốc, offset phải đúng số byte đã nhận. Không cho khối rỗng, lặp hoặc vượt kích thước khai báo.
4. COMMIT chỉ thành công khi đủ byte và đúng hash. Metadata và thông báo tài liệu mới được commit cùng transaction.
5. CANCEL hủy phần đang tải, không tạo metadata. Client hủy download bằng cách ngừng yêu cầu và xóa tệp tạm trên máy; chỉ đổi sang tên đích khi đủ byte/hash, không ghi đè tệp đã có.

Upload gắn với user và kết nối TCP cụ thể; ngắt kết nối/hủy/đóng server dọn phần tạm. Mỗi user tối đa 2 upload đồng thời, toàn server 32; upload không hoạt động 5 phút hết hạn. Không hỗ trợ resume upload: khi mất kết nối phải tải lại. Tên hiển thị 1–160 ký tự, chuẩn hóa NFKC, thay ký tự điều khiển/ký tự tên Windows cấm bằng _, từ chối slash/backslash, '..', tên thiết bị và đuôi ngoài allowlist. Tên lưu trữ là UUID.blob do server sinh, không dùng tên/path từ client.

Ví dụ tệp ASCII ba byte 'abc' (tài khoản/ID minh họa):

```json
{"type":"DOCUMENT_UPLOAD_BEGIN","requestId":"file-1","timestamp":1792281600000,"payload":{"groupId":1,"name":"notes.txt","size":3,"sha256":"ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"}}
{"type":"DOCUMENT_UPLOAD_BEGIN","requestId":"file-1","timestamp":1792281600001,"payload":{"uploadId":"00000000-0000-0000-0000-000000000001","chunkBytes":16384}}
{"type":"DOCUMENT_UPLOAD_CHUNK","requestId":"file-2","timestamp":1792281600002,"payload":{"uploadId":"00000000-0000-0000-0000-000000000001","offset":0,"data":"YWJj"}}
{"type":"DOCUMENT_UPLOAD_COMMIT","requestId":"file-3","timestamp":1792281600003,"payload":{"uploadId":"00000000-0000-0000-0000-000000000001"}}
{"type":"TASK_SAVE","requestId":"task-1","timestamp":1792281600004,"payload":{"groupId":1,"id":0,"title":"Ôn TCP","description":"","assigneeId":2,"dueAt":1792454400000,"status":"TODO"}}
{"type":"NOTIFICATION_EVENT","requestId":"event:example","timestamp":1792281600005,"payload":{"changed":true}}
```

### Thông báo, tương thích và lỗi

NOTIFICATION_LIST vừa tải inbox bền vững vừa đăng ký nhận hint realtime cho kết nối. Client cũ không gửi lệnh này nên không nhận type push mới. Client GĐ5 gọi lại sau LOGIN/RESUME_SESSION/reconnect và làm mới mỗi 30 giây; hint realtime chỉ yêu cầu tải lại các dòng đã được server kiểm tra quyền. Token hoặc nội dung tệp không xuất hiện trong hint.

Thông báo mới được tạo cho thành viên khác người tạo khi có tài liệu/buổi học; giao việc thông báo người được giao. Scanner chạy riêng, mặc định 60 giây, tạo nhắc khi còn <=24 giờ hoặc <=1 giờ và chưa quá hạn/chưa DONE. Khi bắt đầu trong mốc 1 giờ chỉ sinh mốc 1h, không gửi bù cả 24h. Dedupe bền vững theo task ID + dueAt + assignee + mốc; thay deadline/người nhận tạo khóa mới. Mỗi lượt tối đa 200 task chưa thông báo; các lượt sau tiếp tục phần còn lại. UNIQUE(user_id,dedup_key) và transaction chống trùng khi quét đồng thời/restart.

Dùng lại lỗi hiện có: NOT_MEMBER (không có quyền nhóm), NOT_OWNER (không có quyền xóa), VALIDATION_FAILED (metadata/thời gian/tên/hash/khối sai, mục đã mất), RATE_LIMITED (upload đang mở hoặc 120 thao tác tạo/sửa/xóa mỗi phút/user), MESSAGE_TOO_LARGE (khung không chứa nổi một mục), INTERNAL_ERROR (lỗi lưu trữ/tệp, không lộ chẩn đoán). Client cũ có thể tiếp tục tài khoản/chat; client GĐ5 cần server GĐ5 để dùng các tab mới.

## Kho đề và Duel — GĐ6

Các yêu cầu dưới đây cần đăng nhập; tất cả request/response vẫn dùng frame length-prefixed v2 và payload JSON. Thành công trả về cùng type với request; lỗi dùng envelope `ERROR` hiện có. `QUIZ_LIST` chỉ trả đề công khai và đề riêng của groupId đang là thành viên; nếu không có groupId thì chỉ liệt kê kho chung. `QUIZ_DETAIL` không trả đáp án đúng. Chỉ thành viên nhóm được tạo, vào hoặc bắt đầu phòng với đề `GROUP_BANK` thuộc đúng nhóm đó. Đề `PUBLIC_BANK` dành cho luyện tập cá nhân, kể cả khi đã chọn nhóm.

| Type | Payload chính | Kết quả |
| --- | --- | --- |
| QUIZ_LIST | `{groupId?, scope?, subject?, keyword?, beforeId, limit}` | `{items:[QuizSummary],nextCursor}` |
| QUIZ_DETAIL | `{id,groupId?}` | `{quiz,questions:[{id,index,prompt,options:{A,B,C,D}}]}` |
| QUIZ_OPEN | `{id,groupId?}` | `{detail:QuizDetail,multipleIds:[questionId]}`. Chỉ các câu có nhiều đáp án đúng nằm trong danh sách. |
| QUIZ_GRADE | `{quizId,answers:[{questionId,selectedOptions}]}` | Bài kho chung hoàn chỉnh nhận `{quizId,marks:[{questionId,selected,key}]}`. So sánh hai tập để hiển thị đúng hoặc sai. |
| DUEL_PLAY_STATE | `{roomId}` | `{state:DuelState,multiple:boolean}` cho người chơi trong phòng. |
| DUEL_REVIEW | `{roomId}` | Cùng dạng với QUIZ_GRADE. Server lấy lựa chọn từ lượt chơi của phiên đăng nhập, chỉ khi phòng FINISHED. Câu bỏ qua có selected rỗng. |
| QUIZ_SUBMIT | `{quizId,answers:[{questionId,selectedOptions:["A","C"]},…]}` | `{quizId,correct,total}` chỉ dành cho kho chung |
| QUIZ_SAVE | `{id,groupId?,scope,subject,title,description,questions:[{prompt,options,correctOptions}]}` | `QuizSummary` |
| QUIZ_DELETE | `{id,groupId?}` | `{ok:true}` |
| DUEL_CREATE | `{groupId,quizId,questionSeconds}` | `DuelRoom` kèm mã phòng, chỉ với đề của chính nhóm |
| DUEL_JOIN | `{groupId,code}` | `DuelRoom` |
| DUEL_START | `{roomId}` | `DuelRoom` |
| DUEL_STATE | `{roomId}` | `{room,questionIndex,question,questionDeadline,serverNow,answered}` |
| DUEL_ANSWER | `{roomId,questionIndex,selectedOptions:["A",...]}` | `{questionIndex,scoreAwarded,participantFinished,room}` |
| DUEL_LEADERBOARD | `{groupId,limit}` | `{groupId,entries:[{rank,userId,name,score,correct,answered,matches,wins,accuracyPercent}]}` |
| DUEL_EVENT | push `{groupId,roomId,action}` | Push tới session online trong nhóm |

`QuizSummary = {id,groupId?,ownerId,ownerName,scope,subject,title,description,questionCount,createdAt}`. `scope` là `GROUP_BANK` hoặc `PUBLIC_BANK`; group bank bắt buộc groupId, public bank bắt buộc null. Đề có 11–100 câu, mỗi câu đúng bốn lựa chọn A–D và một hoặc nhiều đáp án đúng. Thời gian mỗi câu 15–120 giây. Đề đã dùng trong trận không thể sửa/xóa để bảo toàn lịch sử.

```json
{"type":"QUIZ_LIST","requestId":"quiz-1","timestamp":1791990001000,"payload":{"groupId":12,"scope":"GROUP_BANK","subject":"Lập trình mạng","keyword":"TCP","beforeId":0,"limit":50}}
{"type":"QUIZ_SAVE","requestId":"quiz-2","timestamp":1791990001100,"payload":{"id":0,"groupId":12,"scope":"GROUP_BANK","subject":"Lập trình mạng","title":"TCP cơ bản","description":"Ôn tập","questions":[{"prompt":"TCP cung cấp gì?","options":{"A":"Có thứ tự","B":"Tin cậy","C":"Giữ ranh giới write","D":"Điều khiển luồng"},"correctOptions":["A","B","D"]}]}}
{"type":"DUEL_ANSWER","requestId":"answer-1","timestamp":1791990001200,"payload":{"roomId":44,"questionIndex":0,"selectedOptions":["A","B","D"]}}
{"type":"DUEL_EVENT","requestId":"event:example","timestamp":1791990001201,"payload":{"groupId":12,"roomId":44,"action":"ANSWER_RECORDED"}}
```

**Luyện tập cá nhân.** Sau đăng nhập, dùng `QUIZ_DETAIL` với `groupId: null`. Client mới mở bằng `QUIZ_OPEN` và gửi `QUIZ_GRADE` khi nộp bài. Client cũ có thể dùng `QUIZ_SUBMIT`. Mỗi câu phải xuất hiện đúng một lần, gồm đúng một lựa chọn với câu đơn, hoặc 1–4 lựa chọn khác nhau từ A đến D với câu nhiều đáp án. Server đối chiếu đúng tập đáp án, bỏ qua thứ tự. Đề thay đổi làm các mã câu không còn khớp thì cần tải lại. Phản hồi của `QUIZ_SUBMIT` gồm tổng số câu, số câu đúng và mã đề. Gửi lại không tạo bản ghi, phòng, sự kiện hay điểm xếp hạng. Client hiển thị điểm theo thang 10, làm tròn một chữ số thập phân.

Lỗi dùng `VALIDATION_FAILED` cho dữ liệu/phạm vi/thời gian sai, `NOT_MEMBER` cho người ngoài nhóm, `NOT_OWNER` khi không có quyền sửa/xóa, `RATE_LIMITED` khi vượt hạn mức, `GROUP_NOT_FOUND` cho bộ đề/phòng không tồn tại và `INTERNAL_ERROR` cho lỗi không dự kiến.
