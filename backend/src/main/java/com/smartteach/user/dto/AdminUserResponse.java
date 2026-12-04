package com.smartteach.user.dto;

import com.smartteach.user.entity.Role;
import java.time.Instant;

/** A row in the admin's user search. */
public record AdminUserResponse(Long id, String email, String fullName, Role role, Instant createdAt,
                                Instant proUntil, boolean pro) {
}
