package dev.study.shopping.orders.domain;

import dev.study.shopping.shared.Money;

import java.util.Objects;

/** Business rule: orders above the limit need human approval before payment. */
public record ApprovalPolicy(Money limit) {

    public ApprovalPolicy {
        Objects.requireNonNull(limit);
    }

    public boolean requiresApproval(Money total) {
        return total.isGreaterThan(limit);
    }
}
