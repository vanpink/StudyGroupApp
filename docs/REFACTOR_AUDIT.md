# Rà soát tổ chức mã theo tính năng — Bước A

Ngày: 20/10/2026. Mốc mã được đọc: `8e63b2a`.

**Kết luận:** chưa cần chuyển toàn bộ dự án sang cây gói mới. Các tầng mạng, nghiệp vụ, JDBC và UI đã phân biệt được; registry/ServiceLoader đã cho phép thêm tab. Vấn đề đáng xử lý là mã client legacy không còn điểm gọi, một số phụ thuộc giữa các tính năng, và các lớp gom nhiều nghiệp vụ. Tách ngay tất cả các lớp đó sẽ đụng khóa đồng bộ, giao dịch, vòng đời kết nối và giao diện đang chờ nghiệm thu. Đề xuất một đợt nhỏ trước; danh sách mở rộng bên dưới là lựa chọn cần duyệt riêng.

## 1. Phạm vi, phương pháp và mốc kiểm chứng

- Đã đọc `AGENTS.md`, đặc biệt mục 3–4; `docs/ARCHITECTURE.md`; cấu trúc nguồn, tài nguyên, test của cả ba module; điểm vào và đăng ký provider.
- Chỉ rà soát và tạo báo cáo này. Không sửa mã/test/cấu hình, không di chuyển tệp, không tạo nhánh/tag, không chạy ứng dụng hay Maven. Việc chạy lại baseline thuộc Bước B.
- Đếm dòng vật lý bằng `read_text(...).splitlines()`, gồm dòng trống và chú thích. Nhiều lớp viết nhiều câu lệnh trên một dòng, vì vậy LOC chỉ là chỉ báo kích thước, không phải thước đo độ phức tạp hay độ bao phủ.
- Tìm tham chiếu bằng `rg`, kiểm tra import, lời gọi cùng package, tên lớp trong resource/XML/script và đối chiếu entry point. Không kết luận mã chết chỉ từ “không có import”.
- Tìm khối lặp bằng cửa sổ 5 dòng mã không tầm thường đã bỏ khoảng trắng đầu/cuối, bỏ import/package/chú thích/dòng ngắn; kiểm tra thêm những helper tương tự bằng đọc mã. Đây không phải phân tích AST hay chứng minh không còn mọi dạng sao chép.
- Repo đã có thay đổi riêng trong `AGENTS.md`: số test GĐ5 từ 81 thành 88. Người dùng đã yêu cầu **“Giữ nguyên, chỉ commit báo cáo”**. Vì vậy trạng thái cuối được phép còn đúng thay đổi có sẵn này; không thể đồng thời tuyên bố working tree hoàn toàn sạch.

| Module | Tệp Java production, gồm package-info | Dòng vật lý | Tệp Java trong test | Phương thức `@Test` |
|---|---:|---:|---:|---:|
| common | 28 | 769 | 1 | 8 |
| server | 45 | 3.253 | 12 | 57 |
| client | 39 | 3.211 | 12 | 23 |
| Tổng | **112** | **7.233** | **25** | **88** |

25 tệp test gồm 20 lớp có `@Test` và 5 helper/preview không có `@Test`. Con số đếm tĩnh 88 khớp mốc được cung cấp và [UI_POLISH_VERIFICATION.md](UI_POLISH_VERIFICATION.md), không thay thế một lượt chạy mới:

| Chế độ | Kết quả đã ghi nhận ngày 19/10/2026, JDK 17.0.15 | Kết quả chạy mới trong Bước A |
|---|---|---|
| Có display | 88 đạt, 0 hỏng, 0 bỏ qua; kết thúc 21:27:05 | Không chạy |
| Headless | 86 đạt, 0 hỏng, 2 bỏ qua; kết thúc 21:24:03 | Không chạy |

Hai test GUI bỏ qua có chủ đích là `DashboardFlowTest` và `LauncherSmokeTest`. Không đánh dấu thêm nghiệm thu thủ công, không tick đợt UI polish trong `AGENTS.md`.

### Các lệnh kiểm chứng có thể chạy lại

Chạy từ thư mục gốc repo. Kết quả “0 tham chiếu” dưới đây không tính dòng khai báo/constructor của chính lớp, chú thích và tài liệu lịch sử.

```powershell
git status --short
git diff -- AGENTS.md
rg --files client/src server/src common/src
rg -n '^package |^import vn\.edu\.studygroup' client/src/main server/src/main common/src/main
rg -n 'ClientFrame|AccountFrame|LegacyTextClient' client/src server/src common/src
rg -n '\bStyle\b' server/src
rg -n 'Style\.|BrandPanel|FormField|LineIcon' client/src
rg -n 'JdbcStudyRepository|StudyRepository' server/src
rg -n 'Class.forName|loadClass|ServiceLoader' client/src/main server/src/main common/src/main
rg -n 'mainClass|ClientFrame|AccountFrame|LegacyTextClient|server\.ui\.Style' -g '*.xml' -g '*.cmd' -g '*.service' .
rg -n 'DocumentsTab|SchedulesTab|TasksTab' client/src/main/resources
rg -n '^import vn\.edu\.studygroup\.(client|server)' common/src
```

Lệnh cuối không có kết quả: không tìm thấy import ngược từ common sang client/server.

## 2. Cây gói hiện tại và chủ sở hữu tính năng

Quy ước: mỗi tên dưới đây là tệp `.java`, số trong ngoặc là LOC. Tất cả gói vẫn bắt đầu bằng `vn.edu.studygroup.`. Nhãn “hạ tầng” bao gồm cấu hình, phiên, mạng, điều phối và giao diện dùng chung.

### Server — `server/src/main/java/vn/edu/studygroup/server/`

