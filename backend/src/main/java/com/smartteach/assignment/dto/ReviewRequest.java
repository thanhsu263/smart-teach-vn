package com.smartteach.assignment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The teacher's mark for one essay: right or wrong (no partial points), and an optional comment. */
public record ReviewRequest(@NotNull Boolean correct, @Size(max = 1000) String feedback) {
}
