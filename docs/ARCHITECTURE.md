# Kiến trúc StudyGroupApp — Giai đoạn 1–6

Java 17+, Maven multi-module; package `vn.edu.studygroup.*`. Client Swing + FlatLaf kết nối server bằng TCP JSON v2; chỉ server truy cập SQLite. GĐ5 thêm tài liệu, lịch học, công việc/deadline và thông báo; GĐ6 thêm kho đề, luyện tập cá nhân và Duel nhóm. Tab Ghi chú đọc nội dung buổi học theo nhóm và tháng từ bảng schedules. Duel được đăng ký qua WorkspaceTab/ServiceLoader.

Đợt chuẩn hóa UI 19/10/2026: bỏ placeholder Điểm yếu; registry chung sắp xếp Chat/Lịch/Việc/Tệp/Ghi chú/Duel và Ctrl+1..6. Tab Ghi chú đọc nội dung buổi học theo nhóm và tháng từ bảng schedules. Duel dùng màu semantic trong hai theme properties.
## Sơ đồ tầng

```mermaid
flowchart TD
    Entry[ClientApplication: đọc client.properties] --> Theme[FlatLaf / ThemeManager]
    Theme --> Auth[AuthController / AuthFrame / AuthPanel]
    Auth --> Main[MainController / MainFrame / MainPanel]
    Auth --> Accounts[AccountService]
    Main --> Collab[CollaborationService client]
    Collab --> Accounts
    Accounts --> Transport[ChatClient extends ProtocolClient]
    Transport <-->|length prefix + JSON v2| Socket[ChatServer / ClientHandler]
    Socket --> Dispatch[MessageDispatcher: handshake + phiên]
    Dispatch --> Handlers[HelloHandler / PingHandler / AuthHandler / CollaborationHandler]
    Handlers --> Services[HandshakeService / HeartbeatService / AuthService / CollaborationService]
    Services --> Repo[AccountRepository / CollaborationRepository]
    Repo --> JDBC[repository.impl: JDBC PreparedStatement]
    JDBC --> DB[(SQLite WAL)]
    Services --> Hub[RealtimeHub + ClientSession queue]
    Hub --> Socket
```

`common` chứa codec, Message/MessageType, DTO, validation dùng chung và ErrorCode; client/server cùng phụ thuộc common, không phụ thuộc nhau khi chạy. Client chỉ phụ thuộc server ở scope test để chạy tích hợp thật, server và SQLite không được đóng gói vào client.jar.

Server khai báo trực tiếp FlatLaf 3.6.1 trong pom.xml vì entry point dashboard import FlatLightLaf. Đây là cùng thư viện/phiên bản đã dùng ở common/client; không đổi kiến trúc hoặc thêm thư viện runtime mới. Sau thay đổi POM cần reload Maven trong IntelliJ để cập nhật mô hình dependency.

## Package và trách nhiệm

| Package | Nội dung |
| --- | --- |
| common.protocol.message / codec | Envelope v2, type, length prefix, JSON UTF-8, kiểm tra giới hạn |
| common.dto / error | DTO tài khoản, nhóm/chat/presence, học liệu, Duel; mã lỗi và validation |
| client.bootstrap / config | Main Swing; đọc properties trước khi vào EDT |
| client.network | ChatClient/ProtocolClient: một reader, map requestId → future, push listeners, timeout, đóng socket |
| client.service | AccountService thay kết nối, HELLO, auth/heartbeat; CollaborationService chuyển DTO và kiểm tra dữ liệu nhận |
| client.session | CurrentSession giữ AuthResult trong RAM; SessionStore lưu duy nhất token theo endpoint dưới user.home |
| client.ui.theme / component | Palette sáng/tối, icon tự vẽ, BrandPanel, FormField với nút con mắt riêng |
| client.ui.view | AuthFrame/AuthPanel và MainFrame/MainPanel; render, model, dialog; không gọi mạng |
| client.ui.controller | AuthController quản lý form, phiên, worker, heartbeat/reconnect/lifecycle; MainController quản lý nhóm/chat/history/push và các sự kiện Swing |
| server.bootstrap / config | Đọc server.properties, log, shutdown hook |
| server.network / dispatcher / handler | Accept, decode, kiểm tra handshake/phiên, route, đổi payload thành DTO |
| server.service | Validation, quyền, PBKDF2, rate limit, nhóm, chat và idempotency |
| server.repository / impl | Database migration; các repository JDBC, SQL chỉ nằm ở tầng này |
| server.session | ClientSession, SessionManager, RealtimeHub: socket, deadline, nhiều kết nối/user, presence/typing |

