# Kiểm chứng tái thiết kế giao diện

> Cập nhật UI 19/10/2026: tab Điểm yếu đã bị loại bỏ; Ghi chú và Duel chưa triển khai. Các số liệu/ảnh của đợt trước bên dưới là lịch sử. Phím tắt hiện tại: Ctrl+1..6 (Chat, Lịch, Việc, Tệp, Ghi chú, Duel).
Cập nhật 17/10/2026, Asia/Saigon. Chốt đợt UI và kiểm tra build có/không có display; dừng chờ người dùng xác nhận trước GĐ5.

## Phạm vi

MainFrame/AppShell và ServerFrame; AuthFrame, AuthPanel, Style/ThemeManager của đăng nhập giữ nguyên. Không đổi DTO, frame TCP, protocol v2, schema hoặc test cũ. Tệp/Lịch/Việc/Ghi chú/Duel là placeholder. Chỉ thêm hạ tầng quản trị cục bộ và các thao tác được yêu cầu.

Đợt chốt chỉ sửa assumption của DashboardFlowTest theo yêu cầu; không sửa mã sản phẩm hoặc các test còn lại.

## Kết quả thủ công do người dùng cung cấp (cập nhật 19/10/2026)

Kết quả dưới đây do người dùng báo trong yêu cầu chuẩn hóa UI, không suy ra từ test hoặc ảnh. Các số liệu kỹ thuật và ảnh ngày 17/10 ở phần sau là bằng chứng lịch sử; đợt mới xem `UI_POLISH_VERIFICATION.md`.

| Hạng mục | Xác nhận thủ công |
|---|---|
| Bố cục chính 1920×1080, taskbar đáy; ô nhập và dòng gợi ý không bị che | Đạt theo người dùng |
| Thanh tìm kiếm | Đạt theo người dùng |
| Menu avatar | Đạt theo người dùng; chưa xác nhận riêng lưu/khôi phục theme |
| Trạng thái kết nối | Đạt theo người dùng |
| Chat hai chiều, Ctrl+K, Ctrl+1..6, Enter/Shift+Enter | Các thao tác còn lại chưa xác nhận |
| Tạo/Tham gia/Cài đặt: Tab, Enter, Esc, dữ liệu sai, xác nhận phá hủy | Chưa xác nhận |
| 1000×640 / 1280×720 / 1600×900, composer/taskbar | Chưa xác nhận thủ công |
| Dashboard: ngắt/nối, khóa/mở khóa, log, backup, dừng/chạy, giải phóng cổng | Chưa xác nhận |
| run-server.cmd, headless và Ctrl+C | Chưa xác nhận |
| DPI máy kiểm tra, Windows 125%/150%, đa màn hình, taskbar cạnh khác, Linux/systemd | Chưa kiểm chứng |

Lỗi người dùng báo: gợi ý thành viên bị cắt; nút Cài đặt nhóm/Thành viên còn bấm được khi chưa chọn nhóm. Đợt sửa 19/10 có test và ảnh riêng trong UI_POLISH_VERIFICATION; chưa tự đánh dấu người dùng đã thử lại bản sửa.

## Các lỗi đã tìm và sửa

