package com.smartteach.billing.service;

import com.smartteach.billing.entity.PaymentProvider;
import com.smartteach.billing.entity.ProOrder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** A page in our own frontend with "Pay" and "Cancel" buttons. No money moves. */
@Component
@ConditionalOnProperty(name = "app.billing.fake-gateway", havingValue = "true")
public class FakePaymentGateway implements PaymentGateway {

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.FAKE;
    }

    @Override
    public String checkoutUrl(ProOrder order) {
        return "/billing/checkout/" + order.getCode();
    }
}
