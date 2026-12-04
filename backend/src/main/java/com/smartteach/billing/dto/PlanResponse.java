package com.smartteach.billing.dto;

import com.smartteach.billing.entity.Plan;

public record PlanResponse(Plan plan, int days, int priceVnd) {

    public static PlanResponse of(Plan plan) {
        return new PlanResponse(plan, plan.getDays(), plan.getPriceVnd());
    }
}
