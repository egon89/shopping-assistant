package dev.study.shopping.payments.application;

import dev.study.shopping.payments.PaymentsApi;
import dev.study.shopping.payments.application.port.out.PaymentGateway;
import dev.study.shopping.payments.application.port.out.PaymentRepository;
import dev.study.shopping.payments.domain.Payment;
import dev.study.shopping.shared.Money;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Note (study simplification): the gateway call happens inside the database transaction here.
 * With a real, slow gateway that holds a pool connection. Alternatives: call the gateway outside the
 * transaction and store the result afterwards, relying on the provider's own idempotency key.
 */
@Service
@Transactional
class PaymentService implements PaymentsApi {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final PaymentGateway gateway;

    PaymentService(PaymentRepository payments, PaymentGateway gateway) {
        this.payments = payments;
        this.gateway = gateway;
    }

    @Override
    public PaymentResult charge(String orderId, Money amount) {
        var existing = payments.find(orderId);
        if (existing.isPresent()) {
            return result(existing.get());
        }

        var response = gateway.authorize(orderId, amount);
        var payment = response.approved()
                ? Payment.authorized(orderId, amount, Instant.now())
                : Payment.declined(orderId, amount, response.reason(), Instant.now());
        payments.save(payment);
        log.info("Charge for order {} ({}): {}", orderId, amount, payment.status());
        return result(payment);
    }

    @Override
    public void refund(String orderId) {
        payments.find(orderId).filter(Payment::canRefund).ifPresent(payment -> {
            gateway.refund(orderId);
            payment.refund(Instant.now());
            payments.save(payment);
            log.info("Payment for order {} refunded (compensation)", orderId);
        });
    }

    private static PaymentResult result(Payment p) {
        return switch (p.status()) {
            case AUTHORIZED -> new PaymentResult(true, null);
            case DECLINED -> new PaymentResult(false, p.reason());
            case REFUNDED -> new PaymentResult(false, "PAYMENT_REFUNDED");
        };
    }
}
