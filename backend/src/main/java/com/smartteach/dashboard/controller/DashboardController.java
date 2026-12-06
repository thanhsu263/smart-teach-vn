package com.smartteach.dashboard.controller;

import com.smartteach.common.security.CurrentUser;
import com.smartteach.dashboard.dto.DashboardSummaryResponse;
import com.smartteach.dashboard.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    @Operation(summary = "Counts for my dashboard: classes, students, open assignments, attempts waiting for review")
    public DashboardSummaryResponse summary(@AuthenticationPrincipal Jwt jwt) {
        return dashboardService.summary(CurrentUser.id(jwt));
    }
}
