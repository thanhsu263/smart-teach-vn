package com.smartteach.admin.controller;

import com.smartteach.admin.dto.AppSettings;
import com.smartteach.admin.dto.AppSettingsRequest;
import com.smartteach.admin.dto.KeepAliveRequest;
import com.smartteach.admin.dto.KeepAliveStatus;
import com.smartteach.admin.service.KeepAliveService;
import com.smartteach.admin.service.SettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin", description = "ADMIN role only")
public class AdminController {

    private final KeepAliveService keepAliveService;
    private final SettingsService settingsService;

    @GetMapping("/keep-alive")
    @Operation(summary = "Keep-alive switch and the result of the last ping")
    public KeepAliveStatus keepAlive() {
        return keepAliveService.status();
    }

    @PutMapping("/keep-alive")
    @Operation(summary = "Turn the keep-alive pinger on or off")
    public KeepAliveStatus setKeepAlive(@Valid @RequestBody KeepAliveRequest request) {
        return keepAliveService.setEnabled(request.enabled());
    }

    @GetMapping("/settings")
    @Operation(summary = "App-wide switches")
    public AppSettings settings() {
        return settingsService.settings();
    }

    @PutMapping("/settings")
    @Operation(summary = "Allow or forbid signed-in teachers to add their own tools")
    public AppSettings updateSettings(@Valid @RequestBody AppSettingsRequest request) {
        return settingsService.setUserToolsEnabled(request.userToolsEnabled());
    }
}
