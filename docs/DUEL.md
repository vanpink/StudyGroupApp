# Duel: kho đề và đấu trắc nghiệm

## Cấu trúc phần Duel

```text
common/src/main/java/vn/edu/studygroup/common/
├── dto/DuelData.java                         # request/response records
└── protocol/message/MessageType.java          # các type QUIZ_* và DUEL_*

server/src/main/java/vn/edu/studygroup/server/
├── dispatcher/MessageDispatcher.java         # đăng ký các route Duel
├── handler/DuelHandler.java                  # parse request, gọi service, đóng gói response
├── service/DuelService.java                  # phân quyền, kiểm tra đề, clock và tính điểm
├── repository/DuelRepository.java            # ranh giới transaction
└── repository/impl/
    ├── DuelMigration.java                    # schema version 6
    ├── DuelSeedMigration.java                 # nạp kho đề lớp 12 idempotent
    └── JdbcDuelRepository.java                # SQL parameterized, SQLite

client/src/main/java/vn/edu/studygroup/client/
├── service/QuizFileParser.java                # parser TXT/CSV/JSON
├── service/DuelClientService.java             # API TCP có validation response
└── ui/
    ├── workspace/DuelTab.java                 # ServiceLoader provider/controller
    ├── controller/PracticeSession.java         # lựa chọn và vị trí câu trong lượt cá nhân
    └── view/
        ├── DuelPanel.java                     # kho đề, phòng, câu hỏi, leaderboard
        ├── PracticePanel.java                 # làm bài cá nhân và kết quả
        └── QuizBuilderDialog.java              # metadata và trình soạn câu hỏi
```

## Kho đề lớp 12 tích hợp sẵn

Khi tài khoản đầu tiên mở kho đề chung, server nạp idempotent 30 bộ đề mẫu: 10 Toán 12, 10 Sinh học 12 và 10 Hóa học 12. Mỗi bộ có ít nhất 11 câu. Dữ liệu nằm tại `server/src/main/resources/quiz-seeds/grade12.txt`; các lựa chọn nhiễu được lấy từ đáp án trong cùng bộ. Đáp án đúng chỉ lưu trong SQLite phía server. Chủ sở hữu nội bộ của bộ đề có mật khẩu ngẫu nhiên được băm; tài khoản này không đăng nhập được qua kiểm tra tên người dùng và được ẩn khỏi số liệu/danh sách quản trị.

## CSDL

Migration 6 chỉ thêm bảng, không sửa bảng cũ. SQLite vẫn chỉ được mở bởi server.

```mermaid
erDiagram
  users ||--o{ quiz_sets : creates
  study_groups ||--o{ quiz_sets : contains
  quiz_sets ||--|{ quiz_questions : has
  quiz_questions ||--|{ quiz_options : offers
  study_groups ||--o{ duel_rooms : hosts
  quiz_sets ||--o{ duel_rooms : selected_for
  users ||--o{ duel_rooms : creates
  duel_rooms ||--|{ duel_participants : includes
  users ||--o{ duel_participants : plays
  duel_participants ||--o{ duel_answers : submits
  quiz_questions ||--o{ duel_answers : answered
```

`quiz_sets` giữ metadata và phạm vi `GROUP_BANK` hoặc `PUBLIC_BANK`; constraint bảo đảm public không có `group_id`, đề nhóm bắt buộc có `group_id`. `quiz_questions` đánh số thứ tự, `quiz_options` chỉ cho A–D và giữ đáp án đúng ở server. `duel_rooms`, `duel_participants` và `duel_answers` là lịch sử dùng để tổng hợp điểm, số câu đúng, độ chính xác và số trận thắng. Đề đã dùng trong trận được giữ nguyên để bảo toàn lịch sử; server từ chối sửa/xóa đề đã dùng.

DDL tương ứng (được thực thi bởi `DuelMigration`):

