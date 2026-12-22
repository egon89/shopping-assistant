package dev.study.shopping.payments.application.port.out;

import dev.study.shopping.payments.domain.Payment;

import java.util.Optional;

public interface PaymentRepository {

    Optional<Payment> find(String orderId);

    void save(Payment payment);
}
