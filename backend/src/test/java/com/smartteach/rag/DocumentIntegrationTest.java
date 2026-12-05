package com.smartteach.rag;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.smartteach.IntegrationTest;
import com.smartteach.user.entity.Role;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

class DocumentIntegrationTest extends IntegrationTest {

    private static final String DOCUMENTS = "/api/documents";
    private static final String RULES = """
            Quy chế kiểm tra học kỳ của trường.
            Học sinh vắng kiểm tra có phép được làm bài kiểm tra bù trong vòng hai tuần.
            Học sinh dùng điện thoại trong giờ kiểm tra bị nhận điểm không.""";

    @Test
    void proTeacherAsksTheirOwnDocuments() throws Exception {
        String teacher = proTeacher();

        String json = addText(teacher, "Quy chế kiểm tra", RULES)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Quy chế kiểm tra"))
                .andExpect(jsonPath("$.charCount").value(RULES.strip().length()))
                .andExpect(jsonPath("$.chunkCount").value(1))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(json, "$.id");

        perform(teacher, get(DOCUMENTS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.limit").value(20))
                .andExpect(jsonPath("$.maxChars").value(100_000))
                .andExpect(jsonPath("$.documents[0].id").value(id));

        ask(teacher, "Vắng kiểm tra có phép thì làm bài bù trong bao lâu?")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(containsString("Quy chế kiểm tra")))
                .andExpect(jsonPath("$.sources[0].title").value("Quy chế kiểm tra"))
                .andExpect(jsonPath("$.sources[0].excerpt").value(containsString("hai tuần")));

        perform(teacher, delete(DOCUMENTS + "/" + id)).andExpect(status().isNoContent());
        perform(teacher, get(DOCUMENTS)).andExpect(jsonPath("$.documents").isEmpty());
        ask(teacher, "Vắng kiểm tra có phép thì sao?")
                .andExpect(jsonPath("$.answer").value(containsString("chưa tìm thấy")))
                .andExpect(jsonPath("$.sources").isEmpty());
    }

    @Test
    void uploadsTextAndWordFiles() throws Exception {
        String teacher = proTeacher();
        MockMultipartFile text = new MockMultipartFile("file", "de-cuong-hk1.txt", "text/plain",
                RULES.getBytes(StandardCharsets.UTF_8));

        upload(teacher, text, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("de-cuong-hk1"));
        upload(teacher, text, "Đề cương")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Đề cương"));

        MockMultipartFile pdf = new MockMultipartFile("file", "de.pdf", "application/pdf", new byte[] {'%', 'P', 'D', 'F'});
        upload(teacher, pdf, null).andExpect(status().isBadRequest());
    }

    @Test
    void documentsArePrivate() throws Exception {
        String owner = proTeacher();
        String json = addText(owner, "Bí mật của tổ Toán", "Đề kiểm tra giữa kỳ có câu hình học không gian.")
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(json, "$.id");

        String other = proTeacher();
        perform(other, get(DOCUMENTS)).andExpect(jsonPath("$.documents").isEmpty());
        perform(other, delete(DOCUMENTS + "/" + id)).andExpect(status().isNotFound());
        ask(other, "Đề kiểm tra giữa kỳ có câu hình học không gian không?")
                .andExpect(jsonPath("$.sources").isEmpty());

        // The public help bot never reads teachers' documents either.
        mvc.perform(post("/api/public/help/chat").contentType("application/json").content("""
                        {"messages":[{"role":"user","content":"Bí mật của tổ Toán: đề kiểm tra giữa kỳ hình học"}]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sources[*].title", everyItem(not("Bí mật của tổ Toán"))));
        perform(owner, get(DOCUMENTS)).andExpect(jsonPath("$.documents[*].title", hasItem("Bí mật của tổ Toán")));
    }

    @Test
    void freeTeachersCanListButNotUploadOrAsk() throws Exception {
        String teacher = signUpTeacher();

        perform(teacher, get(DOCUMENTS)).andExpect(status().isOk()).andExpect(jsonPath("$.documents").isEmpty());
        addText(teacher, "Tài liệu", RULES).andExpect(status().isForbidden());
        upload(teacher, new MockMultipartFile("file", "a.txt", "text/plain", RULES.getBytes(StandardCharsets.UTF_8)), null)
                .andExpect(status().isForbidden());
        ask(teacher, "Câu hỏi").andExpect(status().isForbidden());
        perform(teacher, delete(DOCUMENTS + "/999999")).andExpect(status().isNotFound());
    }

    @Test
    void enforcesTheLimits() throws Exception {
        String teacher = proTeacher();

        addText(teacher, "Quá dài", "chữ ".repeat(25_001)).andExpect(status().is(413));
        addText(teacher, "Trống", "   ").andExpect(status().isBadRequest());
        addText(teacher, "x".repeat(201), RULES).andExpect(status().isBadRequest());

        for (int i = 0; i < 20; i++) {
            addText(teacher, "Tài liệu " + i, "Nội dung số " + i).andExpect(status().isCreated());
        }
        addText(teacher, "Tài liệu 21", RULES)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("at most 20")));
    }

    private String proTeacher() throws Exception {
        String teacher = signUpTeacher();
        String me = perform(teacher, get("/api/me")).andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(me, "$.id");
        perform(signInAs(Role.ADMIN), post("/api/admin/users/" + id + "/pro"), """
                {"days":30}""").andExpect(status().isOk());
        return teacher;
    }

    private ResultActions addText(String auth, String title, String text) throws Exception {
        return perform(auth, post(DOCUMENTS), """
                {"title":"%s","text":"%s"}""".formatted(title, text.replace("\n", "\\n")));
    }

    private ResultActions upload(String auth, MockMultipartFile file, String title) throws Exception {
        // The multipart builder is not a MockHttpServletRequestBuilder in Spring 7, so perform() cannot take it.
        MockMultipartHttpServletRequestBuilder request = multipart(DOCUMENTS).file(file);
        if (title != null) {
            request.param("title", title);
        }
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, auth));
    }

    private ResultActions ask(String auth, String question) throws Exception {
        return perform(auth, post(DOCUMENTS + "/chat"), """
                {"messages":[{"role":"user","content":"%s"}]}""".formatted(question));
    }
}
