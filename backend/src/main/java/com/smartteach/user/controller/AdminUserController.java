package com.smartteach.user.controller;

import com.smartteach.common.dto.PageResponse;
import com.smartteach.user.dto.AdminUserResponse;
import com.smartteach.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin", description = "ADMIN role only")
public class AdminUserController {

    private final UserService userService;

    @GetMapping("/api/admin/users")
    @Operation(summary = "Find users by part of the email or name, newest first, with their Pro status")
    public PageResponse<AdminUserResponse> search(@RequestParam(required = false) String q,
                                                  @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return userService.search(q, pageable);
    }
}
