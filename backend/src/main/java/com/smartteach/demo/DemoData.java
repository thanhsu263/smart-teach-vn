package com.smartteach.demo;

import com.smartteach.assignment.dto.AssignmentRequest;
import com.smartteach.assignment.dto.AssignmentResponse;
import com.smartteach.assignment.dto.ReviewRequest;
import com.smartteach.assignment.dto.StartAttemptResponse;
import com.smartteach.assignment.entity.RevealPolicy;
import com.smartteach.assignment.service.AssignmentService;
import com.smartteach.assignment.service.AttemptService;
import com.smartteach.assignment.service.ReviewService;
import com.smartteach.classroom.dto.AddStudentsRequest;
import com.smartteach.classroom.dto.ClassRequest;
import com.smartteach.classroom.dto.ClassResponse;
import com.smartteach.classroom.dto.StudentCodeResponse;
import com.smartteach.classroom.service.ClassroomService;
import com.smartteach.classroom.service.StudentService;
import com.smartteach.quiz.dto.QuestionRequest;
import com.smartteach.quiz.dto.QuizRequest;
import com.smartteach.quiz.dto.QuizSummaryResponse;
import com.smartteach.quiz.entity.QuestionKind;
import com.smartteach.quiz.service.QuizService;
import com.smartteach.user.entity.Role;
import com.smartteach.user.entity.User;
import com.smartteach.user.service.UserService;
import java.text.Collator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Demo content for the live site: a teacher with five classes, nine quizzes and a term's worth of
 * assignments that already have results. Everything goes through the normal services, so the data
 * follows the same rules as data created in the UI (limits, hashed access codes, grading on submit).
 */
@Component
@RequiredArgsConstructor
public class DemoData {

    // Nguyễn, Trần and Lê appear more than once because they are that much more common.
    private static final List<String> SURNAMES = List.of(
            "Nguyễn", "Nguyễn", "Nguyễn", "Trần", "Trần", "Lê", "Lê", "Phạm", "Hoàng", "Huỳnh", "Phan", "Vũ",
            "Võ", "Đặng", "Bùi", "Đỗ", "Hồ", "Ngô", "Dương", "Lý", "Trịnh", "Mai");
    private static final List<String> BOY_MIDDLE = List.of("Văn", "Minh", "Gia", "Quốc", "Đức", "Hoàng", "Hải", "Tuấn");
    private static final List<String> BOY_GIVEN = List.of(
            "An", "Bảo", "Cường", "Duy", "Đạt", "Hải", "Hiếu", "Huy", "Khang", "Khoa", "Long", "Nam", "Phong",
            "Phúc", "Quân", "Sơn", "Trí", "Trung", "Tùng", "Việt");
    private static final List<String> GIRL_MIDDLE = List.of("Thị", "Ngọc", "Thu", "Phương", "Bảo", "Khánh", "Thanh");
    private static final List<String> GIRL_GIVEN = List.of(
            "Anh", "Châu", "Dung", "Giang", "Hà", "Hân", "Hoa", "Hương", "Lan", "Linh", "Mai", "My", "Ngân",
            "Nhi", "Quỳnh", "Tâm", "Thảo", "Thư", "Trang", "Uyên", "Vy", "Yến");

    private static final List<String> STRONG_ESSAYS = List.of(
            "Người lính Tây Tiến hiện lên vừa hào hùng vừa hào hoa. Họ là những chàng trai Hà Nội trẻ tuổi, rời "
                    + "phố phường lên miền Tây hiểm trở, chịu sốt rét và thiếu thốn mà vẫn giữ vẻ oai phong, ý chí "
                    + "chiến đấu mạnh mẽ. Bên cạnh vẻ dữ dội ấy, tâm hồn họ vẫn lãng mạn, vẫn nhớ về Hà Nội và những "
                    + "bóng hình thân thương. Sự hi sinh của họ được nói đến bằng giọng trang trọng, bi tráng chứ "
                    + "không bi luỵ. Qua hình tượng này, Quang Dũng dựng nên bức tượng đài đẹp về một thế hệ thanh "
                    + "niên sẵn sàng hiến dâng tuổi trẻ cho Tổ quốc.",
            "Đọc Tây Tiến, em ấn tượng nhất với vẻ đẹp bi tráng của người lính. Con đường hành quân đầy dốc cao, "
                    + "vực sâu và mưa rừng, nhưng người lính vẫn tiến bước với tinh thần lạc quan, thậm chí tinh "
                    + "nghịch. Họ coi nhẹ cái chết, sẵn sàng ra đi vì lí tưởng chung. Quang Dũng không né tránh mất "
                    + "mát mà nâng nó lên thành sự hi sinh cao cả, khiến người đọc vừa xót xa vừa tự hào. Hình tượng "
                    + "ấy làm em thêm biết ơn thế hệ cha anh đã ngã xuống vì độc lập dân tộc.");
    private static final List<String> WEAK_ESSAYS = List.of(
            "Người lính Tây Tiến rất dũng cảm, họ đánh giặc và hi sinh vì đất nước. Em rất khâm phục họ.",
            "Bài thơ nói về người lính Tây Tiến hành quân rất vất vả trên núi. Họ yêu nước và không sợ khó khăn.");
    private static final String STRONG_FEEDBACK = "Đoạn văn có luận điểm rõ, dẫn chứng phù hợp. Chú ý câu kết gọn hơn.";
    private static final String WEAK_FEEDBACK = "Bài còn ngắn, chưa phân tích hình ảnh trong bài thơ. Em viết lại đủ 150 chữ nhé.";

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final ClassroomService classroomService;
    private final StudentService studentService;
    private final QuizService quizService;
    private final AssignmentService assignmentService;
    private final AttemptService attemptService;
    private final ReviewService reviewService;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    /** A demo student: their access code and how likely they are to answer a question right. */
    private record Pupil(String accessCode, double skill) {
    }