| Trước | Sau |
|---|---|
| Header cao, ô nhập/gợi ý nằm dưới taskbar | Header 42 px, khung theo vùng màn hình khả dụng; composer và status ghim đáy |
| Theme/đăng xuất là nút rời | Menu avatar, lưu theme riêng trên worker |
| Cột nhóm rộng cố định, cuộn ngang | Split pane, cắt tên có tooltip, badge, cột thành viên thu gọn khi hẹp |
| Không có khung mở rộng | WorkspaceTab + ServiceLoader; tab/nav dùng cùng registry |
| Thiếu hộp thoại thống nhất và trạng thái rỗng | Tạo/Tham gia/Cài đặt, Enter/Esc, primary bên phải, xác nhận hậu quả thao tác nguy hiểm |
| Nhãn nút mới bị cắt do bỏ sót padding FlatLaf | Lấy preferred size từ ButtonUI; nút icon có kích thước riêng |
| Cache chiều cao renderer sai khi thay đổi bề rộng | Reflow renderer; bubble theo nội dung, tối đa 500 tin như trước |
| Bảng server chiếm hết chiều cao | Split bảng/log; cả nhật ký và bảng có vùng cuộn riêng |
| Dashboard cũ chỉ có điều khiển cơ bản | Metric thật, bảng/lọc, log ring, khóa/ngắt, config chỉ đọc, sao lưu |
| Test headless giữ file stdout tạm trên Windows | Drain pipe bằng luồng riêng, đóng pipe và chờ tiến trình/luồng kết thúc |
| DashboardFlowTest thất bại khi không có display vì dùng assertFalse cho điều kiện môi trường | Đổi sang assumeFalse trước khi tạo server/cửa sổ; headless bỏ qua có lý do, có display vẫn chạy toàn bộ assertion của luồng GUI |
| Windows giới hạn cửa sổ preview 1600×900 ở DPI 150% | Tiện ích layout root pane ngoài màn hình đúng kích thước yêu cầu; kiểm tra kích thước trước khi ghi PNG |
| Gạch dưới tab thay border FlatLaf gây lỗi style arc | Vẽ gạch dưới trong paintComponent, giữ border của Look and Feel |
| run-server.cmd --help không nhận cờ headless do script thêm | Entry point nhận --help cùng các cờ khởi động; không mở server khi xem trợ giúp |
| Account bị khóa quản trị vẫn báo chờ 5 phút | Thông báo riêng liên hệ quản trị; giữ nguyên mã ACCOUNT_LOCKED và quy tắc khóa sai mật khẩu 5 phút |

Ảnh trước: [client](ui-reference/before/client.png). Thiết kế: [client](ui-reference/design/client.png), [server](ui-reference/design/server.png). Ảnh sau: [client sáng](ui-reference/after/client-populated-light-1280x720-dpi1.0.png), [client tối](ui-reference/after/client-populated-dark-1280x720-dpi1.0.png), [server](ui-reference/after/server-populated-light-1280x720-dpi1.0.png). Fixture trong UiPreview chỉ dùng kiểm tra trình bày, không phải số liệu thật của hệ thống.

## Kết quả kỹ thuật

### Kiểm tra lại khi chốt UI

Nguyên nhân lỗi headless là assertion môi trường trong DashboardFlowTest, không phải lỗi TCP/controller. Thay đúng điều kiện đầu test bằng `assumeFalse(GraphicsEnvironment.isHeadless())`; các assertion nghiệp vụ và cleanup giữ nguyên. Không sửa LauncherSmokeTest hoặc các test khác.

`mvn -B -ntp clean package -Djava.awt.headless=true` với JDK 17: **BUILD SUCCESS**, hoàn tất 12:00:22 ngày 17/10/2026 (Asia/Saigon), 2 phút 02 giây. JUnit XML ghi nhận **65 đạt, 2 bỏ qua, 0 thất bại, 0 lỗi**: common 8 đạt, server 46 đạt, client 11 đạt và 2 bỏ qua. Hai ca bỏ qua là DashboardFlowTest.dashboardDisconnectShowsBannerReconnectAndLiveCounts và LauncherSmokeTest.applicationLoadsPropertiesAndShowsConnectedAuthWindow. Log: ui-headless-build.log (không commit).

Không tạo thêm ảnh UiPreview: lượt này không đổi view và chưa nhận được mô tả lỗi UI cụ thể. Bằng chứng của thay đổi là kết quả JUnit ở hai chế độ chạy.

