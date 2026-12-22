package dev.study.shopping.orders.domain;

import dev.study.shopping.shared.Money;

/**
 * Module-internal event: triggers the start of the purchase process after the commit.
 * It stays out of the public API because no other module needs it.
 */
public record OrderPlaced(String orderId, Money total) {
}
