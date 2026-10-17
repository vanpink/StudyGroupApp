# Kiểm thử giai đoạn 1–2

> Bản ghi lịch sử GĐ1–2 được giữ lại khi chốt repo. Các lệnh client HELLO/PING dưới đây không phải cách chạy client hiện tại. Xem [hướng dẫn hiện tại](../../README.md), [kiểm chứng GĐ3–4](../../docs/PHASE3_4_VERIFICATION.md) và [kiểm chứng UI](../../docs/UI_REDESIGN_VERIFICATION.md).

Chạy `mvn clean package` bằng JDK 17+. JUnit chạy tự động trong common và server; báo cáo tại `common/target/surefire-reports` và `server/target/surefire-reports`.

- MessageCodecTest: encode/decode Unicode, giới hạn byte chính xác, header quá lớn, frame thiếu byte, nhiều frame nối tiếp, đọc từng byte, JSON/UTF-8/envelope hỏng.
- ChatServerTest: nhiều client HELLO/PING, version sai, bắt buộc handshake, lỗi phục hồi được, frame lỗi, timeout, PING gia hạn phiên, giới hạn worker và giải phóng socket/pool/cổng khi dừng.
- DatabaseTest: migration mới/cũ, tính idempotent, rollback khi lỗi, schema tương lai, giữ dữ liệu và kiểm tra JDBC với nội dung Unicode/SQL.
- ServerConfigTest: override, đường dẫn tương đối, thiếu file và giá trị sai.

Các test TCP dùng loopback và cổng ngẫu nhiên; DB dùng @TempDir, không sửa runtime/data/studygroup.db.

Thử thủ công sau build:

1. Terminal A: `.\run-server.cmd` (đợi Listening).
2. Terminal B: `.\run-client.cmd 127.0.0.1 5050 5 1000`.
3. Kiểm tra HELLO_OK và 5 PONG; có thể mở nhiều terminal client cùng lúc.
4. Kiểm tra runtime/logs/server.log và runtime/data/studygroup.db.
5. Ctrl+C server; xác nhận dòng Server stopped. Khởi động lại cùng config để dùng lại DB.

Script .cmd tự build với -DskipTests, nên cần chạy mvn clean package trước khi báo kiểm thử đạt. Giao diện và các lệnh text cũ không nằm trong kiểm thử giao thức v1.
