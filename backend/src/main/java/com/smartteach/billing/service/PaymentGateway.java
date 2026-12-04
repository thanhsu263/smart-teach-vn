package com.smartteach.billing.service;

import com.smartteach.billing.entity.PaymentProvider;
import com.smartteach.billing.entity.ProOrder;

/**
 * Where the browser goes to pay. Only the fake gateway exists now. A real one (e.g. a VietQR
 * provider) would return its hosted payment page here and call BillingService.confirmPaid from
 * its webhook after checking the signature.
 */
public interface PaymentGateway {

    PaymentProvider provider();

    String checkoutUrl(ProOrder order);
}
