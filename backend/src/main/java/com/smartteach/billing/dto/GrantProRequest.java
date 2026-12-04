package com.smartteach.billing.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Days added to the user's plan, e.g. 30 for a teacher who paid by bank transfer. */
public record GrantProRequest(@NotNull @Min(1) @Max(3650) Integer days) {
}
