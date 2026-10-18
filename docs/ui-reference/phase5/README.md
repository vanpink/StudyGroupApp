# Ảnh kiểm chứng ba tab GĐ5

Ngày 18/10/2026. UiPreview dùng MainFrame, provider ServiceLoader và view sản phẩm với dữ liệu mẫu xác định. 24 ảnh: 1280×720, sáng/tối, có dữ liệu/rỗng, JVM scale 100%/150%. Pixel ảnh phụ thuộc inset cửa sổ; 150% tăng raster tương ứng. Đây không phải ảnh chụp toàn desktop hay nghiệm thu DPI Windows vật lý.

Lượt cuối đã mở từng ảnh bằng công cụ xem ảnh; kết quả được chốt trong [PHASE5_VERIFICATION](../../PHASE5_VERIFICATION.md).

| Tab | Trạng thái | Sáng 100% | Tối 100% | Sáng 150% | Tối 150% |
|---|---|---|---|---|---|
| Tệp | Có dữ liệu | [Xem](files-populated-light-1280x720-dpi1.0.png) | [Xem](files-populated-dark-1280x720-dpi1.0.png) | [Xem](files-populated-light-1280x720-dpi1.5.png) | [Xem](files-populated-dark-1280x720-dpi1.5.png) |
| Tệp | Rỗng | [Xem](files-empty-light-1280x720-dpi1.0.png) | [Xem](files-empty-dark-1280x720-dpi1.0.png) | [Xem](files-empty-light-1280x720-dpi1.5.png) | [Xem](files-empty-dark-1280x720-dpi1.5.png) |
| Lịch | Có dữ liệu | [Xem](calendar-populated-light-1280x720-dpi1.0.png) | [Xem](calendar-populated-dark-1280x720-dpi1.0.png) | [Xem](calendar-populated-light-1280x720-dpi1.5.png) | [Xem](calendar-populated-dark-1280x720-dpi1.5.png) |
| Lịch | Rỗng | [Xem](calendar-empty-light-1280x720-dpi1.0.png) | [Xem](calendar-empty-dark-1280x720-dpi1.0.png) | [Xem](calendar-empty-light-1280x720-dpi1.5.png) | [Xem](calendar-empty-dark-1280x720-dpi1.5.png) |
| Việc | Có dữ liệu | [Xem](tasks-populated-light-1280x720-dpi1.0.png) | [Xem](tasks-populated-dark-1280x720-dpi1.0.png) | [Xem](tasks-populated-light-1280x720-dpi1.5.png) | [Xem](tasks-populated-dark-1280x720-dpi1.5.png) |
| Việc | Rỗng | [Xem](tasks-empty-light-1280x720-dpi1.0.png) | [Xem](tasks-empty-dark-1280x720-dpi1.0.png) | [Xem](tasks-empty-light-1280x720-dpi1.5.png) | [Xem](tasks-empty-dark-1280x720-dpi1.5.png) |

## Tái tạo

Chạy full build trước, đặt JAVA_HOME là JDK 17+. Tại thư mục gốc, PowerShell:

```powershell
java '-Dsun.java2d.uiScale=1' -cp 'client/target/test-classes;client/target/client.jar;server/target/server.jar' vn.edu.studygroup.client.UiPreview docs/ui-reference/phase5 1.0 phase5
java '-Dsun.java2d.uiScale=1.5' -cp 'client/target/test-classes;client/target/client.jar;server/target/server.jar' vn.edu.studygroup.client.UiPreview docs/ui-reference/phase5 1.5 phase5
```

Cần display (hoặc display ảo). Tiện ích mở/đóng JFrame, không kết nối server, không tạo dữ liệu runtime. Lần render 100%/150% chạy trong JVM riêng để FlatLaf nhận scale đúng. UiPreview cũ vẫn giữ chế độ render 120 ảnh đợt trước khi không truyền đối số phase5.

Ở 1280×720: đã xem header, bộ lọc, cột bảng, nút ở đáy, nội dung rỗng, badge và nhãn quá hạn. Nhãn/tên dài có thể rút gọn theo bề rộng cột và có tooltip; người dùng vẫn cần thử chuột, bàn phím, resize và nhiều màn hình.
