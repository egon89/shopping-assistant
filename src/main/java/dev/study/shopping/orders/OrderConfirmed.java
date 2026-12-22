package dev.study.shopping.orders;

import dev.study.shopping.shared.Money;

/** Domain event published when an order is confirmed. Part of the module's public API. */
public record OrderConfirmed(String orderId, String customerId, Money total) {
}
