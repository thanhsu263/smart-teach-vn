package com.smartteach.billing.dto;

import com.smartteach.billing.entity.Plan;
import jakarta.validation.constraints.NotNull;

public record CreateOrderRequest(@NotNull Plan plan) {
}
