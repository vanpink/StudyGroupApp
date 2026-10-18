# Kiểm chứng Giai đoạn 5 — StudyGroupApp

> Cập nhật UI 19/10/2026: tab Điểm yếu đã bị loại bỏ; Ghi chú và Duel chưa triển khai. Các số liệu/ảnh của đợt trước bên dưới là lịch sử. Phím tắt hiện tại: Ctrl+1..6 (Chat, Lịch, Việc, Tệp, Ghi chú, Duel).
Ngày: 18/10/2026 (Asia/Saigon). Phạm vi: tài liệu nhóm, lịch học, công việc/deadline và thông báo. Dừng ở GĐ5 để người dùng kiểm tra.

## Trạng thái nghiệm thu

Hoàn tất phần triển khai, kiểm thử tự động và xem 24 ảnh theo phạm vi được giao. Build cuối xanh cả có/không có display. Chờ người dùng nghiệm thu bằng checklist bên dưới; không coi ảnh render hoặc lời gọi listener Swing là nghiệm thu bằng chuột/bàn phím vật lý.

Không thay đổi AuthFrame/AuthPanel, DTO cũ, Message/MessageCodec, cấu trúc frame, protocol version 2 hoặc các test cũ. UiPreview là tiện ích render, được bổ sung chế độ phase5; các assertion/test cũ giữ nguyên. Không thêm dependency, không ghi đè cấu hình người dùng, không thao tác dữ liệu runtime để kiểm thử.

Đã đối chiếu với baseline e27be8a: **42 file được bảo vệ không có diff**, gồm DTO/codec cũ, AuthFrame/AuthPanel và nguồn test có trước (ngoại trừ UiPreview được yêu cầu cập nhật). MessageType chỉ nối thêm enum mới.

## Phần đã triển khai

| Phần | Hành vi |
|---|---|
| Tài liệu | Upload/download theo khối, danh sách có tên/người tải/kích thước/thời gian, xóa theo quyền; hash SHA-256 ở hai phía, tiến trình và Hủy |
| Lưu trữ | Mặc định 10 MiB/tệp, allowlist đuôi, tên NFKC an toàn, UUID trên đĩa; DB chỉ giữ metadata/hash; dọn upload dang dở và blob mồ côi |
| Lịch | Tạo/sửa/xóa, kiểm tra bắt đầu/kết thúc, địa điểm/link/ghi chú; lọc ngày/tuần theo ngày bắt đầu |
| Công việc | Tạo/sửa/xóa, giao thành viên, hạn nộp, ba trạng thái; lọc trạng thái/người nhận, màu và nhãn quá hạn |
| Thông báo | Tài liệu mới, lịch mới, giao việc, nhắc hạn 24h/1h; inbox bền vững, hint realtime, tải lại sau login/resume, badge và đánh dấu đã đọc |
| Deadline | Worker riêng, cấu hình chu kỳ, khóa dedupe trong DB; không trùng khi restart/hai scanner đồng thời |
| Client | DocumentsTab/SchedulesTab/TasksTab qua ServiceLoader; controller/service/worker tách khỏi view, epoch chống phản hồi nhóm cũ, đóng worker khi đóng app |
| Dashboard | Đếm tài liệu/công việc trong lượt tổng hợp DB 5 giây, hiển thị footer; không thêm nội dung tài liệu/chat vào log |

Ghi chú, Duel và Điểm yếu vẫn là placeholder. Không triển khai GĐ6, TLS hoặc triển khai VPS.

## Protocol và schema

- Giữ HELLO version 2 và khung 4 byte big-endian + JSON UTF-8.
- Thêm 16 MessageType và DTO mới trong LearningData: 7 DOCUMENT_*, 3 SCHEDULE_*, 3 TASK_*, NOTIFICATION_LIST/READ/EVENT. Tổng 50 type, giữ 29 mã lỗi cũ.
- Request được xác thực và kiểm tra thành viên ở server. Thành viên sửa lịch/việc; người tạo hoặc OWNER mới xóa; nhóm lưu trữ chỉ đọc.
- Client opt-in push mới bằng NOTIFICATION_LIST. Client v2 cũ không đăng ký sẽ không bị nhận type mới ngoài khả năng xử lý. Client mới cần server GĐ5 để dùng các tab mới.
- Migration 5 thêm documents, schedules, tasks, notifications và các index; không sửa bảng cũ. FK trỏ study_groups/users; UNIQUE(user_id,dedup_key) chống lặp thông báo.
- Tài liệu và JSON chi tiết: [PROTOCOL](PROTOCOL.md). ER, vòng đời worker, luồng tệp/inbox: [ARCHITECTURE](ARCHITECTURE.md).

