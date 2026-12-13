# Định hướng giao diện StudyGroup

Tài liệu thiết kế giao diện cho client (Swing + FlatLaf) và bảng điều khiển server. Đây là nguồn tham chiếu duy nhất cho màu sắc, bố cục, thành phần và quy tắc UX. Mọi màn hình mới phải dùng đúng các token và thành phần ở đây, không tự đặt màu, cỡ chữ hay khoảng cách rải rác trong code.

Ảnh thiết kế mục tiêu: `docs/ui-reference/design/`. Ảnh hiện trạng trước/sau khi chỉnh: `docs/ui-reference/before/`, `docs/ui-reference/after/`.

> Bản cũ của tài liệu này mô tả giao diện theo học phần (Thảo luận, Đánh giá, Thêm học phần) với Swing thuần. Nội dung đó đã được thay thế hoàn toàn bởi bản này.

## 1. Nguyên tắc

1. **Quen thuộc**: bố cục chat theo thói quen người dùng (danh sách nhóm bên trái, hội thoại ở giữa, thành viên bên phải). Dễ dùng ngay, không cần học.
2. **Nhất quán**: cùng một việc luôn có cùng một cách thể hiện (nút, màu, icon, vị trí).
3. **Tiết chế**: mỗi màn hình có đúng một hành động chính nổi bật. Màu nhấn dùng để chỉ hành động và trạng thái đang chọn, không dùng để trang trí.
4. **Luôn cho biết trạng thái**: đang tải, đang gửi, đã gửi, lỗi, mất kết nối đều phải nhìn thấy được.
5. **Lỗi nói rõ cách khắc phục**, bằng tiếng Việt tự nhiên, không lộ mã lỗi kỹ thuật.
6. **Thao tác phá hủy phải có xác nhận** và nêu hậu quả (xóa nhóm, kick, dừng server).
7. **Chừa chỗ cho tương lai**: các tính năng sau (tài liệu, lịch, công việc, ghi chú, Duel) cắm vào bố cục có sẵn, không làm lại khung.

## Style và chuyển động của hai ứng dụng

Cả client và dashboard server nạp stylesheet FlatLaf trong `theme/StudyGroupControls.properties`. Bảng màu nằm ở `StudyGroupLight.properties` và `StudyGroupDark.properties`. Bộ quy tắc dùng chung cho ô nhập, vùng chọn, menu, bảng, thanh cuộn và thanh tiến trình, kể cả trong các hộp thoại.

Cửa sổ tài khoản, cửa sổ chính, dashboard và hộp thoại dùng bộ Dialogs xuất hiện nhẹ. Tab đăng nhập, sáu tab của nhóm và các trang dashboard chuyển nội dung bằng hiệu ứng mờ và dịch nhẹ trong 180 ms. Trang mới nhận chuột và bàn phím ngay khi chọn. Nút hành động phản hồi khi rê chuột, nhấn và focus. Để giảm chuyển động, thêm `-Dflatlaf.animation=false` trước `-jar` khi chạy ứng dụng. Chế độ server headless chỉ chạy phần nghiệp vụ.

## 2. Hệ thống thiết kế

Token desktop đặt trong `common/ui/theme/AppTheme.java` và hai tệp `common/src/main/resources/theme/StudyGroupLight.properties`, `StudyGroupDark.properties`. Màn hình tài khoản lấy màu từ cùng bộ token và giữ bố cục hai cột. Code giao diện chỉ tham chiếu token, không ghi mã màu trực tiếp.

### 2.1 Màu (token)

