package com.smartteach.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.smartteach.IntegrationTest;
import com.smartteach.admin.service.SettingsService;
import com.smartteach.tool.entity.Tool;
import com.smartteach.tool.entity.ToolAccess;
import com.smartteach.tool.repository.ToolRepository;
import com.smartteach.user.entity.Role;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ToolIntegrationTest extends IntegrationTest {

    private static final String PUBLIC_URL = "/api/public/tools";
    private static final String ADMIN_URL = "/api/admin/tools";
    private static final List<String> SEED_ORDER =
            List.of("spinner", "groups", "timer", "noise", "seating", "random", "qr");

    @Autowired
    ToolRepository toolRepository;

    @Autowired
    SettingsService settingsService;

    @AfterEach
    void cleanUp() {
        // The database is shared with the other integration tests: drop added tools, restore the seed.
        toolRepository.findAll().forEach(tool -> {
            if (!tool.isBuiltIn()) {
                toolRepository.delete(tool);
            }
        });
        List<Tool> builtIns = toolRepository.findAll();
        for (Tool tool : builtIns) {
            tool.setEnabled(true);
            tool.setPosition(SEED_ORDER.indexOf(tool.getSlug()) + 1);
            tool.setAccess(ToolAccess.PUBLIC);
        }
        toolRepository.saveAll(builtIns);
        settingsService.setUserToolsEnabled(false);
    }

    @Test
    void anyoneSeesTheBuiltInTools() throws Exception {
        mvc.perform(get(PUBLIC_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tools[*].slug").value(
                        hasItems("spinner", "groups", "timer", "noise", "seating", "random", "qr")))
                .andExpect(jsonPath("$.tools[0].slug").value("spinner"))
                .andExpect(jsonPath("$.tools[0].kind").value("built_in"))
                .andExpect(jsonPath("$.tools[0].access").value("public"))
                .andExpect(jsonPath("$.tools[0].locked").value(false))
                .andExpect(jsonPath("$.userToolsEnabled").value(false));
    }

    @Test
    void accountToolIsLockedForGuestsAndOpenForTeachers() throws Exception {
        String admin = signInAs(Role.ADMIN);
        perform(admin, post(ADMIN_URL), """
                {"slug":"padlet","kind":"link","name":"Padlet","description":"Bảng ý kiến",
                 "icon":"link","url":"https://padlet.com","access":"account"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.position").value(8));

        mvc.perform(get(PUBLIC_URL))
                .andExpect(jsonPath("$.tools[?(@.slug == 'padlet')].locked").value(hasItem(true)))
                .andExpect(jsonPath("$.tools[?(@.slug == 'padlet')].url").value(hasItem((Object) null)));

        perform(signUpTeacher(), get(PUBLIC_URL))
                .andExpect(jsonPath("$.tools[?(@.slug == 'padlet')].locked").value(hasItem(false)))
                .andExpect(jsonPath("$.tools[?(@.slug == 'padlet')].url").value(hasItem("https://padlet.com")));
    }

    @Test
    void proToolIsLockedForFreeTeachersAndOpenWithPro() throws Exception {
        Tool qr = slug("qr");
        String admin = signInAs(Role.ADMIN);
        perform(admin, put(ADMIN_URL + "/" + qr.getId()), updateBody("Tạo mã QR", "pro", true, qr))
                .andExpect(status().isOk());
        String teacher = signUpTeacher();

        perform(teacher, get(PUBLIC_URL))
                .andExpect(jsonPath("$.tools[?(@.slug == 'qr')].locked").value(hasItem(true)));
        perform(admin, get(PUBLIC_URL))
                .andExpect(jsonPath("$.tools[?(@.slug == 'qr')].locked").value(hasItem(false)));

        givePro(admin, teacher);
        perform(teacher, get(PUBLIC_URL))
                .andExpect(jsonPath("$.tools[?(@.slug == 'qr')].locked").value(hasItem(false)));
    }

    @Test
    void savingToolDataNeedsPro() throws Exception {
        String teacher = signUpTeacher();

        perform(teacher, get("/api/tools/spinner/data")).andExpect(status().isForbidden());
        perform(teacher, put("/api/tools/spinner/data"), """
                {"data":{"names":["An"]}}""").andExpect(status().isForbidden());
        mvc.perform(get("/api/tools/spinner/data")).andExpect(status().isUnauthorized());
    }

    @Test
    void proTeacherSavesAndLoadsToolData() throws Exception {
        String teacher = signUpTeacher();
        givePro(signInAs(Role.ADMIN), teacher);

        perform(teacher, get("/api/tools/spinner/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.version").doesNotExist());

        perform(teacher, put("/api/tools/spinner/data"), """
                {"data":{"names":["Nguyễn Văn An","Trần Thị Bình"],"spinner.removeWinner":true}}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(0));
        perform(teacher, put("/api/tools/spinner/data"), """
                {"data":{"names":["Lê Văn Cường"]},"version":0}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));

        perform(teacher, get("/api/tools/spinner/data"))
                .andExpect(jsonPath("$.data.names[0]").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.version").value(1));
        // Another teacher's saved tools are separate.
        String other = signUpTeacher();
        givePro(signInAs(Role.ADMIN), other);
        perform(other, get("/api/tools/spinner/data")).andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void savedToolDataRules() throws Exception {
        String teacher = signUpTeacher();
        givePro(signInAs(Role.ADMIN), teacher);
        perform(teacher, put("/api/tools/timer/data"), """
                {"data":{"timer.seconds":300}}""").andExpect(status().isOk());

        // Saved from another tab since version 0 was read.
        perform(teacher, put("/api/tools/timer/data"), """
                {"data":{"timer.seconds":60},"version":0}""").andExpect(status().isOk());
        perform(teacher, put("/api/tools/timer/data"), """
                {"data":{"timer.seconds":90},"version":0}""").andExpect(status().isConflict());

        perform(teacher, put("/api/tools/timer/data"), """
                {"data":["not","an","object"],"version":1}""").andExpect(status().isBadRequest());
        perform(teacher, put("/api/tools/no-such-tool/data"), """
                {"data":{}}""").andExpect(status().isNotFound());
        String big = "x".repeat(70 * 1024);
        perform(teacher, put("/api/tools/timer/data"), """
                {"data":{"note":"%s"},"version":1}""".formatted(big)).andExpect(status().is(413));
    }

    private void givePro(String admin, String teacher) throws Exception {
        String me = perform(teacher, get("/api/me")).andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(me, "$.id");
        perform(admin, post("/api/admin/users/" + id + "/pro"), """
                {"days":30}""").andExpect(status().isOk());
    }

    @Test
    void turnedOffToolIsHiddenFromThePage() throws Exception {
        Tool noise = slug("noise");
        perform(signInAs(Role.ADMIN), put(ADMIN_URL + "/" + noise.getId()), updateBody("Đo độ ồn", "public", false, noise))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mvc.perform(get(PUBLIC_URL)).andExpect(jsonPath("$.tools[*].slug").value(not(hasItem("noise"))));
        perform(signInAs(Role.ADMIN), get(ADMIN_URL)).andExpect(jsonPath("$[*].slug").value(hasItem("noise")));
    }

    @Test
    void staleVersionIs409() throws Exception {
        Tool timer = slug("timer");
        String admin = signInAs(Role.ADMIN);
        // Both requests carry the version read before the first one; the first changes the name, so it bumps the version.
        perform(admin, put(ADMIN_URL + "/" + timer.getId()), updateBody("Đồng hồ", "public", true, timer))
                .andExpect(status().isOk());
        perform(admin, put(ADMIN_URL + "/" + timer.getId()), updateBody("Bấm giờ", "public", true, timer))
                .andExpect(status().isConflict());
    }

    @Test
    void embedFromUnknownSiteIsRejected() throws Exception {
        perform(signInAs(Role.ADMIN), post(ADMIN_URL), """
                {"slug":"bad-embed","kind":"embed","name":"Trang lạ","icon":"embed",
                 "url":"https://evil.example.com/","access":"public"}""")
                .andExpect(status().isBadRequest());
        perform(signInAs(Role.ADMIN), post(ADMIN_URL), """
                {"slug":"slides","kind":"embed","name":"Slide","icon":"embed",
                 "url":"https://docs.google.com/presentation/d/abc/embed","access":"public"}""")
                .andExpect(status().isCreated());
    }

    @Test
    void builtInToolCannotBeDeletedButAddedOnesCan() throws Exception {
        String admin = signInAs(Role.ADMIN);
        perform(admin, delete(ADMIN_URL + "/" + slug("spinner").getId())).andExpect(status().isBadRequest());

        String json = perform(admin, post(ADMIN_URL), """
                {"slug":"geogebra","kind":"link","name":"GeoGebra","icon":"link",
                 "url":"https://www.geogebra.org/calculator","access":"public"}""")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(json, "$.id");

        perform(admin, delete(ADMIN_URL + "/" + id)).andExpect(status().isNoContent());
        assertThat(toolRepository.existsBySlug("geogebra")).isFalse();
    }

    @Test
    void adminReordersTheTools() throws Exception {
        List<Long> ids = new ArrayList<>(toolRepository.findAllByOrderByPositionAscIdAsc().stream().map(Tool::getId).toList());
        Collections.reverse(ids);
        String body = ids.stream().map(String::valueOf).collect(Collectors.joining(",", "{\"ids\":[", "]}"));

        perform(signInAs(Role.ADMIN), put(ADMIN_URL + "/order"), body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].slug").value("qr"));
        mvc.perform(get(PUBLIC_URL)).andExpect(jsonPath("$.tools[0].slug").value("qr"));
    }

    @Test
    void teachersCannotManageTools() throws Exception {
        String teacher = signUpTeacher();
        perform(teacher, get(ADMIN_URL)).andExpect(status().isForbidden());
        perform(teacher, post(ADMIN_URL), """
                {"slug":"x","kind":"link","name":"X","icon":"link","url":"https://example.org","access":"public"}""")
                .andExpect(status().isForbidden());
        perform(teacher, put("/api/admin/settings"), "{\"userToolsEnabled\":true}").andExpect(status().isForbidden());
    }

    @Test
    void adminSwitchesUserToolsOn() throws Exception {
        perform(signInAs(Role.ADMIN), put("/api/admin/settings"), "{\"userToolsEnabled\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userToolsEnabled").value(true));
        mvc.perform(get(PUBLIC_URL)).andExpect(jsonPath("$.userToolsEnabled").value(true));
    }

    private Tool slug(String slug) {
        return toolRepository.findAll().stream().filter(t -> t.getSlug().equals(slug)).findFirst().orElseThrow();
    }

    private static String updateBody(String name, String access, boolean enabled, Tool tool) {
        return """
                {"name":"%s","description":"%s","icon":"%s","access":"%s","enabled":%s,"version":%d}"""
                .formatted(name, tool.getDescription(), tool.getIcon(), access, enabled, tool.getVersion());
    }
}
