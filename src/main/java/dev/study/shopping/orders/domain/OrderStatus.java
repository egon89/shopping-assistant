package dev.study.shopping.orders.domain;

public enum OrderStatus {
    CREATED,
    INVENTORY_RESERVED,
    AWAITING_APPROVAL,
    PAID,
    CONFIRMED,
    CANCELLED;

    public boolean isFinal() {
        return this == CONFIRMED || this == CANCELLED;
    }
}