## Các lỗi phát hiện và sửa trong đợt này

| Nguyên nhân | Sửa / bằng chứng |
|---|---|
| Test mới assertEquals với generic Long bị compiler chọn overload không rõ | Đọc về long trước khi assert; không thay assertion hay test cũ |
| Fixture form dùng buổi học dài 1 giây nhưng editor có độ chính xác phút | Fixture hợp lệ đổi sang 1 giờ; giữ kiểm tra kết thúc sai và thêm kiểm tra hiển thị buổi học qua ngày |
| Lỗi file địa phương có thể bị coi là mất kết nối | Controller chỉ gọi reconnect khi IOException đi kèm transport không còn kết nối |
| Đổi nhóm/mất mạng khi truyền file có thể giữ trạng thái bận | Hủy qua AtomicBoolean, epoch loại kết quả cũ, đóng progress và tải lại khi nối lại |
| Xóa nhóm cascade metadata nhưng có thể để lại blob trên đĩa | Quét UUID.blob không còn metadata, có thời gian đệm 10 phút; test giữ nguyên blob còn tham chiếu và tệp không do server sinh |
| Cleanup server chạy trước khi worker kết thúc | Đóng LearningService sau worker, tránh upload được tạo sau lượt dọn |
| NFKC có thể làm tên Unicode dài hơn 160 ký tự | Kiểm tra giới hạn cả sau chuẩn hóa; thêm mẫu ligature mở rộng vào test tên độc hại |
| Swing renderer có thể hiểu tiêu đề bắt đầu bằng HTML | Tắt HTML trước setText, tooltip có tiền tố văn bản; test xác nhận không tạo BasicHTML view |
| Khung cũ vẫn ghi Lịch học là tính năng sắp có | Đổi nhãn tương lai sang Cuộc đua quiz; ảnh GĐ5 thể hiện ba tab thật |

## Kiểm thử tự động

Môi trường: Windows, JDK 17, Maven 3.9.10; SQLite/port/tài khoản/tệp kiểm thử trong thư mục tạm. Test TCP chạy socket thật trên localhost. Không dùng database runtime của người dùng.

| Lệnh | common | server | client | Tổng đạt | Bỏ qua | Hỏng/lỗi |
|---|---:|---:|---:|---:|---:|---:|
| mvn -B -ntp clean package (display) | 8 | 57 | 16 | **81** | 0 | 0 |
| mvn -B -ntp clean package -Djava.awt.headless=true | 8 | 57 | 14 | **79** | **2** | 0 |

Display kết thúc **11:06:41**, headless kết thúc **11:10:19** ngày 18/10/2026. Đã đọc log Maven và XML Surefire từng module. Log cục bộ phase5-display-build.log / phase5-headless-build.log bị gitignore; không commit log hoặc DB kiểm thử. Các lượt chạy cùng test không cộng gộp thành số test khác nhau. Sau build chỉ dọn dòng trắng cuối file và cập nhật tài liệu, không đổi hành vi mã nguồn.

Bộ test có 67 test cũ và 14 test mới. Headless chỉ bỏ qua DashboardFlowTest và LauncherSmokeTest bằng assumption đã tồn tại; các test TCP/controller GĐ5 vẫn chạy.

| Bộ test mới | Số | Bằng chứng chính |
|---|---:|---|
| LearningServiceTest | 9 | Migration/config/reopen; JDBC thật; quyền người ngoài/creator/OWNER; CRUD/filter; kích thước/chunk thiếu/sai thứ tự/hash sai/phiên sai; traversal/tên Unicode/cancel; deadline song song/restart; user rời nhóm; GC orphan an toàn |
| LearningTcpTest | 2 | A upload 45.000 byte, B download khớp hash; giao việc push realtime; B offline, login và resume nhận inbox; đánh dấu đọc; client cũ không nhận type mới, người ngoài/chưa login bị từ chối |
| LearningClientTest | 3 | Service và controller thật qua TCP; tiến trình/hủy upload/download/không ghi đè; hai AuthController, provider thật, A upload B download/giao việc/inbox; đóng B và mở lại bằng token; validate form/payload, guard EDT, hiển thị plain text, đóng worker |