```text
server/
├─ package-info (4)                                      [mô tả module]
├─ bootstrap/
│  └─ ServerApplication (32)                             [điểm vào GUI/headless]
├─ config/
│  ├─ ServerConfig (106)                                 [hạ tầng]
│  └─ LearningConfig (21)                                [tệp + quét deadline]
├─ dispatcher/
│  └─ MessageDispatcher (67)                             [đăng ký + cổng xác thực]
├─ handler/
│  ├─ MessageHandler (11), HelloHandler (15), PingHandler (13) [hạ tầng]
│  ├─ AuthHandler (51)                                   [tài khoản]
│  ├─ CollaborationHandler (74)                          [nhóm/chat/DM/presence]
│  └─ LearningHandler (67)                               [tệp/lịch/việc/thông báo]
├─ network/
│  ├─ ChatServer (182)                                   [kết nối + lắp ghép dịch vụ]
│  └─ ClientHandler (92)                                 [vòng đọc TCP + vòng đời phiên]
├─ repository/
│  ├─ Database (123)                                     [SQLite + migration 1–4 + gọi 5]
│  ├─ AccountRepository (19)                             [tài khoản]
│  ├─ CollaborationRepository (37)                       [nhóm/chat/DM/presence]
│  ├─ StudyRepository (27)                               [học phần/chat/đánh giá legacy]
│  └─ impl/
│     ├─ JdbcAccountRepository (66)                      [tài khoản]
│     ├─ JdbcCollaborationRepository (218)               [nhóm/chat/DM]
│     ├─ JdbcLearningRepository (164)                    [tệp/lịch/việc/thông báo]
│     ├─ JdbcAdminRepository (45)                        [quản trị, thống kê, backup]
│     ├─ JdbcStudyRepository (195)                       [legacy còn khởi tạo/test]
│     └─ LearningMigration (23)                          [migration 5]
├─ service/
│  ├─ AuthService (90), PasswordHasher (39)               [tài khoản]
│  ├─ CollaborationService (288)                         [nhóm/chat/DM/presence]
│  ├─ LearningService (201)                              [tệp/lịch/việc/thông báo]
│  ├─ FileTransfers (136)                                [tệp, trạng thái upload/blob]
│  ├─ AdminService (64), ServerMetrics (22)               [quản trị/dashboard]
│  ├─ HandshakeService (31), HeartbeatService (14)         [hạ tầng]
│  └─ IpRateLimiter (27), RequestException (19),
│     SessionTokens (20)                                 [hạ tầng dùng chung]
├─ session/
│  ├─ ClientSession (114), SessionManager (39)            [phiên/kết nối]
│  └─ RealtimeHub (133)                                  [phiên + fan-out + presence/typing]
└─ ui/
   ├─ Style (152)                                       [helper cũ, không còn người gọi]
   ├─ controller/ServerController (46)                   [quản trị/dashboard]
   ├─ log/DashboardAppender (16), LogRing (14)            [log dashboard]
   └─ view/LogPanel (39), ServerFrame (11), ServerPanel (86) [dashboard]
```

### Client — `client/src/main/java/vn/edu/studygroup/client/`

```text
client/
├─ package-info (4)                                      [mô tả module]
├─ bootstrap/ClientApplication (30)                      [điểm vào]
├─ config/ClientConfig (29)                              [hạ tầng]
├─ network/
│  ├─ ChatClient (8), ProtocolClient (134)                [transport v2]
│  └─ LegacyTextClient (46)                              [giao thức dòng, chỉ ClientFrame gọi]
├─ service/
│  ├─ AccountService (78)                                [tài khoản + sở hữu kết nối]
│  ├─ AuthFailure (16)                                   [lỗi server dùng chung dù tên Auth]
│  ├─ CollaborationService (76)                          [nhóm/chat/DM/presence]
│  └─ LearningService (107)                              [tệp/lịch/việc/thông báo]
├─ session/CurrentSession (11), SessionStore (41)         [phiên + token ghi nhớ]
└─ ui/
   ├─ Style (193)                                       [Auth còn dùng + helper legacy]
   ├─ component/BrandPanel (54), FormField (68)           [Auth còn dùng]
   ├─ theme/LineIcon (33), ThemeManager (50)              [Auth/theme còn dùng]
   ├─ controller/
   │  ├─ AuthController (219)                            [Auth + vòng đời ứng dụng/reconnect]
   │  ├─ MainController (385)                            [nhóm/chat/DM/presence + gắn tab/inbox]
   │  ├─ LearningController (144)                        [tệp/lịch/việc]
   │  └─ NotificationsController (56)                    [inbox]
   ├─ view/
   │  ├─ AuthFrame (16), AuthPanel (154)                  [Auth]
   │  ├─ MainFrame (16), AppShell (141)                   [khung chính + điều hướng]
   │  ├─ MainPanel (159)                                 [model/renderer nhóm/chat/DM/presence]
   │  ├─ GroupDialogs (48)                               [nhóm + sửa tin nhắn + chọn thành viên]
   │  ├─ LearningPanel (91), LearningForms (52)           [tệp/lịch/việc]
   │  ├─ NotificationsPanel (25)                         [inbox]
   │  └─ ClientFrame (590), AccountFrame (41)             [màn cũ không có điểm gọi]
   └─ workspace/
      ├─ WorkspaceTab (16), WorkspaceTabs (31),
      │  WorkspaceContext (9)                           [SPI/registry/binding dùng chung]
      ├─ LearningTab (19)                                [base adapter cho ba tab]
      ├─ DocumentsTab (7)                                [tệp]
      ├─ SchedulesTab (7)                                [lịch]
      └─ TasksTab (7)                                    [việc]
```

### Common — `common/src/main/java/vn/edu/studygroup/common/`

```text
common/
├─ package-info (4)                                      [mô tả module]
├─ dto/
│  ├─ AccountValidation (37), AuthJson (36), AuthResult (6),
│  │  LoginRequest (9), RegisterRequest (10),
│  │  ResumeSessionRequest (6), UserDto (4)               [tài khoản]
│  ├─ GroupDto (5), MemberDto (4)                         [nhóm/presence]
│  ├─ ChatMessageDto (7)                                 [chat nhóm + DM]
│  ├─ StudyRequests (21), StudyResponses (21)             [nhóm/chat/DM/presence]
│  ├─ StudyJson (21)                                     [JSON dùng chung GĐ4–5]
│  └─ LearningData (42)                                  [DTO tệp/lịch/việc/thông báo]
├─ error/ErrorCode (12), ProtocolException (20)           [hạ tầng/giao thức]
├─ protocol/
│  ├─ Course (46), Protocol (46)                         [kiểu/giao thức legacy]
│  ├─ codec/MessageCodec (104)                           [frame length-prefixed]
│  └─ message/Message (36), MessageType (15)              [envelope/type v2]
└─ ui/
   ├─ component/Ui (124), Dialogs (35), MetricCard (15)    [UI client + dashboard dùng chung]
   └─ theme/AppTheme (56), Icons (14), ThemePreference (13) [token/icon/theme dùng chung]
```

Không có package riêng cho ghi chú, Duel hay Peer-Tutor. Ghi chú/Duel hiện là entry giữ chỗ trong `WorkspaceTabs`, không phải service nghiệp vụ.

### Tài nguyên và đường chạy cần giữ khi di chuyển