Đợt tổ chức mã theo tính năng (28/10/2026) xóa các lớp client legacy `ClientFrame`, `AccountFrame`, `LegacyTextClient` và server `ui/Style.java`: tổng cộng 4 tệp, 829 dòng mã không còn tham chiếu trong luồng chạy. Client hiện đi qua `ClientApplication` → Auth/Main controller và transport TCP v2. Đợt này không đổi package diagram, protocol, schema, DTO, codec, frame TCP, POM hoặc test.

## Luồng đăng nhập và khôi phục phiên

```mermaid
sequenceDiagram
    participant V as AuthPanel (EDT)
    participant C as AuthController
    participant W as Worker / AccountService
    participant S as Server
    participant D as SQLite
    V->>C: Submit đăng ký / đăng nhập
    C->>C: Validate, char[], khóa nút, Đang xử lý
    C->>W: Tác vụ nền
    W->>S: HELLO v2 (khi kết nối mới)
    S-->>W: HELLO_OK
    W->>S: REGISTER / LOGIN
    S->>D: Kiểm tra dữ liệu, hash / xác minh hash, lưu session fingerprint
    S-->>W: REGISTER_OK / LOGIN_OK hoặc ERROR + fields
    W->>W: Xóa char[] và payload nhạy cảm; lưu token nếu ghi nhớ
    W-->>C: invokeLater kết quả
    C-->>V: Lỗi dưới ô / chuyển tab / mở MainFrame
    Note over W,S: Mở lại: HELLO → RESUME_SESSION → LOGIN_OK
```

Username/email trùng hiển thị đúng ô. Đăng ký xong điền username ở tab đăng nhập. Nút reveal của từng JPasswordField độc lập; thanh độ mạnh cập nhật khi gõ; Caps Lock hỏi trạng thái từ toolkit khi focus/gõ. Enter submit, thứ tự component theo form để Tab chuyển ô. Các thao tác mạng không chạy trên EDT; transport có guard từ chối nếu bị gọi trên EDT.

Token lưu ở `${user.home}/.studygroup/session-<hash-endpoint>.properties`, chỉ chứa khóa token; file quá lớn/sai định dạng bị bỏ. Ghi qua file tạm rồi atomic move nếu hỗ trợ; Unix đặt mode 0600. Không lưu mật khẩu. Đóng cửa sổ giữ token nếu đã chọn ghi nhớ; Đăng xuất gửi LOGOUT và xóa token địa phương.

Mất socket/timeout → banner, khóa gửi, backoff 1/2/4/8/16/30 giây → kết nối mới + HELLO + RESUME_SESSION. Khôi phục danh sách, presence, thành viên và trang chat mới nhất; tin cũ tải tiếp theo beforeId. Token hết hạn quay về AuthFrame. Nút Thử lại ở màn auth bỏ chờ backoff. Heartbeat chạy riêng trên worker, theo khoảng server công bố.

## Luồng chat và presence

```mermaid
sequenceDiagram
    participant A as MainController A (EDT)
    participant W as Worker / transport
    participant S as Server service
    participant D as SQLite
    participant H as RealtimeHub
    participant B as Client B
    A->>A: Tin tạm + clientMsgId, trạng thái Đang gửi
    A->>W: CHAT_SEND
    W->>S: Request v2
    S->>S: Phiên, thành viên/quyền DM, validation, rate limit
    S->>D: Lưu tin với UNIQUE(sender_id,client_msg_id)
    S->>H: CHAT_EVENT NEW sau khi lưu
    H-->>B: Push cho đúng người nhận
    H-->>W: Push cho người gửi
    S-->>W: CHAT_SEND ACK cùng requestId
    W-->>A: invokeLater: gộp event/ACK, hiển thị Đã gửi
    Note over A,W: Lỗi → bấm gửi lại với cùng clientMsgId
```