| Token | Sáng | Tối | Dùng cho |
|---|---|---|---|
| `background` | `#F4F7F7` | `#0F1A1D` | Nền ứng dụng |
| `surface` | `#F4FAF9` | `#16262A` | Thẻ, cột, ô nhập |
| `surface-alt` (`alt`) | `#F4F7F7` | `#0F1A1D` | Hàng tiêu đề bảng, vùng phụ |
| `border` | `#E1E7E7` | `#354A4F` | Viền mảnh, đường phân cách |
| `text-primary` | `#16282B` | `#E6F0EF` | Chữ chính |
| `text-secondary` | `#5B6B6E` | `#9DB3B3` | Chữ phụ, nhãn, giờ gửi |
| `text-disabled` | `#9AA8AA` | `#5F7476` | Chữ vô hiệu |
| `nav` | `#0F3D45` | `#0A2A30` | Thanh điều hướng, panel thương hiệu |
| `nav-icon` (`navText`) | `#C4DEDA` | `#C4DEDA` | Icon chưa chọn trên thanh điều hướng |
| `primary` | `#0B7F73` | `#2BB3A3` | Hành động chính, mục đang chọn, bong bóng tin của mình |
| `primary-hover` | FlatLaf dẫn xuất | FlatLaf dẫn xuất | Hover/pressed theo nền nút và theme |
| `primary-soft` | `#E3F3F0` | `#1A3F3F` | Nền mục đang chọn trong danh sách |
| `on-primary` | `#F0F8F7` | `#08201F` | Chữ trên nền `primary` |
| `success` | `#207C46` | `#4CC27A` | Online, thành công |
| `warning` | `#84560F` | `#F0B94A` | Cảnh báo cần chú ý |
| `danger` | `#B93832` | `#F2827F` | Lỗi, thao tác nguy hiểm |
| `bubble-mine` | `#0B7F73` | `#2BB3A3` | Bong bóng tin của mình |
| `bubble-other` | `#F4FAF9` | `#16262A` | Bong bóng tin người khác |

Quy tắc:
- Chỉ một màu nhấn chính (`primary`). `success`, `warning`, `danger` chỉ dùng đúng nghĩa ngữ cảnh.
- Tỉ lệ tương phản chữ/nền tối thiểu **4.5:1** ở cả hai theme. Khi đổi màu phải kiểm lại.
- Không dùng độ trong suốt để làm chữ nhạt đi; dùng `text-secondary`.
- Chuyển sáng/tối được lúc đang chạy, lựa chọn được lưu lại.

### 2.2 Khoảng cách, bo góc, đổ bóng

- Lưới 8px. Chỉ dùng: 4, 8, 12, 16, 24, 32, 48. Lề trong form và hộp thoại tối thiểu 24px.
- Bo góc: ô nhập và nút 8px; thẻ và hộp thoại 12px; avatar tròn (hoặc bo 7-8px cho avatar nhóm).
- Viền mảnh 1px bằng `border` thay cho đổ bóng. Chỉ hộp thoại và menu nổi dùng bóng nhẹ.

### 2.3 Chữ

- Font: Segoe UI (có fallback). Hỗ trợ đầy đủ dấu tiếng Việt.
- Cỡ: 12/13/14/16/20, tương ứng CAPTION/SMALL/BODY/SUBTITLE/TITLE. Không thêm cỡ chữ ngoài thang cho desktop; đăng nhập là ngoại lệ được bảo vệ.
- Độ đậm: chỉ 400 và 500 (chữ thường và nhấn mạnh).
- Viết hoa chữ đầu câu (sentence case), không viết hoa toàn bộ, không dấu chấm cuối nhãn và tiêu đề.

### 2.4 Icon

- Một bộ icon SVG thống nhất (FlatSVGIcon), cùng độ dày nét, kích thước 16 cho icon điều khiển, đặt trong `resources/icons`.
- Không dùng emoji. Nút chỉ có icon phải có tooltip và tên truy cập.

## 3. Thành phần dùng lại (`ui/component`)

