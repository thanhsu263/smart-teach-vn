package com.smartteach.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.smartteach.IntegrationTest;
import com.smartteach.TestGoogleConfiguration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

class GoogleLoginIntegrationTest extends IntegrationTest {

    @Test
    void loginPageGetsTheClientId() throws Exception {
        mvc.perform(get("/api/auth/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.googleClientId").value(TestGoogleConfiguration.CLIENT_ID));
    }

    @Test
    void firstGoogleSignInCreatesATeacherAndTheNextOneFindsIt() throws Exception {
        String sub = UUID.randomUUID().toString();
        String email = "google-" + sub + "@gmail.com";

        MvcResult first = google(TestGoogleConfiguration.idToken(sub, email))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.fullName").value("Cô Google"))
                .andExpect(jsonPath("$.user.role").value("TEACHER"))
                .andReturn();
        assertThat(first.getResponse().getCookie("refresh_token")).isNotNull();
        Integer id = JsonPath.read(first.getResponse().getContentAsString(), "$.user.id");

        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, bearer(first)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
        // Same Google account, even after its email changed: same SmartTeach account.
        google(TestGoogleConfiguration.idToken(sub, "renamed-" + email))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(id))
                .andExpect(jsonPath("$.user.email").value(email));
    }

    @Test
    void accountMadeWithGoogleCannotSignInWithAPassword() throws Exception {
        String sub = UUID.randomUUID().toString();
        String email = "google-" + sub + "@gmail.com";
        google(TestGoogleConfiguration.idToken(sub, email)).andExpect(status().isOk());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"timing-equaliser-not-a-real-password\"}".formatted(email)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void googleSignInLinksTheAccountWithTheSameEmailAndThePasswordStillWorks() throws Exception {
        String email = "linked-" + UUID.randomUUID() + "@gmail.com";
        String body = "{\"email\":\"%s\",\"password\":\"Secret123!\",\"fullName\":\"Cô Lan\"}".formatted(email);
        String json = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(json, "$.user.id");

        google(TestGoogleConfiguration.idToken(UUID.randomUUID().toString(), email.toUpperCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(id))
                .andExpect(jsonPath("$.user.fullName").value("Cô Lan"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"Secret123!\"}".formatted(email)))
                .andExpect(status().isOk());

        // A second Google account with the same email cannot take over the linked account.
        google(TestGoogleConfiguration.idToken(UUID.randomUUID().toString(), email))
                .andExpect(status().isConflict());
    }

    @Test
    void refusesBadTokensAndUnverifiedEmails() throws Exception {
        String sub = UUID.randomUUID().toString();
        google("not-a-jwt").andExpect(status().isUnauthorized());
        google(TestGoogleConfiguration.idToken(sub, "a@gmail.com",
                c -> c.audience(List.of("other-app")))).andExpect(status().isUnauthorized());
        google(TestGoogleConfiguration.idToken(sub, "a@example.com",
                c -> c.claim("email_verified", false))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    private ResultActions google(String idToken) throws Exception {
        return mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                .content("{\"credential\":\"%s\"}".formatted(idToken)));
    }

    private static String bearer(MvcResult result) throws Exception {
        return "Bearer " + JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }
}
