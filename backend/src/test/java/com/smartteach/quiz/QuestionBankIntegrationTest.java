package com.smartteach.quiz;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.smartteach.IntegrationTest;
import org.junit.jupiter.api.Test;

class QuestionBankIntegrationTest extends IntegrationTest {

    private static final String MATH = """
            {"title": "Toán 10", "questions": [
              {"kind": "single", "prompt": "Nghiệm của phương trình x + 1 = 3?", "tags": [" Toán ", "Lớp  10"],
               "options": [{"label": "2", "correct": true}, {"label": "4", "correct": false}]},
              {"kind": "short_text", "prompt": "Phương trình bậc hai có tối đa bao nhiêu nghiệm?",
               "tags": ["toán"], "acceptedAnswers": ["2", "hai"]},
              {"kind": "true_false", "prompt": "Đạo hàm của hằng số bằng 0.",
               "options": [{"label": "Đúng", "correct": true}, {"label": "Sai", "correct": false}]}
            ]}""";

    @Test
    void searchIgnoresDiacriticsAndMatchesWordPrefixes() throws Exception {
        String teacher = signUpTeacher();
        createQuiz(teacher, MATH);

        perform(teacher, get("/api/question-bank").param("q", "phuong trinh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].question.prompt").value(containsInAnyOrder(
                        "Nghiệm của phương trình x + 1 = 3?", "Phương trình bậc hai có tối đa bao nhiêu nghiệm?")))
                .andExpect(jsonPath("$.content[0].quizTitle").value("Toán 10"));

        // Still typing: "ĐẠO H" already finds "Đạo hàm".
        perform(teacher, get("/api/question-bank").param("q", "ĐẠO H"))
                .andExpect(jsonPath("$.content[*].question.prompt").value(contains("Đạo hàm của hằng số bằng 0.")));

        // Text that has no letters or digits after unaccent() finds nothing instead of failing.
        perform(teacher, get("/api/question-bank").param("q", "ʼ & | !"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void resultsCanBeFilteredByKindAndTagAndPaged() throws Exception {
        String teacher = signUpTeacher();
        createQuiz(teacher, MATH);

        perform(teacher, get("/api/question-bank").param("kind", "short_text"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].question.acceptedAnswers").value(contains("2", "hai")));
        perform(teacher, get("/api/question-bank").param("tag", "LỚP 10"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].question.tags").value(contains("toán", "lớp 10")))
                .andExpect(jsonPath("$.content[0].question.options[*].label").value(contains("2", "4")));
        perform(teacher, get("/api/question-bank").param("tag", "toán").param("q", "bac hai"))
                .andExpect(jsonPath("$.content[*].question.kind").value(contains("short_text")));

        // No text: the most recently edited quiz first, its questions in quiz order.
        createQuiz(teacher, """
                {"title": "Lịch sử", "questions": [{"kind": "short_text", "prompt": "Năm 1945?", "acceptedAnswers": ["1945"]}]}""");
        perform(teacher, get("/api/question-bank").param("size", "2"))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[*].question.prompt").value(contains(
                        "Năm 1945?", "Nghiệm của phương trình x + 1 = 3?")));
    }

    @Test
    void tagsAreCountedPerTeacher() throws Exception {
        String teacher = signUpTeacher();
        createQuiz(teacher, MATH);

        perform(teacher, get("/api/question-bank/tags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].tag").value(contains("toán", "lớp 10")))
                .andExpect(jsonPath("$[*].questionCount").value(contains(2, 1)));
        perform(signUpTeacher(), get("/api/question-bank/tags"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void teacherOnlySearchesTheirOwnQuestions() throws Exception {
        createQuiz(signUpTeacher(), MATH);
        String other = signUpTeacher();

        perform(other, get("/api/question-bank").param("q", "phuong trinh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        perform(other, get("/api/question-bank"))
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void invalidFiltersAreRejected() throws Exception {
        String teacher = signUpTeacher();

        perform(teacher, get("/api/question-bank").param("kind", "essay"))
                .andExpect(status().isBadRequest());
        perform(teacher, get("/api/question-bank").param("q", "x".repeat(101)))
                .andExpect(status().isBadRequest());
        perform(teacher, post("/api/quizzes"), """
                {"title": "Quá nhiều tag", "questions": [
                  {"kind": "true_false", "prompt": "?", "tags": ["a", "b", "c", "d", "e", "f"],
                   "options": [{"label": "Đúng", "correct": true}, {"label": "Sai", "correct": false}]}]}""")
                .andExpect(status().isBadRequest());
    }

    @Test
    void bankNeedsSignIn() throws Exception {
        mvc.perform(get("/api/question-bank")).andExpect(status().isUnauthorized());
    }

    private void createQuiz(String auth, String json) throws Exception {
        perform(auth, post("/api/quizzes"), json).andExpect(status().isCreated());
    }
}