| Thành phần | Ghi chú |
|---|---|
| Nút | Biến thể: primary, secondary (viền), ghost, danger. Có thể kèm icon. Mỗi màn hình tối đa một nút primary. |
| Ô nhập | Nhãn, placeholder, icon đầu ô, thông báo lỗi ngay dưới ô, viền focus rõ. Ô mật khẩu có nút con mắt. |
| Avatar chữ cái | Dùng cặp soft/onSurface, cùng màu giữa các tên. Có chấm trạng thái online. |
| Badge số | Số tin chưa đọc; ẩn khi bằng 0. |
| Chip vai trò | Ví dụ "Chủ" cho OWNER. |
| Tab | Gạch dưới ở tab đang chọn. |
| Thẻ số liệu | Nhãn nhỏ, số lớn (dùng ở server). |
| Banner | Mất kết nối, cảnh báo, kèm nút hành động ("Thử lại"). |
| Toast | Thành công, lỗi, thông tin; tự ẩn sau vài giây. |
| Hộp thoại | Tiêu đề, nội dung, nút chính bên phải. Esc đóng, Enter xác nhận. |
| Trạng thái rỗng | Một dòng mô tả ngắn, đúng hành động tiếp theo; nút nếu có hành động thật. |
| Skeleton | Hiển thị khi đang tải danh sách. |
| Thanh trạng thái | Đã kết nối / Đang kết nối lại / Mất kết nối; không hiển thị protocol hoặc RTT. |

Mọi thành phần phải có đủ trạng thái: mặc định, hover, focus (thấy rõ khi dùng bàn phím), pressed, disabled, loading, error. Vùng bấm tối thiểu cao 32px. Con trỏ chuyển thành bàn tay trên phần tử bấm được. Hiệu ứng chuyển ngắn (150-250ms), không gây giật.

## 4. Client: khung ứng dụng (AppShell)

Cửa sổ chính gồm 4 vùng cố định cùng thanh trạng thái:

```
+---------------------------------------------------------------------+
| Thanh trên: logo | tìm kiếm (Ctrl+K) | chuông | avatar (menu)       |
+----+-----------+----------------------------------------+-----------+
|Nav | Danh sách | Tiêu đề nhóm + tab                      | Thành viên|
|icon| ngữ cảnh  | Chat | Tệp | Lịch | Việc | Ghi chú |... |           |
|    | Nhóm học  |                                        |           |
|    | Tin riêng | Khung nội dung của tab đang chọn        |           |
|    | Tham gia  | Ô nhập tin (ghim đáy)                  |           |
+----+-----------+----------------------------------------+-----------+
| Thanh trạng thái: Đã kết nối                                       |
+---------------------------------------------------------------------+
```

### 4.1 Thanh trên (cao 48px)
- Chỉ tên StudyGroup, không logo chữ viết tắt.
- Ô tìm kiếm toàn cục (Ctrl+K): hiện tại tìm nhóm và thành viên; mở rộng sang tin nhắn và tài liệu ở giai đoạn sau.
- Chuông thông báo (chấm đỏ khi có mới).
- Avatar mở menu: Sáng/Tối, Cài đặt, Đăng xuất. Không đặt các nút này rời rạc trên thanh.

### 4.2 Thanh điều hướng icon (rộng khoảng 44px, nền `nav`)
Chat, Lịch, Công việc, Tài liệu, Ghi chú, Duel; Cài đặt ở đáy. Mục đang chọn nền `primary`. Rê chuột hiện tooltip; phím tắt Ctrl+1..6. Duel dùng cùng màu icon như các tab khác.

### 4.3 Cột danh sách ngữ cảnh (140-180px, kéo giãn được)
- "Nhóm học": nút "+" tạo nhóm; mỗi dòng gồm avatar, tên (cắt bằng "..." có tooltip), badge chưa đọc; dòng đang chọn nền `primary-soft`.
- "Tin nhắn riêng": avatar + chấm online.
- Nút "Tham gia bằng mã" ghim ở đáy cột, luôn nhìn thấy.

