package com.smartteach.billing.service;

import com.smartteach.billing.config.BillingProperties;
import com.smartteach.billing.dto.OrderResponse;
import com.smartteach.billing.dto.PlanResponse;
import com.smartteach.billing.dto.PlansResponse;
import com.smartteach.billing.entity.PaymentProvider;
import com.smartteach.billing.entity.Plan;
import com.smartteach.billing.entity.ProOrder;
import com.smartteach.billing.repository.ProOrderRepository;
import com.smartteach.common.exception.ApiException;
import com.smartteach.user.dto.AdminUserResponse;
import com.smartteach.user.service.UserService;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int HISTORY_SIZE = 20;

    private final ProOrderRepository orderRepository;
    private final UserService userService;
    private final BillingProperties properties;
    /** Empty when no gateway is switched on: plans are shown, buying is not possible. */
    private final Optional<PaymentGateway> gateway;
    private final Clock clock;

    public PlansResponse plans() {
        return new PlansResponse(Arrays.stream(Plan.values()).map(PlanResponse::of).toList(), gateway.isPresent());
    }

    @Transactional
    public OrderResponse create(Long userId, Plan plan) {
        PaymentGateway payment = gateway.orElseThrow(() -> new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "Online payment is not available yet. Contact the admin to get Pro."));
        ProOrder order = orderRepository.save(
                ProOrder.purchase(newCode(), userId, plan, payment.provider(), clock.instant()));
        return toResponse(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> history(Long userId) {
        return orderRepository.findByUserIdOrderByIdDesc(userId, Limit.of(HISTORY_SIZE)).stream()
                .map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long userId, String code) {
        return toResponse(owned(orderRepository.findByCode(code), userId));
    }

    /** The "Pay" button on the fake checkout page. */
    @Transactional
    public OrderResponse fakePay(Long userId, String code) {
        if (gateway.map(PaymentGateway::provider).orElse(null) != PaymentProvider.FAKE) {
            throw ApiException.notFound("Order not found");
        }
        ProOrder order = owned(orderRepository.findByCodeForUpdate(code), userId);
        confirmPaid(order);
        return toResponse(order);
    }

    @Transactional
    public OrderResponse cancel(Long userId, String code) {
        ProOrder order = owned(orderRepository.findByCodeForUpdate(code), userId);
        if (!order.isPending()) {
            throw ApiException.conflict("Only a pending order can be cancelled");
        }
        order.cancel();
        return toResponse(order);
    }

    /**
     * The one place that turns a payment into Pro days. The caller holds the row lock, so a second
     * confirmation of the same order finds it paid and changes nothing.
     */
    void confirmPaid(ProOrder order) {
        if (!order.isPending()) {
            throw ApiException.conflict("This order is already " + order.getStatus().getValue());
        }
        Instant now = clock.instant();
        if (now.isAfter(expiresAt(order))) {
            throw ApiException.conflict("This order has expired, start a new one");
        }
        order.markPaid(now);
        Instant until = userService.extendPro(order.getUserId(), order.getDays(), now);
        log.info("Order {} paid: user {} has Pro until {}", order.getCode(), order.getUserId(), until);
    }

    /** An admin gives days by hand (paid by bank transfer, a tester...); kept as a 0 VND order. */
    @Transactional
    public AdminUserResponse grant(Long adminId, Long userId, int days) {
        Instant now = clock.instant();
        userService.extendPro(userId, days, now);
        orderRepository.save(ProOrder.adminGrant(newCode(), userId, days, now));
        log.info("Admin {} gave user {} {} Pro days", adminId, userId, days);
        return userService.getForAdmin(userId);
    }

    @Transactional
    public AdminUserResponse revoke(Long adminId, Long userId) {
        userService.revokePro(userId);
        log.info("Admin {} removed Pro from user {}", adminId, userId);
        return userService.getForAdmin(userId);
    }

    /** Someone else's order is reported as missing, like every other resource. */
    private ProOrder owned(Optional<ProOrder> order, Long userId) {
        return order.filter(o -> o.getUserId().equals(userId))
                .orElseThrow(() -> ApiException.notFound("Order not found"));
    }

    private Instant expiresAt(ProOrder order) {
        return order.getCreatedAt().plus(properties.orderTtl());
    }

    private OrderResponse toResponse(ProOrder order) {
        String url = order.isPending() ? gateway.map(g -> g.checkoutUrl(order)).orElse(null) : null;
        return OrderResponse.of(order, expiresAt(order), url);
    }

    /** 12 hex digits, like the assignment codes; the unique index rejects the very unlikely repeat. */
    private static String newCode() {
        byte[] bytes = new byte[6];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().withUpperCase().formatHex(bytes);
    }
}
