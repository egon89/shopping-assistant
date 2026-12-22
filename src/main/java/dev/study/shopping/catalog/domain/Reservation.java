package dev.study.shopping.catalog.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Inventory reservation for an order. The key is the order id, so there is at most one
 * reservation per order: that is what makes reserving idempotent.
 */
public class Reservation {

    public enum Status { ACTIVE, RELEASED }

    public record Item(ProductId productId, int quantity) {
        public Item {
            Objects.requireNonNull(productId);
            if (quantity <= 0) {
                throw new IllegalArgumentException("Quantity must be positive");
            }
        }
    }

    private final String orderId;
    private final List<Item> items;
    private final Instant createdAt;
    private Status status;

    private Reservation(String orderId, List<Item> items, Status status, Instant createdAt) {
        this.orderId = Objects.requireNonNull(orderId);
        this.items = List.copyOf(items);
        this.status = Objects.requireNonNull(status);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public static Reservation create(String orderId, List<Item> items, Instant now) {
        if (items.isEmpty()) {
            throw new IllegalArgumentException("A reservation needs at least one item");
        }
        return new Reservation(orderId, items, Status.ACTIVE, now);
    }

    public static Reservation reconstitute(String orderId, List<Item> items, Status status, Instant createdAt) {
        return new Reservation(orderId, items, status, createdAt);
    }

    public boolean isActive() {
        return status == Status.ACTIVE;
    }

    /** Marks the reservation as released. The application service puts the quantities back on the products. */
    public void release() {
        if (!isActive()) {
            throw new IllegalStateException("Reservation for order %s was already released".formatted(orderId));
        }
        status = Status.RELEASED;
    }

    public String orderId() {
        return orderId;
    }

    public List<Item> items() {
        return items;
    }

    public Status status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
