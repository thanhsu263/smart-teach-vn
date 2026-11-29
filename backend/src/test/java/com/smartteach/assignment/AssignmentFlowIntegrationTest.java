package com.smartteach.assignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.smartteach.IntegrationTest;
import com.smartteach.assignment.service.AttemptRetentionJob;
import com.smartteach.assignment.service.AttemptService;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.persistence.EntityManagerFactory;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.IntStream;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Assign -> students answer with their codes -> submit and grade -> analytics, on a real PostgreSQL. */
class AssignmentFlowIntegrationTest extends IntegrationTest {

    /** Correct answers: 0, 0, [0, 2], "Phan Xi Păng" (accents ignored). */
    private static final String QUIZ = """
            {"title": "Địa lý 10", "questions": [
              {"kind": "single", "prompt": "Thủ đô của Việt Nam?",
               "options": [{"label": "Hà Nội", "correct": true}, {"label": "Huế", "correct": false}]},
              {"kind": "true_false", "prompt": "Sông Mê Kông chảy qua Việt Nam.",
               "options": [{"label": "Đúng", "correct": true}, {"label": "Sai", "correct": false}]},
              {"kind": "multi", "prompt": "Tỉnh nào giáp biển?",
               "options": [{"label": "Đà Nẵng", "correct": true}, {"label": "Gia Lai", "correct": false},
                           {"label": "Khánh Hoà", "correct": true}]},
              {"kind": "short_text", "prompt": "Đỉnh núi cao nhất Việt Nam?", "ignoreDiacritics": true,
               "acceptedAnswers": ["Phan Xi Păng", "Fansipan"]}
            ]}""";

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManagerFactory entityManagerFactory;

    @Autowired
    AttemptRetentionJob retentionJob;

    @Autowired
    MeterRegistry meterRegistry;

    @Autowired
    AttemptService attemptService;

