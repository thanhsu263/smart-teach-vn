package com.smartteach.billing.dto;

import java.util.List;

/** @param checkoutEnabled false when no payment gateway is on; the page then says to contact the admin */
public record PlansResponse(List<PlanResponse> plans, boolean checkoutEnabled) {
}
