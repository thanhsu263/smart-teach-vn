package com.smartteach.assignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.smartteach.IntegrationTest;
import com.smartteach.assignment.service.AttemptRetentionJob;
import com.smartteach.common.storage.FileStorage;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Essays end to end: pending_review until the teacher grades them, and files that really go
 * through a presigned URL to an S3-compatible store (RustFS in a container) and back.
 */
class EssayIntegrationTest extends IntegrationTest {

    /** q0: single choice, the first option is right. q1: essay. */
    private static final String QUIZ = """
            {"title": "Ngữ văn 12", "questions": [
              {"kind": "single", "prompt": "Tác giả bài Tây Tiến?",
               "options": [{"label": "Quang Dũng", "correct": true}, {"label": "Tố Hữu", "correct": false}]},
              {"kind": "essay", "prompt": "Phân tích hình tượng người lính trong đoạn thơ đầu."}
            ]}""";
    private static final byte[] PNG = withPadding(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
    private static final byte[] EXE = withPadding(new byte[] {'M', 'Z'});
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    FileStorage storage;

    @Autowired
    AttemptRetentionJob retentionJob;

    @Test
    void essayWaitsForTheTeacherThenGetsAScore() throws Exception {
        Setup s = setUp();
        Started an = start(s, 0);
        save(an, 0, "0").andExpect(status().isOk());
        save(an, 1, "\"Người lính Tây Tiến hào hoa, bi tráng.\"").andExpect(status().isOk());
        save(an, 1, "\"" + "x".repeat(5001) + "\"").andExpect(status().isBadRequest());

        attempt(post("/api/public/attempts/" + an.id + "/submit"), an.token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("pending_review"))
                .andExpect(jsonPath("$.revealed").value(false))
                .andExpect(jsonPath("$.score").value(nullValue()));
        attempt(get("/api/public/attempts/" + an.id + "/result"), an.token)
                .andExpect(jsonPath("$.status").value("pending_review"));

        perform(s.teacher, get("/api/assignments/" + s.assignmentId + "/analytics"))
                .andExpect(jsonPath("$.submittedCount").value(1))
                .andExpect(jsonPath("$.pendingReviewCount").value(1))
                .andExpect(jsonPath("$.averageScore").value(nullValue()))
                .andExpect(jsonPath("$.students[0].status").value("pending_review"))
                .andExpect(jsonPath("$.students[0].attemptId").value(an.id));

        String review = "/api/assignments/" + s.assignmentId + "/attempts/" + an.id;
        perform(s.teacher, get(review))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentName").value("An"))
                .andExpect(jsonPath("$.questions[*].correct", contains(true, null)))
                .andExpect(jsonPath("$.questions[1].answer").value("Người lính Tây Tiến hào hoa, bi tráng."));
        // Another teacher, or an attempt of another assignment, looks like a missing attempt.
        perform(signUpTeacher(), get(review)).andExpect(status().isNotFound());
        perform(s.teacher, get("/api/assignments/" + s.otherAssignmentId + "/attempts/" + an.id))
                .andExpect(status().isNotFound());
        // Only essays are marked by hand.
        perform(s.teacher, put(review + "/answers/0/review"), "{\"correct\": false}")
                .andExpect(status().isBadRequest());

        perform(s.teacher, put(review + "/answers/1/review"), "{\"correct\": true, \"feedback\": \"  Tốt  \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("submitted"))
                .andExpect(jsonPath("$.score").value(100))
                .andExpect(jsonPath("$.questions[1].feedback").value("Tốt"));
        attempt(get("/api/public/attempts/" + an.id + "/result"), an.token)
                .andExpect(jsonPath("$.revealed").value(true))
                .andExpect(jsonPath("$.score").value(100))
                .andExpect(jsonPath("$.questions[?(@.position == 1)].feedback", contains("Tốt")));

        // Changing the mark computes the score again.
        perform(s.teacher, put(review + "/answers/1/review"), "{\"correct\": false}")
                .andExpect(jsonPath("$.score").value(50))
                .andExpect(jsonPath("$.questions[1].feedback").value(nullValue()));

        // An essay left empty is just a wrong answer: no review needed.
        Started binh = start(s, 1);
        save(binh, 0, "0").andExpect(status().isOk());
        attempt(post("/api/public/attempts/" + binh.id + "/submit"), binh.token)
                .andExpect(jsonPath("$.status").value("submitted"))
                .andExpect(jsonPath("$.score").value(50));
    }

    @Test
    void filesGoThroughPresignedUrlsAndAreChecked() throws Exception {
        Setup s = setUp();
        Started an = start(s, 0);
        attempt(get("/api/public/attempts/" + an.id), an.token)
                .andExpect(jsonPath("$.fileUploadEnabled").value(true))
                .andExpect(jsonPath("$.files", hasSize(0)));

        // Wrong question, type or size is refused before any URL is handed out.
        requestUpload(an, 0, "image/png", PNG.length).andExpect(status().isBadRequest());
        requestUpload(an, 1, "application/zip", PNG.length).andExpect(status().isBadRequest());
        requestUpload(an, 1, "image/png", 10L * 1024 * 1024 + 1).andExpect(status().isBadRequest());

        Upload good = upload(an, "image/png", PNG);
        attempt(post("/api/public/attempts/" + an.id + "/files/" + good.id + "/complete"), an.token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("bai-lam.png"))
                .andExpect(jsonPath("$.position").value(1));

        // A program renamed to .png: the first bytes give it away, and it is deleted.
        Upload fake = upload(an, "image/png", EXE);
        attempt(post("/api/public/attempts/" + an.id + "/files/" + fake.id + "/complete"), an.token)
                .andExpect(status().isBadRequest());
        assertThat(storage.size(fake.key)).isEmpty();

        // Asked for a URL but never uploaded.
        String pending = requestUpload(an, 1, "image/png", PNG.length)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long pendingId = ((Number) JsonPath.read(pending, "$.fileId")).longValue();
        attempt(post("/api/public/attempts/" + an.id + "/files/" + pendingId + "/complete"), an.token)
                .andExpect(status().isBadRequest());
        attempt(delete("/api/public/attempts/" + an.id + "/files/" + pendingId), an.token)
                .andExpect(status().isNoContent());

        attempt(get("/api/public/attempts/" + an.id), an.token)
                .andExpect(jsonPath("$.files[*].id", contains((int) good.id)));

        // Only a file, no text: the essay still waits for the teacher.
        attempt(post("/api/public/attempts/" + an.id + "/submit"), an.token)
                .andExpect(jsonPath("$.status").value("pending_review"));
        requestUpload(an, 1, "image/png", PNG.length).andExpect(status().isConflict());

        String json = perform(s.teacher, get("/api/assignments/" + s.assignmentId + "/attempts/" + an.id))
                .andExpect(jsonPath("$.questions[1].answer").value(""))
                .andExpect(jsonPath("$.questions[1].files[0].fileName").value("bai-lam.png"))
                .andReturn().getResponse().getContentAsString();
        String downloadUrl = JsonPath.read(json, "$.questions[1].files[0].downloadUrl");
        HttpResponse<byte[]> download = HTTP.send(HttpRequest.newBuilder(URI.create(downloadUrl)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(download.statusCode()).isEqualTo(200);
        assertThat(download.body()).isEqualTo(PNG);
        assertThat(download.headers().firstValue("Content-Disposition")).hasValueSatisfying(
                value -> assertThat(value).startsWith("attachment"));

        // Retention: once the attempt is deleted, the job removes its objects from the bucket too.
        assertThat(storage.size(good.key)).contains((long) PNG.length);
        jdbc.update("UPDATE attempts SET started_at = now() - interval '91 days' WHERE id = ?", an.id);
        retentionJob.deleteOldAttempts();
        assertThat(storage.size(good.key)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM attempt_files WHERE object_key = ?", Long.class,
                good.key)).isZero();
    }

    @Test
    void essaysCannotBePlayedLive() throws Exception {
        Setup s = setUp();
        perform(s.teacher, post("/api/live"), "{\"quizId\": %d}".formatted(s.quizId))
                .andExpect(status().isConflict());
    }

    // --- helpers ---

    private record Setup(String teacher, long quizId, long assignmentId, long otherAssignmentId, List<String> codes) {
    }

    private record Started(long id, String token) {
    }

    private record Upload(long id, String key) {
    }

    /** A class with An and Bình, the essay quiz and two published assignments of it. */
    private Setup setUp() throws Exception {
        String teacher = signUpTeacher();
        String classJson = perform(teacher, post("/api/classes"), "{\"name\": \"12A1\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long classId = ((Number) JsonPath.read(classJson, "$.id")).longValue();
        String students = perform(teacher, post("/api/classes/" + classId + "/students"),
                "{\"names\": [\"An\", \"Bình\"]}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String quiz = perform(teacher, post("/api/quizzes"), QUIZ)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long quizId = ((Number) JsonPath.read(quiz, "$.id")).longValue();
        return new Setup(teacher, quizId, publish(teacher, classId, quizId), publish(teacher, classId, quizId),
                JsonPath.read(students, "$[*].accessCode"));
    }

    private long publish(String teacher, long classId, long quizId) throws Exception {
        String json = perform(teacher, post("/api/assignments"), """
                {"classId": %d, "quizId": %d, "title": "Bài viết số 1", "revealPolicy": "immediate"}"""
                .formatted(classId, quizId))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(json, "$.id")).longValue();
        perform(teacher, post("/api/assignments/" + id + "/publish")).andExpect(status().isOk());
        return id;
    }

    private Started start(Setup s, int student) throws Exception {
        String code = JsonPath.read(perform(s.teacher, get("/api/assignments/" + s.assignmentId))
                .andReturn().getResponse().getContentAsString(), "$.publicCode");
        String json = mvc.perform(post("/api/public/assignments/" + code + "/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accessCode\": \"" + s.codes.get(student) + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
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

    private ResultActions requestUpload(Started attempt, int position, String type, long size) throws Exception {
        return attempt(post("/api/public/attempts/" + attempt.id + "/answers/" + position + "/files")
                .contentType(MediaType.APPLICATION_JSON)
                // A Windows path, as some browsers send it: only the name is kept.
                .content("""
                        {"fileName": "C:\\\\fakepath\\\\bai-lam.png", "contentType": "%s", "size": %d}"""
                        .formatted(type, size)), attempt.token);
    }

    /** Asks for a URL and PUTs the bytes straight to the bucket, as the browser does. */
    private Upload upload(Started attempt, String type, byte[] bytes) throws Exception {
        String json = requestUpload(attempt, 1, type, bytes.length)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(json, "$.fileId")).longValue();
        HttpResponse<String> put = HTTP.send(HttpRequest.newBuilder(URI.create(JsonPath.read(json, "$.uploadUrl")))
                        .header("Content-Type", type)
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(bytes))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(put.statusCode()).as(put.body()).isEqualTo(200);
        return new Upload(id, jdbc.queryForObject("SELECT object_key FROM attempt_files WHERE id = ?", String.class,
                id));
    }

    private static byte[] withPadding(byte[] start) {
        byte[] bytes = Arrays.copyOf(start, 64);
        Arrays.fill(bytes, start.length, bytes.length, (byte) 7);
        return bytes;
    }
}
