package com.smartteach.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.smartteach.IntegrationTest;
import com.smartteach.user.entity.Role;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class BillingIntegrationTest extends IntegrationTest {

    private static final String ORDERS = "/api/billing/orders";

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void anyoneSeesThePlans() throws Exception {
        mvc.perform(get("/api/public/billing/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plans[0].plan").value("pro_month"))
                .andExpect(jsonPath("$.plans[0].days").value(30))
                .andExpect(jsonPath("$.plans[0].priceVnd").value(50_000))
                .andExpect(jsonPath("$.plans[1].plan").value("pro_year"))
                .andExpect(jsonPath("$.plans[1].priceVnd").value(500_000))
                .andExpect(jsonPath("$.checkoutEnabled").value(true));
    }

    @Test
    void payingAnOrderGivesPro() throws Exception {
        String teacher = signUpTeacher();
        perform(teacher, get("/api/me")).andExpect(jsonPath("$.pro").value(false));

        String code = createOrder(teacher, "pro_month");
        perform(teacher, get(ORDERS + "/" + code))
                .andExpect(jsonPath("$.status").value("pending"))
                .andExpect(jsonPath("$.amountVnd").value(50_000))
                .andExpect(jsonPath("$.checkoutUrl").value("/billing/checkout/" + code));

        perform(teacher, post(ORDERS + "/" + code + "/fake-pay"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("paid"))
                .andExpect(jsonPath("$.paidAt").exists())
                .andExpect(jsonPath("$.checkoutUrl").doesNotExist());

        String me = perform(teacher, get("/api/me"))
                .andExpect(jsonPath("$.pro").value(true))
                .andReturn().getResponse().getContentAsString();
        Instant until = Instant.parse(JsonPath.read(me, "$.proUntil"));
        assertThat(Duration.between(Instant.now(), until).toDays()).isBetween(29L, 30L);

        perform(teacher, get(ORDERS)).andExpect(jsonPath("$[0].code").value(code));
    }

    @Test
    void anOrderIsPaidOnlyOnce() throws Exception {
        String teacher = signUpTeacher();
        String code = createOrder(teacher, "pro_year");

        perform(teacher, post(ORDERS + "/" + code + "/fake-pay")).andExpect(status().isOk());
        Instant first = proUntil(teacher);
        perform(teacher, post(ORDERS + "/" + code + "/fake-pay")).andExpect(status().isConflict());

        assertThat(proUntil(teacher)).isEqualTo(first);
    }

    @Test
    void secondPurchaseAddsToTheCurrentPlan() throws Exception {
        String teacher = signUpTeacher();
        perform(teacher, post(ORDERS + "/" + createOrder(teacher, "pro_month") + "/fake-pay")).andExpect(status().isOk());
        Instant first = proUntil(teacher);

        perform(teacher, post(ORDERS + "/" + createOrder(teacher, "pro_month") + "/fake-pay")).andExpect(status().isOk());

        assertThat(Duration.between(first, proUntil(teacher))).isEqualTo(Duration.ofDays(30));
    }

    @Test
    void someoneElsesOrderIsNotFound() throws Exception {
        String code = createOrder(signUpTeacher(), "pro_month");
        String other = signUpTeacher();

        perform(other, get(ORDERS + "/" + code)).andExpect(status().isNotFound());
        perform(other, post(ORDERS + "/" + code + "/fake-pay")).andExpect(status().isNotFound());
        perform(other, post(ORDERS + "/" + code + "/cancel")).andExpect(status().isNotFound());
        perform(other, get("/api/me")).andExpect(jsonPath("$.pro").value(false));
    }

    @Test
    void cancelledOrderCannotBePaid() throws Exception {
        String teacher = signUpTeacher();
        String code = createOrder(teacher, "pro_month");

        perform(teacher, post(ORDERS + "/" + code + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"));
        perform(teacher, post(ORDERS + "/" + code + "/cancel")).andExpect(status().isConflict());
        perform(teacher, post(ORDERS + "/" + code + "/fake-pay")).andExpect(status().isConflict());
        perform(teacher, get("/api/me")).andExpect(jsonPath("$.pro").value(false));
    }

    @Test
    void expiredOrderCannotBePaid() throws Exception {
        String teacher = signUpTeacher();
        String code = createOrder(teacher, "pro_month");
        jdbc.update("update pro_orders set created_at = now() - interval '2 hours' where code = ?", code);

        perform(teacher, post(ORDERS + "/" + code + "/fake-pay")).andExpect(status().isConflict());
        perform(teacher, get("/api/me")).andExpect(jsonPath("$.pro").value(false));
    }

    @Test
    void unknownPlanIsBadRequest() throws Exception {
        perform(signUpTeacher(), post(ORDERS), """
                {"plan":"pro_forever"}""").andExpect(status().isBadRequest());
        mvc.perform(post(ORDERS)).andExpect(status().isUnauthorized());
    }

    @Test
    void adminGivesAndRemovesPro() throws Exception {
        String admin = signInAs(Role.ADMIN);
        String teacher = signUpTeacher();
        long id = userId(teacher);

        perform(admin, post("/api/admin/users/" + id + "/pro"), """
                {"days":7}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pro").value(true));
        perform(teacher, get("/api/me")).andExpect(jsonPath("$.pro").value(true));
        // The grant is kept in the teacher's history as a 0 VND order.
        perform(teacher, get(ORDERS))
                .andExpect(jsonPath("$[0].provider").value("admin"))
                .andExpect(jsonPath("$[0].amountVnd").value(0))
                .andExpect(jsonPath("$[0].days").value(7));

        perform(admin, delete("/api/admin/users/" + id + "/pro"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pro").value(false))
                .andExpect(jsonPath("$.proUntil").doesNotExist());
        perform(teacher, get("/api/me")).andExpect(jsonPath("$.pro").value(false));
    }

    @Test
    void grantRules() throws Exception {
        String admin = signInAs(Role.ADMIN);
        String teacher = signUpTeacher();
        long id = userId(teacher);

        perform(admin, post("/api/admin/users/" + id + "/pro"), """
                {"days":0}""").andExpect(status().isBadRequest());
        perform(admin, post("/api/admin/users/999999999/pro"), """
                {"days":30}""").andExpect(status().isNotFound());
        perform(teacher, post("/api/admin/users/" + id + "/pro"), """
                {"days":30}""").andExpect(status().isForbidden());
        perform(teacher, get("/api/admin/users")).andExpect(status().isForbidden());
    }

    @Test
    void adminFindsUsersByEmailOrName() throws Exception {
        String admin = signInAs(Role.ADMIN);
        String teacher = signUpTeacher();
        String email = JsonPath.read(perform(teacher, get("/api/me")).andReturn().getResponse().getContentAsString(),
                "$.email");

        perform(admin, get("/api/admin/users").param("q", email.substring(0, 20).toUpperCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].email").value(hasItem(email)))
                .andExpect(jsonPath("$.content[0].pro").value(false));
    }

    @Test
    void adminsCountAsPro() throws Exception {
        perform(signInAs(Role.ADMIN), get("/api/me")).andExpect(jsonPath("$.pro").value(true));
    }

    private String createOrder(String auth, String plan) throws Exception {
        String json = perform(auth, post(ORDERS), """
                {"plan":"%s"}""".formatted(plan))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.code");
    }

    private long userId(String auth) throws Exception {
        Number id = JsonPath.read(perform(auth, get("/api/me")).andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private Instant proUntil(String auth) throws Exception {
        return Instant.parse(JsonPath.read(perform(auth, get("/api/me")).andReturn().getResponse().getContentAsString(),
                "$.proUntil"));
    }
}