`mvn -B -ntp clean package` trên máy có display với JDK 17: **BUILD SUCCESS**, hoàn tất 12:02:41 ngày 17/10/2026 (Asia/Saigon), 2 phút 02 giây. JUnit XML ghi nhận **67 đạt, 0 bỏ qua, 0 thất bại, 0 lỗi**. DashboardFlowTest chạy đạt trong 6,200 giây; LauncherSmokeTest chạy đạt trong 0,635 giây. Log: ui-display-build.log (không commit).

| Chế độ | common đạt | server đạt | client đạt | Bỏ qua | Thất bại / lỗi |
|---|---:|---:|---:|---:|---:|
| Headless | 8 | 46 | 11 | 2 | 0 / 0 |
| Có display | 8 | 46 | 13 | 0 | 0 / 0 |

Các lượt `clean` thay báo cáo JUnit của lượt trước; đã đối chiếu XML headless trước khi chạy lại có display. Cả hai log build được giữ cục bộ. Chạy lại hai lệnh trên để kiểm tra assumption; kiểm tra UI thủ công theo checklist phía dưới và điền kết quả cụ thể.

## Commit và trạng thái chốt

Các commit sau mốc `4a7353c`, từ cũ đến mới:

- `a112cce` — token, component và SVG dùng chung.
- `c08af10` — dashboard server, metrics và vòng đời headless.
- `ab29eb2` — AppShell client và test luồng cửa sổ.
- `2cec4bb` — kích thước UiPreview và trợ giúp script.
- `c03c22c` — tài liệu kiểm chứng và bộ ảnh UI.
- `3248164` — lưu hai tài liệu GĐ1–2 có sẵn chưa commit; ghi rõ là tài liệu lịch sử.
- `007a577` — assumption headless cho DashboardFlowTest.
- Commit tài liệu chốt hiện tại: `git log -1 --oneline -- docs/UI_REDESIGN_VERIFICATION.md` (không tự ghi hash của chính commit vào file).

Không sửa mã sản phẩm trong lượt chốt, không thêm thư viện và không bắt đầu GĐ5. Bản sửa test chỉ đổi điều kiện môi trường; không bỏ assertion nghiệp vụ. Sau commit tài liệu, kiểm tra `git status` và `git log --oneline 4a7353c..HEAD`; kết quả cuối được báo trong phản hồi. Các mục thủ công chưa xác nhận vẫn để nguyên trạng thái chờ.

### Kết quả đợt thiết kế trước khi chốt

`mvn -B -ntp clean package` với JDK 17, hoàn tất 11:50 ngày 17/10/2026 (Asia/Saigon): BUILD SUCCESS, 2 phút 05 giây. Tổng **67 đạt, 0 thất bại, 0 lỗi, 0 bỏ qua**.

| Module | Test cũ | Test mới | Tổng đạt |
|---|---:|---:|---:|
| common | 8 | 0 | 8 |
| server | 42 | 4 | 46 |
| client | 9 | 4 | 13 |
| Tổng | 59 | 8 | 67 |

- DashboardTest: 60 mẫu metrics, đổi ngày, số tin seed lại khi restart và gửi lặp không đếm hai lần; ring log 4 luồng/4.000 sự kiện giữ tối đa 2.000; loại log payload không được phép; ngắt phiên, khóa/mở khóa, thu hồi token, backup chứa dữ liệu; từ chối admin/DB trên EDT; tiến trình JVM headless HELLO/PING rồi đóng tài nguyên.
- WorkspaceTest: đăng ký/lifecycle tab, không cho đăng ký trùng; composer/ô tìm kiếm trong khung nhỏ; các cặp token chữ/nền chính đạt tương phản 4.5:1 ở hai theme.
- DashboardFlowTest: server GUI và hai AuthFrame/MainFrame mở thật, đăng nhập, count lên 2; chọn dòng và bấm ngắt, xác nhận modal; client hiện banner rồi tự resume, session ID thay đổi và count trở lại 2; đóng client thứ hai thì count về 1; có audit log, đóng controller/server sạch.
- 59 test cũ chạy lại nguyên vẹn, gồm luồng đăng ký/đăng nhập, tạo/tham gia nhóm, chat/DM hai chiều, sửa/xóa, token, relay ngắt mạng rồi nhận tin bị lỡ và dọn worker/socket. Git đối chiếu với 4a7353c không có sửa/xóa test cũ, DTO/protocol hay AuthFrame/AuthPanel.
- Log đợt thiết kế: ui-final-build.log; báo cáo JUnit trong mỗi module/target/surefire-reports (đầu ra máy, không commit). Khi headless, DashboardFlowTest và LauncherSmokeTest bỏ qua có chủ đích; muốn chạy đủ cả hai cần display. Server headless không cần display.
- Kiểm tra script trên JAR cuối: run-server.cmd --help và run-client.cmd --help trả mã 0. run-server.cmd --config server/target/ui-script-smoke/server.properties chạy headless trên cổng loopback ngẫu nhiên, dùng DB riêng trong target; HELLO → HELLO_OK, PING → PONG; Ctrl+C ghi Server stopped và Admin stopped qua shutdown hook. Không chạm DB/config runtime của người dùng.