- `client/pom.xml:46` chọn `client.bootstrap.ClientApplication`; `server/pom.xml:55` chọn `server.bootstrap.ServerApplication`.
- `run-client.cmd:7`, `run-server.cmd:7` chạy JAR tương ứng; `run-app.cmd` chuẩn bị JAR. `deploy/studygroup.service:10` chạy server JAR với `--headless`.
- Luồng client thật: `ClientApplication → AuthController → MainController → MainFrame/MainPanel/AppShell`. `AuthController.openMain()` tạo `MainController`, không tạo `AccountFrame` hay `ClientFrame`.
- Luồng server thật: `ServerApplication → AdminService → ChatServer`; GUI thêm `ServerController/ServerFrame`.
- Provider trong `client/src/main/resources/META-INF/services/vn.edu.studygroup.client.ui.workspace.WorkspaceTab`: đúng ba FQCN `DocumentsTab`, `SchedulesTab`, `TasksTab` trong `client.ui.workspace`. Chat và placeholder được registry dựng trực tiếp.
- `server/src/main/resources/logback.xml` nạp `vn.edu.studygroup.server.ui.log.DashboardAppender` bằng tên lớp. Lớp này **không phải mã chết** dù không cần `new` trong Java.
- Cấu hình mặc định nằm trong resource các module; theme sáng/tối và SVG ở resource common. Không cần chuyển các resource này chỉ để đổi ownership của lớp nghiệp vụ.
- `UiPreview`, `LearningPreview`, `PolishPreview`, `TcpRelay`, `Phase4Support` là helper test/kiểm chứng, không phải mã thừa.

## 3. Những ranh giới đang bị trộn

### 3.1. Lớp chạm nhiều tính năng

| Lớp | LOC | Bằng chứng về trách nhiệm | Nhận định |
|---|---:|---|---|
| client `MainController` | 385 | `createGroup/joinGroup`, `selectGroup/selectDirect`, `loadHistory`, `send/retry/editMessage/deleteMessage`, `event`, `snapshot/typed`, `settings/memberAction`; constructor gắn `WorkspaceContext` và inbox | Điểm tập trung lớn nhất của client đang chạy. Nếu tách, phải giữ outbox, epoch, cursor, timer và luồng reconnect chung |
| client `AuthController` | 219 | Auth, token store, worker, reconnect, `openMain`, `event`, logout/shutdown; `event` biết riêng `NOTIFICATION_EVENT` | Tên lớp hẹp hơn trách nhiệm. Tách vòng đời ứng dụng là việc rủi ro cao; không cần làm để viết tab mới |
| client `MainPanel` | 159 | Bốn model/list nhóm, hội thoại, thành viên, tin nhắn; bốn renderer; presence/unread; tạo `AppShell` | UI nhiều tính năng nhưng không gọi mạng/SQL. Có thể tách renderer sau, không viết lại cả panel |
| client `AppShell` | 141 | Dựng rail/registry, danh sách nhóm/DM, member pane, composer, badge chat+inbox, tìm thành viên | Chức năng shell hợp lý; phần chat nhúng gây khó tách. Việc shell gắn các tab không tự nó là vi phạm |
| client `GroupDialogs` | 48 | `editMessage` ở dòng 12; `pickMember` dòng 16; `Form/Join/settings` cho nhóm | Không thuần nhóm. Chuyển nguyên lớp vào `features.groups` vẫn để chat phụ thuộc nhóm |
| client `LearningController` | 144 | `switch(view.kind)` trong reload/query/form/delete cho FILES/CALENDAR/TASKS; upload/download cùng worker/cancel | Chia sẻ vòng đời tốt nhưng sửa một tính năng chạm controller của cả ba |
| client `LearningPanel` / `LearningForms` | 91 / 52 | Nhánh kind cho cột/filter/row; hai form Schedule/Task; inbox dùng `LearningPanel.format` | Thật sự trộn ba feature; formatter dùng xuyên feature không nên thuộc một panel |
| client `LearningService` | 107 | Truyền file + `validate` tất cả DTO GĐ5 + RPC dùng chung | Không nên tạo ba bản sao RPC/validation để tách tên gói |
| server `CollaborationService` | 288 | Nhóm dòng 35–112; chat/DM 113–171; presence/typing 172–179; kiểm tra quyền 181–225 | **18 public synchronized methods** dùng cùng monitor. Tách thành các object độc lập có thể đổi thứ tự xử lý, quyền và broadcast |
| server `JdbcCollaborationRepository` / `CollaborationHandler` | 218 / 74 | Cùng phục vụ nhóm, chat nhóm, DM, membership/presence | Nên tách cùng hợp đồng service nếu thật sự cần, không chuyển từng tệp ngẫu nhiên |
| server `LearningService` | 201 | Upload/metadata, lịch, giao việc, thông báo, scanner và cleanup | Ghi thông báo cùng transaction với metadata/task; push sau commit. Tách notification phải giữ tính nguyên tử |
| server `JdbcLearningRepository` | 164 | `Tx` chứa quyền thành viên + documents/schedules/tasks/notifications; `transaction` dòng 18 dùng `BEGIN IMMEDIATE` | Là đơn vị giao dịch chung, không chỉ một “repository quá lớn” có thể cắt tùy ý |
| server `RealtimeHub` | 133 | Bind/revoke phiên, online/offline đa thiết bị, audience, typing TTL, fan-out | Vừa phiên vừa presence; dùng callback `Audience` thay vì import repository nhóm — ranh giới này đang hữu ích |
| server `ChatServer` | 182 | Khởi tạo repo/service/dispatcher, accept/pool/heartbeat, disconnect và shutdown | Composition root hợp lệ. Không coi mọi import tính năng ở đây là phụ thuộc sai |
| server `ClientHandler` | 92 | Đọc frame, dispatcher, session/close; xử lý revoke khi LOGOUT | Chưa phải lớp ôm nghiệp vụ: không chứa CRUD nhóm/tệp/SQL. Giữ nguyên |
| server `MessageDispatcher` | 67 | Đăng ký handler, HELLO/public types, xác thực và rate limit | Đúng điểm đăng ký chung được AGENTS cho phép. Không cần framework router mới |
| common `Ui` | 124 | Component factory, style/state, empty view, avatar/badge, shortcut/listener | Không import service/repository hay chứa nghiệp vụ. Chưa có bằng chứng cần chia nhỏ chỉ vì nhiều helper |
| client `ClientFrame` | 590 | UI học phần, chat dòng cũ, đánh giá và gọi `LegacyTextClient` | Lớn nhất nhưng không nằm trên đường chạy thật; đề nghị xóa thay vì refactor |

### 3.2. Import và lời gọi nối chéo

Phân biệt phụ thuộc vào DTO chung, composition root và phụ thuộc trực tiếp sang implementation tính năng khác. Các ví dụ dưới đây gồm cả lời gọi cùng package nên không hiện thành import.

