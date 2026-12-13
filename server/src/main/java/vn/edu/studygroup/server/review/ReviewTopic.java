package vn.edu.studygroup.server.review;

import java.util.List;

/** Original Vietnamese study material for the local review dataset. */
public record ReviewTopic(String name, String subject, String quizTitle, List<Card> cards) {
    public record Card(String topic, String question, String answer, String reasoning) {}

    public static List<ReviewTopic> courses() {
        return List.of(
            new ReviewTopic("Khảo sát hàm số", "Toán 12", "Hàm số và đạo hàm 1", List.of(
                new Card("Đạo hàm", "Với f(x) = x³ − 3x, đạo hàm bằng 0 ở đâu?", "Ở x = −1 và x = 1.", "Ta có f′(x) = 3(x² − 1). Bảng dấu là dương, âm, dương."),
                new Card("Tiếp tuyến", "Tiếp tuyến của y = x² tại x = 2 có phương trình nào?", "y = 4x − 4.", "Dùng điểm (2, 4) và hệ số góc f′(2) = 4."),
                new Card("Giá trị nhỏ nhất", "Giá trị nhỏ nhất của x² − 4x + 7 là bao nhiêu?", "Bằng 3 khi x = 2.", "Viết biểu thức thành (x − 2)² + 3."),
                new Card("Tiệm cận", "Đồ thị (2x + 1)/(x − 1) có tiệm cận ngang nào?", "Đường thẳng y = 2.", "Viết hàm thành 2 + 3/(x − 1) rồi xét khi |x| tăng."))),
            new ReviewTopic("Xác suất", "Toán 12", "Xác suất", List.of(
                new Card("Không gian mẫu", "Gieo hai xúc xắc cân đối. Có bao nhiêu cặp kết quả?", "Có 36 cặp có thứ tự.", "Xúc xắc thứ nhất có 6 kết quả, mỗi kết quả đi cùng 6 kết quả ở xúc xắc thứ hai."),
                new Card("Biến cố đối", "Xác suất có ít nhất một mặt ngửa sau ba lần tung đồng xu cân đối?", "Bằng 7/8.", "Biến cố đối là ba lần đều sấp, xác suất 1/8 nếu các lần tung độc lập."),
                new Card("Lấy mẫu", "Hộp có 3 bi đỏ và 2 bi xanh. Rút liên tiếp hai bi không hoàn lại, xác suất cả hai đỏ?", "Bằng 3/10.", "Lần hai chỉ còn 2 bi đỏ trong 4 bi nếu lần đầu đã rút đỏ."),
                new Card("Kỳ vọng", "Số lần ra mặt sáu kỳ vọng khi gieo xúc xắc cân đối 12 lần?", "Bằng 2.", "Cộng kỳ vọng của 12 biến chỉ báo, mỗi biến có kỳ vọng 1/6."))),
            new ReviewTopic("Di truyền Mendel", "Sinh học 12", "Quy luật Mendel", List.of(
                new Card("Phân li", "Phép lai Aa × Aa cho tỉ lệ kiểu gene nào?", "1 AA : 2 Aa : 1 aa.", "Mỗi bên cho giao tử A hoặc a với xác suất bằng nhau."),
                new Card("Lai phân tích", "Khi trội hoàn toàn, làm thế nào phân biệt AA với Aa qua phép lai?", "Lai với cá thể aa rồi xét đời con.", "Sự xuất hiện của kiểu hình lặn cho biết bố hoặc mẹ mang allele a."),
                new Card("Trội không hoàn toàn", "Vì sao có thể gặp ba kiểu hình trong phép lai hai cá thể dị hợp?", "Kiểu hình dị hợp khác cả hai kiểu hình đồng hợp.", "Phân biệt quy luật phân li của allele với cách biểu hiện của kiểu gene."),
                new Card("Xác suất kiểu hình", "Trong phép lai Aa × Aa với trội hoàn toàn, xác suất một con mang kiểu hình trội?", "Bằng 3/4.", "Cộng xác suất của hai kiểu gene AA và Aa."))),
            new ReviewTopic("Sinh thái quần thể", "Sinh học 12", "Quần thể và sinh thái", List.of(
                new Card("Mật độ", "Một ô 50 m² có 100 cây con. Mật độ quan sát là bao nhiêu?", "2 cây/m².", "Mật độ bằng số cá thể chia diện tích khảo sát."),
                new Card("Biến động", "Quần thể có 80 cá thể, sinh 12, chết 5, không di cư. Cuối kỳ còn bao nhiêu?", "87 cá thể.", "Cân bằng số lượng theo sinh, tử, nhập cư và xuất cư."),
                new Card("Sức chứa", "Vì sao tốc độ tăng của quần thể có thể chậm khi mật độ cao?", "Nguồn sống trở nên giới hạn.", "Thức ăn, không gian và cạnh tranh ảnh hưởng đến sinh sản và sống sót."),
                new Card("Phân bố", "Một loài cây mọc tập trung gần nguồn nước. Đây là kiểu phân bố nào?", "Phân bố theo nhóm.", "Điều kiện sống phân bố không đều có thể tạo ra các cụm cá thể."))),
            new ReviewTopic("Carbohydrate", "Hóa học 12", "Carbohydrate", List.of(
                new Card("Phân loại", "Glucose thuộc nhóm carbohydrate nào?", "Monosaccharide.", "Glucose là một đơn vị đường đơn."),
                new Card("Đường đôi", "Thủy phân hoàn toàn saccharose cho các monosaccharide nào?", "Glucose và fructose.", "Mỗi phân tử saccharose chứa một gốc của mỗi loại đường."),
                new Card("Tinh bột", "Đơn vị cấu tạo của tinh bột là gì?", "Các gốc α-glucose.", "Amylose và amylopectin khác nhau về cấu trúc mạch."),
                new Card("Cellulose", "Vì sao cellulose và tinh bột có tính chất khác nhau?", "Kiểu liên kết giữa các gốc glucose khác nhau.", "Cellulose có liên kết β-1,4, tạo cấu trúc mạch khác với tinh bột."))),
            new ReviewTopic("Vật liệu polymer", "Hóa học 12", "Polymer và vật liệu", List.of(
                new Card("Mắt xích", "Mắt xích của polyethylene là gì?", "−CH₂−CH₂−.", "Chiều dài mạch tăng khi nhiều đơn vị ethylene kết hợp."),
                new Card("Nhiệt dẻo", "Dấu hiệu phân biệt vật liệu nhiệt dẻo là gì?", "Có thể mềm khi gia nhiệt và cứng lại khi nguội.", "Đặc tính này cho phép nhiều loại nhựa nhiệt dẻo được tạo hình lại."),
                new Card("Nguồn gốc", "Cellulose là polymer thiên nhiên hay tổng hợp?", "Polymer thiên nhiên.", "Cellulose có trong thành tế bào thực vật."),
                new Card("Phân loại vật liệu", "Tại sao cần phân loại nhựa trước khi tái chế?", "Mỗi loại nhựa có tính chất và nhiệt độ gia công khác nhau.", "Pha lẫn các vật liệu không tương thích có thể làm giảm chất lượng sản phẩm.")))
        );
    }
}
