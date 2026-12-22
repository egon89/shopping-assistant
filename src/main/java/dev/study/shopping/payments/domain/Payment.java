package dev.study.shopping.payments.domain;

import dev.study.shopping.shared.Money;

import java.time.Instant;
import java.util.Objects;

/** Payment aggregate: one per order. */
public class Payment {

    public enum Status { AUTHORIZED, DECLINED, REFUNDED }

    private final String orderId;
    private final Money amount;
    private Status status;
    private final String reason;
    private Instant updatedAt;

    private Payment(String orderId, Money amount, Status status, String reason, Instant updatedAt) {
        this.orderId = Objects.requireNonNull(orderId);
        this.amount = Objects.requireNonNull(amount);
        this.status = Objects.requireNonNull(status);
        this.reason = reason;
        this.updatedAt = Objects.requireNonNull(updatedAt);
    }

    public static Payment authorized(String orderId, Money amount, Instant now) {
        return new Payment(orderId, amount, Status.AUTHORIZED, null, now);
    }

    public static Payment declined(String orderId, Money amount, String reason, Instant now) {
        return new Payment(orderId, amount, Status.DECLINED, reason, now);
    }

    public static Payment reconstitute(String orderId, Money amount, Status status, String reason, Instant updatedAt) {
        return new Payment(orderId, amount, status, reason, updatedAt);
    }

    public boolean canRefund() {
        return status == Status.AUTHORIZED;
    }

    public void refund(Instant now) {
        if (!canRefund()) {
            throw new IllegalStateException("Only authorized payments can be refunded (order %s is %s)"
                    .formatted(orderId, status));
        }
        status = Status.REFUNDED;
        updatedAt = now;
    }

    public String orderId() {
        return orderId;
    }

    public Money amount() {
        return amount;
    }

    public Status status() {
        return status;
    }

    public String reason() {
        return reason;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
