package dev.study.shopping.orders;

/** Domain event published when an order is cancelled (inventory, payment, approval or error). */
public record OrderCancelled(String orderId, String customerId, String reason) {
}
