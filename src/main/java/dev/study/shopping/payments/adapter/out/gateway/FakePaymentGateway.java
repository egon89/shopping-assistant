package dev.study.shopping.payments.adapter.out.gateway;

import dev.study.shopping.payments.application.port.out.PaymentGateway;
import dev.study.shopping.shared.Money;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Fake gateway: declines amounts above the "card limit". Used to exercise saga compensation.
 * To see Temporal retries, try throwing an exception here every now and then.
 */
@Component
class FakePaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(FakePaymentGateway.class);

    private final Money cardLimit;

    FakePaymentGateway(FakeGatewayProperties properties) {
        this.cardLimit = Money.of(properties.cardLimit());
    }

    @Override
    public Response authorize(String orderId, Money amount) {
        if (amount.isGreaterThan(cardLimit)) {
            return new Response(false, "CARD_LIMIT_EXCEEDED");
        }
        return new Response(true, null);
    }

    @Override
    public void refund(String orderId) {
        log.info("[fake gateway] refund for order {}", orderId);
    }
}