Bài controller mới chạy panel/listener trên EDT, không cần display. DashboardFlowTest và LauncherSmokeTest cũ mở JFrame thật khi có display. Đây không phải tự động hóa chuột/bàn phím hệ điều hành.

Rà soát nguồn: view mới không gọi SQL/socket, IO tệp nằm trong service nền; cập nhật Swing qua invokeLater; file/stream/JDBC có try-with-resources; log mới chỉ ghi trạng thái lỗi chung, không ghi password/token/nội dung chat/tệp. Worker tài nguyên/inbox/scanner được đóng và test kiểm tra termination. Không xóa hay làm yếu 67 test cũ.

## Ảnh UiPreview

Ma trận: 3 tab × 2 trạng thái (có dữ liệu/rỗng) × 2 theme × 2 tỷ lệ (100%/150%) = **24 ảnh**. Khung yêu cầu 1280×720; ảnh render production root theo inset cửa sổ và scale tương ứng, không phải ảnh toàn màn hình. Dữ liệu fixture xác định, provider ServiceLoader và component sản phẩm thật.

Danh mục và lệnh tái tạo: [ui-reference/phase5/README.md](ui-reference/phase5/README.md).

Đã mở xem **từng ảnh trong đủ 24 ảnh cuối**, không chỉ kiểm tra tên/kích thước file. Header/bộ lọc/bảng, tên cột, nút cuối màn, chấm online, badge, trạng thái rỗng và cảnh báo quá hạn đều đọc được, không tràn khỏi khung ở ma trận đã thử. Đã nới ô ngày để đọc đủ năm, đồng bộ màu bảng và sửa nhãn tương lai còn sót. Các tên dài dùng tooltip, thử nhiều màn hình/resize vật lý vẫn ở checklist.

## Giới hạn và phần CHƯA kiểm chứng bằng thao tác thật

- Chưa nghiệm thu chuột/bàn phím vật lý, file chooser của Windows, hủy giữa các mạng chậm thật, focus/Tab/Enter toàn bộ dialog, đổi theme khi dialog mở, đa màn hình/taskbar cạnh khác hoặc DPI hệ điều hành 125%/150% thật. UiPreview 150% là JVM scaling; không thay thế các thử nghiệm này.
- Chưa triển khai hay chạy GĐ5 trên Linux/systemd/VPS. Các đường dẫn dùng Path; điều này không đồng nghĩa đã nghiệm thu đa nền tảng.
- Upload không resume sau mất kết nối; tải lại từ đầu. Hủy sau khi COMMIT đã được server xử lý không hoàn tác tài liệu đã lưu. Download chỉ đổi tên sau khi đủ byte/hash và không ghi đè tên đích có sẵn.
- Nếu mất phản hồi sau một thao tác tạo/COMMIT, hãy Làm mới để kiểm tra mục đã được lưu trước khi làm lại. Chưa có khóa idempotency cho thao tác tạo tài nguyên như clientMsgId của chat.
- Allowlist đuôi tệp không kiểm tra MIME/virus. Giới hạn theo tệp và số upload đồng thời; chưa có quota tổng dung lượng/retention.
- File system và SQLite không có transaction chung; blob mồ côi sau crash có thời gian đệm 10 phút trước cleanup. Thư mục tài liệu phải dành riêng cho server.
- Nút sao lưu dashboard hiện chỉ sao lưu SQLite, không có blob. Muốn bản sao đầy đủ phải dừng server và sao lưu DB cùng thư mục documents.directory tương ứng. Backup/restore tự động thuộc GĐ8.
- Scanner mặc định 60 giây, tối đa 200 task đủ điều kiện mỗi lượt; nếu khởi động khi còn <=1h thì chỉ nhắc 1h. Không gửi bù nhắc cho task đã quá hạn. Có độ trễ theo chu kỳ và tải server.
- Inbox có polling dự phòng 30 giây. Thông báo lịch sử của mục bị xóa được giữ; rời nhóm không còn thấy thông báo nhóm. Chưa có email/thông báo ngoài ứng dụng.
- Lịch là danh sách theo ngày bắt đầu; không có lịch lưới hay lặp định kỳ. Editor thời gian theo phút. Đổi trạng thái task bằng Sửa.
- Nội dung các tab dùng Làm mới; sửa/xóa tài nguyên chưa push đồng bộ toàn bộ danh sách. Notification mới vẫn realtime. Mỗi trang tối đa 20 mục, Xem thêm tải tiếp.
- Frame cấu hình quá nhỏ có thể không chứa nổi một mục; server trả MESSAGE_TOO_LARGE. Mặc định 65.536 byte đủ cho trường dữ liệu đã giới hạn; nên giữ mặc định.
- Chưa có kết quả nghiệm thu thủ công cụ thể của người dùng cho đợt UI trước; các dấu chưa xác nhận trong UI_REDESIGN_VERIFICATION vẫn được giữ.

