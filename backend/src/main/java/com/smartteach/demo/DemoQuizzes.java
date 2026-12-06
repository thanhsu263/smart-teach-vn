package com.smartteach.demo;

import com.smartteach.quiz.dto.OptionRequest;
import com.smartteach.quiz.dto.QuestionRequest;
import com.smartteach.quiz.dto.QuizRequest;
import com.smartteach.quiz.entity.QuestionKind;
import java.util.ArrayList;
import java.util.List;

/** The demo teacher's quizzes: one per subject, written like a real 15-minute check. */
final class DemoQuizzes {

    private DemoQuizzes() {
    }

    static QuizRequest geography() {
        return tagged(List.of("địa lý", "lớp 10"), "Địa lý Việt Nam – Bài 1", List.of(
                single("Thủ đô của Việt Nam là thành phố nào?", 0, "Hà Nội", "TP. Hồ Chí Minh", "Đà Nẵng", "Huế"),
                trueFalse("Việt Nam có đường bờ biển dài hơn 3.000 km.", true),
                multi("Những tỉnh, thành phố nào giáp biển?", List.of(0, 2, 3),
                        "Đà Nẵng", "Lai Châu", "Khánh Hoà", "Quảng Ninh", "Cao Bằng"),
                text("Sông dài nhất chảy qua Việt Nam là sông gì?", "Mê Kông", "Mekong", "Cửu Long"),
                single("Đỉnh núi cao nhất Việt Nam là?", 0, "Fansipan", "Bạch Mã", "Bà Đen", "Ngọc Linh")));
    }

    static QuizRequest history() {
        return tagged(List.of("lịch sử", "lớp 11"), "Lịch sử 11 – Kiểm tra 15 phút", List.of(
                single("Cách mạng tháng Tám thành công vào năm nào?", 2, "1930", "1941", "1945", "1954"),
                trueFalse("Chiến dịch Điện Biên Phủ kết thúc vào năm 1954.", true),
                text("Ai đọc bản Tuyên ngôn Độc lập ngày 2/9/1945?", "Hồ Chí Minh", "Bác Hồ"),
                multi("Những sự kiện nào diễn ra trong thế kỷ XX?", List.of(0, 2),
                        "Cách mạng tháng Tám", "Chiến thắng Bạch Đằng năm 938", "Giải phóng miền Nam",
                        "Khởi nghĩa Hai Bà Trưng")));
    }

    static QuizRequest math() {
        return tagged(List.of("toán", "lớp 10"), "Toán 10 – Mệnh đề", List.of(
                trueFalse("“Số 2 là số nguyên tố” là một mệnh đề đúng.", true),
                single("Phủ định của mệnh đề “x > 3” là?", 0, "x ≤ 3", "x < 3", "x ≥ 3", "x = 3"),
                text("2 mũ 5 bằng bao nhiêu?", "32"),
                single("Câu nào sau đây là mệnh đề?", 1, "Hôm nay trời đẹp quá!", "7 là số chẵn.",
                        "Bạn có khoẻ không?", "x + 1 = 5"),
                trueFalse("Mệnh đề “∀x ∈ ℝ, x² ≥ 0” là mệnh đề đúng.", true),
                multi("Những số nào là số nguyên tố?", List.of(0, 2, 3), "2", "9", "13", "17", "21")));
    }

    static QuizRequest python() {
        return tagged(List.of("tin học", "lớp 11"), "Tin học 11 – Python cơ bản", List.of(
                single("Hàm nào in dữ liệu ra màn hình?", 0, "print()", "input()", "len()", "type()"),
                single("Kết quả của biểu thức 7 // 2 là?", 1, "3.5", "3", "4", "1"),
                trueFalse("Một list trong Python có thể chứa phần tử thuộc nhiều kiểu khác nhau.", true),
                text("Từ khoá nào dùng để định nghĩa hàm?", "def"),
                multi("Những kiểu nào là kiểu dữ liệu có sẵn của Python?", List.of(0, 1, 3),
                        "int", "str", "char", "float"),
                single("range(1, 5) tạo ra bao nhiêu số?", 1, "5", "4", "6", "3")));
    }

    static QuizRequest physics() {
        return tagged(List.of("vật lý", "lớp 10"), "Vật lý 10 – Chuyển động thẳng", List.of(
                single("Đơn vị của vận tốc trong hệ SI là?", 0, "m/s", "km/h", "m/s²", "N"),
                trueFalse("Trong chuyển động thẳng đều, vận tốc không đổi.", true),
                single("Xe đi 120 km trong 2 giờ. Tốc độ trung bình của xe là?", 2,
                        "240 km/h", "40 km/h", "60 km/h", "100 km/h"),
                text("Gia tốc rơi tự do gần mặt đất lấy gần đúng bằng bao nhiêu m/s²?", "9,8", "9.8", "10"),
                trueFalse("Vật rơi tự do bắt đầu chuyển động với vận tốc ban đầu khác 0.", false),
                multi("Những đại lượng nào là đại lượng vectơ?", List.of(0, 2),
                        "Vận tốc", "Thời gian", "Gia tốc", "Quãng đường")));
    }