| Nguồn → đích | Bằng chứng | Vấn đề / hướng xử lý |
|---|---|---|
| client nhóm/chat → tài nguyên | `service/CollaborationService.java:15`, `resources()` tạo `new LearningService(accounts)`; `MainController.java:49` gọi nó | Chat facade đang làm factory của tệp/lịch/việc/inbox. Sau này cấp service từ composition/binding chung, không để feature mới gọi qua chat |
| client main/chat → Auth controller | `MainController.java:60,82` gọi `AuthController.changes` | Helper Swing không thuộc Auth. Đã có `common.ui.component.Ui.changes` tương đương; có thể bỏ phụ thuộc này trong lượt riêng |
| client Auth → thông báo | `AuthController.event` nhận `NOTIFICATION_EVENT`, gọi `LearningService.validate`, rồi `main.resourceEvent` | Đăng ký event đang nằm trong controller tài khoản. Không nhân rộng mẫu này cho feature mới; cần binding/định tuyến event chung khi thực sự cần |
| client SPI chung → service tính năng | `WorkspaceContext.java` import `CollaborationService` và `LearningService`, record chứa cả hai | Context chưa độc lập tính năng. Đổi kiểu context ảnh hưởng provider/test; không tự thêm DI container chỉ để xử lý |
| client tệp/lịch/việc → nhóm | `LearningController.reload` gọi `context.collaboration().call(GROUP_DETAIL, ...)` | Cần membership/owner để hiển thị; là dependency thật. Hướng dài hạn: API đọc group context dùng chung, không sao chép tra cứu |
| client inbox → panel tài nguyên | `NotificationsPanel.java:21`: `LearningPanel.format(...)` | Dependency trình bày không cần thiết; có thể đưa nguyên formatter sang helper UI chung |
| client inbox → shell cụ thể | `NotificationsController` giữ `AppShell`, gọi notificationAction/count | Hợp lệ để gắn UI hiện tại nhưng giảm khả năng dùng độc lập; chưa cần thay interface nếu chỉ chuyển gói |
| client transport → lỗi tên Auth | `ProtocolClient.java:5,86,90,102` import/dùng `AuthFailure` cho ERROR chung | Tên/ownership chưa đúng: lỗi nhóm/tệp cũng dùng lớp này. Không kết luận transport đang thực hiện nghiệp vụ đăng nhập |
| server service → JDBC implementation | `LearningService.java:8,9` import `JdbcLearningRepository` và `Tx` | Không có repository interface riêng như Auth/Collaboration. Đổi phải giữ cùng transaction, không tạo một connection cho mỗi feature |
| server repository → service | `JdbcLearningRepository.java:5,13,18` dùng `service.RequestException` trong callback transaction | Phụ thuộc ngược tầng do exception dùng chung đang đặt ở service. Có thể chuyển exception vào hạ tầng ở lượt khác; không đổi mã lỗi |
| server dashboard view → JDBC result type | `ServerPanel.java:7,58,77`, `AdminService.Snapshot` dùng các record của `JdbcAdminRepository` | Rò kiểu persistence lên view; **không thấy SQL trong view**. Tách read model có ích về lâu dài nhưng đụng kiểu API đang test |
| server quản trị → tài khoản qua lifecycle | `AdminService.lock` → `ChatServer.adminAccountAction`/disconnect | Đây là phối hợp cần thiết để khóa login, thu hồi token và ngắt phiên. Không loại bỏ dependency này khi chuyển package |

### 3.3. Phần trùng và phần không nên “gom” máy móc

- Khối font/default UI trùng tại `client/ui/Style.java:60–64` và `server/ui/Style.java:19–23` xuất hiện trong phép quét 5 dòng. Cả hai thuộc helper cũ; ưu tiên xóa phần không dùng, không tạo thêm framework theme.
- `AuthController.changes` và `Ui.changes` đều tạo `DocumentListener` gọi Runnable ở ba callback. Có trùng chức năng; không đủ bằng chứng để kết luận lịch sử sao chép từ lớp nào.
- `CollaborationService.call` và `LearningService.call` ở client đều lấy connection từ AccountService, gửi `StudyJson.write`, đọc reply và validate. Cấu trúc lặp, nhưng validation/thông báo lỗi khác; không thay chúng bằng một validator chung làm mất kiểm tra.
- `CollaborationService.member` và `LearningService.member` cùng kiểm tra thành viên nhưng một bên dùng repository/monitor cộng tác, bên kia kiểm tra trong `Tx`. Không coi đây là hai đoạn có thể gộp mà không xét transaction.
- Ba provider `DocumentsTab/SchedulesTab/TasksTab` mỏng, dùng chung `LearningTab`: đây là tái sử dụng có chủ đích, không phải ba bản sao nghiệp vụ.
- Không tìm thêm cặp tệp production trùng khối 5 dòng theo bộ lọc trên. Điều đó không chứng minh không có sao chép ngắn, đổi tên biến hoặc logic tương tự.

## 4. Legacy: giữ, chuyển hay xóa

### 4.1. Những lớp không có đường gọi trong repo

| Lớp | Bằng chứng tham chiếu/điểm vào | Test tham chiếu trực tiếp | Đề nghị và rủi ro |
|---|---|---:|---|
| client `ui.view.ClientFrame` — 590 dòng | `rg` chỉ trả khai báo/constructor trong chính tệp; không `new`/import ở tệp khác. Không có main, provider hay manifest trỏ tới | 0 | **Xóa sau duyệt**, rủi ro thấp trong repo |
| client `ui.view.AccountFrame` — 41 dòng | Chỉ khai báo/constructor; `AuthController.openMain` đã tạo MainController thay màn tạm này | 0 | **Xóa sau duyệt**, rủi ro thấp |
| client `network.LegacyTextClient` — 46 dòng | Tệp ngoài duy nhất dùng là `ClientFrame`: import dòng 3, field 51, tạo 324, biến 469/546; chính ClientFrame không reachable từ entry point | 0 | **Xóa cùng ClientFrame**, không xóa common.Protocol/Course theo dây chuyền |
| server `ui.Style` — 152 dòng | `rg -n '\bStyle\b' server/src` chỉ thấy khai báo của chính lớp; không có FQCN đó trong cấu hình/điểm vào hoặc client test | 0 | **Xóa sau duyệt**, rủi ro thấp; dashboard đang dùng common Ui/AppTheme |

Tổng bốn tệp: **829 dòng**. Kết luận mã chết áp dụng cho đường chạy được kiểm tra trong repo, không khẳng định về công cụ ngoài repo. Không có lý do chuyển bốn lớp này sang một package `legacy` rồi tiếp tục giữ.

