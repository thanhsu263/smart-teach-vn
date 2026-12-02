package com.smartteach.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.smartteach.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** Runs with app.ai.provider=fake: the same drafts every time, plus one broken draft. */
class GenerationIntegrationTest extends IntegrationTest {

    private static final String MATERIAL = "Quang hợp là quá trình cây xanh dùng năng lượng ánh sáng để tổng hợp "
            + "chất hữu cơ. Quá trình này diễn ra chủ yếu ở lục lạp trong tế bào lá. Sản phẩm của quang hợp "
            + "gồm glucôzơ và khí ôxi được thải ra môi trường.";

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void textBecomesCheckedDraftsAndTheBrokenOneIsReported() throws Exception {
        String teacher = signUpTeacher();
        long id = startText(teacher, MATERIAL, 3, List.of("single", "true_false", "short_text"));

        String job = waitUntilFinished(teacher, id);
        assertThat((String) JsonPath.read(job, "$.status")).isEqualTo("done");
        assertThat((String) JsonPath.read(job, "$.sourceKind")).isEqualTo("text");
        List<String> kinds = JsonPath.read(job, "$.questions[*].kind");
        assertThat(kinds).containsExactly("single", "true_false", "short_text");
        assertThat((String) JsonPath.read(job, "$.questions[0].prompt")).contains("Quang hợp");
        assertThat((Integer) JsonPath.read(job, "$.rejected.length()")).isEqualTo(1);
        assertThat((Integer) JsonPath.read(job, "$.rejected[0].index")).isEqualTo(3);
        List<String> reasons = JsonPath.read(job, "$.rejected[0].reasons");
        assertThat(reasons).containsExactly("options: Mark exactly one correct option");
    }

    @Test
    void draftsCanBeSavedAsAQuizUnchanged() throws Exception {
        String teacher = signUpTeacher();
        String job = waitUntilFinished(teacher, startText(teacher, MATERIAL, 4, List.of()));
        List<Object> questions = JsonPath.read(job, "$.questions");
        String quiz = jsonMapper.writeValueAsString(Map.of("title", "Quang hợp", "questions", questions));

        perform(teacher, post("/api/quizzes"), quiz)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.questions.length()").value(4));
    }

    @Test
    void failureFromTheProviderIsShownOnTheJob() throws Exception {
        String teacher = signUpTeacher();
        String job = waitUntilFinished(teacher, startText(teacher, MATERIAL + " #fail", 2, List.of()));

        assertThat((String) JsonPath.read(job, "$.status")).isEqualTo("failed");
        assertThat((String) JsonPath.read(job, "$.error")).isEqualTo("Fake generator asked to fail");
        assertThat((Object) JsonPath.read(job, "$.finishedAt")).isNotNull();
    }

    @Test
    void pdfIsAcceptedOnlyWhenItReallyIsOne() throws Exception {
        String teacher = signUpTeacher();
        MockMultipartFile notPdf = new MockMultipartFile("file", "bai.pdf", "application/pdf",
                "hello".getBytes(StandardCharsets.UTF_8));
        upload(teacher, notPdf).andExpect(status().isBadRequest());

        MockMultipartFile pdf = new MockMultipartFile("file", "bai.pdf", "application/pdf",
                "%PDF-1.4 fake".getBytes(StandardCharsets.US_ASCII));
        upload(teacher, pdf, "poem").andExpect(status().isBadRequest());
        String json = upload(teacher, pdf, "multi")
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        String job = waitUntilFinished(teacher, ((Number) JsonPath.read(json, "$.id")).longValue());
        assertThat((String) JsonPath.read(job, "$.sourceKind")).isEqualTo("pdf");
        List<String> kinds = JsonPath.read(job, "$.questions[*].kind");
        assertThat(kinds).containsExactly("multi", "multi");
    }

    @Test
    void inputIsValidated() throws Exception {
        String teacher = signUpTeacher();
        perform(teacher, post("/api/ai/generations"), body("quá ngắn", 3, List.of()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.text").exists());
        perform(teacher, post("/api/ai/generations"), body(MATERIAL, 21, List.of()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.count").exists());
    }

    @Test
    void dailyQuotaStopsTheFourthRequest() throws Exception {
        String teacher = signUpTeacher();
        perform(teacher, get("/api/ai/quota"))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.used").value(0))
                .andExpect(jsonPath("$.limit").value(3));
        for (int i = 0; i < 3; i++) {
            startText(teacher, MATERIAL, 1, List.of());
        }

        perform(teacher, post("/api/ai/generations"), body(MATERIAL, 1, List.of()))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value("Daily limit reached (3 per day), try again tomorrow"));
        perform(teacher, get("/api/ai/quota")).andExpect(jsonPath("$.used").value(3));
    }

    @Test
    void anotherTeachersJobIsNotFound() throws Exception {
        String owner = signUpTeacher();
        long id = startText(owner, MATERIAL, 1, List.of());
        String other = signUpTeacher();

        perform(other, get("/api/ai/generations/" + id)).andExpect(status().isNotFound());
        perform(other, get("/api/ai/generations/" + id + "/events")).andExpect(status().isNotFound());
        mvc.perform(get("/api/ai/generations/" + id)).andExpect(status().isUnauthorized());
    }

    @Test
    void eventsStreamSendsTheJobAndEndsWhenItIsFinished() throws Exception {
        String teacher = signUpTeacher();
        long id = startText(teacher, MATERIAL, 2, List.of());
        waitUntilFinished(teacher, id);

        MvcResult started = perform(teacher, get("/api/ai/generations/" + id + "/events"))
                .andExpect(request().asyncStarted())
                .andReturn();
        String stream = mvc.perform(asyncDispatch(started))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(stream).startsWith("event:job\ndata:").contains("\"status\":\"done\"");
    }

    private long startText(String teacher, String text, int count, List<String> kinds) throws Exception {
        String json = perform(teacher, post("/api/ai/generations"), body(text, count, kinds))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("queued"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private ResultActions upload(String teacher, MockMultipartFile file, String... kinds) throws Exception {
        return mvc.perform(multipart("/api/ai/generations").file(file).param("count", "2").param("kinds", kinds)
                .header(HttpHeaders.AUTHORIZATION, teacher));
    }

    private String body(String text, int count, List<String> kinds) {
        return jsonMapper.writeValueAsString(Map.of("text", text, "count", count, "kinds", kinds));
    }

    /** The job runs on a background thread; the fake generator answers at once. */
    private String waitUntilFinished(String teacher, long id) throws Exception {
        for (int i = 0; i < 100; i++) {
            String json = perform(teacher, get("/api/ai/generations/" + id))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            String jobStatus = JsonPath.read(json, "$.status");
            if (jobStatus.equals("done") || jobStatus.equals("failed")) {
                return json;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Job " + id + " did not finish");
    }
}