    @Test
    void fullFlowFromPublishToAnalytics() throws Exception {
        Setup s = setUp("immediate");
        String code = publish(s);
        double submittedBefore = meterRegistry.counter("smartteach.attempts.submitted").count();

        // Student 1: everything right, short text typed without accents and in lowercase.
        Started an = start(code, s.codes.get(0));
        save(an, 0, "0").andExpect(status().isOk()).andExpect(jsonPath("$.savedAt").exists());
        save(an, 1, "0").andExpect(status().isOk());
        save(an, 2, "[2, 0]").andExpect(status().isOk());
        save(an, 3, "\"  phan xi pang \"").andExpect(status().isOk());
        // Autosave overwrites: change question 0 and back.
        save(an, 0, "1").andExpect(status().isOk());
        save(an, 0, "0").andExpect(status().isOk());

        // Student 2: q0 wrong, q1 right, q2 only one of the two correct options, q3 left empty.
        Started binh = start(code, s.codes.get(1));
        save(binh, 0, "1").andExpect(status().isOk());
        save(binh, 1, "0").andExpect(status().isOk());
        save(binh, 2, "[0]").andExpect(status().isOk());
        save(binh, 3, "\"x\"").andExpect(status().isOk());
        save(binh, 3, "null").andExpect(status().isOk()).andExpect(jsonPath("$.savedAt").doesNotExist());

        // Coming back (e.g. another device) continues the same attempt with the saved answers.
        Started again = start(code, s.codes.get(0));
        assertThat(again.id).isEqualTo(an.id);
        attempt(get("/api/public/attempts/" + an.id), again.token)
                .andExpect(jsonPath("$.answers['0']").value(0))
                .andExpect(jsonPath("$.answers['2']", contains(2, 0)))
                .andExpect(jsonPath("$.answers['3']").value("  phan xi pang "));

        attempt(post("/api/public/attempts/" + an.id + "/submit"), again.token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("submitted"))
                .andExpect(jsonPath("$.revealed").value(true))
                .andExpect(jsonPath("$.score").value(100))
                .andExpect(jsonPath("$.correctCount").value(4))
                .andExpect(jsonPath("$.questions[*].correct", contains(true, true, true, true)))
                .andExpect(jsonPath("$.questions[?(@.position == 3)].acceptedAnswers[*]",
                        contains("Phan Xi Păng", "Fansipan")));
        // Submitting twice is harmless; answering after submit is not allowed.
        attempt(post("/api/public/attempts/" + an.id + "/submit"), again.token)
                .andExpect(status().isOk()).andExpect(jsonPath("$.score").value(100));
        save(again, 0, "1").andExpect(status().isConflict());

        attempt(post("/api/public/attempts/" + binh.id + "/submit"), binh.token)
                .andExpect(jsonPath("$.score").value(25))
                // Each student sees their own question order, so look the questions up by position.
                .andExpect(jsonPath("$.questions[?(@.position == 0)].correct", contains(false)))
                .andExpect(jsonPath("$.questions[?(@.position == 1)].correct", contains(true)))
                .andExpect(jsonPath("$.questions[?(@.position == 2)].correct", contains(false)))
                .andExpect(jsonPath("$.questions[?(@.position == 3)].correct", contains(false)))
                .andExpect(jsonPath("$.questions[?(@.position == 3)].answer", contains(nullValue())));
        attempt(get("/api/public/attempts/" + binh.id + "/result"), binh.token)
                .andExpect(status().isOk()).andExpect(jsonPath("$.score").value(25));
        // Two real submissions; the repeated submit is not counted again.
        assertThat(meterRegistry.counter("smartteach.attempts.submitted").count()).isEqualTo(submittedBefore + 2);

        // Editing the quiz after publishing does not change the assignment (it uses the snapshot).
        perform(s.teacher, put("/api/quizzes/" + s.quizId), """
                {"title": "Khác", "questions": [{"kind": "short_text", "prompt": "?", "acceptedAnswers": ["a"]}]}""")
                .andExpect(status().isOk());

        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        perform(s.teacher, get("/api/assignments/" + s.assignmentId + "/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentCount").value(3))
                .andExpect(jsonPath("$.submittedCount").value(2))
                .andExpect(jsonPath("$.inProgressCount").value(0))
                .andExpect(jsonPath("$.averageScore").value(62.5))
                .andExpect(jsonPath("$.questions", hasSize(4)))
                .andExpect(jsonPath("$.questions[0].prompt").value("Thủ đô của Việt Nam?"))
                .andExpect(jsonPath("$.questions[*].correct", contains(1, 2, 1, 1)))
                .andExpect(jsonPath("$.questions[*].answered", contains(2, 2, 2, 1)))
                .andExpect(jsonPath("$.questions[*].correctRate", contains(50.0, 100.0, 50.0, 50.0)))
                .andExpect(jsonPath("$.students[*].name", contains("An", "Bình", "Chi")))
                .andExpect(jsonPath("$.students[*].status", contains("submitted", "submitted", "not_started")))
                .andExpect(jsonPath("$.students[*].score", contains(100, 25, null)));
        // Same number of queries whatever the class size (no N+1).
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(5);

        // The same results as an Excel file: one row per student, right or wrong per question.
        byte[] xlsx = perform(s.teacher, get("/api/assignments/" + s.assignmentId + "/results.xlsx"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("spreadsheetml")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString(".xlsx")))
                .andReturn().getResponse().getContentAsByteArray();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet sheet = workbook.getSheet("Kết quả");
            assertThat(sheet.getRow(1).getCell(1).getStringCellValue()).isEqualTo("An");
            assertThat(sheet.getRow(1).getCell(3).getNumericCellValue()).isEqualTo(100);
            assertThat(IntStream.range(7, 11).mapToObj(c -> sheet.getRow(1).getCell(c).getStringCellValue()))
                    .containsOnly("✓");
            assertThat(IntStream.range(7, 10).mapToObj(c -> sheet.getRow(2).getCell(c).getStringCellValue()))
                    .containsExactly("✗", "✓", "✗");
            assertThat(sheet.getRow(3).getCell(2).getStringCellValue()).isEqualTo("Chưa làm");
            assertThat(workbook.getSheet("Thống kê").getRow(5).getCell(1).getNumericCellValue()).isEqualTo(62.5);
        }
        perform(signUpTeacher(), get("/api/assignments/" + s.assignmentId + "/results.xlsx"))
                .andExpect(status().isNotFound());

        perform(s.teacher, get("/api/assignments/" + s.assignmentId))
                .andExpect(jsonPath("$.questionCount").value(4))
                .andExpect(jsonPath("$.className").value("10A1"));

        // After closing nobody can start or answer any more.
        perform(s.teacher, post("/api/assignments/" + s.assignmentId + "/close"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("closed"))
                .andExpect(jsonPath("$.closedAt").exists());
        startRequest(code, s.codes.get(2)).andExpect(status().isConflict());
        perform(s.teacher, post("/api/assignments/" + s.assignmentId + "/close")).andExpect(status().isConflict());
        perform(s.teacher, put("/api/assignments/" + s.assignmentId), assignmentJson(s, "immediate", null))
                .andExpect(status().isConflict());
    }