    private record Roster(Long classId, List<Pupil> pupils) {
    }

    /** A handed-in attempt and whether its essay (if any) was a good one. */
    private record Taken(Long attemptId, boolean goodEssay) {
    }

    /**
     * Deletes the demo teacher's data and creates it again, so whatever visitors changed is gone
     * after a restart. Returns the teacher's id.
     */
    public Long reset(String email, String password) {
        Long teacherId = resetTeacher(email, password);
        // Fixed seed: the demo looks the same after every restart.
        Random random = new Random(2026);
        Instant now = clock.instant().truncatedTo(ChronoUnit.HOURS);

        Roster c10a1 = roster(teacherId, "Lớp 10A1", 36, random);
        Roster c10a2 = roster(teacherId, "Lớp 10A2", 34, random);
        Roster c11b2 = roster(teacherId, "Lớp 11B2", 32, random);
        Roster c12c1 = roster(teacherId, "Lớp 12C1", 30, random);
        Roster club = roster(teacherId, "CLB Tin học", 18, random);

        QuizRequest geography = DemoQuizzes.geography();
        QuizRequest history = DemoQuizzes.history();
        QuizRequest math = DemoQuizzes.math();
        QuizRequest python = DemoQuizzes.python();
        QuizRequest physics = DemoQuizzes.physics();
        QuizRequest chemistry = DemoQuizzes.chemistry();
        QuizRequest biology = DemoQuizzes.biology();
        QuizRequest english = DemoQuizzes.english();
        QuizRequest literature = DemoQuizzes.literature();
        Long geographyId = quizService.create(teacherId, geography).id();
        Long historyId = quizService.create(teacherId, history).id();
        Long mathId = quizService.create(teacherId, math).id();
        Long pythonId = quizService.create(teacherId, python).id();
        Long physicsId = quizService.create(teacherId, physics).id();
        Long chemistryId = quizService.create(teacherId, chemistry).id();
        Long biologyId = quizService.create(teacherId, biology).id();
        Long englishId = quizService.create(teacherId, english).id();
        Long literatureId = quizService.create(teacherId, literature).id();

        // Older checks, already closed by the teacher, so the scores are visible to students.
        // Students can only start before the due date, so these get a future one and are closed right after.
        closedCheck(teacherId, c10a1, chemistryId, chemistry, "Kiểm tra 15 phút – Nguyên tử", 21, 34, now, random);
        closedCheck(teacherId, c10a2, physicsId, physics, "Kiểm tra 15 phút – Chuyển động thẳng", 18, 31, now, random);
        closedCheck(teacherId, c11b2, historyId, history, "Kiểm tra 15 phút – Lịch sử", 14, 29, now, random);
        closedCheck(teacherId, c12c1, englishId, english, "Ôn tập thì động từ", 10, 27, now, random);

        // Open now, results visible right after submitting; a few students are still answering.
        AssignmentResponse cells = publish(teacherId, new AssignmentRequest(c10a2.classId(), biologyId,
                "Ôn tập Sinh học – Tế bào", "Ôn lại bài 7 và bài 8 trước khi làm.",
                now.minus(days(5)), now.plus(days(4)), RevealPolicy.IMMEDIATE));
        take(cells.publicCode(), c10a2, biology, 22, 3, random);

        AssignmentResponse pythonHomework = publish(teacherId, new AssignmentRequest(c11b2.classId(), pythonId,
                "Bài tập Python – tuần 13", "", now.minus(days(4)), now.plus(days(6)), RevealPolicy.IMMEDIATE));
        take(pythonHomework.publicCode(), c11b2, python, 20, 4, random);

        // A timed one: each student has 15 minutes from the moment they start.
        AssignmentResponse challenge = publish(teacherId, new AssignmentRequest(club.classId(), pythonId,
                "Thử thách Python 15 phút", "Làm một mạch, không mở tài liệu.", now.minus(days(3)),
                now.plus(days(2)), RevealPolicy.IMMEDIATE, 15, null));
        take(challenge.publicCode(), club, python, 14, 0, random);

        AssignmentResponse logic = publish(teacherId, new AssignmentRequest(c10a2.classId(), mathId,
                "Bài tập Mệnh đề", "Làm trước tiết Toán thứ Năm.", now.minus(days(2)), now.plus(days(5)),
                RevealPolicy.IMMEDIATE));
        take(logic.publicCode(), c10a2, math, 16, 5, random);

        // The essay is graded by hand: half the papers are marked, the rest wait for the teacher.
        AssignmentResponse essay = publish(teacherId, new AssignmentRequest(c12c1.classId(), literatureId,
                "Viết đoạn văn – Tây Tiến", "Đoạn văn khoảng 150 chữ, viết trực tiếp vào ô trả lời.",
                now.minus(days(2)), now.plus(days(5)), RevealPolicy.AFTER_CLOSE));
        int essayPosition = essayPosition(literature);
        for (Taken taken : take(essay.publicCode(), c12c1, literature, 24, 2, random).subList(0, 12)) {
            reviewService.grade(teacherId, essay.id(), taken.attemptId(), essayPosition, new ReviewRequest(
                    taken.goodEssay(), taken.goodEssay() ? STRONG_FEEDBACK : WEAK_FEEDBACK));
        }

        AssignmentResponse review = publish(teacherId, new AssignmentRequest(c10a1.classId(), geographyId,
                "Ôn tập Địa lý – tuần 12", "Làm trước buổi học thứ Hai. Được làm lại khi chưa nộp.",
                now.minus(days(2)), now.plus(days(5)), RevealPolicy.IMMEDIATE));
        take(review.publicCode(), c10a1, geography, 27, 4, random);

        // Published but not open yet: students who enter the code are told when it opens.
        publish(teacherId, new AssignmentRequest(c12c1.classId(), englishId, "Kiểm tra 15 phút – Tiếng Anh",
                "", now.plus(days(3)), now.plus(days(4)), RevealPolicy.AFTER_CLOSE));

        // Drafts that students cannot see yet.
        assignmentService.create(teacherId, new AssignmentRequest(c10a1.classId(), mathId,
                "Bài tập về nhà – Mệnh đề", "Đọc lại SGK trang 5–8 trước khi làm.", now.plus(days(1)),
                now.plus(days(8)), RevealPolicy.IMMEDIATE));
        assignmentService.create(teacherId, new AssignmentRequest(club.classId(), pythonId,
                "Luyện tập Python – vòng 2", "", now.plus(days(7)), now.plus(days(14)), RevealPolicy.IMMEDIATE));
        return teacherId;
    }

