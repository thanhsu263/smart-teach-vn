package com.smartteach.billing.controller;

import com.smartteach.billing.dto.GrantProRequest;
import com.smartteach.billing.service.BillingService;
import com.smartteach.common.security.CurrentUser;
import com.smartteach.user.dto.AdminUserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users/{id}/pro")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin", description = "ADMIN role only")
public class ProAdminController {

    private final BillingService billingService;

    @PostMapping
    @Operation(summary = "Give a user Pro days by hand", description = "Days are added to the current plan end.")
    public AdminUserResponse grant(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                   @Valid @RequestBody GrantProRequest request) {
        return billingService.grant(CurrentUser.id(jwt), id, request.days());
    }

    @DeleteMapping
    @Operation(summary = "End a user's Pro plan now")
    public AdminUserResponse revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return billingService.revoke(CurrentUser.id(jwt), id);
    }
}