### 4.4 Vùng làm việc
- Tiêu đề: tên nhóm, dòng "N thành viên · M đang online", nút cài đặt nhóm dạng icon-button.
- Hàng tab: Chat | Lịch | Việc | Tệp | Ghi chú | Duel.
- **Chat** (đã có chức năng): ngăn cách theo ngày; bong bóng gộp theo người gửi (của mình lệch phải nền `bubble-mine`, người khác lệch trái nền `bubble-other` viền mảnh); giờ gửi gọn; trạng thái tin (đang gửi, đã gửi, lỗi bấm để gửi lại); dòng "X đang nhập…"; nút "Có tin mới ↓" khi đang đọc tin cũ; cuộn lên đầu thì tải thêm lịch sử và giữ vị trí cuộn.
- Ô nhập luôn nằm đáy và không bao giờ bị che: tự cao lên đến giới hạn rồi cuộn; Enter gửi, Shift+Enter xuống dòng; có nút đính kèm (vô hiệu và có tooltip "Sắp có" cho đến giai đoạn tài liệu) và nút gửi. Dòng gợi ý phím nằm trong hoặc ngay dưới ô nhập.
- Khi chưa mở hội thoại, Chat hướng dẫn chọn nhóm hoặc tin nhắn riêng. Tài khoản chưa có cuộc trò chuyện có thể tạo nhóm hoặc tham gia bằng mã mời.
- Lịch, Việc và Tệp giữ dòng đang chọn khi tải thêm. Lịch trống theo ngày/tuần và Việc trống do bộ lọc có hướng dẫn riêng.
- Ghi chú cho biết chức năng lưu ghi chú chung chưa khả dụng. Nút **Mở Chat** đưa người dùng về hội thoại đang xem.

### 4.5 Cột phải (128-180px, ẩn/hiện được)
Danh sách thành viên có chấm online, chip vai trò, menu chuột phải theo quyền (kick, chuyển quyền, nhắn riêng) chỉ hiện khi hợp lệ. Không có khối quảng bá tính năng tương lai. Cột này tự thu gọn khi cửa sổ hẹp.

### 4.6 Thanh trạng thái
Thanh trạng thái hiển thị Đã kết nối, Đang kết nối lại hoặc Mất kết nối. Khi mất kết nối, ứng dụng khóa nút gửi và hiện banner kèm nút “Thử lại”. Sau khi nối lại, ứng dụng tự tải tin bị lỡ.

### 4.7 Trạng thái rỗng, tải, lỗi
| Tình huống | Hiển thị |
|---|---|
| Chưa có nhóm | Tiêu đề mời bắt đầu, nút "Tạo nhóm" và "Tham gia bằng mã" |
| Nhóm chưa có tin | Lời mời nhắn tin đầu tiên |
| Chưa chọn nhóm | Mô tả ngắn ở vùng làm việc và cột thành viên |
| Đang tải | Skeleton hoặc spinner, không để trống |
| Lỗi | Thông báo nói rõ cách khắc phục kèm nút "Thử lại" |

### 4.8 Phím tắt
| Phím | Việc |
|---|---|
| Ctrl+K | Tìm kiếm |
| Ctrl+1..6 | Chuyển mục điều hướng |
| Enter / Shift+Enter | Gửi / xuống dòng |
| Esc | Đóng hộp thoại, menu |

### 4.9 Cách thêm một tab mới (giai đoạn sau)
Mỗi tab là một lớp cài giao diện `WorkspaceTab` (id, tiêu đề, icon, `createView()`, tùy chọn `onGroupChanged(groupId)`), đăng ký trong một nơi duy nhất. AppShell dựng hàng tab và thanh điều hướng từ danh sách đăng ký, nên thêm tính năng chỉ cần thêm một lớp, không sửa khung.

## 5. Server: bảng điều khiển (ServerFrame)

Thanh bên trái: Tổng quan, Kết nối, Người dùng, Nhóm, Nhật ký, Cấu hình, Sao lưu. Vùng nội dung theo mục đang chọn.

### 5.1 Tổng quan
- Tiêu đề và trạng thái: "Đang chạy · cổng · thời gian chạy".
- Hành động: "Sao lưu ngay" (secondary) và "Dừng server"/"Chạy server" (danger/primary theo trạng thái). Dừng server phải có hộp thoại xác nhận nêu số người đang online.
- 4 thẻ số liệu: kết nối đang mở (kèm biểu đồ đường nhỏ khoảng 60 điểm gần nhất, vẽ bằng Java2D), tổng người dùng, tin nhắn hôm nay, dung lượng DB.
- Bảng "Kết nối đang mở": người dùng, IP, thời điểm kết nối, heartbeat gần nhất, nút ngắt kết nối (có xác nhận), ô lọc.
- Khung "Nhật ký trực tiếp": nền tối, font đơn cách, màu theo mức INFO/WARN/ERROR, lọc theo mức, tạm dừng cuộn, sao chép, xóa màn hình.