    private Long resetTeacher(String email, String password) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        User teacher = userService.findByEmail(normalized)
                .orElseGet(() -> new User(normalized, "", "Nguyễn Minh Anh", Role.TEACHER, clock.instant()));
        teacher.setPasswordHash(passwordEncoder.encode(password));
        Long teacherId = userService.save(teacher).getId();

        // Deleting a class also deletes its students, assignments and attempts.
        PageRequest all = PageRequest.of(0, 100);
        for (ClassResponse classroom : classroomService.list(teacherId, all).content()) {
            classroomService.delete(teacherId, classroom.id());
        }
        for (QuizSummaryResponse quiz : quizService.list(teacherId, all).content()) {
            quizService.delete(teacherId, quiz.id());
        }
        return teacherId;
    }

    private Roster roster(Long teacherId, String name, int size, Random random) {
        Long classId = classroomService.create(teacherId, new ClassRequest(name)).id();
        List<StudentCodeResponse> codes = studentService.addAll(teacherId, classId,
                new AddStudentsRequest(studentNames(size, random)));
        List<Pupil> pupils = codes.stream()
                .map(code -> new Pupil(code.accessCode(), 0.35 + random.nextDouble() * 0.6))
                .toList();
        return new Roster(classId, pupils);
    }

    /** Unique names in class-register order: by given name (the last word), the Vietnamese way. */
    private static List<String> studentNames(int size, Random random) {
        Set<String> names = new LinkedHashSet<>();
        while (names.size() < size) {
            boolean boy = random.nextBoolean();
            names.add(String.join(" ", pick(SURNAMES, random), pick(boy ? BOY_MIDDLE : GIRL_MIDDLE, random),
                    pick(boy ? BOY_GIVEN : GIRL_GIVEN, random)));
        }
        Collator collator = Collator.getInstance(Locale.forLanguageTag("vi"));
        Comparator<String> byGivenName = Comparator.comparing(
                (String full) -> full.substring(full.lastIndexOf(' ') + 1), collator);
        return names.stream().sorted(byGivenName.thenComparing(collator)).toList();
    }

    private void closedCheck(Long teacherId, Roster roster, Long quizId, QuizRequest quiz, String title,
                             int daysAgo, int submitted, Instant now, Random random) {
        AssignmentResponse check = publish(teacherId, new AssignmentRequest(roster.classId(), quizId, title, "",
                now.minus(days(daysAgo)), now.plus(days(1)), RevealPolicy.AFTER_CLOSE));
        take(check.publicCode(), roster, quiz, submitted, 0, random);
        assignmentService.close(teacherId, check.id());
    }

    private AssignmentResponse publish(Long teacherId, AssignmentRequest request) {
        return assignmentService.publish(teacherId, assignmentService.create(teacherId, request).id());
    }

    /**
     * A random part of the class submits, the next ones stop halfway, the rest never open the
     * assignment. Returns the handed-in attempts.
     */
    private List<Taken> take(String publicCode, Roster roster, QuizRequest quiz, int submitted, int inProgress,
                             Random random) {
        List<QuestionRequest> questions = quiz.questions();
        // Some questions are easier than others, so the per-question statistics differ.
        double[] ease = random.doubles(questions.size(), -0.25, 0.15).toArray();
        List<Pupil> order = new ArrayList<>(roster.pupils());
        Collections.shuffle(order, random);

        List<Taken> handedIn = new ArrayList<>();
        for (int i = 0; i < submitted + inProgress; i++) {
            Pupil pupil = order.get(i);
            StartAttemptResponse start = attemptService.start(publicCode, pupil.accessCode());
            Long attemptId = start.attempt().attemptId();
            boolean submits = i < submitted;
            int answered = submits ? questions.size() : questions.size() / 2;
            boolean goodEssay = false;
            for (int position = 0; position < answered; position++) {
                QuestionRequest question = questions.get(position);
                boolean right = random.nextDouble() < pupil.skill() + ease[position];
                goodEssay |= question.kind() == QuestionKind.ESSAY && right;
                attemptService.saveAnswer(attemptId, start.token(), position, answer(question, right, random));
            }
            if (submits) {
                attemptService.submit(attemptId, start.token());
                handedIn.add(new Taken(attemptId, goodEssay));
            }
        }
        return handedIn;
    }

    /** Builds the answer a student would send: an option index, a list of indexes or a text. */
    private JsonNode answer(QuestionRequest question, boolean right, Random random) {
        Object value = switch (question.kind()) {
            case SINGLE, TRUE_FALSE -> right ? correctOptions(question).getFirst() : commonMistake(question, random);
            // A wrong multi answer either misses a correct option or adds a wrong one.
            case MULTI -> {
                List<Integer> correct = correctOptions(question);
                if (right) {
                    yield correct;
                }
                yield random.nextBoolean()
                        ? correct.subList(0, correct.size() - 1)
                        : Stream.concat(correct.stream(), Stream.of(wrongOptions(question).getFirst())).toList();
            }
            case SHORT_TEXT -> right ? pick(question.acceptedAnswers(), random) : "Em chưa nhớ";
            case ESSAY -> pick(right ? STRONG_ESSAYS : WEAK_ESSAYS, random);
        };
        return jsonMapper.valueToTree(value);
    }

    /** Most wrong answers land on the same tempting option, as they do in a real class. */
    private static int commonMistake(QuestionRequest question, Random random) {
        List<Integer> wrong = wrongOptions(question);
        return random.nextDouble() < 0.6 ? wrong.getFirst() : pick(wrong, random);
    }

    private static List<Integer> correctOptions(QuestionRequest question) {
        return IntStream.range(0, question.options().size())
                .filter(i -> question.options().get(i).correct())
                .boxed()
                .toList();
    }

    private static List<Integer> wrongOptions(QuestionRequest question) {
        return IntStream.range(0, question.options().size())
                .filter(i -> !question.options().get(i).correct())
                .boxed()
                .toList();
    }

    private static <T> T pick(List<T> items, Random random) {
        return items.get(random.nextInt(items.size()));
    }

    private static int essayPosition(QuizRequest quiz) {
        return IntStream.range(0, quiz.questions().size())
                .filter(i -> quiz.questions().get(i).kind() == QuestionKind.ESSAY)
                .findFirst()
                .orElseThrow();
    }

    private static Duration days(int days) {
        return Duration.ofDays(days);
    }
}