`JdbcStudyRepository` **không nằm trong danh sách xóa**: `ChatServer.java:63` vẫn khởi tạo nó; constructor đọc số tin legacy từ DB. `DatabaseTest.java:36,43,52,68` cũng tạo nó. `StudyRepository` được ChatServer giữ và gọi qua `getMessageCount`. Các bảng legacy và `common.protocol.Course/Protocol` phải giữ theo ràng buộc protocol/schema/test, dù UI cũ không còn chạy.

### 4.2. Client Style: không được xóa cả lớp

| Thành phần | Người dùng xác nhận bằng rg | Quyết định |
|---|---|---|
| `authLabel` dòng 10–17 | AuthPanel, FormField; thêm AccountFrame cũ | **Giữ nguyên** phần Auth |
| `authButton` dòng 19–28 | AuthPanel; thêm AccountFrame cũ | **Giữ nguyên** |
| `refresh` dòng 30–47 | AuthPanel dòng 119/136/146; thêm AccountFrame | **Giữ nguyên**, không thay bằng Ui.refresh vì hệ client property khác |
| `panel` dòng 83–87 | AuthPanel dòng 30/41/44/45/51/52/70/91/95/96; thêm hai frame cũ | **Giữ**; không phải mọi helper không có tiền tố auth đều là mã chết |
| `install` 56–73, `header` 117–124, `card` 126–130 | Không có lời gọi ngoài lớp trong `client/src` | Thừa theo đường chạy hiện tại; **chỉ đề nghị xóa khi được duyệt riêng phạm vi Style** |
| `label`, `tabs`, `surface`, `input`, `field`, `button`, `textArea`, `scroll` | Chỉ ClientFrame gọi ngoài lớp | Hết người dùng khi xóa ClientFrame; cùng diện duyệt riêng, không đổi helper Auth |
| Hằng `NAVY/BLUE/BACKGROUND/TEXT/MUTED/LINE/SOFT` | BLUE/TEXT/MUTED/LINE/SOFT được ClientFrame dùng; NAVY/BACKGROUND không có tham chiếu ngoài lớp; helper cũ có tham chiếu nội bộ | Chỉ xóa sau khi kiểm tra lại dependency nội bộ của phần helper giữ lại |
| import Style trong MainPanel dòng 3 | Không có `Style.` trong MainPanel | Import thừa; không chứng minh lớp Style không dùng |

User bảo vệ Style/ThemeManager của Auth; vì vậy đợt nhỏ được đề nghị dưới đây **giữ nguyên toàn bộ client Style**. Báo cáo chỉ nhận diện phần thừa, không coi đó là cho phép chỉnh Auth.

### 4.3. BrandPanel, FormField, LineIcon

| Lớp | Người gọi | Test/đường kiểm chứng | Đề nghị |
|---|---|---|---|
| BrandPanel, 54 dòng | `AuthPanel.java:38` tạo trực tiếp | ClientFlowTest dựng AuthPanel; LauncherSmokeTest kiểm tra entry point AuthFrame | Giữ nguyên vị trí, rủi ro cao nếu xóa vì mất panel thương hiệu |
| FormField, 68 dòng | AuthPanel tạo tất cả trường; AuthController dùng kiểu này ở xử lý lỗi dòng 164 | ClientFlowTest thao tác các field/reveal/validation; không có test riêng tên FormField | Giữ nguyên; không chuyển vì phải sửa import của AuthPanel đang được bảo vệ |
| LineIcon, 33 dòng | FormField dùng user/mail/lock/reveal; AuthPanel dùng icon trường và nút theme | Kiểm tra gián tiếp qua ClientFlowTest/preview Auth; không có test độc lập cho mọi nét icon | Giữ nguyên, không gộp vào bộ SVG trong lượt refactor này |

Tìm tên ba lớp trên trong test không có tham chiếu trực tiếp; không được vì thế kết luận chúng không được kiểm tra hay không được dùng. AuthPanel là điểm gọi thật.

## 5. Cấu trúc đích và danh sách đề xuất

### 5.1. Hướng tổ chức

Giữ ba module và gốc `vn.edu.studygroup.*`. Hạ tầng hiện có không cần đổi tên hàng loạt. Tính năng mới viết trực tiếp dưới `features.<tính_năng>`, không sao chép lớp mạng, quyền hay theme.

```text
vn.edu.studygroup.server
├─ bootstrap, config, network, dispatcher, session       [giữ]
├─ repository/Database + impl/LearningMigration          [giữ migration]
├─ handler/{MessageHandler,HelloHandler,PingHandler}     [giữ hạ tầng]
├─ service/{HandshakeService,HeartbeatService,...}       [giữ hạ tầng hiện tại]
└─ features/
   ├─ accounts/{handler,service,repository/impl}
   ├─ groups/{handler,service,repository/impl}
   ├─ chat/{handler,service,repository/impl}             [chat nhóm và DM chung lõi]
   ├─ presence/{handler,service}                        [dùng RealtimeHub, không nhân đôi phiên]
   ├─ documents/{handler,service,repository/impl}
   ├─ schedules/{handler,service,repository/impl}
   ├─ tasks/{handler,service,repository/impl}
   ├─ notifications/{handler,service,repository/impl}
   └─ admin/{service,repository/impl,ui/controller,ui/view,ui/log}

vn.edu.studygroup.client
├─ bootstrap, config, network, session                  [giữ]
├─ ui/workspace/{WorkspaceTab,WorkspaceTabs,WorkspaceContext} [giữ SPI]
├─ ui/view/{MainFrame,AppShell,...}                      [shell còn điều phối]
├─ ui/{Style,component,theme} + AuthFrame/AuthPanel      [giữ Auth]
└─ features/
   ├─ groups/{ui/controller,ui/view}
   ├─ chat/{service,ui/controller,ui/view}               [DM dùng cùng lõi chat]
   ├─ presence/{service,ui/controller}
   ├─ documents/{service,ui/controller,ui/view,ui/tab}
   ├─ schedules/{service,ui/controller,ui/view,ui/tab}
   ├─ tasks/{service,ui/controller,ui/view,ui/tab}
   └─ notifications/{service,ui/controller,ui/view}

vn.edu.studygroup.common
├─ dto, error, protocol, protocol/codec, protocol/message [giữ nguyên]
└─ ui/{component,theme,format}                          [format chỉ thêm nếu chọn bước inbox]
```

Đây là bản đồ ownership đích, **không phải yêu cầu tạo ngay mọi thư mục/lớp**. Ghi chú/Duel/Peer-Tutor sau này có package tính năng riêng theo cùng quy ước khi người dùng yêu cầu làm tính năng. Không tạo placeholder Java hay module Maven mới ở Bước A/B.

Các khối đang chia sẻ lock/transaction có thể giữ nguyên ở vị trí cũ trong thời gian chuyển tiếp. Đổi package mà vẫn giữ mọi nhánh trong LearningService không có nghĩa đã đạt tách tính năng hoàn toàn.

