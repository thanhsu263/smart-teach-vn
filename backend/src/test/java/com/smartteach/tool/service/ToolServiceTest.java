package com.smartteach.tool.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.smartteach.admin.service.SettingsService;
import com.smartteach.common.exception.ApiException;
import com.smartteach.tool.config.ToolProperties;
import com.smartteach.tool.dto.CreateToolRequest;
import com.smartteach.tool.dto.ReorderToolsRequest;
import com.smartteach.tool.entity.Tool;
import com.smartteach.tool.entity.ToolAccess;
import com.smartteach.tool.entity.ToolKind;
import com.smartteach.tool.repository.ToolRepository;
import com.smartteach.tool.service.ToolService.Viewer;
import com.smartteach.user.service.UserService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ToolServiceTest {

    @Mock
    ToolRepository toolRepository;

    @Mock
    SettingsService settingsService;

    @Mock
    UserService userService;

    ToolService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-04T00:00:00Z"), ZoneOffset.UTC);
        service = new ToolService(toolRepository, null, settingsService, userService,
                new ToolProperties(List.of("docs.google.com", "www.youtube.com")), JsonMapper.shared(), clock);
    }

    @Test
    void accessRules() {
        Viewer teacher = new Viewer(true, false);
        Viewer pro = new Viewer(true, true);

        assertThat(ToolService.canUse(ToolAccess.PUBLIC, Viewer.ANONYMOUS)).isTrue();
        assertThat(ToolService.canUse(ToolAccess.ACCOUNT, Viewer.ANONYMOUS)).isFalse();
        assertThat(ToolService.canUse(ToolAccess.ACCOUNT, teacher)).isTrue();
        assertThat(ToolService.canUse(ToolAccess.PRO, teacher)).isFalse();
        assertThat(ToolService.canUse(ToolAccess.PRO, pro)).isTrue();
    }

    @Test
    void linksMayGoToAnyHttpsSite() {
        assertThat(service.checkUrl(ToolKind.LINK, " https://example.org/page?a=1 "))
                .isEqualTo("https://example.org/page?a=1");
    }

    @Test
    void rejectsUrlsThatAreNotPlainHttps() {
        for (String url : List.of("http://example.org", "javascript:alert(1)", "https:///nohost",
                "https://user:pass@example.org", "not a url", " ")) {
            assertBadRequest(() -> service.checkUrl(ToolKind.LINK, url));
        }
    }

    @Test
    void embedsOnlyFromAllowedHosts() {
        assertThat(service.checkUrl(ToolKind.EMBED, "https://DOCS.google.com/presentation/d/x"))
                .isEqualTo("https://DOCS.google.com/presentation/d/x");
        assertBadRequest(() -> service.checkUrl(ToolKind.EMBED, "https://evil.example.com/page"));
        // A look-alike host is not the allowed one.
        assertBadRequest(() -> service.checkUrl(ToolKind.EMBED, "https://docs.google.com.evil.io/x"));
    }

    @Test
    void cannotCreateBuiltInTools() {
        CreateToolRequest request = new CreateToolRequest("my-wheel", ToolKind.BUILT_IN, "Wheel", null, "wheel",
                "https://example.org", ToolAccess.PUBLIC);

        assertBadRequest(() -> service.create(request));
        verify(toolRepository, never()).save(any());
    }

    @Test
    void duplicateSlugIsConflict() {
        when(toolRepository.existsBySlug("padlet")).thenReturn(true);
        CreateToolRequest request = new CreateToolRequest("padlet", ToolKind.LINK, "Padlet", null, "link",
                "https://padlet.com", ToolAccess.PUBLIC);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void newToolGoesToTheEnd() {
        when(toolRepository.maxPosition()).thenReturn(7);
        when(toolRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        CreateToolRequest request = new CreateToolRequest("padlet", ToolKind.LINK, " Padlet ", null, "link",
                "https://padlet.com", ToolAccess.ACCOUNT);

        var created = service.create(request);

        assertThat(created.position()).isEqualTo(8);
        assertThat(created.name()).isEqualTo("Padlet");
        assertThat(created.description()).isEmpty();
        assertThat(created.enabled()).isTrue();
    }

    @Test
    void builtInToolsCannotBeDeleted() {
        Tool timer = tool(1L, "timer", ToolKind.BUILT_IN, 1);
        when(toolRepository.findById(1L)).thenReturn(Optional.of(timer));

        assertBadRequest(() -> service.delete(1L));
        verify(toolRepository, never()).delete(any());
    }

    @Test
    void reorderNeedsEveryToolOnce() {
        Tool a = tool(1L, "a", ToolKind.BUILT_IN, 1);
        Tool b = tool(2L, "b", ToolKind.LINK, 2);
        when(toolRepository.findAll()).thenReturn(List.of(a, b));

        assertBadRequest(() -> service.reorder(new ReorderToolsRequest(List.of(1L))));
        assertBadRequest(() -> service.reorder(new ReorderToolsRequest(List.of(1L, 1L))));

        service.reorder(new ReorderToolsRequest(List.of(2L, 1L)));
        assertThat(b.getPosition()).isEqualTo(1);
        assertThat(a.getPosition()).isEqualTo(2);
    }

    private static Tool tool(Long id, String slug, ToolKind kind, int position) {
        Tool tool = new Tool(slug, kind, slug, "", "dice", kind == ToolKind.BUILT_IN ? null : "https://example.org",
                ToolAccess.PUBLIC, position, Instant.EPOCH);
        ReflectionTestUtils.setField(tool, "id", id);
        return tool;
    }

    private static void assertBadRequest(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }
}
