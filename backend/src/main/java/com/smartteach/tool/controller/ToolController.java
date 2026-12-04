package com.smartteach.tool.controller;

import com.smartteach.common.security.CurrentUser;
import com.smartteach.tool.dto.ToolCatalogResponse;
import com.smartteach.tool.dto.ToolDataRequest;
import com.smartteach.tool.dto.ToolDataResponse;
import com.smartteach.tool.service.ToolService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Tools", description = "Classroom tools, open to everyone; saving to the account is Pro")
public class ToolController {

    private final ToolService toolService;

    @GetMapping("/api/public/tools")
    @Operation(summary = "Enabled tools in order; ones the caller may not use come back locked")
    public ToolCatalogResponse tools(@AuthenticationPrincipal Jwt jwt) {
        return toolService.catalog(jwt == null ? null : CurrentUser.id(jwt));
    }

    @GetMapping("/api/tools/{slug}/data")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Pro: the lists and settings I saved for a tool (all null if none yet)",
            description = "403 without the Pro plan.")
    public ToolDataResponse loadData(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug) {
        return toolService.loadData(CurrentUser.id(jwt), slug);
    }

    @PutMapping("/api/tools/{slug}/data")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Pro: save a tool's lists and settings to my account (a JSON object, at most 64 KB)",
            description = "403 without the Pro plan, 409 if saved from another tab since, 413 when too big.")
    public ToolDataResponse saveData(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug,
                                     @Valid @RequestBody ToolDataRequest request) {
        return toolService.saveData(CurrentUser.id(jwt), slug, request.data(), request.version());
    }
}
