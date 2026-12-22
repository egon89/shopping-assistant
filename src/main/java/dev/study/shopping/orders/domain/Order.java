package dev.study.shopping.orders.domain;

import dev.study.shopping.orders.OrderCancelled;
import dev.study.shopping.orders.OrderConfirmed;
import dev.study.shopping.shared.Money;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Order aggregate root. Plain Java.
 * <p>
 * Status transitions are <b>idempotent</b>: moving to the status the order is already in does
 * nothing. This matters because the callers are Temporal activities, which may be retried.
 * Invalid transitions (e.g. confirming a cancelled order) throw {@link IllegalStateException}.
 */
public class Order {

    private final OrderId id;
    private final CustomerId customerId;
    private final List<OrderItem> items;
    private final Money total;
    private final Instant createdAt;
    private OrderStatus status;
    private String cancellationReason;

    private final List<Object> events = new ArrayList<>();

    private Order(OrderId id, CustomerId customerId, List<OrderItem> items, OrderStatus status,
                  String cancellationReason, Instant createdAt) {
        this.id = Objects.requireNonNull(id);
        this.customerId = Objects.requireNonNull(customerId);
        this.items = List.copyOf(items);
        this.status = Objects.requireNonNull(status);
        this.cancellationReason = cancellationReason;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.total = this.items.stream().map(OrderItem::subtotal).reduce(Money.ZERO, Money::plus);
    }

    public static Order place(CustomerId customerId, List<OrderItem> items, Instant now) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("An order needs at least one item");
        }
        Set<String> products = new HashSet<>();
        for (OrderItem item : items) {
            if (!products.add(item.productId())) {
                throw new IllegalArgumentException("Duplicated product in the order: " + item.productId()
                        + ". Send a single line with the total quantity.");
            }
        }
        var order = new Order(OrderId.newId(), customerId, items, OrderStatus.CREATED, null, now);
        order.events.add(new OrderPlaced(order.id.value(), order.total));
        return order;
    }

    public static Order reconstitute(OrderId id, CustomerId customerId, List<OrderItem> items, OrderStatus status,
                                     String cancellationReason, Instant createdAt) {
        return new Order(id, customerId, items, status, cancellationReason, createdAt);
    }

    // ---------- behaviour ----------

    public void markInventoryReserved() {
        moveTo(OrderStatus.INVENTORY_RESERVED, OrderStatus.CREATED);
    }

    public void awaitApproval() {
        moveTo(OrderStatus.AWAITING_APPROVAL, OrderStatus.INVENTORY_RESERVED);
    }

    public void markPaid() {
        moveTo(OrderStatus.PAID, OrderStatus.INVENTORY_RESERVED, OrderStatus.AWAITING_APPROVAL);
    }

    public void confirm() {
        if (moveTo(OrderStatus.CONFIRMED, OrderStatus.PAID)) {
            events.add(new OrderConfirmed(id.value(), customerId.value(), total));
        }
    }

    public void cancel(String reason) {
        if (status == OrderStatus.CANCELLED) {
            return;
        }
        if (status == OrderStatus.CONFIRMED) {
            throw new IllegalStateException("Order %s is already confirmed and cannot be cancelled".formatted(id));
        }
        status = OrderStatus.CANCELLED;
        cancellationReason = reason;
        events.add(new OrderCancelled(id.value(), customerId.value(), reason));
    }

    public boolean isAwaitingApproval() {
        return status == OrderStatus.AWAITING_APPROVAL;
    }

    /** Returns the events raised since the last call and clears the list. */
    public List<Object> pullEvents() {
        var copy = List.copyOf(events);
        events.clear();
        return copy;
    }

    /** @return true if a transition happened; false if the order was already in the target status (idempotency). */
    private boolean moveTo(OrderStatus target, OrderStatus... allowedSources) {
        if (status == target) {
            return false;
        }
        for (OrderStatus source : allowedSources) {
            if (status == source) {
                status = target;
                return true;
            }
        }
        throw new IllegalStateException("Order %s cannot move from %s to %s".formatted(id, status, target));
    }

    // ---------- read ----------

    public OrderId id() {
        return id;
    }

    public CustomerId customerId() {
        return customerId;
    }

    public List<OrderItem> items() {
        return items;
    }

    public Money total() {
        return total;
    }

    public OrderStatus status() {
        return status;
    }

    public String cancellationReason() {
        return cancellationReason;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