MainFrame chia ba cột: nhóm và DM; nội dung chat; thành viên. Đúp chuột thành viên để nhắn riêng. Cài đặt nhóm có mã mời, đổi tên/mô tả, đổi mã, chuyển chủ, kick, lưu trữ/xóa/rời theo quyền. Menu chuột phải tin có sửa/xóa hoặc gửi lại/bỏ tin lỗi.

Chat renderer dùng văn bản thuần, chia ngày và gom tin gần nhau của cùng người. Enter gửi, Shift+Enter xuống dòng. Khi đang xem tin cũ không ép cuộn xuống; hiện nút Có tin mới. Cuộn lên tải trang tối đa 50 tin; giữ tối đa 500 tin hiển thị, outbox tối đa 50 tin chưa xác nhận (chỉ RAM). ID từ server và clientMsgId tránh trùng khi ACK và push đến khác thứ tự. Phản hồi thuộc cuộc trò chuyện trước bị bỏ bằng số thế hệ khi đổi nhóm/mất kết nối.

Huy hiệu nhóm dựa trên group_members.last_read_message_id ở server. DM hiện đếm push chưa đọc trong phiên chạy; chưa có mốc đọc DM bền vững trong API v2. Server push presence chỉ tới người chung nhóm, online khi còn ít nhất một kết nối. Typing có TTL 5 giây, client cũng xóa trạng thái quá hạn. Không giữ nội dung tin hay mật khẩu trong log.

## Đồng thời và tài nguyên

Server Java 17: accept thread + ThreadPoolExecutor giới hạn worker, một ClientHandler/kết nối; quá tải đóng kết nối mới. Mỗi session có outbound queue giới hạn 256 và writer riêng, client chậm bị đóng để không giữ luồng broadcast. SessionManager quét handshake/idle deadline; RealtimeHub quản lý nhiều session/user. Nghiệp vụ collaboration đồng bộ hóa để giữ thứ tự lưu/event; JDBC dùng connection/statement/resultset trong try-with-resources.

Client có một reader/kết nối; yêu cầu chờ CompletableFuture ở worker, tối đa 32 yêu cầu chờ, ghi frame qua write lock. AuthController sở hữu pool hai luồng và backoff; UI/model chỉ cập nhật trên EDT. Khi đóng: dừng timer của MainController, shutdownNow worker, đóng socket ở luồng cleanup để đánh thức reader/pending futures. Tests kiểm tra worker/reader và server executor kết thúc. GĐ5 có ba worker tuần tự cho ba controller tài nguyên và một worker inbox; chúng dùng chung transport, khởi tạo luồng khi có việc và đóng theo vòng đời MainController. Không tạo executor theo từng lần đổi nhóm.

## SQLite và ER (schema 6; phần bảng có trước GĐ5)

SQLite nằm trong tiến trình server, không có cổng DB riêng. `journal_mode=WAL`, `foreign_keys=ON`, `busy_timeout=5000`. Migration chạy có transaction, tuần tự theo schema_version; DB version mới hơn code hoặc lịch sử version đứt đoạn bị từ chối. Migration 5 thêm bốn bảng tài nguyên và migration 6 thêm các bảng Duel ở sơ đồ [DUEL.md](DUEL.md); không sửa cấu trúc hay xóa dữ liệu bảng cũ.