## Checklist người dùng thử thủ công

Các mục sau **chưa đánh dấu đạt** vì cần thao tác trên máy người dùng:

- [ ] Build bằng JDK17, chạy run-server.cmd trước và run-client.cmd hai lần. Dùng A/B cùng nhóm; không lưu token chung cho cả hai cửa sổ.
- [ ] Tệp: A tải PDF/TXT, B Làm mới thấy metadata; B tải về và so hash; chọn tên đích đã tồn tại phải báo lỗi, không ghi đè.
- [ ] Tệp: thử Hủy trên tệp lớn; thử vượt 10 MiB/đuôi cấm; mất mạng giữa upload rồi nối lại, tải lại từ đầu.
- [ ] Quyền: B không xóa tài liệu/lịch/việc của A; A hoặc OWNER xóa được. Tài khoản C ngoài nhóm không xem/sửa được. Lưu trữ nhóm làm các tab chỉ đọc.
- [ ] Lịch: tạo, sửa, xóa; kết thúc trước bắt đầu phải bị chặn; chuyển Ngày/Tuần và ngày chọn; thử buổi qua nửa đêm.
- [ ] Việc: giao B, đổi Cần làm/Đang làm/Xong, lọc người/trạng thái, đặt hạn đã qua để thấy Quá hạn.
- [ ] Thông báo: B online nhận badge khi A tạo tài liệu/lịch/giao việc; đọc làm giảm badge. B đóng cửa sổ có ghi nhớ, A tạo thêm, B mở lại nhận đủ.
- [ ] Deadline: tạo task hạn trong 24h và 1h, chờ scanner; restart server không sinh lặp cùng mốc. Dời hạn tạo mốc nhắc mới.
- [ ] Phân trang: tạo hơn 20 mục, Xem thêm không trùng/mất; đọc notification ở trang sau cập nhật tổng chưa đọc.
- [ ] UI: light/dark, 1280×720, Windows 100%/150%, phóng/thu, Tab/Enter/Esc, file chooser, banner và thao tác đóng cửa sổ khi đang truyền.
- [ ] Dashboard: số tài liệu/công việc cập nhật sau tối đa 5 giây; dừng/chạy server và kiểm tra cổng/worker đóng sạch.

## Commit và điểm dừng

- db31ed5 — message/DTO mới, cấu hình và migration 5.
- 9ea392f — repository/service/handler, chunk transfer và thông báo, 10 test server ban đầu.
- 3de9c91 — orphan cleanup, thứ tự shutdown, số liệu dashboard, thêm test GC.
- b658260 — giới hạn tên sau NFKC và test Unicode mở rộng.
- 5a83f1b — ba tab tài nguyên, service/controller/inbox và ba test client mới.
- 29dd3fc — chế độ UiPreview GĐ5 và 24 ảnh cuối đã xem.
- 6e0053e — bỏ dòng trắng thừa cuối sáu file GĐ5, không đổi logic/assertion.
- Commit tài liệu chốt gồm báo cáo này, PROTOCOL/ARCHITECTURE, README, AGENTS và PROGRESS; xem git log để lấy hash.

Không bắt đầu GĐ6. Người dùng chạy checklist, ghi lỗi/bước tái hiện để xử lý trong đợt tiếp theo.