### 5.2. Đợt nhỏ khuyến nghị duyệt trước

Trong bảng, đường dẫn Java tương đối với `src/main/java/vn/edu/studygroup/<module>/`; tên tệp giữ nguyên trừ helper mới được nêu rõ. Chưa thực hiện mục nào.

| Thứ tự/commit dự kiến | Tệp đi → đích/hành động | Rủi ro | Test liên quan |
|---|---|---|---|
| R1 — dọn client legacy | client `ui/view/ClientFrame.java`, `ui/view/AccountFrame.java`, `network/LegacyTextClient.java` → xóa | Thấp: 0 người gọi ngoài cụm dead; không đụng protocol cũ/common | 0 test tham chiếu trực tiếp; chạy đủ 88, đặc biệt ClientFlowTest 5 + LauncherSmokeTest 1 |
| R2 — dọn helper dashboard cũ | server `ui/Style.java` → xóa | Thấp: không còn tham chiếu | 0 test trực tiếp; DashboardTest 4 + DashboardFlowTest 1 là kiểm tra hồi quy đường chạy thật |
| R3 — gom UI inbox | client `ui/controller/NotificationsController.java` → `features/notifications/ui/controller/NotificationsController.java`; `ui/view/NotificationsPanel.java` → `features/notifications/ui/view/NotificationsPanel.java` | Vừa: import/binding/preview; giữ constructor, worker, polling, reconnect và facade LearningService hiện tại | LearningClientTest 3, trong đó có luồng inbox/resume; PolishPreview không phải test JUnit |
| R3 — bỏ phụ thuộc inbox vào resource panel | Thân `LearningPanel.format(long)` → helper mới common `ui/format/DisplayTime.java`; giữ nguyên method cũ làm delegate; NotificationsPanel gọi helper mới | Thấp–vừa: phải giữ nguyên pattern `dd/MM HH:mm`, múi giờ và giá trị trả về; không sửa DTO | Cùng suite LearningClientTest 3 và ảnh resources/inbox; không đổi assertion |
| R4 — chốt | `docs/ARCHITECTURE.md`, `docs/PROGRESS.md` cập nhật đúng các mục được duyệt; toàn bộ build/test/ảnh theo Bước B | Thấp | 88/86+2 phải khớp; có display chạy cả hai test GUI |

Tệp phụ thuộc cần cập nhật cho R3, xác định qua tìm tham chiếu:

- Production: `client/ui/controller/MainController.java` (import lớp inbox), `client/ui/view/LearningPanel.java` (delegate formatter).
- Test: `client/src/test/java/vn/edu/studygroup/client/LearningClientTest.java` chỉ cập nhật import nếu cần; `PolishPreview.java` cập nhật import panel. Không đổi logic hay assertion.
- Không đổi SPI/ServiceLoader, AuthController, AuthFrame/AuthPanel, ThemeManager, protocol, schema, POM hay script trong đợt nhỏ.
- R3 chỉ gom **UI** inbox; service/ghi notification vẫn ở LearningService để giữ nguyên giao dịch. Không tuyên bố inbox đã hoàn toàn độc lập.

**Ước lượng cụ thể: 4 commit, 13 tệp logic khác nhau**: 4 tệp xóa, 2 tệp di chuyển, 1 helper mới, 2 production consumer, 2 test/preview consumer, 2 docs. Đếm rename là một tệp logic; Git có thể hiển thị delete/add trước khi nhận diện rename. Nếu chỉ duyệt R1–R2 và tài liệu: **3 commit, 6 tệp**. Không tính nhánh/tag Bước B hoặc các ảnh sinh ở target bị ignore.

Không đưa GroupDialogs vào đợt nhỏ: `editMessage` thuộc chat và `Form.value()` trả `MainPanel.GroupForm`, nên chuyển nguyên lớp sang nhóm chưa giải quyết ranh giới. Không chỉnh client Style trong đợt nhỏ vì nó cùng phục vụ Auth.

### 5.3. Danh sách mở rộng theo tính năng — chưa khuyến nghị làm toàn bộ

Mỗi hàng dưới là một phạm vi cần duyệt riêng. “Tách” nghĩa là trích phần mã hiện có sang lớp đích, không viết lại logic. Số test là tổng `@Test` của những **suite liên quan**, có chồng lặp giữa hàng, không phải số test gọi trực tiếp mọi lớp hoặc tỷ lệ coverage.