## Kiểm tra thị giác

Đã mở từng ảnh cuối bằng công cụ xem ảnh: **120/120**. [Danh mục có link từng ảnh](ui-reference/after/README.md). Mỗi hàng sau gồm 6 ảnh client (có dữ liệu/rỗng/offline/tạo/tham gia/cài đặt) và 4 ảnh server (có dữ liệu/rỗng/dừng/xác nhận).

| Khung logic | Sáng 100% | Tối 100% | Sáng 150% | Tối 150% |
|---|---:|---:|---:|---:|
| 1000×640 | 10/10 | 10/10 | 10/10 | 10/10 |
| 1280×720 | 10/10 | 10/10 | 10/10 | 10/10 |
| 1600×900 | 10/10 | 10/10 | 10/10 | 10/10 |

| Tiêu chí | Kết quả và giới hạn |
|---|---|
| Bố cục theo thiết kế | Đạt cấu trúc rail/context/chat/thành viên và dashboard sidebar/4 metric/bảng/log; không coi là bản sao từng pixel |
| Lề, thứ bậc, icon | Các vùng và hộp thoại thẳng hàng; dùng bộ SVG đồng nhất và token chung |
| Mép dưới, nhãn/nút | Composer, gợi ý, status, Tham gia luôn trong khung; nút hộp thoại đủ chữ. Tên dài rút gọn có chủ ý; tin/bảng cuộn được |
| Màu và tương phản | Rà sáng/tối; các cặp chữ/nền chính có test số học. Disabled dùng màu của FlatLaf |
| Focus/hover/pressed | Đã cấu hình focusWidth 2 và trạng thái FlatLaf; ảnh tĩnh không xác nhận toàn bộ hành vi chuyển focus/hover. Cần checklist bàn phím/chuột thật |

Tên file ghi kích thước khung logic; ảnh root pane bỏ viền native rồi nhân DPI. Với khung 1600×900 ở 150%, ảnh cuối là 2379×1338 pixel trên máy kiểm tra, không còn bị Windows ép về kích thước màn hình. Tiện ích layout ngoài màn hình khi cần. So hash sau chụp lại: chỉ 20 ảnh khung lớn/DPI 150% thay đổi; 100 ảnh còn lại giữ nguyên.

Tạo lại ảnh sau khi build, chạy tại thư mục gốc bằng Java 17 (classpath Windows):

```powershell
java '-Dsun.java2d.uiScale=1' -cp 'client/target/test-classes;client/target/client.jar;server/target/server.jar' vn.edu.studygroup.client.UiPreview docs/ui-reference/after 1.0
java '-Dsun.java2d.uiScale=1.5' -cp 'client/target/test-classes;client/target/client.jar;server/target/server.jar' vn.edu.studygroup.client.UiPreview docs/ui-reference/after 1.5
```

## Hạ tầng và giới hạn