```mermaid
erDiagram
    users ||--o{ sessions : owns
    users ||--o{ study_groups : owner_id
    users ||--o{ group_members : user_id
    study_groups ||--|{ group_members : group_id
    study_groups o|--o{ messages : group_id
    users ||--o{ messages : sender_id
    users o|--o{ messages : recipient_id
    users {
        integer id PK
        text username UK "NOCASE"
        text email UK
        text full_name
        text student_id
        text password_hash
        integer created_at
        integer failed_attempts
        integer locked_until
    }
    sessions {
        text token PK "SHA-256 fingerprint"
        integer user_id FK
        integer created_at
        integer expires_at
    }
    study_groups {
        integer id PK
        text name
        text description
        text course_code
        text invite_code UK
        integer owner_id FK
        integer created_at
        integer is_archived
    }
    group_members {
        integer group_id PK,FK
        integer user_id PK,FK
        text role
        integer joined_at
        integer last_read_message_id
    }
    messages {
        integer id PK
        integer group_id FK "nullable"
        integer sender_id FK
        integer recipient_id FK "nullable"
        text content
        integer created_at
        integer edited_at "nullable"
        integer deleted_at "nullable"
        text client_msg_id
        text request_hash
    }
    schema_version {
        integer version PK
        text applied_at
    }
    channels {
        text name PK
        text course_name
        text class_name
        text lecturer
        text school
    }
    legacy_messages {
        integer id PK
        text sender
        text content
        text created_at
        text channel
    }
    reviews {
        text channel PK
        text reviewer PK
        integer stars
        text comment
        text created_at
    }
```

Các bảng legacy channels/reviews/legacy_messages liên hệ theo tên channel trong nghiệp vụ cũ, không có FK khai báo nên sơ đồ không vẽ ràng buộc giả. schema_version độc lập. last_read_message_id là mốc, không FK. messages bắt buộc XOR(group_id,recipient_id), UNIQUE(sender_id,client_msg_id); group_members có đúng tối đa một OWNER nhờ partial unique index. Chỉ mục trên (group_id,id), (sender_id,recipient_id,id), group_members.user_id, sessions.user_id/expires_at phục vụ truy vấn.

Migration 1 tạo dữ liệu học phần/chat cũ; 2 thêm tên môn/lớp/giảng viên/trường; 3 tạo users/sessions; 4 đổi messages cũ thành legacy_messages, tạo study_groups/group_members/messages mới. IDs và nội dung cũ được giữ. Xóa nhóm cascade membership và tin nhóm; xóa tin dùng deleted_at.

## Cấu hình và chạy

Server đọc mặc định trong JAR rồi override `server.properties` hoặc `--config <file>`; đường dẫn tương đối tính theo thư mục chứa config. Client đọc mặc định trong JAR rồi `client.properties` ở working directory hoặc `--config <file>`. Không ghi đè file cấu hình của người dùng.

| Server | Mặc định |
| --- | --- |
| bind.address / port | 0.0.0.0 / 5050 |
| db.path / log.directory | runtime/data/studygroup.db / runtime/logs |
| max.message.bytes / worker.threads | 65536 / 32 |
| handshake.timeout.ms / session.timeout.ms | 5000 / 30000 |
| heartbeat.interval.ms / shutdown.timeout.ms | 10000 / 5000 |
| login.limit.per.minute / register.limit.per.minute | 20 / 5 |
| groups.max.per.user / groups.max.members | 20 / 50 |

Client: server.host=127.0.0.1, server.port=5050, connect.timeout.ms=5000, request.timeout.ms=10000, theme=light (hoặc dark). Dùng Path, tương thích Windows/Linux. Logback xoay log theo ngày/10 MB, giữ 14 ngày, tổng 200 MB.

Chạy `mvn clean package` với JAVA_HOME trỏ JDK 17+. Sau đó chạy run-server.cmd trước, run-client.cmd sau. Script dùng JAR sẵn có; thiếu JAR thì build cả reactor. Khi sửa code cần đóng ứng dụng rồi build lại. Không build lại server.jar khi mở thêm client, tránh khóa file trên Windows do dependency server ở scope test. Trên Linux chạy `java -jar server/target/server.jar --headless --config server.properties` và `java -jar client/target/client.jar --config client.properties` (client cần desktop đồ họa).

## Kiểm chứng

