package com.smartteach.tool.controller;

import com.smartteach.tool.dto.ToolCatalogResponse;
import com.smartteach.tool.service.ToolService;
import com.smartteach.tool.service.ToolService.Viewer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Tools", description = "Classroom tools, open to everyone")
public class ToolController {

    private final ToolService toolService;

    @GetMapping("/api/public/tools")
    @Operation(summary = "Enabled tools in order; ones the caller may not use come back locked")
    public ToolCatalogResponse tools(@AuthenticationPrincipal Jwt jwt) {
        Viewer viewer = jwt == null
                ? Viewer.ANONYMOUS
                : new Viewer(true, "ADMIN".equals(jwt.getClaimAsString("role")));
        return toolService.catalog(viewer);
    }
}
