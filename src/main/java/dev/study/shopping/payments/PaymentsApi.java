package dev.study.shopping.payments;

import dev.study.shopping.shared.Money;

/**
 * Inbound port of the payments module. Idempotent per order, like inventory:
 * charging the same order twice returns the result of the first charge.
 */
public interface PaymentsApi {

    PaymentResult charge(String orderId, Money amount);

    void refund(String orderId);

    record PaymentResult(boolean authorized, String reason) {
    }
}
