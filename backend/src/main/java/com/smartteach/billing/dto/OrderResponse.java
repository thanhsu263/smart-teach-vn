package com.smartteach.billing.dto;

import com.smartteach.billing.entity.OrderStatus;
import com.smartteach.billing.entity.PaymentProvider;
import com.smartteach.billing.entity.Plan;
import com.smartteach.billing.entity.ProOrder;
import java.time.Instant;

/**
 * @param plan        null for days given by an admin
 * @param expiresAt   a pending order can be paid until then
 * @param checkoutUrl where to pay; only for pending orders while a gateway is on
 */
public record OrderResponse(
        String code,
        Plan plan,
        int days,
        int amountVnd,
        PaymentProvider provider,
        OrderStatus status,
        Instant createdAt,
        Instant paidAt,
        Instant expiresAt,
        String checkoutUrl) {

    public static OrderResponse of(ProOrder order, Instant expiresAt, String checkoutUrl) {
        return new OrderResponse(order.getCode(), order.getPlan(), order.getDays(), order.getAmountVnd(),
                order.getProvider(), order.getStatus(), order.getCreatedAt(), order.getPaidAt(), expiresAt,
                checkoutUrl);
    }
}
