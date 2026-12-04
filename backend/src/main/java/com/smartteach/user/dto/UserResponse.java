package com.smartteach.user.dto;

import com.smartteach.user.entity.Role;
import java.time.Instant;

/**
 * @param proUntil end of the paid Pro plan, null if never bought
 * @param pro      the user may use Pro features now (an active plan, or the ADMIN role)
 */
public record UserResponse(Long id, String email, String fullName, Role role, boolean emailNotifications,
                           Instant proUntil, boolean pro) {
}