Bộ test common/server hiện có được giữ nguyên. ClientFlowTest dùng ChatServer thật, SQLite tạm và Swing controller thật: form, auth, hai tài khoản, nhóm, chat/DM, typing, edit/delete, token, relay cắt mạng/khôi phục, gửi lại sau rate limit và lịch sử 510 tin với giới hạn 500. ClientSafetyTest kiểm tra token file, payload server bất thường và guard EDT. Dependency server ở scope test là để thực hiện các bài kiểm tra này, không thêm thư viện runtime mới.

Mặc định test không mở JFrame nhưng vẫn dùng đúng panel/listener/controller trên EDT. Có thể chạy bài cửa sổ thật bằng PowerShell:

```powershell
mvn -pl client -am test '-Dtest=ClientFlowTest#twoUiControllersChatResumeAndRecoverMissedMessages' '-Dsurefire.failIfNoSpecifiedTests=false' '-Dstudygroup.test.windows=true'
```

Ảnh render kiểm tra nằm trong client/target/ui-preview. Các kiểm tra giao diện tự động không thay thế thử Tab/Enter, Caps Lock vật lý, chuột và tỷ lệ DPI trên màn hình của người dùng. Xem PHASE3_4_VERIFICATION.md để biết kết quả chạy cuối cùng và checklist thủ công.

## Dashboard và AppShell (đợt UI tháng 10/2026)

```mermaid
flowchart LR
  MainFrame --> AppShell
  AppShell --> WorkspaceTabs
  WorkspaceTabs --> Chat[Chat hiện có]
  WorkspaceTabs --> Placeholder[Tab giữ chỗ / ServiceLoader]
  MainController --> CollaborationService
  ServerFrame --> ServerController
  ServerController -->|worker nền mỗi 1 giây| AdminService
  AdminService -->|5 giây| JdbcAdminRepository
  JdbcAdminRepository --> SQLite
  AdminService --> SessionManager
  SessionManager --> RealtimeHub
  ChatServer --> ServerMetrics
  DashboardAppender --> LogRing
  LogRing --> ServerController
```

`common/ui` chứa token, SVG và component dùng chung. Không đổi DTO, khung TCP hay version. FlatLaf Extras 3.6.1 dùng để render SVG; FlatLaf 3.6.1 được khai báo tại common để cả server/client dùng cùng phiên bản. Các class giao thức không khởi tạo UI. AuthFrame, AuthPanel và bảng màu AuthFrame được giữ nguyên.

`WorkspaceTab` có id/title/icon/createView/onGroupChanged/close. Registry dựng các tab mặc định và đọc provider ServiceLoader để thêm hoặc thay placeholder; AppShell không phụ thuộc lớp tính năng tương lai. Controller giữ nguyên xử lý gửi/nhận, outbox, lịch sử và quyền; chỉ thêm ánh xạ thao tác UI, trạng thái RTT và theme.

`ServerMetrics` đếm tin sau khi JDBC commit, khởi tạo số tin hôm nay từ DB một lần lúc start, reset theo ngày của timezone server, giữ 60 mẫu kết nối. ServerController dùng một scheduled executor, đọc snapshot rồi invokeLater; view không truy cập DB/socket. Nhật ký dashboard chỉ lấy mẫu log vận hành được cho phép và giữ tối đa 2.000 dòng. Bộ lọc/tạm dừng cuộn/sao chép/xóa chỉ tác động vùng hiển thị, không xóa audit file.

AdminService là ranh giới quản trị cục bộ: khóa + xóa token trong transaction; đồng bộ với khóa đăng nhập cùng username để tránh login tạo lại token khi đang khóa; ngắt phiên qua SessionManager nên presence/cleanup vẫn đi qua RealtimeHub. Không sửa quy tắc tài khoản/chat, schema hoặc protocol. Backup dùng VACUUM INTO, không sao chép thô file .db đang WAL.

ServerApplication hỗ trợ --gui/--headless, tự phát hiện headless nếu không truyền. Script Windows và systemd mặc định console. Test tiến trình headless dùng cấu hình/DB tạm. DashboardFlowTest mở server và 2 cửa sổ client thật, gọi nút Swing và xác nhận modal trên EDT; không phải mô phỏng bàn phím/chuột của hệ điều hành.

