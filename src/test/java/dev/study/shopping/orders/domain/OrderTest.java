package dev.study.shopping.orders.domain;

import dev.study.shopping.orders.OrderCancelled;
import dev.study.shopping.orders.OrderConfirmed;
import dev.study.shopping.shared.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pure domain test: no Spring, no database, no Temporal. Runs in milliseconds. */
class OrderTest {

    private static final CustomerId CUSTOMER = new CustomerId("5511999990000");

    private static Order orderWith(OrderItem... items) {
        return Order.place(CUSTOMER, List.of(items), Instant.now());
    }

    private static OrderItem item(String product, String price, int quantity) {
        return new OrderItem(product, "Product " + product, Money.of(price), quantity);
    }

    @Test
    void computesTotalAndRaisesOrderPlaced() {
        var order = orderWith(item("A", "10.00", 2), item("B", "5.50", 1));

        assertThat(order.total()).isEqualTo(Money.of("25.50"));
        assertThat(order.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.pullEvents()).containsExactly(new OrderPlaced(order.id().value(), Money.of("25.50")));
    }

    @Test
    void rejectsOrderWithoutItemsOrWithDuplicatedProduct() {
        assertThatThrownBy(() -> Order.place(CUSTOMER, List.of(), Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> orderWith(item("A", "1.00", 1), item("A", "1.00", 2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicated");
    }

    @Test
    void happyPathRaisesOrderConfirmedOnlyOnce() {
        var order = orderWith(item("A", "100.00", 1));
        order.pullEvents();

        order.markInventoryReserved();
        order.markPaid();
        order.confirm();
        order.confirm(); // repeated call (activity retry): no second event

        assertThat(order.status()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.pullEvents()).singleElement().isInstanceOf(OrderConfirmed.class);
    }

    @Test
    void transitionsAreIdempotent() {
        var order = orderWith(item("A", "100.00", 1));
        order.markInventoryReserved();
        order.markInventoryReserved();

        assertThat(order.status()).isEqualTo(OrderStatus.INVENTORY_RESERVED);
    }

    @Test
    void rejectsInvalidTransition() {
        var order = orderWith(item("A", "100.00", 1));

        assertThatThrownBy(order::confirm).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cancellationRaisesEventAndIsNotAllowedAfterConfirmation() {
        var cancelled = orderWith(item("A", "100.00", 1));
        cancelled.pullEvents();
        cancelled.cancel("INSUFFICIENT_STOCK");

        assertThat(cancelled.cancellationReason()).isEqualTo("INSUFFICIENT_STOCK");
        assertThat(cancelled.pullEvents()).singleElement().isInstanceOf(OrderCancelled.class);

        var confirmed = orderWith(item("A", "100.00", 1));
        confirmed.markInventoryReserved();
        confirmed.markPaid();
        confirmed.confirm();
        assertThatThrownBy(() -> confirmed.cancel("any")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void approvalPolicyUsesTheLimit() {
        var policy = new ApprovalPolicy(Money.of("1000.00"));

        assertThat(policy.requiresApproval(Money.of("1000.00"))).isFalse();
        assertThat(policy.requiresApproval(Money.of("1000.01"))).isTrue();
    }
}
