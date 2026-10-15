# Báo cáo hoàn tất client Giai đoạn 3–4

Ngày kiểm chứng: 15/10/2026, Asia/Saigon. Phạm vi gồm phần đã làm trước lúc gián đoạn và phần chốt tiếp tục. Không triển khai GĐ5 trở đi.

## Kết quả

| Lệnh/kiểm tra | Kết quả |
| --- | --- |
| `mvn -B -ntp clean package` với JDK 17 | BUILD SUCCESS; 59 test đạt, 0 failure, 0 error, 0 skipped |
| common | 8 test codec |
| server | 42 test tài khoản, SQLite, cấu hình, TCP, nhóm/chat/presence; gồm 20 client đồng thời |
| client | 9 test: ClientFlowTest 5, ClientSafetyTest 3, LauncherSmokeTest 1 |
| Chạy riêng E2E với `studygroup.test.windows=true` | 1 test đạt; AuthFrame/MainFrame mở thật, không chỉ panel mô phỏng |
| `run-server.cmd --config server/target/script-smoke/server.properties` | Server lắng nghe cổng tự chọn, DB riêng trong target; probe nhận HELLO_OK/PONG |
| Ctrl+C tiến trình server kiểm thử | Shutdown hook báo Server stopped; batch kết thúc theo thao tác hủy |
| `run-client.cmd --help` | Exit 0, entry point JAR hoạt động |
| LauncherSmokeTest | Gọi ClientApplication với properties tạm, mở AuthFrame thật và kết nối server |
| Đối chiếu PROTOCOL.md | Có đủ 34 MessageType và 29 ErrorCode hiện có |
| Hash common/server trước/sau lần tiếp tục | 66 file không đổi, không xóa file nào |

Log đầy đủ nằm ở `resume-build.log`, `resume-window-test.log`; log không được commit. Test window chạy lại cùng một test E2E nên không cộng thành 60 test khác nhau. Ảnh render sáng/tối ở `client/target/ui-preview`; đã xem ảnh MainFrame có danh sách nhóm, thành viên và tin nhắn. Mọi DB/tài khoản dùng kiểm thử đều tạm, không xóa hoặc sửa dữ liệu runtime của người dùng.

## Các phần đã sửa trong đợt hoàn tất

- Bổ sung MainController, nối AuthController với màn chính; ClientApplication đọc config, khởi tạo FlatLaf/theme và mở AuthFrame. ChatClient dùng transport v2; giao thức dòng cũ được giữ dưới LegacyTextClient, không dùng ở entry point.
- Hoàn thiện đăng ký/đăng nhập/đăng xuất: lỗi từng ô, reveal độc lập, độ mạnh mật khẩu, cảnh báo Caps Lock, trạng thái đang gửi/kết nối, ghi nhớ chỉ token và RESUME_SESSION. Mảng mật khẩu được xóa sau gửi, kể cả lỗi hoặc đóng ứng dụng.
- Nối nhóm, mã mời, quản lý nhóm theo quyền, chat nhóm/DM, lịch sử beforeId, unread, presence/typing, pending/sent/error, retry cùng clientMsgId, edit/delete và backoff reconnect.
- Sửa các trường hợp giao diện/đồng thời: phản hồi nhóm cũ không xóa lựa chọn mới; cập nhật thành viên không làm mất bản nháp đang gõ; ACK/history/event gộp theo ID, không ghi đè phiên bản tin mới hơn; outbox được xác nhận khi tìm thấy tin trong history; lỗi phiên đưa về luồng khôi phục thay vì kẹt màn chính.
- Chặn thao tác mạng trên EDT, kiểm tra response null/độ dài và role null trước render. Đồng bộ theme khi đổi sáng/tối, sửa nhãn bị cắt và giới hạn mã học phần theo server (40 ký tự).
- Script dùng JAR đã đóng gói; lần đầu thiếu JAR build cả reactor. Mở thêm client không ghi đè server.jar đang chạy trên Windows. Sau sửa code cần đóng app rồi `mvn clean package`.
- Cập nhật README, PROTOCOL v2, ARCHITECTURE với luồng và ER; tick GĐ3–4 theo kết quả đã chạy, thêm quy tắc đọc AGENTS.md trước mỗi yêu cầu.

Trong riêng lần tiếp tục ngày 15/10, mã nguồn đã chạy tốt được giữ nguyên. Công việc mới là kiểm chứng lại, chốt tài liệu/tiến độ và tạo commit. Không sửa logic server hoặc làm yếu/xóa test cũ. Commit baseline chỉ ghi nhận các file common/server từ những giai đoạn trước vốn chưa được commit.

## Luồng đầu-cuối đã chạy

ClientFlowTest dùng ChatServer + SQLite thật và các listener/controller/service sản phẩm:

1. Hai tài khoản đăng ký từ form rồi đăng nhập; tên đăng nhập được điền lại sau đăng ký.
2. Tài khoản A tạo nhóm, B tham gia bằng mã mời; tải thành viên/presence.
3. A gửi tin, B nhận; B trả lời, A nhận; typing hiển thị. Sửa tin và DM truyền qua TCP thật.
4. Đóng A, tạo controller mới cùng thư mục token; tự RESUME_SESSION và tải nhóm/lịch sử.
5. Relay ngắt riêng kết nối A; banner offline và nút gửi bị khóa. B gửi tin khi A mất kết nối.
6. Khôi phục relay; A tự kết nối lại, resume và nhận đúng một bản tin bị lỡ. Xóa tin và đăng xuất, token địa phương được xóa.
7. Test bổ sung gửi sáu tin nhanh, nhận RATE_LIMITED rồi gửi lại cùng clientMsgId; cuối cùng sáu ID duy nhất. Test lịch sử tạo 510 tin bằng repository fixture rồi tải qua service/controller, giữ tối đa 500 tin hiển thị.

Test teardown xác nhận server executor, worker và reader kết thúc. Không thêm thư viện runtime mới trong phần hoàn tất; client thêm dependency module server **scope test** để kiểm thử TCP thật, không đóng gói server/SQLite vào client.jar.

## Phần chưa kiểm chứng và giới hạn còn lại

- Đã mở JFrame thật và thao tác các nút/field bằng listener/controller; chưa dùng bàn phím/chuột vật lý để kiểm tra toàn bộ Tab/Enter, Caps Lock hệ điều hành, menu chuột phải và các hộp thoại quản lý nhóm. Quyền nghiệp vụ có test server; trải nghiệm từng hộp thoại cần thử theo checklist dưới đây.
- Chưa kiểm tra mọi mức DPI, màn hình nhỏ, hệ điều hành Linux hoặc VPS. Giao diện sáng/tối đã được render và xem lại trên môi trường Windows hiện tại.
- Huy hiệu nhóm có mốc đọc lưu ở server. Huy hiệu DM chỉ đếm push trong phiên client vì API v2 chưa có mốc đọc DM bền vững.
- Sau nối lại tải trang mới nhất, tin cũ hơn xem bằng cuộn lên. Outbox lỗi chỉ ở RAM, không giữ qua đóng app. Một thư mục người dùng lưu một token/endpoint; đăng nhập tài khoản khác có thể thay hoặc xóa token ghi nhớ trước đó.
- TCP chưa có TLS; đây là phạm vi GĐ8. Không triển khai file/lịch học/quiz/deploy trong đợt này.
- Maven vẫn có cảnh báo trùng metadata/module-info từ shade và lớp UI legacy deprecated; build và test thành công. Không bỏ test hay ẩn lỗi để đạt build.

## Checklist kiểm tra thủ công

1. Đặt JAVA_HOME về JDK 17+, kiểm tra `mvn -version`, chạy `mvn clean package`. Chạy `run-server.cmd` trước, rồi mở **hai** cửa sổ `run-client.cmd` trước khi đăng nhập. Ban đầu bỏ chọn ghi nhớ ở cả hai để thử hai tài khoản độc lập.
2. Đăng ký A/B với email và username khác nhau. Thử email sai, username ngắn, mật khẩu yếu/không khớp/trùng username; xem lỗi đúng ô. Thử Tab/Enter, bật Caps Lock và các nút con mắt độc lập.
3. A tạo nhóm, B tham gia mã; gửi tin hai chiều. Đúp chuột thành viên để DM; thử Enter/Shift+Enter, trạng thái online/typing, cuộn lịch sử và huy hiệu khi đang xem nhóm khác.
4. Chuột phải tin để sửa/xóa; gửi nhanh để thấy lỗi và bấm gửi lại. Trong Cài đặt nhóm thử đổi tên/mô tả, tạo mã mời mới (mã cũ hết hiệu lực), chuyển chủ, kick, lưu trữ/xóa và rời nhóm. Tài khoản không phải chủ không được thực hiện quyền chủ.
5. Giữ B đang chạy. A đăng xuất rồi đăng nhập lại, lần này chọn Ghi nhớ. Đóng cửa sổ A, để B gửi vài tin; mở A lại và kiểm tra tự đăng nhập cùng lịch sử bị lỡ.
6. Khi các client đang mở, Ctrl+C server rồi chạy lại cùng DB. Kiểm tra banner mất kết nối, tự nối lại, giữ phiên hợp lệ và tải lịch sử.
7. Thử sáng/tối, thay kích thước cửa sổ và DPI; cuối cùng bấm Đăng xuất rồi mở lại để xác nhận không tự đăng nhập. Đóng cửa sổ và kiểm tra không còn tiến trình client treo.

Xem `PROGRESS.md` để biết các commit và trạng thái cuối của đợt này. Dừng ở GĐ4 để người dùng kiểm tra.