DashboardFlowTest kiểm tra `assumeFalse(GraphicsEnvironment.isHeadless())` trước khi tạo server/cửa sổ. Cùng với assumption đã có của LauncherSmokeTest, điều này cho phép build không có display bỏ qua đúng hai test GUI; các test nghiệp vụ, TCP, controller và server headless vẫn chạy. Không thay đổi kiến trúc hoặc logic sản phẩm trong đợt chốt này.

## GĐ5: tài nguyên nhóm và thông báo

```mermaid
flowchart LR
    Shell[AppShell / WorkspaceTabs] -->|ServiceLoader| Tabs[DocumentsTab / SchedulesTab / TasksTab]
    Tabs --> LC[LearningController]
    LC --> LS[LearningService client]
    Bell[NotificationsPanel] --> NC[NotificationsController]
    NC --> LS
    LS --> Account[AccountService / transport v2]
    Account --> Handler[LearningHandler]
    Handler --> Service[LearningService server]
    Service --> Repo[JdbcLearningRepository]
    Repo --> SQLite[(SQLite)]
    Service --> Files[FileTransfers / UUID.blob]
    Scanner[studygroup-deadlines] --> Service
    Service -->|hint sau commit| Subscribers[ClientSession đã đăng ký inbox]
    Subscribers --> NC
```

Client dùng WorkspaceContext để truyền service, user ID và callback mất kết nối vào provider; view chỉ giữ Swing component/model. LearningController đọc form trên EDT, thực hiện gọi mạng/tính hash/đọc ghi tệp trên worker, rồi invokeLater kết quả. Epoch loại bỏ phản hồi của nhóm cũ. Đổi nhóm, mất mạng hoặc đóng cửa sổ hủy transfer; đóng MainController đóng ba provider và controller inbox. JFileChooser/Dialog chỉ chọn dữ liệu trên EDT, nội dung tệp được xử lý ở worker. Không thêm thư viện.

Server LearningHandler giải mã DTO mới trong LearningData và gọi service. Tất cả tài nguyên yêu cầu đăng nhập, kiểm tra thành viên ngay trong transaction cùng thao tác metadata; nhóm lưu trữ chỉ đọc. Thành viên sửa lịch/việc, người tạo/người tải hoặc OWNER mới được xóa. Người được giao phải thuộc nhóm. Repository chứa toàn bộ SQL và dùng PreparedStatement; transaction BEGIN IMMEDIATE lấy quyền ghi trước khi kiểm tra để tránh nâng transaction đọc thành ghi trong SQLite WAL. Transaction được tuần tự hóa trong một repository; UNIQUE và khóa SQLite bảo vệ cả hai repository/quét đồng thời.

### ER bổ sung của migration 5

```mermaid
erDiagram
    study_groups ||--o{ documents : group_id
    study_groups ||--o{ schedules : group_id
    study_groups ||--o{ tasks : group_id
    study_groups ||--o{ notifications : group_id
    users ||--o{ documents : uploader_id
    users ||--o{ schedules : creator_id
    users ||--o{ tasks : creator_id
    users o|--o{ tasks : assignee_id
    users ||--o{ notifications : user_id
    documents {
        integer id PK
        integer group_id FK
        integer uploader_id FK
        text name
        integer size
        text sha256
        text storage_key UK
        integer created_at
    }
    schedules {
        integer id PK
        integer group_id FK
        integer creator_id FK
        text title
        integer starts_at
        integer ends_at
        text location
        text notes
        integer created_at
    }
    tasks {
        integer id PK
        integer group_id FK
        integer creator_id FK
        text title
        text description
        integer assignee_id FK "nullable"
        integer due_at
        text status
        integer created_at
        integer revision
    }
    notifications {
        integer id PK
        integer group_id FK
        integer user_id FK
        text kind
        text title
        integer entity_id
        text dedup_key
        integer created_at
        integer read_at "nullable"
    }
```