    static QuizRequest chemistry() {
        return tagged(List.of("hoá học", "lớp 10"), "Hoá học 10 – Nguyên tử", List.of(
                single("Hạt nào mang điện tích âm?", 0, "Electron", "Proton", "Neutron", "Hạt nhân"),
                single("Nguyên tố có số hiệu nguyên tử Z = 11 là?", 2, "Mg", "Ne", "Na", "K"),
                trueFalse("Khối lượng nguyên tử tập trung chủ yếu ở hạt nhân.", true),
                text("Kí hiệu hoá học của sắt là gì?", "Fe"),
                multi("Những hạt nào nằm trong hạt nhân?", List.of(0, 1), "Proton", "Neutron", "Electron"),
                single("Lớp electron thứ nhất chứa tối đa bao nhiêu electron?", 0, "2", "8", "18", "32")));
    }

    static QuizRequest biology() {
        return tagged(List.of("sinh học", "lớp 10"), "Sinh học 10 – Tế bào", List.of(
                single("Bào quan nào tổng hợp protein?", 1, "Ti thể", "Ribosome", "Lục lạp", "Không bào"),
                trueFalse("Tế bào nhân sơ chưa có màng nhân.", true),
                single("Quang hợp diễn ra ở bào quan nào?", 2, "Ti thể", "Bộ máy Golgi", "Lục lạp", "Lưới nội chất"),
                text("Bào quan nào được gọi là “nhà máy năng lượng” của tế bào?", "Ti thể", "Ty thể"),
                multi("Những thành phần nào chỉ có ở tế bào thực vật?", List.of(0, 2),
                        "Thành cellulose", "Màng sinh chất", "Lục lạp", "Ribosome"),
                trueFalse("Vi khuẩn là sinh vật nhân thực.", false)));
    }

    static QuizRequest english() {
        return tagged(List.of("tiếng anh", "lớp 12"), "Tiếng Anh 12 – Thì động từ", List.of(
                single("She ___ in Hanoi since 2015.", 1, "lives", "has lived", "lived", "is living"),
                single("They ___ to Da Lat last summer.", 0, "went", "have gone", "go", "had gone"),
                trueFalse("“I have finished my homework yesterday.” là câu đúng ngữ pháp.", false),
                text("Viết dạng quá khứ của động từ “buy”.", "bought"),
                multi("Những từ nào thường đi với thì hiện tại hoàn thành?", List.of(0, 2, 3),
                        "already", "yesterday", "since", "yet", "last week"),
                single("When I arrived, the film ___.", 2, "starts", "has started", "had started", "will start")));
    }

    static QuizRequest literature() {
        return tagged(List.of("ngữ văn", "lớp 12"), "Ngữ văn 12 – Tây Tiến", List.of(
                single("Tác giả bài thơ “Tây Tiến” là ai?", 1, "Tố Hữu", "Quang Dũng", "Chính Hữu", "Nguyễn Đình Thi"),
                trueFalse("Bài thơ được viết năm 1948 tại Phù Lưu Chanh.", true),
                text("Dòng sông nào được nhắc đến ngay câu thơ đầu tiên?", "Sông Mã", "Mã"),
                essay("Viết đoạn văn khoảng 150 chữ trình bày cảm nhận của em về hình tượng người lính Tây Tiến.")));
    }

    /** Gives every question the same tags, so the demo question bank has something to filter by. */
    private static QuizRequest tagged(List<String> tags, String title, List<QuestionRequest> questions) {
        return new QuizRequest(title, questions.stream()
                .map(q -> new QuestionRequest(q.kind(), q.prompt(), q.timeLimitSeconds(), q.ignoreDiacritics(),
                        q.options(), q.acceptedAnswers(), tags))
                .toList());
    }

    private static QuestionRequest single(String prompt, int correct, String... labels) {
        return question(QuestionKind.SINGLE, prompt, List.of(correct), labels);
    }

    private static QuestionRequest multi(String prompt, List<Integer> correct, String... labels) {
        return question(QuestionKind.MULTI, prompt, correct, labels);
    }

    private static QuestionRequest trueFalse(String prompt, boolean answer) {
        return question(QuestionKind.TRUE_FALSE, prompt, List.of(answer ? 0 : 1), "Đúng", "Sai");
    }

    private static QuestionRequest text(String prompt, String... accepted) {
        return new QuestionRequest(QuestionKind.SHORT_TEXT, prompt, 30, true, null, List.of(accepted), null);
    }

    private static QuestionRequest essay(String prompt) {
        return new QuestionRequest(QuestionKind.ESSAY, prompt, 90, false, null, null, null);
    }

    private static QuestionRequest question(QuestionKind kind, String prompt, List<Integer> correct, String... labels) {
        List<OptionRequest> options = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            options.add(new OptionRequest(labels[i], correct.contains(i)));
        }
        return new QuestionRequest(kind, prompt, 20, false, options, null, null);
    }
}