### 5.2 Các mục còn lại
| Mục | Nội dung |
|---|---|
| Kết nối | Bảng đầy đủ, lọc, ngắt kết nối |
| Người dùng | Danh sách, khóa/mở khóa tài khoản |
| Nhóm | Danh sách, số thành viên, số tin |
| Nhật ký | Toàn màn hình, lọc theo mức |
| Cấu hình | Giá trị `server.properties` (chỉ đọc), nút mở thư mục cấu hình |
| Sao lưu | Sao lưu ngay, danh sách bản gần nhất (không có khôi phục) |

Mục nào chưa đủ dữ liệu dùng trạng thái rỗng, không hiển thị số liệu giả.

### 5.3 Chạy có và không giao diện
- Server **phải chạy được không có màn hình** (VPS Linux). Tham số `--headless` chạy console; `--gui` mở bảng điều khiển. Mặc định chỉ mở GUI khi môi trường không phải headless.
- `deploy/studygroup.service` và script chạy trên Linux dùng `--headless`.

### 5.4 Quy tắc bảo mật của giao diện server
- Không hiển thị nội dung tin nhắn, mật khẩu hay token; nhật ký cũng không chứa chúng.
- Hành động quản trị (ngắt kết nối, khóa tài khoản, sao lưu, dừng/chạy) đi qua `AdminService` và cùng logic phiên của server, không thao tác trực tiếp lên socket từ giao diện; mỗi hành động ghi vào nhật ký kèm thời điểm.

## 6. Quy tắc kỹ thuật chung

- Mạng và truy cập DB chạy ở luồng nền; cập nhật giao diện qua `SwingUtilities.invokeLater`; không chặn EDT. View không gọi mạng trực tiếp (tách `controller`, `service`, `session`).
- Số liệu server lấy từ bộ đếm trong bộ nhớ, truy vấn DB tần suất thấp (5-10 giây) ở luồng nền; giao diện làm mới mỗi 1 giây bằng Timer. Bộ đệm nhật ký là vòng tối đa 2000 dòng.
- Danh sách tin dùng renderer hoặc giới hạn số tin trong bộ nhớ (tối đa 500), không tạo hàng nghìn component.
- Kích thước: tối thiểu 1000×640; lần mở đầu chọn theo vùng khả dụng của màn hình, không vượt quá và không bị thanh taskbar che ô nhập. Dùng được ở DPI 125% và 150%.
- Đóng cửa sổ phải dừng sạch luồng, Timer và socket.

## 7. Kiểm tra giao diện

1. Tiện ích `client/src/test/java/vn/edu/studygroup/client/UiPreview.java` render các màn: MainFrame (có dữ liệu, rỗng, mất kết nối, hộp thoại Tạo nhóm/Tham gia/Cài đặt nhóm) và ServerFrame (có dữ liệu, rỗng, đã dừng, xác nhận dừng), ở theme sáng và tối, kích thước 1000×640, 1280×720, 1600×900, DPI 1.0 và 1.5.
2. Chấm từng ảnh theo checklist: khớp bố cục thiết kế, căn lề theo lưới 8px, không cắt chữ, không bị che mép dưới, tương phản đủ, thứ bậc thị giác rõ (mắt nhìn vào đâu đầu tiên), icon và bo góc thống nhất, viền focus thấy được.
3. Sửa, chụp lại, lặp đến khi đạt; lưu ảnh cuối ở `docs/ui-reference/after/`.
4. Ghi rõ phần nào chỉ chấm qua ảnh chụp và chưa thử bằng chuột/bàn phím thật.

## 8. Phạm vi

Màn hình tài khoản giữ hai cột. Biểu mẫu căn giữa, rộng tối đa 640 px. Chỉ các trường nhập được cuộn để nút Đăng nhập và Tạo tài khoản luôn hiện. Khi thu nhỏ cửa sổ, hình minh họa tự thu theo chiều cao còn lại. Thay đổi giao diện không ảnh hưởng tới giao thức hay nghiệp vụ.
## 9. Ánh xạ triển khai và mở rộng

