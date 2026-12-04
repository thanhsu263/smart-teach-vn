package com.smartteach.billing.controller;

import com.smartteach.billing.dto.CreateOrderRequest;
import com.smartteach.billing.dto.OrderResponse;
import com.smartteach.billing.dto.PlansResponse;
import com.smartteach.billing.service.BillingService;
import com.smartteach.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Billing", description = "Pro plans. Payment is a fake gateway (local and demo only)")
public class BillingController {

    private final BillingService billingService;

    @GetMapping("/api/public/billing/plans")
    @Operation(summary = "Plans and prices, and whether online checkout is on")
    public PlansResponse plans() {
        return billingService.plans();
    }

    @PostMapping("/api/billing/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Start buying a plan; open checkoutUrl to pay",
            description = "503 when no payment gateway is on. The price comes from the plan, never from the client.")
    public OrderResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateOrderRequest request) {
        return billingService.create(CurrentUser.id(jwt), request.plan());
    }

    @GetMapping("/api/billing/orders")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "My last 20 orders, newest first")
    public List<OrderResponse> history(@AuthenticationPrincipal Jwt jwt) {
        return billingService.history(CurrentUser.id(jwt));
    }

    @GetMapping("/api/billing/orders/{code}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "One of my orders")
    public OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable String code) {
        return billingService.get(CurrentUser.id(jwt), code);
    }

    @PostMapping("/api/billing/orders/{code}/fake-pay")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Fake gateway: mark the order paid and add the plan's days",
            description = "404 unless the fake gateway is on. 409 if the order is not pending or has expired.")
    public OrderResponse fakePay(@AuthenticationPrincipal Jwt jwt, @PathVariable String code) {
        return billingService.fakePay(CurrentUser.id(jwt), code);
    }

    @PostMapping("/api/billing/orders/{code}/cancel")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Cancel a pending order")
    public OrderResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable String code) {
        return billingService.cancel(CurrentUser.id(jwt), code);
    }
}