| Tính năng, thứ tự | Tệp nguồn → gói/tệp đích cụ thể | Rủi ro / điều kiện | Suite liên quan |
|---|---|---|---|
| Tài khoản server, sau R | `handler/AuthHandler` → `features/accounts/handler/AuthHandler`; `service/AuthService`, `service/PasswordHasher` → `features/accounts/service/`; `repository/AccountRepository` → `features/accounts/repository/`; `repository/impl/JdbcAccountRepository` → `features/accounts/repository/impl/` | Vừa; 5 tệp chuyển nguyên lớp, cập nhật ChatServer/dispatcher/test import. Giữ SessionTokens/IpRateLimiter/RequestException là dùng chung, không đổi khóa login/admin | AuthServiceTest 8 + ChatServerTest 7 = 15 |
| Tài khoản client | `AuthController`, `AccountService`, CurrentSession/SessionStore, AuthFailure và toàn bộ Auth view/helper → **giữ vị trí hiện tại** | Không chuyển chỉ để đồng nhất cây; muốn tách app lifecycle phải duyệt lượt khác. ProtocolClient đang dùng AuthFailure chung | ClientFlowTest 5 + ClientSafetyTest 3 + LauncherSmokeTest 1 = 9 |
| Quản trị/dashboard | `service/AdminService`, `service/ServerMetrics` → `features/admin/service/`; `repository/impl/JdbcAdminRepository` → `features/admin/repository/impl/`; `ui/controller/ServerController` → `features/admin/ui/controller/`; `ui/view/{ServerFrame,ServerPanel,LogPanel}` → `features/admin/ui/view/`; `ui/log/{DashboardAppender,LogRing}` → `features/admin/ui/log/` | Vừa; 9 tệp chuyển, phải cập nhật logback FQCN, ServerApplication, ChatServer và test/UiPreview. Chưa tách record snapshot/row vì ràng buộc kiểu và test; không thay khóa tài khoản/backup | DashboardTest 4 + DashboardFlowTest 1 = 5 |
| Nhóm client | `GroupDialogs.Form/Join/group/join/settings/showSettings` → `features/groups/ui/view/GroupDialogs`; `MainController` phần create/join/settings/memberAction/groupAction → `features/groups/ui/controller/GroupsController` | Cao; không di chuyển `editMessage` theo nhóm. Giữ `MainPanel.GroupForm` contract; façade MainController giữ API test. Chuyển nested form có thể ảnh hưởng preview import | ClientFlowTest 5 + WorkspaceTest 3 + UiPolishTest 4 = 12; thêm UiPreview/PolishPreview |
| Nhóm server | Phần GROUP_* của `CollaborationHandler` → `features/groups/handler/GroupHandler`; các method create/join/leave/list/detail/update/regenerate/kick/transfer/delete của `CollaborationService` → `features/groups/service/GroupService`; phần nhóm của `CollaborationRepository/JdbcCollaborationRepository` → `features/groups/repository/GroupRepository`, `.../impl/JdbcGroupRepository` | Cao; giữ chung khóa điều phối với chat, cùng quyền member/owner và thứ tự push. Không đổi SQL/schema. Không thể chỉ tạo monitor mới cho GroupService | GroupIntegrationTest 7 + ChatIntegrationTest 7 + ConcurrentChatIntegrationTest 2 + PresenceIntegrationTest 4 = 20 |
| Chat nhóm + DM client | `MainController` phần send/retry/history/edit/delete/read/event tin nhắn → `features/chat/ui/controller/ChatController`; renderer tin nhắn/hội thoại trong MainPanel → `features/chat/ui/view/MessageRenderer`, `ConversationRenderer`; `GroupDialogs.editMessage` → `features/chat/ui/view/MessageDialogs` | Cao; giữ API façade MainController, clientMsgId, outbox, giới hạn 500 dòng, cursor và restore scroll. Không tách hai engine chat nhóm/DM giống nhau | ClientFlowTest 5 + ClientSafetyTest 3 + UiPolishTest 4 = 12 |
| Chat nhóm + DM server | CHAT_* / CONVERSATION_* của CollaborationHandler → `features/chat/handler/ChatHandler`; send/history/edit/deleteMessage/markRead/conversations và phần phụ trợ tương ứng → `features/chat/service/ChatService`; phần message của repository cũ → `features/chat/repository/ChatRepository`, `.../impl/JdbcChatRepository` | Cao; cùng lock với thay đổi membership; giữ chống trùng clientMsgId, broadcast sau persist, quyền sửa/xóa/DM. Các method repository dùng chung không được copy | ChatIntegrationTest 7 + ConcurrentChatIntegrationTest 2 + GroupIntegrationTest 7 = 16 |
| Presence/typing | snapshot/typing của CollaborationHandler/Service → server `features/presence/handler/PresenceHandler`, `.../service/PresenceService`; phần snapshot/typed/stopTyping/expireTyping/renderTyping của MainController → client `features/presence/ui/controller/PresenceController` | Cao; RealtimeHub/ClientSession/SessionManager **giữ nguyên** làm hạ tầng; giữ audience callback và multi-device count. Chưa cần tách ngay khỏi engine cộng tác | PresenceIntegrationTest 4 + ConcurrentChatIntegrationTest 2 + ClientFlowTest 5 = 11 |
| Tài liệu client | `ui/workspace/DocumentsTab` → `features/documents/ui/tab/DocumentsTab`; nhánh FILES trong LearningController/Panel → `.../ui/controller/DocumentsController`, `.../ui/view/DocumentsPanel`; upload/download của client LearningService → `.../service/DocumentsService` | Vừa–cao; giữ cancellation, epoch, atomic file replacement/hash và worker. Các phần chung không nhân ba; cần giải quyết API/binding chung trước | LearningClientTest 3 + LearningServiceTest 9 + LearningTcpTest 2 = 14 |
| Tài liệu server | `service/FileTransfers` → `features/documents/service/FileTransfers`; DOCUMENT_* của LearningHandler → `.../handler/DocumentsHandler`; begin/chunk/commit/cancel/documents/download/deleteDocument của LearningService → `.../service/DocumentsService`; phần documents của JdbcLearningRepository.Tx → `.../repository/impl/JdbcDocumentsRepository` | Cao; repository đích phải nhận **cùng transaction**, không tự commit/open connection; giữ metadata+notification nguyên tử. LearningConfig tạm giữ dùng chung vì còn scanner | Cùng 14 test suite GĐ5 trên |
| Lịch client/server | `ui/workspace/SchedulesTab` → client `features/schedules/ui/tab/SchedulesTab`; nhánh CALENDAR + `LearningForms.ScheduleForm` → `.../ui/controller/SchedulesController`, `.../ui/view/SchedulesPanel`, `ScheduleForm`; phần SCHEDULE_* của LearningHandler/Service/Tx → server `features/schedules/handler/SchedulesHandler`, `.../service/SchedulesService`, `.../repository/impl/JdbcSchedulesRepository` | Cao khi tách server transaction; client vừa. Giữ calendar query, thời gian/timezone và notification sau commit | Cùng 14 test suite GĐ5; không đồng nghĩa cả 14 chỉ kiểm lịch |
| Việc client/server | `ui/workspace/TasksTab` → client `features/tasks/ui/tab/TasksTab`; nhánh TASKS + `LearningForms.TaskForm` → `.../ui/controller/TasksController`, `.../ui/view/TasksPanel`, `TaskForm`; phần TASK_* của LearningHandler/Service/Tx → server `features/tasks/handler/TasksHandler`, `.../service/TasksService`, `.../repository/impl/JdbcTasksRepository` | Cao; giữ assignee membership, revision, khóa dedup và cùng transaction với notification. Scanner chưa đổi nhịp/cách chọn deadline | Cùng 14 test suite GĐ5 |
| Thông báo backend/client API | notifications/read/subscribe/push của server LearningService + NOTIFICATION_* handler → server `features/notifications/service/NotificationsService`, `.../handler/NotificationsHandler`; phần notification của Tx → `.../repository/impl/JdbcNotificationsRepository`; client bổ sung `features/notifications/service/NotificationsService` từ RPC/validation hiện có | Cao ở server: write notification phải tham gia transaction của documents/schedules/tasks; giữ opt-in client cũ và khóa UNIQUE. Đây là bước riêng **sau** UI inbox R3 | LearningServiceTest 9 + LearningTcpTest 2 + LearningClientTest 3 = 14 |
| Hạ tầng dùng chung | `WorkspaceTab/WorkspaceTabs/WorkspaceContext`, transport, phiên, Database, migration, common DTO/codec/theme → giữ; mở rộng binding/registration khi cần, không di chuyển để cho đẹp | Giữ public SPI khi có thể. Nếu đổi vị trí provider phải cập nhật resource ServiceLoader; không để mất provider khi shade JAR | WorkspaceTest 3, ClientSafetyTest 3, ChatServerTest 7, DatabaseTest 5, ServerConfigTest 2, MessageCodecTest 8: tổng 28 |

