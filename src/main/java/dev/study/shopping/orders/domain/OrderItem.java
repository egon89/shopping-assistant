package dev.study.shopping.orders.domain;

import dev.study.shopping.shared.Money;

import java.util.Objects;

/**
 * Order line with the price "frozen" at purchase time: if the catalog changes the price later,
 * the order does not change. That is why the name and price are copied here.
 */
public record OrderItem(String productId, String productName, Money unitPrice, int quantity) {

    public OrderItem {
        Objects.requireNonNull(productId);
        Objects.requireNonNull(productName);
        Objects.requireNonNull(unitPrice);
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive: " + productId);
        }
    }

    public Money subtotal() {
        return unitPrice.times(quantity);
    }
}
