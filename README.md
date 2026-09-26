# StudyGroupApp

Ứng dụng kết nối học nhóm và hỗ trợ học tập cho sinh viên, theo mô hình **Client–Server**, giao tiếp bằng **TCP Socket trên TCP/IP**.

**Trạng thái:** đã dựng cây thư mục, cấu hình Maven và tài liệu thiết kế. Chưa triển khai giao diện, kết nối socket, cơ sở dữ liệu hay chức năng nghiệp vụ. Các chức năng trong `docs/FEATURE_PROPOSALS.md` đang chờ duyệt.

## Công nghệ nền

- Java 17 trở lên; biên dịch với mức tương thích Java 17.
- `java.net.Socket` ở Client và `java.net.ServerSocket` ở Server.
- Java Swing/AWT cho cả hai giao diện desktop. Bộ khung chưa thêm thư viện giao diện ngoài.
- Maven multi-module để quản lý build và phụ thuộc; Maven là công cụ build, không phải framework chạy ứng dụng.
- Chưa chọn cơ sở dữ liệu hoặc thư viện mã hóa bản tin. Tách sẵn repository và codec để bổ sung sau.

## Cây thư mục

```text
StudyGroupApp/
├── pom.xml                         # Build cha, quản lý ba module
├── README.md
├── .gitignore
├── common/                         # Hợp đồng dùng chung giữa Client và Server
│   ├── pom.xml
│   └── src/
│       ├── main/java/vn/edu/studygroup/common/
│       │   ├── protocol/
│       │   │   ├── message/        # Envelope, request, response, event
│       │   │   └── codec/          # Đóng/tách frame và mã hóa bản tin
│       │   ├── dto/                # Dữ liệu trao đổi; không phải entity lưu trữ
│       │   └── error/              # Mã lỗi dùng chung
│       └── test/java/vn/edu/studygroup/common/
├── server/                         # Tiến trình Server độc lập
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/vn/edu/studygroup/server/
│       │   │   ├── bootstrap/      # Điểm chạy và khởi tạo thành phần Server
│       │   │   ├── config/         # Đọc, kiểm tra cấu hình Server
│       │   │   ├── network/        # Lắng nghe TCP, đọc/ghi kết nối
│       │   │   ├── session/        # Phiên kết nối và người dùng đăng nhập
│       │   │   ├── dispatcher/     # Chuyển bản tin tới handler tương ứng
│       │   │   ├── handler/        # Nhận request, gọi nghiệp vụ, trả response
│       │   │   ├── service/        # Nghiệp vụ và phân quyền phía Server
│       │   │   ├── domain/         # Entity nội bộ Server
│       │   │   ├── repository/     # Hợp đồng truy cập dữ liệu
│       │   │   │   └── impl/       # Cài đặt lưu trữ sau khi chọn giải pháp
│       │   │   └── ui/
│       │   │       ├── view/       # Dashboard quản trị Server
│       │   │       ├── controller/ # Điều khiển thao tác quản trị
│       │   │       ├── component/  # Thành phần giao diện tái sử dụng
│       │   │       └── theme/      # Màu, font, khoảng cách giao diện Server
│       │   └── resources/
│       │       ├── server.properties
│       │       └── icons/
│       └── test/java/vn/edu/studygroup/server/
├── client/                         # Tiến trình Client; có thể mở nhiều bản
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/vn/edu/studygroup/client/
│       │   │   ├── bootstrap/      # Điểm chạy và khởi tạo thành phần Client
│       │   │   ├── config/         # Đọc, kiểm tra cấu hình Client
│       │   │   ├── network/        # Kết nối TCP, gửi/nhận và ghép requestId
│       │   │   ├── session/        # Trạng thái phiên cục bộ
│       │   │   ├── service/        # Các lời gọi chức năng tới Server
│       │   │   └── ui/
│       │   │       ├── view/       # Các màn hình dành cho sinh viên
│       │   │       ├── controller/ # Nhận thao tác UI và gọi client service
│       │   │       ├── component/  # Thành phần giao diện tái sử dụng
│       │   │       └── theme/      # Màu, font, khoảng cách giao diện Client
│       │   └── resources/
│       │       ├── client.properties
│       │       └── icons/
│       └── test/java/vn/edu/studygroup/client/
├── docs/
│   ├── ARCHITECTURE.md             # Ranh giới module, luồng dữ liệu, mở rộng
│   ├── PROTOCOL.md                 # Dự thảo giao thức ứng dụng trên TCP
│   ├── FEATURE_PROPOSALS.md        # Gợi ý chức năng để duyệt
│   └── UI_DIRECTION.md             # Định hướng thiết kế hai giao diện Swing
└── tests/
    └── integration/                # Kiểm thử nhiều Client với Server sau này
        └── README.md
```

Các thư mục chưa có mã nguồn được giữ bằng `.gitkeep`. Các tệp `package-info.java` chỉ mô tả trách nhiệm module. Thư mục `src/`, tệp `StudyGroupApp.iml` và `.idea/` có sẵn của IntelliJ được giữ nguyên; mã mẫu `src/Main.java` không thuộc build Maven mới.

## Mở và kiểm tra bộ khung

1. Mở `pom.xml` ở thư mục gốc bằng IntelliJ IDEA, chọn mở/import dưới dạng Maven project. Nếu mở dự án cũ, dùng **Add as Maven Project** cho POM gốc và tải lại các Maven project.
2. Chọn Project SDK và Maven runner JDK từ 17 trở lên. JDK 23 đã có trong cấu hình IntelliJ hiện tại cũng dùng được.
3. Chạy `mvn -version` để kiểm tra JDK của Maven; `java` trên PATH có thể đang trỏ tới JDK khác.
4. Chạy `mvn compile` tại thư mục gốc để kiểm tra cấu hình ba module.

Chưa có `ClientApplication` hay `ServerApplication` để chạy. Các entry point sẽ được tạo ở `bootstrap/` khi triển khai bước kết nối TCP đầu tiên. Cấu hình `.properties` hiện là giá trị dự kiến, chưa được chương trình đọc.

## Quy tắc phụ thuộc

```text
client ──phụ thuộc──► common ◄──phụ thuộc── server
client ────────── TCP/IP qua socket ──────► server
```

Client không phụ thuộc mã nguồn Server và không truy cập trực tiếp dữ liệu lưu trữ. `common` không phụ thuộc hai module còn lại và không chứa giao diện. Server làm chủ nghiệp vụ, phân quyền và dữ liệu.

Xem [kiến trúc và cách thêm chức năng](docs/ARCHITECTURE.md), [giao thức TCP](docs/PROTOCOL.md) và [danh sách chức năng chờ duyệt](docs/FEATURE_PROPOSALS.md).