Bốn FK group_id đều cascade khi xóa nhóm. assignee_id là nullable và SET NULL khi xóa user. UNIQUE(user_id,dedup_key) ngăn thông báo trùng; entity_id là ID đa loại, **không** giả lập FK tới cả ba bảng. Xóa mục giữ thông báo lịch sử, xóa nhóm xóa thông báo. Index phục vụ group/id, lịch theo starts_at, deadline/status và inbox user/id/read_at. Không thay đổi bảng/schema 1–4.

### Luồng truyền tệp

1. Worker client tính SHA-256 rồi BEGIN. Server kiểm tra thành viên, kích thước, allowlist đuôi, tên an toàn; sinh UUID và giới hạn khối.
2. CHUNK tuần tự, kiểm tra phiên sở hữu, offset và tổng byte; không giữ toàn bộ tệp trong RAM. Tệp tạm UUID.part nằm dưới thư mục cấu hình.
3. COMMIT đủ byte/hash: đổi tên thành UUID.blob, lưu metadata và notification trong một DB transaction; nếu DB thất bại thì dọn blob vừa tạo.
4. DOWNLOAD kiểm tra quyền từng khối. Client ghi tệp tạm ở thư mục đích, kiểm hash đầy đủ trước khi đổi tên; không ghi đè tệp đích đã tồn tại.
5. Hủy/ngắt phiên/đóng server dọn upload đang mở; part cũ quá 5 phút và blob do server sinh không còn metadata quá 10 phút được dọn bởi worker bảo trì. Không quét xóa tệp tùy ý hoặc tệp còn metadata. Khoảng đệm tránh đụng commit đang diễn ra.

File system và SQLite không có transaction chung: crash giữa đổi tên và DB commit có thể để lại blob mồ côi, được bảo trì dọn sau. Xóa nhóm cascade metadata; blob cũ được dọn tương tự. Không hỗ trợ resume upload. Quyền OS của thư mục dữ liệu phải dành riêng cho server. Allowlist đuôi không phải bộ quét nội dung độc hại.

### Thông báo và deadline

Notification được ghi cùng transaction tạo tài liệu/lịch/giao việc; gửi hint sau commit. Client đăng ký bằng NOTIFICATION_LIST (cũng đăng ký lại sau resume/reconnect). Server chỉ gửi type push mới tới kết nối đã opt-in, giữ client v2 cũ dùng auth/chat bình thường. Hint chỉ có changed=true; client tải inbox lại qua kiểm tra quyền. Controller gộp hint liên tiếp, có polling 30 giây dự phòng, phân trang và đánh dấu đọc riêng user. Số badge là tổng chưa đọc, không chỉ số dòng trang đầu.

Scanner riêng chạy định kỳ deadline.scan.ms (mặc định 60.000), chọn tối đa 200 task đủ điều kiện chưa nhắc mỗi lượt. Không nhắc task DONE, quá hạn, nhóm lưu trữ hoặc người đã rời nhóm. Khóa bền vững gồm task ID/deadline/assignee/mốc 24h hoặc 1h; UNIQUE chống trùng khi restart hay hai scanner. Khi mở server trong khoảng <=1h chỉ sinh mốc 1h. Đổi hạn/người được giao tạo khóa nhắc mới.

ChatServer đóng socket/worker trước khi đóng LearningService để không tạo upload sau cleanup. Service dừng scanner, dọn transfer và subscription. AdminService đọc thêm tổng tài liệu/công việc trong lượt tổng hợp 5 giây; ServerPanel hiển thị ở footer, không đổi DTO dashboard cũ hay log nội dung.

### Cấu hình, kiểm chứng và giới hạn

| Khóa mới | Mặc định |
|---|---|
| documents.directory | runtime/data/documents (đường dẫn tương đối theo file config) |
| documents.max.bytes | 10485760; cho phép cấu hình 1 byte–1 GiB |
| documents.extensions | pdf,txt,doc,docx,ppt,pptx,xls,xlsx,png,jpg,jpeg,zip |
| deadline.scan.ms | 60000; hợp lệ 100–3600000 ms |

