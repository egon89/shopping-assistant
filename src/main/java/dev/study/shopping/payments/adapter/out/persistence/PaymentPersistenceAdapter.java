package dev.study.shopping.payments.adapter.out.persistence;

import dev.study.shopping.payments.application.port.out.PaymentRepository;
import dev.study.shopping.payments.domain.Payment;
import dev.study.shopping.shared.Money;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
class PaymentPersistenceAdapter implements PaymentRepository {

    private final PaymentJpaRepository repository;

    PaymentPersistenceAdapter(PaymentJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Payment> find(String orderId) {
        return repository.findById(orderId).map(e -> Payment.reconstitute(
                e.getOrderId(),
                Money.of(e.getAmount()),
                Payment.Status.valueOf(e.getStatus()),
                e.getReason(),
                e.getUpdatedAt()));
    }

    @Override
    public void save(Payment payment) {
        PaymentEntity entity = repository.findById(payment.orderId())
                .orElseGet(() -> new PaymentEntity(payment.orderId(), payment.amount().amount()));
        entity.setStatus(payment.status().name());
        entity.setReason(payment.reason());
        entity.setUpdatedAt(payment.updatedAt());
        repository.save(entity);
    }
}
