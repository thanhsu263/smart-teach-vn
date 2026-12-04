package com.smartteach.billing.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param fakeGateway turn on the fake payment page, where "Pay" succeeds without real money.
 *                    For local runs and the public demo only.
 * @param orderTtl    how long a pending order can still be paid
 */
@ConfigurationProperties("app.billing")
public record BillingProperties(boolean fakeGateway, Duration orderTtl) {

    public BillingProperties {
        orderTtl = orderTtl == null ? Duration.ofHours(1) : orderTtl;
    }
}