ServerConfig giữ các constructor cũ; cấu hình bổ sung không ghi đè server.properties người dùng. Tệp ngoài DB cần sao lưu cùng DB; nút backup hiện có vẫn chỉ tạo bản sao SQLite. Triển khai TLS/backup tự động vẫn thuộc GĐ8.

## GĐ6: kho đề và Duel

```mermaid
sequenceDiagram
    participant V as DuelPanel
    participant C as DuelTab
    participant T as CollaborationService / TCP v2
    participant H as DuelHandler
    participant S as DuelService
    participant R as JdbcDuelRepository
    participant DB as SQLite schema 6
    V->>C: thao tác kho/đấu
    C->>C: chạy trên executor riêng
    C->>T: QUIZ_* / DUEL_*
    T->>H: DTO đã decode
    H->>S: yêu cầu đã xác thực
    alt Nộp bài cá nhân
        S->>R: đọc đề PUBLIC_BANK và kiểm tra mã từng câu
        R->>DB: đọc tập đáp án đúng
        S->>S: đếm số câu chọn đúng toàn bộ đáp án
    else Đấu nhóm
        S->>R: kiểm tra thành viên và đề GROUP_BANK của nhóm khi mở phòng
        R->>DB: PreparedStatement
        S->>S: tính điểm theo đáp án DB và thời gian server
    end
    S-->>H: DTO không chứa đáp án đúng
    H-->>T: response v2
    opt Có thay đổi trong nhóm
        S-->>T: DUEL_EVENT tới phiên trực tuyến trong nhóm
    end
    T-->>C: cập nhật view trên EDT
```

`DuelTab` được tạo từ ServiceLoader, giữ controller và worker; `DuelPanel`/`QuizBuilderDialog` chỉ thao tác Swing. `QuizFileParser` chỉ đọc UTF-8, giới hạn 2 MB, báo lỗi theo dòng/câu; file import và TCP đều không chạy trên EDT. Server kiểm tra đủ 11–100 câu, A–D và đáp án hợp lệ, membership/role, nhịp thao tác và thời gian phòng. Client gửi tập lựa chọn, không gửi điểm/kết quả đúng. `quiz_options.is_correct` chỉ được đọc trong server; detail không serialize đáp án. Leaderboard tổng hợp các phòng FINISHED. Room dùng thời gian bắt đầu server-authoritative, UI poll state để vẽ timer; event chỉ kích hoạt làm mới.

### Luyện tập cá nhân và phòng nhóm

- Với đề `PUBLIC_BANK`, `DuelTab` lấy câu hỏi qua `QUIZ_OPEN` trên worker. `PracticeSession` giữ lựa chọn trong bộ nhớ trên EDT, `PracticePanel` hiển thị câu hỏi, tiến độ và kết quả. Chuyển nhóm hoặc kết nối lại vẫn giữ bài đang làm. Khi thoát bài hoặc đóng ứng dụng, bản nháp không được lưu.
- Khi nộp bài, `DuelHandler` kiểm tra đăng nhập, `DuelService.gradeWithAnswers` đọc đề và chấm trong một giao dịch chỉ đọc. Không tạo phòng, không phát sự kiện nhóm, không ghi điểm vào lịch sử Duel.
- Chỉ đề `GROUP_BANK` của đúng nhóm được tạo phòng, tham gia và bắt đầu trận. Lịch sử và bảng xếp hạng cũ giữ nguyên. Không thay đổi schema hay khung TCP.

Giới hạn hiện tại: chỉ có đấu trong nhóm; chưa có solo attempt, ghép đối thủ, lịch sử trận chi tiết trên client hoặc thông báo Duel cho người offline. Xem schema và file mẫu trong [DUEL.md](DUEL.md).

Tab Duel dùng nút chọn đơn cho câu có một đáp án và ô đánh dấu cho câu nhiều đáp án. Server suy ra loại câu từ khóa đáp án lưu trong SQLite. Khi nộp bài cá nhân, client giữ kết quả từng câu cho tới khi rời lượt làm bài. Trong trận nhóm, server chỉ trả khóa đáp án khi phòng kết thúc và người yêu cầu là thành viên nhóm đã tham gia phòng đó.
