package com.smartteach;

import static com.smartteach.common.spreadsheet.TestWorkbooks.template;
import static com.smartteach.common.spreadsheet.TestWorkbooks.xlsx;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.smartteach.common.spreadsheet.SpreadsheetReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

/** Student list and quiz import over HTTP: preview, save, wrong files, other teachers. */
class SpreadsheetIntegrationTest extends IntegrationTest {

    @Test
    void studentListPreviewThenImport() throws Exception {
        String teacher = signUpTeacher();
        long classId = createClass(teacher);
        String url = "/api/classes/" + classId + "/students/import";

        upload(teacher, url + "?dryRun=true", "danh-sach.xlsx", template("student-list-template.xlsx"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dryRun").value(true))
                .andExpect(jsonPath("$.names", hasSize(3)))
                .andExpect(jsonPath("$.students", hasSize(0)));
        perform(teacher, get("/api/classes/" + classId + "/students")).andExpect(jsonPath("$", hasSize(0)));

        upload(teacher, url, "lop.csv", template("student-list-example.csv"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.students", hasSize(3)))
                .andExpect(jsonPath("$.students[0].name").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.students[0].accessCode").exists());
        perform(teacher, get("/api/classes/" + classId + "/students")).andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void wrongStudentFilesSaveNothing() throws Exception {
        String teacher = signUpTeacher();
        long classId = createClass(teacher);
        String url = "/api/classes/" + classId + "/students/import";

        upload(teacher, url, "lop.xlsx", xlsx(new String[] {"Họ và tên"}, new String[] {"An"},
                new String[] {"x".repeat(101)}))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The file has errors; nothing was saved"))
                .andExpect(jsonPath("$.rowErrors[0].row").value(3))
                .andExpect(jsonPath("$.rowErrors[0].field").value("name"))
                .andExpect(jsonPath("$.rowErrors[0].message").exists());
        upload(teacher, url, "anh.xlsx", new byte[] {(byte) 0x89, 'P', 'N', 'G'})
                .andExpect(status().isBadRequest());
        upload(teacher, url, "lon.xlsx", new byte[(int) SpreadsheetReader.MAX_FILE_BYTES + 1])
                .andExpect(status().is(413));
        perform(teacher, get("/api/classes/" + classId + "/students")).andExpect(jsonPath("$", hasSize(0)));

        String other = signUpTeacher();
        upload(other, url, "lop.xlsx", template("student-list-template.xlsx")).andExpect(status().isNotFound());
    }

    @Test
    void quizImportCreatesAQuizNamedAfterTheFile() throws Exception {
        String teacher = signUpTeacher();

        upload(teacher, "/api/quizzes/import?dryRun=true", "x.xlsx", template("quiz-template.xlsx"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quizId").doesNotExist())
                .andExpect(jsonPath("$.questions", hasSize(4)));
        perform(teacher, get("/api/quizzes")).andExpect(jsonPath("$.totalElements").value(0));

        String json = upload(teacher, "/api/quizzes/import", "Lịch sử 11.xlsx", template("quiz-template.xlsx"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Lịch sử 11"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long quizId = ((Number) JsonPath.read(json, "$.quizId")).longValue();
        perform(teacher, get("/api/quizzes/" + quizId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions", hasSize(4)))
                .andExpect(jsonPath("$.questions[3].acceptedAnswers[0]").value("Nguyễn Du"));

        upload(teacher, "/api/quizzes/import", "sai.xlsx",
                xlsx(new String[] {"Loại", "Câu hỏi"}, new String[] {"single", "?", "a", "b", null, null, null, null, "G"}))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.rowErrors[0].row").value(2))
                .andExpect(jsonPath("$.rowErrors[0].field").value("correct"));
    }

    @Test
    void importNeedsSignIn() throws Exception {
        mvc.perform(multipart("/api/quizzes/import").file(file("x.xlsx", template("quiz-template.xlsx"))))
                .andExpect(status().isUnauthorized());
    }

    private long createClass(String teacher) throws Exception {
        String json = perform(teacher, post("/api/classes"), "{\"name\":\"10A1\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private ResultActions upload(String auth, String url, String name, byte[] content) throws Exception {
        // The multipart builder is not a MockHttpServletRequestBuilder in Spring 7, so perform() cannot take it.
        return mvc.perform(multipart(url).file(file(name, content)).header(HttpHeaders.AUTHORIZATION, auth));
    }

    private static MockMultipartFile file(String name, byte[] content) {
        return new MockMultipartFile("file", name, "application/octet-stream", content);
    }
}