Các tên `.java` được lược hậu tố trong bảng mở rộng để dễ đọc. Không có tệp đích nào đã được tạo.

Khi tách ba tab tài nguyên, `LearningTab`, `LearningController`, `LearningPanel`, `LearningForms` và client `LearningService` không được mặc nhiên xóa: test đang gọi trực tiếp các lớp/kiểu lồng này. Giữ adapter/façade tương thích trong thời gian chuyển tiếp, hoặc bỏ phương án tách nếu việc giữ API khiến lợi ích quá nhỏ. Không sửa test từ “một Kind chung” thành ba kiểu khác chỉ để cho refactor qua. `WorkspaceContext` và resource ServiceLoader là các consumer phải rà lại ở mỗi bước chuyển provider.

**Thứ tự phụ thuộc quan trọng nếu chọn phần mở rộng:** trước khi tách nhóm/chat cần thống nhất chủ sở hữu lock và quyền chung; trước khi tách tệp/lịch/việc/thông báo cần API transaction dùng chung và notification writer tham gia transaction. Nếu không làm được mà vẫn giữ nguyên hành vi, bỏ bước tách đó và báo người dùng, đúng quy tắc Bước B. Không được thay bằng transaction riêng, nới kiểm tra quyền hoặc sửa test.

### 5.4. Công sức và lợi ích

- Đợt nhỏ R1–R4: **4 commit / 13 tệp logic**, độ tin cậy cao vì đã liệt kê cả consumer trực tiếp. Chủ yếu bỏ 829 dòng chết và gỡ dependency trình bày inbox → resource panel. Cần chạy đầy đủ test sau từng commit mã ở Bước B; không có lý do thay assertion.
- Tài khoản server + dashboard nếu chọn thêm: **14 tệp nguồn chuyển nguyên lớp**, ngoài các consumer, test và `logback.xml`. Có ích khi các feature này sắp được sửa nhiều; chưa cần cho việc viết ghi chú/quiz.
- Toàn bộ phần mở rộng: dự trù **12–18 commit, khoảng 60–90 tệp logic bị ảnh hưởng** gồm các lớp mới trích ra, consumer/import, resource và test import. Đây là khoảng ước lượng, không phải số đã đo từ một diff chưa tồn tại. Cơ sở: riêng các cụm hiện có đã gồm 14 tệp auth/admin, 4 tệp cộng tác server, 5 tệp GĐ5 server (kể LearningConfig cần xem lại), 8 tệp resource client, 4 tệp shell/main và GroupDialogs; thêm inbox, lớp trích mới và các test/helper phụ thuộc. Tổng không được cộng cơ học giữa feature vì nhiều hàng cùng sửa một lớp cũ.
- Chuyển nguyên các cụm lớn mà không tách logic có chi phí thấp hơn nhưng vẫn để lại coupling; không nên báo đó là hoàn tất tổ chức theo từng tính năng.
- **Lợi ích của đợt mở rộng hiện chưa đáng rủi ro.** Đặc biệt không cần “làm sạch toàn bộ kiến trúc” trước GĐ6. Có thể viết feature mới vào package riêng, tái sử dụng SPI/transport/token và chỉ mở điểm đăng ký chung. Chỉ xét tách một cụm cũ khi công việc cụ thể thực sự cần ranh giới đó.

## 6. Những phần phải giữ nguyên và giới hạn kiểm chứng

| Phần | Vì sao không nên đụng |
|---|---|
| `common.protocol.message`, codec, 4-byte frame, version/type hiện có | Là hợp đồng client/server, không phải bài toán tổ chức package nội bộ |
| Toàn bộ DTO/JSON cũ, kể cả các container StudyRequests/StudyResponses/LearningData | Di chuyển/tách có thể đổi public API, nested type, import hoặc serialization; user đã bảo vệ |
| `Database`, `LearningMigration`, SQL schema/version và dữ liệu runtime | Đổi cấu trúc mã không cần migration; không sửa/xóa bảng legacy hay DB thật |
| AuthFrame, AuthPanel, ThemeManager và helper Auth còn dùng | Đang bị cấm sửa trong phạm vi này; không dùng refactor làm lý do thiết kế lại Auth |
| Test cũ | Giữ nguyên số lượng, logic, assertion và assumption GUI. Bước B chỉ sửa import khi di chuyển bắt buộc, phải liệt kê |
| Lock cộng tác, transaction GĐ5, token/reconnect/cleanup | Thay đổi chúng có thể là thay đổi hành vi, kể cả khi API bên ngoài không đổi |
| Registry/SPI, mainClass và các script | Là điểm vào thật; không thay tên/đường chạy vì lý do thẩm mỹ |
| Ui/AppTheme/Dialogs và tài nguyên theme/SVG | Đã là hạ tầng dùng chung; không rải lại vào từng feature |

Những phát hiện được ghi lại nhưng **chưa sửa**: helper trùng, Style client dư, tầng repository dùng RequestException, transport dùng tên AuthFailure, dashboard nhận record JDBC, event binding trong AuthController. Lượt A chỉ được ghi một báo cáo nên không tự cập nhật `docs/PROGRESS.md`; nếu duyệt Bước B sẽ chuyển các mục chưa chọn vào phần tồn đọng của tài liệu đó.

Không thực hiện thao tác UI hay chụp lại ảnh ở lượt A. Kết luận về dead code dựa trên đường gọi trong repo; kết luận về mức rủi ro là đánh giá từ dependency/lock/transaction đã đọc, không phải bằng chứng rằng phương án tách mới đã chạy đúng.

### Điều kiện vào Bước B, chỉ sau khi được duyệt riêng

1. Chốt chính xác các mã R hoặc hàng mở rộng được chọn; giữ nguyên thay đổi riêng của người dùng trong AGENTS.
2. Chạy baseline thật theo yêu cầu B, ghi nhận display/headless; chỉ sau đó mới tạo tag/nhánh theo yêu cầu đã duyệt.
3. Mỗi commit một phạm vi; chạy toàn bộ test, giữ 88 tổng/86+2 headless, không làm yếu test để di chuyển cho qua.
4. Ảnh UiPreview một số màn chính, resources/inbox nếu chọn R3; giữ trạng thái nghiệm thu thủ công chưa xác nhận.
5. Kiểm tra diff, test import, ServiceLoader/logback/entry point khi có di chuyển tương ứng; cập nhật kiến trúc/tiến độ rồi dừng.

**Trạng thái cuối Bước A:** chỉ báo cáo này được tạo để commit. `AGENTS.md` có diff từ trước được giữ ngoài commit theo xác nhận của người dùng. Chưa thực hiện bất kỳ mục nào của Bước B.
