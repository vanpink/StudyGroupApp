# Dữ liệu review StudyGroupApp

Đây là bộ dữ liệu luyện tập bằng tiếng Việt. Danh tính, hội thoại và kết quả thi đều được mô phỏng. Các bản ghi nằm trong SQLite và tài liệu tải về có nội dung UTF-8. Server review chỉ lắng nghe ở 127.0.0.1, mặc định trên cổng 15050.

## Mở bộ review độc lập trên Windows

Tại thư mục gốc của dự án, dùng JDK 17 trở lên. Nếu vừa lấy mã nguồn, chạy `mvn -B -ntp clean package` trước khi mở ứng dụng.

1. Trong PowerShell, chạy `.\run-review.cmd server`. Lần đầu ở máy mới, lệnh hỏi mật khẩu cho hai tài khoản review rồi tạo dữ liệu. Các lần sau mở lại cùng bộ dữ liệu, kể cả những chỉnh sửa đã thực hiện trong buổi review.
2. Mở PowerShell thứ hai tại thư mục dự án và chạy `.\run-review.cmd client`.
3. Đăng nhập `review_owner` hoặc `review_member` bằng mật khẩu của lần tạo dữ liệu. Mở **Khảo sát hàm số · N01** để xem một nhóm mà tài khoản thứ nhất làm chủ và tài khoản thứ hai là thành viên.

Thư mục `runtime/review` giữ cơ sở dữ liệu, các tệp, cấu hình và nhật ký riêng. Client lưu phiên ở `runtime/review/client-home`. Có thể chạy song song với server chính. Nếu cổng review đã được sử dụng, chọn cùng một cổng trống trong hai tệp `runtime/review/server.properties` và `runtime/review/client.properties`.

## Nội dung và đường đi trên giao diện

| Màn hình | Dữ liệu lúc mới tạo | Thao tác nên thử |
|---|---|---|
| Nhóm và thành viên | 96 người học giả lập, 18 nhóm, mỗi nhóm 18 người. Hai tài khoản review có mặt trong mọi nhóm | Chuyển giữa nhóm mình sở hữu và nhóm mình tham gia |
| Chat | 1.152 tin nhóm, 144 tin riêng | Cuộn lên để tải trang cũ. Chuyển sang một cuộc trò chuyện riêng |
| Lịch | 432 buổi học có địa điểm, giờ bắt đầu, giờ kết thúc và ghi chú | Mở tuần tạo bộ dữ liệu. Chọn một buổi và bấm **Sửa** để đọc phần chuẩn bị và gợi ý thảo luận |
| Việc | 432 việc với ba trạng thái, phân công và hạn tương đối theo ngày tạo bộ dữ liệu | Lọc theo người phụ trách. Tìm việc quá hạn và thử **Xem thêm** |
| Tệp và ghi chú | 432 tệp thật, gồm 72 tệp ghi chú và các phiếu bài tập, lời giải, biên bản, thẻ tự kiểm tra, đề cương | Mở **Tệp**, bấm **Xem thêm**, tải một tệp có tên bắt đầu bằng **Ghi chú** và mở bằng trình đọc UTF-8 |
| Duel | 30 đề chung để luyện tập và 54 trận đã kết thúc. Dữ liệu tạo mới có thêm 1 đề riêng mỗi nhóm | Chọn **Kho chung → Làm bài** hoặc **Kho riêng của nhóm → Tạo phòng Duel**. Nếu dùng bộ dữ liệu cũ, hãy soạn hoặc nhập đề riêng cho nhóm trước. Lịch sử xếp hạng cũ được giữ nguyên |
| Thông báo | Server tạo thông báo từ thao tác giao việc, thêm buổi học, chia sẻ tài liệu | Mở biểu tượng chuông, đọc một thông báo rồi đăng nhập lại |

Tab **Ghi chú** hiển thị ghi chú buổi học theo nhóm và tháng. Có thể sửa nội dung tại **Lịch** và tải tài liệu tại **Tệp**. Lịch và deadline được neo vào tuần tạo dữ liệu. Khi xem lại sau nhiều tuần, chọn lại ngày tương ứng trong tab Lịch.

## Tạo thêm một bộ dữ liệu độc lập

Công cụ tạo dữ liệu yêu cầu một thư mục **chưa tồn tại**. Nếu bị ngắt giữa chừng, dữ liệu dở nằm trong thư mục vừa tạo. Tệp `server.properties` chỉ xuất hiện sau khi tạo thành công. Có thể thử lại với tên thư mục mới để giữ nguyên dữ liệu trước đó.

```powershell
java -cp server/target/server.jar vn.edu.studygroup.server.review.ReviewWorkspace runtime/review-02
java -jar server/target/server.jar --gui --config runtime/review-02/server.properties
```

Mở client ở terminal khác.

```powershell
java "-Duser.home=$PWD/runtime/review-02/client-home" -jar client/target/client.jar --config runtime/review-02/client.properties
```

Để tạo tự động, công cụ cũng nhận mật khẩu qua biến môi trường `STUDYGROUP_REVIEW_PASSWORD`. Công cụ chỉ ghi dấu băm mật khẩu trong SQLite. Hai tài khoản review dùng chung mật khẩu vừa chọn. Các hồ sơ còn lại dùng mật khẩu sinh ngẫu nhiên.

## Kiểm tra bằng TCP

Sau khi đóng server review, chạy lệnh dưới đây với JDK 17 và biến môi trường mật khẩu của bộ dữ liệu. Chương trình mở server localhost trên một cổng tạm, dùng client của ứng dụng đăng nhập cả hai tài khoản, đọc dữ liệu theo trang, xác minh một bản tải xuống cho mỗi nhóm và truy vấn bảng xếp hạng. Chạy trên bộ dữ liệu mới, trước khi người dùng thêm hay xóa bản ghi.

```powershell
java -cp "client/target/test-classes;client/target/client.jar;server/target/server.jar" vn.edu.studygroup.client.ReviewDataCheck runtime/review
```