- Nguồn token thực: common/ui/theme/AppTheme.java. Ui.java, Dialogs.java và MetricCard.java là bộ component dùng chung; Icons.java tải SVG cục bộ ở common/src/main/resources/icons. ThemeManager của client và dashboard cùng cài DesktopStyles.
- Text nhấn dùng font plain; màu và khoảng trắng tạo thứ bậc. Các màu danger/success/warning bản sáng được làm đậm hơn mockup để đạt tương phản 4.5:1. WorkspaceTest kiểm tra các cặp chữ/nền quan trọng ở cả hai theme.
- Hành động chính dùng primary, hủy dùng secondary, phá hủy dùng danger. Nút cao tối thiểu 32 px. FlatLaf dùng `Component.focusWidth=1` và viền màu primary khi có focus. Hộp thoại dùng chung có nút mặc định và phím Esc.
- Khung client: top 42, rail 44, context khởi đầu 172 (tối thiểu 140), status 24, thành viên 164; cột thành viên tự ẩn khi bề rộng AppShell dưới 1100. MainFrame chọn kích thước theo vùng màn hình trừ taskbar.
- Tìm kiếm hiện tại lọc nhóm đang tham gia và gợi ý thành viên của nhóm đang mở. Không có tìm nội dung chat hay tài liệu.
- Client và dashboard lưu lựa chọn giao diện riêng. Màn hình tài khoản, nhóm và dashboard dùng cùng bảng màu.

### Thêm tab

Tạo lớp public có constructor không tham số implements vn.edu.studygroup.client.ui.workspace.WorkspaceTab. Khai báo id, title, icon và createView; nhận thay đổi nhóm qua onGroupChanged và dọn listener/worker trong close. Thêm tên class đầy đủ vào client/src/main/resources/META-INF/services/vn.edu.studygroup.client.ui.workspace.WorkspaceTab. ServiceLoader sẽ nạp; id trùng placeholder (files/calendar/tasks/notes/duel) thay tab giữ chỗ. AppShell tự dựng nút tab và nav, không cần sửa lớp khung. navigationOrder điều khiển thứ tự rail (Chat/Lịch/Việc/Tệp/Ghi chú/Duel), độc lập với thứ tự hàng tab. Không làm mạng hoặc DB trong createView/EDT.

### ServerFrame

Sidebar 180 px; nội dung padding 24, 4 metric card, vùng bảng/log kéo được. Khi cửa sổ thấp, bảng và nhật ký chia đều phần còn lại để cả hai vẫn dùng được. Dữ liệu tài khoản/nhóm đọc tối đa 1.000 dòng gần nhất mỗi 5 giây; không đưa email, hash, token hoặc nội dung tin vào dashboard. Sao lưu hiển thị 30 file mới nhất.

Tiện ích UiPreview chạy hai JVM với sun.java2d.uiScale=1 và 1.5. Bộ ảnh 120 trạng thái nằm trong after, đặt tên theo màn/theme/kích thước/DPI. Kích thước tên file là khung cửa sổ logic; ảnh render root pane trừ viền native, nhân DPI. Khi Windows giới hạn cửa sổ theo màn hình, tiện ích đặt lại kích thước root pane để render ngoài màn hình đúng khung yêu cầu. Đây là ảnh fixture của view thật, không phải ảnh desktop hoặc số liệu production. Checklist và giới hạn kiểm chứng ở UI_REDESIGN_VERIFICATION.md.

### Chọn đáp án trong Duel

Câu có một đáp án dùng nút chọn đơn. Câu có nhiều đáp án dùng ô đánh dấu và nhãn “Có nhiều đáp án đúng”. Sau khi nộp, màn hình xem lại đặt lựa chọn của người học và đáp án đúng cùng câu hỏi. Trong phòng Duel, đồng hồ và nút gửi luôn nằm ngoài vùng cuộn của câu hỏi.
