package dev.study.shopping.payments.application.port.out;

import dev.study.shopping.shared.Money;

/**
 * Outbound port to the payment provider (acquirer, PSP...).
 * Switching providers = writing another adapter; the service does not change.
 */
public interface PaymentGateway {

    Response authorize(String orderId, Money amount);

    void refund(String orderId);

    record Response(boolean approved, String reason) {
    }
}