    @Test
    void studentNeverSeesCorrectAnswersBeforeSubmitting() throws Exception {
        Setup s = setUp("immediate");
        Started started = start(publish(s), s.codes.get(0));
        String json = attempt(get("/api/public/attempts/" + started.id), started.token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentName").value("An"))
                .andExpect(jsonPath("$.open").value(true))
                .andExpect(jsonPath("$.questions[?(@.position == 2)].options[*].label",
                        containsInAnyOrder("Đà Nẵng", "Gia Lai", "Khánh Hoà")))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("correct").doesNotContain("Fansipan").doesNotContain("acceptedAnswers");
        attempt(get("/api/public/attempts/" + started.id + "/result"), started.token)
                .andExpect(status().isConflict());
    }

    @Test
    void afterClosePolicyHidesTheScoreUntilTheAssignmentIsClosed() throws Exception {
        Setup s = setUp("after_close");
        Started started = start(publish(s), s.codes.get(0));
        save(started, 0, "0");
        attempt(post("/api/public/attempts/" + started.id + "/submit"), started.token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revealed").value(false))
                .andExpect(jsonPath("$.score").doesNotExist())
                .andExpect(jsonPath("$.questions", hasSize(0)));

        perform(s.teacher, post("/api/assignments/" + s.assignmentId + "/close")).andExpect(status().isOk());
        attempt(get("/api/public/attempts/" + started.id + "/result"), started.token)
                .andExpect(jsonPath("$.revealed").value(true))
                .andExpect(jsonPath("$.score").value(25));
    }

    @Test
    void wrongCodesAndTokensAreAllNotFound() throws Exception {
        Setup s = setUp("immediate");
        // A draft cannot be started even with the right codes.
        String draftCode = JsonPath.read(perform(s.teacher, get("/api/assignments/" + s.assignmentId))
                .andReturn().getResponse().getContentAsString(), "$.publicCode");
        startRequest(draftCode, s.codes.get(0)).andExpect(status().isNotFound());

        String code = publish(s);
        startRequest(code, "WRONGCODE1").andExpect(status().isNotFound());
        startRequest("0000000000", s.codes.get(0)).andExpect(status().isNotFound());
        // A student of another class cannot use this class's assignment.
        Setup other = setUp("immediate");
        startRequest(code, other.codes.get(0)).andExpect(status().isNotFound());
        // Codes are accepted in lowercase and with spaces.
        startRequest(code.toLowerCase(), " " + s.codes.get(0).toLowerCase() + " ").andExpect(status().isOk());

        Started an = start(code, s.codes.get(0));
        Started binh = start(code, s.codes.get(1));
        attempt(get("/api/public/attempts/" + binh.id), an.token).andExpect(status().isNotFound());
        attempt(get("/api/public/attempts/" + an.id), "made-up-token").andExpect(status().isNotFound());
        mvc.perform(get("/api/public/attempts/" + an.id)).andExpect(status().isNotFound());

        save(an, 9, "0").andExpect(status().isBadRequest());
        save(an, 0, "5").andExpect(status().isBadRequest());
        save(an, 0, "\"Hà Nội\"").andExpect(status().isBadRequest());
        save(an, 2, "[0, 0]").andExpect(status().isBadRequest());
        save(an, 2, "[]").andExpect(status().isBadRequest());
        save(an, 3, "\"   \"").andExpect(status().isBadRequest());
        save(an, 3, "\"" + "x".repeat(201) + "\"").andExpect(status().isBadRequest());
    }

    @Test
    void newAccessCodeInvalidatesTheAttemptInProgress() throws Exception {
        Setup s = setUp("immediate");
        String code = publish(s);
        Started old = start(code, s.codes.get(0));
        save(old, 0, "0").andExpect(status().isOk());

        String json = perform(s.teacher, post("/api/students/" + s.studentIds.get(0) + "/access-code"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String newCode = JsonPath.read(json, "$.accessCode");

        attempt(get("/api/public/attempts/" + old.id), old.token).andExpect(status().isNotFound());
        startRequest(code, s.codes.get(0)).andExpect(status().isNotFound());
        Started fresh = start(code, newCode);
        assertThat(fresh.id).isNotEqualTo(old.id);
        attempt(get("/api/public/attempts/" + fresh.id), fresh.token)
                .andExpect(jsonPath("$.answers").isEmpty());
        assertThat(jdbc.queryForObject("SELECT status FROM attempts WHERE id = ?", String.class, old.id))
                .isEqualTo("invalidated");
    }

    @Test
    void staleAssignmentSaveIsRefusedWith409() throws Exception {
        Setup s = setUp("immediate");
        String base = "/api/assignments/" + s.assignmentId;
        String stale = assignmentJson(s, "immediate", null).replace("}", ", \"version\": 0}");

        perform(s.teacher, put(base), stale)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));
        perform(s.teacher, put(base), stale).andExpect(status().isConflict());
        // Publishing is a change too: it bumps the version that the editor must send next.
        perform(s.teacher, post(base + "/publish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2));
    }

    @Test
    void teacherRulesForAssignments() throws Exception {
        Setup s = setUp("immediate");
        String other = signUpTeacher();
        String base = "/api/assignments/" + s.assignmentId;

        perform(other, get(base)).andExpect(status().isNotFound());
        perform(other, get(base + "/analytics")).andExpect(status().isNotFound());
        perform(other, post(base + "/publish")).andExpect(status().isNotFound());
        perform(other, delete(base)).andExpect(status().isNotFound());
        perform(other, get("/api/assignments?classId=" + s.classId)).andExpect(status().isNotFound());
        perform(other, post("/api/assignments"), assignmentJson(s, "immediate", null)).andExpect(status().isNotFound());

        perform(s.teacher, get("/api/assignments?classId=" + s.classId))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].className").value("10A1"))
                .andExpect(jsonPath("$.content[0].status").value("draft"));

        // Schedule checks.
        String past = Instant.now().minus(1, ChronoUnit.DAYS).toString();
        perform(s.teacher, put(base), assignmentJson(s, "immediate", past))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.dueAt").exists());
        perform(s.teacher, post("/api/assignments"), """
                {"classId": %d, "quizId": %d, "title": "x", "opensAt": "2030-01-02T00:00:00Z",
                 "dueAt": "2030-01-01T00:00:00Z"}""".formatted(s.classId, s.quizId))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.dueAt").exists());
        perform(s.teacher, post("/api/assignments"), "{\"title\": \" \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.classId").exists());

        // A published assignment keeps its class and quiz but the deadline can be extended.
        publish(s);
        perform(s.teacher, post(base + "/publish")).andExpect(status().isConflict());
        String later = Instant.now().plus(7, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString();
        perform(s.teacher, put(base), assignmentJson(s, "immediate", later))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dueAt").value(later));
        long otherQuiz = createQuiz(s.teacher);
        perform(s.teacher, put(base), assignmentJson(s.classId, otherQuiz, "immediate", later))
                .andExpect(status().isConflict());

        // Deleting the quiz keeps the published assignment working.
        perform(s.teacher, delete("/api/quizzes/" + s.quizId)).andExpect(status().isNoContent());
        perform(s.teacher, get(base)).andExpect(jsonPath("$.quizId").doesNotExist())
                .andExpect(jsonPath("$.questionCount").value(4));

        perform(s.teacher, delete(base)).andExpect(status().isNoContent());
        perform(s.teacher, get(base)).andExpect(status().isNotFound());
    }

    @Test
    void emptyQuizCannotBePublished() throws Exception {
        Setup s = setUp("immediate");
        perform(s.teacher, put("/api/quizzes/" + s.quizId), "{\"title\": \"Trống\", \"questions\": []}")
                .andExpect(status().isOk());
        perform(s.teacher, post("/api/assignments/" + s.assignmentId + "/publish"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("no questions")));
    }

    @Test
    void retentionJobDeletesAttemptsOlderThan90Days() throws Exception {
        Setup s = setUp("immediate");
        String code = publish(s);
        Started old = start(code, s.codes.get(0));
        save(old, 0, "0");
        Started recent = start(code, s.codes.get(1));
        jdbc.update("UPDATE attempts SET started_at = now() - interval '91 days' WHERE id = ?", old.id);

        retentionJob.deleteOldAttempts();

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE id = ?", Integer.class, old.id)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM attempt_answers WHERE attempt_id = ?", Integer.class,
                old.id)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE id = ?", Integer.class, recent.id))
                .isEqualTo(1);
    }

    @Test
    void eachAttemptHasItsOwnStableOrderAndIsGradedByOptionId() throws Exception {
        Setup s = setUp("immediate");
        String code = publish(s);
        Started an = start(code, s.codes.get(0));
        String view = attempt(get("/api/public/attempts/" + an.id), an.token)
                .andReturn().getResponse().getContentAsString();
        List<Integer> order = JsonPath.read(view, "$.questions[*].position");
        assertThat(order).containsExactlyInAnyOrder(0, 1, 2, 3);
        assertThat(jdbc.queryForObject("SELECT shuffle_seed FROM attempts WHERE id = ?", Long.class, an.id))
                .isNotNull();

        // Reopening (or another device) shows exactly the same order.
        Started again = start(code, s.codes.get(0));
        String reopened = attempt(get("/api/public/attempts/" + again.id), again.token)
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<Object>>read(reopened, "$.questions"))
                .isEqualTo(JsonPath.<List<Object>>read(view, "$.questions"));

        // Option ids are the quiz indexes, whatever place they are shown in; "Đúng / Sai" keeps its order.
        assertThat(JsonPath.<List<String>>read(view, "$.questions[?(@.position == 2)].options[?(@.id == 2)].label"))
                .containsExactly("Khánh Hoà");
        assertThat(JsonPath.<List<Integer>>read(view, "$.questions[?(@.position == 1)].options[*].id"))
                .containsExactly(0, 1);

        save(again, 0, "0");
        save(again, 2, "[2, 0]");
        attempt(post("/api/public/attempts/" + an.id + "/submit"), again.token)
                .andExpect(jsonPath("$.score").value(50))
                // The result lists the questions in the order the student saw them.
                .andExpect(jsonPath("$.questions[*].position", contains(order.toArray())));
    }

    @Test
    void timeLimitIsCountedByTheServer() throws Exception {
        Setup s = setUp("immediate");
        String base = "/api/assignments/" + s.assignmentId;
        String json = assignmentJson(s, "immediate", null);
        perform(s.teacher, put(base), json.replace("}", ", \"timeLimitMinutes\": 0}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.timeLimitMinutes").exists());
        perform(s.teacher, put(base), json.replace("}", ", \"timeLimitMinutes\": 10}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.timeLimitMinutes").value(10));
        String code = publish(s);

        Started an = start(code, s.codes.get(0));
        attempt(get("/api/public/attempts/" + an.id), an.token)
                .andExpect(jsonPath("$.timeLimitMinutes").value(10))
                .andExpect(jsonPath("$.timeUpAt").exists())
                .andExpect(jsonPath("$.serverTime").exists());
        save(an, 0, "0").andExpect(status().isOk());

        // A moment over the limit: a late autosave is still taken.
        jdbc.update("UPDATE attempts SET started_at = now() - interval '10 minutes 2 seconds' WHERE id = ?", an.id);
        save(an, 1, "0").andExpect(status().isOk());

        // Clearly over: answers are refused whatever the browser clock says, but submitting still
        // works and is dated when the time ran out.
        jdbc.update("UPDATE attempts SET started_at = now() - interval '11 minutes' WHERE id = ?", an.id);
        save(an, 2, "[0, 2]").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("time limit")));
        attempt(post("/api/public/attempts/" + an.id + "/submit"), an.token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("submitted"))
                .andExpect(jsonPath("$.score").value(50));
        assertThat(jdbc.queryForObject("SELECT submitted_at = started_at + interval '10 minutes' FROM attempts "
                + "WHERE id = ?", Boolean.class, an.id)).isTrue();
    }

    @Test
    void timedOutAttemptsAreSubmittedWithoutTheStudent() throws Exception {
        Setup s = setUp("immediate");
        perform(s.teacher, put("/api/assignments/" + s.assignmentId),
                assignmentJson(s, "immediate", null).replace("}", ", \"timeLimitMinutes\": 15}"))
                .andExpect(status().isOk());
        String code = publish(s);
        Started gone = start(code, s.codes.get(0));
        save(gone, 0, "0");
        Started working = start(code, s.codes.get(1));
        jdbc.update("UPDATE attempts SET started_at = now() - interval '1 hour' WHERE id = ?", gone.id);

        assertThat(attemptService.submitTimedOut()).isPositive();

        assertThat(jdbc.queryForObject("SELECT status FROM attempts WHERE id = ?", String.class, gone.id))
                .isEqualTo("submitted");
        assertThat(jdbc.queryForObject("SELECT score FROM attempts WHERE id = ?", Integer.class, gone.id))
                .isEqualTo(25);
        assertThat(jdbc.queryForObject("SELECT status FROM attempts WHERE id = ?", String.class, working.id))
                .isEqualTo("in_progress");
    }

    @Test
    void tabLeavesAreCountedForTheTeacherOnly() throws Exception {
        Setup s = setUp("immediate");
        String code = publish(s);
        Started an = start(code, s.codes.get(0));
        Started binh = start(code, s.codes.get(1));
        String leave = "/api/public/attempts/" + an.id + "/tab-leaves";
        attempt(post(leave), an.token).andExpect(status().isNoContent());
        attempt(post(leave), an.token).andExpect(status().isNoContent());
        attempt(post(leave), binh.token).andExpect(status().isNotFound());

        // Capped, so a script cannot grow it without end.
        jdbc.update("UPDATE attempts SET tab_leaves = 100 WHERE id = ?", binh.id);
        attempt(post("/api/public/attempts/" + binh.id + "/tab-leaves"), binh.token)
                .andExpect(status().isNoContent());

        // The score is not touched, and leaving after submitting is not counted.
        save(an, 0, "0");
        attempt(post("/api/public/attempts/" + an.id + "/submit"), an.token)
                .andExpect(jsonPath("$.score").value(25));
        attempt(post(leave), an.token).andExpect(status().isNoContent());

        perform(s.teacher, get("/api/assignments/" + s.assignmentId + "/analytics"))
                .andExpect(jsonPath("$.students[*].tabLeaves", contains(2, 100, null)));
    }

    // --- helpers ---

    private record Setup(String teacher, long classId, long quizId, long assignmentId, List<Integer> studentIds,
                         List<String> codes) {
    }

    private record Started(long id, String token) {
    }

    /** A teacher with class 10A1 (An, Bình, Chi), the 4-question quiz and a draft assignment. */
    private Setup setUp(String revealPolicy) throws Exception {
        String teacher = signUpTeacher();
        String classJson = perform(teacher, post("/api/classes"), "{\"name\": \"10A1\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long classId = ((Number) JsonPath.read(classJson, "$.id")).longValue();
        String students = perform(teacher, post("/api/classes/" + classId + "/students"),
                "{\"names\": [\"An\", \"Bình\", \"Chi\"]}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long quizId = createQuiz(teacher);
        String assignment = perform(teacher, post("/api/assignments"),
                assignmentJson(classId, quizId, revealPolicy, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("draft"))
                .andExpect(jsonPath("$.questionCount").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        return new Setup(teacher, classId, quizId, ((Number) JsonPath.read(assignment, "$.id")).longValue(),
                JsonPath.read(students, "$[*].id"), JsonPath.read(students, "$[*].accessCode"));
    }

    private long createQuiz(String teacher) throws Exception {
        String json = perform(teacher, post("/api/quizzes"), QUIZ)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private static String assignmentJson(Setup s, String revealPolicy, String dueAt) {
        return assignmentJson(s.classId, s.quizId, revealPolicy, dueAt);
    }

    private static String assignmentJson(long classId, long quizId, String revealPolicy, String dueAt) {
        return """
                {"classId": %d, "quizId": %d, "title": "Kiểm tra 15 phút", "description": "Làm cẩn thận",
                 "revealPolicy": "%s", "dueAt": %s}"""
                .formatted(classId, quizId, revealPolicy, dueAt == null ? "null" : "\"" + dueAt + "\"");
    }

    private String publish(Setup s) throws Exception {
        String json = perform(s.teacher, post("/api/assignments/" + s.assignmentId + "/publish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("published"))
                .andExpect(jsonPath("$.questionCount").value(4))
                .andExpect(jsonPath("$.publicCode", not(containsString("-"))))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.publicCode");
    }

    private ResultActions startRequest(String publicCode, String accessCode) throws Exception {
        return mvc.perform(post("/api/public/assignments/" + publicCode + "/start")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"accessCode\": \"" + accessCode + "\"}"));
    }

    private Started start(String publicCode, String accessCode) throws Exception {
        String json = startRequest(publicCode, accessCode)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        return new Started(((Number) JsonPath.read(json, "$.attempt.attemptId")).longValue(),
                JsonPath.read(json, "$.token"));
    }

    private ResultActions attempt(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mvc.perform(request.header("X-Attempt-Token", token));
    }

    private ResultActions save(Started attempt, int position, String answerJson) throws Exception {
        return attempt(put("/api/public/attempts/" + attempt.id + "/answers/" + position)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"answer\": " + answerJson + "}"), attempt.token);
    }
}
