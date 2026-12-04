package com.smartteach.tool.service;

import com.smartteach.admin.service.SettingsService;
import com.smartteach.common.exception.ApiException;
import com.smartteach.tool.config.ToolProperties;
import com.smartteach.tool.dto.AdminToolResponse;
import com.smartteach.tool.dto.CreateToolRequest;
import com.smartteach.tool.dto.ReorderToolsRequest;
import com.smartteach.tool.dto.ToolCatalogResponse;
import com.smartteach.tool.dto.ToolDataResponse;
import com.smartteach.tool.dto.ToolResponse;
import com.smartteach.tool.dto.UpdateToolRequest;
import com.smartteach.tool.entity.Tool;
import com.smartteach.tool.entity.ToolAccess;
import com.smartteach.tool.entity.ToolData;
import com.smartteach.tool.entity.ToolKind;
import com.smartteach.tool.repository.ToolDataRepository;
import com.smartteach.tool.repository.ToolRepository;
import com.smartteach.user.service.UserService;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class ToolService {

    /** A saved tool holds name lists and settings; 64 KB is about 3000 student names. */
    static final int MAX_DATA_BYTES = 64 * 1024;

    private final ToolRepository toolRepository;
    private final ToolDataRepository toolDataRepository;
    private final SettingsService settingsService;
    private final UserService userService;
    private final ToolProperties properties;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    /** Who is looking at the tools page. Pro includes admins. */
    record Viewer(boolean signedIn, boolean pro) {

        static final Viewer ANONYMOUS = new Viewer(false, false);
    }

    /** @param userId null for a visitor who is not signed in */
    @Transactional(readOnly = true)
    public ToolCatalogResponse catalog(Long userId) {
        Viewer viewer = userId == null ? Viewer.ANONYMOUS : new Viewer(true, userService.hasPro(userId));
        List<ToolResponse> tools = toolRepository.findByEnabledTrueOrderByPositionAscIdAsc().stream()
                .map(tool -> ToolResponse.of(tool, !canUse(tool.getAccess(), viewer)))
                .toList();
        return new ToolCatalogResponse(tools, settingsService.settings().userToolsEnabled());
    }

    static boolean canUse(ToolAccess access, Viewer viewer) {
        return switch (access) {
            case PUBLIC -> true;
            case ACCOUNT -> viewer.signedIn();
            case PRO -> viewer.pro();
        };
    }

    /** Saving to the account is a Pro feature; without Pro the tools keep their data in the browser. */
    @Transactional(readOnly = true)
    public ToolDataResponse loadData(Long userId, String slug) {
        requirePro(userId);
        requireTool(slug);
        return toolDataRepository.findByUserIdAndToolSlug(userId, slug)
                .map(this::toResponse)
                .orElse(ToolDataResponse.EMPTY);
    }

    @Transactional
    public ToolDataResponse saveData(Long userId, String slug, JsonNode data, Long version) {
        requirePro(userId);
        requireTool(slug);
        if (!data.isObject()) {
            throw ApiException.badRequest("data must be a JSON object");
        }
        String json = jsonMapper.writeValueAsString(data);
        if (json.getBytes(StandardCharsets.UTF_8).length > MAX_DATA_BYTES) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "Saved tool data is limited to 64 KB");
        }
        ToolData saved = toolDataRepository.findByUserIdAndToolSlug(userId, slug)
                .orElseGet(() -> new ToolData(userId, slug));
        if (saved.getId() != null) {
            ApiException.checkVersion(version, saved.getVersion());
        }
        saved.replace(json, clock.instant());
        return toResponse(toolDataRepository.saveAndFlush(saved));
    }

    private void requirePro(Long userId) {
        if (!userService.hasPro(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Saving tools to your account needs the Pro plan");
        }
    }

    private void requireTool(String slug) {
        if (!toolRepository.existsBySlug(slug)) {
            throw ApiException.notFound("Tool not found");
        }
    }

    private ToolDataResponse toResponse(ToolData saved) {
        return new ToolDataResponse(jsonMapper.readTree(saved.getData()), saved.getVersion(), saved.getUpdatedAt());
    }

    @Transactional(readOnly = true)
    public List<AdminToolResponse> list() {
        return toolRepository.findAllByOrderByPositionAscIdAsc().stream().map(AdminToolResponse::of).toList();
    }

    @Transactional
    public AdminToolResponse create(CreateToolRequest request) {
        if (request.kind() == ToolKind.BUILT_IN) {
            throw ApiException.badRequest("Built-in tools come with the app; add a link or embed instead");
        }
        if (toolRepository.existsBySlug(request.slug())) {
            throw ApiException.conflict("A tool with this slug already exists");
        }
        String url = checkUrl(request.kind(), request.url());
        Tool tool = new Tool(request.slug(), request.kind(), request.name().strip(),
                description(request.description()), request.icon(), url, request.access(),
                toolRepository.maxPosition() + 1, clock.instant());
        return AdminToolResponse.of(toolRepository.save(tool));
    }

    @Transactional
    public AdminToolResponse update(Long id, UpdateToolRequest request) {
        Tool tool = find(id);
        ApiException.checkVersion(request.version(), tool.getVersion());
        tool.setName(request.name().strip());
        tool.setDescription(description(request.description()));
        tool.setIcon(request.icon());
        tool.setAccess(request.access());
        tool.setEnabled(request.enabled());
        if (!tool.isBuiltIn()) {
            tool.setUrl(checkUrl(tool.getKind(), request.url()));
        }
        return AdminToolResponse.of(toolRepository.saveAndFlush(tool));
    }

    @Transactional
    public void delete(Long id) {
        Tool tool = find(id);
        if (tool.isBuiltIn()) {
            throw ApiException.badRequest("Built-in tools cannot be deleted; turn them off instead");
        }
        toolRepository.delete(tool);
    }

    /** Positions become 1..n in the given order. The list must hold every tool exactly once. */
    @Transactional
    public List<AdminToolResponse> reorder(ReorderToolsRequest request) {
        Map<Long, Tool> byId = toolRepository.findAll().stream()
                .collect(Collectors.toMap(Tool::getId, Function.identity()));
        List<Long> ids = request.ids();
        if (ids.size() != byId.size() || !new HashSet<>(ids).equals(byId.keySet())) {
            throw ApiException.badRequest("The order must list every tool once; reload and try again");
        }
        for (int i = 0; i < ids.size(); i++) {
            byId.get(ids.get(i)).setPosition(i + 1);
        }
        toolRepository.flush();
        return list();
    }

    /**
     * Only https, so the page never loads mixed-content or script URLs. An iframe runs the other site
     * inside ours, so embeds are limited to the hosts in app.tools.embed-hosts.
     */
    String checkUrl(ToolKind kind, String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("URL is required");
        }
        URI uri;
        try {
            uri = new URI(raw.strip());
        } catch (URISyntaxException e) {
            throw ApiException.badRequest("URL is not valid");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
            throw ApiException.badRequest("URL must start with https:// and have a host");
        }
        if (kind == ToolKind.EMBED
                && properties.embedHosts().stream().noneMatch(host -> host.equalsIgnoreCase(uri.getHost()))) {
            throw ApiException.badRequest("This site cannot be embedded. Allowed: "
                    + String.join(", ", properties.embedHosts()));
        }
        return uri.toString();
    }

    private Tool find(Long id) {
        return toolRepository.findById(id).orElseThrow(() -> ApiException.notFound("Tool not found"));
    }

    private static String description(String value) {
        return value == null ? "" : value.strip();
    }
}