```sql
CREATE TABLE quiz_sets (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  owner_id INTEGER NOT NULL REFERENCES users(id),
  group_id INTEGER REFERENCES study_groups(id) ON DELETE CASCADE,
  scope TEXT NOT NULL CHECK(scope IN ('GROUP_BANK','PUBLIC_BANK')),
  subject TEXT NOT NULL CHECK(length(subject) BETWEEN 1 AND 80),
  title TEXT NOT NULL CHECK(length(title) BETWEEN 1 AND 120),
  description TEXT NOT NULL CHECK(length(description)<=1000),
  created_at INTEGER NOT NULL,
  CHECK((scope='PUBLIC_BANK' AND group_id IS NULL) OR
        (scope='GROUP_BANK' AND group_id IS NOT NULL))
);
CREATE TABLE quiz_questions (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  quiz_id INTEGER NOT NULL REFERENCES quiz_sets(id) ON DELETE CASCADE,
  position INTEGER NOT NULL CHECK(position>=0),
  prompt TEXT NOT NULL CHECK(length(prompt) BETWEEN 1 AND 1000),
  UNIQUE(quiz_id,position)
);
CREATE TABLE quiz_options (
  question_id INTEGER NOT NULL REFERENCES quiz_questions(id) ON DELETE CASCADE,
  option_key TEXT NOT NULL CHECK(option_key IN ('A','B','C','D')),
  option_text TEXT NOT NULL CHECK(length(option_text) BETWEEN 1 AND 500),
  is_correct INTEGER NOT NULL CHECK(is_correct IN (0,1)),
  PRIMARY KEY(question_id,option_key)
);
CREATE TABLE duel_rooms (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  room_code TEXT NOT NULL UNIQUE,
  group_id INTEGER NOT NULL REFERENCES study_groups(id) ON DELETE CASCADE,
  quiz_id INTEGER NOT NULL REFERENCES quiz_sets(id),
  creator_id INTEGER NOT NULL REFERENCES users(id),
  status TEXT NOT NULL CHECK(status IN ('WAITING','RUNNING','FINISHED')),
  question_seconds INTEGER NOT NULL CHECK(question_seconds BETWEEN 15 AND 120),
  created_at INTEGER NOT NULL,
  started_at INTEGER,
  finished_at INTEGER
);
CREATE TABLE duel_participants (
  room_id INTEGER NOT NULL REFERENCES duel_rooms(id) ON DELETE CASCADE,
  user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  joined_at INTEGER NOT NULL,
  score INTEGER NOT NULL DEFAULT 0 CHECK(score>=0),
  correct_count INTEGER NOT NULL DEFAULT 0 CHECK(correct_count>=0),
  answered_count INTEGER NOT NULL DEFAULT 0 CHECK(answered_count>=0),
  finished_at INTEGER,
  PRIMARY KEY(room_id,user_id)
);
CREATE TABLE duel_answers (
  room_id INTEGER NOT NULL REFERENCES duel_rooms(id) ON DELETE CASCADE,
  user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  question_id INTEGER NOT NULL REFERENCES quiz_questions(id) ON DELETE CASCADE,
  selected_options TEXT NOT NULL,
  is_correct INTEGER NOT NULL CHECK(is_correct IN (0,1)),
  response_ms INTEGER NOT NULL CHECK(response_ms>=0),
  points INTEGER NOT NULL CHECK(points>=0),
  PRIMARY KEY(room_id,user_id,question_id)
);
```

Leaderboard không phải bảng nhân đôi dữ liệu; server tổng hợp `duel_participants` của các phòng kết thúc để trả về bảng xếp hạng nhóm.

## Parser

TXT là định dạng khuyến nghị. Mỗi câu gồm đúng các dòng `QUESTION:`, `A:`, `B:`, `C:`, `D:`, `ANS:`; để dòng trống giữa câu. File phải UTF-8, tối đa 2 MB và có từ 11 đến 100 câu. `ANS: A,C` biểu diễn câu nhiều đáp án.

```text
QUESTION: TCP có đặc tính nào?
A: Có thứ tự
B: Tin cậy
C: Giữ ranh giới từng lần write
D: Điều khiển luồng
ANS: A,B,D
```

CSV dùng header đúng thứ tự `QUESTION,A,B,C,D,ANS`; giá trị đáp án nhiều lựa chọn phải được quote theo CSV, ví dụ `"A,C"`. JSON có dạng `{ "questions": [{"question":"...","A":"...","B":"...","C":"...","D":"...","answers":["A","C"]}] }`. Có file mẫu hoàn chỉnh tại [quiz-basic.txt](samples/quiz-basic.txt).

## Luồng sử dụng

1. Đăng nhập, mở **Duel → Kho chung**. Chọn đề rồi bấm **Làm bài**, kể cả khi chưa chọn nhóm. Chọn một hoặc nhiều đáp án, dùng **Câu trước** và **Câu tiếp** để xem lại. Ở câu cuối, bấm **Câu chưa làm** nếu còn thiếu hoặc **Nộp bài** để xem số câu đúng và điểm trên 10. Bấm **Xem lại từng câu** để đối chiếu lựa chọn của mình với đáp án đúng, hoặc **Làm lại** để thử lần nữa. Bài cá nhân không giới hạn thời gian và không tính vào bảng xếp hạng.
2. Lọc theo kho, môn học hoặc từ khóa tên/mô tả; soạn đề hoặc nhập file. Builder báo lỗi từng câu và chặn lưu nếu chưa đủ 11.
3. Để đấu nhóm, chọn nhóm ở cột trái rồi mở **Duel → Kho riêng của nhóm**. Chọn đề của nhóm, bấm **Tạo phòng Duel** và chọn 15–120 giây/câu. Chia sẻ mã 6 ký tự cho thành viên cùng nhóm. Người tạo hoặc chủ nhóm bắt đầu khi có ít nhất hai người.
4. Client gửi lựa chọn, server đối chiếu đáp án và thời gian trên server rồi cập nhật tổng điểm. Màn hình nhóm nhận `DUEL_EVENT`; bảng xếp hạng chỉ gồm trận đã kết thúc. Khi trận kết thúc, mỗi người chơi có thể bấm **Xem lại bài**.

## Mã nguồn và kiểm tra

Code và test nằm trong `common`, `server`, `client` theo cây trên. Smoke tests dùng TCP thật kiểm tra kho riêng cho thành viên/người ngoài, tạo phòng, ẩn đáp án và điểm do server tính. Parser tests kiểm tra TXT/CSV/JSON, multi-answer, format sai và ngưỡng 11 câu. Chạy `mvn -B -ntp clean package` từ thư mục gốc.

Giới hạn hiện tại: phòng đấu gắn với nhóm; chưa có hàng đợi ghép đối thủ hay chế độ solo lưu thành tích riêng. Realtime dùng sự kiện báo thay đổi; trạng thái phòng/câu hỏi được tải lại bằng request TCP định kỳ. Chưa có báo cáo lịch sử từng trận hoặc thông báo Duel offline.
