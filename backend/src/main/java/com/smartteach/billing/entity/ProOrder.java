package com.smartteach.billing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A Pro purchase, or a grant by an admin (plan null, amount 0). */
@Entity
@Table(name = "pro_orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Shown to the user and used in URLs instead of the sequential id. */
    @Column(nullable = false, length = 12, updatable = false)
    private String code;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(length = 10, updatable = false)
    private Plan plan;

    @Column(nullable = false, updatable = false)
    private int days;

    @Column(name = "amount_vnd", nullable = false, updatable = false)
    private int amountVnd;

    @Column(nullable = false, length = 10, updatable = false)
    private PaymentProvider provider;

    @Column(nullable = false, length = 10)
    private OrderStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    private ProOrder(String code, Long userId, Plan plan, int days, int amountVnd, PaymentProvider provider,
                     Instant createdAt) {
        this.code = code;
        this.userId = userId;
        this.plan = plan;
        this.days = days;
        this.amountVnd = amountVnd;
        this.provider = provider;
        this.status = OrderStatus.PENDING;
        this.createdAt = createdAt;
    }

    public static ProOrder purchase(String code, Long userId, Plan plan, PaymentProvider provider, Instant now) {
        return new ProOrder(code, userId, plan, plan.getDays(), plan.getPriceVnd(), provider, now);
    }

    public static ProOrder adminGrant(String code, Long userId, int days, Instant now) {
        ProOrder order = new ProOrder(code, userId, null, days, 0, PaymentProvider.ADMIN, now);
        order.markPaid(now);
        return order;
    }

    public boolean isPending() {
        return status == OrderStatus.PENDING;
    }

    public void markPaid(Instant now) {
        status = OrderStatus.PAID;
        paidAt = now;
    }

    public void cancel() {
        status = OrderStatus.CANCELLED;
    }
}