- Thêm FlatLaf Extras 3.6.1 để tải SVG cục bộ; FlatLaf đã có, nay dùng chung cho server. common/ui không khởi tạo UI khi sử dụng protocol headless.
- Metrics giữ 60 mẫu kết nối, đếm tin mới sau commit, seed số tin hôm nay lúc khởi động. DB tổng hợp chạy 5 giây/lần, snapshot UI 1 giây; không SQL/socket trên EDT.
- Khóa + thu hồi token trong transaction; đồng bộ với login cùng username; SessionManager đóng phiên và cập nhật presence. Sao lưu VACUUM INTO giữ cả dữ liệu WAL; không xóa runtime, không ghi đè config, không có khôi phục.
- Dashboard không đưa password/hash/token/nội dung chat vào bảng hoặc nhật ký; ring chỉ nhận template log vận hành được phép. File log vẫn dùng rotation hiện có.
- Danh sách người dùng/nhóm hiện giới hạn 1.000 dòng mới nhất; backup 30 file mới nhất; log 2.000 dòng. Chưa có phân trang quản trị cho dữ liệu lớn.
- Tìm nhóm trong danh sách đã tham gia; tìm thành viên trong nhóm đang mở. Unread DM và đồng bộ lịch sử giữ giới hạn GĐ4 đã mô tả ở PHASE3_4_VERIFICATION.md.
- Màn hình nhỏ tự ẩn cột thành viên; nút thành viên cho phép ẩn/hiện khi đủ chiều rộng. Không triển khai nghiệp vụ tab tương lai.

## Cách thử thủ công

1. Đặt JAVA_HOME về JDK 17+, chạy `mvn clean package`.
2. Mở `java -jar server/target/server.jar --gui --config server.properties`, sau đó chạy `run-client.cmd` hai lần.
3. Đăng nhập hai tài khoản, tạo/tham gia nhóm, chat hai chiều. Thử Ctrl+K, Ctrl+1..6, Enter/Shift+Enter, cuộn lịch sử, tin lỗi và menu chuột phải thành viên/tin nhắn.
4. Mở Tạo nhóm, Tham gia, Cài đặt nhóm; thử Tab, Enter, Esc, dữ liệu sai và các xác nhận phá hủy. Thử menu avatar, đổi sáng/tối rồi mở lại.
5. Kéo cửa sổ đến 1000×640, 1280×720, 1600×900; thử Windows 125%/150%, đa màn hình và taskbar khác vị trí. Kiểm tra ô nhập/gợi ý không bị che.
6. Trên dashboard chọn Kết nối, lọc rồi ngắt một dòng. Client phải hiện banner và nối lại; count giảm/tăng, có log Admin disconnected session.
7. Chọn Người dùng, khóa tài khoản đã chọn. Các phiên phải đóng; token cũ không resume được. Mở khóa rồi đăng nhập lại bằng mật khẩu.
8. Thử bộ lọc log, dừng cuộn, sao chép và xóa màn hình; file log vẫn giữ. Sao lưu ngay rồi xem danh sách file; không có nút khôi phục.
9. Dừng/chạy server, xác nhận số người online, đóng dashboard và kiểm tra không còn thread/server đang giữ cổng.
10. Thử `run-server.cmd --config server.properties` hoặc `java -jar server/target/server.jar --headless --config server.properties`; Ctrl+C đóng server. systemd/Linux chưa thử trên VPS thật.

## Phân biệt bằng chứng

DashboardFlowTest mở JFrame thật và dùng controller/service/TCP thật, gọi nút và xác nhận dialog bằng listener trên EDT. UiPreview render chính các view/hộp thoại sản phẩm ở hai JVM DPI. Đây không phải thao tác chuột/bàn phím vật lý hoặc ảnh chụp desktop của hệ điều hành. Chưa kiểm chứng Caps Lock thực, toàn bộ tổ hợp Tab/focus, đổi DPI trong khi chạy, nhiều màn hình và Linux/systemd thật.
