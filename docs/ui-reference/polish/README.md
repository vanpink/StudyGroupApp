# Ảnh kiểm chứng UI polish — 19/10/2026

102 ảnh cuối trong `after/`: 17 trạng thái × 2 theme × 3 cấu hình. Đã mở xem từng ảnh, gồm xem lại toàn bộ 42 ảnh dialog/offline sau khi sửa harness chụp.

Các kích thước là khung logic yêu cầu; PNG lấy root pane nên loại phần viền native Windows. Tỉ lệ 150% dùng `sun.java2d.uiScale=1.5`, không phải bằng chứng đã thử Windows Display Scale hoặc taskbar/đa màn hình thật. Ảnh được render từ view sản phẩm với dữ liệu mẫu cố định.

Auth được giữ nguyên và không nằm trong ma trận polish; dashboard được kiểm tra bằng DashboardFlowTest, không có bộ ảnh dashboard mới trong lượt này.

| Trạng thái | 1000×640 sáng 100% | 1000×640 tối 100% | 1280×720 sáng 100% | 1280×720 tối 100% | 1280×720 sáng 150% | 1280×720 tối 150% |
|---|---|---|---|---|---|---|
| Chưa chọn nhóm | [Xem](after/empty-light-1000x640-dpi1.0.png) | [Xem](after/empty-dark-1000x640-dpi1.0.png) | [Xem](after/empty-light-1280x720-dpi1.0.png) | [Xem](after/empty-dark-1280x720-dpi1.0.png) | [Xem](after/empty-light-1280x720-dpi1.5.png) | [Xem](after/empty-dark-1280x720-dpi1.5.png) |
| Chat có dữ liệu | [Xem](after/populated-light-1000x640-dpi1.0.png) | [Xem](after/populated-dark-1000x640-dpi1.0.png) | [Xem](after/populated-light-1280x720-dpi1.0.png) | [Xem](after/populated-dark-1280x720-dpi1.0.png) | [Xem](after/populated-light-1280x720-dpi1.5.png) | [Xem](after/populated-dark-1280x720-dpi1.5.png) |
| Mất kết nối | [Xem](after/offline-light-1000x640-dpi1.0.png) | [Xem](after/offline-dark-1000x640-dpi1.0.png) | [Xem](after/offline-light-1280x720-dpi1.0.png) | [Xem](after/offline-dark-1280x720-dpi1.0.png) | [Xem](after/offline-light-1280x720-dpi1.5.png) | [Xem](after/offline-dark-1280x720-dpi1.5.png) |
| Tạo nhóm | [Xem](after/create-light-1000x640-dpi1.0.png) | [Xem](after/create-dark-1000x640-dpi1.0.png) | [Xem](after/create-light-1280x720-dpi1.0.png) | [Xem](after/create-dark-1280x720-dpi1.0.png) | [Xem](after/create-light-1280x720-dpi1.5.png) | [Xem](after/create-dark-1280x720-dpi1.5.png) |
| Tham gia bằng mã | [Xem](after/join-light-1000x640-dpi1.0.png) | [Xem](after/join-dark-1000x640-dpi1.0.png) | [Xem](after/join-light-1280x720-dpi1.0.png) | [Xem](after/join-dark-1280x720-dpi1.0.png) | [Xem](after/join-light-1280x720-dpi1.5.png) | [Xem](after/join-dark-1280x720-dpi1.5.png) |
| Cài đặt nhóm | [Xem](after/settings-light-1000x640-dpi1.0.png) | [Xem](after/settings-dark-1000x640-dpi1.0.png) | [Xem](after/settings-light-1280x720-dpi1.0.png) | [Xem](after/settings-dark-1280x720-dpi1.0.png) | [Xem](after/settings-light-1280x720-dpi1.5.png) | [Xem](after/settings-dark-1280x720-dpi1.5.png) |
| Tệp có dữ liệu | [Xem](after/files-light-1000x640-dpi1.0.png) | [Xem](after/files-dark-1000x640-dpi1.0.png) | [Xem](after/files-light-1280x720-dpi1.0.png) | [Xem](after/files-dark-1280x720-dpi1.0.png) | [Xem](after/files-light-1280x720-dpi1.5.png) | [Xem](after/files-dark-1280x720-dpi1.5.png) |
| Tệp rỗng | [Xem](after/files-empty-light-1000x640-dpi1.0.png) | [Xem](after/files-empty-dark-1000x640-dpi1.0.png) | [Xem](after/files-empty-light-1280x720-dpi1.0.png) | [Xem](after/files-empty-dark-1280x720-dpi1.0.png) | [Xem](after/files-empty-light-1280x720-dpi1.5.png) | [Xem](after/files-empty-dark-1280x720-dpi1.5.png) |
| Lịch có dữ liệu | [Xem](after/calendar-light-1000x640-dpi1.0.png) | [Xem](after/calendar-dark-1000x640-dpi1.0.png) | [Xem](after/calendar-light-1280x720-dpi1.0.png) | [Xem](after/calendar-dark-1280x720-dpi1.0.png) | [Xem](after/calendar-light-1280x720-dpi1.5.png) | [Xem](after/calendar-dark-1280x720-dpi1.5.png) |
| Lịch rỗng | [Xem](after/calendar-empty-light-1000x640-dpi1.0.png) | [Xem](after/calendar-empty-dark-1000x640-dpi1.0.png) | [Xem](after/calendar-empty-light-1280x720-dpi1.0.png) | [Xem](after/calendar-empty-dark-1280x720-dpi1.0.png) | [Xem](after/calendar-empty-light-1280x720-dpi1.5.png) | [Xem](after/calendar-empty-dark-1280x720-dpi1.5.png) |
| Việc có dữ liệu | [Xem](after/tasks-light-1000x640-dpi1.0.png) | [Xem](after/tasks-dark-1000x640-dpi1.0.png) | [Xem](after/tasks-light-1280x720-dpi1.0.png) | [Xem](after/tasks-dark-1280x720-dpi1.0.png) | [Xem](after/tasks-light-1280x720-dpi1.5.png) | [Xem](after/tasks-dark-1280x720-dpi1.5.png) |
| Việc rỗng | [Xem](after/tasks-empty-light-1000x640-dpi1.0.png) | [Xem](after/tasks-empty-dark-1000x640-dpi1.0.png) | [Xem](after/tasks-empty-light-1280x720-dpi1.0.png) | [Xem](after/tasks-empty-dark-1280x720-dpi1.0.png) | [Xem](after/tasks-empty-light-1280x720-dpi1.5.png) | [Xem](after/tasks-empty-dark-1280x720-dpi1.5.png) |
| Ghi chú trung tính | [Xem](after/notes-light-1000x640-dpi1.0.png) | [Xem](after/notes-dark-1000x640-dpi1.0.png) | [Xem](after/notes-light-1280x720-dpi1.0.png) | [Xem](after/notes-dark-1280x720-dpi1.0.png) | [Xem](after/notes-light-1280x720-dpi1.5.png) | [Xem](after/notes-dark-1280x720-dpi1.5.png) |
| Duel trung tính | [Xem](after/duel-light-1000x640-dpi1.0.png) | [Xem](after/duel-dark-1000x640-dpi1.0.png) | [Xem](after/duel-light-1280x720-dpi1.0.png) | [Xem](after/duel-dark-1280x720-dpi1.0.png) | [Xem](after/duel-light-1280x720-dpi1.5.png) | [Xem](after/duel-dark-1280x720-dpi1.5.png) |
| Thông báo | [Xem](after/notifications-light-1000x640-dpi1.0.png) | [Xem](after/notifications-dark-1000x640-dpi1.0.png) | [Xem](after/notifications-light-1280x720-dpi1.0.png) | [Xem](after/notifications-dark-1280x720-dpi1.0.png) | [Xem](after/notifications-light-1280x720-dpi1.5.png) | [Xem](after/notifications-dark-1280x720-dpi1.5.png) |
| Form buổi học | [Xem](after/schedule-form-light-1000x640-dpi1.0.png) | [Xem](after/schedule-form-dark-1000x640-dpi1.0.png) | [Xem](after/schedule-form-light-1280x720-dpi1.0.png) | [Xem](after/schedule-form-dark-1280x720-dpi1.0.png) | [Xem](after/schedule-form-light-1280x720-dpi1.5.png) | [Xem](after/schedule-form-dark-1280x720-dpi1.5.png) |
| Form công việc | [Xem](after/task-form-light-1000x640-dpi1.0.png) | [Xem](after/task-form-dark-1000x640-dpi1.0.png) | [Xem](after/task-form-light-1280x720-dpi1.0.png) | [Xem](after/task-form-dark-1280x720-dpi1.0.png) | [Xem](after/task-form-light-1280x720-dpi1.5.png) | [Xem](after/task-form-dark-1280x720-dpi1.5.png) |

## Bằng chứng theo từng bước

- `before/`: ảnh trước đợt chuẩn hóa, giữ nguyên để so sánh.
- `step1/`: gợi ý thành viên xuống dòng và trạng thái các nút khi chưa chọn nhóm.
- `step2/`: gỡ tab/icon Điểm yếu, còn sáu mục điều hướng.
- `step3/`: theme/token và trình bày sau chuẩn hóa.
- `after/`: ảnh cuối có dọn nội dung, trạng thái offline, tab GĐ5 và dialog.

Nhận xét: gợi ý thành viên không còn dấu ba chấm; nút Cài đặt nhóm disabled khi chưa chọn nhóm/offline; composer và nút cuối dialog không bị cắt ở các khung trên. Tên dài trong sidebar/bảng dùng tooltip. Ở khung nhỏ, ô mô tả/ghi chú trong form lịch và việc có vùng nhìn thấp, cuộn để đọc nhiều dòng. Cần thử nhập liệu thực tế theo checklist trong [UI_POLISH_VERIFICATION.md](../../UI_POLISH_VERIFICATION.md).
